package it.r10schede

import it.r10schede.calc.SkyChart
import it.r10schede.calc.SpotPlanner
import it.r10schede.calc.SunMoon
import it.r10schede.calc.TimeLapseCalc
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class PlannerTest {
    private val rome = ZoneId.of("Europe/Rome")
    private val lat = 45.46
    private val lon = 9.19
    private val from = LocalDate.of(2027, 1, 1)

    @Test
    fun timeLapse() {
        assertEquals(721, TimeLapseCalc.shots(60.0, 5.0))
        assertEquals(28.84, TimeLapseCalc.clipSeconds(721, 25), 0.01)
        assertEquals(250, TimeLapseCalc.shotsForClip(10.0, 25))
        assertEquals(20.75, TimeLapseCalc.durationMin(250, 5.0), 1e-9)
        assertEquals(721 * 15.0 / 1024, TimeLapseCalc.memoryGb(721, TimeLapseCalc.Format.CRAW), 1e-9)
        assertEquals(125, TimeLapseCalc.speedUp(5.0, 25))
        assertEquals(29.0, TimeLapseCalc.maxShutter(30.0), 1e-9)
        assertEquals(1.0, TimeLapseCalc.maxShutter(2.0), 1e-9)
        assertEquals(0.5, TimeLapseCalc.maxShutter(1.0), 1e-9)
        assertEquals("45 s", TimeLapseCalc.formatDuration(45.0))
        assertEquals("1 h 30 min", TimeLapseCalc.formatDuration(5400.0))
        assertEquals("2 h", TimeLapseCalc.formatDuration(7200.0))
        assertEquals("20 min", TimeLapseCalc.formatDuration(1200.0))
        assertEquals("0:29", TimeLapseCalc.formatClip(28.84))
        assertEquals("1:05", TimeLapseCalc.formatClip(65.0))
    }

    @Test
    fun dayPathCrossesHorizonAtSunriseAndSunset() {
        val date = LocalDate.of(2027, 6, 21)
        val path = SkyChart.dayPath(date, rome) { SunMoon.sunPosition(it, lat, lon) }
        assertEquals(145, path.size)
        val info = SunMoon.day(lat, lon, date, rome)
        val noon = path.maxBy { it.altitude }
        assertEquals(67.0, noon.altitude, 1.5) // 90 − 45,46 + 23,44
        assertTrue(noon.time.hour in 13..13) // mezzogiorno solare con l'ora legale
        // il percorso attraversa l'orizzonte vicino all'azimut dell'alba
        val crossing = path.zipWithNext().first { (a, b) -> a.altitude < 0 && b.altitude >= 0 }
        assertEquals(info.sunrise!!.azimuth, crossing.second.azimuth, 3.0)
    }

    @Test
    fun sunriseAlignedEastNearEquinoxes() {
        val plan = SpotPlanner.plan(lat, lon, 90.0, from, rome)
        assertEquals(2, plan.sunriseAligned.size)
        val months = plan.sunriseAligned.map { it.monthValue }
        assertEquals(listOf(3, 9), months)
        // a est il sole sorge nell'inquadratura per diverse settimane attorno agli equinozi
        assertTrue(plan.sunriseInFrame.isNotEmpty())
        // il sole non tramonta mai a est
        assertTrue(plan.sunsetInFrame.isEmpty())
    }

    @Test
    fun summerSunsetToTheNorthWest() {
        val plan = SpotPlanner.plan(lat, lon, 300.0, from, rome)
        val solstice = LocalDate.of(2027, 6, 21)
        assertTrue(plan.sunsetInFrame.any { !solstice.isBefore(it.from) && !solstice.isAfter(it.to) })
        assertTrue(plan.sunsetInFrame.none { !LocalDate.of(2027, 12, 21).isBefore(it.from) && !LocalDate.of(2027, 12, 21).isAfter(it.to) })
        // 300° è vicino al tramonto massimo a nord-ovest (~303°): allineamento vicino al solstizio, oppure nessuno se non lo raggiunge
        for (t in plan.sunsetAligned) assertTrue(t.monthValue in 5..8)
        // inquadrando verso sud-est (120°) il sole d'estate tramonta alle spalle: luce frontale la sera
        val front = SpotPlanner.plan(lat, lon, 120.0, from, rome)
        assertTrue(front.frontEvening.any { !solstice.isBefore(it.from) && !solstice.isAfter(it.to) })
    }

    @Test
    fun milkyWayAndFullMoon() {
        val plan = SpotPlanner.plan(lat, lon, 160.0, from, rome)
        assertTrue(plan.milkyWay.isNotEmpty())
        for (p in plan.milkyWay) assertTrue("${p.from}", p.from.monthValue in 2..10)
        assertTrue(plan.milkyWay.any { it.from.monthValue in 5..8 })
        // luna piena che sorge a sud-est: succede d'estate (la luna piena sta opposta al sole)
        val moon = SpotPlanner.plan(lat, lon, 125.0, from, rome)
        assertTrue(moon.fullMoon.isNotEmpty())
        assertTrue(moon.fullMoon.all { it.fraction >= 0.85 })
        assertTrue(moon.fullMoon.any { it.rising && it.time.monthValue in 5..8 })
        // senza direzione si cercano comunque le notti buone per la Via Lattea
        val noDir = SpotPlanner.plan(lat, lon, null, from, rome, days = 240)
        assertTrue(noDir.milkyWay.isNotEmpty())
        assertTrue(noDir.sunriseInFrame.isEmpty() && noDir.fullMoon.isEmpty())
    }
}
