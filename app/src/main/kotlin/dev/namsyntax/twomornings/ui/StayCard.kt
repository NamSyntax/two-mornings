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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.namsyntax.twomornings.R
import dev.namsyntax.twomornings.model.Stay

@Composable
internal fun StayCard(
    stay: Stay,
    saved: Boolean,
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
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                if (maxWidth.value / LocalDensity.current.fontScale < 325) {
                    Column {
                        Text(stay.name, style = type.headlineMedium)
                        Text(price(stay.totalPrice) + " · " + stringResource(R.string.guests_nights), style = type.labelMedium)
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(stay.name, style = type.headlineMedium, modifier = Modifier.weight(1f))
                        Text(price(stay.totalPrice), style = type.titleMedium)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            FlowRow(
                Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(5.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(painterResource(R.drawable.ic_sun), null, Modifier.size(18.dp), colors.secondary)
                    Text(
                        stringResource(R.string.storage_from, time(stay.arrival.luggageFrom)),
                        style = type.bodySmall, color = colors.onSurfaceVariant,
                    )
                }
                BoxWithConstraints {
                    if (maxWidth.value / LocalDensity.current.fontScale >= 325) {
                        Text(stringResource(R.string.guests_nights), style = type.bodySmall, color = colors.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
