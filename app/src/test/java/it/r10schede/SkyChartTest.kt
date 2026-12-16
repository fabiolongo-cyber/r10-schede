package it.r10schede

import it.r10schede.calc.SatPasses
import it.r10schede.calc.SkyChart
import it.r10schede.calc.StarCatalog
import it.r10schede.calc.Tle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin

class SkyChartTest {
    private val stars by lazy { StarCatalog.parse(TestData.asset("stars.txt")) }

    private fun angle(a: StarCatalog.Star, b: StarCatalog.Star): Double {
        val c = sin(a.dec) * sin(b.dec) + cos(a.dec) * cos(b.dec) * cos(a.ra - b.ra)
        return Math.toDegrees(acos(c.coerceIn(-1.0, 1.0)))
    }

    @Test
    fun catalogue() {
        assertTrue(stars.size > 1500)
        val polaris = stars.first { it.key == "Alp UMi" }
        assertEquals(89.26, Math.toDegrees(polaris.dec), 0.02)
        assertEquals(2.02, polaris.mag, 0.01)
        val sirius = stars.first { it.key == "Alp CMa" }
        assertTrue(sirius.mag < -1.4)
        // ogni nome italiano corrisponde a una stella del catalogo
        for (k in StarCatalog.NAMES.keys) assertTrue("manca $k", stars.any { it.key == k })
    }

    @Test
    fun constellationFiguresAreComplete() {
        val segments = StarCatalog.segments(stars)
        val expected = StarCatalog.CONSTELLATIONS.sumOf { c -> c.lines.sumOf { it.size - 1 } }
        assertEquals(expected, segments.size)
        // nessun segmento assurdo: le stelle collegate sono vicine nel cielo
        for ((a, b) in segments) assertTrue("${stars[a].key} - ${stars[b].key}", angle(stars[a], stars[b]) < 32)
        // Orsa Maggiore: Dubhe e Merak sono a circa 5,4°
        val dubhe = stars.first { it.key == "Alp UMa" }
        val merak = stars.first { it.key == "Bet UMa" }
        assertEquals(5.4, angle(dubhe, merak), 0.2)
        assertEquals(StarCatalog.CONSTELLATIONS.size, StarCatalog.members(stars).count { it.second.size >= 2 })
    }

    @Test
    fun galacticCoordinates() {
        val centre = SkyChart.galacticToEquatorial(0.0, 0.0)
        assertEquals(266.405, Math.toDegrees(centre[0]), 0.05)
        assertEquals(-28.936, Math.toDegrees(centre[1]), 0.05)
        val pole = SkyChart.galacticToEquatorial(0.0, 90.0)
        assertEquals(27.128, Math.toDegrees(pole[1]), 0.05)
        // Deneb (l ≈ 84,3°, b ≈ 2,0°) è sulla Via Lattea
        val deneb = SkyChart.galacticToEquatorial(84.28, 1.99)
        assertEquals(310.36, Math.toDegrees(deneb[0]), 0.2)
        assertEquals(45.28, Math.toDegrees(deneb[1]), 0.2)
        assertEquals(91, SkyChart.galacticPlane(4).size)
    }

    @Test
    fun poseAndProjection() {
        // telefono in verticale, schermo verso di sé, fotocamera verso il nord magnetico
        val upright = floatArrayOf(1f, 0f, 0f, 0f, 0f, -1f, 0f, 1f, 0f)
        val pose = SkyChart.Pose(upright, 3.0) // declinazione +3°: il nord geografico è a 3° a sinistra
        val cam = pose.camera()
        assertEquals(3.0, cam.azimuth, 1e-6)
        assertEquals(0.0, cam.altitude, 1e-6)
        assertEquals(3.0, pose.heading(), 1e-6)

        val f = 1000.0
        val centre = SkyChart.project(pose.toDevice(SkyChart.vector(3.0, 0.0)), f, 500.0, 900.0)
        assertTrue(centre.front)
        assertEquals(500f, centre.x, 0.01f)
        assertEquals(900f, centre.y, 0.01f)
        val right = SkyChart.project(pose.toDevice(SkyChart.vector(13.0, 0.0)), f, 500.0, 900.0)
        assertEquals(500 + f * Math.tan(Math.toRadians(10.0)), right.x.toDouble(), 0.5)
        val up = SkyChart.project(pose.toDevice(SkyChart.vector(3.0, 10.0)), f, 500.0, 900.0)
        assertTrue(up.y < 900f)
        assertFalse(SkyChart.project(pose.toDevice(SkyChart.vector(183.0, 0.0)), f, 500.0, 900.0).front)

        // telefono in piano, schermo verso l'alto, parte alta verso est magnetico
        val flatEast = floatArrayOf(0f, 1f, 0f, -1f, 0f, 0f, 0f, 0f, 1f)
        val p2 = SkyChart.Pose(flatEast, 0.0)
        assertEquals(90.0, p2.heading(), 1e-6)
        assertEquals(-90.0, p2.camera().altitude, 1e-6)
    }

    @Test
    fun domeAndAngles() {
        val zenith = SkyChart.dome(123.0, 90.0, 0.0, 100.0, 100.0, 80.0)!!
        assertEquals(100f, zenith.first, 0.01f); assertEquals(100f, zenith.second, 0.01f)
        val east = SkyChart.dome(90.0, 0.0, 0.0, 100.0, 100.0, 80.0)!!
        assertEquals(180f, east.first, 0.01f); assertEquals(100f, east.second, 0.01f)
        val ahead = SkyChart.dome(200.0, 45.0, 200.0, 100.0, 100.0, 80.0)!!
        assertEquals(100f, ahead.first, 0.01f); assertEquals(60f, ahead.second, 0.01f)
        assertNull(SkyChart.dome(0.0, -5.0, 0.0, 100.0, 100.0, 80.0))

        assertEquals(20.0, SkyChart.azimuthDelta(350.0, 10.0), 1e-9)
        assertEquals(-20.0, SkyChart.azimuthDelta(10.0, 350.0), 1e-9)
        assertEquals(90.0, SkyChart.separation(0.0, 0.0, 0.0, 90.0), 1e-6)
        assertEquals(10.0, SkyChart.separation(355.0, 0.0, 5.0, 0.0), 1e-6)

        val (h, v) = SkyChart.r10FieldOfView(18.0)
        assertEquals(63.6, h, 0.3); assertEquals(44.9, v, 0.3)
        // anteprima 3:4 su schermo più alto: conta l'altezza
        assertEquals(2000 * 6.3 / 9.8, SkyChart.previewFocalPx(1080.0, 2000.0, 6.3, 9.8, 7.4), 1e-6)
    }

    @Test
    fun satelliteTrack() {
        val l1 = "1 25544U 98067A   08264.51782528 -.00002182  00000-0 -11606-4 0  2927"
        val l2 = "2 25544  51.6416 247.4627 0006703 130.5360 325.0288 15.72125391563537"
        val tle = Tle.parse("ISS", l1, l2)!!
        val pass = SatPasses.passes(listOf(tle), 45.46, 9.19, tle.epoch, hours = 72).first()
        val track = SatPasses.track(tle, pass, 45.46, 9.19)
        assertTrue(track.size > 10)
        val top = track.maxBy { it.elevation }
        assertEquals(pass.max.elevation, top.elevation, 1.5)
        assertTrue(track.first().time.isBefore(pass.start.time))
        val now = SatPasses.at(tle, pass.max.time, 45.46, 9.19)
        assertNotNull(now)
        assertEquals(pass.max.azimuth, now!!.azimuth, 0.5)
        assertTrue(Instant.EPOCH.isBefore(pass.max.time))
    }
}
