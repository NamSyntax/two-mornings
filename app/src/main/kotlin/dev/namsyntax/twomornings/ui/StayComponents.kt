package dev.namsyntax.twomornings.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import dev.namsyntax.twomornings.R
import dev.namsyntax.twomornings.model.Stay
import java.util.Locale

internal fun price(amount: Long) = String.format(Locale.US, "%,d ₫", amount)

internal fun time(hour: Int): String {
    val period = if (hour < 12) "AM" else "PM"
    return "${(hour + 11) % 12 + 1} $period"
}

@Composable
internal fun StayPhoto(stay: Stay, modifier: Modifier = Modifier) {
    val (image, label) = when (stay.id) {
        "pine" -> R.drawable.pine to R.string.pine_photo
        "market" -> R.drawable.market to R.string.market_photo
        "garden" -> R.drawable.garden to R.string.garden_photo
        else -> R.drawable.ic_window to R.string.app_name
    }
    AsyncImage(
        model = image,
        contentDescription = stringResource(label),
        contentScale = ContentScale.Crop,
        modifier = modifier.background(MaterialTheme.colorScheme.primaryContainer),
    )
}

@Composable
internal fun RoundButton(
    @DrawableRes icon: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    background: Color = MaterialTheme.colorScheme.surface,
    scale: Float = 1f,
) {
    IconButton(onClick = onClick, modifier = modifier.size(48.dp)) {
        Box(
            modifier = Modifier.size(41.dp).background(background, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(icon), label, Modifier.size(21.dp).scale(scale), tint)
        }
    }
}

@Composable
internal fun SaveButton(stay: Stay, saved: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val scale = animateFloatAsState(
        if (saved) 1.11f else 1f,
        animationSpec = spring(dampingRatio = 0.35f),
        label = "Save stay",
    )
    RoundButton(
        icon = if (saved) R.drawable.ic_heart_full else R.drawable.ic_heart,
        label = stringResource(if (saved) R.string.unsave_stay else R.string.save_stay, stay.name),
        onClick = onClick,
        modifier = modifier,
        tint = if (saved) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
        scale = scale.value,
    )
}
