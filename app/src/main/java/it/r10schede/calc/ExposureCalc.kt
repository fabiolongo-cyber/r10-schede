package it.r10schede.calc

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Esposimetro: dai valori di esposizione automatica della fotocamera del telefono
 * ricava l'EV a ISO 100 e propone tempo, diaframma e ISO per la R10.
 */
object ExposureCalc {

    /** Tempi della R10 in terzi di stop (secondi), da 1/4000 a 30 s. */
    val SHUTTERS: List<Double> = listOf(
        1 / 4000.0, 1 / 3200.0, 1 / 2500.0, 1 / 2000.0, 1 / 1600.0, 1 / 1250.0, 1 / 1000.0, 1 / 800.0, 1 / 640.0,
        1 / 500.0, 1 / 400.0, 1 / 320.0, 1 / 250.0, 1 / 200.0, 1 / 160.0, 1 / 125.0, 1 / 100.0, 1 / 80.0, 1 / 60.0,
        1 / 50.0, 1 / 40.0, 1 / 30.0, 1 / 25.0, 1 / 20.0, 1 / 15.0, 1 / 13.0, 1 / 10.0, 1 / 8.0, 1 / 6.0, 1 / 5.0,
        1 / 4.0, 0.3, 0.4, 0.5, 0.6, 0.8, 1.0, 1.3, 1.6, 2.0, 2.5, 3.2, 4.0, 5.0, 6.0, 8.0, 10.0, 13.0, 15.0,
        20.0, 25.0, 30.0,
    )

    /** Diaframmi in terzi di stop dentro l'escursione dell'RF-S 18-150 (f/3.5 – f/22). */
    val APERTURES: List<Double> = listOf(3.5, 4.0, 4.5, 5.0, 5.6, 6.3, 7.1, 8.0, 9.0, 10.0, 11.0, 13.0, 14.0, 16.0, 18.0, 20.0, 22.0)

    /** ISO proposti (stop interi). */
    val ISOS: List<Int> = listOf(100, 200, 400, 800, 1600, 3200, 6400, 12800)

    /** Diaframmi offerti nella scelta rapida. */
    val APERTURE_CHOICES: List<Double> = listOf(3.5, 4.0, 5.6, 8.0, 11.0, 16.0)

    /** Tempi offerti nella scelta rapida. */
    val SHUTTER_CHOICES: List<Double> = listOf(1 / 2000.0, 1 / 1000.0, 1 / 500.0, 1 / 250.0, 1 / 125.0, 1 / 60.0, 1 / 30.0)

    /** Tempo più lento accettato dall'ISO automatico in priorità diaframma. */
    const val AUTO_ISO_SLOWEST = 1 / 60.0

    /** Diaframma che l'ISO automatico cerca di non superare in priorità tempi (va bene a tutte le focali). */
    const val AUTO_ISO_APERTURE = 6.3

    /** EV a ISO 100 da diaframma, tempo (s) e ISO del telefono. */
    fun ev100(aperture: Double, seconds: Double, iso: Double): Double =
        log2(aperture * aperture / seconds) - log2(iso / 100.0)

    /** Tempo esatto (s) per EV, diaframma e ISO. */
    fun exactShutter(ev100: Double, aperture: Double, iso: Int): Double =
        aperture * aperture / (2.0.pow(ev100) * iso / 100.0)

    /** Diaframma esatto per EV, tempo e ISO. */
    fun exactAperture(ev100: Double, seconds: Double, iso: Int): Double =
        sqrt(seconds * 2.0.pow(ev100) * iso / 100.0)

    /** Valore più vicino nella lista, in scala logaritmica (cioè in stop). */
    fun nearest(list: List<Double>, value: Double): Double = list.minBy { abs(ln(it) - ln(value)) }

    enum class Limit { OK, TOO_DARK, TOO_BRIGHT }

    data class Proposal(
        val seconds: Double,
        val aperture: Double,
        val iso: Int,
        val limit: Limit,
        /** Differenza in stop tra l'esposizione proposta e quella misurata (0 = corretta). */
        val errorStops: Double,
    )

    /** Priorità diaframma: scegli il diaframma (e l'ISO o null = automatico), calcola il tempo. */
    fun aperturePriority(ev100: Double, aperture: Double, iso: Int?): Proposal {
        val chosenIso = iso ?: ISOS.firstOrNull { exactShutter(ev100, aperture, it) <= AUTO_ISO_SLOWEST * 1.12 } ?: ISOS.last()
        val exact = exactShutter(ev100, aperture, chosenIso)
        val t = nearest(SHUTTERS, exact.coerceIn(SHUTTERS.first(), SHUTTERS.last()))
        val limit = when {
            exact > SHUTTERS.last() * 1.12 -> Limit.TOO_DARK
            exact < SHUTTERS.first() / 1.12 -> Limit.TOO_BRIGHT
            else -> Limit.OK
        }
        return Proposal(t, aperture, chosenIso, limit, log2(t / exact))
    }

    /** Priorità tempi: scegli il tempo (e l'ISO o null = automatico), calcola il diaframma. */
    fun shutterPriority(ev100: Double, seconds: Double, iso: Int?): Proposal {
        val chosenIso = iso ?: ISOS.firstOrNull { exactAperture(ev100, seconds, it) >= AUTO_ISO_APERTURE / 1.06 } ?: ISOS.last()
        val exact = exactAperture(ev100, seconds, chosenIso)
        val n = nearest(APERTURES, exact.coerceIn(APERTURES.first(), APERTURES.last()))
        val limit = when {
            exact < APERTURES.first() / 1.06 -> Limit.TOO_DARK
            exact > APERTURES.last() * 1.06 -> Limit.TOO_BRIGHT
            else -> Limit.OK
        }
        // un diaframma più aperto del necessario dà più luce: errore positivo = sovraesposta
        return Proposal(seconds, n, chosenIso, limit, 2 * log2(exact / n))
    }

    /** Descrizione della luce per un EV a ISO 100. */
    fun describe(ev100: Double): String = when {
        ev100 >= 15.5 -> "Sole forte su neve, spiaggia o acqua"
        ev100 >= 14 -> "Pieno sole"
        ev100 >= 12.5 -> "Sole velato, ombra luminosa"
        ev100 >= 11 -> "Nuvoloso"
        ev100 >= 9.5 -> "Coperto scuro, alba o tramonto"
        ev100 >= 7.5 -> "Interni molto luminosi, strade illuminate"
        ev100 >= 5 -> "Interni di casa, sera"
        ev100 >= 2 -> "Città di notte, concerto, candele"
        else -> "Notte, luce molto scarsa"
    }

    /** Testo del tempo: 1/250, 0,5", 2". */
    fun formatShutter(seconds: Double): String = when {
        seconds < 0.29 -> "1/" + Math.round(1 / seconds)
        else -> {
            val v = if (seconds < 10) Math.round(seconds * 10) / 10.0 else Math.round(seconds).toDouble()
            val s = if (v == Math.floor(v)) v.toLong().toString() else v.toString().replace('.', ',')
            "$s\""
        }
    }

    fun formatAperture(n: Double): String {
        val s = if (n == Math.floor(n)) n.toLong().toString() else n.toString().replace('.', ',')
        return "f/$s"
    }
}

/**
 * Temperatura colore stimata dalla dominante dell'inquadratura ripresa con bilanciamento
 * del bianco bloccato su "luce diurna": con luce più calda l'immagine vira all'arancio
 * (rosso/blu alto), con luce più fredda vira al blu.
 */
object KelvinCalc {
    /** Bilanciamento di riferimento del telefono in modalità luce diurna. */
    const val REFERENCE_K = 5500

    const val MIN_K = 2000
    const val MAX_K = 12000

    /** Colore (lineare) di un corpo nero a [kelvin], approssimazione di Tanner Helland. */
    fun blackbodyLinear(kelvin: Double): DoubleArray {
        val t = kelvin / 100.0
        val r = if (t <= 66) 255.0 else 329.698727446 * (t - 60).pow(-0.1332047592)
        val g = if (t <= 66) 99.4708025861 * ln(t) - 161.1195681661 else 288.1221695283 * (t - 60).pow(-0.0755148492)
        val b = when {
            t >= 66 -> 255.0
            t <= 19 -> 0.0
            else -> 138.5177312231 * ln(t - 10) - 305.0447927307
        }
        return doubleArrayOf(toLinear(r), toLinear(g), toLinear(b))
    }

    /** Da valore sRGB 0..255 a luce lineare 0..1. */
    fun toLinear(v255: Double): Double {
        val c = (v255 / 255.0).coerceIn(0.0005, 1.0)
        return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }

    /** Rapporto rosso/blu atteso con WB fisso a [REFERENCE_K] e luce a [kelvin]. */
    fun expectedRatio(kelvin: Double): Double {
        val ref = blackbodyLinear(REFERENCE_K.toDouble())
        val c = blackbodyLinear(kelvin)
        return (c[0] / ref[0]) / (c[2] / ref[2])
    }

    private val TABLE: List<Pair<Int, Double>> by lazy {
        (MIN_K..MAX_K step 50).map { it to ln(expectedRatio(it.toDouble())) }
    }

    /** Stima i Kelvin dalla media lineare di rosso e blu dell'inquadratura. */
    fun estimate(redLinear: Double, blueLinear: Double): Int {
        if (redLinear <= 0 || blueLinear <= 0) return if (redLinear > blueLinear) MIN_K else MAX_K
        val target = ln(redLinear / blueLinear)
        return TABLE.minBy { abs(it.second - target) }.first
    }

    data class WbSuggestion(val preset: String, val kelvinSetting: Int, val note: String)

    /** Preimpostazione della R10 più vicina e valore K da impostare (2500–10000, passi di 100). */
    fun suggest(kelvin: Int): WbSuggestion {
        val k = ((kelvin + 50) / 100 * 100).coerceIn(2500, 10000)
        return when {
            kelvin < 3400 -> WbSuggestion("Tungsteno", k, "Lampadine a incandescenza o LED caldi")
            kelvin < 4500 -> WbSuggestion("Luce fluorescente bianca", k, "Neon e LED bianco neutro")
            kelvin < 5900 -> WbSuggestion("Luce diurna", k, "Sole diretto")
            kelvin < 6800 -> WbSuggestion("Nuvoloso", k, "Cielo coperto, crepuscolo")
            else -> WbSuggestion("Ombra", k, "Ombra all'aperto, cielo blu")
        }
    }
}
