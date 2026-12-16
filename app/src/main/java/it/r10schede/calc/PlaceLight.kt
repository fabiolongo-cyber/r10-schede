package it.r10schede.calc

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.abs

/**
 * Orario con la luce migliore per un luogo, data la direzione in cui si inquadra:
 * luce frontale (sole alle spalle), controluce (sole dietro il soggetto), ora blu, Via Lattea nella stessa direzione.
 */
object PlaceLight {

    data class Slot(val time: ZonedDateTime, val sunAltitude: Double, val golden: Boolean)

    data class Result(
        /** direzione dell'inquadratura in gradi, null se non nota */
        val cameraDirection: Double?,
        val front: Slot?,
        val back: Slot?,
        val blueMorning: Pair<ZonedDateTime, ZonedDateTime>?,
        val blueEvening: Pair<ZonedDateTime, ZonedDateTime>?,
        /** ora in cui il centro della Via Lattea è più alto nella direzione dell'inquadratura */
        val milkyWay: ZonedDateTime?,
        val moonFraction: Double,
    )

    /** Differenza tra due direzioni, 0..180 gradi. */
    fun angleDiff(a: Double, b: Double): Double = abs(((a - b) % 360 + 540) % 360 - 180)

    fun compute(lat: Double, lon: Double, cameraDirection: Double?, date: LocalDate, zone: ZoneId, night: Boolean): Result {
        val day = date.atStartOfDay(zone)
        var front: Slot? = null
        var frontScore = Double.MAX_VALUE
        var back: Slot? = null
        var backScore = Double.MAX_VALUE
        if (cameraDirection != null) {
            var t = day
            val end = day.plusDays(1)
            while (t.isBefore(end)) {
                val s = SunMoon.sunPosition(t.toInstant(), lat, lon)
                if (s.altitude > -1) {
                    // sole alle spalle: azimut opposto alla direzione dell'inquadratura
                    val dFront = angleDiff(s.azimuth, cameraDirection + 180)
                    if (dFront <= 50 && s.altitude >= 0) {
                        val score = dFront + (if (s.altitude > 12) (s.altitude - 12) * 2 else 0.0)
                        if (score < frontScore) { frontScore = score; front = Slot(t, s.altitude, s.altitude <= 12) }
                    }
                    // sole dietro il soggetto, basso
                    val dBack = angleDiff(s.azimuth, cameraDirection)
                    if (dBack <= 35 && s.altitude <= 12) {
                        val score = dBack + s.altitude
                        if (score < backScore) { backScore = score; back = Slot(t, s.altitude, true) }
                    }
                }
                t = t.plusMinutes(5)
            }
        }

        val times = SunCalc.times(lat, lon, date, zone)
        fun at(lt: java.time.LocalTime?) = lt?.let { date.atTime(it).atZone(zone) }
        val blueMorning = at(times.blueMorningStart)?.let { a -> at(times.goldenMorningStart)?.let { a to it } }
        val blueEvening = at(times.goldenEveningEnd)?.let { a -> at(times.blueEveningEnd)?.let { a to it } }

        var milky: ZonedDateTime? = null
        if (night && cameraDirection != null) {
            NightSky.darkWindow(lat, lon, date, zone)?.let { (from, to) ->
                var best = -90.0
                var t = from
                while (!t.isAfter(to)) {
                    val p = NightSky.corePosition(t.toInstant(), lat, lon)
                    if (p.altitude >= 3 && angleDiff(p.azimuth, cameraDirection) <= 40 && p.altitude > best) {
                        best = p.altitude; milky = t
                    }
                    t = t.plusMinutes(10)
                }
            }
        }
        val moon = SunMoon.moonIllumination(date.atTime(23, 0).atZone(zone).toInstant()).fraction
        return Result(cameraDirection, front, back, blueMorning, blueEvening, milky, moon)
    }
}
