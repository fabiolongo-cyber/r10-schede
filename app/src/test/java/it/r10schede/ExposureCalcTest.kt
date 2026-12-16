package it.r10schede

import it.r10schede.calc.ExposureCalc
import it.r10schede.calc.KelvinCalc
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExposureCalcTest {

    @Test
    fun ev100FromPhoneValues() {
        // f/1.8, 1/100 s, ISO 100 → log2(3,24 × 100) ≈ 8,34
        assertEquals(8.34, ExposureCalc.ev100(1.8, 1 / 100.0, 100.0), 0.01)
        // raddoppiare gli ISO del telefono vuol dire meno luce: EV scende di 1
        assertEquals(7.34, ExposureCalc.ev100(1.8, 1 / 100.0, 200.0), 0.01)
    }

    @Test
    fun sunny16() {
        val p = ExposureCalc.aperturePriority(15.0, 16.0, 100)
        assertEquals(1 / 125.0, p.seconds, 1e-9)
        assertEquals(ExposureCalc.Limit.OK, p.limit)
        assertTrue(kotlin.math.abs(p.errorStops) < 0.2)
    }

    @Test
    fun autoIsoAperturePriorityKeepsHandheldShutter() {
        // interni (EV 5) a f/4: serve ISO 3200 per stare intorno a 1/60
        val p = ExposureCalc.aperturePriority(5.0, 4.0, null)
        assertEquals(3200, p.iso)
        assertEquals(1 / 60.0, p.seconds, 1e-9)
    }

    @Test
    fun shutterPriority() {
        val fixed = ExposureCalc.shutterPriority(12.0, 1 / 250.0, 100)
        assertEquals(4.0, fixed.aperture, 1e-9)
        val auto = ExposureCalc.shutterPriority(12.0, 1 / 250.0, null)
        assertEquals(400, auto.iso)
        assertEquals(8.0, auto.aperture, 1e-9)
    }

    @Test
    fun limits() {
        assertEquals(ExposureCalc.Limit.TOO_DARK, ExposureCalc.aperturePriority(-3.0, 3.5, 100).limit)
        assertEquals(ExposureCalc.Limit.TOO_BRIGHT, ExposureCalc.aperturePriority(17.0, 3.5, 12800).limit)
        assertEquals(ExposureCalc.Limit.TOO_DARK, ExposureCalc.shutterPriority(3.0, 1 / 2000.0, 100).limit)
    }

    @Test
    fun formatting() {
        assertEquals("1/125", ExposureCalc.formatShutter(1 / 125.0))
        assertEquals("1/4", ExposureCalc.formatShutter(0.25))
        assertEquals("0,5\"", ExposureCalc.formatShutter(0.5))
        assertEquals("2\"", ExposureCalc.formatShutter(2.0))
        assertEquals("30\"", ExposureCalc.formatShutter(30.0))
        assertEquals("f/5,6", ExposureCalc.formatAperture(5.6))
        assertEquals("f/8", ExposureCalc.formatAperture(8.0))
    }

    @Test
    fun kelvinEstimateRoundTrip() {
        for (k in listOf(2700, 3200, 4000, 5500, 6500, 8000)) {
            val ratio = KelvinCalc.expectedRatio(k.toDouble())
            val est = KelvinCalc.estimate(ratio, 1.0)
            assertTrue("$k stimato $est", kotlin.math.abs(est - k) <= 100)
        }
        // luce calda = immagine più rossa
        assertTrue(KelvinCalc.expectedRatio(3000.0) > KelvinCalc.expectedRatio(6500.0))
        assertEquals(1.0, KelvinCalc.expectedRatio(5500.0), 1e-9)
    }

    @Test
    fun whiteBalanceSuggestion() {
        assertEquals("Tungsteno", KelvinCalc.suggest(3200).preset)
        assertEquals(3200, KelvinCalc.suggest(3180).kelvinSetting)
        assertEquals("Luce diurna", KelvinCalc.suggest(5400).preset)
        assertEquals(10000, KelvinCalc.suggest(12000).kelvinSetting)
        assertEquals(2500, KelvinCalc.suggest(2000).kelvinSetting)
    }
}
