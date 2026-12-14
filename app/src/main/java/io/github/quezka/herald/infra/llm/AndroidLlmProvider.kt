package io.github.quezka.herald.infra.llm

import android.content.Context
import io.github.quezka.herald.application.LlmProvider
import io.github.quezka.herald.domain.LlmAvailability
import io.github.quezka.herald.domain.LlmBackend
import io.github.quezka.herald.domain.LlmStatus
import io.github.quezka.herald.domain.LocalLlm
import io.github.quezka.herald.domain.Settings

/** auto: nano if ready ; else gemma file if imported ; else nano (err at call) */
class AndroidLlmProvider(private val context: Context) : LlmProvider {
    private val nano by lazy { GeminiNanoLlm() }
    private var gemma: MediaPipeLlm? = null

    private fun gemma(path: String?): MediaPipeLlm {
        val g = gemma
        if (g != null && g.name.endsWith(path?.substringAfterLast('/') ?: "")) return g
        g?.close()
        return MediaPipeLlm(context, path).also { gemma = it }
    }

    override suspend fun active(settings: Settings): LocalLlm = when (settings.backend) {
        LlmBackend.GEMINI_NANO -> nano
        LlmBackend.MEDIAPIPE -> gemma(settings.modelPath)
        LlmBackend.AUTO -> when {
            nano.status().availability == LlmAvailability.READY -> nano
            gemma(settings.modelPath).status().availability == LlmAvailability.READY -> gemma(settings.modelPath)
            else -> nano
        }
    }

    override suspend fun statuses(settings: Settings): List<LlmStatus> =
        listOf(nano.status(), gemma(settings.modelPath).status())

    override suspend fun downloadNano(): String = runCatching { nano.download() }.getOrElse { it.message ?: "error" }
}
