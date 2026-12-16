package it.r10schede.calc

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.ZoneOffset
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin

/**
 * Orari del sole calcolati offline (algoritmo NOAA semplificato, precisione ~1-2 minuti).
 */
object SunCalc {

    data class SunTimes(
        val blueMorningStart: LocalTime?,   // sole a -6°
        val goldenMorningStart: LocalTime?, // sole a -4°
        val sunrise: LocalTime?,            // sole a -0,833°
        val goldenMorningEnd: LocalTime?,   // sole a +6°
        val goldenEveningStart: LocalTime?, // +6°
        val sunset: LocalTime?,
        val goldenEveningEnd: LocalTime?,   // -4°
        val blueEveningEnd: LocalTime?,     // -6°
    )

    /** Minuti dalla mezzanotte UTC in cui il sole raggiunge [altitude] gradi, o null se non accade. */
    fun utcMinutes(lat: Double, lon: Double, date: LocalDate, altitude: Double, rising: Boolean): Double? {
        val g = 2 * PI / 365 * (date.dayOfYear - 1)
        val eq = 229.18 * (0.000075 + 0.001868 * cos(g) - 0.032077 * sin(g) - 0.014615 * cos(2 * g) - 0.040849 * sin(2 * g))
        val decl = 0.006918 - 0.399912 * cos(g) + 0.070257 * sin(g) - 0.006758 * cos(2 * g) +
            0.000907 * sin(2 * g) - 0.002697 * cos(3 * g) + 0.00148 * sin(3 * g)
        val la = Math.toRadians(lat)
        val c = (sin(Math.toRadians(altitude)) - sin(la) * sin(decl)) / (cos(la) * cos(decl))
        if (c < -1 || c > 1) return null
        val h = Math.toDegrees(acos(c))
        return if (rising) 720 - 4 * (lon + h) - eq else 720 - 4 * (lon - h) - eq
    }

    fun localTime(lat: Double, lon: Double, date: LocalDate, altitude: Double, rising: Boolean, zone: ZoneId): LocalTime? {
        val m = utcMinutes(lat, lon, date, altitude, rising) ?: return null
        val utc = ZonedDateTime.of(date.atStartOfDay(), ZoneOffset.UTC).plusSeconds((m * 60).toLong())
        return utc.withZoneSameInstant(zone).toLocalTime()
    }

    fun times(lat: Double, lon: Double, date: LocalDate, zone: ZoneId = ZoneId.systemDefault()): SunTimes {
        fun t(alt: Double, rising: Boolean) = localTime(lat, lon, date, alt, rising, zone)
        return SunTimes(
            blueMorningStart = t(-6.0, true),
            goldenMorningStart = t(-4.0, true),
            sunrise = t(-0.833, true),
            goldenMorningEnd = t(6.0, true),
            goldenEveningStart = t(6.0, false),
            sunset = t(-0.833, false),
            goldenEveningEnd = t(-4.0, false),
            blueEveningEnd = t(-6.0, false),
        )
    }

    data class City(val name: String, val lat: Double, val lon: Double)

    val CITIES = listOf(
        City("Milano", 45.46, 9.19), City("Torino", 45.07, 7.69), City("Venezia", 45.44, 12.33),
        City("Trento", 46.07, 11.12), City("Bologna", 44.49, 11.34), City("Firenze", 43.77, 11.25),
        City("Roma", 41.90, 12.50), City("Napoli", 40.85, 14.27), City("Bari", 41.12, 16.87),
        City("Palermo", 38.12, 13.36), City("Cagliari", 39.22, 9.12), City("Aosta", 45.74, 7.32),
    )
}
