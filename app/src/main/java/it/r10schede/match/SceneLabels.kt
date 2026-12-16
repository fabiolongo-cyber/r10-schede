package it.r10schede.match

import kotlinx.serialization.Serializable

/** assets/scene_labels.json: etichette inglesi del riconoscimento → parole italiane del motore di ricerca. */
@Serializable
data class SceneLabelConfig(val labels: Map<String, String> = emptyMap())

/**
 * Trasforma ciò che il riconoscimento ha visto nell'inquadratura (e la luce misurata)
 * in una frase italiana, che poi passa per lo stesso [SceneMatcher] usato con la voce.
 */
object SceneLabels {
    data class Detected(val label: String, val confidence: Float)

    /** [words]: parole riconosciute da mostrare; [phrase]: testo per il matcher. */
    data class Description(val words: List<String>, val phrase: String)

    fun describe(detected: List<Detected>, ev100: Double?, config: SceneLabelConfig): Description {
        val words = detected
            .sortedByDescending { it.confidence }
            .mapNotNull { config.labels[it.label.lowercase()] }
            .distinct()
        val light: String? = when {
            ev100 == null -> null
            // senza soggetti riconosciuti decide la luce
            words.isEmpty() && ev100 < 3 -> "notte"
            words.isEmpty() && ev100 < 7 -> "poca luce"
            words.isEmpty() && ev100 >= 15.5 -> "pieno sole"
            // con soggetti riconosciuti la notte dà solo una spinta agli scenari notturni
            ev100 < 3 -> "notte"
            else -> null
        }
        val phrase = (words + listOfNotNull(light)).joinToString(" ")
        return Description(words.map { it.trim() }, phrase)
    }
}
