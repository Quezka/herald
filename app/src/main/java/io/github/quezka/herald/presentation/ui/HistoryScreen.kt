package io.github.quezka.herald.presentation.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.quezka.herald.R
import io.github.quezka.herald.domain.Speaker

@Composable
fun HistoryScreen(vm: MainViewModel) {
    val history by vm.history.collectAsState()
    val open by vm.openRecord.collectAsState()
    var expanded by rememberSaveable { mutableStateOf<Long?>(null) }
    if (open != null) { expanded = open; vm.openRecord.value = null }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 0.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { ScreenTitle(stringResource(R.string.tab_history)) }
        if (history.isEmpty()) item {
            Text(stringResource(R.string.history_empty), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(history, key = { it.id }) { r ->
            TonalCard(onClick = { expanded = if (expanded == r.id) null else r.id }) {
                Text(r.target.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    formatWhen(r.startedAt) + " · " + formatDuration(r.durationMs) + " · " + stringResource(outcomeRes(r.outcome)),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(stringResource(R.string.goal_prefix, r.goal), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp))
                Text(r.summary, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 6.dp))
                if (expanded == r.id) {
                    Column(Modifier.padding(top = 12.dp).heightIn(max = 2000.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(stringResource(R.string.transcript), style = MaterialTheme.typography.titleSmall)
                        r.turns.forEach { t ->
                            Text(
                                stringResource(if (t.speaker == Speaker.AI) R.string.speaker_ai else R.string.speaker_other) + ": " + t.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (t.speaker == Speaker.AI) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Text(r.backend, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        item { Text("", Modifier.padding(bottom = 12.dp)) }
    }
}
