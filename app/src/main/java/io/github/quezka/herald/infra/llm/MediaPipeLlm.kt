package io.github.quezka.herald.infra.llm

import android.content.Context
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import io.github.quezka.herald.domain.LlmAvailability
import io.github.quezka.herald.domain.LlmBackend
import io.github.quezka.herald.domain.LlmStatus
import io.github.quezka.herald.domain.LocalLlm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * fallback: mediapipe llm inference + gemma `.task` file user imports
 * e.g. `gemma3-1b-it-int4.task` | `gemma-3n-e2b-it-int4.task`
 */
class MediaPipeLlm(private val context: Context, private val modelPath: String?) : LocalLlm {
    override val name = "Gemma (MediaPipe)" + (modelPath?.let { " · " + File(it).name } ?: "")
    @Volatile private var engine: LlmInference? = null

    override suspend fun status(): LlmStatus = when {
        modelPath == null || !File(modelPath).exists() -> LlmStatus(LlmBackend.MEDIAPIPE, LlmAvailability.NEEDS_MODEL)
        else -> LlmStatus(LlmBackend.MEDIAPIPE, LlmAvailability.READY, File(modelPath).name)
    }

    /** backend in use: `GPU` | `CPU` ; ? before first call */
    @Volatile var activeBackend: LlmInference.Backend? = null
        private set

    // gpu first (pixel 9 mali gpu) ; model !gpu | driver err -> cpu
    private fun engine(): LlmInference = engine ?: synchronized(this) {
        engine ?: run {
            val path = requireNotNull(modelPath) { "no model" }
            fun build(b: LlmInference.Backend) = LlmInference.createFromOptions(
                context,
                LlmInference.LlmInferenceOptions.builder()
                    .setModelPath(path)
                    .setMaxTokens(1024)
                    .setPreferredBackend(b)
                    .build(),
            ).also { activeBackend = b }
            runCatching { build(LlmInference.Backend.GPU) }.getOrElse { build(LlmInference.Backend.CPU) }
        }.also { engine = it }
    }

    override suspend fun generate(system: String, prompt: String): String = withContext(Dispatchers.Default) {
        // gemma chat template ; system folded into user turn <- gemma no system role
        val text = "<start_of_turn>user\n$system\n\n$prompt<end_of_turn>\n<start_of_turn>model\n"
        engine().generateResponse(text).substringBefore("<end_of_turn>")
    }

    fun close() { engine?.close(); engine = null }
}
