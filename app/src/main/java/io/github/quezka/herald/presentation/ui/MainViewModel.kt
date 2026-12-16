package io.github.quezka.herald.presentation.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.quezka.herald.application.HeraldServicesOwner
import io.github.quezka.herald.application.Intake
import io.github.quezka.herald.application.LiveCall
import io.github.quezka.herald.application.SpeechPackStatus
import io.github.quezka.herald.domain.CallRecord
import io.github.quezka.herald.domain.CallRequest
import io.github.quezka.herald.domain.CallTarget
import io.github.quezka.herald.domain.LlmStatus
import io.github.quezka.herald.domain.Resolution
import io.github.quezka.herald.domain.ResolvedCall
import io.github.quezka.herald.domain.Settings
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface Prompt {
    data class Pick(val goal: String, val options: List<CallTarget>) : Prompt
    data class Confirm(val call: ResolvedCall) : Prompt
}

enum class Problem { NOT_FOUND, EMPTY, BUSY, NO_PERMISSION, NO_SPEECH }

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val services = (app as HeraldServicesOwner).services

    val to = MutableStateFlow("")
    val goal = MutableStateFlow("")
    val prompt = MutableStateFlow<Prompt?>(null)
    val problem = MutableStateFlow<Problem?>(null)
    val llmStatus = MutableStateFlow<List<LlmStatus>>(emptyList())
    val speech = MutableStateFlow(SpeechPackStatus.UNKNOWN)
    val busyNote = MutableStateFlow<String?>(null)
    /** history detail to open (from notification) */
    val openRecord = MutableStateFlow<Long?>(null)

    val live: StateFlow<LiveCall?> = services.coordinator.live
    val history: StateFlow<List<CallRecord>> = services.history.all().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val settings: StateFlow<Settings> = services.settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, Settings())

    /** big call button | deep link | share */
    fun submit(request: CallRequest = CallRequest(to.value, goal.value)) {
        problem.value = null
        if (request.to.isBlank() || request.goal.isBlank()) {
            to.value = request.to; goal.value = request.goal
            problem.value = Problem.EMPTY
            return
        }
        if (services.coordinator.busy) {
            to.value = request.to; goal.value = request.goal
            problem.value = Problem.BUSY
            return
        }
        viewModelScope.launch {
            // no pack = ai deaf -> no dial
            val pack = services.speech.status(services.settings.current().language)
            speech.value = pack
            if (pack == SpeechPackStatus.MISSING || pack == SpeechPackStatus.DOWNLOADING) {
                to.value = request.to; goal.value = request.goal
                problem.value = Problem.NO_SPEECH
                return@launch
            }
            when (val r = services.resolve(request.to)) {
                is Resolution.Found -> confirmOrStart(ResolvedCall(r.target, request.goal))
                is Resolution.Ambiguous -> prompt.value = Prompt.Pick(request.goal, r.options)
                Resolution.NotFound -> { to.value = request.to; goal.value = request.goal; problem.value = Problem.NOT_FOUND }
            }
        }
    }

    fun pick(target: CallTarget, goal: String) {
        prompt.value = null
        viewModelScope.launch { confirmOrStart(ResolvedCall(target, goal)) }
    }

    /** from gemini notification: resolved already */
    fun askConfirm(call: ResolvedCall) { prompt.value = Prompt.Confirm(call) }

    private suspend fun confirmOrStart(call: ResolvedCall) {
        if (services.settings.current().confirmBeforeDial) prompt.value = Prompt.Confirm(call) else start(call)
    }

    fun start(call: ResolvedCall) {
        prompt.value = null
        viewModelScope.launch {
            when (services.submit.start(call, confirmed = true)) {
                is Intake.Started -> { to.value = ""; goal.value = "" }
                Intake.Busy -> problem.value = Problem.BUSY
                else -> Unit
            }
        }
    }

    fun dismissPrompt() { prompt.value = null }
    fun noPermission() { problem.value = Problem.NO_PERMISSION }

    fun takeOver() = services.coordinator.takeOver()
    fun answered() = services.coordinator.answered()
    fun hangUp() = services.coordinator.hangUp()
    fun closeLive() = services.coordinator.dismiss()

    fun updateSettings(change: (Settings) -> Settings) {
        viewModelScope.launch { services.settings.update(change); refreshLlm(); refreshSpeech() }
    }

    /** ! never in call: pack check stops shared stt service -> live call goes deaf */
    fun refreshSpeech() {
        if (services.coordinator.busy) return
        viewModelScope.launch {
            val s = services.speech.status(services.settings.current().language)
            speech.value = s
            if (s == SpeechPackStatus.READY && problem.value == Problem.NO_SPEECH) problem.value = null
        }
    }

    fun downloadSpeech() {
        viewModelScope.launch {
            services.speech.download(services.settings.current().language).collect { speech.value = it }
            // scheduled by system: poll ~5 min while app open
            repeat(60) {
                if (speech.value != SpeechPackStatus.DOWNLOADING) return@launch
                delay(5_000)
                if (services.coordinator.busy) return@repeat
                if (services.speech.status(services.settings.current().language) == SpeechPackStatus.READY) { refreshSpeech(); return@launch }
            }
            refreshSpeech()
        }
    }

    fun refreshLlm() {
        viewModelScope.launch { llmStatus.value = runCatching { services.llms.statuses(services.settings.current()) }.getOrDefault(emptyList()) }
    }

    fun downloadNano() {
        viewModelScope.launch {
            busyNote.value = "…"
            busyNote.value = services.llms.downloadNano()
            refreshLlm()
        }
    }

    fun importModel(uri: String) {
        viewModelScope.launch {
            busyNote.value = "…"
            busyNote.value = runCatching {
                val path = services.models.import(uri)
                services.settings.update { it.copy(modelPath = path) }
                path.substringAfterLast('/')
            }.getOrElse { it.message ?: "error" }
            refreshLlm()
        }
    }
}
