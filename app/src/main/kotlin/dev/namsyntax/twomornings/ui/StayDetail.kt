package dev.namsyntax.twomornings.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import dev.namsyntax.twomornings.R
import dev.namsyntax.twomornings.booking.Offer
import dev.namsyntax.twomornings.booking.SearchPlan
import dev.namsyntax.twomornings.booking.cutoff
import dev.namsyntax.twomornings.booking.offer
import dev.namsyntax.twomornings.booking.property
import dev.namsyntax.twomornings.explore.ExploreUiState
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
    state: ExploreUiState,
    onRequest: () -> Unit,
    onPlan: (SearchPlan) -> Unit,
) {
    var pricesVisible by rememberSaveable(stay.id) { mutableStateOf(false) }
    val offer = state.plan.offer(stay.id, state.calendar)
    val firstNight = offer?.nights?.first()
    val closed = firstNight != null && deadlinePassed(cutoff(firstNight.date, firstNight.checkInFrom))
    val type = MaterialTheme.typography
    val colors = MaterialTheme.colorScheme
    val warning = when {
        state.offline -> stringResource(R.string.guest_cached)
        state.loading -> null
        offer == null -> stringResource(R.string.guest_adjust)
        closed -> stringResource(R.string.guest_closed)
        offer.overBudget() -> stringResource(R.string.guest_above_budget, price(offer.total - offer.plan.budget))
        else -> null
    }

    Column(Modifier.widthIn(max = 1000.dp).fillMaxSize()) {
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val wide = maxWidth.value / LocalDensity.current.fontScale >= 780
            val introduction = @Composable {
                Box(Modifier.fillMaxWidth().aspectRatio(if (wide) 1.24f else 1.53f).clip(MaterialTheme.shapes.large)) {
                    StayPhoto(stay, Modifier.matchParentSize())
                    RoundButton(
                        R.drawable.ic_back, stringResource(R.string.back), onBack,
                        Modifier.align(Alignment.TopStart).padding(10.dp),
                    )
                    SaveButton(stay, saved, onSave, Modifier.align(Alignment.TopEnd).padding(10.dp))
                }
                Spacer(Modifier.height(18.dp))
                Text(
                    stay.type.label.uppercase() + "  ·  " + stay.area.uppercase(),
                    color = colors.secondary, style = type.labelSmall,
                )
                Spacer(Modifier.height(4.dp))
                Text(stay.name, Modifier.semantics { heading() }, style = type.headlineLarge)
                Spacer(Modifier.height(8.dp))
                Text(stay.description, style = type.bodyMedium, color = colors.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Text(stay.setting + "   ·   " + property(stay.id).bathroom, style = type.labelMedium, color = colors.primary)
            }
            val planning = @Composable {
                TripSummary(state.plan, state.arrivalHour, onPlan, onHour)
                if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (warning != null) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        warning, style = type.bodyMedium, color = colors.secondary,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                if (firstNight != null) {
                    Spacer(Modifier.height(18.dp))
                    ArrivalSelector(
                        ArrivalPlan(
                            access = stay.access,
                            luggageFrom = firstNight.luggageFrom,
                            checkInFrom = firstNight.checkInFrom,
                        ),
                        arrivalHour, onHour,
                    )
                    Spacer(Modifier.height(9.dp))
                    Text(
                        stringResource(R.string.guest_host_date, guestDate(firstNight.updated)),
                        style = type.bodySmall, color = colors.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(20.dp))
                Text(stringResource(R.string.to_door), style = type.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(stay.access, style = type.bodyMedium, color = colors.onSurfaceVariant)
                if (offer != null) {
                    HorizontalDivider(Modifier.padding(vertical = 18.dp), color = colors.outlineVariant)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        PaymentTerms(offer, state.sandbox)
                    }
                }
            }
            if (wide) {
                Row(
                    Modifier.fillMaxSize().padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(30.dp),
                ) {
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 16.dp)) {
                        introduction()
                    }
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 16.dp)) {
                        planning()
                    }
                }
            } else {
                Column(
                    Modifier.widthIn(max = 680.dp).align(Alignment.TopCenter).verticalScroll(rememberScrollState())
                        .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp),
                ) {
                    introduction()
                    Spacer(Modifier.height(18.dp))
                    planning()
                }
            }
        }
        PriceBar(
            offer = offer,
            enabled = offer != null && !state.loading && warning == null,
            onShow = { pricesVisible = true },
            onRequest = onRequest,
        )
    }
    if (pricesVisible && offer != null) {
        GuestSheet(onDismiss = { pricesVisible = false }) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, bottom = 22.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(party(offer), style = type.titleMedium)
                NightlyPrices(offer)
                PaymentTerms(offer, state.sandbox)
                Button(
                    onClick = { pricesVisible = false },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    shape = MaterialTheme.shapes.medium,
                ) { Text(stringResource(R.string.done)) }
            }
        }
    }
}

@Composable
private fun ArrivalSelector(plan: ArrivalPlan, hour: Int, onHour: (Int) -> Unit) {
    val type = MaterialTheme.typography
    val colors = MaterialTheme.colorScheme
    Text(stringResource(R.string.first_morning), Modifier.semantics { heading() }, style = type.headlineMedium)
    Text(stringResource(R.string.arrival_question), style = type.bodyMedium, color = colors.onSurfaceVariant)
    Spacer(Modifier.height(13.dp))
    ArrivalChoices(hour, onHour)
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
internal fun ArrivalChoices(hour: Int, onHour: (Int) -> Unit) {
    val type = MaterialTheme.typography
    val colors = MaterialTheme.colorScheme
    val shortcuts = listOf(5, 6, 14)
    var choosing by remember { mutableStateOf(false) }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val compact = maxWidth.value / LocalDensity.current.fontScale < 300
        FlowRow(
            Modifier.fillMaxWidth().selectableGroup(),
            maxItemsInEachRow = if (compact) 2 else 4,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for (option in shortcuts + listOf<Int?>(null)) {
                val selected = if (option == null) hour !in shortcuts else hour == option
                val background by animateColorAsState(if (selected) colors.primary else colors.surface, label = "Hour")
                val foreground by animateColorAsState(if (selected) colors.onPrimary else colors.onSurface, label = "Hour text")
                Box(Modifier.weight(1f).widthIn(min = 68.dp)) {
                    Surface(
                        modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)
                            .selectable(selected, role = Role.RadioButton) {
                                if (option == null) choosing = true else onHour(option)
                            },
                        color = background,
                        contentColor = foreground,
                        shape = MaterialTheme.shapes.medium,
                        border = if (selected) null else BorderStroke(1.dp, colors.outlineVariant),
                    ) {
                        Box(Modifier.heightIn(min = 49.dp).padding(7.dp), contentAlignment = Alignment.Center) {
                            Text(
                                if (option == null && !selected) stringResource(R.string.guest_other_hour)
                                else time(option ?: hour),
                                style = type.labelLarge,
                            )
                        }
                    }
                    if (option == null) {
                        DropdownMenu(expanded = choosing, onDismissRequest = { choosing = false }, modifier = Modifier.heightIn(max = 320.dp)) {
                            for (choice in 0..23) {
                                if (choice !in shortcuts) {
                                    DropdownMenuItem(
                                        text = { Text(time(choice)) },
                                        onClick = { choosing = false; onHour(choice) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PriceBar(offer: Offer?, enabled: Boolean, onShow: () -> Unit, onRequest: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    HorizontalDivider(color = colors.outlineVariant)
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        if (offer == null) {
            Text(stringResource(R.string.guest_unavailable), style = type.titleSmall)
        } else {
            Column(
                Modifier.clip(MaterialTheme.shapes.small).clickable(role = Role.Button, onClick = onShow)
                    .heightIn(min = 50.dp).padding(end = 10.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(price(offer.total), style = type.titleLarge)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.price_details), style = type.labelMedium, color = colors.primary)
                    Icon(painterResource(R.drawable.ic_chevron), null, Modifier.size(14.dp), tint = colors.primary)
                }
            }
        }
        Button(
            onClick = onRequest,
            enabled = enabled,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.heightIn(min = 52.dp).testTag("request-stay"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        ) { Text(stringResource(R.string.guest_request)) }
    }
}
