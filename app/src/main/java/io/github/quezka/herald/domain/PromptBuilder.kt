package io.github.quezka.herald.domain

data class Reply(val text: String, val ends: Boolean)

/**
 * all text ai says + llm prompts
 * opener ! disclose ai <- eu ai act art 50 transparency
 */
object PromptBuilder {

    const val END_TOKEN = "[FINE]"
    private val endTokens = listOf(END_TOKEN, "[END]", "<END>", "<FINE>")
    private const val MAX_REPLY_CHARS = 320

    fun opener(userName: String, contactName: String, language: Language): String {
        val name = userName.trim()
        val who = contactName.trim().takeIf { it.isNotEmpty() && !ContactMatcher.isNumber(it) }
        return when (language) {
            Language.IT -> buildString {
                append(if (who != null) "Ciao $who, " else "Ciao, ")
                append(if (name.isNotEmpty()) "sono l'assistente IA di $name, chiamo per conto suo." else "sono un assistente IA e chiamo per conto di chi mi ha chiesto di telefonarti.")
            }
            Language.EN -> buildString {
                append(if (who != null) "Hi $who, " else "Hi, ")
                append(if (name.isNotEmpty()) "I'm $name's AI assistant, calling on their behalf." else "I'm an AI assistant calling on someone's behalf.")
            }
        }
    }

    fun goodbye(language: Language): String = when (language) {
        Language.IT -> "Grazie, buona giornata. Ciao!"
        Language.EN -> "Thank you, have a good day. Bye!"
    }

    fun failure(language: Language): String = when (language) {
        Language.IT -> "Scusa, ho un problema tecnico. Ti farò richiamare. Ciao!"
        Language.EN -> "Sorry, I have a technical problem. You'll be called back. Bye!"
    }

    fun system(userName: String, contactName: String, goal: String, language: Language): String {
        val user = userName.ifBlank { if (language == Language.IT) "l'utente" else "the user" }
        val lang = if (language == Language.IT) "italiano" else "English"
        return """
            You are the AI phone assistant of $user. You are on a live phone call with $contactName, speaking for $user.
            Goal of the call, given by $user: "$goal"
            Rules:
            - You already said you are an AI assistant. Never pretend to be human; if asked, confirm you are an AI.
            - Speak in short, natural spoken sentences: one or two sentences per turn, no lists, no emoji, no markdown.
            - Speak $lang, unless the other person speaks another language: then answer in their language.
            - Stay on the goal. Deliver the message first, then answer questions only about it.
            - Never invent facts, promises, dates, money or commitments that $user did not give you. If asked something you do not know, say you will report it to $user.
            - When the goal is reached or the other person says goodbye, say a short goodbye and end your reply with $END_TOKEN.
            - Reply with only the words to say aloud.
        """.trimIndent()
    }

    fun turn(transcript: List<Turn>, language: Language): String {
        val ai = if (language == Language.IT) "Assistente" else "Assistant"
        val other = if (language == Language.IT) "Interlocutore" else "Other person"
        val lines = transcript.joinToString("\n") { t -> (if (t.speaker == Speaker.AI) ai else other) + ": " + t.text }
        return "Call so far:\n$lines\n\nWrite only the next line of the $ai."
    }

    fun summary(goal: String, transcript: List<Turn>, outcome: CallOutcome, language: Language): String {
        val lines = transcript.joinToString("\n") { (if (it.speaker == Speaker.AI) "AI" else "Other") + ": " + it.text }
        val lang = if (language == Language.IT) "Italian" else "English"
        return """
            Summarize this phone call for the user in $lang, in at most 3 short sentences.
            Say whether the goal was reached and list any answer, request or promise from the other person.
            Do not add facts that are not in the transcript.
            Goal: "$goal"
            Outcome: ${outcome.name}
            Transcript:
            $lines
        """.trimIndent()
    }

    /** raw llm out -> spoken text + end flag */
    fun parse(raw: String): Reply {
        var text = raw.trim()
        val ends = endTokens.any { text.contains(it, ignoreCase = true) }
        endTokens.forEach { text = text.replace(it, "", ignoreCase = true) }
        // drop role prefix | quotes | markdown model may add
        text = text.replace(Regex("^(assistente|assistant|ai|ia)\\s*:\\s*", RegexOption.IGNORE_CASE), "")
            .replace(Regex("[*_#`]"), "")
            .trim()
        // keep only first line <- model may write other side turn too
        text = (text.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() } ?: "").trim('"', '“', '”').trim()
        if (text.length > MAX_REPLY_CHARS) {
            val cut = text.take(MAX_REPLY_CHARS)
            val stop = cut.lastIndexOfAny(charArrayOf('.', '!', '?'))
            text = if (stop > 40) cut.take(stop + 1) else cut
        }
        return Reply(text, ends)
    }

    /** fallback summary if llm fails */
    fun plainSummary(outcome: CallOutcome, transcript: List<Turn>, language: Language): String {
        val other = transcript.filter { it.speaker == Speaker.OTHER }.joinToString(" / ") { it.text }
        return when (language) {
            Language.IT -> "Esito: ${outcome.name.lowercase()}." + if (other.isNotEmpty()) " Ha detto: $other" else ""
            Language.EN -> "Outcome: ${outcome.name.lowercase()}." + if (other.isNotEmpty()) " They said: $other" else ""
        }
    }
}
