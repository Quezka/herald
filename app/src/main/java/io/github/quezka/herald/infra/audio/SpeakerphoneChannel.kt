package io.github.quezka.herald.infra.audio

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import io.github.quezka.herald.domain.CallAudioChannel
import io.github.quezka.herald.domain.Language
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume

/**
 * call audio via loudspeaker: 3rd-party app !can touch call audio stream
 * tts plays on speaker -> phone mic sends it to other side
 * other side voice from speaker -> mic -> `SpeechRecognizer`
 * risk: echo + room noise ; quiet room need
 */
class SpeakerphoneChannel(private val context: Context) : CallAudioChannel {
    private val main = android.os.Handler(android.os.Looper.getMainLooper())
    private val audioManager = context.getSystemService(AudioManager::class.java)
    private var tts: TextToSpeech? = null
    private var recognizer: SpeechRecognizer? = null
    private var language = Language.IT
    private var onDevice = false
    private var oldMode: Int? = null
    private var oldSpeaker: Boolean? = null

    override suspend fun open(language: Language) = withContext(Dispatchers.Main) {
        this@SpeakerphoneChannel.language = language
        routeToSpeaker()
        tts = initTts(language)
        recognizer = newRecognizer()
    }

    private fun routeToSpeaker() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val speaker = audioManager.availableCommunicationDevices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
            if (speaker != null && audioManager.setCommunicationDevice(speaker)) return
        }
        // fallback: old api
        oldMode = audioManager.mode
        @Suppress("DEPRECATION")
        oldSpeaker = audioManager.isSpeakerphoneOn
        audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
        @Suppress("DEPRECATION")
        audioManager.isSpeakerphoneOn = true
    }

    private suspend fun initTts(language: Language): TextToSpeech {
        val ready = CompletableDeferred<Int>()
        val engine = TextToSpeech(context) { ready.complete(it) }
        val status = withTimeoutOrNull(5_000) { ready.await() } ?: TextToSpeech.ERROR
        check(status == TextToSpeech.SUCCESS) { "tts init failed" }
        engine.language = Locale.forLanguageTag(language.tag)
        // voice comm usage -> follows communication device = speaker
        engine.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build(),
        )
        return engine
    }

    private fun newRecognizer(): SpeechRecognizer =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) {
            onDevice = true
            SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        } else {
            onDevice = false
            SpeechRecognizer.createSpeechRecognizer(context)
        }

    override suspend fun speak(text: String) = withContext(Dispatchers.Main) {
        val engine = tts ?: return@withContext
        if (text.isBlank()) return@withContext
        val id = UUID.randomUUID().toString()
        suspendCancellableCoroutine { cont ->
            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) { Log.i("Herald", "tts start") }
                override fun onDone(utteranceId: String?) { if (utteranceId == id && cont.isActive) cont.resume(Unit) }
                @Deprecated("old api")
                override fun onError(utteranceId: String?) { if (utteranceId == id && cont.isActive) cont.resume(Unit) }
                override fun onStop(utteranceId: String?, interrupted: Boolean) { if (utteranceId == id && cont.isActive) cont.resume(Unit) }
            })
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, Bundle(), id)
            cont.invokeOnCancellation { engine.stop() }
        }
    }

    /** recognizer ends ~5s after no speech -> restart until deadline */
    override suspend fun listen(timeoutMs: Long): String? {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (true) {
            val left = deadline - System.currentTimeMillis()
            if (left < 800) return null
            listenOnce(left)?.let { return it }
            // instant err (busy | no mic) -> no tight loop
            delay(250)
        }
    }

    private suspend fun listenOnce(timeoutMs: Long): String? = withContext(Dispatchers.Main) {
        val r = recognizer ?: return@withContext null
        withTimeoutOrNull(timeoutMs + 6_000) {
            suspendCancellableCoroutine { cont ->
                var partial: String? = null
                r.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) { Log.i("Herald", "stt ready") }
                    override fun onBeginningOfSpeech() { Log.i("Herald", "stt voice") }
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() {}
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                    override fun onPartialResults(partialResults: Bundle?) {
                        partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.takeIf { it.isNotBlank() } ?: partial
                    }
                    override fun onResults(results: Bundle?) {
                        val best = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.takeIf { it.isNotBlank() }
                        if (cont.isActive) cont.resume(best ?: partial)
                    }
                    override fun onError(error: Int) {
                        Log.i("Herald", "stt error $error")
                        // 12 | 13 = no language pack -> other recognizer, still offline
                        if (onDevice && (error == ERROR_LANGUAGE_NOT_SUPPORTED || error == ERROR_LANGUAGE_UNAVAILABLE)) {
                            onDevice = false
                            main.post { if (recognizer === r) { r.destroy(); recognizer = SpeechRecognizer.createSpeechRecognizer(context) } }
                        }
                        // 11 = service died -> this recognizer never works again
                        if (error == ERROR_SERVER_DISCONNECTED) main.post { if (recognizer === r) { r.destroy(); recognizer = newRecognizer() } }
                        if (cont.isActive) cont.resume(heardOnError(error, partial))
                    }
                })
                r.startListening(recognizerIntent())
                cont.invokeOnCancellation { r.cancel() }
            }
        }.also { if (it == null) r.cancel() }
    }

    private fun recognizerIntent() = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.tag)
        putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1_200L)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1_500L)
    }

    override fun interrupt() {
        tts?.stop()
        // recognizer = main thread only
        main.post { recognizer?.cancel() }
    }

    override suspend fun close() = withContext(Dispatchers.Main) {
        tts?.stop(); tts?.shutdown(); tts = null
        recognizer?.destroy(); recognizer = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) audioManager.clearCommunicationDevice()
        oldMode?.let { audioManager.mode = it }
        @Suppress("DEPRECATION")
        oldSpeaker?.let { audioManager.isSpeakerphoneOn = it }
        oldMode = null; oldSpeaker = null
    }

    private companion object {
        // = `SpeechRecognizer.ERROR_*` (api 31)
        const val ERROR_SERVER_DISCONNECTED = 11
        const val ERROR_LANGUAGE_NOT_SUPPORTED = 12
        const val ERROR_LANGUAGE_UNAVAILABLE = 13
    }
}

/**
 * stt err -> text heard | null = silence
 * no match: drop partial <- ring tone gives fake partial -> opener spoken before pickup
 * other err: keep partial
 */
internal fun heardOnError(error: Int, partial: String?): String? = if (error == SpeechRecognizer.ERROR_NO_MATCH) null else partial
