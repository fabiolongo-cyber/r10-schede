package it.r10schede.calc

import kotlin.math.pow
import kotlin.math.roundToInt

/** Calcoli per Canon EOS R10 (APS-C 1,6x) con RF-S 18-150. */
object PhotoCalc {
    const val CROP = 1.6
    const val PIXEL_PITCH_UM = 3.72      // R10: 24 MP su 22,3 mm
    const val COC_MM = 0.019             // cerchio di confusione APS-C Canon
    const val MIN_FOCAL = 18
    const val MAX_FOCAL = 150

    val APERTURES = listOf(3.5, 4.0, 4.5, 5.0, 5.6, 6.3, 7.1, 8.0, 9.0, 10.0, 11.0, 13.0, 16.0, 22.0)
    private val DENOMS = listOf(4000, 3200, 2500, 2000, 1600, 1250, 1000, 800, 640, 500, 400, 320, 250, 200,
        160, 125, 100, 80, 60, 50, 40, 30, 25, 20, 15, 13, 10, 8, 6, 5, 4, 3)

    /** Diaframma massimo (più aperto) dell'RF-S 18-150 alla focale [f], valori Canon approssimati. */
    fun maxAperture(f: Int): Double = when {
        f < 24 -> 3.5
        f < 35 -> 4.0
        f < 50 -> 4.5
        f < 70 -> 5.0
        f < 100 -> 5.6
        else -> 6.3
    }

    fun aperturesFor(f: Int): List<Double> = APERTURES.filter { it >= maxAperture(f) }

    /** Regola del 500: tempo massimo (s) per stelle puntiformi. */
    fun rule500(f: Int): Double = 500.0 / (f * CROP)

    /** Regola NPF semplificata: (35·N + 30·p) / f, p in µm, f reale in mm. */
    fun npf(f: Int, n: Double, pitchUm: Double = PIXEL_PITCH_UM): Double = (35 * n + 30 * pitchUm) / f

    /** Tempo minimo a mano libera per soggetti fermi (s). */
    fun minShutter(f: Int, isOn: Boolean, isStops: Double): Double {
        val base = 1.0 / (f * CROP)
        return if (isOn) base * 2.0.pow(isStops) else base
    }

    data class Dof(val nearM: Double, val farM: Double, val totalM: Double, val hyperfocalM: Double)

    /** Profondità di campo; farM e totalM sono infinito oltre l'iperfocale. */
    fun dof(f: Int, n: Double, distanceM: Double, coc: Double = COC_MM): Dof {
        val s = distanceM * 1000
        val h = f.toDouble() * f / (n * coc) + f
        val near = s * (h - f) / (h + s - 2 * f)
        val far = if (s < h) s * (h - f) / (h - s) else Double.POSITIVE_INFINITY
        val total = if (far.isInfinite()) Double.POSITIVE_INFINITY else far - near
        return Dof(near / 1000, far / 1000, total / 1000, h / 1000)
    }

    /** Formatta un tempo: frazioni standard per i tempi brevi (arrotondando al tempo più rapido sicuro). */
    fun formatShutter(seconds: Double): String {
        if (seconds >= 0.5) return formatDecimal(seconds, 1) + " s"
        val need = 1.0 / seconds
        val d = DENOMS.lastOrNull { it >= need } ?: DENOMS.first()
        return "1/$d s"
    }

    fun formatMeters(m: Double): String = when {
        m.isInfinite() || m < 0 -> "∞"
        m >= 10 -> "${m.roundToInt()} m"
        else -> formatDecimal(m, 2) + " m"
    }

    fun formatDecimal(v: Double, decimals: Int): String {
        val p = 10.0.pow(decimals)
        val r = (v * p).roundToInt() / p
        val s = if (r == r.toLong().toDouble()) r.toLong().toString() else r.toString()
        return s.replace('.', ',')
    }

    fun formatAperture(n: Double): String = "f/" + formatDecimal(n, 1)

    /** Distanza da posizione cursore 0..100 (scala logaritmica 0,3 m → 100 m). */
    fun distanceFromSlider(p: Float): Double = 0.3 * (100 / 0.3).pow(p / 100.0)
}
