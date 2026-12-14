package io.github.quezka.herald.domain

// pure kotlin ; no android import <- arch test

data class Phone(val number: String, val label: String = "")

data class Contact(val id: Long, val name: String, val phones: List<Phone>)

/** one dial target: who + which number */
data class CallTarget(val name: String, val number: String, val label: String = "")

/** what user asked: free contact text + goal */
data class CallRequest(val to: String, val goal: String)

/** request after contact resolve = ready to dial */
data class ResolvedCall(val target: CallTarget, val goal: String)

enum class Speaker { AI, OTHER }

data class Turn(val speaker: Speaker, val text: String, val atMs: Long)

enum class CallOutcome {
    COMPLETED, LIMIT_REACHED, NO_ANSWER, REMOTE_HUNG_UP, USER_HUNG_UP, TAKEN_OVER, FAILED
}

enum class Language(val tag: String) {
    IT("it-IT"), EN("en-US");

    companion object {
        fun of(code: String?): Language = entries.firstOrNull { it.name.equals(code, true) } ?: IT
    }
}

enum class LlmBackend { AUTO, GEMINI_NANO, MEDIAPIPE }

data class CallRecord(
    val id: Long = 0,
    val startedAt: Long,
    val target: CallTarget,
    val goal: String,
    val outcome: CallOutcome,
    val durationMs: Long,
    val turns: List<Turn>,
    val summary: String,
    val backend: String,
)

data class Settings(
    val userName: String = "",
    val language: Language = Language.IT,
    val confirmBeforeDial: Boolean = true,
    val backend: LlmBackend = LlmBackend.AUTO,
    val modelPath: String? = null,
    val maxDurationSec: Int = 180,
    val maxTurns: Int = 6,
)
