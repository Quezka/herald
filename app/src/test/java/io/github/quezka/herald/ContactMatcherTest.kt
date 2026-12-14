package io.github.quezka.herald

import io.github.quezka.herald.domain.CallTarget
import io.github.quezka.herald.domain.Contact
import io.github.quezka.herald.domain.ContactMatcher
import io.github.quezka.herald.domain.Phone
import io.github.quezka.herald.domain.Resolution
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactMatcherTest {
    private val book = listOf(
        Contact(1, "Mamma", listOf(Phone("+39 333 111 2222", "Cellulare"))),
        Contact(2, "Luca Rossi", listOf(Phone("333 444", "Cellulare"), Phone("06 1234567", "Casa"))),
        Contact(3, "Luca Bianchi", listOf(Phone("347 000 1111", "Cellulare"))),
        Contact(4, "Nicolò", listOf(Phone("320 1", ""))),
        Contact(5, "Mamma Anna", listOf(Phone("329 9", ""))),
    )

    @Test fun `exact name wins over prefix`() {
        assertEquals(Resolution.Found(CallTarget("Mamma", "+39 333 111 2222", "Cellulare")), ContactMatcher.resolve("mamma", book))
    }

    @Test fun `first name shared is ambiguous`() {
        val r = ContactMatcher.resolve("Luca", book)
        assertTrue(r is Resolution.Ambiguous)
        assertEquals(3, (r as Resolution.Ambiguous).options.size)
    }

    @Test fun `contact with two numbers is ambiguous`() {
        val r = ContactMatcher.resolve("luca rossi", book) as Resolution.Ambiguous
        assertEquals(listOf("Cellulare", "Casa"), r.options.map { it.label })
    }

    @Test fun `accents ignored`() {
        assertEquals("Nicolò", (ContactMatcher.resolve("nicolo", book) as Resolution.Found).target.name)
    }

    @Test fun `number used directly and named if known`() {
        val r = ContactMatcher.resolve("+39 333 111 2222", book) as Resolution.Found
        assertEquals("+393331112222", r.target.number)
        assertEquals("Mamma", r.target.name)
        assertEquals("3201234", (ContactMatcher.resolve("320-123 4", emptyList()) as Resolution.Found).target.number)
    }

    @Test fun `unknown name not found`() {
        assertEquals(Resolution.NotFound, ContactMatcher.resolve("zio", book))
        assertEquals(Resolution.NotFound, ContactMatcher.resolve("  ", book))
    }
}
