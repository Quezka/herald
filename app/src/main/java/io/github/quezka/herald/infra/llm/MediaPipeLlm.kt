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

    private fun engine(): LlmInference = engine ?: synchronized(this) {
        engine ?: LlmInference.createFromOptions(
            context,
            LlmInference.LlmInferenceOptions.builder()
                .setModelPath(requireNotNull(modelPath) { "no model" })
                .setMaxTokens(1024)
                .build(),
        ).also { engine = it }
    }

    override suspend fun generate(system: String, prompt: String): String = withContext(Dispatchers.Default) {
        // gemma chat template ; system folded into user turn <- gemma no system role
        val text = "<start_of_turn>user\n$system\n\n$prompt<end_of_turn>\n<start_of_turn>model\n"
        engine().generateResponse(text).substringBefore("<end_of_turn>")
    }

    fun close() { engine?.close(); engine = null }
}
