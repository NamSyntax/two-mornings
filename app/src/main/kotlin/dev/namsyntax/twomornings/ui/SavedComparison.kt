package dev.namsyntax.twomornings.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import dev.namsyntax.twomornings.R
import dev.namsyntax.twomornings.booking.Offer
import dev.namsyntax.twomornings.booking.property
import dev.namsyntax.twomornings.explore.ExploreUiState
import dev.namsyntax.twomornings.model.Stay
import kotlin.math.abs

@Composable
internal fun SavedComparison(state: ExploreUiState, onOpen: (String) -> Unit) {
    val saved = state.stays
    if (saved.size < 2) {
        Text(
            stringResource(R.string.guest_save_another),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        return
    }
    var opened by rememberSaveable { mutableStateOf(false) }
    Button(
        onClick = { opened = true },
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("compare-stays"),
    ) { Text(stringResource(R.string.guest_compare)) }
    if (!opened) return

    val ids = saved.map { it.id }
    var selection by rememberSaveable(ids) {
        mutableStateOf(if (ids.size == 2) ids else emptyList())
    }
    GuestSheet(onDismiss = { opened = false }) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.guest_compare),
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                RoundButton(R.drawable.ic_close, stringResource(R.string.guest_close), { opened = false })
            }
            if (saved.size > 2) {
                Text(stringResource(R.string.guest_select_two), style = MaterialTheme.typography.bodyMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    saved.forEach { stay ->
                        val checked = stay.id in selection
                        FilterChip(
                            selected = checked,
                            onClick = {
                                selection = if (checked) selection - stay.id else selection.takeLast(1) + stay.id
                            },
                            label = { Text(stay.name) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                }
            }
            if (selection.size == 2) {
                AnimatedContent(selection, label = "Compared stays") { selected ->
                    val pair = selected.mapNotNull { id -> saved.firstOrNull { it.id == id } }
                    if (pair.size == 2) ComparisonTable(state, pair) {
                        opened = false
                        onOpen(it)
                    }
                }
            }
        }
    }
}

private data class ComparedStay(val stay: Stay, val offer: Offer?)

@Composable
private fun ComparisonTable(state: ExploreUiState, pair: List<Stay>, open: (String) -> Unit) {
    val type = MaterialTheme.typography
    val colors = MaterialTheme.colorScheme
    val plan = state.plan
    val columns = pair.map { ComparedStay(it, state.requestableOffer(it.id)) }
    val unavailable = stringResource(R.string.guest_unavailable)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(13.dp)) {
        Text(
            listOf(guestDates(plan.checkIn, plan.checkOut), guestCount(plan.guests), roomCount(plan.rooms))
                .joinToString("   ·   "),
            style = type.labelLarge,
            color = colors.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            columns.forEach { (stay, _) ->
                Column(
                    Modifier.weight(1f).clip(MaterialTheme.shapes.medium)
                        .clickable(role = Role.Button) { open(stay.id) },
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    StayPhoto(stay, Modifier.fillMaxWidth().aspectRatio(1.45f).clip(MaterialTheme.shapes.medium))
                    Text(stay.name, style = type.titleMedium, color = colors.primary)
                }
            }
        }
        val a = columns[0].offer
        val b = columns[1].offer
        if (a != null && b != null && a.total != b.total) {
            val cheaper = if (a.total < b.total) pair[0] else pair[1]
            Surface(
                color = colors.primaryContainer, shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    stringResource(R.string.guest_cheaper, cheaper.name, price(abs(a.total - b.total))),
                    style = type.titleSmall, modifier = Modifier.padding(13.dp),
                )
            }
        }
        if (state.offline) Text(stringResource(R.string.guest_cached), style = type.bodySmall)
        ComparisonRow(stringResource(R.string.total), columns) { it.offer?.let { offer -> price(offer.total) } ?: unavailable }
        ComparisonRow(stringResource(R.string.cleaning), columns) {
            it.offer?.let { offer -> if (offer.fee == 0L) stringResource(R.string.included) else price(offer.fee) } ?: "—"
        }
        ComparisonRow(stringResource(R.string.guest_bag_comparison, time(state.arrivalHour)), columns) {
            val day = it.offer?.nights?.first()
            when {
                day == null -> "—"
                day.luggageFrom <= state.arrivalHour -> stringResource(R.string.free_storage)
                else -> stringResource(R.string.guest_bags, time(day.luggageFrom), day.luggageFrom - state.arrivalHour)
            }
        }
        ComparisonRow(stringResource(R.string.guest_room_access), columns) {
            it.offer?.nights?.first()?.let { night -> time(night.checkInFrom) } ?: "—"
        }
        ComparisonRow(stringResource(R.string.guest_room_view), columns) {
            it.stay.type.label + " · " + it.stay.setting
        }
        ComparisonRow(stringResource(R.string.guest_privacy), columns) { property(it.stay.id).bathroom }
        ComparisonRow(stringResource(R.string.to_door), columns) { it.stay.arrival.access }
        ComparisonRow(stringResource(R.string.guest_updated), columns) {
            it.offer?.nights?.first()?.let { night -> guestDate(night.updated) } ?: "—"
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            columns.forEach { (stay, _) ->
                Button(
                    onClick = { open(stay.id) },
                    modifier = Modifier.weight(1f).heightIn(min = 50.dp),
                    shape = MaterialTheme.shapes.medium,
                    contentPadding = PaddingValues(10.dp),
                ) { Text(stringResource(R.string.guest_open, stay.name)) }
            }
        }
    }
}

@Composable
private fun ComparisonRow(
    label: String,
    columns: List<ComparedStay>,
    value: @Composable (ComparedStay) -> String,
) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        HorizontalDivider(color = colors.outlineVariant)
        Text(label, color = colors.secondary, style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            columns.forEach { entry ->
                val text = value(entry)
                Text(
                    text, style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f).clearAndSetSemantics {
                        contentDescription = "${entry.stay.name}, $label, $text"
                    },
                )
            }
        }
    }
}
