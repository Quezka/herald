package io.github.quezka.herald.application

import io.github.quezka.herald.domain.CallRecord
import io.github.quezka.herald.domain.Language
import io.github.quezka.herald.domain.LlmStatus
import io.github.quezka.herald.domain.LocalLlm
import io.github.quezka.herald.domain.ResolvedCall
import io.github.quezka.herald.domain.Settings
import kotlinx.coroutines.flow.Flow

// app-level ports ; impl @ infra

/** start the call host (foreground service) */
interface CallLauncher {
    fun launch(call: ResolvedCall)
}

interface UserNotifier {
    /** request from gemini | share -> ask confirm before dial */
    fun askConfirm(call: ResolvedCall)
    fun callFinished(record: CallRecord)
}

/** pick llm backend from settings */
interface LlmProvider {
    suspend fun active(settings: Settings): LocalLlm
    suspend fun statuses(settings: Settings): List<LlmStatus>
    /** gemini nano: start model download ; ret = new status text */
    suspend fun downloadNano(): String
}

interface ModelImporter {
    /** copy picked file (content uri str) into app storage ; ret = local path */
    suspend fun import(uri: String): String
}

/** `UNKNOWN` = phone cannot tell -> calls allowed */
enum class SpeechPackStatus { READY, MISSING, DOWNLOADING, FAILED, UNKNOWN }

/** offline speech recognition data per call language */
interface SpeechPacks {
    suspend fun status(language: Language): SpeechPackStatus
    /** flow ends = done | handed to system (check `status` later) */
    fun download(language: Language): Flow<SpeechPackStatus>
}
