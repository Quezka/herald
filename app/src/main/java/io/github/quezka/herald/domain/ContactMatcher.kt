package io.github.quezka.herald.domain

import java.text.Normalizer

sealed interface Resolution {
    data class Found(val target: CallTarget) : Resolution
    /** >1 match | contact w/ many numbers -> user picks @ app */
    data class Ambiguous(val options: List<CallTarget>) : Resolution
    data object NotFound : Resolution
}

/** pure contact pick ; candidates come from `ContactDirectory` */
object ContactMatcher {

    private val phoneLike = Regex("^[+]?[0-9 ()./-]{3,}$")

    fun isNumber(query: String): Boolean =
        phoneLike.matches(query.trim()) && query.count { it.isDigit() } >= 3

    fun normalizeNumber(raw: String): String {
        val t = raw.trim()
        val digits = t.filter { it.isDigit() }
        return if (t.startsWith("+")) "+$digits" else digits
    }

    fun normalizeName(raw: String): String =
        Normalizer.normalize(raw, Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .lowercase()
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    fun resolve(query: String, candidates: List<Contact>): Resolution {
        val q = query.trim()
        if (q.isEmpty()) return Resolution.NotFound
        if (isNumber(q)) {
            val n = normalizeNumber(q)
            val owner = candidates.firstOrNull { c -> c.phones.any { sameNumber(it.number, n) } }
            return Resolution.Found(CallTarget(owner?.name ?: q, n))
        }
        val nq = normalizeName(q)
        // rank: 0 exact > 1 name starts w/ query > 2 whole word > 3 substring
        val ranked = candidates.filter { it.phones.isNotEmpty() }.mapNotNull { c ->
            val n = normalizeName(c.name)
            val rank = when {
                n == nq -> 0
                n.startsWith("$nq ") -> 1
                n.split(' ').contains(nq) || " $n ".contains(" $nq ") -> 2
                n.contains(nq) -> 3
                else -> null
            }
            rank?.let { it to c }
        }
        if (ranked.isEmpty()) return Resolution.NotFound
        val best = ranked.minOf { it.first }
        val top = ranked.filter { it.first == best }.map { it.second }.distinctBy { it.id }
        val options = top.flatMap { c -> c.phones.distinctBy { normalizeNumber(it.number) }.map { CallTarget(c.name, it.number, it.label) } }
        return if (options.size == 1) Resolution.Found(options.single()) else Resolution.Ambiguous(options)
    }

    private fun sameNumber(a: String, b: String): Boolean {
        val x = normalizeNumber(a).trimStart('+')
        val y = normalizeNumber(b).trimStart('+')
        // compare tail <- +39 prefix may miss on one side
        return x.isNotEmpty() && y.isNotEmpty() && (x.endsWith(y.takeLast(9)) || y.endsWith(x.takeLast(9)))
    }
}
