package dev.namsyntax.twomornings.booking

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.time.temporal.ChronoUnit

val destinationZone: ZoneId = ZoneId.of("Asia/Ho_Chi_Minh")

fun today(): LocalDate = LocalDate.now(destinationZone)

fun cutoff(date: String, hour: Int): Long =
    LocalDate.parse(date).atTime(hour, 0).atZone(destinationZone).toInstant().toEpochMilli()

fun weekend(): SearchPlan {
    val friday = today().with(TemporalAdjusters.next(DayOfWeek.FRIDAY))
    return SearchPlan(friday.toString(), friday.plusDays(2).toString())
}

data class Property(
    val id: String,
    val rooms: Int,
    val capacity: Int,
    val fee: Long,
    val bathroom: String,
    val weekday: Long,
    val saturday: Long,
    val luggage: Int,
    val checkIn: Int,
)

val properties = listOf(
    Property("pine", 1, 2, 80_000, "Private · en suite", 780_000, 820_000, 6, 14),
    Property("market", 3, 2, 0, "Private bathroom", 720_000, 760_000, 8, 13),
    Property("garden", 1, 5, 100_000, "Private · whole home", 900_000, 960_000, 7, 14),
)

fun property(id: String): Property = properties.first { it.id == id }

fun defaultNight(stayId: String, date: LocalDate): Night {
    val stay = property(stayId)
    val rate = if (date.dayOfWeek == DayOfWeek.SATURDAY) stay.saturday else stay.weekday
    return Night(stay.id, date.toString(), rate, stay.rooms, false, stay.luggage, stay.checkIn, today().toString())
}

fun NightEdit.valid(): Boolean = rate in 10_000L..100_000_000L &&
    checkInFrom in 0..23 && luggageFrom in 0..checkInFrom

fun ReviewInput.valid(): Boolean = stars in 1..5 && comment.length <= 500

fun SearchPlan.valid(start: LocalDate = today()): Boolean = runCatching {
    val first = LocalDate.parse(checkIn)
    val last = LocalDate.parse(checkOut)
    first >= start && last <= start.plusDays(180) && ChronoUnit.DAYS.between(first, last) in 1..14 &&
        rooms in 1..3 && guests in rooms..6 && budget >= 0
}.getOrDefault(false)

/** Each calendar row represents a single property-local night. Checkout consumes no inventory. */
fun SearchPlan.offer(stayId: String, calendar: List<Night>): Offer? {
    val property = properties.find { it.id == stayId } ?: return null
    if (rooms !in 1..property.rooms || guests !in rooms..minOf(6, rooms * property.capacity)) return null
    val first = runCatching { LocalDate.parse(checkIn) }.getOrNull() ?: return null
    val end = runCatching { LocalDate.parse(checkOut) }.getOrNull() ?: return null
    val length = ChronoUnit.DAYS.between(first, end)
    if (length !in 1..14) return null
    val nights = calendar.filter { it.stayId == stayId && it.date >= checkIn && it.date < checkOut }
        .sortedBy { it.date }
    if (length.toInt() != nights.size || nights.withIndex().any { (index, night) ->
            night.date != first.plusDays(index.toLong()).toString() ||
                night.blocked || night.remaining < rooms || night.rate !in 10_000L..100_000_000L
        }
    ) return null
    val fee = property.fee * rooms
    return Offer(stayId, this, nights, fee, nights.sumOf { it.rate } * rooms + fee)
}
