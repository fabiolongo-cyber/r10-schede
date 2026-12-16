package it.r10schede

import it.r10schede.voice.SpeechNormalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeechNormalizerTest {
    private val n = SpeechNormalizer(TestData.tts)

    @Test
    fun ordinalsAndFractions() {
        assertEquals("un duecentocinquantesimo", SpeechNormalizer.fraction(1, 250))
        assertEquals("un millesimo", SpeechNormalizer.fraction(1, 1000))
        assertEquals("un quattromillesimo", SpeechNormalizer.fraction(1, 4000))
        assertEquals("un centoventicinquesimo", SpeechNormalizer.fraction(1, 125))
        assertEquals("un sessantesimo", SpeechNormalizer.fraction(1, 60))
        assertEquals("un terzo", SpeechNormalizer.fraction(1, 3))
        assertEquals("due terzi", SpeechNormalizer.fraction(2, 3))
        assertEquals("un mezzo", SpeechNormalizer.fraction(1, 2))
        assertEquals("un ventitreesimo", SpeechNormalizer.fraction(1, 23))
        assertEquals("ventuno", SpeechNormalizer.cardinal(21))
        assertEquals("milleseicento", SpeechNormalizer.cardinal(1600))
    }

    @Test
    fun cardTextBecomesSpeakable() {
        val out = n.normalize("**f/3.5** a 18 mm → **1/250 s** · MENU → Scatto → *Modalità IS* [IS mode] ≈ ok")
        assertFalse(out.contains("*"))
        assertFalse(out.contains("["))
        assertFalse(out.contains("→"))
        assertTrue(out, out.contains("f 3 virgola 5"))
        assertTrue(out, out.contains("18 millimetri"))
        assertTrue(out, out.contains("un duecentocinquantesimo di secondo"))
        assertTrue(out, out.contains("i esse"))
        assertTrue(out, out.contains("circa"))
    }

    @Test
    fun termsAreWholeWords() {
        val out = n.normalize("Ghiera su **Av** con ISO 100, M-Fn + ghiera, A+")
        assertTrue(out, out.contains("A vu"))
        assertTrue(out, out.contains("iso 100"))
        assertTrue(out, out.contains("emme effe enne"))
        assertTrue(out, out.contains("A più"))
        assertFalse(out, out.contains("i esseO"))
    }

    @Test
    fun secondsAndCompensation() {
        assertTrue(n.normalize("Tempo 30 s").contains("30 secondi"))
        assertTrue(n.normalize("Tempo 1 s").contains("1 secondo"))
        assertTrue(n.normalize("±1/3 stop").contains("più o meno un terzo stop"))
    }

    @Test
    fun everyScenarioTextIsClean() {
        for (sc in TestData.scenarios) {
            val texts = sc.settings.flatMap { listOf(it.value, it.howto) } + sc.tip
            for (t in texts.filterNotNull()) {
                val out = n.normalize(t)
                assertFalse("${sc.id}: $out", out.contains("*") || out.contains("[") || out.contains("→") || out.contains("/"))
            }
        }
    }
}
