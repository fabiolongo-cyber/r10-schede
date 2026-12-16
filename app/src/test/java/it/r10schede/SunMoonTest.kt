package it.r10schede

import it.r10schede.calc.SunCalc
import it.r10schede.calc.SunMoon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs

class SunMoonTest {
    private val rome = ZoneId.of("Europe/Rome")
    private val lat = 45.46
    private val lon = 9.19

    @Test
    fun sunriseAndSunsetMatchTheExistingCalculator() {
        for (date in listOf(LocalDate.of(2026, 12, 21), LocalDate.of(2026, 6, 21), LocalDate.of(2026, 3, 20))) {
            val d = SunMoon.day(lat, lon, date, rome)
            val ref = SunCalc.times(lat, lon, date, rome)
            assertNotNull(d.sunrise)
            val rise = d.sunrise!!
            val set = d.sunset!!
            val dRise = abs(Duration.between(ref.sunrise!!, rise.time.toLocalTime()).toMinutes())
            val dSet = abs(Duration.between(ref.sunset!!, set.time.toLocalTime()).toMinutes())
            assertTrue("alba $date: ${rise.time} vs ${ref.sunrise}", dRise <= 4)
            assertTrue("tramonto $date: ${set.time} vs ${ref.sunset}", dSet <= 4)
        }
    }

    @Test
    fun sunAzimuthAtSunriseAndSunset() {
        val winter = SunMoon.day(lat, lon, LocalDate.of(2026, 12, 21), rome)
        // a Milano a dicembre il sole sorge a sud-est (~123°) e tramonta a sud-ovest (~237°)
        assertEquals(123.0, winter.sunrise!!.azimuth, 3.0)
        assertEquals(237.0, winter.sunset!!.azimuth, 3.0)
        val equinox = SunMoon.day(lat, lon, LocalDate.of(2026, 3, 20), rome)
        assertEquals(90.0, equinox.sunrise!!.azimuth, 3.0)
        assertEquals(270.0, equinox.sunset!!.azimuth, 3.0)
    }

    @Test
    fun sunIsHighAtNoonInSummerAndSouth() {
        val p = SunMoon.sunPosition(Instant.parse("2026-06-21T11:25:00Z"), lat, lon)
        assertEquals(68.0, p.altitude, 1.5)
        assertEquals(180.0, p.azimuth, 6.0)
    }

    @Test
    fun darknessAtNight() {
        val d = SunMoon.day(lat, lon, LocalDate.of(2026, 12, 21), rome)
        val start = d.darkStart!!
        val end = d.darkEnd!!
        // buio completo verso le 18:30 e fino alle 6:15 circa
        assertEquals(18, start.hour)
        assertTrue(end.hour in 5..6)
        assertTrue(end.isAfter(start))
    }

    @Test
    fun moonPhases() {
        // 25 gennaio 2024 luna piena, 11 gennaio 2024 luna nuova
        val full = SunMoon.moonIllumination(Instant.parse("2024-01-25T18:00:00Z"))
        assertTrue(full.fraction > 0.98)
        assertEquals("Luna piena", SunMoon.phaseName(full.phase))
        val new = SunMoon.moonIllumination(Instant.parse("2024-01-11T12:00:00Z"))
        assertTrue(new.fraction < 0.02)
        assertEquals("Luna nuova", SunMoon.phaseName(new.phase))
        assertEquals("Primo quarto", SunMoon.phaseName(0.25))
        assertEquals("Ultimo quarto", SunMoon.phaseName(0.75))
    }

    @Test
    fun nextFullAndNewMoon() {
        val fullDate = SunMoon.nextPhase(LocalDate.of(2024, 1, 12), rome, full = true)
        assertTrue("piena $fullDate", abs(fullDate.toEpochDay() - LocalDate.of(2024, 1, 25).toEpochDay()) <= 1)
        val newDate = SunMoon.nextPhase(LocalDate.of(2024, 1, 26), rome, full = false)
        assertTrue("nuova $newDate", abs(newDate.toEpochDay() - LocalDate.of(2024, 2, 9).toEpochDay()) <= 1)
    }

    @Test
    fun fullMoonRisesAroundSunset() {
        val d = SunMoon.day(lat, lon, LocalDate.of(2024, 1, 25), rome)
        val moonrise = d.moonrise!!
        val sunset = d.sunset!!
        assertTrue(abs(Duration.between(moonrise.time, sunset.time).toMinutes()) < 120)
        // la luna piena d'inverno sorge a nord-est
        assertTrue(moonrise.azimuth in 40.0..80.0)
    }

    @Test
    fun cardinalAndSmoothing() {
        assertEquals("N", SunMoon.cardinal(359.0))
        assertEquals("E", SunMoon.cardinal(90.0))
        assertEquals("SO", SunMoon.cardinal(225.0))
        assertEquals("OSO", SunMoon.cardinal(247.0))
        // da 350° a 10° passa per il nord, non per il sud
        assertEquals(0.0, SunMoon.smoothAngle(350.0, 10.0, 0.5), 1e-9)
        assertEquals(355.0, SunMoon.smoothAngle(10.0, 340.0, 0.5), 1e-9)
    }
}
