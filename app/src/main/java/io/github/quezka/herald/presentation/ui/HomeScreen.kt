package io.github.quezka.herald.presentation.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import io.github.quezka.herald.R
import io.github.quezka.herald.application.SpeechPackStatus

@Composable
fun HomeScreen(vm: MainViewModel, missingPermissions: Boolean, askPermissions: () -> Unit, openHistory: (Long) -> Unit) {
    val to by vm.to.collectAsState()
    val goal by vm.goal.collectAsState()
    val problem by vm.problem.collectAsState()
    val speech by vm.speech.collectAsState()
    val history by vm.history.collectAsState()

    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
        ScreenTitle(stringResource(R.string.app_name))
        Text(stringResource(R.string.home_intro), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(16.dp))

        if (missingPermissions) {
            TonalCard {
                Text(stringResource(R.string.perm_title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.perm_body), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 8.dp))
                FilledTonalButton(onClick = askPermissions, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text(stringResource(R.string.perm_grant)) }
            }
            Spacer(Modifier.height(16.dp))
        }

        if (speech == SpeechPackStatus.MISSING || speech == SpeechPackStatus.DOWNLOADING || speech == SpeechPackStatus.FAILED) {
            TonalCard {
                Text(stringResource(R.string.speech_title), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(
                        when (speech) {
                            SpeechPackStatus.DOWNLOADING -> R.string.speech_downloading
                            SpeechPackStatus.FAILED -> R.string.speech_failed
                            else -> R.string.speech_body
                        },
                    ),
                    style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 8.dp),
                )
                if (speech != SpeechPackStatus.DOWNLOADING) {
                    FilledTonalButton(onClick = vm::downloadSpeech, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text(stringResource(R.string.speech_download)) }
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        TonalCard {
            Text(stringResource(R.string.new_call), style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = to, onValueChange = { vm.to.value = it },
                label = { Text(stringResource(R.string.field_to)) },
                placeholder = { Text(stringResource(R.string.field_to_hint)) },
                singleLine = true, textStyle = MaterialTheme.typography.bodyLarge,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = goal, onValueChange = { vm.goal.value = it },
                label = { Text(stringResource(R.string.field_goal)) },
                placeholder = { Text(stringResource(R.string.field_goal_hint)) },
                minLines = 3, textStyle = MaterialTheme.typography.bodyLarge,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )
            problem?.let {
                Text(
                    stringResource(
                        when (it) {
                            Problem.NOT_FOUND -> R.string.problem_not_found
                            Problem.EMPTY -> R.string.problem_empty
                            Problem.BUSY -> R.string.problem_busy
                            Problem.NO_SPEECH -> R.string.problem_speech
                            Problem.NO_PERMISSION -> R.string.problem_permission
                        },
                    ),
                    color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { if (missingPermissions) vm.noPermission() else vm.submit() },
                shape = RoundedCornerShape(36.dp),
                modifier = Modifier.fillMaxWidth().height(76.dp),
            ) {
                Icon(Icons.Filled.Call, null, Modifier.size(30.dp))
                Spacer(Modifier.width(12.dp))
                Text(stringResource(R.string.call_button), style = MaterialTheme.typography.titleLarge)
            }
            Text(
                stringResource(R.string.disclosure_note), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 10.dp),
            )
        }

        if (history.isNotEmpty()) {
            SectionTitle(stringResource(R.string.last_calls))
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                history.take(3).forEach { r ->
                    TonalCard(onClick = { openHistory(r.id) }) {
                        Text(r.target.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            formatWhen(r.startedAt) + " · " + stringResource(outcomeRes(r.outcome)),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(r.summary, style = MaterialTheme.typography.bodyMedium, maxLines = 3, modifier = Modifier.padding(top = 6.dp))
                    }
                }
            }
        }
    }
}
