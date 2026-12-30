package dev.namsyntax.twomornings.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.namsyntax.twomornings.explore.ExploreViewModel

@Composable
fun TwoMorningsApp(model: ExploreViewModel = viewModel()) {
    val state by model.uiState.collectAsStateWithLifecycle()
    val exploreList = rememberLazyGridState()
    val savedList = rememberLazyGridState()
    val focus = LocalFocusManager.current
    val goBack = {
        if (state.selectedStay != null) model.selectStay(null) else model.setSavedTab(false)
    }
    BackHandler(enabled = state.selectedStay != null || state.savedTab, onBack = goBack)

    Surface(Modifier.fillMaxSize()) {
        Box(Modifier.safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
            AnimatedContent(
                targetState = state,
                contentKey = { it.selectedStay?.id ?: if (it.savedTab) "saved" else "explore" },
                transitionSpec = {
                    val forward = targetState.selectedStay != null ||
                        (initialState.selectedStay == null && targetState.savedTab)
                    val direction = if (forward) 1 else -1
                    (fadeIn() + slideInHorizontally { direction * it / 7 }) togetherWith
                        (fadeOut() + slideOutHorizontally { -direction * it / 8 })
                },
                modifier = Modifier.widthIn(max = 1100.dp).fillMaxSize(),
                contentAlignment = Alignment.TopCenter,
                label = "Guest navigation",
            ) { screen ->
                val stay = screen.selectedStay
                if (stay != null) {
                    StayDetail(
                        stay = stay,
                        saved = stay.id in screen.savedIds,
                        arrivalHour = screen.arrivalHour,
                        onHour = model::setArrivalHour,
                        onSave = { model.toggleSaved(stay.id) },
                        onBack = goBack,
                    )
                } else {
                    Explore(
                        state = screen,
                        grid = if (screen.savedTab) savedList else exploreList,
                        onQuery = model::setQuery,
                        onCategory = model::setCategory,
                        onOpen = { focus.clearFocus(); model.selectStay(it) },
                        onSave = model::toggleSaved,
                        onSavedTab = { focus.clearFocus(); model.setSavedTab(it) },
                    )
                }
            }
        }
    }
}
