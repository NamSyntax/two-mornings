package dev.namsyntax.twomornings.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.namsyntax.twomornings.R
import dev.namsyntax.twomornings.booking.*
import dev.namsyntax.twomornings.data.DemoStayRepository
import kotlinx.coroutines.delay

internal val journeyStays = DemoStayRepository.getStays().associateBy { it.id }
internal val JourneyState.canAct get() = !busy && !offline

// The server decides the actual status. Crossing a local deadline only prompts a new check.
@Composable
internal fun deadlinePassed(millis: Long): Boolean {
    val passed by produceState(System.currentTimeMillis() >= millis, millis) {
        val remaining = millis - System.currentTimeMillis()
        value = remaining <= 0
        if (remaining > 0) {
            delay(remaining)
            value = true
        }
    }
    return passed
}

internal fun LazyListScope.syncStatus(state: JourneyState) {
    if (state.offline || state.error != null || state.syncedAt != null) {
        item(key = "sync") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (state.offline) JourneyMessage(stringResource(R.string.journey_offline))
                if (state.error != null) JourneyMessage(state.error, warning = true)
                if (state.syncedAt != null) {
                    Text(
                        stringResource(R.string.journey_synced, journeyTime(state.syncedAt)),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
internal fun CheckoutScreen(
    state: JourneyState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onRequest: () -> Unit,
) {
    val quote = state.quote
    val expired = quote != null && deadlinePassed(quote.expiresAt)
    var acceptedId by rememberSaveable { mutableStateOf<String?>(null) }
    val accepted = quote != null && quote.id == acceptedId
    JourneyList(stringResource(R.string.journey_checkout), state.busy, onRefresh, onBack) {
        if (state.error != null || state.offline) syncStatus(state)
        if (quote == null) {
            if (!state.busy) {
                item {
                    JourneyEmpty(
                        stringResource(R.string.journey_no_price), stringResource(R.string.journey_no_price_tip),
                        stringResource(R.string.journey_retry), onRefresh,
                    )
                }
            }
            return@JourneyList
        }
        val offer = quote.offer
        item { ReservationOverview(offer, quote.arrivalHour) }
        item { NightlyPrices(offer) }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                JourneyHeading(stringResource(R.string.journey_before_request))
                JourneyBody(stringResource(R.string.journey_how_pending))
                PaymentTerms(offer, state.sandbox)
                if (expired) {
                    JourneyMessage(stringResource(R.string.journey_expired_price), warning = true)
                    JourneyButton(stringResource(R.string.journey_new_price), !state.busy, onRefresh)
                } else {
                    Text(
                        stringResource(R.string.journey_price_until, journeyTime(quote.expiresAt)),
                        style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary,
                    )
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("request-consent").toggleable(
                            value = accepted, role = Role.Checkbox, enabled = state.canAct,
                            onValueChange = { checked -> acceptedId = quote.id.takeIf { checked } },
                        ),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = accepted, onCheckedChange = null, enabled = state.canAct)
                        Text(
                            stringResource(R.string.journey_accept, price(offer.total)),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    JourneyButton(stringResource(R.string.journey_send), accepted && state.canAct, onRequest)
                }
            }
        }
    }
}

@Composable
internal fun PaymentTerms(offer: Offer, sandbox: Boolean) {
    JourneyBody(
        stringResource(
            R.string.journey_terms,
            journeyTime(cutoff(offer.plan.checkIn, 0)),
        ),
    )
    if (sandbox) {
        Text(
            stringResource(R.string.journey_practice),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun ReservationOverview(offer: Offer, arrivalHour: Int) {
    val stay = journeyStays[offer.stayId]
    val plan = offer.plan
    val first = offer.nights.first()
    val type = MaterialTheme.typography
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(15.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (stay != null && this@BoxWithConstraints.maxWidth.value / LocalDensity.current.fontScale >= 270) {
                    StayPhoto(stay, Modifier.size(84.dp).clip(MaterialTheme.shapes.medium))
                }
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    if (stay != null) {
                        Text(stay.area.uppercase(), style = type.labelSmall, color = colors.secondary)
                    }
                    Text(stay?.name ?: offer.stayId, Modifier.semantics { heading() }, style = type.headlineMedium)
                    Text(party(offer), style = type.bodySmall, color = colors.onSurfaceVariant)
                }
            }
        }
        HorizontalDivider(color = colors.outlineVariant)
        FlowRow(
            Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StayDate(stringResource(R.string.journey_checkin), plan.checkIn, first.checkInFrom)
            StayDate(stringResource(R.string.journey_checkout_day), plan.checkOut, 12)
        }
        Surface(
            color = colors.primaryContainer, contentColor = colors.onPrimaryContainer,
            shape = MaterialTheme.shapes.medium,
        ) {
            Row(
                Modifier.fillMaxWidth().padding(15.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(painterResource(R.drawable.ic_sun), null, Modifier.size(28.dp), colors.secondary)
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(stringResource(R.string.journey_arriving, time(arrivalHour)), style = type.titleSmall)
                    Text(
                        stringResource(R.string.bag_and_room, time(first.luggageFrom), time(first.checkInFrom)),
                        style = type.bodySmall,
                    )
                }
            }
        }
    }
}

@Composable
internal fun party(offer: Offer): String {
    val plan = offer.plan
    return listOf(guestCount(plan.guests), roomCount(plan.rooms), stayLength(plan)).joinToString(" · ")
}

@Composable
private fun StayDate(label: String, date: String, hour: Int) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(guestDate(date), style = MaterialTheme.typography.titleMedium)
        Text(time(hour), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
internal fun NightlyPrices(offer: Offer) {
    JourneyPanel {
        JourneyHeading(stringResource(R.string.price_details))
        val rooms = offer.plan.rooms
        for (night in offer.nights) {
            val label = journeyDay(night.date)
            val description = if (rooms == 1) label else stringResource(R.string.journey_multiple, label, roomCount(rooms))
            Charge(description, price(night.rate * rooms))
        }
        Charge(
            stringResource(R.string.cleaning),
            if (offer.fee == 0L) stringResource(R.string.included) else price(offer.fee),
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Charge(stringResource(R.string.total), price(offer.total), total = true)
    }
}

@Composable
private fun Charge(label: String, amount: String, total: Boolean = false) {
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        val type = MaterialTheme.typography
        Text(label, style = if (total) type.titleMedium else type.bodyMedium)
        Text(amount, style = if (total) type.titleMedium else type.titleSmall)
    }
}
