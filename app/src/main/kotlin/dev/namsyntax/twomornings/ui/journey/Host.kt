package dev.namsyntax.twomornings.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.namsyntax.twomornings.R
import dev.namsyntax.twomornings.booking.*
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun HostScreen(
    state: JourneyState,
    onRefresh: () -> Unit,
    onAccount: () -> Unit,
    onOpen: (Trip) -> Unit,
    onEdit: (NightEdit) -> Unit,
) {
    val account = state.account
    val title = stringResource(R.string.journey_host)
    if (account == null || account.properties.isEmpty()) {
        JourneyList(title, state.busy, null) {
            item {
                JourneyEmpty(
                    stringResource(R.string.journey_host_needed),
                    stringResource(if (state.sandbox) R.string.journey_host_demo else R.string.journey_host_login),
                    stringResource(R.string.journey_account), onAccount,
                )
            }
        }
        return
    }
    val owned = account.properties
    var calendar by rememberSaveable(account.id) { mutableStateOf(false) }
    var selectedStay by rememberSaveable(account.id) { mutableStateOf(owned.first()) }
    val stayId = selectedStay.takeIf { it in owned } ?: owned.first()
    val months = remember(state.calendar, stayId) {
        state.calendar.filter { it.stayId == stayId }.sortedBy { it.date }.groupBy { it.date.take(7) }
    }
    var selectedMonth by rememberSaveable { mutableIntStateOf(0) }
    val month = months.keys.elementAtOrNull(selectedMonth.coerceAtMost(months.size - 1))
    var editing by rememberSaveable(stayId) { mutableStateOf<String?>(null) }
    val pending = state.inbox.filter { it.status == Status.PENDING }.sortedBy { it.deadline }
    val history = state.inbox.filter { it.status != Status.PENDING }.sortedByDescending { it.createdAt }

    JourneyList(title, state.busy, onRefresh) {
        item(key = "switch") {
            Row(
                Modifier.fillMaxWidth().selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                for (tab in listOf(false, true)) {
                    val selected = tab == calendar
                    Surface(
                        modifier = Modifier.weight(1f).clip(MaterialTheme.shapes.medium)
                            .selectable(selected, role = Role.Tab) { calendar = tab },
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Box(Modifier.heightIn(min = 48.dp).padding(8.dp), contentAlignment = Alignment.Center) {
                            Text(
                                stringResource(if (tab) R.string.journey_calendar else R.string.journey_inbox),
                                style = MaterialTheme.typography.titleSmall,
                            )
                        }
                    }
                }
            }
        }
        syncStatus(state)
        if (calendar) {
            item(key = "property") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (owned.size == 1) JourneyHeading(journeyStays[stayId]?.name ?: stayId)
                    else FlowRow(
                        Modifier.fillMaxWidth().selectableGroup(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        for (id in owned) {
                            FilterChip(
                                selected = stayId == id, onClick = { selectedStay = id },
                                label = { Text(journeyStays[id]?.name ?: id) },
                            )
                        }
                    }
                    JourneyBody(stringResource(R.string.journey_calendar_tip))
                    if (month != null) {
                        MonthSelector(month, months.keys.first(), months.keys.last()) {
                            selectedMonth = months.keys.indexOf(month) + it
                        }
                    }
                }
            }
            if (month == null && !state.busy) {
                item { JourneyMessage(stringResource(R.string.journey_no_calendar)) }
            }
            items(months[month].orEmpty(), key = { it.stayId + it.date }) { night ->
                CalendarRow(night, state.canAct) { editing = night.date }
            }
        } else {
            if (pending.isNotEmpty()) {
                item { JourneyHeading(stringResource(R.string.journey_needs_reply)) }
                items(pending, key = { it.id }) { TripCard(it, onOpen) }
            } else if (!state.busy && state.error == null && !state.offline) {
                item { JourneyMessage(stringResource(R.string.journey_no_pending)) }
            }
            if (history.isNotEmpty()) {
                item { JourneyHeading(stringResource(R.string.journey_history)) }
                items(history, key = { it.id }) { TripCard(it, onOpen) }
            }
        }
    }
    if (calendar && editing != null) {
        val night = months[month]?.find { it.date == editing }
        if (night != null) NightEditor(night, state, onEdit) { editing = null }
    }
}

private val calendarHeading = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)

@Composable
private fun MonthSelector(month: String, first: String, last: String, onMove: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = { onMove(-1) }, enabled = month != first) {
            Icon(
                painterResource(R.drawable.ic_chevron), stringResource(R.string.journey_previous),
                Modifier.rotate(180f).size(20.dp),
            )
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            JourneyHeading(YearMonth.parse(month).format(calendarHeading))
        }
        IconButton(onClick = { onMove(1) }, enabled = month != last) {
            Icon(painterResource(R.drawable.ic_chevron), stringResource(R.string.journey_next), Modifier.size(20.dp))
        }
    }
}

@Composable
private fun CalendarRow(night: Night, enabled: Boolean, onEdit: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val availability = when {
        night.blocked -> stringResource(R.string.journey_blocked)
        night.remaining == 0 -> stringResource(R.string.journey_full)
        else -> stringResource(R.string.journey_available, night.remaining, property(night.stayId).rooms)
    }
    Row(
        Modifier.fillMaxWidth().testTag("calendar-day-" + night.date).clickable(
            enabled = enabled, role = Role.Button, onClickLabel = stringResource(R.string.journey_edit),
            onClick = onEdit,
        ),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(journeyDay(night.date), style = type.titleMedium)
                Text(price(night.rate), style = type.titleSmall)
            }
            Text(
                availability, style = type.labelMedium,
                color = if (night.blocked || night.remaining == 0) colors.secondary else colors.primary,
            )
            Text(
                stringResource(R.string.bag_and_room, time(night.luggageFrom), time(night.checkInFrom)),
                style = type.bodySmall, color = colors.onSurfaceVariant,
            )
        }
        Icon(painterResource(R.drawable.ic_chevron), null, Modifier.size(18.dp), colors.primary)
    }
    HorizontalDivider(Modifier.padding(top = 16.dp), color = colors.outlineVariant)
}

@Composable
private fun NightEditor(night: Night, state: JourneyState, onEdit: (NightEdit) -> Unit, dismiss: () -> Unit) {
    var rate by rememberSaveable(night.date) { mutableStateOf(night.rate.toString()) }
    var bags by rememberSaveable(night.date) { mutableStateOf(night.luggageFrom.toString()) }
    var checkIn by rememberSaveable(night.date) { mutableStateOf(night.checkInFrom.toString()) }
    var blocked by rememberSaveable(night.date) { mutableStateOf(night.blocked) }
    var submitted by rememberSaveable(night.date) { mutableStateOf(false) }
    val change = NightEdit(
        night.stayId, night.date, rate.toLongOrNull() ?: 0L, blocked,
        bags.toIntOrNull() ?: -1, checkIn.toIntOrNull() ?: -1,
    )
    val changed = change != NightEdit(
        night.stayId, night.date, night.rate, night.blocked, night.luggageFrom, night.checkInFrom,
    )
    LaunchedEffect(submitted, changed, state.busy) {
        if (submitted && !state.busy && !changed) dismiss()
    }
    GuestSheet(dismiss) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(13.dp),
        ) {
            Text(
                journeyStays[night.stayId]?.name ?: night.stayId,
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary,
            )
            JourneyHeading(guestDate(night.date))
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(
                    value = blocked, role = Role.Switch, enabled = !state.busy,
                    onValueChange = { blocked = it },
                ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.journey_block), Modifier.weight(1f))
                Switch(checked = blocked, onCheckedChange = null, enabled = !state.busy)
            }
            val validRate = change.rate in 10_000L..100_000_000L
            NumberField(
                stringResource(R.string.journey_price), rate, 9, state.busy, !validRate,
                Modifier.testTag("night-rate"),
            ) { rate = it }
            JourneyBody(if (validRate) price(change.rate) else stringResource(R.string.journey_rate_range))
            JourneyBody(stringResource(R.string.journey_hours))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f)) {
                    NumberField(
                        stringResource(R.string.journey_bags), bags, 2, state.busy,
                        change.luggageFrom !in 0..23,
                    ) { bags = it }
                }
                Box(Modifier.weight(1f)) {
                    NumberField(
                        stringResource(R.string.journey_checkin), checkIn, 2, state.busy,
                        change.checkInFrom !in 0..23,
                    ) { checkIn = it }
                }
            }
            if (change.luggageFrom > change.checkInFrom) {
                JourneyMessage(stringResource(R.string.journey_hours_order), warning = true)
            }
            if (state.error != null) JourneyMessage(state.error, warning = true)
            if (state.offline) JourneyMessage(stringResource(R.string.journey_offline))
            JourneyButton(stringResource(R.string.journey_save), changed && change.valid() && state.canAct) {
                submitted = true
                onEdit(change)
            }
            TextButton(onClick = dismiss, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.journey_go_back))
            }
        }
    }
}

@Composable
private fun NumberField(
    title: String, value: String, limit: Int, busy: Boolean, invalid: Boolean,
    modifier: Modifier = Modifier, onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { next -> if (next.length <= limit && next.all { it in '0'..'9' }) onChange(next) },
        label = { Text(title) }, enabled = !busy,
        isError = invalid && value.isNotEmpty(), modifier = modifier.fillMaxWidth(), singleLine = true,
        shape = MaterialTheme.shapes.medium,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
    )
}
