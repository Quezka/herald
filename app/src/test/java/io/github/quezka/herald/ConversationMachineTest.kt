package io.github.quezka.herald

import io.github.quezka.herald.domain.CallAction
import io.github.quezka.herald.domain.CallEvent
import io.github.quezka.herald.domain.CallOutcome
import io.github.quezka.herald.domain.ConversationMachine
import io.github.quezka.herald.domain.Limits
import io.github.quezka.herald.domain.Phase
import io.github.quezka.herald.domain.Speaker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConversationMachineTest {
    private val limits = Limits(maxTurns = 3, maxDurationMs = 60_000, answerWaitMs = 8_000, listenMs = 10_000, maxSilences = 2)
    private fun machine() = ConversationMachine(limits, "OPENER", "BYE", "FAIL")

    /** go to first llm ask */
    private fun ConversationMachine.toThinking() {
        on(CallEvent.Connected, 0)
        on(CallEvent.Heard("pronto"), 1_000)
        on(CallEvent.SpeechDone, 3_000)
    }

    @Test fun `connected listens for answer with answer timeout`() {
        assertEquals(CallAction.Listen(8_000), machine().on(CallEvent.Connected, 0))
    }

    @Test fun `answer heard then opener with ai disclosure then llm`() {
        val m = machine()
        m.on(CallEvent.Connected, 0)
        assertEquals(CallAction.Speak("OPENER"), m.on(CallEvent.Heard("Pronto?"), 1_000))
        assertEquals(listOf(Speaker.OTHER, Speaker.AI), m.transcript.map { it.speaker })
        assertEquals(CallAction.AskLlm, m.on(CallEvent.SpeechDone, 3_000))
        assertEquals(Phase.THINKING, m.phase)
    }

    @Test fun `answer timeout still speaks opener`() {
        val m = machine()
        m.on(CallEvent.Connected, 0)
        assertEquals(CallAction.Speak("OPENER"), m.on(CallEvent.Silence, 8_000))
        assertEquals(1, m.transcript.size)
    }

    @Test fun `normal turn speaks then listens then asks llm again`() {
        val m = machine().apply { toThinking() }
        assertEquals(CallAction.Speak("Arrivo tardi."), m.on(CallEvent.LlmReplied("Arrivo tardi."), 4_000))
        assertEquals(CallAction.Listen(10_000), m.on(CallEvent.SpeechDone, 6_000))
        assertEquals(CallAction.AskLlm, m.on(CallEvent.Heard("ok grazie"), 8_000))
    }

    @Test fun `end token closes and hangs up as completed`() {
        val m = machine().apply { toThinking() }
        assertEquals(CallAction.Speak("Ciao!"), m.on(CallEvent.LlmReplied("Ciao! [FINE]"), 4_000))
        assertEquals(Phase.CLOSING, m.phase)
        assertEquals(CallAction.HangUp, m.on(CallEvent.SpeechDone, 5_000))
        assertEquals(CallAction.Done, m.on(CallEvent.HungUp, 5_500))
        assertEquals(CallOutcome.COMPLETED, m.outcome)
        assertEquals(Phase.ENDED, m.phase)
    }

    @Test fun `max turns appends goodbye and ends as limit`() {
        val m = machine().apply { toThinking() }
        var t = 4_000L
        repeat(2) {
            m.on(CallEvent.LlmReplied("frase"), t); m.on(CallEvent.SpeechDone, t + 1); m.on(CallEvent.Heard("si"), t + 2); t += 10
        }
        assertEquals(CallAction.Speak("ultima BYE"), m.on(CallEvent.LlmReplied("ultima"), t))
        assertEquals(CallOutcome.LIMIT_REACHED, m.outcome)
        assertEquals(3, m.aiTurns)
    }

    @Test fun `overtime after speech closes with goodbye`() {
        val m = machine().apply { toThinking() }
        m.on(CallEvent.LlmReplied("frase"), 4_000)
        assertEquals(CallAction.Speak("BYE"), m.on(CallEvent.SpeechDone, 61_000))
        assertEquals(CallOutcome.LIMIT_REACHED, m.outcome)
    }

    @Test fun `two silences close the call`() {
        val m = machine().apply { toThinking() }
        m.on(CallEvent.LlmReplied("frase"), 4_000)
        m.on(CallEvent.SpeechDone, 5_000)
        assertEquals(CallAction.Listen(10_000), m.on(CallEvent.Silence, 15_000))
        assertEquals(CallAction.Speak("BYE"), m.on(CallEvent.Silence, 25_000))
    }

    @Test fun `llm failure apologises and hangs up`() {
        val m = machine().apply { toThinking() }
        assertEquals(CallAction.Speak("FAIL"), m.on(CallEvent.LlmFailed, 4_000))
        assertEquals(CallOutcome.FAILED, m.outcome)
    }

    @Test fun `take over releases audio and waits for remote end`() {
        val m = machine().apply { toThinking() }
        assertEquals(CallAction.ReleaseAudio, m.on(CallEvent.TakeOver, 4_000))
        assertEquals(CallAction.Done, m.on(CallEvent.LlmReplied("late"), 4_100))
        assertEquals(Phase.TAKEN_OVER, m.phase)
        m.on(CallEvent.RemoteHungUp, 30_000)
        assertEquals(Phase.ENDED, m.phase)
        assertEquals(CallOutcome.TAKEN_OVER, m.outcome)
    }

    @Test fun `user hang up anytime`() {
        val m = machine().apply { toThinking() }
        assertEquals(CallAction.HangUp, m.on(CallEvent.UserHangUp, 4_000))
        m.on(CallEvent.HungUp, 4_100)
        assertEquals(CallOutcome.USER_HUNG_UP, m.outcome)
    }

    @Test fun `remote hang up before any voice is no answer`() {
        val m = machine()
        m.on(CallEvent.Connected, 0)
        m.on(CallEvent.RemoteHungUp, 3_000)
        assertEquals(CallOutcome.NO_ANSWER, m.outcome)
    }

    @Test fun `unexpected event is ignored`() {
        val m = machine()
        m.on(CallEvent.Connected, 0)
        assertEquals(CallAction.Ignore, m.on(CallEvent.SpeechDone, 100))
        assertTrue(m.phase == Phase.AWAITING_ANSWER)
    }
}
