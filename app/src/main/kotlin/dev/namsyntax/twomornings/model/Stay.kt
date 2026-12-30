package dev.namsyntax.twomornings.model

enum class StayType(val label: String) {
    HOMESTAY("Homestay"),
    HOTEL("Hotel"),
    ENTIRE_HOME("Entire home"),
}

/** A two-night offer for two guests. All prices are in VND and include tax. */
data class Stay(
    val id: String,
    val name: String,
    val type: StayType,
    val area: String,
    val setting: String,
    val description: String,
    val arrival: ArrivalPlan,
    val firstNight: Long,
    val secondNight: Long,
    val serviceFee: Long,
) {
    val totalPrice: Long get() = firstNight + secondNight + serviceFee
}
