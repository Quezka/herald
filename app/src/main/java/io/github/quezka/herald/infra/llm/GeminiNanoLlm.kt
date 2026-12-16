package io.github.quezka.herald.infra.llm

import android.util.Log
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import com.google.mlkit.genai.prompt.SystemInstruction
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import io.github.quezka.herald.domain.LlmAvailability
import io.github.quezka.herald.domain.LlmBackend
import io.github.quezka.herald.domain.LlmStatus
import io.github.quezka.herald.domain.LocalLlm
import kotlinx.coroutines.flow.last

/**
 * gemini nano via ml kit genai prompt api (aicore) ; pixel 9 = supported
 * model managed by aicore ; may need download first
 */
class GeminiNanoLlm : LocalLlm {
    override val name = "Gemini Nano"
    private val model: GenerativeModel by lazy { Generation.getClient() }

    override suspend fun status(): LlmStatus {
        val s = runCatching { model.checkStatus() }.getOrElse {
            Log.w("Herald", "gemini nano status failed", it)
            return LlmStatus(LlmBackend.GEMINI_NANO, LlmAvailability.UNAVAILABLE, it.message?.takeIf(String::isNotBlank) ?: it.javaClass.simpleName)
        }
        val a = when (s) {
            FeatureStatus.AVAILABLE -> LlmAvailability.READY
            FeatureStatus.DOWNLOADABLE -> LlmAvailability.DOWNLOADABLE
            FeatureStatus.DOWNLOADING -> LlmAvailability.DOWNLOADING
            else -> LlmAvailability.UNAVAILABLE
        }
        return LlmStatus(LlmBackend.GEMINI_NANO, a)
    }

    suspend fun download(): String = when (val last = model.download().last()) {
        is DownloadStatus.DownloadCompleted -> "ok"
        is DownloadStatus.DownloadFailed -> last.e.message ?: "failed"
        else -> last.toString()
    }

    override suspend fun generate(system: String, prompt: String): String {
        val withSystem = runCatching { model.isSystemPromptAvailable() }.getOrDefault(false)
        val request = if (withSystem) {
            generateContentRequest(SystemInstruction(system), TextPart(prompt)) {
                temperature = 0.4f
                maxOutputTokens = 160
            }
        } else {
            generateContentRequest(TextPart("$system\n\n$prompt")) {
                temperature = 0.4f
                maxOutputTokens = 160
            }
        }
        return model.generateContent(request).candidates.firstOrNull()?.text.orEmpty()
    }
}
