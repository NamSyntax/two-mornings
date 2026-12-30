package dev.namsyntax.twomornings.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.namsyntax.twomornings.R
import dev.namsyntax.twomornings.booking.destinationZone
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val localTime = DateTimeFormatter.ofPattern("MMM d, yyyy, h:mm a 'ICT'", Locale.ENGLISH)
    .withZone(destinationZone)
private val dayAndMonth = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.ENGLISH)
internal fun journeyTime(millis: Long): String = localTime.format(Instant.ofEpochMilli(millis))
internal fun journeyDay(date: String): String = dayAndMonth.format(LocalDate.parse(date))

@Composable
internal fun JourneyList(
    title: String,
    busy: Boolean,
    onRefresh: (() -> Unit)?,
    onBack: (() -> Unit)? = null,
    content: LazyListScope.() -> Unit,
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            Modifier.widthIn(max = 704.dp).fillMaxSize().testTag("journey-list"),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "heading") {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val compact = maxWidth.value / LocalDensity.current.fontScale < 330
                    val titleText = @Composable {
                        Text(
                            title, Modifier.semantics { heading() },
                            style = if (onBack == null) MaterialTheme.typography.displaySmall
                                else MaterialTheme.typography.headlineMedium,
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            if (onBack != null) {
                                RoundButton(
                                    R.drawable.ic_back, stringResource(R.string.back), onBack,
                                    background = MaterialTheme.colorScheme.primaryContainer,
                                )
                                Spacer(Modifier.width(10.dp))
                            }
                            Box(Modifier.weight(1f)) { if (!compact) titleText() }
                            if (onRefresh != null) {
                                TextButton(onClick = onRefresh, enabled = !busy) {
                                    Text(stringResource(R.string.journey_refresh))
                                }
                            }
                        }
                        if (compact) titleText()
                    }
                }
            }
            content()
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    }
}

@Composable
internal fun JourneyPanel(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
internal fun JourneyHeading(title: String) {
    Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
}

@Composable
internal fun JourneyBody(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun JourneyMessage(text: String, warning: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        shape = MaterialTheme.shapes.medium,
        color = if (warning) colors.errorContainer else colors.primaryContainer,
        contentColor = if (warning) colors.onErrorContainer else colors.onPrimaryContainer,
    ) {
        Text(text, Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
internal fun JourneyEmpty(
    title: String,
    body: String,
    action: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 36.dp, horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(painterResource(R.drawable.sunrise), null, Modifier.width(144.dp))
        Text(title, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Text(
            body, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
        )
        if (onAction != null && action != null) JourneyButton(action, true, onAction)
    }
}

@Composable
internal fun JourneyButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick, enabled = enabled, shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
    ) { Text(label, textAlign = TextAlign.Center) }
}
