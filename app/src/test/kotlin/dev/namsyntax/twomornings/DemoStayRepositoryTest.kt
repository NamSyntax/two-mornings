package dev.namsyntax.twomornings

import dev.namsyntax.twomornings.booking.offer
import dev.namsyntax.twomornings.booking.properties
import dev.namsyntax.twomornings.booking.sampleCalendar
import dev.namsyntax.twomornings.booking.weekend
import dev.namsyntax.twomornings.data.DemoStayRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DemoStayRepositoryTest {
    private val stays = DemoStayRepository.getStays()
    private val pine = stays.single { it.id == "pine" }
    private val market = stays.single { it.id == "market" }

    @Test
    fun totalsIncludeBothNightsAndOneCleaningFee() {
        assertEquals(properties.map { it.id }, stays.map { it.id })
        val calendar = sampleCalendar()
        val plan = weekend()
        val offers = stays.associate { it.id to requireNotNull(plan.offer(it.id, calendar)) }
        val pineOffer = offers.getValue("pine")
        assertEquals(listOf(780_000L, 820_000L), pineOffer.nights.map { it.rate })
        assertEquals(80_000L, pineOffer.fee)
        assertEquals(1_680_000L, pineOffer.total)
        assertEquals(0L, offers.getValue("market").fee)
        assertEquals(1_480_000L, offers.getValue("market").total)
        assertEquals(1_960_000L, offers.getValue("garden").total)
    }

    @Test
    fun luggageAndRoomAccessHaveDifferentOpeningTimes() {
        assertFalse(pine.arrival.canStoreLuggage(5))
        assertEquals(1, pine.arrival.luggageWaitHours(5))
        assertTrue(pine.arrival.canStoreLuggage(6))
        assertEquals(0, pine.arrival.luggageWaitHours(6))
        assertFalse(pine.arrival.canCheckIn(6))
        assertEquals(2, market.arrival.luggageWaitHours(6))
        assertTrue(market.arrival.canStoreLuggage(8))
        assertTrue(market.arrival.canCheckIn(13))
        assertFalse(pine.arrival.canCheckIn(13))
        assertTrue(pine.arrival.canCheckIn(14))
        assertEquals(0, pine.arrival.luggageWaitHours(14))
    }
}
