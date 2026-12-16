package it.r10schede.data

import android.content.Context
import it.r10schede.calc.SatPasses
import it.r10schede.calc.Tle
import java.io.File

/** Orbite dei satelliti scaricate da CelesTrak e conservate sul telefono. La posizione non viene inviata. */
class SkyRepository(context: Context) {
    private val file = File(context.filesDir, "tle.txt")

    data class Orbits(val satellites: List<Tle>, val fetchedAt: Long)

    fun cached(): Orbits? = runCatching {
        if (!file.exists()) return null
        val text = file.readText()
        val at = text.lineSequence().first().removePrefix("#").trim().toLong()
        Orbits(Tle.parseAll(text.substringAfter('\n')), at)
    }.getOrNull()?.takeIf { it.satellites.isNotEmpty() }

    /** Scarica i satelliti più luminosi e le stazioni spaziali. Lancia un'eccezione senza rete. */
    fun download(): Orbits {
        val visual = Net.get("$BASE?GROUP=visual&FORMAT=tle")
        val stations = runCatching { Net.get("$BASE?GROUP=stations&FORMAT=tle") }.getOrDefault("")
        val list = Tle.parseAll(visual).toMutableList()
        // dalle stazioni prendo solo ISS e Tiangong (gli altri sono moduli e navette agganciati)
        for (t in Tle.parseAll(stations)) {
            if ((t.catalog == SatPasses.ISS || t.catalog == SatPasses.TIANGONG) && list.none { it.catalog == t.catalog }) list += t
        }
        require(list.isNotEmpty()) { "Nessun dato ricevuto" }
        val now = System.currentTimeMillis()
        val body = buildString {
            append("# ").append(now).append('\n')
            append(visual.trim()).append('\n')
            for (t in list) if (t.catalog == SatPasses.ISS || t.catalog == SatPasses.TIANGONG) {
                // le stazioni aggiunte dal secondo elenco vanno salvate in forma TLE: le riprendo dal testo originale
                val block = findBlock(stations, t.catalog)
                if (block != null && !visual.contains(block.lines()[1])) append(block).append('\n')
            }
        }
        file.writeText(body)
        return Orbits(list, now)
    }

    private fun findBlock(text: String, catalog: Int): String? {
        val lines = text.lines().map { it.trimEnd() }.filter { it.isNotBlank() }
        for (i in 0 until lines.size - 2) {
            if (lines[i + 1].startsWith("1 ") && lines[i + 1].substring(2, 7).trim().toIntOrNull() == catalog) {
                return lines[i] + "\n" + lines[i + 1] + "\n" + lines[i + 2]
            }
        }
        return null
    }

    companion object {
        const val BASE = "https://celestrak.org/NORAD/elements/gp.php"
        /** Dopo un giorno le orbite si riscaricano (se c'è rete). */
        const val MAX_AGE_MS = 24L * 3600 * 1000
    }
}
