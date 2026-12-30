package dev.namsyntax.twomornings.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.namsyntax.twomornings.R
import dev.namsyntax.twomornings.booking.ReviewInput
import dev.namsyntax.twomornings.booking.valid

@Composable
internal fun ReviewSummary(review: ReviewInput) {
    JourneyPanel {
        JourneyHeading(stringResource(R.string.journey_review))
        Text(
            pluralStringResource(R.plurals.journey_stars, review.stars, review.stars),
            style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.secondary,
        )
        JourneyBody(
            stringResource(
                if (review.luggageMatched) R.string.journey_matched else R.string.journey_mismatch,
            ),
        )
        if (review.comment.isNotBlank()) JourneyBody(review.comment)
    }
}

@Composable
internal fun ReviewEditor(tripId: String, enabled: Boolean, onSubmit: (ReviewInput) -> Unit) {
    var stars by rememberSaveable(tripId) { mutableIntStateOf(0) }
    var matched by rememberSaveable(tripId) { mutableStateOf<Boolean?>(null) }
    var comment by rememberSaveable(tripId) { mutableStateOf("") }
    JourneyPanel {
        JourneyHeading(stringResource(R.string.journey_how_stay))
        JourneyBody(stringResource(R.string.journey_rate))
        FlowRow(
            Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            for (rating in 1..5) {
                val label = pluralStringResource(R.plurals.journey_stars, rating, rating)
                val selected = rating == stars
                Surface(
                    modifier = Modifier.clip(MaterialTheme.shapes.medium)
                        .selectable(selected, role = Role.RadioButton) { stars = rating }
                        .semantics { contentDescription = label },
                    shape = MaterialTheme.shapes.medium,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Box(Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp), contentAlignment = Alignment.Center) {
                        Text(rating.toString(), style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
        Text(stringResource(R.string.journey_luggage_question), style = MaterialTheme.typography.titleSmall)
        FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            for (answer in listOf(true, false)) {
                Row(
                    Modifier.heightIn(min = 48.dp).selectable(matched == answer, role = Role.RadioButton) {
                        matched = answer
                    },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    RadioButton(selected = matched == answer, onClick = null)
                    Text(stringResource(if (answer) R.string.journey_yes else R.string.journey_no))
                }
            }
        }
        OutlinedTextField(
            value = comment, onValueChange = { if (it.length <= 500) comment = it },
            modifier = Modifier.fillMaxWidth(), minLines = 3, maxLines = 6, shape = MaterialTheme.shapes.medium,
            label = { Text(stringResource(R.string.journey_comment)) },
            supportingText = { Text(stringResource(R.string.journey_count, comment.length)) },
        )
        val input = ReviewInput(stars, matched == true, comment.trim())
        JourneyButton(
            stringResource(R.string.journey_submit_review), enabled && matched != null && input.valid(),
        ) { onSubmit(input) }
    }
}
