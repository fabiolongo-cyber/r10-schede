package it.r10schede

import it.r10schede.calc.NightSky
import it.r10schede.calc.PlaceLight
import it.r10schede.calc.Planets
import it.r10schede.calc.SatPasses
import it.r10schede.calc.Sgp4
import it.r10schede.calc.SunMoon
import it.r10schede.calc.Tle
import it.r10schede.data.PlaceKind
import it.r10schede.data.Places
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class SkyTest {
    private val rome = ZoneId.of("Europe/Rome")
    private val lat = 45.46
    private val lon = 9.19

    // ---------------------------------------------------------------- satelliti

    private val issLine1 = "1 25544U 98067A   08264.51782528 -.00002182  00000-0 -11606-4 0  2927"
    private val issLine2 = "2 25544  51.6416 247.4627 0006703 130.5360 325.0288 15.72125391563537"

    @Test
    fun parseTle() {
        assertEquals(0.66816e-4, Tle.parseExp(" 66816-4"), 1e-12)
        assertEquals(-0.11606e-4, Tle.parseExp("-11606-4"), 1e-12)
        assertEquals(0.0, Tle.parseExp(" 00000-0"), 1e-12)
        val t = Tle.parse("ISS (ZARYA)", issLine1, issLine2)!!
        assertEquals(25544, t.catalog)
        assertEquals(51.6416, t.inclination, 1e-9)
        assertEquals(247.4627, t.raan, 1e-9)
        assertEquals(0.0006703, t.eccentricity, 1e-12)
        assertEquals(130.5360, t.argPerigee, 1e-9)
        assertEquals(325.0288, t.meanAnomaly, 1e-9)
        assertEquals(15.72125391, t.meanMotion, 1e-9)
        assertEquals(-0.11606e-4, t.bstar, 1e-12)
        // giorno 264,51782528 del 2008 = 20 settembre, 12:25:40 UTC
        assertEquals(Instant.parse("2008-09-20T12:25:40Z").epochSecond.toDouble(), t.epoch.epochSecond.toDouble(), 1.0)
        val all = Tle.parseAll("ISS (ZARYA)\n$issLine1\n$issLine2\nRIGA SBAGLIATA\n")
        assertEquals(1, all.size)
    }

    @Test
    fun sgp4MatchesSpacetrackReport3() {
        // satellite di prova 88888 dello Spacetrack Report #3 (risultati di riferimento Vallado 2006)
        val tle = Tle(
            name = "TEST", catalog = 88888,
            epoch = LocalDate.of(1980, 1, 1).atStartOfDay().toInstant(ZoneOffset.UTC).plusMillis((274.98708465 * 86_400_000).toLong()),
            inclination = 72.8435, raan = 115.9689, eccentricity = 0.0086731, argPerigee = 52.6988,
            meanAnomaly = 110.5714, meanMotion = 16.05824518, bstar = 0.66816e-4,
        )
        val p = Sgp4(tle)
        val r0 = p.propagate(0.0)!!
        assertEquals(2328.96975, r0[0], 0.05)
        assertEquals(-5995.22051, r0[1], 0.05)
        assertEquals(1719.97297, r0[2], 0.05)
        assertEquals(2.91207, r0[3], 0.001)
        assertEquals(-0.98342, r0[4], 0.001)
        assertEquals(-7.09082, r0[5], 0.001)
        val r360 = p.propagate(360.0)!!
        assertEquals(2456.10707, r360[0], 0.05)
        assertEquals(-6071.93856, r360[1], 0.05)
        assertEquals(1222.89769, r360[2], 0.05)
    }

    @Test
    fun issOrbitIsRealistic() {
        val p = Sgp4(Tle.parse("ISS", issLine1, issLine2)!!)
        assertTrue(p.nearEarth)
        for (m in listOf(0.0, 45.0, 600.0, 1440.0)) {
            val r = p.propagate(m)!!
            val radius = sqrt(r[0] * r[0] + r[1] * r[1] + r[2] * r[2])
            val speed = sqrt(r[3] * r[3] + r[4] * r[4] + r[5] * r[5])
            assertTrue("raggio $radius", radius in 6650.0..6800.0)
            assertTrue("velocità $speed", speed in 7.5..7.9)
        }
    }

    @Test
    fun siderealTimeAndLookAngles() {
        // GMST al 1° gennaio 2000, 12:00 UT = 280,46062°
        assertEquals(Math.toRadians(280.46062), SatPasses.gmst(Instant.parse("2000-01-01T12:00:00Z")), 1e-4)
        // un punto 400 km sopra l'osservatore è allo zenit
        val t = Instant.parse("2026-12-16T21:00:00Z")
        val up = SatPasses.observerEcef(lat, lon, 400.0)
        val th = SatPasses.gmst(t)
        val teme = doubleArrayOf(cos(th) * up[0] - sin(th) * up[1], sin(th) * up[0] + cos(th) * up[1], up[2])
        val look = SatPasses.look(teme, t, lat, lon)
        assertEquals(90.0, look.elevation, 0.5)
        assertEquals(400.0, look.rangeKm, 1.0)
    }

    @Test
    fun earthShadow() {
        // Sole lungo l'asse x
        assertTrue(SatPasses.sunlit(doubleArrayOf(7000.0, 0.0, 0.0), 0.0, 0.0))
        assertFalse(SatPasses.sunlit(doubleArrayOf(-7000.0, 0.0, 0.0), 0.0, 0.0))
        assertTrue(SatPasses.sunlit(doubleArrayOf(-7000.0, 7000.0, 0.0), 0.0, 0.0))
    }

    @Test
    fun issPassesAreConsistent() {
        val tle = Tle.parse("ISS", issLine1, issLine2)!!
        val passes = SatPasses.passes(listOf(tle), lat, lon, tle.epoch, hours = 72)
        for (p in passes) {
            assertTrue(p.max.elevation >= 10)
            assertTrue(!p.start.time.isAfter(p.max.time) && !p.max.time.isAfter(p.end.time))
            assertTrue(p.isStation)
        }
    }

    // ---------------------------------------------------------------- pianeti

    @Test
    fun planetFrameMatchesTheSun() {
        val t = Instant.parse("2026-06-01T00:00:00Z")
        val a = Planets.sunFromEarth(t)
        val b = SunMoon.sunEquatorial(t)
        val dRa = abs(((a[0] - b[0]) * 180 / Math.PI + 540) % 360 - 180)
        assertTrue("ra $dRa", dRa < 0.7)
        assertEquals(Math.toDegrees(b[1]), Math.toDegrees(a[1]), 0.4)
    }

    @Test
    fun oppositionsAndElongations() {
        fun elong(p: Planets.Planet, d: String) = Planets.state(p, Instant.parse("${d}T00:00:00Z")).elongation
        assertTrue(elong(Planets.Planet.JUPITER, "2023-11-03") > 175)
        assertTrue(elong(Planets.Planet.SATURN, "2023-08-27") > 175)
        assertTrue(elong(Planets.Planet.MARS, "2025-01-16") > 170)
        assertEquals(45.4, elong(Planets.Planet.VENUS, "2023-06-04"), 1.5)
    }

    @Test
    fun magnitudesArePlausible() {
        fun mag(p: Planets.Planet, d: String) = Planets.state(p, Instant.parse("${d}T00:00:00Z")).magnitude
        assertTrue(mag(Planets.Planet.JUPITER, "2023-11-03") in -3.1..-2.6)
        assertTrue(mag(Planets.Planet.VENUS, "2023-06-04") in -4.7..-4.1)
        assertTrue(mag(Planets.Planet.MARS, "2025-01-16") in -1.8..-1.0)
        assertTrue(mag(Planets.Planet.SATURN, "2023-08-27") in -0.5..1.2)
    }

    @Test
    fun jupiterVisibleAtOpposition() {
        val j = Planets.night(lat, lon, LocalDate.of(2023, 11, 3), rome).first { it.planet == Planets.Planet.JUPITER }
        assertTrue(j.visible)
        assertTrue(j.bestAltitude > 40)
    }

    // ---------------------------------------------------------------- Via Lattea e meteore

    @Test
    fun milkyWaySeason() {
        val summer = NightSky.milkyWay(lat, lon, LocalDate.of(2026, 7, 15), rome)
        assertTrue(summer.visible)
        assertTrue("alt ${summer.bestAltitude}", summer.bestAltitude in 10.0..17.0)
        assertTrue("az ${summer.bestAzimuth}", summer.bestAzimuth in 160.0..200.0)
        assertFalse(NightSky.milkyWay(lat, lon, LocalDate.of(2026, 12, 15), rome).visible)
        val good = NightSky.nextGoodNights(lat, lon, LocalDate.of(2026, 5, 1), rome)
        assertTrue(good.isNotEmpty())
        assertTrue(good.all { it.date.monthValue in 4..9 })
    }

    @Test
    fun meteorShowers() {
        val list = NightSky.upcomingShowers(lat, lon, LocalDate.of(2026, 12, 16), rome)
        assertEquals(10, list.size)
        assertEquals("Ursidi", list.first().shower.name)
        assertEquals(LocalDate.of(2026, 12, 22), list.first().date)
        assertTrue(list.zipWithNext().all { !it.first.date.isAfter(it.second.date) })
        val perseids = list.first { it.shower.name == "Perseidi" }
        assertTrue(perseids.radiantAltitude > 40)
        assertEquals(LocalDate.of(2027, 8, 12), perseids.date)
        assertEquals(51, NightSky.expectedRate(100, 60.0, 0.0))
        assertEquals(0, NightSky.expectedRate(100, -5.0, 0.0))
    }

    // ---------------------------------------------------------------- luoghi e luce

    @Test
    fun lightForAPlace() {
        assertEquals(20.0, PlaceLight.angleDiff(350.0, 10.0), 1e-9)
        val june = LocalDate.of(2026, 6, 21)
        val east = PlaceLight.compute(lat, lon, 90.0, june, rome, night = true)
        assertTrue("frontale ${east.front}", east.front!!.time.hour >= 18)
        assertTrue("controluce ${east.back}", east.back!!.time.hour <= 8)
        assertNotNull(east.blueEvening)
        val southWinter = PlaceLight.compute(lat, lon, 180.0, LocalDate.of(2026, 12, 21), rome, night = true)
        assertNull(southWinter.front)
        val july = LocalDate.of(2026, 7, 15)
        assertNotNull(PlaceLight.compute(lat, lon, 180.0, july, rome, night = true).milkyWay)
        assertNull(PlaceLight.compute(lat, lon, 0.0, july, rome, night = true).milkyWay)
        assertNull(PlaceLight.compute(lat, lon, null, july, rome, night = true).front)
    }

    @Test
    fun overpassQueryAndParsing() {
        val q = Places.query(45.4612, 9.1867, 10000)
        assertTrue(q.contains("(around:10000,45.46,9.19)"))
        val body = """
            {"elements":[
              {"type":"node","id":1,"lat":45.5,"lon":9.2,"tags":{"tourism":"viewpoint","name":"Belvedere","direction":"W"}},
              {"type":"way","id":2,"center":{"lat":45.6,"lon":9.3},"tags":{"historic":"castle","name":"Castello Visconteo","name:it":"Castello Visconteo"}},
              {"type":"node","id":3,"lat":45.7,"lon":9.4,"tags":{"shop":"bakery","name":"Forno"}},
              {"type":"node","id":4,"lat":45.8,"lon":9.5,"tags":{"natural":"peak","name":"Monte Prova","ele":"1200"}}
            ]}
        """.trimIndent()
        val places = Places.parse(body)
        assertEquals(3, places.size)
        assertEquals(PlaceKind.VIEWPOINT, places[0].kind)
        assertEquals(270.0, places[0].viewDirection!!, 1e-9)
        assertEquals(45.6, places[1].lat, 1e-9)
        assertEquals(PlaceKind.PEAK, places[2].kind)
    }

    @Test
    fun geometry() {
        assertEquals(477.0, Places.distanceKm(45.46, 9.19, 41.90, 12.50), 6.0)
        assertTrue(Places.bearing(45.46, 9.19, 41.90, 12.50) in 140.0..152.0)
        assertEquals(270.0, Places.parseDirection("270")!!, 1e-9)
        assertEquals(45.0, Places.parseDirection("NE")!!, 1e-9)
        assertEquals(135.0, Places.parseDirection("90-180")!!, 1e-9)
        assertEquals(0.0, Places.parseDirection("315-45")!!, 1e-9)
        assertNull(Places.parseDirection("boh"))
    }
}
