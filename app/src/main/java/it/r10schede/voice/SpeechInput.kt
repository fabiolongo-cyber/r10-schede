package it.r10schede.voice

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognitionSupport
import android.speech.RecognitionSupportCallback
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.Executors

data class SttState(
    val listening: Boolean = false,
    val partial: String = "",
    val level: Float = 0f,
)

enum class OfflineSpeech { CHECKING, INSTALLED, DOWNLOADING, NOT_INSTALLED, UNKNOWN }

/**
 * Riconoscimento vocale italiano. Usa il riconoscitore sul dispositivo (offline) quando c'è,
 * altrimenti quello standard chiedendo di preferire l'offline.
 * Tutti i metodi vanno chiamati dal thread principale.
 */
class SpeechInput(private val context: Context) {
    private val _state = MutableStateFlow(SttState())
    val state: StateFlow<SttState> = _state.asStateFlow()

    private var recognizer: SpeechRecognizer? = null
    private var onDeviceBroken = false

    val available: Boolean
        get() = SpeechRecognizer.isRecognitionAvailable(context) || onDeviceAvailable()

    private fun onDeviceAvailable(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && SpeechRecognizer.isOnDeviceRecognitionAvailable(context)

    private fun intent(): Intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, LANG)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, LANG)
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
    }

    /**
     * Avvia l'ascolto. [onResult] riceve la frase finale, [onError] un messaggio in italiano
     * e se l'errore è "non ho sentito nulla" (silenzio o nessuna corrispondenza).
     */
    fun start(onResult: (String) -> Unit, onError: (message: String, silence: Boolean) -> Unit) {
        cancel()
        val useOnDevice = onDeviceAvailable() && !onDeviceBroken
        val r = try {
            if (useOnDevice && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            else SpeechRecognizer.createSpeechRecognizer(context)
        } catch (e: Exception) {
            onError("Riconoscimento vocale non disponibile su questo telefono.", false); return
        }
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { _state.update { it.copy(listening = true, partial = "") } }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) { _state.update { it.copy(level = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)) } }
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(partialResults: Bundle?) {
                val t = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (t.isNotBlank()) _state.update { it.copy(partial = t) }
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
            override fun onResults(results: Bundle?) {
                val t = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                release()
                _state.update { it.copy(listening = false, level = 0f, partial = t.ifBlank { it.partial }) }
                if (t.isBlank()) onError("Non ho sentito nulla. Riprova.", true) else onResult(t)
            }
            override fun onError(error: Int) {
                release()
                _state.update { it.copy(listening = false, level = 0f) }
                val retryable = useOnDevice && error in RETRY_WITH_STANDARD
                if (retryable) {
                    onDeviceBroken = true
                    start(onResult, onError)
                    return
                }
                onError(message(error), error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT)
            }
        })
        try {
            r.startListening(intent())
        } catch (e: Exception) {
            release()
            onError("Impossibile avviare il microfono.", false)
        }
    }

    fun stop() { recognizer?.stopListening() }

    fun cancel() {
        recognizer?.cancel()
        release()
        _state.update { it.copy(listening = false, level = 0f) }
    }

    private fun release() {
        recognizer?.destroy()
        recognizer = null
    }

    /** Controlla se il riconoscimento italiano offline è installato (Android 13+). */
    fun checkOffline(callback: (OfflineSpeech) -> Unit) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) { callback(OfflineSpeech.UNKNOWN); return }
        val r = try {
            if (onDeviceAvailable()) SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            else SpeechRecognizer.createSpeechRecognizer(context)
        } catch (e: Exception) { callback(OfflineSpeech.UNKNOWN); return }
        val mainExec = context.mainExecutor
        try {
            r.checkRecognitionSupport(intent(), Executors.newSingleThreadExecutor(), object : RecognitionSupportCallback {
                override fun onSupportResult(support: RecognitionSupport) {
                    val res = when {
                        support.installedOnDeviceLanguages.any { l -> l.startsWith("it") } -> OfflineSpeech.INSTALLED
                        support.pendingOnDeviceLanguages.any { l -> l.startsWith("it") } -> OfflineSpeech.DOWNLOADING
                        else -> OfflineSpeech.NOT_INSTALLED
                    }
                    mainExec.execute { r.destroy(); callback(res) }
                }
                override fun onError(error: Int) {
                    mainExec.execute { r.destroy(); callback(OfflineSpeech.UNKNOWN) }
                }
            })
        } catch (e: Exception) {
            r.destroy(); callback(OfflineSpeech.UNKNOWN)
        }
    }

    /** Chiede al sistema di scaricare il modello italiano offline (Android 13+). */
    fun downloadOfflineModel(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || !onDeviceAvailable()) return false
        return try {
            val r = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            r.triggerModelDownload(intent())
            r.destroy()
            true
        } catch (e: Exception) { false }
    }

    companion object {
        const val LANG = "it-IT"
        private val RETRY_WITH_STANDARD = setOf(
            SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
            SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE,
            SpeechRecognizer.ERROR_SERVER,
            SpeechRecognizer.ERROR_SERVER_DISCONNECTED,
            SpeechRecognizer.ERROR_CLIENT,
        )

        fun message(error: Int): String = when (error) {
            SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Non ho sentito nulla. Riprova."
            SpeechRecognizer.ERROR_AUDIO -> "Problema con il microfono."
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Serve il permesso del microfono."
            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                "Il riconoscimento offline italiano non è installato: scaricalo dalle Impostazioni dell'app."
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Il microfono è occupato. Riprova tra un attimo."
            SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                "Italiano non disponibile nel riconoscimento vocale offline."
            else -> "Errore del riconoscimento vocale ($error). Riprova."
        }
    }
}
