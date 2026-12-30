package dev.namsyntax.twomornings.model

import dev.namsyntax.twomornings.booking.property

enum class StayType(val label: String) {
    HOMESTAY("Homestay"),
    HOTEL("Hotel"),
    ENTIRE_HOME("Entire home"),
}

/** Catalog copy is independent of the offer for a particular trip. */
data class Stay(
    val id: String,
    val name: String,
    val type: StayType,
    val area: String,
    val setting: String,
    val description: String,
    val access: String,
) {
    val arrival: ArrivalPlan
        get() = property(id).let { ArrivalPlan(it.luggage, it.checkIn, access) }
}
