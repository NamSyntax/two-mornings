package dev.namsyntax.twomornings.explore

import dev.namsyntax.twomornings.model.Stay
import dev.namsyntax.twomornings.model.StayType

data class ExploreUiState(
    val query: String,
    val category: StayType?,
    val savedTab: Boolean,
    val savedIds: Set<String>,
    val arrivalHour: Int,
    val stays: List<Stay>,
    val selectedStay: Stay?,
)
