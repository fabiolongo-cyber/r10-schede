package it.r10schede.match

import it.r10schede.data.KeywordConfig
import it.r10schede.data.Scenario

data class Ranked(val id: String, val score: Double)

sealed interface MatchResult {
    /** Scheda trovata: la migliore più fino a 2 alternative. */
    data class Found(val best: String, val alternatives: List<String>) : MatchResult

    /** Nessuna corrispondenza sicura: proposte da cui scegliere. */
    data class Unsure(val suggestions: List<String>) : MatchResult
}

/**
 * Motore offline frase → scenario basato su parole chiave (assets/keywords.json).
 */
class SceneMatcher(private val config: KeywordConfig) {

    fun rank(phrase: String): List<Ranked> {
        val p = TextNorm.norm(phrase)
        val scores = HashMap<String, Double>()
        for ((id, keywords) in config.scenarios) {
            var s = 0.0
            for (raw in keywords) {
                // "parola!" = parola molto specifica: vale il doppio
                val strong = raw.endsWith("!")
                val k = if (strong) raw.dropLast(1) else raw
                if (TextNorm.has(p, k)) s += (1 + k.trim().split(' ').size) * (if (strong) 2 else 1)
            }
            scores[id] = s
        }
        for (rule in config.context) {
            if (rule.triggers.any { TextNorm.has(p, it) }) {
                for (id in rule.boost) {
                    val cur = scores[id] ?: continue
                    scores[id] = cur + if (cur > 0) 1.0 else 0.5
                }
            }
        }
        return scores.filterValues { it > 0 }
            .map { Ranked(it.key, it.value) }
            .sortedWith(compareByDescending<Ranked> { it.score }.thenBy { order(it.id) })
    }

    fun match(phrase: String): MatchResult {
        val r = rank(phrase)
        val top = r.firstOrNull()
        if (top == null || top.score < MIN_SCORE) {
            val suggestions = r.take(3).map { it.id }.ifEmpty { FALLBACK }
            return MatchResult.Unsure(suggestions)
        }
        val alts = r.drop(1).filter { it.score >= top.score * ALT_RATIO }.take(2).map { it.id }
        return MatchResult.Found(top.id, alts)
    }

    /** Indice della riga di [scenario] a cui si riferisce la domanda, oppure -1. */
    fun matchSetting(phrase: String, scenario: Scenario): Int {
        val p = TextNorm.norm(phrase)
        // 1) prima parola dell'etichetta detta esplicitamente, come parola intera (es. "ISO", "tempo")
        scenario.settings.forEachIndexed { i, s ->
            val first = TextNorm.norm(s.label).trim().split(' ').first()
            if (first.length >= 2 && TextNorm.has(p, "$first ")) return i
        }
        // 2) sinonimi (es. "sensibilità" → ISO): la chiave deve iniziare una parola dell'etichetta
        for (syn in config.settingSynonyms) {
            if (syn.words.any { TextNorm.has(p, it) }) {
                val idx = scenario.settings.indexOfFirst { TextNorm.has(TextNorm.norm(it.label), syn.key) }
                if (idx >= 0) return idx
            }
        }
        return -1
    }

    private val orderIndex: Map<String, Int> = config.scenarios.keys.withIndex().associate { it.value to it.index }
    private fun order(id: String) = orderIndex[id] ?: Int.MAX_VALUE

    companion object {
        const val MIN_SCORE = 1.5
        const val ALT_RATIO = 0.4
        val FALLBACK = listOf("base", "fix", "trav")
    }
}
