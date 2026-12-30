package dev.namsyntax.twomornings

import androidx.lifecycle.SavedStateHandle
import dev.namsyntax.twomornings.explore.ExploreViewModel
import dev.namsyntax.twomornings.model.StayType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExploreViewModelTest {
    private val handle = SavedStateHandle()
    private val viewModel = ExploreViewModel(handle)
    private val state get() = viewModel.uiState.value
    private val visibleIds get() = state.stays.map { it.id }

    @Test
    fun startsWithAllThreeStaysAndAnEarlyArrival() {
        assertEquals(listOf("pine", "market", "garden"), visibleIds)
        assertEquals(6, state.arrivalHour)
        assertNull(state.category)
        assertNull(state.selectedStay)
        assertFalse(state.savedTab)
        assertTrue(state.savedIds.isEmpty())
    }

    @Test
    fun searchesNamesAndAreasWithoutCaseOrAccentSensitivity() {
        viewModel.setQuery("  VerAnda  ")
        assertEquals(listOf("pine"), visibleIds)
        viewModel.setQuery("cam ly")
        assertEquals(listOf("garden"), visibleIds)
        viewModel.setQuery("da lat")
        assertEquals(3, visibleIds.size)
        viewModel.setQuery("Đà Lạt")
        assertEquals(3, visibleIds.size)
    }

    @Test
    fun combinesCategoryAndSearchAndAllowsResettingToAll() {
        viewModel.setCategory(StayType.ENTIRE_HOME)
        assertEquals(listOf("garden"), visibleIds)
        viewModel.setQuery("central")
        assertTrue(visibleIds.isEmpty())
        viewModel.setCategory(StayType.HOTEL)
        assertEquals(listOf("market"), visibleIds)
        viewModel.setQuery("")
        viewModel.setCategory(StayType.HOMESTAY)
        assertEquals(listOf("pine"), visibleIds)
        viewModel.setCategory(null)
        assertEquals(3, visibleIds.size)
    }

    @Test
    fun savedTabIgnoresExploreFiltersAndPreservesThemOnReturn() {
        viewModel.toggleSaved("market")
        viewModel.setQuery("pine")
        viewModel.setCategory(StayType.HOMESTAY)
        viewModel.setSavedTab(true)
        assertEquals(listOf("market"), visibleIds)
        viewModel.selectStay("market")
        viewModel.toggleSaved("market")
        assertTrue(visibleIds.isEmpty())
        assertEquals("market", state.selectedStay?.id)
        viewModel.selectStay(null)
        assertNull(state.selectedStay)
        viewModel.setSavedTab(false)
        assertEquals(listOf("pine"), visibleIds)
        assertEquals("pine", state.query)
        assertEquals(StayType.HOMESTAY, state.category)
    }

    @Test
    fun changingArrivalHourUpdatesThePlanForTheSelectedStay() {
        viewModel.selectStay("pine")
        viewModel.setArrivalHour(5)
        assertEquals(1, state.selectedStay!!.arrival.luggageWaitHours(state.arrivalHour))
        viewModel.setArrivalHour(14)
        assertTrue(state.selectedStay!!.arrival.canCheckIn(state.arrivalHour))
    }

    @Test
    fun recreatesTheSelectedStayAndFiltersFromSavedValues() {
        viewModel.setQuery("market")
        viewModel.setCategory(StayType.HOTEL)
        viewModel.toggleSaved("garden")
        viewModel.toggleSaved("pine")
        viewModel.setSavedTab(true)
        viewModel.selectStay("garden")
        viewModel.setArrivalHour(5)

        val snapshot = handle.keys().associateWith { handle.get<Any?>(it) }
        val restored = ExploreViewModel(SavedStateHandle(snapshot))
        assertEquals(state, restored.uiState.value)
    }
}
