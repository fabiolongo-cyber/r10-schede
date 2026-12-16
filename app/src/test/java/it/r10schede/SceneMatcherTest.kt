package it.r10schede

import it.r10schede.match.MatchResult
import it.r10schede.match.SceneMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class SceneMatcherTest {
    private val matcher = SceneMatcher(TestData.keywords)

    /** Frase detta → scenario atteso (e, se indicata, un'alternativa attesa). */
    private val phrases = listOf(
        "bambini che giocano a calcio al tramonto" to "sport>sun",
        "cielo stellato in montagna col treppiede" to "star",
        "il mio gatto in casa" to "pets",
        "ritratto di mia figlia in controluce" to "port>sun",
        "concerto al chiuso" to "live",
        "cascata nel bosco" to "water",
        "fuochi d'artificio a capodanno" to "fire",
        "le foto vengono sfocate" to "fix",
        "la luna piena" to "moon",
        "un bel paesaggio di colline" to "land",
        "foto di gruppo con gli amici" to "grp",
        "uccelli in volo sul lago" to "wild",
        "moto in pista con effetto movimento" to "pan",
        "giro in città per le strade" to "trav",
        "interno di una chiesa" to "arch",
        "cena al ristorante a lume di candela" to "low",
        "spettacolo a teatro" to "live",
        "la via lattea" to "star",
        "acqua setosa del torrente" to "water",
        "sciare sulla neve" to "snow",
        "un fiore da vicino" to "macro",
        "il piatto di pasta" to "food",
        "foto con il flash" to "fl",
        "time lapse delle nuvole" to "tl",
        "girare un video" to "vid",
        "scie delle auto di notte" to "trail",
        "festa di compleanno" to "party",
        "pesci all'acquario" to "zoo",
        "escursione in montagna" to "hike",
        "il cane che corre in giardino" to "pets>sport",
        "un selfie con gli amici" to "selfie",
        "silhouette al tramonto" to "silh>sun",
        "panorama di montagna con il cielo bruciato" to "pano",
        "nebbia sul lago" to "fog",
        "foto dal finestrino del treno" to "glass",
        "sagoma di una persona contro il sole" to "silh",
        "problema, le foto sono troppo scure" to "fix",
        "ho il nuovo obiettivo 18-150" to "lens",
        "modalità scena" to "scn",
        "foto veloce di famiglia" to "base",
        "primo piano di mio marito" to "port",
        "partita di basket" to "sport",
        "cerbiatto nel prato" to "wild",
        "ciclista in velocità" to "pan",
        "il duomo di Milano" to "arch",
        "museo con poca luce" to "low",
        "cantante sul palco" to "live",
        "stelle cadenti" to "star",
        "fuochi sul mare" to "fire",
        "fiume con effetto seta" to "water",
        "alba sul mare" to "sun",
        "spiaggia in pieno sole" to "snow",
        "farfalla su un fiore" to "macro",
        "torta di compleanno" to "food>party",
        "flash di sera" to "fl",
        "intervallometro per le nuvole" to "tl",
        "registrare un filmato" to "vid",
        "la luna sopra la città" to "moon",
        "traffico di notte" to "trail",
        "matrimonio in chiesa" to "party>arch",
        "il leone allo zoo" to "zoo",
        "trekking sul sentiero" to "hike",
        "cucciolo di cane" to "pets",
        "vlog in viaggio" to "selfie",
        "foto hdr ad alto contrasto" to "pano",
        "pioggia in città" to "fog",
        "attraverso il vetro dell'aereo" to "glass",
        "contorno scuro contro il cielo" to "silh",
        "la macchina non mette a fuoco" to "fix",
        "foto mosse" to "fix",
        "zoom al massimo" to "lens",
        "la nonna e i nipoti" to "port",
        "squadra in posa" to "grp",
        "gara di atletica" to "sport",
        "aquila in cielo" to "wild",
        "auto da corsa in pista" to "pan",
        "mercato in piazza" to "trav",
        "castello medievale" to "arch",
        "candele sulla tavola" to "low",
        "saggio di danza dei bambini" to "live>sport",
        "cielo notturno pieno di stelle" to "star",
        "capodanno in piazza" to "fire",
        "ruscello in montagna con il treppiede" to "water",
        "sole che tramonta dietro le colline" to "sun",
        "neve fresca" to "snow",
        "goccia d'acqua su una foglia" to "macro",
        "fotografare un temporale" to "fog",
        "da una finestra" to "glass",
        "il mio coniglio" to "pets",
        "fiori in primavera" to "macro",
        "eclissi di luna" to "moon",
        "ombra cinese" to "silh",
        "foto granulose con tanto rumore" to "fix",
        "foto al volo in gita" to "base",
        "programmi scena della fotocamera" to "scn",
        "la facciata di un palazzo" to "arch",
        "paesaggio con il lago" to "land",
        "acqua mossa del mare" to "water",
        "laurea di mio figlio" to "party>port",
        "Ritratto di mia FIGLIA, in CONTROLUCE!" to "port",
    )

    @Test
    fun phrasesFindExpectedScenario() {
        val errors = mutableListOf<String>()
        for ((phrase, expected) in phrases) {
            val (best, alt) = expected.split(">").let { it[0] to it.getOrNull(1) }
            when (val r = matcher.match(phrase)) {
                is MatchResult.Found -> {
                    if (r.best != best) errors += "\"$phrase\": atteso $best, trovato ${r.best} ${matcher.rank(phrase).take(3)}"
                    else if (alt != null && alt !in r.alternatives) errors += "\"$phrase\": alternativa $alt mancante (${r.alternatives})"
                }
                is MatchResult.Unsure -> errors += "\"$phrase\": nessuna scheda sicura ${r.suggestions}"
            }
        }
        if (errors.isNotEmpty()) fail("${errors.size} frasi su ${phrases.size} non riconosciute:\n" + errors.joinToString("\n"))
    }

    @Test
    fun atLeastHundredPhrases() {
        assertTrue(phrases.size >= 100)
    }

    @Test
    fun everyScenarioHasKeywordsAndViceversa() {
        val ids = TestData.scenarios.map { it.id }.toSet()
        assertEquals(ids, TestData.keywords.scenarios.keys)
    }

    @Test
    fun unknownPhraseGivesSuggestions() {
        val r = matcher.match("xyz qwerty")
        assertTrue(r is MatchResult.Unsure)
        assertEquals(SceneMatcher.FALLBACK, (r as MatchResult.Unsure).suggestions)
    }

    @Test
    fun onlyContextIsUnsureButUseful() {
        val r = matcher.match("ho il treppiede")
        assertTrue(r is MatchResult.Unsure)
        assertTrue((r as MatchResult.Unsure).suggestions.contains("star"))
    }

    @Test
    fun alternativesAreAtMostTwo() {
        val r = matcher.match("ritratto di bambini che giocano a calcio al tramonto in spiaggia con il cane")
        assertTrue(r is MatchResult.Found)
        assertTrue((r as MatchResult.Found).alternatives.size <= 2)
    }

    @Test
    fun questionsFindTheRightSetting() {
        val sport = TestData.scenarios.first { it.id == "sport" }
        val star = TestData.scenarios.first { it.id == "star" }
        val land = TestData.scenarios.first { it.id == "land" }
        fun label(sc: it.r10schede.data.Scenario, q: String) = matcher.matchSetting(q, sc).let { if (it < 0) null else sc.settings[it].label }
        assertEquals("ISO", label(sport, "come imposto l'ISO?"))
        assertEquals("ISO", label(sport, "che sensibilità uso"))
        assertEquals("Tempo", label(sport, "che tempo di scatto metto"))
        assertEquals("AF", label(sport, "come metto a fuoco?"))
        assertEquals("Drive", label(sport, "come attivo la raffica"))
        assertEquals("Modo", label(sport, "su che modo metto la ghiera"))
        assertEquals("Fuoco", label(star, "come metto a fuoco le stelle"))
        assertEquals("Diaframma", label(star, "che apertura uso"))
        assertEquals("Misur.", label(land, "che misurazione uso"))
        assertEquals(null, label(land, "come imposto il flash"))
    }
}
