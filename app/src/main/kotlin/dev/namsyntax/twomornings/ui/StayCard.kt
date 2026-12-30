package dev.namsyntax.twomornings.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.namsyntax.twomornings.R
import dev.namsyntax.twomornings.booking.Offer
import dev.namsyntax.twomornings.model.Stay

@Composable
internal fun StayCard(
    stay: Stay,
    saved: Boolean,
    offer: Offer?,
    arrivalHour: Int,
    onClick: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    Column(
        modifier.clip(MaterialTheme.shapes.large).clickable(role = Role.Button, onClick = onClick)
            .padding(bottom = 6.dp),
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1.59f).clip(MaterialTheme.shapes.large),
        ) {
            StayPhoto(stay, Modifier.matchParentSize())
            Box(
                Modifier.matchParentSize().background(
                    Brush.verticalGradient(0.5f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.46f)),
                ),
            )
            SaveButton(stay, saved, onSave, Modifier.align(Alignment.TopEnd).padding(10.dp))
            Row(
                Modifier.align(Alignment.BottomStart).padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(painterResource(R.drawable.ic_pin), null, Modifier.size(17.dp), Color.White)
                Text(stay.area, style = type.labelMedium, color = Color.White)
            }
        }
        Column(Modifier.padding(start = 2.dp, end = 2.dp, top = 12.dp)) {
            Text(
                stay.type.label.uppercase() + "  ·  " + stay.setting.uppercase(),
                color = colors.secondary, style = type.labelSmall,
            )
            Spacer(Modifier.height(3.dp))
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stay.name, style = type.headlineMedium, modifier = Modifier.padding(end = 10.dp))
                if (offer != null) {
                    Text(price(offer.total), style = type.titleMedium)
                }
            }
            Spacer(Modifier.height(6.dp))
            if (offer == null) {
                Text(stringResource(R.string.guest_unavailable), style = type.bodySmall, color = colors.secondary)
            } else {
                val day = offer.nights.first()
                val wait = (day.luggageFrom - arrivalHour).coerceAtLeast(0)
                val bagLabel = when {
                    arrivalHour >= day.checkInFrom -> stringResource(R.string.guest_check_in, time(day.checkInFrom))
                    wait == 0 -> stringResource(R.string.storage_from, time(day.luggageFrom))
                    else -> stringResource(R.string.guest_bags, time(day.luggageFrom), wait)
                }
                FlowRow(
                    Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        Modifier.padding(end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(painterResource(R.drawable.ic_sun), null, Modifier.size(18.dp), colors.secondary)
                        Text(bagLabel, style = type.bodySmall, color = colors.onSurfaceVariant)
                    }
                    Text(
                        guestCount(offer.plan.guests) + " · " + stayLength(offer.plan),
                        style = type.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                if (offer.overBudget()) {
                    Text(
                        stringResource(R.string.guest_above_budget, price(offer.total - offer.plan.budget)),
                        style = type.bodySmall, color = colors.secondary,
                    )
                }
            }
        }
    }
}

internal fun Offer.overBudget() = plan.budget > 0 && total > plan.budget
