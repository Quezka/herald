package io.github.quezka.herald.presentation.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.quezka.herald.R

@Composable
fun Root(vm: MainViewModel, missingPermissions: Boolean, askPermissions: () -> Unit) {
    val live by vm.live.collectAsState()
    val prompt by vm.prompt.collectAsState()
    val open by vm.openRecord.collectAsState()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(open) { if (open != null) tab = 1 }

    val l = live
    if (l != null) {
        LiveScreen(l, onAnswered = vm::answered, onTakeOver = vm::takeOver, onHangUp = vm::hangUp, onClose = vm::closeLive)
    } else {
        Scaffold(
            bottomBar = {
                NavigationBar {
                    listOf(
                        Triple(R.string.tab_call, Icons.Filled.Call, 0),
                        Triple(R.string.tab_history, Icons.Filled.History, 1),
                        Triple(R.string.tab_settings, Icons.Filled.Settings, 2),
                    ).forEach { (label, icon, i) ->
                        NavigationBarItem(
                            selected = tab == i, onClick = { tab = i },
                            icon = { Icon(icon, null) },
                            label = { Text(stringResource(label), style = MaterialTheme.typography.labelMedium) },
                        )
                    }
                }
            },
        ) { pad ->
            Box(Modifier.padding(pad)) {
                when (tab) {
                    0 -> HomeScreen(vm, missingPermissions, askPermissions) { id -> vm.openRecord.value = id }
                    1 -> HistoryScreen(vm)
                    else -> SettingsScreen(vm)
                }
            }
        }
    }

    when (val p = prompt) {
        is Prompt.Pick -> AlertDialog(
            onDismissRequest = vm::dismissPrompt,
            title = { Text(stringResource(R.string.pick_title)) },
            text = {
                LazyColumn {
                    items(p.options) { o ->
                        TextButton(onClick = { vm.pick(o, p.goal) }, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.fillMaxWidth()) {
                                Text(o.name, style = MaterialTheme.typography.titleMedium)
                                Text(listOf(o.label, o.number).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = vm::dismissPrompt) { Text(stringResource(R.string.cancel)) } },
        )
        is Prompt.Confirm -> AlertDialog(
            onDismissRequest = vm::dismissPrompt,
            title = { Text(stringResource(R.string.confirm_title, p.call.target.name), style = MaterialTheme.typography.headlineSmall) },
            text = {
                Column {
                    Text(p.call.target.number, style = MaterialTheme.typography.titleMedium)
                    Text(p.call.goal, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 8.dp))
                    Text(stringResource(R.string.disclosure_note), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 12.dp))
                }
            },
            confirmButton = { Button(onClick = { vm.start(p.call) }) { Text(stringResource(R.string.call_button)) } },
            dismissButton = { TextButton(onClick = vm::dismissPrompt) { Text(stringResource(R.string.cancel)) } },
        )
        null -> Unit
    }
}
