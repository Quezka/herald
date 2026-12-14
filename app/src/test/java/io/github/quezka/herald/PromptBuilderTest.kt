package io.github.quezka.herald

import io.github.quezka.herald.domain.CallOutcome
import io.github.quezka.herald.domain.Language
import io.github.quezka.herald.domain.PromptBuilder
import io.github.quezka.herald.domain.Reply
import io.github.quezka.herald.domain.Speaker
import io.github.quezka.herald.domain.Turn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PromptBuilderTest {
    @Test fun `opener discloses ai and names user`() {
        val it = PromptBuilder.opener("Arseniy", "Mamma", Language.IT)
        assertEquals("Ciao Mamma, sono l'assistente IA di Arseniy, chiamo per conto suo.", it)
        assertTrue(PromptBuilder.opener("", "+39 333", Language.IT).contains("assistente IA"))
        assertTrue(PromptBuilder.opener("Arseniy", "Mum", Language.EN).contains("AI assistant"))
    }

    @Test fun `system prompt holds rules`() {
        val s = PromptBuilder.system("Arseniy", "Mamma", "dille che arrivo tardi", Language.IT)
        assertTrue(s.contains("dille che arrivo tardi"))
        assertTrue(s.contains(PromptBuilder.END_TOKEN))
        assertTrue(s.contains("Never invent"))
        assertTrue(s.contains("italiano"))
        assertTrue(s.contains("short"))
    }

    @Test fun `turn prompt lists transcript`() {
        val p = PromptBuilder.turn(listOf(Turn(Speaker.AI, "Ciao", 0), Turn(Speaker.OTHER, "Dimmi", 1)), Language.IT)
        assertTrue(p.contains("Assistente: Ciao\nInterlocutore: Dimmi"))
    }

    @Test fun `parse strips end token prefix markdown and extra lines`() {
        assertEquals(Reply("Va bene, ciao!", true), PromptBuilder.parse("Assistente: **Va bene, ciao!** [FINE]"))
        assertEquals(Reply("Arrivo alle nove.", false), PromptBuilder.parse("\"Arrivo alle nove.\"\nInterlocutore: ok"))
        assertEquals(Reply("", true), PromptBuilder.parse("[END]"))
    }

    @Test fun `parse cuts long reply at sentence end`() {
        val long = "Prima frase abbastanza lunga da superare il minimo. " + "x".repeat(400)
        val r = PromptBuilder.parse(long)
        assertEquals("Prima frase abbastanza lunga da superare il minimo.", r.text)
        assertFalse(r.ends)
    }

    @Test fun `summary prompt has goal and outcome`() {
        val s = PromptBuilder.summary("goal X", listOf(Turn(Speaker.OTHER, "ok", 0)), CallOutcome.COMPLETED, Language.EN)
        assertTrue(s.contains("goal X") && s.contains("COMPLETED") && s.contains("Other: ok"))
    }
}
