package io.github.quezka.herald

import io.github.quezka.herald.domain.CallRequest
import io.github.quezka.herald.domain.RequestParser
import org.junit.Assert.assertEquals
import org.junit.Test

class RequestParserTest {
    @Test fun parses() {
        assertEquals(CallRequest("mamma", "dille che arrivo tardi"), RequestParser.parse("chiama mamma, dille che arrivo tardi"))
        assertEquals(CallRequest("Luca Rossi", "chiedi se domani c'è"), RequestParser.parse("Telefona a Luca Rossi e chiedi se domani c'è"))
        assertEquals(CallRequest("mum", "tell her I'm late"), RequestParser.parse("call mum and tell her I'm late"))
        assertEquals(CallRequest("Anna", ""), RequestParser.parse("chiama Anna"))
        assertEquals(CallRequest("", "solo un messaggio"), RequestParser.parse("solo un messaggio"))
    }
}
