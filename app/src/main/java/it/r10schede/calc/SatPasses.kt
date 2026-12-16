package it.r10schede.calc

import java.time.Instant
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Passaggi visibili dei satelliti sopra un luogo: quando il satellite è illuminato dal Sole e il cielo è buio. */
object SatPasses {
    const val ISS = 25544
    const val TIANGONG = 48274
    const val HUBBLE = 20580

    private const val EARTH_RADIUS = 6378.137

    data class Look(val azimuth: Double, val elevation: Double, val rangeKm: Double)

    data class Point(val time: Instant, val azimuth: Double, val elevation: Double)

    data class Pass(
        val catalog: Int,
        val name: String,
        val start: Point,
        val max: Point,
        val end: Point,
    ) {
        val isStation get() = catalog == ISS || catalog == TIANGONG
    }

    fun displayName(tle: Tle): String = when (tle.catalog) {
        ISS -> "Stazione Spaziale Internazionale (ISS)"
        TIANGONG -> "Stazione spaziale cinese Tiangong"
        HUBBLE -> "Telescopio spaziale Hubble"
        else -> tle.name
    }

    /** Tempo siderale medio di Greenwich (radianti), modello IAU-82. */
    fun gmst(t: Instant): Double {
        val jd = t.toEpochMilli() / 86_400_000.0 + 2440587.5
        val tut1 = (jd - 2451545.0) / 36525.0
        var s = -6.2e-6 * tut1 * tut1 * tut1 + 0.093104 * tut1 * tut1 + (876600.0 * 3600 + 8640184.812866) * tut1 + 67310.54841
        s = (s * PI / 180 / 240) % (2 * PI)
        return if (s < 0) s + 2 * PI else s
    }

    /** Posizione dell'osservatore (km) nel sistema terrestre, ellissoide WGS-84. */
    fun observerEcef(lat: Double, lon: Double, altKm: Double = 0.0): DoubleArray {
        val f = 1 / 298.257223563
        val e2 = f * (2 - f)
        val phi = Math.toRadians(lat)
        val lam = Math.toRadians(lon)
        val n = EARTH_RADIUS / sqrt(1 - e2 * sin(phi) * sin(phi))
        return doubleArrayOf(
            (n + altKm) * cos(phi) * cos(lam),
            (n + altKm) * cos(phi) * sin(lam),
            (n * (1 - e2) + altKm) * sin(phi),
        )
    }

    /** Azimut, elevazione e distanza del satellite (posizione TEME in km) visto dal luogo. */
    fun look(teme: DoubleArray, t: Instant, lat: Double, lon: Double, obs: DoubleArray = observerEcef(lat, lon)): Look {
        val th = gmst(t)
        val x = cos(th) * teme[0] + sin(th) * teme[1]
        val y = -sin(th) * teme[0] + cos(th) * teme[1]
        val z = teme[2]
        val rx = x - obs[0]
        val ry = y - obs[1]
        val rz = z - obs[2]
        val phi = Math.toRadians(lat)
        val lam = Math.toRadians(lon)
        val south = sin(phi) * cos(lam) * rx + sin(phi) * sin(lam) * ry - cos(phi) * rz
        val east = -sin(lam) * rx + cos(lam) * ry
        val zen = cos(phi) * cos(lam) * rx + cos(phi) * sin(lam) * ry + sin(phi) * rz
        val range = sqrt(rx * rx + ry * ry + rz * rz)
        val el = Math.toDegrees(asin(zen / range))
        val az = (Math.toDegrees(atan2(east, -south)) + 360) % 360
        return Look(az, el, range)
    }

    /** true se il satellite è illuminato dal Sole (modello d'ombra cilindrico della Terra). */
    fun sunlit(teme: DoubleArray, sunRa: Double, sunDec: Double): Boolean {
        val sx = cos(sunDec) * cos(sunRa)
        val sy = cos(sunDec) * sin(sunRa)
        val sz = sin(sunDec)
        val dot = teme[0] * sx + teme[1] * sy + teme[2] * sz
        if (dot > 0) return true
        val px = teme[0] - dot * sx
        val py = teme[1] - dot * sy
        val pz = teme[2] - dot * sz
        return sqrt(px * px + py * py + pz * pz) > EARTH_RADIUS
    }

    /**
     * Passaggi visibili nelle prossime [hours] ore, ordinati per orario.
     * Le stazioni spaziali sono incluse dai 10° di altezza massima, gli altri satelliti dai [minMaxElevation] gradi.
     */
    fun passes(
        sats: List<Tle>,
        lat: Double,
        lon: Double,
        from: Instant,
        hours: Int = 72,
        minMaxElevation: Double = 30.0,
    ): List<Pass> {
        val minutes = hours * 60
        val sunAlt = DoubleArray(minutes + 1)
        val sunRa = DoubleArray(minutes + 1)
        val sunDec = DoubleArray(minutes + 1)
        for (i in 0..minutes) {
            val t = from.plusSeconds(60L * i)
            sunAlt[i] = SunMoon.sunPosition(t, lat, lon).altitude
            val eq = SunMoon.sunEquatorial(t)
            sunRa[i] = eq[0]; sunDec[i] = eq[1]
        }
        val obs = observerEcef(lat, lon)
        val out = ArrayList<Pass>()

        for (tle in sats) {
            val prop = Sgp4(tle)
            if (!prop.nearEarth) continue
            val threshold = if (tle.catalog == ISS || tle.catalog == TIANGONG) 10.0 else minMaxElevation
            var sec = 0L
            var lastEl = -90.0
            var start: Point? = null
            var max: Point? = null
            var last: Point? = null
            val endSec = minutes * 60L
            while (sec <= endSec) {
                val t = from.plusSeconds(sec)
                val pos = prop.position(prop.minutesSinceEpoch(t)) ?: break
                val lk = look(pos, t, lat, lon, obs)
                val i = (sec / 60).toInt().coerceAtMost(minutes)
                val visible = lk.elevation >= 10 && sunAlt[i] < -6 && sunlit(pos, sunRa[i], sunDec[i])
                if (visible) {
                    val p = Point(t, lk.azimuth, lk.elevation)
                    if (start == null) start = p
                    if (max == null || p.elevation > max.elevation) max = p
                    last = p
                } else if (start != null) {
                    if (max!!.elevation >= threshold) out += Pass(tle.catalog, displayName(tle), start, max, last!!)
                    start = null; max = null; last = null
                }
                lastEl = lk.elevation
                // passo fine quando il satellite è sopra l'orizzonte, largo altrimenti
                sec += if (lastEl > -8) 10 else 60
            }
            if (start != null && max!!.elevation >= threshold) out += Pass(tle.catalog, displayName(tle), start, max, last!!)
        }
        return out.sortedBy { it.start.time }
    }

    /** Percorso nel cielo di un passaggio, un punto ogni [stepSec] secondi (anche un po' prima e dopo la parte visibile). */
    fun track(tle: Tle, pass: Pass, lat: Double, lon: Double, stepSec: Long = 10, marginSec: Long = 60): List<Point> {
        val prop = Sgp4(tle)
        val obs = observerEcef(lat, lon)
        val out = ArrayList<Point>()
        var t = pass.start.time.minusSeconds(marginSec)
        val end = pass.end.time.plusSeconds(marginSec)
        while (!t.isAfter(end)) {
            val pos = prop.position(prop.minutesSinceEpoch(t)) ?: break
            val lk = look(pos, t, lat, lon, obs)
            if (lk.elevation > -2) out += Point(t, lk.azimuth, lk.elevation)
            t = t.plusSeconds(stepSec)
        }
        return out
    }

    /** Posizione del satellite all'istante [t]. */
    fun at(tle: Tle, t: Instant, lat: Double, lon: Double): Point? {
        val prop = Sgp4(tle)
        val pos = prop.position(prop.minutesSinceEpoch(t)) ?: return null
        val lk = look(pos, t, lat, lon)
        return Point(t, lk.azimuth, lk.elevation)
    }
}
