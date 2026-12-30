package dev.namsyntax.twomornings.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.namsyntax.twomornings.R
import dev.namsyntax.twomornings.model.ArrivalPlan
import dev.namsyntax.twomornings.model.Stay

@Composable
internal fun StayDetail(
    stay: Stay,
    saved: Boolean,
    arrivalHour: Int,
    onHour: (Int) -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit,
) {
    var pricesVisible by rememberSaveable(stay.id) { mutableStateOf(false) }
    val type = MaterialTheme.typography
    val colors = MaterialTheme.colorScheme
    Column(Modifier.widthIn(max = 680.dp).fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 24.dp),
        ) {
            Box(Modifier.fillMaxWidth().aspectRatio(1.53f).clip(MaterialTheme.shapes.large)) {
                StayPhoto(stay, Modifier.matchParentSize())
                RoundButton(
                    R.drawable.ic_back, stringResource(R.string.back), onBack,
                    Modifier.align(Alignment.TopStart).padding(10.dp),
                )
                SaveButton(stay, saved, onSave, Modifier.align(Alignment.TopEnd).padding(10.dp))
            }
            Column(Modifier.padding(horizontal = 3.dp)) {
                Spacer(Modifier.height(19.dp))
                Text(
                    stay.type.label.uppercase() + "  ·  " + stay.area.uppercase(),
                    color = colors.secondary,
                    style = type.labelSmall,
                )
                Spacer(Modifier.height(4.dp))
                Text(stay.name, Modifier.semantics { heading() }, style = type.headlineLarge)
                Spacer(Modifier.height(8.dp))
                Text(stay.description, style = type.bodyMedium, color = colors.onSurfaceVariant)
                HorizontalDivider(Modifier.padding(vertical = 18.dp), color = colors.outlineVariant)
                ArrivalSelector(stay.arrival, arrivalHour, onHour)
                Spacer(Modifier.height(22.dp))
                Text(stringResource(R.string.to_door), style = type.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(stay.arrival.access, style = type.bodyMedium, color = colors.onSurfaceVariant)
            }
        }
        PriceBar(stay.totalPrice) { pricesVisible = true }
    }
    if (pricesVisible) PriceBreakdown(stay, onDismiss = { pricesVisible = false })
}

@Composable
private fun ArrivalSelector(plan: ArrivalPlan, hour: Int, onHour: (Int) -> Unit) {
    val type = MaterialTheme.typography
    val colors = MaterialTheme.colorScheme
    Text(stringResource(R.string.first_morning), Modifier.semantics { heading() }, style = type.headlineMedium)
    Text(stringResource(R.string.arrival_question), style = type.bodyMedium, color = colors.onSurfaceVariant)
    Spacer(Modifier.height(13.dp))
    Row(
        Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        for (option in listOf(5, 6, 14)) {
            val selected = hour == option
            val background by animateColorAsState(if (selected) colors.primary else colors.surface, label = "Hour")
            val foreground by animateColorAsState(if (selected) colors.onPrimary else colors.onSurface, label = "Hour text")
            Surface(
                modifier = Modifier.weight(1f).clip(MaterialTheme.shapes.medium)
                    .selectable(selected, role = Role.RadioButton) { onHour(option) },
                color = background,
                contentColor = foreground,
                shape = MaterialTheme.shapes.medium,
                border = if (selected) null else BorderStroke(1.dp, colors.outlineVariant),
            ) {
                Box(Modifier.heightIn(min = 49.dp).padding(8.dp), contentAlignment = Alignment.Center) {
                    Text(time(option), style = type.labelLarge)
                }
            }
        }
    }
    Spacer(Modifier.height(13.dp))
    Surface(
        color = colors.primaryContainer,
        contentColor = colors.onPrimaryContainer,
        shape = MaterialTheme.shapes.medium,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 16.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(R.drawable.ic_sun), null, Modifier.size(31.dp), colors.secondary)
            AnimatedContent(targetState = hour, label = "Arrival policy") { selected ->
                val wait = plan.luggageWaitHours(selected)
                val (title, note) = when {
                    plan.canCheckIn(selected) -> stringResource(R.string.room_ready) to
                        stringResource(R.string.door_open, time(plan.checkInFrom))
                    plan.canStoreLuggage(selected) -> stringResource(R.string.free_storage) to
                        stringResource(R.string.room_at, time(plan.checkInFrom))
                    else -> pluralStringResource(R.plurals.wait_storage, wait, wait) to
                        stringResource(R.string.bag_and_room, time(plan.luggageFrom), time(plan.checkInFrom))
                }
                Column(Modifier.fillMaxWidth()) {
                    Text(title, style = type.titleSmall)
                    Spacer(Modifier.height(3.dp))
                    Text(note, style = type.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun PriceBar(total: Long, onShow: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    HorizontalDivider(color = colors.outlineVariant)
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
        val compact = maxWidth.value / LocalDensity.current.fontScale < 305
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(price(total), style = type.titleLarge)
                Text(stringResource(R.string.guests_nights), style = type.bodySmall, color = colors.onSurfaceVariant)
            }
            Button(
                onClick = onShow,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.heightIn(min = 52.dp).then(if (compact) Modifier.fillMaxWidth() else Modifier),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            ) {
                Text(stringResource(R.string.price_details))
                Spacer(Modifier.width(7.dp))
                Icon(painterResource(R.drawable.ic_chevron), null, Modifier.size(16.dp))
            }
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun PriceBreakdown(stay: Stay, onDismiss: () -> Unit) {
    val type = MaterialTheme.typography
    val colors = MaterialTheme.colorScheme
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = colors.surface) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(stringResource(R.string.price_details), style = type.headlineMedium)
            Cost(stringResource(R.string.first_night), price(stay.firstNight))
            Cost(stringResource(R.string.second_night), price(stay.secondNight))
            Cost(
                stringResource(R.string.cleaning),
                if (stay.serviceFee == 0L) stringResource(R.string.included) else price(stay.serviceFee),
            )
            HorizontalDivider(color = colors.outlineVariant)
            Cost(stringResource(R.string.total), price(stay.totalPrice), total = true)
            Text(stringResource(R.string.demo_rate), color = colors.onSurfaceVariant, style = type.bodySmall)
            Button(
                onClick = onDismiss, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                shape = MaterialTheme.shapes.medium,
            ) { Text(stringResource(R.string.done)) }
        }
    }
}

@Composable
private fun Cost(label: String, value: String, total: Boolean = false) {
    val type = MaterialTheme.typography
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = if (total) type.titleMedium else type.bodyMedium)
        Text(value, style = if (total) type.titleMedium else type.titleSmall)
    }
}
