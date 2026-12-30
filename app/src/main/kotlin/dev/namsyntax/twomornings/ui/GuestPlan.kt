package dev.namsyntax.twomornings.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.namsyntax.twomornings.R
import dev.namsyntax.twomornings.booking.Preference
import dev.namsyntax.twomornings.booking.SearchPlan
import dev.namsyntax.twomornings.booking.today
import dev.namsyntax.twomornings.booking.weekend
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private val shortDate = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH)
private val longDate = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH)
private val dayOfMonth = DateTimeFormatter.ofPattern("d", Locale.ENGLISH)

internal fun guestDate(date: String): String = LocalDate.parse(date).format(longDate)

internal fun guestDates(start: String, end: String): String {
    val from = LocalDate.parse(start)
    val to = LocalDate.parse(end)
    return when {
        from.year != to.year -> "${from.format(longDate)} – ${to.format(longDate)}"
        from.month == to.month -> "${from.format(shortDate)}–${to.format(dayOfMonth)}"
        else -> "${from.format(shortDate)} – ${to.format(shortDate)}"
    }
}

@Composable
internal fun guestCount(count: Int) = pluralStringResource(R.plurals.guest_party, count, count)

@Composable
internal fun roomCount(count: Int) = pluralStringResource(R.plurals.guest_room_count, count, count)

@Composable
internal fun stayLength(plan: SearchPlan): String {
    val nights = ChronoUnit.DAYS.between(LocalDate.parse(plan.checkIn), LocalDate.parse(plan.checkOut)).toInt()
    return pluralStringResource(R.plurals.guest_nights, nights, nights)
}

@Composable
private fun preferenceLabel(value: Preference, arrivalHour: Int) = when (value) {
    Preference.ANY -> stringResource(R.string.guest_any_view)
    Preference.FOREST -> stringResource(R.string.guest_forest)
    Preference.EARLY_BAGS -> stringResource(R.string.guest_early, time(arrivalHour))
}

@Composable
internal fun TripSummary(
    plan: SearchPlan,
    arrivalHour: Int,
    onPlan: (SearchPlan) -> Unit,
    onHour: (Int) -> Unit,
    exploring: Boolean = false,
) {
    var editing by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val filters = listOfNotNull(
        if (plan.rooms > 1) roomCount(plan.rooms) else null,
        if (plan.budget > 0) price(plan.budget) else null,
        if (plan.preference != Preference.ANY) preferenceLabel(plan.preference, arrivalHour) else null,
    )
    Surface(
        onClick = {
            focus.clearFocus()
            editing = true
        },
        color = colors.primaryContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().testTag("edit-plan"),
    ) {
        Row(
            Modifier.heightIn(min = 50.dp).animateContentSize().padding(horizontal = 15.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    guestDates(plan.checkIn, plan.checkOut) + "   ·   " + guestCount(plan.guests),
                    style = type.labelLarge,
                )
                if (filters.isNotEmpty()) {
                    Text(filters.joinToString("  ·  "), style = type.bodySmall)
                }
            }
            Text(stringResource(R.string.guest_filters), style = type.titleSmall, color = colors.primary)
            Icon(painterResource(R.drawable.ic_chevron), null, Modifier.size(16.dp), tint = colors.primary)
        }
    }
    if (editing) {
        TripEditor(
            plan = plan,
            arrivalHour = arrivalHour,
            exploring = exploring,
            onDismiss = { editing = false },
            onApply = { updated, hour ->
                editing = false
                onHour(hour)
                onPlan(updated)
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GuestSheet(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        ),
        containerColor = MaterialTheme.colorScheme.surface,
        content = content,
    )
}

@Composable
private fun TripEditor(
    plan: SearchPlan,
    arrivalHour: Int,
    exploring: Boolean,
    onDismiss: () -> Unit,
    onApply: (SearchPlan, Int) -> Unit,
) {
    // Edits remain local until the guest accepts the complete plan.
    var hour by rememberSaveable { mutableIntStateOf(arrivalHour) }
    var start by rememberSaveable { mutableStateOf(plan.checkIn) }
    var end by rememberSaveable { mutableStateOf(plan.checkOut) }
    var guests by rememberSaveable { mutableIntStateOf(plan.guests) }
    var rooms by rememberSaveable { mutableIntStateOf(plan.rooms) }
    var limit by rememberSaveable { mutableStateOf(plan.budget.takeIf { it > 0 }?.toString().orEmpty()) }
    var preference by rememberSaveable { mutableStateOf(plan.preference) }
    var datesOpen by rememberSaveable { mutableStateOf(false) }
    val type = MaterialTheme.typography
    val colors = MaterialTheme.colorScheme
    val focus = LocalFocusManager.current
    GuestSheet(onDismiss) {
        Column(Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.guest_plan), style = type.headlineMedium,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                TextButton(onClick = {
                    val defaults = weekend()
                    start = defaults.checkIn
                    end = defaults.checkOut
                    guests = defaults.guests
                    rooms = defaults.rooms
                    hour = 6
                    preference = Preference.ANY
                    limit = ""
                }) { Text(stringResource(R.string.guest_reset)) }
            }
            Spacer(Modifier.height(16.dp))
            Surface(
                modifier = Modifier.fillMaxWidth().testTag("choose-dates"),
                onClick = { focus.clearFocus(); datesOpen = true },
                shape = MaterialTheme.shapes.medium,
                color = colors.primaryContainer,
            ) {
                Row(
                    Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.guest_choose_dates), style = type.bodySmall)
                        Text(guestDates(start, end), style = type.titleMedium)
                    }
                    Icon(painterResource(R.drawable.ic_chevron), null, Modifier.size(17.dp))
                }
            }
            Spacer(Modifier.height(10.dp))
            Stepper(stringResource(R.string.guest_people), guests, 1..6) {
                guests = it
                rooms = rooms.coerceAtMost(it)
            }
            Stepper(stringResource(R.string.guest_rooms), rooms, 1..minOf(guests, 3)) { rooms = it }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = limit,
                onValueChange = { input ->
                    val digits = input.filter { it in '0'..'9' }.trimStart('0')
                    if (digits.length <= 12) limit = digits
                },
                label = { Text(stringResource(R.string.guest_limit)) },
                placeholder = { Text(stringResource(R.string.guest_no_limit)) },
                supportingText = {
                    Text(
                        limit.toLongOrNull()?.let { price(it) } ?: stringResource(R.string.guest_includes_fees),
                        style = type.bodySmall,
                    )
                },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                modifier = Modifier.fillMaxWidth().testTag("trip-budget"),
            )
            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.arrival_question), style = type.titleMedium)
            Spacer(Modifier.height(9.dp))
            ArrivalChoices(hour) {
                focus.clearFocus()
                hour = it
            }
            Spacer(Modifier.height(18.dp))
            Text(stringResource(R.string.guest_pref), style = type.titleMedium)
            Text(
                stringResource(if (exploring) R.string.guest_preference_help else R.string.guest_preference_explore),
                style = type.bodySmall, color = colors.onSurfaceVariant,
            )
            FlowRow(
                Modifier.fillMaxWidth().selectableGroup().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                Preference.entries.forEach { option ->
                    FilterChip(
                        selected = preference == option,
                        onClick = { preference = option },
                        label = { Text(preferenceLabel(option, hour), style = type.labelMedium) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        Button(
            onClick = {
                focus.clearFocus()
                onApply(plan.copy(
                    checkIn = start, checkOut = end, guests = guests, rooms = rooms,
                    budget = limit.toLongOrNull() ?: 0, preference = preference,
                ), hour)
            },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 12.dp)
                .heightIn(min = 52.dp).testTag("apply-plan"),
            shape = MaterialTheme.shapes.medium,
        ) {
            Text(stringResource(if (exploring) R.string.guest_show else R.string.guest_apply))
        }
        if (datesOpen) {
            GuestCalendar(start, end, onDismiss = { datesOpen = false }) { from, to ->
                start = from
                end = to
                datesOpen = false
            }
        }
    }
}

@Composable
private fun Stepper(label: String, current: Int, range: IntRange, onChange: (Int) -> Unit) {
    val less = stringResource(R.string.guest_less, label.lowercase())
    val more = stringResource(R.string.guest_more, label.lowercase())
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        OutlinedIconButton(
            onClick = { onChange(current - 1) },
            enabled = current > range.first,
            modifier = Modifier.semantics { contentDescription = less },
        ) { Text("−", style = MaterialTheme.typography.titleLarge) }
        Text(
            current.toString(),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        OutlinedIconButton(
            onClick = { onChange(current + 1) },
            enabled = current < range.last,
            modifier = Modifier.semantics { contentDescription = more },
        ) { Text("+", style = MaterialTheme.typography.titleLarge) }
    }
}

// Material date pickers represent a local calendar day as midnight UTC.
private fun LocalDate.pickerMillis() = atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
private fun Long.pickerDay() = LocalDate.ofEpochDay(this / 86_400_000L)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GuestCalendar(start: String, end: String, onDismiss: () -> Unit, onApply: (String, String) -> Unit) {
    val first = today()
    val last = first.plusDays(180)
    val dates = remember(first) {
        object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis.pickerDay() in first..last
        }
    }
    val selection = rememberDateRangePickerState(
        initialSelectedStartDateMillis = LocalDate.parse(start).pickerMillis(),
        initialSelectedEndDateMillis = LocalDate.parse(end).pickerMillis(),
        yearRange = first.year..last.year,
        selectableDates = dates,
    )
    val from = selection.selectedStartDateMillis?.pickerDay()
    val to = selection.selectedEndDateMillis?.pickerDay()
    val valid = from != null && to != null && from >= first && to <= last &&
        ChronoUnit.DAYS.between(from, to) in 1L..14L
    val quick = weekend()
    val colors = MaterialTheme.colorScheme
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = colors.surface,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 12.dp)
                .widthIn(max = 520.dp).heightIn(max = 700.dp).fillMaxSize(),
        ) {
            Column {
                FlowRow(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.guest_dates), style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.semantics { heading() },
                    )
                    TextButton(onClick = {
                        val friday = LocalDate.parse(quick.checkIn)
                        val sunday = LocalDate.parse(quick.checkOut)
                        selection.setSelection(friday.pickerMillis(), sunday.pickerMillis())
                        selection.displayedMonthMillis = friday.pickerMillis()
                    }) { Text(stringResource(R.string.guest_weekend)) }
                }
                DateRangePicker(
                    state = selection,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    title = null,
                    headline = null,
                    showModeToggle = false,
                    colors = DatePickerDefaults.colors(containerColor = colors.surface),
                )
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    val summary = when {
                        from == null -> stringResource(R.string.guest_pick_start)
                        to == null -> stringResource(R.string.guest_pick_end)
                        !valid -> stringResource(R.string.guest_date_limit)
                        else -> guestDates(from.toString(), to.toString())
                    }
                    Text(
                        summary,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        style = MaterialTheme.typography.titleSmall,
                        color = if (to != null && !valid) colors.error else colors.primary,
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = onDismiss) { Text(stringResource(R.string.guest_cancel)) }
                        Button(
                            onClick = { onApply(from.toString(), to.toString()) }, enabled = valid,
                            modifier = Modifier.testTag("use-dates"),
                        ) { Text(stringResource(R.string.guest_confirm_dates)) }
                    }
                }
            }
        }
    }
}
