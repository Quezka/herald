package io.github.quezka.herald.presentation.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.quezka.herald.R
import io.github.quezka.herald.domain.CallOutcome
import java.text.DateFormat
import java.util.Date

@Composable
fun ScreenTitle(text: String) {
    Text(text, style = MaterialTheme.typography.displaySmall, modifier = Modifier.padding(top = 20.dp, bottom = 12.dp))
}

@Composable
fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
}

/** tonal card ; plain fill ; no border */
@Composable
fun TonalCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    val shape = RoundedCornerShape(24.dp)
    val inner: @Composable ColumnScope.() -> Unit = { Column(Modifier.padding(20.dp), content = content) }
    if (onClick != null) Card(onClick = onClick, modifier = modifier.fillMaxWidth(), shape = shape, colors = colors, content = inner)
    else Card(modifier = modifier.fillMaxWidth(), shape = shape, colors = colors, content = inner)
}

fun outcomeRes(o: CallOutcome): Int = when (o) {
    CallOutcome.COMPLETED -> R.string.outcome_completed
    CallOutcome.LIMIT_REACHED -> R.string.outcome_limit
    CallOutcome.NO_ANSWER -> R.string.outcome_no_answer
    CallOutcome.REMOTE_HUNG_UP -> R.string.outcome_remote
    CallOutcome.USER_HUNG_UP -> R.string.outcome_user
    CallOutcome.TAKEN_OVER -> R.string.outcome_taken
    CallOutcome.FAILED -> R.string.outcome_failed
}

fun formatWhen(ms: Long): String = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(ms))

fun formatDuration(ms: Long): String {
    val s = ms / 1000
    return "%d:%02d".format(s / 60, s % 60)
}
