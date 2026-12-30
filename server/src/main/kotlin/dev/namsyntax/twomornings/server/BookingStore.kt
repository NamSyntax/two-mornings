package dev.namsyntax.twomornings.server

import dev.namsyntax.twomornings.booking.*
import io.ktor.http.HttpStatusCode
import java.sql.Connection
import java.time.Clock
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.UUID
import javax.sql.DataSource
import kotlinx.serialization.json.Json

internal class ApiFailure(val status: HttpStatusCode, override val message: String) : RuntimeException(message)
internal fun invalid(message: String): Nothing = throw ApiFailure(HttpStatusCode.BadRequest, message)
internal fun forbidden(): Nothing = throw ApiFailure(HttpStatusCode.Forbidden, "You cannot perform this action.")
internal fun missing(): Nothing = throw ApiFailure(HttpStatusCode.NotFound, "Record not found.")
internal fun conflict(message: String): Nothing = throw ApiFailure(HttpStatusCode.Conflict, message)

private fun parseDate(value: String): LocalDate = try {
    LocalDate.parse(value)
} catch (_: DateTimeParseException) {
    invalid("Enter a date in YYYY-MM-DD format.")
}

internal fun parseId(value: String): UUID = try {
    UUID.fromString(value).also { if (it.toString() != value) missing() }
} catch (_: IllegalArgumentException) {
    missing()
}

private val Offer.arrivalCutoff get() = cutoff(plan.checkIn, nights.first().checkInFrom)
private const val TEN_MINUTES = 600_000L
private const val ONE_DAY = 86_400_000L

internal class BookingStore(
    internal val db: DataSource,
    internal val clock: Clock = Clock.system(destinationZone),
) {
    private fun today() = LocalDate.now(clock.withZone(destinationZone))

    fun account(uid: String) = db.transaction {
        Account(uid, query("SELECT id FROM properties WHERE owner_uid = ? ORDER BY id", uid) { it.getString(1) })
    }

    fun calendar(from: String, days: Int): List<Night> {
        val first = parseDate(from)
        val today = today()
        if (days !in 1..180 || first < today || first >= today.plusDays(180)) {
            invalid("Select a start within the next 180 days and a length of 1 to 180 days.")
        }
        return db.transaction {
            query(
                "SELECT * FROM inventory_nights WHERE night >= ? AND night < ? ORDER BY night, unit_id",
                first, first.plusDays(days.toLong()), read = ::readNight,
            )
        }
    }

    fun edit(uid: String, input: NightEdit): Night = db.transaction {
        if (owner(input.stayId) != uid) forbidden()
        val day = parseDate(input.date)
        val today = today()
        if (!input.valid() || day < today || day >= today.plusDays(180)) invalid("Check date, rate and arrival times.")
        query(
            """UPDATE inventory_nights SET rate = ?, blocked = ?, luggage_from = ?, check_in_from = ?, updated = ?
               WHERE unit_id = ? AND night = ? RETURNING *""",
            input.rate, input.blocked, input.luggageFrom, input.checkInFrom, today, input.stayId, day,
            read = ::readNight,
        ).singleOrNull() ?: missing()
    }

    fun quote(uid: String, input: QuoteInput): Quote = db.transaction {
        val plan = input.plan
        if (input.arrivalHour !in 0..23 || !plan.valid(today())) invalid("Check dates, guest count and arrival time.")
        if (owner(input.stayId) == uid) forbidden()
        val offer = currentOffer(input.stayId, plan)
        if (plan.budget > 0L && offer.total > plan.budget) conflict("The current price exceeds your budget.")
        val now = clock.millis()
        if (now >= offer.arrivalCutoff) conflict("Check-in has already started. Choose a later date.")
        val expires = minOf(now + TEN_MINUTES, offer.arrivalCutoff)
        val id = UUID.randomUUID()
        execute(
            """INSERT INTO quotes (id, guest_uid, unit_id, offer, arrival_hour, expires_at)
               VALUES (?, ?, ?, ?::jsonb, ?, ?)""",
            id, uid, input.stayId, Json.encodeToString(offer), input.arrivalHour, expires,
        )
        Quote(id.toString(), offer, input.arrivalHour, expires)
    }

    fun request(uid: String, input: RequestInput): Trip = db.transaction {
        if (input.key.isBlank() || input.key.length > 128 || '\u0000' in input.key) {
            invalid("Include a request key of 1 to 128 characters.")
        }
        val quoteId = parseId(input.quoteId)
        // Serialize submissions for this quote, including retries that arrive after a lost response.
        val quote = query(
            "SELECT * FROM quotes WHERE id = ? AND guest_uid = ? FOR UPDATE", quoteId, uid,
        ) {
            Quote(input.quoteId, Json.decodeFromString(it.getString("offer")), it.getInt("arrival_hour"), it.getLong("expires_at"))
        }.singleOrNull() ?: missing()
        query(
            "SELECT id, quote_id FROM trips WHERE guest_uid = ? AND request_key = ?", uid, input.key,
        ) { it.getString("id") to it.getString("quote_id") }.singleOrNull()?.let { (id, previousQuote) ->
            if (previousQuote != input.quoteId) conflict("That request key belongs to another quote.")
            return@transaction lockedTrip(parseId(id))
        }

        val accepted = quote.offer
        if (owner(accepted.stayId) == uid) forbidden()
        val current = currentOffer(accepted.stayId, accepted.plan)
        val before = accepted.nights.first()
        val after = current.nights.first()
        if (accepted.fee != current.fee ||
            accepted.nights.map { it.rate } != current.nights.map { it.rate } ||
            before.luggageFrom != after.luggageFrom || before.checkInFrom != after.checkInFrom
        ) conflict("The price or arrival policy changed. Review a new quote.")

        val now = clock.millis()
        if (now >= quote.expiresAt) conflict("This quote expired. Review a new quote.")
        val deadline = minOf(now + ONE_DAY, accepted.arrivalCutoff)
        val tripId = UUID.randomUUID()
        val written = execute(
            """INSERT INTO trips (id, guest_uid, request_key, quote_id, status, created_at, deadline, checkout_at)
               VALUES (?, ?, ?, ?, 'PENDING', ?, ?, ?) ON CONFLICT DO NOTHING""",
            tripId, uid, input.key, quoteId, now, deadline, cutoff(accepted.plan.checkOut, 12),
        )
        if (written == 0) conflict("The quote or request key has already been used.")
        recordEvent(tripId, Status.PENDING, uid, now)
        Trip(tripId.toString(), uid, accepted, quote.arrivalHour, Status.PENDING, now, deadline)
    }

    private fun Connection.currentOffer(stayId: String, plan: SearchPlan): Offer =
        plan.offer(stayId, lockNights(stayId, plan)) ?: conflict("No availability for this party and date range.")

    fun maintain() = db.transaction {
        extendCalendar(today())
        val now = clock.millis()
        expireDue(now)
        execute(
            """DELETE FROM quotes q WHERE q.expires_at < ?
               AND NOT EXISTS (SELECT 1 FROM trips WHERE quote_id = q.id)""",
            now - ONE_DAY,
        )
    }
}
