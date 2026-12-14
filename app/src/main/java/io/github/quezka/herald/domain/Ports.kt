package io.github.quezka.herald.domain

import kotlinx.coroutines.flow.Flow

// ports = interfaces ; impl @ infra

/**
 * audio path between ai + other side
 * impl now = speakerphone (tts on speaker + mic) ; later sip | bt headset
 */
interface CallAudioChannel {
    /** route call audio to device used by channel */
    suspend fun open(language: Language)

    /** say text ; return when done ; mic muted meanwhile <- echo */
    suspend fun speak(text: String)

    /** listen one utterance ; null = silence until timeout */
    suspend fun listen(timeoutMs: Long): String?

    /** stop speak + listen now ; keep route */
    fun interrupt()

    /** undo route ; release tts + stt */
    suspend fun close()
}

enum class LineState { IDLE, DIALING, OFFHOOK }

/** cellular line from user number */
interface PhoneLine {
    val state: Flow<LineState>
    suspend fun dial(number: String)
    suspend fun hangUp(): Boolean
}

enum class LlmAvailability { READY, DOWNLOADABLE, DOWNLOADING, NEEDS_MODEL, UNAVAILABLE }

data class LlmStatus(val backend: LlmBackend, val availability: LlmAvailability, val detail: String = "")

/** on-device llm ; no network */
interface LocalLlm {
    val name: String
    suspend fun status(): LlmStatus
    suspend fun generate(system: String, prompt: String): String
}

interface ContactDirectory {
    suspend fun search(query: String): List<Contact>
}

interface CallHistory {
    fun all(): Flow<List<CallRecord>>
    suspend fun save(record: CallRecord): Long
    suspend fun get(id: Long): CallRecord?
}

interface SettingsStore {
    val settings: Flow<Settings>
    suspend fun current(): Settings
    suspend fun update(change: (Settings) -> Settings)
}

interface Clock {
    fun now(): Long
}
