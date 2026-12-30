package dev.namsyntax.twomornings

import dev.namsyntax.twomornings.booking.*
import java.time.LocalDate
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class PracticeBookTest {
    private val guest = Account("guest")
    private val host = Account("host", listOf("pine"))
    private val ledger = PracticeBook()
    private val friday = LocalDate.of(2030, 1, 11)
    private val plan = SearchPlan(friday.toString(), friday.plusDays(2).toString())
    private val now = cutoff(friday.minusDays(3).toString(), 8)
    private fun quote(user: Account = guest) = ledger.quote(user, QuoteInput("pine", plan, 6), now)
    private fun stock() = ledger.snapshot(guest, now).calendar.filter { it.stayId == "pine" }
        .filter { it.date in plan.checkIn..plan.checkOut }.map { it.remaining }

    @Test
    fun persistedRequestsDoNotDuplicateAfterRestart() {
        val input = RequestInput(quote().id, "attempt")
        val trip = ledger.request(guest, input, now)
        val restored = Json.decodeFromString<PracticeBook>(Json.encodeToString(ledger))
        assertEquals(trip, restored.request(guest, input, now + 10))
        assertEquals(listOf(trip), restored.snapshot(guest, now).trips)
        assertTrue(restored.snapshot(Account("different"), now).trips.isEmpty())
        assertTrue(restored.snapshot(guest, now).inbox.isEmpty())
        assertEquals(listOf(trip), restored.snapshot(host, now).inbox)
    }

    @Test
    fun onlyConfirmationConsumesTheNightsAndOnlyTheGuestCanCancel() {
        val other = Account("other")
        val one = ledger.request(guest, RequestInput(quote().id, "one"), now)
        val two = ledger.request(other, RequestInput(quote(other).id, "two"), now)
        assertEquals(listOf(1, 1, 1), stock())
        assertThrows(BookingError::class.java) { ledger.action(guest, one.id, "approve", now) }
        ledger.action(host, one.id, "approve", now)
        assertEquals(listOf(0, 0, 1), stock())
        assertThrows(BookingError::class.java) { ledger.action(host, two.id, "approve", now) }
        assertThrows(BookingError::class.java) { ledger.action(other, one.id, "cancel", now) }
        ledger.action(guest, one.id, "cancel", now)
        assertEquals(listOf(1, 1, 1), stock())
        assertThrows(BookingError::class.java) { ledger.action(guest, one.id, "cancel", now) }
        assertEquals(listOf(1, 1, 1), stock())
    }

    @Test
    fun changedPriceRequiresConsentButAnAcceptedPriceSurvivesSubsequentEdits() {
        val old = quote()
        val edit = NightEdit("pine", plan.checkIn, 950_000, false, 7, 14)
        ledger.edit(host, edit, now)
        assertThrows(BookingError::class.java) { ledger.request(guest, RequestInput(old.id, "old"), now) }
        val revised = quote()
        val trip = ledger.request(guest, RequestInput(revised.id, "new"), now)
        ledger.edit(host, edit.copy(rate = 980_000), now)
        val accepted = ledger.action(host, trip.id, "approve", now)
        assertEquals(1_850_000L, accepted.offer.total)
        assertEquals(7, accepted.offer.nights.first().luggageFrom)
    }

    @Test
    fun expiryAndCheckoutUseThePropertyClock() {
        val quote = quote()
        assertThrows(BookingError::class.java) {
            ledger.request(guest, RequestInput(quote.id, "late"), quote.expiresAt)
        }
        val pending = ledger.request(guest, RequestInput(quote().id, "pending"), now)
        val booked = ledger.request(guest, RequestInput(quote().id, "booked"), now)
        ledger.action(host, booked.id, "approve", now)
        ledger.advance(pending.deadline)
        assertEquals(Status.EXPIRED, ledger.snapshot(guest, pending.deadline).trips.single { it.id == pending.id }.status)
        assertThrows(BookingError::class.java) { ledger.action(guest, booked.id, "cancel", cutoff(plan.checkIn, 0)) }
        val feedback = ReviewInput(5, true, "Luggage storage opened on time.")
        assertThrows(BookingError::class.java) { ledger.review(guest, booked.id, feedback) }
        ledger.advance(cutoff(plan.checkOut, 12))
        assertEquals(feedback, ledger.review(guest, booked.id, feedback).review)
        assertThrows(BookingError::class.java) { ledger.review(guest, booked.id, feedback) }
    }
}
