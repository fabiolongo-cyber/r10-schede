package it.r10schede.calc

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Periodo migliore dell'anno per un punto di ripresa salvato, data la direzione in cui si inquadra:
 * sole che sorge o tramonta nell'inquadratura, luce dorata frontale, luna piena allineata, Via Lattea nella direzione giusta.
 */
object SpotPlanner {

    /** Giorni consecutivi in cui una condizione è vera; [best] = giorno migliore, con l'orario [bestTime]. */
    data class Period(val from: LocalDate, val to: LocalDate, val best: LocalDate, val bestTime: ZonedDateTime?, val score: Double)

    data class MoonEvent(val time: ZonedDateTime, val azimuth: Double, val fraction: Double, val rising: Boolean, val diff: Double)

    data class Plan(
        val direction: Double?,
        /** sole che sorge / tramonta dentro l'inquadratura (controluce, sole nella foto) */
        val sunriseInFrame: List<Period>,
        val sunsetInFrame: List<Period>,
        /** giorni in cui il sole sorge / tramonta esattamente nella direzione dell'inquadratura */
        val sunriseAligned: List<ZonedDateTime>,
        val sunsetAligned: List<ZonedDateTime>,
        /** sole basso alle spalle: luce dorata frontale sul soggetto */
        val frontMorning: List<Period>,
        val frontEvening: List<Period>,
        /** luna (quasi) piena che sorge o tramonta nell'inquadratura */
        val fullMoon: List<MoonEvent>,
        /** notti buone per la Via Lattea (nella direzione dell'inquadratura, se nota) */
        val milkyWay: List<Period>,
    )

    private class Run(val maximize: Boolean) {
        val out = ArrayList<Period>()
        private var from: LocalDate? = null
        private var last: LocalDate? = null
        private var best: LocalDate? = null
        private var bestTime: ZonedDateTime? = null
        private var bestScore = 0.0

        fun add(date: LocalDate, ok: Boolean, score: Double = 0.0, time: ZonedDateTime? = null) {
            if (!ok) { close(); return }
            if (from == null) { from = date; best = date; bestTime = time; bestScore = score }
            else if (if (maximize) score > bestScore else score < bestScore) { best = date; bestTime = time; bestScore = score }
            last = date
        }

        fun close() {
            val f = from ?: return
            out += Period(f, last!!, best!!, bestTime, bestScore)
            from = null; last = null; best = null; bestTime = null
        }
    }

    /**
     * Calcola i prossimi [days] giorni da [from]. [halfWidth] = metà del campo inquadrato in gradi
     * (25° ≈ 18 mm in orizzontale sulla R10, con un po' di margine).
     */
    fun plan(
        lat: Double,
        lon: Double,
        direction: Double?,
        from: LocalDate,
        zone: ZoneId,
        days: Int = 365,
        halfWidth: Double = 25.0,
    ): Plan {
        val rise = Run(maximize = false)
        val set = Run(maximize = false)
        val frontM = Run(maximize = false)
        val frontE = Run(maximize = false)
        val milky = Run(maximize = true)
        val riseAligned = ArrayList<ZonedDateTime>()
        val setAligned = ArrayList<ZonedDateTime>()
        val moons = ArrayList<MoonEvent>()
        var prevRise: Double? = null
        var prevSet: Double? = null

        for (i in 0 until days) {
            val date = from.plusDays(i.toLong())
            val info = SunMoon.day(lat, lon, date, zone)

            if (direction != null) {
                val sr = info.sunrise
                val ss = info.sunset
                if (sr != null) {
                    val d = SkyChart.azimuthDelta(direction, sr.azimuth)
                    rise.add(date, kotlin.math.abs(d) <= halfWidth, kotlin.math.abs(d), sr.time)
                    if (prevRise != null && (prevRise < 0) != (d < 0) && kotlin.math.abs(d) < 2) riseAligned += sr.time
                    prevRise = d
                    val back = PlaceLight.angleDiff(sr.azimuth, direction + 180)
                    frontM.add(date, back <= 40, back, sr.time)
                } else { rise.add(date, false); frontM.add(date, false); prevRise = null }
                if (ss != null) {
                    val d = SkyChart.azimuthDelta(direction, ss.azimuth)
                    set.add(date, kotlin.math.abs(d) <= halfWidth, kotlin.math.abs(d), ss.time)
                    if (prevSet != null && (prevSet < 0) != (d < 0) && kotlin.math.abs(d) < 2) setAligned += ss.time
                    prevSet = d
                    val back = PlaceLight.angleDiff(ss.azimuth, direction + 180)
                    frontE.add(date, back <= 40, back, ss.time)
                } else { set.add(date, false); frontE.add(date, false); prevSet = null }

                for ((ev, rising) in listOf(info.moonrise to true, info.moonset to false)) {
                    if (ev == null) continue
                    val fraction = SunMoon.moonIllumination(ev.time.toInstant()).fraction
                    val diff = PlaceLight.angleDiff(ev.azimuth, direction)
                    // la luna piena sorge al tramonto e tramonta all'alba: è nel cielo ancora chiaro, la luce ideale
                    if (fraction >= 0.85 && diff <= halfWidth) moons += MoonEvent(ev.time, ev.azimuth, fraction, rising, diff)
                }
            }

            // Via Lattea: almeno mezz'ora con buio completo, nucleo alto almeno 5° (e nella direzione giusta), luna bassa o sottile
            val ds = info.darkStart
            val de = info.darkEnd
            var minutes = 0
            var bestAlt = -90.0
            var bestTime: ZonedDateTime? = null
            if (ds != null && de != null) {
                var t: ZonedDateTime = ds
                while (!t.isAfter(de)) {
                    val core = NightSky.corePosition(t.toInstant(), lat, lon)
                    val dirOk = direction == null || PlaceLight.angleDiff(core.azimuth, direction) <= halfWidth + 10
                    if (core.altitude >= 5 && dirOk) {
                        val moonUp = SunMoon.moonPosition(t.toInstant(), lat, lon).altitude > 0
                        val moonOk = !moonUp || SunMoon.moonIllumination(t.toInstant()).fraction < 0.3
                        if (moonOk) {
                            minutes += 15
                            if (core.altitude > bestAlt) { bestAlt = core.altitude; bestTime = t }
                        }
                    }
                    t = t.plusMinutes(15)
                }
            }
            milky.add(date, minutes >= 30, minutes.toDouble(), bestTime)
        }
        listOf(rise, set, frontM, frontE, milky).forEach { it.close() }
        return Plan(
            direction,
            rise.out, set.out, riseAligned, setAligned,
            frontM.out, frontE.out,
            moons.sortedBy { it.time }.take(12),
            milky.out.take(12),
        )
    }
}
