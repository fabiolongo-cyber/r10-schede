package it.r10schede

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import it.r10schede.calc.SatPasses
import it.r10schede.data.AppData
import it.r10schede.data.Net
import it.r10schede.data.PhotoPlace
import it.r10schede.data.Places
import it.r10schede.data.Repository
import it.r10schede.data.SkyRepository
import it.r10schede.data.Scenario
import it.r10schede.match.MatchResult
import it.r10schede.match.SceneMatcher
import it.r10schede.match.TextNorm
import it.r10schede.settings.AppSettings
import it.r10schede.settings.ReadMode
import it.r10schede.settings.SettingsStore
import it.r10schede.voice.OfflineSpeech
import it.r10schede.voice.SpeechInput
import it.r10schede.voice.SpeechNormalizer
import it.r10schede.voice.TtsEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface Screen {
    data object Home : Screen
    data class Listen(val ask: Boolean, val cardId: String? = null, val autoStart: Boolean = true) : Screen
    data class Card(
        val id: String,
        val heard: String? = null,
        val alts: List<String> = emptyList(),
        val highlight: Int = -1,
        val askMiss: String? = null,
        val token: Int = 0,
        /** true se la scheda arriva dal riconoscimento con la fotocamera ([heard] = cosa ha visto). */
        val fromCamera: Boolean = false,
    ) : Screen
    data class Guide(val id: String) : Screen
    data class Calc(val tab: Int = 0) : Screen
    /** Sole e luna: ora d'oro e ora blu, direzione di alba, tramonto e luna. */
    data class Light(val tab: Int = 0) : Screen
    data class Camera(val tab: Int = 0) : Screen
    data class Sky(val tab: Int = 0) : Screen
    /** Mirino e mappa del cielo; [target] = oggetto da trovare (es. "planet:JUPITER", "core", "sat:25544:1700000000"). */
    data class SkyView(val target: String? = null) : Screen
    data object Places : Screen
    data object Settings : Screen
    data object Credits : Screen
}

/** Stato dei passaggi dei satelliti. */
sealed interface SatUi {
    data object Idle : SatUi
    data class Loading(val message: String) : SatUi
    data class Ready(
        val passes: List<SatPasses.Pass>,
        val fetchedAt: Long,
        val lat: Double,
        val lon: Double,
        /** avviso se i dati non sono stati aggiornati (per esempio senza rete) */
        val warning: String? = null,
        /** orbite usate, per disegnare i percorsi nel mirino del cielo */
        val satellites: List<it.r10schede.calc.Tle> = emptyList(),
    ) : SatUi
    data class Error(val message: String) : SatUi
}

/** Stato della ricerca dei luoghi fotografici. */
sealed interface PlacesUi {
    data object Idle : PlacesUi
    data object Loading : PlacesUi
    data class Ready(val places: List<PhotoPlace>, val lat: Double, val lon: Double, val radiusKm: Int) : PlacesUi
    data class Error(val message: String) : PlacesUi
}

data class ListenUi(
    val heard: String = "",
    val error: String? = null,
    val suggestions: List<String> = emptyList(),
)

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = Repository(app)
    private val store = SettingsStore(app)
    private val sky = SkyRepository(app)

    var satUi by mutableStateOf<SatUi>(SatUi.Idle)
        private set
    var placesUi by mutableStateOf<PlacesUi>(PlacesUi.Idle)
        private set

    private val spotStore = it.r10schede.data.SpotStore(app)

    /** I miei punti di ripresa: punti di ripresa salvati sul telefono. */
    var spots by mutableStateOf<List<it.r10schede.data.SavedSpot>>(emptyList())
        private set

    init {
        viewModelScope.launch { spots = withContext(Dispatchers.IO) { spotStore.load() } }
    }

    fun saveSpot(spot: it.r10schede.data.SavedSpot) {
        spots = (spots.filter { it.id != spot.id } + spot).sortedBy { it.name.lowercase() }
        persistSpots()
    }

    fun deleteSpot(id: Long) {
        spots = spots.filter { it.id != id }
        persistSpots()
    }

    private fun persistSpots() {
        val copy = spots
        viewModelScope.launch(Dispatchers.IO) { runCatching { spotStore.save(copy) } }
    }

    /** Correzione della bussola (gradi) impostata allineando il mirino su un astro; vale fino alla chiusura dell'app. */
    var skyCorrection by mutableStateOf(0.0)

    private var starCache: List<it.r10schede.calc.StarCatalog.Star>? = null

    /** Catalogo delle stelle (assets/stars.txt), letto una volta sola. Da chiamare fuori dal thread principale. */
    fun stars(): List<it.r10schede.calc.StarCatalog.Star> = starCache ?: it.r10schede.calc.StarCatalog.parse(
        getApplication<Application>().assets.open("stars.txt").bufferedReader(Charsets.UTF_8).use { it.readText() },
    ).also { starCache = it }
    val tts = TtsEngine(app)
    val stt = SpeechInput(app)

    var data by mutableStateOf<AppData?>(null)
        private set
    private var matcher: SceneMatcher? = null
    private var normalizer: SpeechNormalizer? = null

    val settings: StateFlow<AppSettings> =
        store.flow.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val stack = mutableStateListOf<Screen>(Screen.Home)
    val current: Screen get() = stack.last()

    var listenUi by mutableStateOf(ListenUi())
        private set
    var guideStep by mutableIntStateOf(0)
        private set
    var guideListening by mutableStateOf(false)
        private set
    var guideHint by mutableStateOf("")
        private set
    var offlineSpeech by mutableStateOf(OfflineSpeech.CHECKING)
        private set

    init {
        viewModelScope.launch {
            val d = withContext(Dispatchers.IO) { repo.load() }
            matcher = SceneMatcher(d.keywords)
            normalizer = SpeechNormalizer(d.ttsDictionary)
            data = d
        }
        viewModelScope.launch {
            settings.collect { tts.configure(it.rate, it.pitch, it.voiceName) }
        }
    }

    // ---------------- navigazione ----------------

    fun navigate(s: Screen) {
        stopVoice()
        stack.add(s)
    }

    /** Torna indietro; false se si è già sulla Home. */
    fun back(): Boolean {
        stopVoice()
        if (stack.size <= 1) return false
        stack.removeAt(stack.lastIndex)
        return true
    }

    private fun replaceTop(s: Screen) {
        stack[stack.lastIndex] = s
    }

    fun stopVoice() {
        tts.stop()
        stt.cancel()
        guideListening = false
    }

    fun handleAction(action: String?) {
        when (action) {
            ACTION_LISTEN -> {
                stopVoice()
                stack.clear()
                stack.add(Screen.Home)
                listenUi = ListenUi()
                stack.add(Screen.Listen(ask = false))
            }
            ACTION_CALC -> {
                stopVoice()
                stack.clear()
                stack.add(Screen.Home)
                stack.add(Screen.Calc())
            }
        }
    }

    fun hasMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(getApplication(), Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    // ---------------- ascolto ----------------

    fun openListen(ask: Boolean) {
        val cardId = (current as? Screen.Card)?.id
        listenUi = ListenUi()
        navigate(Screen.Listen(ask = ask, cardId = cardId))
    }

    fun startListening() {
        if (current !is Screen.Listen) return
        tts.stop()
        listenUi = listenUi.copy(error = null, suggestions = emptyList())
        stt.start(
            onResult = { submit(it) },
            onError = { msg, _ -> listenUi = listenUi.copy(error = msg) },
        )
    }

    fun submit(text: String) {
        val s = current as? Screen.Listen ?: return
        val m = matcher ?: return
        val d = data ?: return
        val phrase = text.trim()
        if (phrase.isEmpty()) return
        stt.cancel()
        listenUi = listenUi.copy(heard = phrase, error = null)

        if (s.ask) {
            val sc = s.cardId?.let { d.scenario(it) } ?: return
            val idx = m.matchSetting(phrase, sc)
            stack.removeAt(stack.lastIndex)
            val card = current as? Screen.Card
            if (card != null) {
                replaceTop(card.copy(highlight = idx, askMiss = if (idx < 0) phrase else null, token = card.token + 1))
            }
            if (idx >= 0) {
                val st = sc.settings[idx]
                speak(st.label + ": " + n(st.value) + ". " + (st.howto?.let { "Come si imposta: " + n(it) } ?: ""))
            } else {
                speak("Non trovo questa impostazione nella scheda.")
            }
            return
        }

        when (val r = m.match(phrase)) {
            is MatchResult.Found -> replaceTop(Screen.Card(r.best, phrase, r.alternatives))
            is MatchResult.Unsure -> listenUi = listenUi.copy(suggestions = r.suggestions)
        }
    }

    /** Scelta da "Non ho capito bene, forse intendi". */
    fun pickSuggestion(id: String) {
        stopVoice()
        replaceTop(Screen.Card(id, listenUi.heard.ifBlank { null }))
    }

    // ---------------- schede ----------------

    fun openCard(id: String) = navigate(Screen.Card(id))

    fun switchAlternative(id: String) {
        val c = current as? Screen.Card ?: return
        stopVoice()
        replaceTop(c.copy(id = id, alts = (listOf(c.id) + c.alts).filter { it != id }, highlight = -1, askMiss = null))
    }

    // ---------------- riconoscimento con la fotocamera ----------------

    fun hasCameraPermission(): Boolean =
        ContextCompat.checkSelfPermission(getApplication(), Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    /** Cerca lo scenario per la frase costruita da ciò che la fotocamera ha visto. */
    fun matchScene(phrase: String): MatchResult? {
        val m = matcher ?: return null
        if (phrase.isBlank()) return null
        return m.match(phrase)
    }

    /** Apre la scheda proposta dal riconoscimento; [seen] è il testo mostrato in "Nell'inquadratura". */
    fun openSceneCard(id: String, seen: String, alts: List<String>) =
        navigate(Screen.Card(id, heard = seen.ifBlank { null }, alts = alts, fromCamera = true))

    fun n(s: String?): String = normalizer?.normalize(s) ?: s.orEmpty()

    fun cardText(sc: Scenario, mode: ReadMode): String = buildString {
        append(sc.title).append(". ")
        for (s in sc.settings) {
            append(s.label).append(": ").append(n(s.value)).append(". ")
            if (mode == ReadMode.HOWTO && s.howto != null) append("Come si imposta: ").append(n(s.howto)).append(". ")
        }
        if (mode == ReadMode.TIP && sc.tip.isNotBlank()) append("Consiglio: ").append(n(sc.tip))
    }

    fun speak(text: String, done: (() -> Unit)? = null) = tts.speak(text, done)

    /** Pulsante Ascolta della scheda. */
    fun readCard(sc: Scenario) {
        if (tts.state.value.speaking) { tts.stop(); return }
        val mode = settings.value.readMode
        if (mode == ReadMode.GUIDE) navigate(Screen.Guide(sc.id)) else speak(cardText(sc, mode))
    }

    // ---------------- passo-passo ----------------

    private fun guideScenario(): Scenario? = (current as? Screen.Guide)?.let { g -> data?.scenario(g.id) }

    fun startGuide() {
        guideStep = 0
        guideHint = ""
        speakStep()
    }

    private fun stepText(sc: Scenario, i: Int): String =
        if (i >= sc.settings.size) "Consiglio finale. " + n(sc.tip)
        else {
            val s = sc.settings[i]
            "Passo ${i + 1}. ${s.label}: ${n(s.value)}. " + (s.howto?.let { n(it) } ?: "")
        }

    private fun speakStep() {
        val sc = guideScenario() ?: return
        stt.cancel()
        guideListening = false
        tts.speak(stepText(sc, guideStep)) { listenCommand(0) }
    }

    fun guideNext() {
        val sc = guideScenario() ?: return
        if (guideStep >= sc.settings.size) { back(); return }
        guideStep += 1
        speakStep()
    }

    fun guidePrev() {
        guideStep = (guideStep - 1).coerceAtLeast(0)
        speakStep()
    }

    fun guideRepeat() = speakStep()

    fun listenCommand(attempt: Int) {
        if (current !is Screen.Guide) return
        if (!hasMicPermission()) { guideHint = "Usa i pulsanti per avanzare."; return }
        guideListening = true
        guideHint = ""
        stt.start(
            onResult = { t ->
                guideListening = false
                handleCommand(t, attempt)
            },
            onError = { _, silence ->
                guideListening = false
                if (silence && attempt < MAX_COMMAND_RETRIES && current is Screen.Guide) {
                    listenCommand(attempt + 1)
                } else {
                    guideHint = "Comandi vocali in pausa: tocca il microfono per riattivarli."
                }
            },
        )
    }

    private fun handleCommand(text: String, attempt: Int) {
        val p = TextNorm.norm(text)
        fun any(vararg w: String) = w.any { TextNorm.has(p, it) }
        when {
            any("stop", "basta", "esci", "fine", "chiudi") -> back()
            any("indietro", "precedente", "torna") -> guidePrev()
            any("ripeti", "ancora", "di nuovo", "non ho capito", "come") -> guideRepeat()
            any("avanti", "prossim", "success", "vai", "ok", "fatto", "dopo", "continua") -> guideNext()
            attempt < MAX_COMMAND_RETRIES -> listenCommand(attempt + 1)
            else -> guideHint = "Non ho capito il comando: tocca il microfono per riprovare."
        }
    }

    // ---------------- satelliti ----------------

    /**
     * Calcola i passaggi visibili per le prossime 72 ore. Riscarica le orbite se sono più vecchie di un giorno
     * o se [force]; senza rete usa quelle salvate, se ci sono.
     */
    fun loadSatellites(force: Boolean) {
        if (satUi is SatUi.Loading) return
        val s = settings.value
        val current = satUi
        if (!force && current is SatUi.Ready && current.lat == s.lat && current.lon == s.lon &&
            System.currentTimeMillis() - current.fetchedAt < SkyRepository.MAX_AGE_MS
        ) return
        viewModelScope.launch {
            satUi = SatUi.Loading("Carico le orbite…")
            var orbits = withContext(Dispatchers.IO) { sky.cached() }
            var warning: String? = null
            val stale = orbits?.let { System.currentTimeMillis() - it.fetchedAt > SkyRepository.MAX_AGE_MS } ?: true
            if (force || stale) {
                satUi = SatUi.Loading("Scarico le orbite aggiornate…")
                val fresh = withContext(Dispatchers.IO) { runCatching { sky.download() } }
                fresh.onSuccess { orbits = it }.onFailure {
                    warning = if (orbits != null) "Senza connessione: uso le orbite salvate, i passaggi possono avere qualche minuto di errore." else null
                }
            }
            val o = orbits
            if (o == null) {
                satUi = SatUi.Error("Per i satelliti serve una connessione internet, almeno la prima volta: le orbite cambiano ogni pochi giorni.")
                return@launch
            }
            satUi = SatUi.Loading("Calcolo i passaggi sopra di te…")
            val passes = withContext(Dispatchers.Default) {
                SatPasses.passes(o.satellites, s.lat, s.lon, java.time.Instant.now(), hours = 72)
            }
            val shown = passes.take(60)
            val used = shown.map { it.catalog }.toSet()
            satUi = SatUi.Ready(shown, o.fetchedAt, s.lat, s.lon, warning, o.satellites.filter { it.catalog in used })
        }
    }

    // ---------------- luoghi ----------------

    /** Cerca luoghi fotografici su OpenStreetMap entro [radiusKm] dalla posizione salvata (arrotondata a ~1 km). */
    fun searchPlaces(radiusKm: Int) {
        if (placesUi is PlacesUi.Loading) return
        val s = settings.value
        viewModelScope.launch {
            placesUi = PlacesUi.Loading
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val body = Net.postForm(Places.ENDPOINT, "data", Places.query(s.lat, s.lon, radiusKm * 1000))
                    Places.parse(body)
                        .sortedBy { Places.distanceKm(s.lat, s.lon, it.lat, it.lon) }
                        .take(60)
                }
            }
            placesUi = result.fold(
                onSuccess = { PlacesUi.Ready(it, s.lat, s.lon, radiusKm) },
                onFailure = { PlacesUi.Error("Ricerca non riuscita: controlla la connessione e riprova tra un minuto (il servizio di OpenStreetMap a volte è occupato).") },
            )
        }
    }

    // ---------------- impostazioni ----------------

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch { store.update(transform) }
    }

    fun checkOffline() {
        offlineSpeech = OfflineSpeech.CHECKING
        stt.checkOffline { offlineSpeech = it }
    }

    fun downloadOfflineSpeech(): Boolean {
        val ok = stt.downloadOfflineModel()
        if (ok) offlineSpeech = OfflineSpeech.DOWNLOADING
        return ok
    }

    override fun onCleared() {
        stt.cancel()
        tts.shutdown()
    }

    companion object {
        const val ACTION_LISTEN = "it.r10schede.LISTEN"
        const val ACTION_CALC = "it.r10schede.CALC"
        private const val MAX_COMMAND_RETRIES = 2
    }
}
