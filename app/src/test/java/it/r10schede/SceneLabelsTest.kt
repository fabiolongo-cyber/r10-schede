package it.r10schede

import it.r10schede.match.MatchResult
import it.r10schede.match.SceneLabels
import it.r10schede.match.SceneLabels.Detected
import it.r10schede.match.SceneMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class SceneLabelsTest {
    private val matcher = SceneMatcher(TestData.keywords)
    private val config = TestData.sceneLabels

    private fun best(vararg labels: String, ev: Double? = 11.0): String {
        val d = SceneLabels.describe(labels.mapIndexed { i, l -> Detected(l, 0.9f - i * 0.05f) }, ev, config)
        return when (val r = matcher.match(d.phrase)) {
            is MatchResult.Found -> r.best
            is MatchResult.Unsure -> "unsure"
        }
    }

    @Test
    fun objectsOpenTheRightScenario() {
        assertEquals("pets", best("Dog", "Grass"))
        assertEquals("sun", best("Sunset", "Sky"))
        assertEquals("water", best("Waterfall"))
        assertEquals("food", best("Food", "Tableware", ev = 6.0))
        assertEquals("moon", best("Moon", ev = 1.0))
        assertEquals("fire", best("Fireworks", ev = 1.0))
        assertEquals("macro", best("Flower", "Petal"))
        assertEquals("arch", best("Church", "Building"))
    }

    @Test
    fun lightDecidesWhenNothingIsRecognised() {
        assertEquals("low", best("Unknown thing", ev = 5.0))
        assertEquals("snow", best(ev = 16.0))
        val d = SceneLabels.describe(emptyList(), 12.0, config)
        assertEquals("", d.phrase)
    }

    @Test
    fun wordsAreShownTrimmedAndUnique() {
        val d = SceneLabels.describe(listOf(Detected("Bee", 0.8f), Detected("Flower", 0.9f), Detected("Petal", 0.7f)), 12.0, config)
        assertEquals(listOf("fiore", "ape"), d.words)
    }

    @Test
    fun everyMappedWordHitsAScenario() {
        for ((label, word) in config.labels) {
            if (matcher.rank(word).isEmpty()) fail("'$label' → '$word' non trova nessuno scenario")
        }
        assertTrue(config.labels.size > 50)
    }
}
