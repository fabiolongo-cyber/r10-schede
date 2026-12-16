package it.r10schede.voice

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale

data class VoiceInfo(val name: String, val offline: Boolean, val quality: Int)

data class TtsState(
    val ready: Boolean = false,
    val failed: Boolean = false,
    val italianOffline: Boolean = false,
    val speaking: Boolean = false,
    val voices: List<VoiceInfo> = emptyList(),
)

/** Sintesi vocale italiana di Android (offline se la voce è installata). */
class TtsEngine(context: Context) : TextToSpeech.OnInitListener {
    private val main = Handler(Looper.getMainLooper())
    private val tts = TextToSpeech(context.applicationContext, this)
    private val _state = MutableStateFlow(TtsState())
    val state: StateFlow<TtsState> = _state.asStateFlow()

    private var counter = 0
    private var lastId: String? = null
    private var onDone: (() -> Unit)? = null
    private var pendingRate = 1f
    private var pendingPitch = 1f
    private var pendingVoice: String? = null

    override fun onInit(status: Int) {
        main.post {
            if (status != TextToSpeech.SUCCESS) {
                _state.update { it.copy(failed = true) }
                return@post
            }
            tts.setLanguage(Locale.ITALY)
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) = finished(utteranceId, true)
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) = finished(utteranceId, false)
                override fun onError(utteranceId: String?, errorCode: Int) = finished(utteranceId, false)
                override fun onStop(utteranceId: String?, interrupted: Boolean) = finished(utteranceId, false)
            })
            val voices = runCatching { tts.voices?.toList() }.getOrNull().orEmpty()
                .filter { it.locale.language == "it" }
                .sortedWith(compareBy<Voice> { it.isNetworkConnectionRequired }.thenByDescending { it.quality })
            val avail = tts.isLanguageAvailable(Locale.ITALY) >= TextToSpeech.LANG_AVAILABLE
            _state.update {
                it.copy(
                    ready = true,
                    italianOffline = avail && voices.any { v -> !v.isNetworkConnectionRequired },
                    voices = voices.map { v -> VoiceInfo(v.name, !v.isNetworkConnectionRequired, v.quality) },
                )
            }
            configure(pendingRate, pendingPitch, pendingVoice)
        }
    }

    private fun finished(id: String?, completed: Boolean) {
        main.post {
            if (id != null && id == lastId) {
                _state.update { it.copy(speaking = false) }
                val cb = onDone
                onDone = null
                if (completed) cb?.invoke()
            }
        }
    }

    fun configure(rate: Float, pitch: Float, voiceName: String?) {
        pendingRate = rate; pendingPitch = pitch; pendingVoice = voiceName
        if (!_state.value.ready) return
        tts.setSpeechRate(rate)
        tts.setPitch(pitch)
        val voices = runCatching { tts.voices?.toList() }.getOrNull().orEmpty()
        val chosen = voices.firstOrNull { it.name == voiceName }
            ?: voices.filter { it.locale.language == "it" && !it.isNetworkConnectionRequired }.maxByOrNull { it.quality }
        if (chosen != null) runCatching { tts.voice = chosen }
    }

    /** Legge [text]; [done] viene chiamato solo se la lettura arriva alla fine. */
    fun speak(text: String, done: (() -> Unit)? = null) {
        if (!_state.value.ready || text.isBlank()) return
        tts.stop()
        onDone = done
        val chunks = split(text)
        chunks.forEachIndexed { i, chunk ->
            val id = "u${++counter}"
            if (i == chunks.lastIndex) lastId = id
            tts.speak(chunk, if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, id)
        }
        _state.update { it.copy(speaking = true) }
    }

    fun stop() {
        onDone = null
        lastId = null
        tts.stop()
        _state.update { it.copy(speaking = false) }
    }

    fun shutdown() {
        runCatching { tts.stop(); tts.shutdown() }
    }

    private fun split(text: String): List<String> {
        val max = (TextToSpeech.getMaxSpeechInputLength() - 100).coerceAtLeast(500)
        if (text.length <= max) return listOf(text)
        val out = mutableListOf<String>()
        val sb = StringBuilder()
        for (sentence in text.split(Regex("(?<=[.!?])\\s+"))) {
            if (sb.length + sentence.length + 1 > max && sb.isNotEmpty()) {
                out += sb.toString(); sb.clear()
            }
            sb.append(sentence).append(' ')
        }
        if (sb.isNotBlank()) out += sb.toString()
        return out
    }
}
