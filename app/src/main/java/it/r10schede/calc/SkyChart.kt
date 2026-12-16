package it.r10schede.calc

import java.time.Instant
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Stelle luminose, costellazioni e oggetti del cielo profondo (coordinate J2000). */
object StarCatalog {
    /** [ra] e [dec] in radianti; [key] = designazione di Bayer, es. "Alp UMi" (vuota se non c'è). */
    data class Star(val ra: Double, val dec: Double, val mag: Double, val key: String)

    data class Constellation(val code: String, val name: String, val lines: List<List<String>>)

    data class DeepSky(val name: String, val ra: Double, val dec: Double, val mag: Double)

    /** Legge assets/stars.txt: "ra dec mag chiave" separati da tabulazione, ra e dec in gradi. */
    fun parse(text: String): List<Star> = text.lineSequence()
        .filter { it.isNotBlank() && !it.startsWith("#") }
        .mapNotNull { line ->
            val p = line.split('\t')
            if (p.size < 3) return@mapNotNull null
            val ra = p[0].toDoubleOrNull() ?: return@mapNotNull null
            val dec = p[1].toDoubleOrNull() ?: return@mapNotNull null
            val mag = p[2].toDoubleOrNull() ?: return@mapNotNull null
            Star(Math.toRadians(ra), Math.toRadians(dec), mag, p.getOrNull(3)?.trim().orEmpty())
        }.toList()

    /** Nomi italiani delle stelle più note. */
    val NAMES = mapOf(
        "Alp CMa" to "Sirio", "Alp Boo" to "Arturo", "Alp Lyr" to "Vega", "Alp Aur" to "Capella",
        "Bet Ori" to "Rigel", "Alp CMi" to "Procione", "Alp Ori" to "Betelgeuse", "Alp Aql" to "Altair",
        "Alp Tau" to "Aldebaran", "Alp Sco" to "Antares", "Alp Vir" to "Spica", "Bet Gem" to "Polluce",
        "Alp PsA" to "Fomalhaut", "Alp Cyg" to "Deneb", "Alp Leo" to "Regolo", "Alp Gem" to "Castore",
        "Alp UMi" to "Stella Polare", "Alp UMa" to "Dubhe", "Zet UMa" to "Mizar", "Eta UMa" to "Alkaid",
        "Gam Ori" to "Bellatrix", "Eps Ori" to "Alnilam", "Alp Per" to "Mirfak", "Bet Per" to "Algol",
        "Alp And" to "Alpheratz", "Alp Oph" to "Rasalhague", "Bet Leo" to "Denebola", "Bet1 Cyg" to "Albireo",
        "Lam Sco" to "Shaula", "Alp Hya" to "Alphard", "Bet Tau" to "Elnath", "Alp Ari" to "Hamal",
        "Alp CrB" to "Gemma", "Alp Cas" to "Schedar", "Alp Peg" to "Markab",
    )

    /**
     * Figure delle costellazioni principali visibili dall'Italia. Ogni linea è una spezzata di stelle:
     * la sola lettera greca indica una stella della costellazione stessa, altrimenti la chiave completa.
     */
    val CONSTELLATIONS = listOf(
        Constellation("UMa", "Orsa Maggiore", listOf(listOf("Alp", "Bet", "Gam", "Del", "Alp"), listOf("Del", "Eps", "Zet", "Eta"))),
        Constellation("UMi", "Orsa Minore", listOf(listOf("Alp", "Del", "Eps", "Zet", "Bet", "Gam", "Eta", "Zet"))),
        Constellation("Cas", "Cassiopea", listOf(listOf("Eps", "Del", "Gam", "Alp", "Bet"))),
        Constellation("Cep", "Cefeo", listOf(listOf("Alp", "Bet", "Gam", "Iot", "Zet", "Alp"))),
        Constellation("Dra", "Drago", listOf(listOf("Bet", "Gam", "Xi", "Bet"), listOf("Xi", "Del", "Zet", "Eta", "The", "Iot", "Alp", "Kap", "Lam"))),
        Constellation("Ori", "Orione", listOf(
            listOf("Alp", "Lam", "Gam"), listOf("Alp", "Zet", "Eps", "Del", "Gam"), listOf("Zet", "Kap"), listOf("Del", "Bet"),
        )),
        Constellation("Tau", "Toro", listOf(listOf("Bet", "Eps", "Del1", "Gam", "Alp", "Zet"))),
        Constellation("Gem", "Gemelli", listOf(listOf("Alp", "Bet"), listOf("Alp", "Tau", "Eps", "Mu", "Eta"), listOf("Bet", "Del", "Zet", "Gam"))),
        Constellation("Aur", "Auriga", listOf(listOf("Alp", "Bet", "The", "Bet Tau", "Iot", "Alp"))),
        Constellation("CMa", "Cane Maggiore", listOf(listOf("Bet", "Alp", "Del", "Eps"), listOf("Del", "Eta"))),
        Constellation("CMi", "Cane Minore", listOf(listOf("Alp", "Bet"))),
        Constellation("Leo", "Leone", listOf(listOf("Eps", "Mu", "Zet", "Gam1", "Eta", "Alp"), listOf("Alp", "The", "Bet", "Del", "Gam1"))),
        Constellation("Vir", "Vergine", listOf(listOf("Alp", "Gam", "Eta", "Bet"), listOf("Gam", "Del", "Eps"), listOf("Alp", "Zet", "Del"))),
        Constellation("Boo", "Boote", listOf(listOf("Alp", "Eps", "Del", "Bet", "Gam", "Rho", "Alp"), listOf("Alp", "Eta"))),
        Constellation("CrB", "Corona Boreale", listOf(listOf("The", "Bet", "Alp", "Gam", "Del", "Eps"))),
        Constellation("Her", "Ercole", listOf(listOf("Eps", "Zet", "Eta", "Pi", "Eps"), listOf("Zet", "Bet"), listOf("Eps", "Del"))),
        Constellation("Lyr", "Lira", listOf(listOf("Alp", "Zet1", "Bet", "Gam", "Del2", "Zet1"))),
        Constellation("Cyg", "Cigno", listOf(listOf("Alp", "Gam", "Eta", "Bet1"), listOf("Del", "Gam", "Eps"))),
        Constellation("Aql", "Aquila", listOf(listOf("Gam", "Alp", "Bet"), listOf("Alp", "Del", "Lam"), listOf("Del", "The"), listOf("Del", "Zet"))),
        Constellation("Oph", "Ofiuco", listOf(listOf("Alp", "Kap", "Del", "Eps"), listOf("Alp", "Bet", "Eta"), listOf("Eta", "Zet", "Del"))),
        Constellation("Sco", "Scorpione", listOf(
            listOf("Bet1", "Del", "Pi"), listOf("Del", "Sig", "Alp", "Tau", "Eps", "Mu1", "Zet2", "Eta", "The", "Iot1", "Kap", "Lam"),
        )),
        Constellation("Sgr", "Sagittario", listOf(
            listOf("Gam2", "Del", "Eps", "Gam2"), listOf("Del", "Lam", "Phi", "Del"), listOf("Phi", "Sig", "Tau", "Zet", "Phi"), listOf("Zet", "Eps"),
        )),
        Constellation("Lib", "Bilancia", listOf(listOf("Bet", "Alp2", "Sig"), listOf("Bet", "Gam"))),
        Constellation("Crv", "Corvo", listOf(listOf("Gam", "Del", "Bet", "Eps", "Gam"))),
        Constellation("Peg", "Pegaso", listOf(listOf("Alp", "Bet", "Alp And", "Gam", "Alp"), listOf("Alp", "Zet", "The", "Eps"), listOf("Bet", "Eta"))),
        Constellation("And", "Andromeda", listOf(listOf("Alp", "Del", "Bet", "Gam1"))),
        Constellation("Per", "Perseo", listOf(listOf("Gam", "Alp", "Del", "Eps", "Xi", "Zet"), listOf("Alp", "Bet", "Rho"))),
    )

    val DEEP_SKY = listOf(
        DeepSky("Pleiadi", Math.toRadians(56.75), Math.toRadians(24.12), 1.6),
        DeepSky("Galassia di Andromeda", Math.toRadians(10.68), Math.toRadians(41.27), 3.4),
        DeepSky("Nebulosa di Orione", Math.toRadians(83.82), Math.toRadians(-5.39), 4.0),
    )

    /** Linee delle costellazioni come coppie di indici in [stars]; i segmenti con stelle mancanti sono saltati. */
    fun segments(stars: List<Star>): List<Pair<Int, Int>> {
        val index = HashMap<String, Int>()
        stars.forEachIndexed { i, s -> if (s.key.isNotEmpty() && index[s.key] == null) index[s.key] = i }
        val out = ArrayList<Pair<Int, Int>>()
        for (c in CONSTELLATIONS) for (line in c.lines) {
            val ids = line.map { index[if (' ' in it) it else "$it ${c.code}"] }
            for (k in 0 until ids.size - 1) {
                val a = ids[k]; val b = ids[k + 1]
                if (a != null && b != null) out += a to b
            }
        }
        return out
    }

    /** Stelle di ogni costellazione (indici in [stars]), per posizionarne il nome. */
    fun members(stars: List<Star>): List<Pair<Constellation, List<Int>>> {
        val index = HashMap<String, Int>()
        stars.forEachIndexed { i, s -> if (s.key.isNotEmpty() && index[s.key] == null) index[s.key] = i }
        return CONSTELLATIONS.map { c ->
            c to c.lines.flatten().filter { ' ' !in it }.distinct().mapNotNull { index["$it ${c.code}"] }
        }
    }
}

/** Geometria del cielo per il mirino e la mappa. */
object SkyChart {
    private val NGP_RA = Math.toRadians(192.85948)
    private val NGP_DEC = Math.toRadians(27.12825)
    private val NCP_L = Math.toRadians(122.93192)

    /** Coordinate galattiche (gradi) → equatoriali J2000 (radianti). */
    fun galacticToEquatorial(l: Double, b: Double): DoubleArray {
        val lr = Math.toRadians(l)
        val br = Math.toRadians(b)
        val sinDec = sin(NGP_DEC) * sin(br) + cos(NGP_DEC) * cos(br) * cos(NCP_L - lr)
        val dec = asin(sinDec)
        val y = cos(br) * sin(NCP_L - lr)
        val x = cos(NGP_DEC) * sin(br) - sin(NGP_DEC) * cos(br) * cos(NCP_L - lr)
        val ra = (NGP_RA + atan2(y, x) + 4 * PI) % (2 * PI)
        return doubleArrayOf(ra, dec)
    }

    /** Punti del piano della Via Lattea (latitudine galattica 0) ogni [step] gradi. */
    fun galacticPlane(step: Int = 4): List<DoubleArray> = (0..360 step step).map { galacticToEquatorial(it.toDouble(), 0.0) }

    /** Vettore (est, nord, alto) della direzione con azimut e altezza in gradi. */
    fun vector(azimuth: Double, altitude: Double): DoubleArray {
        val a = Math.toRadians(azimuth)
        val h = Math.toRadians(altitude)
        return doubleArrayOf(sin(a) * cos(h), cos(a) * cos(h), sin(h))
    }

    /** Azimut e altezza (gradi) di un vettore (est, nord, alto). */
    fun direction(v: DoubleArray): SunMoon.Position {
        val n = sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2])
        val az = (Math.toDegrees(atan2(v[0], v[1])) + 360) % 360
        return SunMoon.Position(az, Math.toDegrees(asin((v[2] / n).coerceIn(-1.0, 1.0))))
    }

    /** Distanza angolare (gradi) tra due direzioni. */
    fun separation(az1: Double, alt1: Double, az2: Double, alt2: Double): Double {
        val a = vector(az1, alt1)
        val b = vector(az2, alt2)
        val dot = (a[0] * b[0] + a[1] * b[1] + a[2] * b[2]).coerceIn(-1.0, 1.0)
        return Math.toDegrees(kotlin.math.acos(dot))
    }

    /** Differenza di azimut b − a in −180..180 (positiva = a destra). */
    fun azimuthDelta(a: Double, b: Double): Double = ((b - a) % 360 + 540) % 360 - 180

    /**
     * Orientamento del telefono dalla matrice di rotazione di Android (dispositivo → mondo, righe x/y/z = est/nord/alto),
     * con il nord geografico ottenuto ruotando di [northOffset] gradi (declinazione magnetica + correzione utente).
     */
    class Pose(private val r: FloatArray, private val northOffset: Double) {
        private val c = cos(Math.toRadians(northOffset))
        private val s = sin(Math.toRadians(northOffset))

        /** Mondo geografico → mondo magnetico: ruota l'azimut di −northOffset. */
        private fun toMagnetic(v: DoubleArray) = doubleArrayOf(c * v[0] - s * v[1], s * v[0] + c * v[1], v[2])
        private fun toGeographic(v: DoubleArray) = doubleArrayOf(c * v[0] + s * v[1], -s * v[0] + c * v[1], v[2])

        /** Vettore mondo → coordinate del telefono (x a destra, y in alto, z verso l'utente). */
        fun toDevice(world: DoubleArray): DoubleArray {
            val m = toMagnetic(world)
            return doubleArrayOf(
                r[0] * m[0] + r[3] * m[1] + r[6] * m[2],
                r[1] * m[0] + r[4] * m[1] + r[7] * m[2],
                r[2] * m[0] + r[5] * m[1] + r[8] * m[2],
            )
        }

        private fun deviceAxis(x: Double, y: Double, z: Double): DoubleArray = toGeographic(
            doubleArrayOf(
                r[0] * x + r[1] * y + r[2] * z,
                r[3] * x + r[4] * y + r[5] * z,
                r[6] * x + r[7] * y + r[8] * z,
            ),
        )

        /** Dove guarda la fotocamera posteriore (asse −z del telefono). */
        fun camera(): SunMoon.Position = direction(deviceAxis(0.0, 0.0, -1.0))

        /** Direzione della parte alta del telefono, per orientare la mappa: quella della fotocamera se il telefono è in verticale. */
        fun heading(): Double {
            val flat = abs(r[8]) > 0.7f
            return if (flat) direction(deviceAxis(0.0, 1.0, 0.0)).azimuth else camera().azimuth
        }
    }

    /** Punto sullo schermo del mirino; [front] false se la direzione è alle spalle della fotocamera. */
    data class ScreenPoint(val x: Float, val y: Float, val front: Boolean)

    /** Proiezione prospettica sul mirino: [focalPx] = lunghezza focale in pixel, centro in ([cx], [cy]). */
    fun project(device: DoubleArray, focalPx: Double, cx: Double, cy: Double): ScreenPoint {
        val depth = -device[2]
        if (depth <= 1e-6) return ScreenPoint(Float.NaN, Float.NaN, false)
        return ScreenPoint((cx + focalPx * device[0] / depth).toFloat(), (cy - focalPx * device[1] / depth).toFloat(), true)
    }

    /**
     * Mappa a cupola, vista dall'alto come una cartina: zenit al centro, orizzonte sul bordo,
     * [up] = azimut mostrato in alto. Restituisce null sotto l'orizzonte (oltre [minAltitude]).
     */
    fun dome(azimuth: Double, altitude: Double, up: Double, cx: Double, cy: Double, radius: Double, minAltitude: Double = 0.0): Pair<Float, Float>? {
        if (altitude < minAltitude) return null
        val r = radius * (90 - altitude) / 90
        val a = Math.toRadians(azimuth - up)
        return (cx + r * sin(a)).toFloat() to (cy - r * cos(a)).toFloat()
    }

    /** Lunghezza focale in pixel dell'anteprima a tutto schermo, dai dati del sensore della fotocamera. */
    fun previewFocalPx(viewW: Double, viewH: Double, focalMm: Double, sensorLongMm: Double, sensorShortMm: Double): Double =
        maxOf(viewH / sensorLongMm, viewW / sensorShortMm) * focalMm

    /** Mezza ampiezza (pixel) dell'inquadratura di una focale sulla R10 (APS-C 22,3 × 14,9 mm), orizzontale e verticale. */
    fun r10Frame(focalMm: Double, focalPx: Double): Pair<Double, Double> =
        focalPx * 22.3 / 2 / focalMm to focalPx * 14.9 / 2 / focalMm

    /** Campo inquadrato dalla R10 in gradi (orizzontale, verticale). */
    fun r10FieldOfView(focalMm: Double): Pair<Double, Double> =
        Math.toDegrees(2 * kotlin.math.atan(22.3 / 2 / focalMm)) to Math.toDegrees(2 * kotlin.math.atan(14.9 / 2 / focalMm))

    data class PathPoint(val time: java.time.ZonedDateTime, val azimuth: Double, val altitude: Double)

    /** Percorso nel cielo di un astro durante la giornata [date], un punto ogni [stepMin] minuti (dalle 0 alle 24). */
    fun dayPath(date: java.time.LocalDate, zone: java.time.ZoneId, stepMin: Long = 10, position: (Instant) -> SunMoon.Position): List<PathPoint> {
        val start = date.atStartOfDay(zone)
        val end = start.plusDays(1)
        val out = ArrayList<PathPoint>()
        var t = start
        while (!t.isAfter(end)) {
            val p = position(t.toInstant())
            out += PathPoint(t, p.azimuth, p.altitude)
            t = t.plusMinutes(stepMin)
        }
        return out
    }

    /** Posizioni orizzontali di tutte le stelle all'istante [t]. */
    fun starPositions(stars: List<StarCatalog.Star>, t: Instant, lat: Double, lon: Double): Array<SunMoon.Position> =
        Array(stars.size) { SunMoon.horizontal(stars[it].ra, stars[it].dec, t, lat, lon) }
}
