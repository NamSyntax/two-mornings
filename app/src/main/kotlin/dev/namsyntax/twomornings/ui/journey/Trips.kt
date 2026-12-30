package dev.namsyntax.twomornings.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.namsyntax.twomornings.R
import dev.namsyntax.twomornings.booking.*

@Composable
internal fun TripsScreen(
    state: JourneyState,
    onRefresh: () -> Unit,
    onAccount: () -> Unit,
    onOpen: (Trip) -> Unit,
) {
    val trips = state.trips.sortedWith(
        compareBy<Trip> { it.status != Status.PENDING && it.status != Status.CONFIRMED }
            .thenByDescending { it.createdAt },
    )
    JourneyList(stringResource(R.string.journey_trips), state.busy, onRefresh.takeIf { state.account != null }) {
        if (state.account == null) {
            item {
                JourneyEmpty(
                    stringResource(R.string.journey_guest_signin), stringResource(R.string.journey_guest_tip),
                    stringResource(R.string.journey_account), onAccount,
                )
            }
            return@JourneyList
        }
        syncStatus(state)
        if (trips.isEmpty() && !state.busy && state.error == null) {
            item {
                JourneyEmpty(
                    stringResource(R.string.journey_empty_trips),
                    stringResource(if (state.offline) R.string.journey_offline_empty else R.string.journey_empty_tip),
                )
            }
        }
        items(trips, key = { it.id }) { trip -> TripCard(trip, onOpen) }
    }
}

@Composable
internal fun TripCard(trip: Trip, onOpen: (Trip) -> Unit) {
    val type = MaterialTheme.typography
    val colors = MaterialTheme.colorScheme
    val offer = trip.offer
    val stay = journeyStays[offer.stayId]
    val plan = offer.plan
    val active = trip.status == Status.CONFIRMED || trip.status == Status.PENDING
    JourneyPanel(
        Modifier.testTag("trip-" + trip.id).clip(MaterialTheme.shapes.large).clickable(role = Role.Button) { onOpen(trip) },
    ) {
        FlowRow(
            Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                statusLabel(trip.status).uppercase(), style = type.labelSmall,
                color = if (active) colors.secondary else colors.onSurfaceVariant,
            )
            Text(price(offer.total), style = type.titleSmall)
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (stay != null && this@BoxWithConstraints.maxWidth.value / LocalDensity.current.fontScale >= 275) {
                    StayPhoto(stay, Modifier.size(64.dp).clip(MaterialTheme.shapes.medium))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(stay?.name ?: offer.stayId, style = type.headlineSmall)
                    Text(guestDates(plan.checkIn, plan.checkOut), style = type.titleSmall)
                    Text(party(offer), style = type.bodySmall, color = colors.onSurfaceVariant)
                }
                Icon(painterResource(R.drawable.ic_chevron), null, Modifier.size(18.dp), colors.primary)
            }
        }
        if (trip.status == Status.PENDING) {
            Text(
                stringResource(R.string.journey_due, journeyTime(trip.deadline)),
                style = type.labelMedium, color = colors.secondary,
            )
        }
        Text(
            tripReference(trip),
            style = type.bodySmall, color = colors.onSurfaceVariant,
        )
    }
}

@Composable
private fun tripReference(trip: Trip): String {
    val reference = stringResource(R.string.journey_id, trip.id)
    return if (trip.id == "example-stay") stringResource(R.string.journey_example) + " · " + reference else reference
}

@Composable
private fun statusLabel(status: Status) = stringResource(
    when (status) {
        Status.PENDING -> R.string.journey_pending
        Status.CONFIRMED -> R.string.journey_confirmed
        Status.REJECTED -> R.string.journey_rejected
        Status.WITHDRAWN -> R.string.journey_withdrawn
        Status.CANCELLED -> R.string.journey_cancelled
        Status.EXPIRED -> R.string.journey_expired
        Status.COMPLETED -> R.string.journey_completed
    },
)

@Composable
internal fun ReceiptScreen(
    state: JourneyState,
    trip: Trip,
    host: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onAction: (String) -> Unit,
    onReview: (ReviewInput) -> Unit,
) {
    val passedDeadline = trip.status == Status.PENDING && deadlinePassed(trip.deadline)
    val pastCancellation = trip.status == Status.CONFIRMED && deadlinePassed(cutoff(trip.offer.plan.checkIn, 0))
    val title = if (host) R.string.journey_request_details else R.string.journey_trip_details
    JourneyList(stringResource(title), state.busy, onRefresh, onBack) {
        syncStatus(state)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(
                    if (trip.status == Status.PENDING) stringResource(R.string.journey_pending_info)
                        else statusLabel(trip.status),
                    Modifier.testTag("trip-status").semantics { liveRegion = LiveRegionMode.Polite },
                    color = MaterialTheme.colorScheme.secondary,
                    style = MaterialTheme.typography.titleLarge,
                )
                if (trip.status == Status.PENDING) {
                    JourneyBody(stringResource(R.string.journey_due, journeyTime(trip.deadline)))
                    if (passedDeadline) JourneyMessage(stringResource(R.string.journey_check_latest))
                }
                SelectionContainer {
                    Text(
                        tripReference(trip),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
        item { ReservationOverview(trip.offer, trip.arrivalHour) }
        if (host && trip.status == Status.PENDING && !passedDeadline) {
            item { TripActions(listOf(Decision.Approve, Decision.Reject), trip, state.canAct, onAction) }
        }
        item { NightlyPrices(trip.offer) }
        if (trip.status == Status.CONFIRMED || trip.status == Status.PENDING) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PaymentTerms(trip.offer, state.sandbox)
                    if (pastCancellation) JourneyBody(stringResource(R.string.journey_cancellation_closed))
                }
            }
        }
        if (!host) {
            if (trip.status == Status.PENDING && !passedDeadline) {
                item { TripActions(listOf(Decision.Withdraw), trip, state.canAct, onAction) }
            } else if (trip.status == Status.CONFIRMED && !pastCancellation) {
                item { TripActions(listOf(Decision.Cancel), trip, state.canAct, onAction) }
            }
        }
        if (trip.status == Status.COMPLETED) {
            val review = trip.review
            if (review != null) {
                item { ReviewSummary(review) }
            } else if (!host) {
                item(key = "review-" + trip.id) { ReviewEditor(trip.id, state.canAct, onReview) }
            }
        }
        item {
            Text(
                stringResource(R.string.journey_created, journeyTime(trip.createdAt)),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private enum class Decision(val action: String, val label: Int, val explanation: Int) {
    Approve("approve", R.string.journey_approve, R.string.journey_confirm_approve),
    Reject("reject", R.string.journey_reject, R.string.journey_confirm_reject),
    Withdraw("withdraw", R.string.journey_withdraw, R.string.journey_confirm_withdraw),
    Cancel("cancel", R.string.journey_cancel, R.string.journey_confirm_cancel),
}

@Composable
private fun TripActions(
    choices: List<Decision>,
    trip: Trip,
    enabled: Boolean,
    onAction: (String) -> Unit,
) {
    var selected by rememberSaveable(trip.id, trip.status) { mutableStateOf<Decision?>(null) }
    Column {
        for (choice in choices) {
            val label = stringResource(choice.label)
            if (choice == Decision.Approve) JourneyButton(label, enabled) { selected = choice }
            else TextButton(
                onClick = { selected = choice }, enabled = enabled, modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text(label) }
        }
    }
    selected?.let { decision ->
        val label = stringResource(decision.label)
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text(label) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(journeyStays[trip.offer.stayId]?.name ?: trip.offer.stayId, style = MaterialTheme.typography.titleMedium)
                    Text(guestDates(trip.offer.plan.checkIn, trip.offer.plan.checkOut) + " · " + price(trip.offer.total))
                    Text(stringResource(decision.explanation))
                }
            },
            confirmButton = {
                Button(
                    modifier = Modifier.testTag("confirm-decision"),
                    onClick = {
                        selected = null
                        onAction(decision.action)
                    },
                    enabled = enabled,
                ) { Text(label) }
            },
            dismissButton = {
                TextButton(onClick = { selected = null }) { Text(stringResource(R.string.journey_go_back)) }
            },
        )
    }
}
