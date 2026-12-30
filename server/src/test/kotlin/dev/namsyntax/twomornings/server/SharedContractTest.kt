package dev.namsyntax.twomornings.server

import dev.namsyntax.twomornings.booking.*
import java.time.Instant
import java.time.LocalDate
import kotlin.test.*
import kotlinx.serialization.json.*

internal class SharedContractTest {
    private val friday = LocalDate.of(2030, 1, 11)
    private val plan = SearchPlan(friday.toString(), friday.plusDays(2).toString())

    @Test
    fun offerCalculationsMatchTheGuestFacingWeekendPricesRegardlessOfInputOrder() {
        val calendar = properties.flatMap { property ->
            listOf(defaultNight(property.id, friday.plusDays(1)), defaultNight(property.id, friday))
        }
        val pine = assertNotNull(plan.offer("pine", calendar))
        val market = assertNotNull(plan.offer("market", calendar))
        assertEquals(listOf(780_000L, 820_000L), pine.nights.map { it.rate })
        assertEquals(80_000L, pine.fee)
        assertEquals(1_680_000L, pine.total)
        assertEquals(1_480_000L, market.total)
    }

    @Test
    fun aQuoteCarriesTaxPaymentAndLocalCancellationTerms() {
        val nights = listOf(defaultNight("pine", friday), defaultNight("pine", friday.plusDays(1)))
        val offer = assertNotNull(plan.offer("pine", nights))
        val quote = Quote("quote-id", offer, 6, cutoff(plan.checkIn, 5))
        val wire = Json { encodeDefaults = true }
        val fields = wire.encodeToJsonElement(quote).jsonObject
        assertTrue(fields.getValue("payAtProperty").jsonPrimitive.boolean)
        assertTrue(fields.getValue("taxesIncluded").jsonPrimitive.boolean)
        val midnight = Instant.parse("2030-01-10T17:00:00Z").toEpochMilli()
        assertEquals(midnight, fields.getValue("cancelBefore").jsonPrimitive.long)
        val compact = JsonObject(fields - setOf("payAtProperty", "taxesIncluded", "cancelBefore"))
        assertEquals(quote, Json.decodeFromJsonElement<Quote>(compact))
    }

    @Test
    fun duplicateNightsCannotSubstituteForARequiredDate() {
        val duplicate = defaultNight("market", friday)
        assertNull(plan.offer("market", listOf(duplicate, duplicate)))
        val checkout = defaultNight("market", LocalDate.parse(plan.checkOut))
        assertNull(plan.offer("market", listOf(duplicate, checkout)))
    }

    @Test
    fun pricesAboveTheSignedIntLimitRoundTripAsWholeVnd() {
        val dates = plan.copy(checkOut = friday.plusDays(14).toString(), guests = 6, rooms = 3)
        val calendar = List(14) { offset ->
            defaultNight("market", friday.plusDays(offset.toLong())).copy(rate = 100_000_000L)
        }
        val offer = assertNotNull(dates.offer("market", calendar))
        assertEquals(4_200_000_000L, offer.total)
        assertEquals(offer, Json.decodeFromString<Offer>(Json.encodeToString(offer)))
    }
}
