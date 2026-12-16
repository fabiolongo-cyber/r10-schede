package it.r10schede.calc

import kotlin.math.ceil
import kotlin.math.roundToInt

/** Conti del time-lapse: scatti, durata della ripresa, lunghezza del video, memoria. */
object TimeLapseCalc {
    /** Formati della R10 con la dimensione indicativa di un file (MB, 24 megapixel). */
    enum class Format(val label: String, val mb: Double) {
        RAW("RAW", 26.0),
        CRAW("C-RAW", 15.0),
        JPEG("JPEG L", 9.0),
    }

    data class Preset(val subject: String, val interval: Int, val note: String)

    /** Intervalli consigliati per i soggetti più comuni. */
    val PRESETS = listOf(
        Preset("Nuvole veloci, traffico", 1, "movimenti rapidi: 1–2 s"),
        Preset("Persone in piazza", 2, "fluido ma non frenetico"),
        Preset("Nuvole lente, mare", 3, "3–5 s"),
        Preset("Tramonto, alba", 5, "5 s: copre bene il cambio di luce"),
        Preset("Città dal giorno alla notte", 10, "10 s, ripresa di 1–2 ore"),
        Preset("Ombre e sole che si sposta", 15, "15–30 s"),
        Preset("Stelle, Via Lattea", 30, "posa 20–25 s + 1–2 s di pausa"),
    )

    /** Numero di scatti in [durationMin] minuti con uno scatto ogni [intervalS] secondi. */
    fun shots(durationMin: Double, intervalS: Double): Int = (durationMin * 60 / intervalS).toInt() + 1

    /** Durata del video finale in secondi. */
    fun clipSeconds(shots: Int, fps: Int): Double = shots.toDouble() / fps

    /** Scatti necessari per un video di [clipS] secondi. */
    fun shotsForClip(clipS: Double, fps: Int): Int = ceil(clipS * fps).toInt()

    /** Minuti di ripresa per ottenere [shots] scatti. */
    fun durationMin(shots: Int, intervalS: Double): Double = (shots - 1).coerceAtLeast(0) * intervalS / 60

    /** Spazio occupato sulla scheda in GB. */
    fun memoryGb(shots: Int, format: Format): Double = shots * format.mb / 1024

    /** Quante volte il tempo reale viene accelerato nel video. */
    fun speedUp(intervalS: Double, fps: Int): Int = (intervalS * fps).roundToInt()

    /** Posa più lunga possibile: serve circa un secondo per salvare il file prima dello scatto successivo. */
    fun maxShutter(intervalS: Double): Double = (intervalS - 1.0).coerceAtLeast(intervalS / 2)

    /** Durata in formato "1 h 20 min", "35 min" o "45 s". */
    fun formatDuration(seconds: Double): String {
        val s = seconds.roundToInt()
        return when {
            s < 60 -> "$s s"
            s < 3600 -> if (s % 60 == 0 || s >= 600) "${(s / 60.0).roundToInt()} min" else "${s / 60} min ${s % 60} s"
            else -> {
                val h = s / 3600
                val m = ((s % 3600) / 60.0).roundToInt()
                if (m == 0) "$h h" else "$h h $m min"
            }
        }
    }

    /** Durata del video come "0:12" o "1:05". */
    fun formatClip(seconds: Double): String {
        val s = seconds.roundToInt()
        return "${s / 60}:${(s % 60).toString().padStart(2, '0')}"
    }
}
