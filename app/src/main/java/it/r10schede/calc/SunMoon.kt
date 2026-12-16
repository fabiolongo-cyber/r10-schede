package it.r10schede.calc

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.tan

/**
 * Posizione di sole e luna, fase lunare, sorgere e tramonto: calcolo astronomico offline
 * (formule a bassa precisione di "SunCalc" di V. Agafonkin, licenza BSD; errore di pochi minuti e gradi).
 * Azimut in gradi da nord in senso orario (90 = est), altezza in gradi sull'orizzonte.
 */
object SunMoon {
    private const val RAD = PI / 180
    private const val DAY_MS = 86_400_000.0
    private const val J1970 = 2440588.0
    private const val J2000 = 2451545.0
    private const val E = RAD * 23.4397 // obliquità dell'eclittica

    data class Position(val azimuth: Double, val altitude: Double)

    private data class Coords(val ra: Double, val dec: Double, val dist: Double = 0.0)

    private fun toDays(t: Instant): Double = t.toEpochMilli() / DAY_MS - 0.5 + J1970 - J2000

    private fun rightAscension(l: Double, b: Double) = atan2(sin(l) * cos(E) - tan(b) * sin(E), cos(l))
    private fun declination(l: Double, b: Double) = asin(sin(b) * cos(E) + cos(b) * sin(E) * sin(l))
    private fun azimuthRaw(h: Double, phi: Double, dec: Double) = atan2(sin(h), cos(h) * sin(phi) - tan(dec) * cos(phi))
    private fun altitudeRaw(h: Double, phi: Double, dec: Double) = asin(sin(phi) * sin(dec) + cos(phi) * cos(dec) * cos(h))
    private fun siderealTime(d: Double, lw: Double) = RAD * (280.16 + 360.9856235 * d) - lw

    private fun sunCoords(d: Double): Coords {
        val m = RAD * (357.5291 + 0.98560028 * d)
        val c = RAD * (1.9148 * sin(m) + 0.02 * sin(2 * m) + 0.0003 * sin(3 * m))
        val l = m + c + RAD * 102.9372 + PI
        return Coords(rightAscension(l, 0.0), declination(l, 0.0))
    }

    private fun moonCoords(d: Double): Coords {
        val l0 = RAD * (218.316 + 13.176396 * d)
        val m = RAD * (134.963 + 13.064993 * d)
        val f = RAD * (93.272 + 13.229350 * d)
        val l = l0 + RAD * 6.289 * sin(m)
        val b = RAD * 5.128 * sin(f)
        val dist = 385001 - 20905 * cos(m)
        return Coords(rightAscension(l, b), declination(l, b), dist)
    }

    private fun refraction(h: Double): Double {
        val a = if (h < 0) 0.0 else h
        return 0.0002967 / tan(a + 0.00312536 / (a + 0.08901179))
    }

    private fun toCompass(azRaw: Double): Double = ((azRaw / RAD + 180) % 360 + 360) % 360

    fun sunPosition(t: Instant, lat: Double, lon: Double): Position {
        val lw = RAD * -lon
        val phi = RAD * lat
        val d = toDays(t)
        val c = sunCoords(d)
        val h = siderealTime(d, lw) - c.ra
        return Position(toCompass(azimuthRaw(h, phi, c.dec)), altitudeRaw(h, phi, c.dec) / RAD)
    }

    /** Ascensione retta e declinazione del Sole (radianti). */
    fun sunEquatorial(t: Instant): DoubleArray {
        val c = sunCoords(toDays(t))
        return doubleArrayOf(c.ra, c.dec)
    }

    /** Azimut e altezza (senza rifrazione) di un astro con ascensione retta e declinazione in radianti. */
    fun horizontal(ra: Double, dec: Double, t: Instant, lat: Double, lon: Double): Position {
        val lw = RAD * -lon
        val phi = RAD * lat
        val h = siderealTime(toDays(t), lw) - ra
        return Position(toCompass(azimuthRaw(h, phi, dec)), altitudeRaw(h, phi, dec) / RAD)
    }

    fun moonPosition(t: Instant, lat: Double, lon: Double): Position {
        val lw = RAD * -lon
        val phi = RAD * lat
        val d = toDays(t)
        val c = moonCoords(d)
        val h = siderealTime(d, lw) - c.ra
        val alt = altitudeRaw(h, phi, c.dec)
        return Position(toCompass(azimuthRaw(h, phi, c.dec)), (alt + refraction(alt)) / RAD)
    }

    /** [fraction] illuminata 0..1; [phase] 0 = nuova, 0,25 primo quarto, 0,5 piena, 0,75 ultimo quarto. */
    data class Illumination(val fraction: Double, val phase: Double)

    fun moonIllumination(t: Instant): Illumination {
        val d = toDays(t)
        val s = sunCoords(d)
        val m = moonCoords(d)
        val sdist = 149_598_000.0
        val phi = acos(sin(s.dec) * sin(m.dec) + cos(s.dec) * cos(m.dec) * cos(s.ra - m.ra))
        val inc = atan2(sdist * sin(phi), m.dist - sdist * cos(phi))
        val angle = atan2(cos(s.dec) * sin(s.ra - m.ra), sin(s.dec) * cos(m.dec) - cos(s.dec) * sin(m.dec) * cos(s.ra - m.ra))
        val sgn = if (angle < 0) -1.0 else 1.0
        return Illumination((1 + cos(inc)) / 2, 0.5 + 0.5 * inc * sgn / PI)
    }

    fun phaseName(phase: Double): String {
        val p = ((phase % 1) + 1) % 1
        return when {
            p < 0.03 || p > 0.97 -> "Luna nuova"
            p < 0.22 -> "Falce crescente"
            p < 0.28 -> "Primo quarto"
            p < 0.47 -> "Gibbosa crescente"
            p < 0.53 -> "Luna piena"
            p < 0.72 -> "Gibbosa calante"
            p < 0.78 -> "Ultimo quarto"
            else -> "Falce calante"
        }
    }

    /** Momento in cui [altitude] attraversa [threshold] gradi; [rising] true se sale. */
    data class Crossing(val time: ZonedDateTime, val rising: Boolean)

    /** Attraversamenti tra [start] e [end], campionati ogni 5 minuti e raffinati per interpolazione lineare. */
    fun crossings(start: ZonedDateTime, end: ZonedDateTime, threshold: Double, altitude: (Instant) -> Double): List<Crossing> {
        val out = ArrayList<Crossing>()
        val stepS = 300L
        var t0 = start
        var a0 = altitude(t0.toInstant()) - threshold
        while (t0.isBefore(end)) {
            val t1 = t0.plusSeconds(stepS)
            val a1 = altitude(t1.toInstant()) - threshold
            if (a0 == 0.0 || sign(a0) != sign(a1)) {
                val f = if (a1 == a0) 0.0 else a0 / (a0 - a1)
                out += Crossing(t0.plusSeconds((f * stepS).toLong()), a1 > a0)
            }
            t0 = t1
            a0 = a1
        }
        return out
    }

    data class Event(val time: ZonedDateTime, val azimuth: Double)

    data class DayInfo(
        val sunrise: Event?,
        val sunset: Event?,
        /** Buio completo (sole sotto -18°) della notte che inizia la sera di questo giorno. */
        val darkStart: ZonedDateTime?,
        val darkEnd: ZonedDateTime?,
        val moonrise: Event?,
        val moonset: Event?,
        val illumination: Illumination,
        val nextFull: LocalDate,
        val nextNew: LocalDate,
    )

    fun day(lat: Double, lon: Double, date: LocalDate, zone: ZoneId): DayInfo {
        val start = date.atStartOfDay(zone)
        val end = start.plusDays(1)
        val sun: (Instant) -> Double = { sunPosition(it, lat, lon).altitude }
        val moon: (Instant) -> Double = { moonPosition(it, lat, lon).altitude }

        val sunX = crossings(start, end, -0.833, sun)
        val rise = sunX.firstOrNull { it.rising }?.let { Event(it.time, sunPosition(it.time.toInstant(), lat, lon).azimuth) }
        val set = sunX.firstOrNull { !it.rising }?.let { Event(it.time, sunPosition(it.time.toInstant(), lat, lon).azimuth) }

        val night = crossings(start.plusHours(12), end.plusHours(12), -18.0, sun)
        val darkStart = night.firstOrNull { !it.rising }?.time
        val darkEnd = darkStart?.let { ds -> night.firstOrNull { it.rising && it.time.isAfter(ds) }?.time }

        val moonX = crossings(start, end, 0.133, moon)
        val mRise = moonX.firstOrNull { it.rising }?.let { Event(it.time, moonPosition(it.time.toInstant(), lat, lon).azimuth) }
        val mSet = moonX.firstOrNull { !it.rising }?.let { Event(it.time, moonPosition(it.time.toInstant(), lat, lon).azimuth) }

        val noon = start.plusHours(12).toInstant()
        return DayInfo(
            sunrise = rise, sunset = set, darkStart = darkStart, darkEnd = darkEnd,
            moonrise = mRise, moonset = mSet,
            illumination = moonIllumination(noon),
            nextFull = nextPhase(date, zone, full = true),
            nextNew = nextPhase(date, zone, full = false),
        )
    }

    /** Prima luna piena (o nuova) da [from] in poi: il giorno con la frazione illuminata massima (o minima) locale. */
    fun nextPhase(from: LocalDate, zone: ZoneId, full: Boolean): LocalDate {
        // campioni ogni 6 ore per 32 giorni; il minimo/massimo locale indica il giorno della fase
        val start = from.atStartOfDay(zone)
        val samples = (0..32 * 4).map { i ->
            val t = start.plusHours(6L * i)
            t to moonIllumination(t.toInstant()).fraction
        }
        for (i in 1 until samples.lastIndex) {
            val (t, f) = samples[i]
            val prev = samples[i - 1].second
            val next = samples[i + 1].second
            val isExtreme = if (full) f >= prev && f > next else f <= prev && f < next
            if (isExtreme && (if (full) f > 0.9 else f < 0.1)) return t.toLocalDate()
        }
        return from.plusDays(15)
    }

    private val WINDS = listOf("N", "NNE", "NE", "ENE", "E", "ESE", "SE", "SSE", "S", "SSO", "SO", "OSO", "O", "ONO", "NO", "NNO")

    /** Direzione a parole sulla rosa dei venti a 16 punte (O = ovest). */
    fun cardinal(azimuth: Double): String {
        val a = ((azimuth % 360) + 360) % 360
        return WINDS[((a + 11.25) / 22.5).toInt() % 16]
    }

    /** Media circolare per smorzare la bussola: avvicina [current] a [target] di [factor] lungo l'arco più corto. */
    fun smoothAngle(current: Double, target: Double, factor: Double): Double {
        var diff = ((target - current + 540) % 360) - 180
        if (abs(diff) > 180) diff -= 360 * sign(diff)
        return ((current + diff * factor) % 360 + 360) % 360
    }
}
