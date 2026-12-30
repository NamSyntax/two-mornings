package dev.namsyntax.twomornings.server

import dev.namsyntax.twomornings.booking.*
import java.sql.Connection
import java.sql.ResultSet
import java.time.LocalDate
import java.util.UUID
import kotlinx.serialization.json.Json

private const val TRIP_ROWS = """
    SELECT t.*, q.offer, q.arrival_hour, r.stars, r.luggage_matched, r.comment
    FROM trips t JOIN quotes q ON t.quote_id = q.id
    JOIN unit_types u ON u.id = q.unit_id JOIN properties p ON p.id = u.property_id
    LEFT JOIN reviews r ON t.id = r.trip_id
"""

private fun readTrip(row: ResultSet) = Trip(
    id = row.getString("id"),
    guestId = row.getString("guest_uid"),
    offer = Json.decodeFromString(row.getString("offer")),
    arrivalHour = row.getInt("arrival_hour"),
    status = Status.valueOf(row.getString("status")),
    createdAt = row.getLong("created_at"),
    deadline = row.getLong("deadline"),
    review = row.getObject("stars")?.let {
        ReviewInput(row.getInt("stars"), row.getBoolean("luggage_matched"), row.getString("comment"))
    },
)

internal fun Connection.lockedTrip(id: UUID): Trip =
    query("$TRIP_ROWS WHERE t.id = ? FOR UPDATE OF t", id, read = ::readTrip).singleOrNull() ?: missing()

internal fun Connection.recordEvent(id: UUID, status: Status, actor: String?, now: Long) {
    execute(
        "INSERT INTO trip_events (trip_id, status, actor_uid, changed_at) VALUES (?, ?, ?, ?)",
        id, status.name, actor, now,
    )
}

internal fun Connection.expireDue(now: Long) {
    execute(
        """WITH due AS (
               SELECT id FROM trips
               WHERE (status = 'PENDING' AND deadline <= ?) OR (status = 'CONFIRMED' AND checkout_at <= ?)
               FOR UPDATE SKIP LOCKED
           ), changed AS (
               UPDATE trips t SET status = CASE WHEN status = 'PENDING' THEN 'EXPIRED' ELSE 'COMPLETED' END
               FROM due WHERE due.id = t.id RETURNING t.id, t.status
           )
           INSERT INTO trip_events (trip_id, status, changed_at) SELECT id, status, ? FROM changed""",
        now, now, now,
    )
}

internal fun BookingStore.trips(uid: String, host: Boolean = false): List<Trip> = db.transaction {
    expireDue(clock.millis())
    if (host) {
        query(
            """$TRIP_ROWS WHERE p.owner_uid = ?
               ORDER BY (t.status = 'PENDING') DESC, t.deadline, t.id""",
            uid, read = ::readTrip,
        )
    } else {
        query("$TRIP_ROWS WHERE t.guest_uid = ? ORDER BY t.created_at DESC, t.id", uid, read = ::readTrip)
    }
}

internal enum class Action(val from: Status, val target: Status, val host: Boolean) {
    APPROVE(Status.PENDING, Status.CONFIRMED, true),
    REJECT(Status.PENDING, Status.REJECTED, true),
    WITHDRAW(Status.PENDING, Status.WITHDRAWN, false),
    CANCEL(Status.CONFIRMED, Status.CANCELLED, false),
}

internal fun BookingStore.transition(uid: String, tripId: String, action: Action): Trip {
    val id = parseId(tripId)
    val result = db.transaction {
        val trip = lockedTrip(id)
        val offer = trip.offer
        if (action.host) {
            if (owner(offer.stayId) != uid) forbidden()
        } else if (trip.guestId != uid) forbidden()

        if (trip.status == action.target) return@transaction trip
        if (trip.status != action.from) conflict("This trip has already changed. Refresh your trips.")

        // Capture server time only after waiting for every relevant lock.
        val nights = when (action) {
            Action.APPROVE, Action.CANCEL -> lockNights(offer.stayId, offer.plan)
            else -> emptyList()
        }
        val now = clock.millis()
        val expired = trip.status == Status.PENDING && now >= trip.deadline
        val target = if (expired) Status.EXPIRED else action.target
        when (target) {
            Status.CONFIRMED -> {
                // Check the current stock while honoring the amount accepted at request time.
                if (offer.plan.offer(offer.stayId, nights) == null) conflict("No rooms left for all requested nights.")
                allocate(id, offer)
            }
            Status.CANCELLED -> {
                if (now >= cutoff(offer.plan.checkIn, 0)) conflict("The cancellation window has closed.")
                release(id, offer, now)
            }
            else -> Unit
        }
        execute("UPDATE trips SET status = ? WHERE id = ?", target.name, id)
        recordEvent(id, target, if (expired) null else uid, now)
        trip.copy(status = target)
    }
    // Persist expiry even if the action arrived too late.
    if (result.status == Status.EXPIRED) conflict("The response deadline passed.")
    return result
}

private fun Connection.allocate(id: UUID, offer: Offer) {
    val count = execute(
        """WITH reserved AS (
               UPDATE inventory_nights SET remaining = remaining - ?
               WHERE unit_id = ? AND night >= ? AND night < ? AND remaining >= ? AND NOT blocked
               RETURNING unit_id, night
           )
           INSERT INTO allocations (trip_id, unit_id, night, rooms) SELECT ?, unit_id, night, ? FROM reserved""",
        offer.plan.rooms, offer.stayId, LocalDate.parse(offer.plan.checkIn),
        LocalDate.parse(offer.plan.checkOut), offer.plan.rooms, id, offer.plan.rooms,
    )
    check(count == offer.nights.size) { "Allocation count mismatch" }
}

private fun Connection.release(id: UUID, offer: Offer, now: Long) {
    val count = execute(
        """WITH released AS (
               UPDATE allocations SET released_at = ? WHERE trip_id = ? AND released_at IS NULL
               RETURNING unit_id, night, rooms
           )
           UPDATE inventory_nights n SET remaining = n.remaining + r.rooms
           FROM released r WHERE n.unit_id = r.unit_id AND n.night = r.night""",
        now, id,
    )
    check(count == offer.nights.size) { "Release count mismatch" }
}

internal fun BookingStore.review(uid: String, tripId: String, input: ReviewInput): Trip = db.transaction {
    if (!input.valid() || '\u0000' in input.comment) invalid("Choose 1 to 5 stars and use at most 500 characters.")
    val id = parseId(tripId)
    val now = clock.millis()
    expireDue(now)
    val trip = lockedTrip(id)
    if (trip.guestId != uid) forbidden()
    if (trip.status != Status.COMPLETED) conflict("Reviews open after checkout.")
    val inserted = execute(
        """INSERT INTO reviews (trip_id, stars, luggage_matched, comment, created_at)
           VALUES (?, ?, ?, ?, ?) ON CONFLICT DO NOTHING""",
        id, input.stars, input.luggageMatched, input.comment, now,
    )
    if (inserted == 0) conflict("This trip already has a review.")
    trip.copy(review = input)
}
