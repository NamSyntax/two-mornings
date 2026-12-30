package dev.namsyntax.twomornings.explore

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import dev.namsyntax.twomornings.data.DemoStayRepository
import dev.namsyntax.twomornings.data.StayRepository
import dev.namsyntax.twomornings.model.StayType
import java.text.Normalizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class ExploreViewModel @JvmOverloads constructor(
    private val savedStateHandle: SavedStateHandle,
    repository: StayRepository = DemoStayRepository,
) : ViewModel() {
    private val catalog = repository.getStays()
    private val mutableState = MutableStateFlow(readState())
    val uiState: StateFlow<ExploreUiState> = mutableState.asStateFlow()

    fun setQuery(query: String) = update(QUERY, query)

    fun setCategory(category: StayType?) = update(CATEGORY, category?.name)

    fun setArrivalHour(hour: Int) {
        require(hour in 0..23)
        update(ARRIVAL_HOUR, hour)
    }

    fun selectStay(id: String?) = update(SELECTED_ID, id)

    fun setSavedTab(showSaved: Boolean) {
        savedStateHandle.remove<String>(SELECTED_ID)
        update(SAVED_TAB, showSaved)
    }

    fun toggleSaved(id: String) {
        if (catalog.none { it.id == id }) return
        val saved = uiState.value.savedIds
        val updated = if (id in saved) saved - id else saved + id
        update(SAVED_IDS, ArrayList(updated))
    }

    private fun update(key: String, value: Any?) {
        savedStateHandle[key] = value
        mutableState.value = readState()
    }

    private fun readState(): ExploreUiState {
        val query = savedStateHandle.get<String>(QUERY).orEmpty()
        val categoryName = savedStateHandle.get<String>(CATEGORY)
        val category = StayType.entries.find { it.name == categoryName }
        val savedTab = savedStateHandle.get<Boolean>(SAVED_TAB) ?: false
        val savedIds = savedStateHandle.get<ArrayList<String>>(SAVED_IDS).orEmpty().toSet()
        val selectedId = savedStateHandle.get<String>(SELECTED_ID)
        val search = query.searchKey()
        val visible = if (savedTab) {
            catalog.filter { it.id in savedIds }
        } else {
            catalog.filter { stay ->
                (category == null || stay.type == category) &&
                    (search in stay.name.searchKey() || search in stay.area.searchKey())
            }
        }
        return ExploreUiState(
            query = query,
            category = category,
            savedTab = savedTab,
            savedIds = savedIds,
            arrivalHour = savedStateHandle.get<Int>(ARRIVAL_HOUR) ?: 6,
            stays = visible,
            selectedStay = catalog.find { it.id == selectedId },
        )
    }

    private companion object {
        const val QUERY = "query"
        const val CATEGORY = "category"
        const val ARRIVAL_HOUR = "arrivalHour"
        const val SELECTED_ID = "selectedId"
        const val SAVED_TAB = "savedTab"
        const val SAVED_IDS = "savedIds"
    }
}

private val accentsAndSpaces = Regex("[\\p{M}\\s]+")

// The Vietnamese letter D with a stroke does not decompose under NFD.
private fun String.searchKey(): String = Normalizer.normalize(lowercase(), Normalizer.Form.NFD)
    .replace('đ', 'd')
    .replace(accentsAndSpaces, "")
