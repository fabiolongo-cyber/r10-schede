package it.r10schede.calc

import java.time.Instant
import java.time.LocalDate
import java.time.MonthDay
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pianeti visibili a occhio nudo: posizioni da elementi orbitali kepleriani approssimati
 * (E. M. Standish, JPL, validi 1800–2050; errore di qualche primo d'arco, più che sufficiente per fotografare).
 */
object Planets {
    enum class Planet(val label: String) { MERCURY("Mercurio"), VENUS("Venere"), MARS("Marte"), JUPITER("Giove"), SATURN("Saturno") }

    /** a, e, I, L, perielio, nodo (J2000) e variazioni per secolo. */
    private class Elements(val e0: DoubleArray, val rate: DoubleArray)

    private val EARTH = Elements(
        doubleArrayOf(1.00000261, 0.01671123, -0.00001531, 100.46457166, 102.93768193, 0.0),
        doubleArrayOf(0.00000562, -0.00004392, -0.01294668, 35999.37244981, 0.32327364, 0.0),
    )
    private val ELEMENTS = mapOf(
        Planet.MERCURY to Elements(
            doubleArrayOf(0.38709927, 0.20563593, 7.00497902, 252.25032350, 77.45779628, 48.33076593),
            doubleArrayOf(0.00000037, 0.00001906, -0.00594749, 149472.67411175, 0.16047689, -0.12534081),
        ),
        Planet.VENUS to Elements(
            doubleArrayOf(0.72333566, 0.00677672, 3.39467605, 181.97909950, 131.60246718, 76.67984255),
            doubleArrayOf(0.00000390, -0.00004107, -0.00078890, 58517.81538729, 0.00268329, -0.27769418),
        ),
        Planet.MARS to Elements(
            doubleArrayOf(1.52371034, 0.09339410, 1.84969142, -4.55343205, -23.94362959, 49.55953891),
            doubleArrayOf(0.00001847, 0.00007882, -0.00813131, 19140.30268499, 0.44441088, -0.29257343),
        ),
        Planet.JUPITER to Elements(
            doubleArrayOf(5.20288700, 0.04838624, 1.30439695, 34.39644051, 14.72847983, 100.47390909),
            doubleArrayOf(-0.00011607, -0.00013253, -0.00183714, 3034.74612775, 0.21252668, 0.20469106),
        ),
        Planet.SATURN to Elements(
            doubleArrayOf(9.53667594, 0.05386179, 2.48599187, 49.95424423, 92.59887831, 113.66242448),
            doubleArrayOf(-0.00125060, -0.00050991, 0.00193609, 1222.49362201, -0.41897216, -0.28867794),
        ),
    )
    private const val OBLIQUITY = 23.43928 * PI / 180

    private fun centuries(t: Instant) = (t.toEpochMilli() / 86_400_000.0 + 2440587.5 - 2451545.0) / 36525.0

    /** Posizione eliocentrica eclittica J2000 (UA). */
    private fun helio(el: Elements, t: Instant): DoubleArray {
        val tc = centuries(t)
        val v = DoubleArray(6) { el.e0[it] + el.rate[it] * tc }
        val a = v[0]
        val e = v[1]
        val inc = Math.toRadians(v[2])
        val l = v[3]
        val peri = v[4]
        val node = v[5]
        val w = Math.toRadians(peri - node)
        val om = Math.toRadians(node)
        val m = Math.toRadians(((l - peri) % 360 + 540) % 360 - 180)
        var ea = m + e * sin(m)
        repeat(8) { ea -= (ea - e * sin(ea) - m) / (1 - e * cos(ea)) }
        val xp = a * (cos(ea) - e)
        val yp = a * sqrt(1 - e * e) * sin(ea)
        return doubleArrayOf(
            (cos(w) * cos(om) - sin(w) * sin(om) * cos(inc)) * xp + (-sin(w) * cos(om) - cos(w) * sin(om) * cos(inc)) * yp,
            (cos(w) * sin(om) + sin(w) * cos(om) * cos(inc)) * xp + (-sin(w) * sin(om) + cos(w) * cos(om) * cos(inc)) * yp,
            (sin(w) * sin(inc)) * xp + (cos(w) * sin(inc)) * yp,
        )
    }

    data class State(
        /** radianti, equatoriale J2000 */
        val ra: Double,
        val dec: Double,
        /** distanza dalla Terra in UA */
        val distance: Double,
        /** angolo dal Sole visto dalla Terra, gradi */
        val elongation: Double,
        val magnitude: Double,
    )

    private fun eclToEq(v: DoubleArray) = doubleArrayOf(
        v[0],
        cos(OBLIQUITY) * v[1] - sin(OBLIQUITY) * v[2],
        sin(OBLIQUITY) * v[1] + cos(OBLIQUITY) * v[2],
    )

    private fun norm(v: DoubleArray) = sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2])

    /** Direzione del Sole vista dalla Terra (ra, dec in radianti), ricavata da questi stessi elementi. */
    fun sunFromEarth(t: Instant): DoubleArray {
        val e = helio(EARTH, t)
        val s = eclToEq(doubleArrayOf(-e[0], -e[1], -e[2]))
        return doubleArrayOf(atan2(s[1], s[0]), asin(s[2] / norm(s)))
    }

    fun state(planet: Planet, t: Instant): State {
        val earth = helio(EARTH, t)
        val p = helio(ELEMENTS.getValue(planet), t)
        val g = doubleArrayOf(p[0] - earth[0], p[1] - earth[1], p[2] - earth[2])
        val eq = eclToEq(g)
        val delta = norm(g)
        val r = norm(p)
        val rEarth = norm(earth)
        // elongazione: angolo tra Sole (-earth) e pianeta visti dalla Terra
        val cosElong = (-earth[0] * g[0] - earth[1] * g[1] - earth[2] * g[2]) / (rEarth * delta)
        val elong = Math.toDegrees(acos(cosElong.coerceIn(-1.0, 1.0)))
        val cosPhase = ((r * r + delta * delta - rEarth * rEarth) / (2 * r * delta)).coerceIn(-1.0, 1.0)
        val i = Math.toDegrees(acos(cosPhase))
        val base = 5 * log10(r * delta)
        val mag = when (planet) {
            Planet.MERCURY -> -0.42 + base + 0.0380 * i - 0.000273 * i * i + 0.000002 * i * i * i
            Planet.VENUS -> -4.40 + base + 0.0009 * i + 0.000239 * i * i - 0.00000065 * i * i * i
            Planet.MARS -> -1.52 + base + 0.016 * i
            Planet.JUPITER -> -9.40 + base + 0.005 * i
            Planet.SATURN -> -8.88 + base + 0.044 * i
        }
        return State(atan2(eq[1], eq[0]), asin(eq[2] / delta), delta, elong, mag)
    }

    fun position(planet: Planet, t: Instant, lat: Double, lon: Double): SunMoon.Position {
        val s = state(planet, t)
        return SunMoon.horizontal(s.ra, s.dec, t, lat, lon)
    }

    /** Visibilità di un pianeta nella notte che inizia la sera di [date]. */
    data class NightView(
        val planet: Planet,
        val magnitude: Double,
        val elongation: Double,
        /** finestra in cui è alto almeno 8° con il cielo scuro (sole sotto -6°) */
        val from: ZonedDateTime?,
        val to: ZonedDateTime?,
        val best: ZonedDateTime?,
        val bestAltitude: Double,
        val bestAzimuth: Double,
    ) {
        val visible get() = from != null
    }

    fun night(lat: Double, lon: Double, date: LocalDate, zone: ZoneId): List<NightView> {
        val night = NightSky.darkWindow(lat, lon, date, zone, sunBelow = -6.0)
        return Planet.entries.map { planet ->
            if (night == null) return@map NightView(planet, state(planet, date.atTime(22, 0).atZone(zone).toInstant()).magnitude, 0.0, null, null, null, 0.0, 0.0)
            var from: ZonedDateTime? = null
            var to: ZonedDateTime? = null
            var best: ZonedDateTime? = null
            var bestAlt = -90.0
            var bestAz = 0.0
            var t = night.first
            while (!t.isAfter(night.second)) {
                val p = position(planet, t.toInstant(), lat, lon)
                if (p.altitude >= 8) {
                    if (from == null) from = t
                    to = t
                }
                if (p.altitude > bestAlt) { bestAlt = p.altitude; bestAz = p.azimuth; best = t }
                t = t.plusMinutes(5)
            }
            val mid = night.first.plusSeconds(java.time.Duration.between(night.first, night.second).seconds / 2)
            val st = state(planet, mid.toInstant())
            val ok = from != null && st.elongation > 10
            NightView(
                planet, st.magnitude, st.elongation,
                if (ok) from else null, if (ok) to else null, if (ok) best else null,
                bestAlt, bestAz,
            )
        }
    }
}

/** Via Lattea, buio del cielo e sciami meteorici. */
object NightSky {
    /** Centro galattico (Sagittario), J2000. */
    private val CORE_RA = Math.toRadians(266.405)
    private val CORE_DEC = Math.toRadians(-28.936)

    /** Finestra della notte (dalla sera di [date] al mattino dopo) con il sole sotto [sunBelow] gradi. */
    fun darkWindow(lat: Double, lon: Double, date: LocalDate, zone: ZoneId, sunBelow: Double = -18.0): Pair<ZonedDateTime, ZonedDateTime>? {
        val noon = date.atTime(12, 0).atZone(zone)
        val x = SunMoon.crossings(noon, noon.plusDays(1), sunBelow) { SunMoon.sunPosition(it, lat, lon).altitude }
        val start = x.firstOrNull { !it.rising }?.time ?: run {
            // il sole è già sotto la soglia a mezzogiorno (notte polare) o non ci scende mai
            return if (SunMoon.sunPosition(noon.toInstant(), lat, lon).altitude < sunBelow) noon to noon.plusDays(1) else null
        }
        val end = x.firstOrNull { it.rising && it.time.isAfter(start) }?.time ?: noon.plusDays(1)
        return start to end
    }

    fun corePosition(t: Instant, lat: Double, lon: Double): SunMoon.Position = SunMoon.horizontal(CORE_RA, CORE_DEC, t, lat, lon)

    data class MilkyWayNight(
        val date: LocalDate,
        /** finestra con buio completo e nucleo almeno 3° sopra l'orizzonte */
        val from: ZonedDateTime?,
        val to: ZonedDateTime?,
        val best: ZonedDateTime?,
        val bestAltitude: Double,
        val bestAzimuth: Double,
        val moonFraction: Double,
        /** quota della finestra (0..1) con la luna sopra l'orizzonte */
        val moonUpShare: Double,
    ) {
        val visible get() = from != null
        val minutes get() = if (from != null && to != null) java.time.Duration.between(from, to).toMinutes() else 0L
        /** buona per fotografare: almeno un'ora con luna poco luminosa o sotto l'orizzonte */
        val good get() = minutes >= 60 && (moonFraction < 0.35 || moonUpShare < 0.3)
    }

    fun milkyWay(lat: Double, lon: Double, date: LocalDate, zone: ZoneId): MilkyWayNight {
        val dark = darkWindow(lat, lon, date, zone)
        val fraction = SunMoon.moonIllumination(date.atTime(23, 0).atZone(zone).toInstant()).fraction
        if (dark == null) return MilkyWayNight(date, null, null, null, 0.0, 0.0, fraction, 0.0)
        var from: ZonedDateTime? = null
        var to: ZonedDateTime? = null
        var best: ZonedDateTime? = null
        var bestAlt = -90.0
        var bestAz = 0.0
        var samples = 0
        var moonUp = 0
        var t = dark.first
        while (!t.isAfter(dark.second)) {
            val p = corePosition(t.toInstant(), lat, lon)
            if (p.altitude >= 3) {
                if (from == null) from = t
                to = t
                samples++
                if (SunMoon.moonPosition(t.toInstant(), lat, lon).altitude > 0) moonUp++
                if (p.altitude > bestAlt) { bestAlt = p.altitude; bestAz = p.azimuth; best = t }
            }
            t = t.plusMinutes(10)
        }
        return MilkyWayNight(date, from, to, best, bestAlt, bestAz, fraction, if (samples == 0) 0.0 else moonUp.toDouble() / samples)
    }

    /** Prossime notti buone per la Via Lattea entro [days] giorni. */
    fun nextGoodNights(lat: Double, lon: Double, from: LocalDate, zone: ZoneId, days: Int = 120, max: Int = 5): List<MilkyWayNight> =
        (0 until days).asSequence().map { milkyWay(lat, lon, from.plusDays(it.toLong()), zone) }.filter { it.good }.take(max).toList()

    data class Shower(
        val name: String,
        val peak: MonthDay,
        val zhr: Int,
        val radiantRa: Double,
        val radiantDec: Double,
        val note: String,
    )

    /** Principali sciami meteorici (date di picco medie, International Meteor Organization). */
    val SHOWERS = listOf(
        Shower("Quadrantidi", MonthDay.of(1, 3), 110, 230.0, 49.0, "Picco breve, di poche ore: fa freddo, vestiti bene"),
        Shower("Liridi", MonthDay.of(4, 22), 18, 271.0, 34.0, "Sciame modesto ma con meteore luminose"),
        Shower("Eta Aquaridi", MonthDay.of(5, 6), 50, 338.0, -1.0, "Dall'Italia il radiante è basso: meglio poco prima dell'alba"),
        Shower("Delta Aquaridi", MonthDay.of(7, 30), 25, 340.0, -16.0, "Meteore deboli, radiante basso verso sud"),
        Shower("Perseidi", MonthDay.of(8, 12), 100, 48.0, 58.0, "Le \"lacrime di San Lorenzo\": il classico dell'estate"),
        Shower("Draconidi", MonthDay.of(10, 8), 10, 262.0, 54.0, "Di solito scarse, a volte sorprendono: meglio la sera"),
        Shower("Orionidi", MonthDay.of(10, 21), 20, 95.0, 16.0, "Meteore veloci, dalla cometa di Halley"),
        Shower("Leonidi", MonthDay.of(11, 17), 15, 152.0, 22.0, "Meteore velocissime, dopo mezzanotte"),
        Shower("Geminidi", MonthDay.of(12, 14), 150, 112.0, 33.0, "Lo sciame più ricco dell'anno, visibile già dalla sera"),
        Shower("Ursidi", MonthDay.of(12, 22), 10, 217.0, 75.0, "Sciame debole vicino al solstizio d'inverno"),
    )

    data class ShowerNight(
        val shower: Shower,
        val date: LocalDate,
        val moonFraction: Double,
        /** ora in cui il radiante è più alto con il cielo buio */
        val bestTime: ZonedDateTime?,
        val radiantAltitude: Double,
    )

    /** Prossimi sciami a partire da [from], in ordine di data (un anno di calendario). */
    fun upcomingShowers(lat: Double, lon: Double, from: LocalDate, zone: ZoneId): List<ShowerNight> =
        SHOWERS.map { s ->
            var date = s.peak.atYear(from.year)
            if (date.isBefore(from.minusDays(1))) date = s.peak.atYear(from.year + 1)
            // la notte del picco: dalla sera prima al mattino del giorno di picco
            val nightStart = date.minusDays(1)
            val dark = darkWindow(lat, lon, nightStart, zone, sunBelow = -12.0)
            var best: ZonedDateTime? = null
            var bestAlt = -90.0
            if (dark != null) {
                var t = dark.first
                while (!t.isAfter(dark.second)) {
                    val p = SunMoon.horizontal(Math.toRadians(s.radiantRa), Math.toRadians(s.radiantDec), t.toInstant(), lat, lon)
                    if (p.altitude > bestAlt) { bestAlt = p.altitude; best = t }
                    t = t.plusMinutes(15)
                }
            }
            val moon = SunMoon.moonIllumination(date.atStartOfDay(zone).toInstant()).fraction
            ShowerNight(s, date, moon, best, bestAlt)
        }.sortedBy { it.date }

    /** Stelle cadenti all'ora che si vedono realmente: ZHR ridotto dall'altezza del radiante e dalla luna. */
    fun expectedRate(zhr: Int, radiantAltitude: Double, moonFraction: Double): Int {
        if (radiantAltitude <= 0) return 0
        val alt = sin(Math.toRadians(radiantAltitude))
        val moonFactor = 1 - 0.6 * moonFraction
        return (zhr * alt * moonFactor * 0.6).toInt().coerceAtLeast(1)
    }
}
