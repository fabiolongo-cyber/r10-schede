package it.r10schede.voice

import it.r10schede.data.TtsDictionary

/**
 * Trasforma i testi delle schede (markdown leggero, simboli, sigle) in testo
 * adatto alla sintesi vocale italiana.
 */
class SpeechNormalizer(dict: TtsDictionary) {

    private val terms: List<Pair<Regex, String>> = dict.terms.entries
        .filter { it.key != it.value }
        .sortedByDescending { it.key.length }
        .map { (k, v) -> Regex("(?<![\\p{L}\\p{N}])" + Regex.escape(k) + "(?![\\p{L}\\p{N}])") to v }

    private val symbols: List<Pair<String, String>> = dict.symbols.entries
        .sortedByDescending { it.key.length }
        .map { it.key to it.value }

    fun normalize(text: String?): String {
        if (text.isNullOrBlank()) return ""
        var t: String = text
        t = t.replace("**", "").replace("*", "")
        t = BRACKETS.replace(t, "")
        for ((re, v) in terms) t = re.replace(t, Regex.escapeReplacement(v))
        t = F_DEC.replace(t) { "f ${it.groupValues[1]} virgola ${it.groupValues[2]}" }
        t = F_INT.replace(t) { "f ${it.groupValues[1]}" }
        t = FRACTION.replace(t) { m ->
            val num = m.groupValues[1].toInt()
            val den = m.groupValues[2].toInt()
            val sec = m.groupValues[3].isNotEmpty()
            fraction(num, den) + if (sec) " di secondo" else ""
        }
        t = SECONDS.replace(t) { m -> val n = m.groupValues[1]; if (n == "1") "1 secondo" else "$n secondi" }
        t = MM.replace(t) { "${it.groupValues[1]} millimetri" }
        t = CM.replace(t) { "${it.groupValues[1]} centimetri" }
        t = METERS.replace(t) { "${it.groupValues[1]} metri" }
        t = DECIMAL.replace(t) { "${it.groupValues[1]} virgola ${it.groupValues[2]}" }
        for ((k, v) in symbols) t = t.replace(k, v)
        t = SPACES.replace(t, " ")
        t = SPACE_BEFORE_PUNCT.replace(t, "$1")
        t = DOUBLE_COMMA.replace(t, ",")
        return t.trim()
    }

    companion object {
        private val BRACKETS = Regex("\\s*\\[[^\\]]*]")
        private val F_DEC = Regex("f/(\\d+)[.,](\\d)")
        private val F_INT = Regex("f/(\\d+)")
        private val FRACTION = Regex("(?<![\\d/])(\\d{1,2})/(\\d{1,4})(?![\\d/])(\\s?s\\b)?")
        private val SECONDS = Regex("(?<![\\p{L}\\d.,])(\\d+(?:[.,]\\d+)?)\\s?s\\b")
        private val MM = Regex("(\\d)\\s?mm\\b")
        private val CM = Regex("(\\d)\\s?cm\\b")
        private val METERS = Regex("(\\d)\\s?m\\b")
        private val DECIMAL = Regex("(\\d+)[.,](\\d+)")
        private val SPACES = Regex("\\s+")
        private val SPACE_BEFORE_PUNCT = Regex("\\s+([,.;:!?])")
        private val DOUBLE_COMMA = Regex(",(\\s*,)+")

        private val UNITS = listOf(
            "zero", "uno", "due", "tre", "quattro", "cinque", "sei", "sette", "otto", "nove", "dieci",
            "undici", "dodici", "tredici", "quattordici", "quindici", "sedici", "diciassette", "diciotto", "diciannove",
        )
        private val TENS = listOf("", "", "venti", "trenta", "quaranta", "cinquanta", "sessanta", "settanta", "ottanta", "novanta")
        private val SMALL_ORDINALS = mapOf(
            2 to "mezzo", 3 to "terzo", 4 to "quarto", 5 to "quinto", 6 to "sesto",
            7 to "settimo", 8 to "ottavo", 9 to "nono", 10 to "decimo",
        )

        fun cardinal(n: Int): String = when {
            n < 20 -> UNITS[n]
            n < 100 -> {
                val t = TENS[n / 10]; val u = n % 10
                when (u) {
                    0 -> t
                    1, 8 -> t.dropLast(1) + UNITS[u]
                    else -> t + UNITS[u]
                }
            }
            n < 1000 -> {
                val h = n / 100; val r = n % 100
                (if (h == 1) "cento" else UNITS[h] + "cento") + (if (r == 0) "" else cardinal(r))
            }
            n < 1_000_000 -> {
                val th = n / 1000; val r = n % 1000
                (if (th == 1) "mille" else cardinal(th) + "mila") + (if (r == 0) "" else cardinal(r))
            }
            else -> n.toString()
        }

        fun ordinal(n: Int): String {
            SMALL_ORDINALS[n]?.let { return it }
            val c = cardinal(n)
            return when {
                c.endsWith("mila") -> c.dropLast(4) + "millesimo"
                c.endsWith("mille") -> c.dropLast(5) + "millesimo"
                c.endsWith("tre") || c.endsWith("sei") -> c + "esimo"
                else -> c.dropLast(1) + "esimo"
            }
        }

        fun fraction(num: Int, den: Int): String {
            if (den <= 1) return "$num"
            val ord = ordinal(den)
            return if (num == 1) "un $ord" else cardinal(num) + " " + ord.dropLast(1) + "i"
        }
    }
}
