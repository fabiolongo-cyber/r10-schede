package it.r10schede.match

import java.text.Normalizer

object TextNorm {
    private val accents = Regex("\\p{Mn}+")
    private val notAllowed = Regex("[^a-z0-9/\\-\\s]")
    private val spaces = Regex("\\s+")

    /**
     * Minuscole, senza accenti né punteggiatura, spazi singoli,
     * con uno spazio all'inizio e alla fine per confrontare inizi di parola.
     */
    fun norm(s: String): String {
        val lower = s.lowercase().replace('’', ' ').replace('\'', ' ')
        val noAccents = accents.replace(Normalizer.normalize(lower, Normalizer.Form.NFD), "")
        val clean = spaces.replace(notAllowed.replace(noAccents, " "), " ").trim()
        return " $clean "
    }

    /** true se [k] compare all'inizio di una parola nella frase normalizzata [p]. */
    fun has(p: String, k: String): Boolean = p.contains(" $k")
}
