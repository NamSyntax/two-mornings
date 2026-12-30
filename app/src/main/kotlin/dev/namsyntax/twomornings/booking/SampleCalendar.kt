package dev.namsyntax.twomornings.booking

import java.time.LocalDate

internal fun sampleCalendar(first: LocalDate = today()): List<Night> = properties.flatMap { stay ->
    List(180) { offset -> defaultNight(stay.id, first.plusDays(offset.toLong())) }
}
