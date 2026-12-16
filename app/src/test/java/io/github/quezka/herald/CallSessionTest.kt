package io.github.quezka.herald

import io.github.quezka.herald.application.CallSession
import io.github.quezka.herald.domain.CallAudioChannel
import io.github.quezka.herald.domain.CallOutcome
import io.github.quezka.herald.domain.CallTarget
import io.github.quezka.herald.domain.Clock
import io.github.quezka.herald.domain.Language
import io.github.quezka.herald.domain.LineState
import io.github.quezka.herald.domain.Limits
import io.github.quezka.herald.domain.LlmAvailability
import io.github.quezka.herald.domain.LlmBackend
import io.github.quezka.herald.domain.LlmStatus
import io.github.quezka.herald.domain.LocalLlm
import io.github.quezka.herald.domain.PhoneLine
import io.github.quezka.herald.domain.ResolvedCall
import io.github.quezka.herald.domain.Speaker
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CallSessionTest {
    private class FakeLine : PhoneLine {
        override val state = MutableStateFlow(LineState.IDLE)
        var dialed: String? = null
        var hungUp = false
        override suspend fun dial(number: String) { dialed = number; state.value = LineState.OFFHOOK }
        override suspend fun hangUp(): Boolean { hungUp = true; state.value = LineState.IDLE; return true }
    }

    private class FakeAudio(private val heard: ArrayDeque<String?>, private val blockListen: Boolean = false) : CallAudioChannel {
        val spoken = mutableListOf<String>()
        var opened = false
        var closed = false
        override suspend fun open(language: Language) { opened = true }
        override suspend fun speak(text: String) { spoken += text }
        override suspend fun listen(timeoutMs: Long): String? = if (blockListen && heard.isEmpty()) awaitCancellation() else heard.removeFirstOrNull()
        override fun interrupt() {}
        override suspend fun close() { closed = true }
    }

    private class FakeLlm(private val replies: ArrayDeque<String>) : LocalLlm {
        override val name = "fake"
        override suspend fun status() = LlmStatus(LlmBackend.AUTO, LlmAvailability.READY)
        override suspend fun generate(system: String, prompt: String): String = replies.removeFirst()
    }

    private val clock = object : Clock { override fun now() = 0L }
    private val call = ResolvedCall(CallTarget("Mamma", "333"), "dille che arrivo tardi")

    @Test fun `full call dials speaks listens and hangs up`() = runTest {
        val line = FakeLine()
        val audio = FakeAudio(ArrayDeque(listOf("Pronto?", "Va bene, a dopo")))
        val llm = FakeLlm(ArrayDeque(listOf("Arriva tardi, verso le nove.", "Perfetto, ciao! [FINE]")))
        val r = CallSession(line, audio, llm, clock, Limits(), Language.IT, "Arseniy").run(call)
        assertEquals("333", line.dialed)
        assertEquals(CallOutcome.COMPLETED, r.outcome)
        assertTrue(line.hungUp && audio.opened && audio.closed)
        assertTrue(audio.spoken.first().contains("assistente IA di Arseniy"))
        assertEquals(listOf(Speaker.OTHER, Speaker.AI, Speaker.AI, Speaker.OTHER, Speaker.AI), r.transcript.map { it.speaker })
    }

    @Test fun `user hang up cancels listening`() = runTest {
        val line = FakeLine()
        val audio = FakeAudio(ArrayDeque(listOf("Pronto?")), blockListen = true)
        val llm = FakeLlm(ArrayDeque(listOf("Arriva tardi.")))
        val session = CallSession(line, audio, llm, clock, Limits(), Language.IT, "A")
        val job = launch {
            val r = session.run(call)
            assertEquals(CallOutcome.USER_HUNG_UP, r.outcome)
        }
        testScheduler.advanceUntilIdle()
        session.hangUp()
        job.join()
        assertTrue(line.hungUp)
    }

    @Test fun `remote hang up ends call`() = runTest {
        val line = FakeLine()
        val audio = FakeAudio(ArrayDeque(listOf("Pronto?")), blockListen = true)
        val session = CallSession(line, audio, FakeLlm(ArrayDeque(listOf("Ciao."))), clock, Limits(), Language.IT, "A")
        val job = launch { assertEquals(CallOutcome.REMOTE_HUNG_UP, session.run(call).outcome) }
        testScheduler.advanceUntilIdle()
        line.state.value = LineState.IDLE
        job.join()
    }

    @Test fun `answered tap starts opener, late tap changes nothing`() = runTest {
        val line = FakeLine()
        val audio = FakeAudio(ArrayDeque(), blockListen = true)
        val session = CallSession(line, audio, FakeLlm(ArrayDeque(listOf("Arriva tardi."))), clock, Limits(), Language.IT, "A")
        val job = launch { session.run(call) }
        testScheduler.advanceUntilIdle()
        assertTrue(audio.spoken.isEmpty())
        session.answered()
        testScheduler.advanceUntilIdle()
        assertEquals(2, audio.spoken.size)
        session.answered()
        testScheduler.advanceUntilIdle()
        assertEquals(2, audio.spoken.size)
        session.hangUp()
        job.join()
    }
}
