package io.github.quezka.herald.application

import io.github.quezka.herald.domain.CallAction
import io.github.quezka.herald.domain.CallAudioChannel
import io.github.quezka.herald.domain.CallEvent
import io.github.quezka.herald.domain.CallOutcome
import io.github.quezka.herald.domain.Clock
import io.github.quezka.herald.domain.ConversationMachine
import io.github.quezka.herald.domain.Language
import io.github.quezka.herald.domain.LineState
import io.github.quezka.herald.domain.Limits
import io.github.quezka.herald.domain.LocalLlm
import io.github.quezka.herald.domain.Phase
import io.github.quezka.herald.domain.PhoneLine
import io.github.quezka.herald.domain.PromptBuilder
import io.github.quezka.herald.domain.ResolvedCall
import io.github.quezka.herald.domain.Turn
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withTimeoutOrNull

data class SessionResult(val outcome: CallOutcome, val transcript: List<Turn>, val durationMs: Long)

/**
 * drives `ConversationMachine` w/ real ports
 * user cmds (take over | hang up) + remote hangup race current step -> step cancelled
 */
class CallSession(
    private val line: PhoneLine,
    private val audio: CallAudioChannel,
    private val llm: LocalLlm,
    private val clock: Clock,
    private val limits: Limits,
    private val language: Language,
    private val userName: String,
    private val onUpdate: (Phase, List<Turn>) -> Unit = { _, _ -> },
) {
    private val commands = Channel<CallEvent>(Channel.UNLIMITED)

    fun takeOver() { commands.trySend(CallEvent.TakeOver) }
    fun answered() { commands.trySend(CallEvent.Answered) }
    fun hangUp() { commands.trySend(CallEvent.UserHangUp) }

    suspend fun run(call: ResolvedCall, offhookTimeoutMs: Long = 60_000): SessionResult = coroutineScope {
        val start = clock.now()
        val machine = ConversationMachine(
            limits,
            opener = PromptBuilder.opener(userName, call.target.name, language),
            goodbye = PromptBuilder.goodbye(language),
            failure = PromptBuilder.failure(language),
        )
        val system = PromptBuilder.system(userName, call.target.name, call.goal, language)

        line.dial(call.target.number)
        // outgoing: offhook = dialed, not answered <- no precise call state w/o privileged perm
        val up = withTimeoutOrNull(offhookTimeoutMs) { line.state.first { it == LineState.OFFHOOK } }
        if (up == null) {
            line.hangUp()
            return@coroutineScope SessionResult(CallOutcome.NO_ANSWER, emptyList(), clock.now() - start)
        }
        // idle after offhook = other side | network ended call
        val watcher = launch {
            line.state.first { it == LineState.IDLE }
            commands.trySend(CallEvent.RemoteHungUp)
        }
        audio.open(language)
        var audioOpen = true
        try {
            var action = machine.on(CallEvent.Connected, 0)
            onUpdate(machine.phase, machine.transcript)
            while (true) {
                if (action == CallAction.Done && machine.phase == Phase.ENDED) break
                if (action == CallAction.ReleaseAudio) {
                    audio.interrupt()
                    audio.close()
                    audioOpen = false
                }
                val step = async { perform(action, system, machine.transcript) }
                var event: CallEvent
                do {
                    event = select {
                        commands.onReceive { cmd ->
                            // late "answered" tap: keep step running
                            if (cmd != CallEvent.Answered || machine.phase == Phase.AWAITING_ANSWER) { step.cancel(); audio.interrupt() }
                            cmd
                        }
                        step.onAwait { it }
                    }
                } while (event == CallEvent.Answered && machine.phase != Phase.AWAITING_ANSWER)
                action = machine.on(event, clock.now() - start)
                onUpdate(machine.phase, machine.transcript)
            }
        } finally {
            watcher.cancel()
            if (audioOpen) runCatching { audio.close() }
        }
        SessionResult(machine.outcome ?: CallOutcome.FAILED, machine.transcript, clock.now() - start)
    }

    /** one action -> next event ; `Ignore` | `Done` | `ReleaseAudio` = wait cmd only */
    private suspend fun perform(action: CallAction, system: String, transcript: List<Turn>): CallEvent = when (action) {
        is CallAction.Listen -> audio.listen(action.timeoutMs)?.let { CallEvent.Heard(it) } ?: CallEvent.Silence
        is CallAction.Speak -> { audio.speak(action.text); CallEvent.SpeechDone }
        CallAction.AskLlm -> try {
            CallEvent.LlmReplied(llm.generate(system, PromptBuilder.turn(transcript, language)))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            CallEvent.LlmFailed
        }
        CallAction.HangUp -> { line.hangUp(); CallEvent.HungUp }
        CallAction.ReleaseAudio, CallAction.Done, CallAction.Ignore -> awaitCancellation()
    }

    private suspend fun awaitCancellation(): Nothing = kotlinx.coroutines.awaitCancellation()
}
