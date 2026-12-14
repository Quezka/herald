package io.github.quezka.herald.presentation.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.quezka.herald.R
import io.github.quezka.herald.domain.Language
import io.github.quezka.herald.domain.LlmAvailability
import io.github.quezka.herald.domain.LlmBackend

@Composable
fun SettingsScreen(vm: MainViewModel) {
    val s by vm.settings.collectAsState()
    val statuses by vm.llmStatus.collectAsState()
    val note by vm.busyNote.collectAsState()
    LaunchedEffect(Unit) { vm.refreshLlm() }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { vm.importModel(it.toString()) } }

    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
        ScreenTitle(stringResource(R.string.tab_settings))

        TonalCard {
            OutlinedTextField(
                value = s.userName, onValueChange = { v -> vm.updateSettings { it.copy(userName = v) } },
                label = { Text(stringResource(R.string.set_user_name)) },
                supportingText = { Text(stringResource(R.string.set_user_name_hint)) },
                singleLine = true, textStyle = MaterialTheme.typography.bodyLarge, modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.set_language), style = MaterialTheme.typography.titleSmall)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Language.entries.forEachIndexed { i, l ->
                    SegmentedButton(
                        selected = s.language == l, onClick = { vm.updateSettings { it.copy(language = l) } },
                        shape = SegmentedButtonDefaults.itemShape(i, Language.entries.size),
                    ) { Text(if (l == Language.IT) "Italiano" else "English") }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.set_confirm), style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(R.string.set_confirm_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = s.confirmBeforeDial, onCheckedChange = { v -> vm.updateSettings { it.copy(confirmBeforeDial = v) } })
            }
            Text(stringResource(R.string.set_max_duration, formatDuration(s.maxDurationSec * 1000L)), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 16.dp))
            Slider(
                value = s.maxDurationSec.toFloat(), valueRange = 60f..600f, steps = 17,
                onValueChange = { v -> vm.updateSettings { it.copy(maxDurationSec = (v / 30).toInt() * 30) } },
            )
            Text(stringResource(R.string.set_max_turns, s.maxTurns), style = MaterialTheme.typography.titleSmall)
            Slider(
                value = s.maxTurns.toFloat(), valueRange = 2f..12f, steps = 9,
                onValueChange = { v -> vm.updateSettings { it.copy(maxTurns = v.toInt()) } },
            )
        }

        SectionTitle(stringResource(R.string.set_llm))
        TonalCard {
            LlmBackend.entries.forEach { b ->
                Row(
                    Modifier.fillMaxWidth().selectable(selected = s.backend == b, role = Role.RadioButton) { vm.updateSettings { it.copy(backend = b) } }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = s.backend == b, onClick = null)
                    Column(Modifier.padding(start = 12.dp)) {
                        Text(stringResource(backendRes(b)), style = MaterialTheme.typography.titleSmall)
                        statuses.firstOrNull { it.backend == b }?.let { st ->
                            Text(
                                stringResource(availabilityRes(st.availability)) + (st.detail.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            val nano = statuses.firstOrNull { it.backend == LlmBackend.GEMINI_NANO }?.availability
            if (nano == LlmAvailability.DOWNLOADABLE) {
                FilledTonalButton(onClick = vm::downloadNano, modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(56.dp)) {
                    Text(stringResource(R.string.set_download_nano))
                }
            }
            FilledTonalButton(onClick = { picker.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(56.dp)) {
                Text(stringResource(R.string.set_import_model))
            }
            Text(
                stringResource(R.string.set_model_hint), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp),
            )
            note?.let { Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp)) }
        }

        SectionTitle(stringResource(R.string.set_gemini))
        TonalCard {
            Text(stringResource(R.string.set_gemini_body), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

private fun backendRes(b: LlmBackend) = when (b) {
    LlmBackend.AUTO -> R.string.backend_auto
    LlmBackend.GEMINI_NANO -> R.string.backend_nano
    LlmBackend.MEDIAPIPE -> R.string.backend_gemma
}

private fun availabilityRes(a: LlmAvailability) = when (a) {
    LlmAvailability.READY -> R.string.avail_ready
    LlmAvailability.DOWNLOADABLE -> R.string.avail_downloadable
    LlmAvailability.DOWNLOADING -> R.string.avail_downloading
    LlmAvailability.NEEDS_MODEL -> R.string.avail_needs_model
    LlmAvailability.UNAVAILABLE -> R.string.avail_unavailable
}
