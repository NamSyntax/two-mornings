package dev.namsyntax.twomornings.explore

import dev.namsyntax.twomornings.booking.Night
import dev.namsyntax.twomornings.booking.SearchPlan
import dev.namsyntax.twomornings.model.Stay
import dev.namsyntax.twomornings.model.StayType

data class ExploreUiState(
    val plan: SearchPlan,
    val calendar: List<Night>,
    val catalog: List<Stay>,
    val sandbox: Boolean,
    val offline: Boolean,
    val loading: Boolean,
    val query: String,
    val category: StayType?,
    val savedTab: Boolean,
    val savedIds: Set<String>,
    val arrivalHour: Int,
    val stays: List<Stay>,
    val selectedStay: Stay?,
)
