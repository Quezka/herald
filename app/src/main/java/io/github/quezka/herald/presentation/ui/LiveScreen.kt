package io.github.quezka.herald.presentation.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.quezka.herald.R
import io.github.quezka.herald.application.LiveCall
import io.github.quezka.herald.domain.Phase
import io.github.quezka.herald.domain.Speaker
import io.github.quezka.herald.domain.Turn

@Composable
fun LiveScreen(live: LiveCall, onAnswered: () -> Unit, onTakeOver: () -> Unit, onHangUp: () -> Unit, onClose: () -> Unit) {
    val ended = live.outcome != null
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(20.dp)) {
        Text(live.target.name, style = MaterialTheme.typography.displaySmall)
        Text(live.target.number, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            if (ended) stringResource(outcomeRes(live.outcome!!)) else stringResource(phaseRes(live.phase)),
            style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(live.backend, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        Transcript(live.transcript, Modifier.weight(1f))
        if (ended) {
            live.summary?.let {
                TonalCard(Modifier.padding(vertical = 12.dp)) {
                    Text(stringResource(R.string.summary), style = MaterialTheme.typography.titleMedium)
                    Text(it, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 6.dp))
                }
            }
            Button(onClick = onClose, modifier = Modifier.fillMaxWidth().height(68.dp), shape = RoundedCornerShape(34.dp)) {
                Text(stringResource(R.string.close), style = MaterialTheme.typography.titleMedium)
            }
        } else {
            if (live.phase == Phase.AWAITING_ANSWER) {
                Button(onClick = onAnswered, modifier = Modifier.fillMaxWidth().height(76.dp), shape = RoundedCornerShape(38.dp)) {
                    Text(stringResource(R.string.answered), style = MaterialTheme.typography.titleLarge)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 12.dp)) {
                FilledTonalButton(
                    onClick = onTakeOver, enabled = live.phase != Phase.TAKEN_OVER,
                    modifier = Modifier.weight(1f).height(72.dp), shape = RoundedCornerShape(36.dp),
                ) { Text(stringResource(R.string.take_over), style = MaterialTheme.typography.titleSmall) }
                Button(
                    onClick = onHangUp,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError),
                    modifier = Modifier.weight(1f).height(72.dp), shape = RoundedCornerShape(36.dp),
                ) { Text(stringResource(R.string.hang_up), style = MaterialTheme.typography.titleSmall) }
            }
        }
    }
}

@Composable
fun Transcript(turns: List<Turn>, modifier: Modifier = Modifier) {
    val state = rememberLazyListState()
    LaunchedEffect(turns.size) { if (turns.isNotEmpty()) state.animateScrollToItem(turns.size - 1) }
    LazyColumn(modifier.fillMaxWidth(), state = state, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(turns) { t -> Bubble(t) }
    }
}

@Composable
private fun Bubble(t: Turn) {
    val ai = t.speaker == Speaker.AI
    val bg = if (ai) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest
    val fg = if (ai) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
    Box(Modifier.fillMaxWidth(), contentAlignment = if (ai) Alignment.CenterEnd else Alignment.CenterStart) {
        Column(Modifier.widthIn(max = 340.dp).background(bg, RoundedCornerShape(20.dp)).padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(
                stringResource(if (ai) R.string.speaker_ai else R.string.speaker_other),
                style = MaterialTheme.typography.labelMedium, color = fg,
            )
            Text(t.text, style = MaterialTheme.typography.bodyLarge, color = fg)
        }
    }
}

private fun phaseRes(p: Phase?): Int = when (p) {
    null -> R.string.phase_dialing
    Phase.AWAITING_ANSWER -> R.string.phase_waiting
    Phase.OPENING, Phase.SPEAKING, Phase.CLOSING -> R.string.phase_speaking
    Phase.THINKING -> R.string.phase_thinking
    Phase.LISTENING -> R.string.phase_listening
    Phase.HANGING_UP, Phase.ENDED -> R.string.phase_ending
    Phase.TAKEN_OVER -> R.string.phase_taken
}
