package io.github.quezka.herald.application

import io.github.quezka.herald.domain.CallHistory
import io.github.quezka.herald.domain.CallOutcome
import io.github.quezka.herald.domain.CallRecord
import io.github.quezka.herald.domain.CallAudioChannel
import io.github.quezka.herald.domain.CallTarget
import io.github.quezka.herald.domain.Clock
import io.github.quezka.herald.domain.Language
import io.github.quezka.herald.domain.Limits
import io.github.quezka.herald.domain.LocalLlm
import io.github.quezka.herald.domain.Phase
import io.github.quezka.herald.domain.PhoneLine
import io.github.quezka.herald.domain.PromptBuilder
import io.github.quezka.herald.domain.ResolvedCall
import io.github.quezka.herald.domain.SettingsStore
import io.github.quezka.herald.domain.Speaker
import io.github.quezka.herald.domain.Turn
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class LiveCall(
    val target: CallTarget,
    val goal: String,
    val phase: Phase? = null,
    val transcript: List<Turn> = emptyList(),
    val backend: String = "",
    val outcome: CallOutcome? = null,
    val summary: String? = null,
    val recordId: Long? = null,
)

/**
 * one call at a time ; live state for ui ; save + summary after
 * host = foreground service (infra) -> calls `run`
 */
class CallCoordinator(
    private val line: PhoneLine,
    private val audio: CallAudioChannel,
    private val llms: LlmProvider,
    private val settingsStore: SettingsStore,
    private val history: CallHistory,
    private val notifier: UserNotifier,
    private val clock: Clock,
) {
    private val _live = MutableStateFlow<LiveCall?>(null)
    val live: StateFlow<LiveCall?> = _live.asStateFlow()

    @Volatile private var session: CallSession? = null

    val busy: Boolean get() = _live.value?.let { it.outcome == null } ?: false

    fun takeOver() { session?.takeOver() }
    fun answered() { session?.answered() }
    fun hangUp() { session?.hangUp() }
    fun dismiss() { if (!busy) _live.value = null }

    suspend fun run(call: ResolvedCall): CallRecord {
        val settings = settingsStore.current()
        val llm = llms.active(settings)
        val started = clock.now()
        _live.value = LiveCall(call.target, call.goal, backend = llm.name)
        val s = CallSession(
            line, audio, llm, clock,
            Limits(maxTurns = settings.maxTurns, maxDurationMs = settings.maxDurationSec * 1000L),
            settings.language, settings.userName,
        ) { phase, turns -> _live.value = _live.value?.copy(phase = phase, transcript = turns) }
        session = s
        val result = try {
            s.run(call)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            SessionResult(CallOutcome.FAILED, _live.value?.transcript.orEmpty(), clock.now() - started)
        } finally {
            session = null
        }
        val summary = summarize(call, result, llm, settings.language)
        val record = CallRecord(
            startedAt = started, target = call.target, goal = call.goal, outcome = result.outcome,
            durationMs = result.durationMs, turns = result.transcript, summary = summary, backend = llm.name,
        )
        val id = history.save(record)
        val saved = record.copy(id = id)
        _live.value = _live.value?.copy(outcome = result.outcome, transcript = result.transcript, summary = summary, recordId = id)
        notifier.callFinished(saved)
        return saved
    }

    private suspend fun summarize(call: ResolvedCall, r: SessionResult, llm: LocalLlm, lang: Language): String {
        if (r.transcript.none { it.speaker == Speaker.OTHER }) return PromptBuilder.plainSummary(r.outcome, r.transcript, lang)
        return try {
            llm.generate("You summarize phone calls briefly and accurately.", PromptBuilder.summary(call.goal, r.transcript, r.outcome, lang)).trim()
                .ifBlank { PromptBuilder.plainSummary(r.outcome, r.transcript, lang) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            PromptBuilder.plainSummary(r.outcome, r.transcript, lang)
        }
    }
}
