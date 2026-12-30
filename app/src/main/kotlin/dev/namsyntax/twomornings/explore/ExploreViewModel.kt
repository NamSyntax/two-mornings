package dev.namsyntax.twomornings.explore

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import dev.namsyntax.twomornings.data.DemoStayRepository
import dev.namsyntax.twomornings.data.StayRepository
import dev.namsyntax.twomornings.model.StayType
import dev.namsyntax.twomornings.booking.*
import kotlinx.serialization.json.Json
import java.text.Normalizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class ExploreViewModel @JvmOverloads constructor(
    private val savedStateHandle: SavedStateHandle,
    repository: StayRepository = DemoStayRepository,
) : ViewModel() {
    private val catalog = repository.getStays()
    private var calendar = sampleCalendar()
    private var sandbox = true
    private var offline = false
    private var loading = false
    private var plan = savedStateHandle.get<String>(PLAN)?.let { Json.decodeFromString<SearchPlan>(it) }
        ?.takeIf { it.valid() } ?: weekend()
    private val mutableState = MutableStateFlow(readState())
    val uiState: StateFlow<ExploreUiState> = mutableState.asStateFlow()

    fun setPlan(value: SearchPlan) {
        if (!value.valid()) return
        plan = value
        update(PLAN, Json.encodeToString(value))
    }

    fun inventory(nights: List<Night>, practice: Boolean, stale: Boolean, fetching: Boolean) {
        calendar = nights
        sandbox = practice
        offline = stale
        loading = fetching
        if (!plan.valid()) setPlan(weekend())
        mutableState.value = readState()
    }

    fun restoreFavorites(ids: Set<String>) = update(SAVED_IDS, ArrayList(ids))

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
        val hour = savedStateHandle.get<Int>(ARRIVAL_HOUR) ?: 6
        val visible = if (savedTab) {
            catalog.filter { it.id in savedIds }
        } else {
            catalog.filter { stay ->
                val offer = plan.offer(stay.id, calendar) ?: return@filter false
                if (cutoff(plan.checkIn, offer.nights.first().checkInFrom) <= System.currentTimeMillis()) return@filter false
                val preferred = when (plan.preference) {
                    Preference.ANY -> true
                    Preference.FOREST -> stay.setting == "Pine forest"
                    Preference.EARLY_BAGS -> offer.nights.first().luggageFrom <= hour
                }
                preferred && (plan.budget == 0L || offer.total <= plan.budget) &&
                    (category == null || stay.type == category) &&
                    (search in stay.name.searchKey() || search in stay.area.searchKey())
            }
        }
        return ExploreUiState(
            query = query,
            category = category,
            savedTab = savedTab,
            savedIds = savedIds,
            arrivalHour = hour,
            catalog = catalog,
            calendar = calendar,
            sandbox = sandbox,
            offline = offline,
            loading = loading,
            plan = plan,
            stays = visible,
            selectedStay = catalog.find { it.id == selectedId },
        )
    }

    private companion object {
        const val PLAN = "plan"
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
