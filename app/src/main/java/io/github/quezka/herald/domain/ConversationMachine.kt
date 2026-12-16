package io.github.quezka.herald.domain

enum class Phase { AWAITING_ANSWER, OPENING, THINKING, SPEAKING, LISTENING, CLOSING, HANGING_UP, TAKEN_OVER, ENDED }

sealed interface CallEvent {
    /** line offhook -> wait for first voice */
    data object Connected : CallEvent
    /** user taps "answered" <- app cannot see pickup */
    data object Answered : CallEvent
    data class Heard(val text: String) : CallEvent
    data object Silence : CallEvent
    data object SpeechDone : CallEvent
    data class LlmReplied(val raw: String) : CallEvent
    data object LlmFailed : CallEvent
    /** our hangup done */
    data object HungUp : CallEvent
    data object RemoteHungUp : CallEvent
    data object TakeOver : CallEvent
    data object UserHangUp : CallEvent
}

sealed interface CallAction {
    data class Listen(val timeoutMs: Long) : CallAction
    data class Speak(val text: String) : CallAction
    data object AskLlm : CallAction
    data object HangUp : CallAction
    /** stop ai ; call stays up ; wait remote idle */
    data object ReleaseAudio : CallAction
    data object Done : CallAction
    /** event not valid in phase ; state same ; driver waits next event */
    data object Ignore : CallAction
}

data class Limits(
    val maxTurns: Int = 6,
    val maxDurationMs: Long = 180_000,
    /** from dial, ringing included ; first voice | tap ends it */
    val answerWaitMs: Long = 40_000,
    val listenMs: Long = 10_000,
    val maxSilences: Int = 2,
)

/**
 * pure call state machine ; one event -> one action
 * driver = `application.CallSession` ; tested w/o android
 * stt muted while tts speaks <- driver never listens during `Speak`
 */
class ConversationMachine(
    private val limits: Limits,
    private val opener: String,
    private val goodbye: String,
    private val failure: String,
) {
    var phase: Phase = Phase.AWAITING_ANSWER
        private set
    var aiTurns: Int = 0
        private set
    var outcome: CallOutcome? = null
        private set
    private val turns = mutableListOf<Turn>()
    val transcript: List<Turn> get() = turns.toList()
    private var silences = 0

    fun on(event: CallEvent, elapsedMs: Long): CallAction {
        val overtime = elapsedMs >= limits.maxDurationMs
        // events valid in any live phase
        when (event) {
            CallEvent.RemoteHungUp -> {
                if (outcome == null) outcome = if (phase == Phase.TAKEN_OVER) CallOutcome.TAKEN_OVER else CallOutcome.REMOTE_HUNG_UP
                if (phase == Phase.AWAITING_ANSWER && turns.isEmpty()) outcome = CallOutcome.NO_ANSWER
                phase = Phase.ENDED
                return CallAction.Done
            }
            CallEvent.HungUp -> {
                if (outcome == null) outcome = CallOutcome.COMPLETED
                phase = Phase.ENDED
                return CallAction.Done
            }
            CallEvent.UserHangUp -> {
                if (phase == Phase.ENDED) return CallAction.Done
                if (phase != Phase.TAKEN_OVER) outcome = CallOutcome.USER_HUNG_UP
                phase = Phase.HANGING_UP
                return CallAction.HangUp
            }
            CallEvent.TakeOver -> {
                if (phase == Phase.ENDED || phase == Phase.HANGING_UP) return CallAction.Done
                outcome = CallOutcome.TAKEN_OVER
                phase = Phase.TAKEN_OVER
                return CallAction.ReleaseAudio
            }
            else -> Unit
        }
        if (phase == Phase.ENDED || phase == Phase.TAKEN_OVER) return CallAction.Done

        return when (phase) {
            Phase.AWAITING_ANSWER -> when (event) {
                CallEvent.Connected -> CallAction.Listen(limits.answerWaitMs)
                is CallEvent.Heard, CallEvent.Silence, CallEvent.Answered -> {
                    // "pronto" heard | tap | timeout -> speak anyway
                    if (event is CallEvent.Heard && event.text.isNotBlank()) add(Speaker.OTHER, event.text, elapsedMs)
                    phase = Phase.OPENING
                    add(Speaker.AI, opener, elapsedMs)
                    CallAction.Speak(opener)
                }
                else -> unexpected()
            }
            Phase.OPENING -> when (event) {
                CallEvent.SpeechDone -> think()
                else -> unexpected()
            }
            Phase.THINKING -> when (event) {
                is CallEvent.LlmReplied -> {
                    val reply = PromptBuilder.parse(event.raw)
                    aiTurns++
                    val limit = aiTurns >= limits.maxTurns || overtime
                    when {
                        reply.ends -> close(reply.text.ifBlank { goodbye }, CallOutcome.COMPLETED, elapsedMs)
                        limit -> close(joinSpeech(reply.text, goodbye), CallOutcome.LIMIT_REACHED, elapsedMs)
                        reply.text.isBlank() -> listen()
                        else -> {
                            add(Speaker.AI, reply.text, elapsedMs)
                            phase = Phase.SPEAKING
                            CallAction.Speak(reply.text)
                        }
                    }
                }
                CallEvent.LlmFailed -> close(failure, CallOutcome.FAILED, elapsedMs)
                else -> unexpected()
            }
            Phase.SPEAKING -> when (event) {
                CallEvent.SpeechDone -> if (overtime) close(goodbye, CallOutcome.LIMIT_REACHED, elapsedMs) else listen()
                else -> unexpected()
            }
            Phase.LISTENING -> when (event) {
                is CallEvent.Heard -> {
                    if (event.text.isBlank()) return onSilence(overtime, elapsedMs)
                    silences = 0
                    add(Speaker.OTHER, event.text, elapsedMs)
                    if (overtime) close(goodbye, CallOutcome.LIMIT_REACHED, elapsedMs) else think()
                }
                CallEvent.Silence -> onSilence(overtime, elapsedMs)
                else -> unexpected()
            }
            Phase.CLOSING -> when (event) {
                CallEvent.SpeechDone -> {
                    phase = Phase.HANGING_UP
                    CallAction.HangUp
                }
                else -> unexpected()
            }
            Phase.HANGING_UP -> unexpected()
            Phase.TAKEN_OVER, Phase.ENDED -> CallAction.Done
        }
    }

    private fun onSilence(overtime: Boolean, elapsedMs: Long): CallAction {
        silences++
        return if (silences >= limits.maxSilences || overtime) close(goodbye, CallOutcome.LIMIT_REACHED, elapsedMs) else listen()
    }

    private fun think(): CallAction {
        phase = Phase.THINKING
        return CallAction.AskLlm
    }

    private fun listen(): CallAction {
        phase = Phase.LISTENING
        return CallAction.Listen(limits.listenMs)
    }

    private fun close(text: String, why: CallOutcome, elapsedMs: Long): CallAction {
        outcome = why
        phase = Phase.CLOSING
        add(Speaker.AI, text, elapsedMs)
        return CallAction.Speak(text)
    }

    private fun add(who: Speaker, text: String, at: Long) {
        turns += Turn(who, text.trim(), at)
    }

    private fun unexpected(): CallAction = CallAction.Ignore

    private fun joinSpeech(a: String, b: String): String = listOf(a.trim(), b).filter { it.isNotEmpty() }.joinToString(" ")
}
