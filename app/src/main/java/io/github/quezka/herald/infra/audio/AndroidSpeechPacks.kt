package io.github.quezka.herald.infra.audio

import android.content.Context
import android.content.Intent
import android.os.Build
import android.speech.ModelDownloadListener
import android.speech.RecognitionSupport
import android.speech.RecognitionSupportCallback
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import io.github.quezka.herald.application.SpeechPackStatus
import io.github.quezka.herald.application.SpeechPacks
import io.github.quezka.herald.domain.Language
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * offline speech pack per language ; phone w/ other system language = pack absent -> stt err 13 every time
 * check = api 33+ ; `UNKNOWN` below | no on-device recognizer | no reply
 */
class AndroidSpeechPacks(private val context: Context) : SpeechPacks {

    override suspend fun status(language: Language): SpeechPackStatus {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || !SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) return SpeechPackStatus.UNKNOWN
        val s = withContext(Dispatchers.Main) { withTimeoutOrNull(5_000) { support(language) } } ?: return SpeechPackStatus.UNKNOWN
        Log.i("Herald", "stt packs installed=${s.installedOnDeviceLanguages} pending=${s.pendingOnDeviceLanguages} supported=${s.supportedOnDeviceLanguages}")
        return when {
            s.installedOnDeviceLanguages.has(language) -> SpeechPackStatus.READY
            s.pendingOnDeviceLanguages.has(language) -> SpeechPackStatus.DOWNLOADING
            s.supportedOnDeviceLanguages.has(language) -> SpeechPackStatus.MISSING
            else -> SpeechPackStatus.UNKNOWN
        }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private suspend fun support(language: Language): RecognitionSupport? = suspendCancellableCoroutine { cont ->
        val r = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        r.checkRecognitionSupport(intent(language), ContextCompat.getMainExecutor(context), object : RecognitionSupportCallback {
            override fun onSupportResult(recognitionSupport: RecognitionSupport) { r.destroy(); if (cont.isActive) cont.resume(recognitionSupport) }
            override fun onError(error: Int) { Log.w("Herald", "stt support error $error"); r.destroy(); if (cont.isActive) cont.resume(null) }
        })
    }

    override fun download(language: Language): Flow<SpeechPackStatus> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return flowOf(SpeechPackStatus.UNKNOWN)
        return callbackFlow {
            val r = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            trySend(SpeechPackStatus.DOWNLOADING)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                r.triggerModelDownload(intent(language), ContextCompat.getMainExecutor(context), object : ModelDownloadListener {
                    override fun onProgress(completedPercent: Int) {}
                    override fun onSuccess() { Log.i("Herald", "stt pack ok"); trySend(SpeechPackStatus.READY); close() }
                    override fun onScheduled() { Log.i("Herald", "stt pack scheduled"); close() }
                    override fun onError(error: Int) { Log.w("Herald", "stt pack error $error"); trySend(SpeechPackStatus.FAILED); close() }
                })
            } else {
                // api 33: no progress callback
                r.triggerModelDownload(intent(language))
                close()
            }
            awaitClose { r.destroy() }
        }.flowOn(Dispatchers.Main)
    }

    private fun intent(language: Language) = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.tag)

    private fun List<String>.has(l: Language) = any { it.replace('_', '-').equals(l.tag, ignoreCase = true) }
}
