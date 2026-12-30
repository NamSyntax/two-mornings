package dev.namsyntax.twomornings.booking

import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import kotlinx.serialization.Serializable

/** A single-device rehearsal. This ledger never syncs to the server. */
@Serializable
internal class PracticeBook(
    private val edits: MutableMap<String, Night> = mutableMapOf(),
    private val trips: MutableMap<String, Trip> = mutableMapOf(),
    private val quotes: MutableMap<String, Pair<String, Quote>> = mutableMapOf(),
    private val requests: MutableMap<String, String> = mutableMapOf(),
) {
    fun advance(now: Long) {
        quotes.entries.removeAll { it.value.second.expiresAt <= now }
        trips.replaceAll { _, trip ->
            when {
                trip.status == Status.PENDING && now >= trip.deadline -> trip.copy(status = Status.EXPIRED)
                trip.status == Status.CONFIRMED && now >= cutoff(trip.offer.plan.checkOut, 12) ->
                    trip.copy(status = Status.COMPLETED)
                else -> trip
            }
        }
    }

    fun snapshot(user: Account?, now: Long): Snapshot {
        val calendar = calendar(localDay(now))
        return Snapshot(
            user, calendar, trips.values.filter { it.guestId == user?.id }.sortedByDescending { it.createdAt },
            trips.values.filter { it.offer.stayId in user?.properties.orEmpty() }.sortedBy { it.deadline }, now,
        )
    }

    private fun calendar(day: LocalDate): List<Night> {
        val used = mutableMapOf<String, Int>()
        for (trip in trips.values.filter { it.status == Status.CONFIRMED }) {
            trip.offer.nights.forEach { night ->
                val key = night.stayId + night.date
                used[key] = used.getOrDefault(key, 0) + trip.offer.plan.rooms
            }
        }
        return sampleCalendar(day).map {
            val key = it.stayId + it.date
            (edits[key] ?: it).copy(remaining = it.remaining - used.getOrDefault(key, 0))
        }
    }

    fun quote(user: Account, input: QuoteInput, now: Long): Quote {
        val day = localDay(now)
        ensure(input.stayId !in user.properties, "Switch to a traveler to request your own property.")
        ensure(input.plan.valid(day) && input.arrivalHour in 0..23, "Check your dates and group size.")
        val offer = input.plan.offer(input.stayId, calendar(day)) ?: unavailable()
        ensure(input.plan.budget == 0L || offer.total <= input.plan.budget, "This stay exceeds your budget.")
        val limit = cutoff(offer.plan.checkIn, offer.nights.first().checkInFrom)
        ensure(now < limit, "Check-in has started. Try a later date.")
        val quote = Quote(UUID.randomUUID().toString(), offer, input.arrivalHour, minOf(limit, now + 600_000))
        quotes[quote.id] = user.id to quote
        return quote
    }

    fun request(user: Account, input: RequestInput, now: Long): Trip {
        val key = user.id + "/" + input.key
        requests[key]?.let { id ->
            ensure(input.quoteId == id, "Use a different request key.")
            return trips.getValue(id)
        }
        val quote = quotes[input.quoteId]?.takeIf { it.first == user.id }?.second
            ?: throw BookingError("Please refresh your quote.")
        ensure(quote.expiresAt > now && quote.id !in trips, "Please refresh your quote.")
        val offer = quote.offer
        val current = offer.plan.offer(offer.stayId, calendar(localDay(now))) ?: unavailable()
        val first = current.nights.first()
        val initial = offer.nights.first()
        ensure(
            current.nights.map { it.rate } == offer.nights.map { it.rate } && current.fee == offer.fee &&
                first.luggageFrom == initial.luggageFrom && first.checkInFrom == initial.checkInFrom,
            "The price or arrival policy changed. Review a new quote.",
        )
        val deadline = minOf(now + 86_400_000, cutoff(offer.plan.checkIn, initial.checkInFrom))
        val trip = Trip(quote.id, user.id, offer, quote.arrivalHour, Status.PENDING, now, deadline)
        requests[key] = trip.id
        trips[trip.id] = trip
        return trip
    }

    fun action(user: Account, id: String, action: String, now: Long): Trip {
        val trip = trips[id] ?: unavailable()
        val plan = trip.offer.plan
        val host = trip.offer.stayId in user.properties
        val guest = trip.guestId == user.id
        val pending = trip.status == Status.PENDING && now < trip.deadline
        val next = when {
            action == "approve" && pending && host -> {
                plan.offer(trip.offer.stayId, calendar(localDay(now))) ?: unavailable()
                Status.CONFIRMED
            }
            action == "reject" && pending && host -> Status.REJECTED
            action == "withdraw" && pending && guest -> Status.WITHDRAWN
            action == "cancel" && guest && trip.status == Status.CONFIRMED &&
                now < cutoff(plan.checkIn, 0) -> Status.CANCELLED
            else -> throw BookingError("This action is no longer available. Refresh your trips.")
        }
        return trip.copy(status = next).also { trips[id] = it }
    }

    fun review(user: Account, id: String, input: ReviewInput): Trip {
        val trip = trips[id] ?: unavailable()
        ensure(
            trip.guestId == user.id && trip.status == Status.COMPLETED && trip.review == null && input.valid(),
            "A completed trip accepts one review from its guest.",
        )
        return trip.copy(review = input).also { trips[id] = it }
    }

    fun edit(user: Account, input: NightEdit, now: Long): Night {
        ensure(input.stayId in user.properties && input.valid(), "Check ownership, rate and times.")
        val night = calendar(localDay(now)).find { it.stayId == input.stayId && it.date == input.date }
            ?: unavailable()
        return night.copy(
            rate = input.rate, blocked = input.blocked, luggageFrom = input.luggageFrom,
            checkInFrom = input.checkInFrom, updated = localDay(now).toString(),
        ).also { edits[it.stayId + it.date] = it }
    }

    private fun unavailable(): Nothing = throw BookingError("These dates are no longer available.")
    private fun localDay(now: Long) = Instant.ofEpochMilli(now).atZone(destinationZone).toLocalDate()

    companion object {
        /** A past stay makes the one-review workflow reachable on the first run. */
        fun withExample(): PracticeBook {
            val first = today().minusDays(4)
            val plan = SearchPlan(first.toString(), first.plusDays(2).toString())
            val offer = requireNotNull(plan.offer("market", sampleCalendar(first)))
            val id = "example-stay"
            val past = Trip(id, "demo-guest", offer, 6, Status.COMPLETED, cutoff(plan.checkIn, 0) - 86_400_000, cutoff(plan.checkIn, 0))
            return PracticeBook(trips = mutableMapOf(id to past))
        }
    }
}
