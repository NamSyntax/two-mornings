package dev.namsyntax.twomornings.designsystem

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import dev.namsyntax.twomornings.R

@Composable
fun Wordmark(modifier: Modifier = Modifier) {
    Row(modifier, Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Image(painterResource(R.drawable.ic_window), null, Modifier.size(38.dp))
        val name = stringResource(R.string.app_name)
        Text(
            text = buildAnnotatedString {
                append(name.substringBefore(' ') + " ")
                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(name.substringAfter(' ')) }
            },
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}
