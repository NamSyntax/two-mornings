package dev.namsyntax.twomornings.server

import dev.namsyntax.twomornings.booking.*
import io.ktor.http.HttpStatusCode
import java.time.LocalDate
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.*

internal class BookingIntegrationTest : PostgresFixture() {
    @Test
    fun competingGuestsCanOnlyClaimTheLastRoomOnce() {
        val first = pending()
        val second = pending(otherGuest)
        assertEquals(listOf(1, 1), rooms())
        val results = race { index ->
            val trip = listOf(first, second)[index]
            runCatching { store.transition(hostUid, trip.id, Action.APPROVE) }
        }
        val winner = results.single { it.isSuccess }.getOrThrow()
        assertEquals(Status.CONFIRMED, winner.status)
        val error = results.single { it.isFailure }.exceptionOrNull()
        assertEquals(HttpStatusCode.Conflict, assertIs<ApiFailure>(error).status)
        assertEquals(listOf(0, 0), rooms())
        assertEquals(1, store.trips(hostUid, host = true).count { it.status == Status.CONFIRMED })
        assertEquals(2, db.transaction { query("SELECT * FROM allocations") { 1 }.size })

        val cancellations = race { store.transition(winner.guestId, winner.id, Action.CANCEL) }
        assertTrue(cancellations.all { it.status == Status.CANCELLED })
        assertEquals(listOf(1, 1), rooms())
        val transitions = db.transaction {
            query("SELECT status FROM trip_events WHERE trip_id = ?::uuid ORDER BY id", winner.id) { it.getString(1) }
        }
        assertEquals(listOf("PENDING", "CONFIRMED", "CANCELLED"), transitions)
    }

    @Test
    fun retriesAreScopedToTheCallerAndCannotChangeTheQuote() {
        val request = RequestInput(quote().id, "safe-retry")
        val results = race { store.request(guest, request) }
        assertEquals(results.first(), results.last())
        assertEquals(1, store.trips(guest).size)
        val original = results.first()
        store.transition(hostUid, original.id, Action.APPROVE)
        val retry = at(original.createdAt + 900_000).request(guest, request)
        assertEquals(original.id, retry.id)
        assertEquals(Status.CONFIRMED, retry.status)
        val another = quote(stay = "market")
        fails(HttpStatusCode.Conflict) { store.request(guest, request.copy(quoteId = another.id)) }
        fails(HttpStatusCode.NotFound) { store.request(otherGuest, request) }
        store.request(otherGuest, RequestInput(quote(otherGuest, "market").id, request.key))
        assertEquals(1, store.trips(otherGuest).size)
    }

    @Test
    fun adjacentTripsAtTheSameStayHaveIndependentIds() {
        val first = pending()
        store.transition(hostUid, first.id, Action.APPROVE)
        val second = pending(dates = plan.copy(checkIn = plan.checkOut, checkOut = friday.plusDays(3).toString()))
        store.transition(hostUid, second.id, Action.APPROVE)
        assertNotEquals(first.id, second.id)
        assertEquals(setOf(first.id, second.id), store.trips(guest).map { it.id }.toSet())
        store.transition(guest, first.id, Action.CANCEL)
        assertEquals(listOf(1, 1), rooms())
        assertEquals(0, store.calendar(plan.checkOut, 1).single { it.stayId == "pine" }.remaining)
    }

    @Test
    fun missingSecondNightPreventsBothQuotingAndPartialAllocation() {
        val trip = pending()
        db.transaction {
            execute("DELETE FROM inventory_nights WHERE unit_id = 'pine' AND night = ?", friday.plusDays(1))
        }
        store.maintain()
        fails(HttpStatusCode.Conflict) { quote() }
        fails(HttpStatusCode.Conflict) { store.transition(hostUid, trip.id, Action.APPROVE) }
        assertEquals(listOf(1), rooms())
        assertEquals(Status.PENDING, store.trips(guest).single().status)
    }

    @Test
    fun multiRoomPricingAndCapacityUseEveryNightAndThePartyBudget() {
        val dates = plan.copy(rooms = 2, guests = 4)
        val quote = quote(stay = "market", dates = dates)
        assertEquals(2_960_000L, quote.offer.total)
        fails(HttpStatusCode.Conflict) { quote(stay = "market", dates = dates.copy(guests = 5)) }
        fails(HttpStatusCode.Conflict) { quote(stay = "market", dates = dates.copy(budget = 2_959_999)) }
        fails(HttpStatusCode.BadRequest) { quote(dates = dates.copy(guests = 1)) }
        fails(HttpStatusCode.BadRequest) { quote(dates = dates.copy(checkOut = plan.checkIn)) }
        fails(HttpStatusCode.Conflict) { quote(stay = "garden", dates = dates) }
        val trip = store.request(guest, RequestInput(quote.id, "two-rooms"))
        store.transition(hostUid, trip.id, Action.APPROVE)
        assertEquals(listOf(1, 1), rooms("market"))
        store.transition(guest, trip.id, Action.CANCEL)
        assertEquals(listOf(3, 3), rooms("market"))
    }

    @Test
    fun aNewPriceOrArrivalPolicyRequiresConsentButARequestKeepsItsPrice() {
        val quote = quote()
        assertEquals(1_680_000L, quote.offer.total)
        val edit = NightEdit("pine", plan.checkIn, 800_000, false, 6, 14)
        store.edit(hostUid, edit)
        fails(HttpStatusCode.Conflict) { store.request(guest, RequestInput(quote.id, "changed-price")) }
        val updated = quote()
        store.edit(hostUid, edit.copy(luggageFrom = 7))
        fails(HttpStatusCode.Conflict) { store.request(guest, RequestInput(updated.id, "changed-policy")) }
        val trip = pending()
        store.edit(hostUid, edit.copy(rate = 1_000_000, blocked = true))
        fails(HttpStatusCode.Conflict) { store.transition(hostUid, trip.id, Action.APPROVE) }
        store.edit(hostUid, edit.copy(rate = 1_000_000))
        val confirmed = store.transition(hostUid, trip.id, Action.APPROVE)
        assertEquals(1_700_000L, confirmed.offer.total)
        assertEquals(7, confirmed.offer.nights.first().luggageFrom)
    }

    @Test
    fun theServerExpiresQuotesAndRequestsWithoutAnyActiveDevice() {
        val quote = quote()
        assertEquals(600_000L, quote.expiresAt - store.clock.millis())
        fails(HttpStatusCode.Conflict) { at(quote.expiresAt).request(guest, RequestInput(quote.id, "late")) }
        val trip = pending()
        assertEquals(86_400_000L, trip.deadline - trip.createdAt)
        at(trip.deadline).maintain()
        val status = db.transaction {
            query("SELECT status FROM trips WHERE id = ?::uuid", trip.id) { it.getString(1) }.single()
        }
        assertEquals("EXPIRED", status)
        fails(HttpStatusCode.Conflict) { at(trip.deadline).transition(hostUid, trip.id, Action.APPROVE) }
        assertEquals(listOf(1, 1), rooms())
    }

    @Test
    fun sameDayDeadlineIsCappedAtLocalCheckIn() {
        val input = QuoteInput("pine", plan, 6)
        val checkIn = cutoff(plan.checkIn, 14)
        val closeToCheckIn = at(checkIn - 60_000)
        val quote = closeToCheckIn.quote(guest, input)
        assertEquals(checkIn, quote.expiresAt)
        val trip = closeToCheckIn.request(guest, RequestInput(quote.id, "today"))
        assertEquals(checkIn, trip.deadline)
        fails(HttpStatusCode.Conflict) { at(checkIn).transition(hostUid, trip.id, Action.APPROVE) }
        fails(HttpStatusCode.Conflict) { at(checkIn).quote(guest, input) }
        assertEquals(Status.EXPIRED, at(checkIn).trips(guest).single().status)
    }

    @Test
    fun cancellationClosesAtLocalMidnightAndOnlyTheGuestCanReviewOnceAfterNoon() {
        val review = ReviewInput(5, true, "Bags were safe before breakfast.")
        val trip = pending()
        store.transition(hostUid, trip.id, Action.APPROVE)
        fails(HttpStatusCode.Conflict) { at(cutoff(plan.checkIn, 0)).transition(guest, trip.id, Action.CANCEL) }
        val noon = cutoff(plan.checkOut, 12)
        fails(HttpStatusCode.Conflict) { at(noon - 1).review(guest, trip.id, review) }
        val checkout = at(noon)
        checkout.maintain()
        fails(HttpStatusCode.Forbidden) { checkout.review(otherGuest, trip.id, review) }
        fails(HttpStatusCode.BadRequest) { checkout.review(guest, trip.id, review.copy(stars = 0)) }
        assertEquals(Status.COMPLETED, checkout.review(guest, trip.id, review).status)
        fails(HttpStatusCode.Conflict) { checkout.review(guest, trip.id, review) }
        assertEquals(review, checkout.trips(hostUid, host = true).single().review)
    }

    @Test
    fun ownerExceptionsSurviveServerRestartsAndCalendarRollsForward() {
        val edit = NightEdit("pine", plan.checkIn, 550_000L, true, 5, 13)
        val night = store.edit(hostUid, edit)
        db.initialize("demo", demoOwners, monday)
        assertEquals(night, store.calendar(plan.checkIn, 1).single { it.stayId == "pine" })
        val tomorrow = monday.plusDays(1)
        val nextDay = at(cutoff(tomorrow.toString(), 0))
        nextDay.maintain()
        assertEquals(540, nextDay.calendar(tomorrow.toString(), 180).size)
        assertFailsWith<IllegalStateException> { db.initialize("firebase:test", demoOwners, monday) }
    }

    private fun <T> race(action: (Int) -> T): List<T> {
        val pool = Executors.newFixedThreadPool(2)
        val barrier = CyclicBarrier(2)
        try {
            return List(2) { index ->
                pool.submit<T> {
                    barrier.await(5, TimeUnit.SECONDS)
                    action(index)
                }
            }.map { it.get(10, TimeUnit.SECONDS) }
        } finally {
            pool.shutdownNow()
        }
    }
}
