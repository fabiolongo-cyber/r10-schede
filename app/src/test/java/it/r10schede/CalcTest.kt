package it.r10schede

import it.r10schede.calc.PhotoCalc
import it.r10schede.calc.SunCalc
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class CalcTest {
    @Test
    fun rule500AndNpf() {
        assertEquals(17.36, PhotoCalc.rule500(18), 0.01)
        assertEquals(13.0, PhotoCalc.npf(18, 3.5), 0.05)
        assertEquals("17,4", PhotoCalc.formatDecimal(PhotoCalc.rule500(18), 1))
    }

    @Test
    fun maxApertureFollowsZoom() {
        assertEquals(3.5, PhotoCalc.maxAperture(18), 0.0)
        assertEquals(6.3, PhotoCalc.maxAperture(150), 0.0)
        assertEquals(3.5, PhotoCalc.aperturesFor(18).first(), 0.0)
        assertEquals(6.3, PhotoCalc.aperturesFor(150).first(), 0.0)
    }

    @Test
    fun minShutter() {
        // 150 mm senza IS: 1/240 → tempo standard più rapido sicuro 1/250
        assertEquals("1/250 s", PhotoCalc.formatShutter(PhotoCalc.minShutter(150, false, 0.0)))
        // 18 mm con IS 3 stop: 8/28.8 ≈ 0.28 s → 1/4 s
        assertEquals("1/4 s", PhotoCalc.formatShutter(PhotoCalc.minShutter(18, true, 3.0)))
        assertEquals("2 s", PhotoCalc.formatShutter(2.0))
    }

    @Test
    fun depthOfField() {
        val d = PhotoCalc.dof(18, 8.0, 3.0)
        assertEquals(2.15, d.hyperfocalM, 0.02)
        assertTrue(d.farM.isInfinite())
        // a fuoco sull'iperfocale il limite vicino è circa metà iperfocale
        assertEquals(d.hyperfocalM / 2, PhotoCalc.dof(18, 8.0, d.hyperfocalM).nearM, 0.02)
        val portrait = PhotoCalc.dof(150, 6.3, 5.0)
        assertTrue(portrait.totalM < 0.3)
        assertEquals("∞", PhotoCalc.formatMeters(Double.POSITIVE_INFINITY))
    }

    @Test
    fun sunTimesMilanDecember() {
        val zone = ZoneId.of("Europe/Rome")
        val t = SunCalc.times(45.46, 9.19, LocalDate.of(2026, 12, 16), zone)
        assertClose(LocalTime.of(7, 56), t.sunrise)
        assertClose(LocalTime.of(16, 40), t.sunset)
        assertTrue(t.blueMorningStart!! < t.goldenMorningStart!!)
        assertTrue(t.goldenEveningStart!! < t.sunset!!)
    }

    @Test
    fun sunTimesMilanJune() {
        val zone = ZoneId.of("Europe/Rome")
        val t = SunCalc.times(45.46, 9.19, LocalDate.of(2026, 6, 21), zone)
        assertClose(LocalTime.of(5, 34), t.sunrise)
        assertClose(LocalTime.of(21, 15), t.sunset)
    }

    @Test
    fun polarNightHasNoSunrise() {
        val t = SunCalc.times(78.2, 15.6, LocalDate.of(2026, 12, 21), ZoneId.of("UTC"))
        assertNull(t.sunrise)
        assertNotNull(t)
    }

    private fun assertClose(expected: LocalTime, actual: LocalTime?, minutes: Long = 4) {
        assertNotNull(actual)
        val diff = Duration.between(expected, actual).abs().toMinutes()
        assertTrue("atteso $expected, calcolato $actual", diff <= minutes)
    }
}
