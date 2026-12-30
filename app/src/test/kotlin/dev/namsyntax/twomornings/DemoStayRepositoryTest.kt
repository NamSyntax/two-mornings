package dev.namsyntax.twomornings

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
        assertEquals(780_000L, pine.firstNight)
        assertEquals(820_000L, pine.secondNight)
        assertEquals(80_000L, pine.serviceFee)
        assertEquals(1_680_000L, pine.totalPrice)
        assertEquals(0L, market.serviceFee)
        assertEquals(1_480_000L, market.totalPrice)
        assertEquals(1_960_000L, stays.single { it.id == "garden" }.totalPrice)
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
