package dev.namsyntax.twomornings.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import dev.namsyntax.twomornings.R
import dev.namsyntax.twomornings.booking.Offer
import dev.namsyntax.twomornings.booking.Preference
import dev.namsyntax.twomornings.booking.SearchPlan
import dev.namsyntax.twomornings.booking.cutoff
import dev.namsyntax.twomornings.booking.offer
import dev.namsyntax.twomornings.booking.valid
import dev.namsyntax.twomornings.booking.weekend
import dev.namsyntax.twomornings.designsystem.Wordmark
import dev.namsyntax.twomornings.explore.ExploreUiState
import dev.namsyntax.twomornings.model.StayType
import java.time.LocalDate

@Composable
internal fun Explore(
    state: ExploreUiState,
    grid: LazyGridState,
    onQuery: (String) -> Unit,
    onCategory: (StayType?) -> Unit,
    onOpen: (String) -> Unit,
    onSave: (String) -> Unit,
    onSavedTab: (Boolean) -> Unit,
    onPlan: (SearchPlan) -> Unit,
    onRefresh: () -> Unit,
    onHour: (Int) -> Unit,
) {
    val focus = LocalFocusManager.current
    val search = rememberTextFieldState(initialText = state.query)
    LaunchedEffect(search) {
        snapshotFlow { search.text.toString() }.collect(onQuery)
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(318.dp),
        state = grid,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 30.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier = Modifier.fillMaxSize().testTag("stay-grid"),
    ) {
        item(key = "toolbar", span = { GridItemSpan(maxLineSpan) }) {
            if (state.savedTab) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        RoundButton(
                            R.drawable.ic_back, stringResource(R.string.back), { onSavedTab(false) },
                            background = MaterialTheme.colorScheme.primaryContainer,
                        )
                        Text(
                            stringResource(R.string.saved_heading),
                            style = MaterialTheme.typography.headlineLarge,
                            modifier = Modifier.semantics { heading() },
                        )
                    }
                    if (state.stays.isNotEmpty()) {
                        TripSummary(state.plan, state.arrivalHour, onPlan, onHour)
                        SavedComparison(state, onOpen)
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Wordmark(Modifier.weight(1f))
                        Box {
                            RoundButton(
                                R.drawable.ic_heart, stringResource(R.string.saved_heading),
                                { onSavedTab(true) }, background = MaterialTheme.colorScheme.primaryContainer,
                            )
                            if (state.savedIds.isNotEmpty()) {
                                Box(
                                    Modifier.align(Alignment.TopEnd).defaultMinSize(minWidth = 19.dp, minHeight = 19.dp)
                                        .background(MaterialTheme.colorScheme.secondary, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        state.savedIds.size.toString(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondary,
                                    )
                                }
                            }
                        }
                    }
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val changeType: (StayType?) -> Unit = {
                            focus.clearFocus()
                            onCategory(it)
                        }
                        if (maxWidth.value / LocalDensity.current.fontScale >= 740) {
                            Row(horizontalArrangement = Arrangement.spacedBy(40.dp)) {
                                Box(Modifier.weight(1f)) { Welcome() }
                                Column(Modifier.weight(1.15f), Arrangement.spacedBy(8.dp)) {
                                    StaySearch(search)
                                    TripSummary(state.plan, state.arrivalHour, onPlan, onHour, exploring = true)
                                    Categories(state.category, changeType)
                                }
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Welcome()
                                StaySearch(search)
                                TripSummary(state.plan, state.arrivalHour, onPlan, onHour, exploring = true)
                                Categories(state.category, changeType)
                            }
                        }
                    }
                }
            }
        }
        if (state.loading || state.offline) {
            item(key = "connection", span = { GridItemSpan(maxLineSpan) }) {
                if (state.loading) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                } else {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(R.string.guest_cached),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        TextButton(onClick = onRefresh) { Text(stringResource(R.string.guest_retry)) }
                    }
                }
            }
        }
        if (state.stays.isEmpty() && !state.loading) {
            item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                EmptyList(state, onPlan) {
                    focus.clearFocus()
                    if (state.savedTab) onSavedTab(false) else {
                        search.clearText()
                        onCategory(null)
                        onHour(6)
                        onPlan(weekend())
                    }
                }
            }
        }
        items(state.stays, key = { it.id }) { stay ->
            StayCard(
                stay, stay.id in state.savedIds,
                state.requestableOffer(stay.id),
                state.arrivalHour,
                onClick = { onOpen(stay.id) },
                onSave = { onSave(stay.id) },
                modifier = Modifier.animateItem(),
            )
        }
        if (state.stays.isNotEmpty()) {
            item(key = "disclaimer", span = { GridItemSpan(maxLineSpan) }) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        stringResource(R.string.demo_footer),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}

@Composable
private fun Welcome() {
    val slogan = stringResource(R.string.slogan)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val scale = LocalDensity.current.fontScale
        if (maxWidth.value / scale >= 300) {
            Icon(
                painterResource(R.drawable.sunrise), null,
                Modifier.align(Alignment.TopEnd).width(116.dp).height(45.dp),
                tint = androidx.compose.ui.graphics.Color.Unspecified,
            )
        }
        Text(
            text = buildAnnotatedString {
                append(slogan)
                addStyle(SpanStyle(fontStyle = FontStyle.Italic), slogan.indexOf('\n') + 1, slogan.length)
            },
            modifier = Modifier.semantics { heading() },
            style = if (maxWidth < 335.dp) MaterialTheme.typography.headlineLarge
                else MaterialTheme.typography.displaySmall,
        )
    }
}

@Composable
private fun StaySearch(search: TextFieldState) {
    val focus = LocalFocusManager.current
    val colors = MaterialTheme.colorScheme
    val hint = stringResource(R.string.search_hint)
    Surface(
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, colors.outlineVariant),
        color = colors.surfaceContainerLow,
    ) {
        BasicTextField(
            state = search,
            lineLimits = TextFieldLineLimits.SingleLine,
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.onSurface),
            cursorBrush = SolidColor(colors.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            onKeyboardAction = { focus.clearFocus() },
            modifier = Modifier.fillMaxWidth().testTag("stay-search").semantics { contentDescription = hint },
            decorator = { input ->
                Row(
                    Modifier.heightIn(min = 54.dp).padding(start = 16.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(painterResource(R.drawable.ic_search), null, Modifier.size(21.dp), colors.primary)
                    Box(Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 12.dp)) {
                        if (search.text.isEmpty()) {
                            Text(hint, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                        }
                        input()
                    }
                    if (search.text.isNotEmpty()) {
                        IconButton(onClick = { search.clearText() }) {
                            Icon(painterResource(R.drawable.ic_close), stringResource(R.string.clear_search))
                        }
                    }
                }
            },
        )
    }
}

@Composable
private fun Categories(selected: StayType?, onChoose: (StayType?) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (type in listOf(null) + StayType.entries) {
            val active = type == selected
            val fill by animateColorAsState(if (active) colors.primary else colors.surface, label = "Filter")
            val ink by animateColorAsState(if (active) colors.onPrimary else colors.onSurface, label = "Label")
            Box(
                Modifier.heightIn(min = 48.dp).clip(CircleShape)
                    .selectable(active, role = Role.RadioButton) { onChoose(type) },
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    color = fill,
                    contentColor = ink,
                    shape = CircleShape,
                    border = if (active) null else BorderStroke(1.dp, colors.outlineVariant),
                ) {
                    Text(
                        type?.label ?: stringResource(R.string.all),
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyList(state: ExploreUiState, onPlan: (SearchPlan) -> Unit, onAction: () -> Unit) {
    val saved = state.savedTab
    Column(
        Modifier.fillMaxWidth().padding(vertical = 48.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(13.dp),
    ) {
        Icon(
            painterResource(if (saved) R.drawable.ic_heart else R.drawable.ic_search),
            null, Modifier.size(40.dp), MaterialTheme.colorScheme.secondary,
        )
        Text(
            stringResource(if (saved) R.string.no_saved else R.string.no_results),
            style = MaterialTheme.typography.headlineMedium,
        )
        Text(
            stringResource(if (saved) R.string.empty_saved_tip else R.string.no_results_tip),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        if (!saved && state.query.isBlank() && state.category == null && state.plan.preference == Preference.ANY) {
            val cheapest = state.catalog.mapNotNull { state.requestableOffer(it.id) }.minOfOrNull { it.total }
            if (cheapest != null && state.plan.budget in 1L until cheapest) {
                OutlinedButton(onClick = { onPlan(state.plan.copy(budget = cheapest)) }) {
                    Text(stringResource(R.string.guest_raise_budget, price(cheapest)))
                }
            } else if (cheapest == null && !state.offline) {
                val alternative = androidx.compose.runtime.remember(state.plan, state.calendar, state.catalog) {
                    state.nextAvailableDates()
                }
                if (alternative != null) {
                    OutlinedButton(onClick = { onPlan(alternative) }) {
                        Text(stringResource(R.string.guest_try_dates, guestDates(alternative.checkIn, alternative.checkOut)))
                    }
                }
            }
        }
        Button(onClick = onAction, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(if (saved) R.string.browse else R.string.reset))
        }
    }
}

// Shift both dates together so that price and capacity still cover the same trip.
private fun ExploreUiState.nextAvailableDates(): SearchPlan? {
    val start = LocalDate.parse(plan.checkIn)
    val end = LocalDate.parse(plan.checkOut)
    for (days in 1L..14L) {
        val candidate = plan.copy(checkIn = start.plusDays(days).toString(), checkOut = end.plusDays(days).toString())
        if (!candidate.valid()) break
        if (catalog.any { stay ->
                val offer = candidate.offer(stay.id, calendar)
                offer != null && (candidate.budget == 0L || offer.total <= candidate.budget)
            }
        ) return candidate
    }
    return null
}

// Saved places remain visible even when check-in has passed.
internal fun ExploreUiState.requestableOffer(stayId: String): Offer? =
    plan.offer(stayId, calendar)?.takeIf { offer ->
        cutoff(plan.checkIn, offer.nights.first().checkInFrom) > System.currentTimeMillis()
    }
