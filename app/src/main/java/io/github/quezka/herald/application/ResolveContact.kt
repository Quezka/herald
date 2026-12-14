package io.github.quezka.herald.application

import io.github.quezka.herald.domain.ContactDirectory
import io.github.quezka.herald.domain.ContactMatcher
import io.github.quezka.herald.domain.Resolution

class ResolveContact(private val directory: ContactDirectory) {
    suspend operator fun invoke(query: String): Resolution {
        if (ContactMatcher.isNumber(query)) return ContactMatcher.resolve(query, emptyList())
        // directory search = broad (contains) ; matcher ranks
        val words = ContactMatcher.normalizeName(query).split(' ').filter { it.length >= 2 }
        val pool = (listOf(query) + words).distinct().flatMap { directory.search(it) }.distinctBy { it.id }
        return ContactMatcher.resolve(query, pool)
    }
}
