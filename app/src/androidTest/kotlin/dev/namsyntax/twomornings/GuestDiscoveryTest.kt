package dev.namsyntax.twomornings

import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.namsyntax.twomornings.booking.weekend
import dev.namsyntax.twomornings.designsystem.TwoMorningsTheme
import dev.namsyntax.twomornings.explore.ExploreViewModel
import dev.namsyntax.twomornings.ui.Explore
import dev.namsyntax.twomornings.ui.StayDetail
import java.time.LocalDate
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GuestDiscoveryTest {
    @get:Rule
    val compose = createComposeRule()

    // Isolate each search from the device's persisted favorites and booking history.
    private fun showCatalog(configure: ExploreViewModel.() -> Unit = {}) {
        compose.setContent {
            val model = remember { ExploreViewModel(SavedStateHandle()).apply(configure) }
            TwoMorningsTheme {
                val state = model.uiState.collectAsState().value
                val stay = state.selectedStay
                if (stay == null) {
                    Explore(
                        state, rememberLazyGridState(), model::setQuery, model::setCategory,
                        model::selectStay, model::toggleSaved, model::setSavedTab, model::setPlan, {}, model::setArrivalHour,
                    )
                } else {
                    StayDetail(
                        stay, stay.id in state.savedIds, state.arrivalHour, model::setArrivalHour,
                        { model.toggleSaved(stay.id) }, { model.selectStay(null) }, state, {}, model::setPlan,
                    )
                }
            }
        }
    }

    @Test
    fun weekendShortcutAndTwoRoomsUpdateTheTotal() {
        showCatalog {
            val monday = LocalDate.parse(weekend().checkIn).plusDays(3)
            setPlan(weekend().copy(checkIn = monday.toString(), checkOut = monday.plusDays(1).toString(), guests = 1))
        }
        compose.onNodeWithTag("edit-plan").performClick()
        compose.onNodeWithTag("choose-dates").performScrollTo().performClick()
        compose.onNodeWithText("Next weekend").performClick()
        compose.onNodeWithTag("use-dates").performClick()
        compose.onNodeWithContentDescription("More guests").performScrollTo().performClick()
        compose.onNodeWithContentDescription("More rooms").performScrollTo().performClick()
        compose.onNodeWithTag("apply-plan").performClick()
        compose.onNodeWithText("Pine Veranda").assertDoesNotExist()
        compose.onNodeWithText("Market House").performClick()
        compose.onNodeWithText("2,960,000 ₫").assertExists()
    }

    @Test
    fun overBudgetGuestCanAcceptTheLowestAvailableTotal() {
        showCatalog()
        compose.onNodeWithTag("edit-plan").performClick()
        compose.onNodeWithTag("trip-budget").performScrollTo().performTextReplacement("1000000")
        compose.onNodeWithTag("apply-plan").performClick()
        compose.onNodeWithText("No stays found").assertExists()
        compose.onNodeWithText("Raise budget to 1,480,000 ₫").performScrollTo().performClick()
        compose.onNodeWithText("Market House").assertExists()
        compose.onNodeWithText("Pine Veranda").assertDoesNotExist()
    }

    @Test
    fun compareTwoSavedStaysAndOpenTheLessExpensiveOne() {
        showCatalog {
            toggleSaved("pine")
            toggleSaved("market")
            setSavedTab(true)
        }
        compose.onNodeWithTag("compare-stays").performClick()
        compose.onNodeWithText("Market House saves you 200,000 ₫ for this trip.").assertIsDisplayed()
        compose.onNodeWithText("View Market House").performScrollTo().performClick()
        compose.onNodeWithText("Wait 2 hours for bag drop").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun earlyBagDropUsesTheGuestsChosenHourAndCanBeReset() {
        showCatalog()
        compose.onNodeWithTag("edit-plan").performClick()
        compose.onNodeWithText("5 AM").performScrollTo().performClick()
        compose.onNodeWithText("Bag drop by 5 AM").performScrollTo().performClick()
        compose.onNodeWithTag("apply-plan").performClick()
        compose.onNodeWithText("No stays found").assertExists()
        compose.onNodeWithText("Clear filters").performScrollTo().performClick()
        compose.onNodeWithText("Pine Veranda").assertExists()
    }

    @Test
    fun offlineRatesCanBeInspectedButCannotBeBooked() {
        showCatalog {
            inventory(uiState.value.calendar, practice = false, stale = true, fetching = false)
            selectStay("pine")
        }
        compose.onNodeWithTag("request-stay").assertIsNotEnabled()
        compose.onNodeWithText("Price details").performClick()
        compose.onNodeWithText("80,000 ₫").assertIsDisplayed()
    }
}
