package dev.namsyntax.twomornings.model

/** Hours are local to the stay on the arrival date. */
data class ArrivalPlan(
    val luggageFrom: Int,
    val checkInFrom: Int,
    val access: String,
) {
    fun luggageWaitHours(hour: Int): Int = (luggageFrom - hour).coerceAtLeast(0)

    fun canStoreLuggage(hour: Int): Boolean = hour >= luggageFrom

    fun canCheckIn(hour: Int): Boolean = hour >= checkInFrom
}
