package dev.namsyntax.twomornings.booking

data class JourneyState(
    val mode: Mode = Mode.PRACTICE,
    val account: Account? = null,
    val calendar: List<Night> = emptyList(),
    val quote: Quote? = null,
    val trips: List<Trip> = emptyList(),
    val inbox: List<Trip> = emptyList(),
    val busy: Boolean = false,
    val offline: Boolean = false,
    val sandbox: Boolean = true,
    val syncedAt: Long? = null,
    val error: String? = null,
)
