package it.r10schede.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Tipo di luogo fotografico, con l'etichetta italiana e la scheda consigliata. */
enum class PlaceKind(val label: String, val scenario: String, val night: Boolean) {
    VIEWPOINT("Punto panoramico", "land", true),
    PEAK("Cima", "hike", true),
    WATERFALL("Cascata", "water", false),
    LIGHTHOUSE("Faro", "arch", true),
    CASTLE("Castello", "arch", true),
    RUINS("Rovine", "arch", true),
    MONUMENT("Monumento", "arch", true),
    TOWER("Torre panoramica", "land", true),
    CHURCH("Chiesa storica", "arch", true),
    LAKE("Lago", "land", true),
    BEACH("Spiaggia", "snow", true),
    ARCH("Arco naturale", "land", true),
    ATTRACTION("Attrazione", "trav", true),
}

data class PhotoPlace(
    val id: Long,
    val name: String,
    val kind: PlaceKind,
    val lat: Double,
    val lon: Double,
    /** direzione della vista (gradi) se indicata su OpenStreetMap, per i punti panoramici */
    val viewDirection: Double?,
)

/** Ricerca di luoghi fotografici su OpenStreetMap (servizio Overpass). */
object Places {
    const val ENDPOINT = "https://overpass-api.de/api/interpreter"

    /** Arrotonda la posizione a 2 decimali (circa 1 km) prima di inviarla. */
    fun round(v: Double): Double = (v * 100).roundToInt() / 100.0

    fun query(lat: Double, lon: Double, radiusM: Int): String {
        val a = "(around:$radiusM,${round(lat)},${round(lon)})"
        return """
            [out:json][timeout:25];
            (
              nwr["tourism"="viewpoint"]$a;
              node["natural"="peak"]["name"]$a;
              nwr["waterway"="waterfall"]$a;
              nwr["man_made"="lighthouse"]$a;
              nwr["historic"="castle"]["name"]$a;
              nwr["historic"="ruins"]["name"]$a;
              nwr["historic"="monument"]["name"]$a;
              nwr["man_made"="tower"]["tower:type"="observation"]$a;
              nwr["amenity"="place_of_worship"]["historic"]["name"]$a;
              nwr["building"="cathedral"]["name"]$a;
              nwr["natural"="water"]["water"="lake"]["name"]$a;
              nwr["natural"="beach"]["name"]$a;
              nwr["natural"="arch"]$a;
              nwr["tourism"="attraction"]["name"]$a;
            );
            out center tags 150;
        """.trimIndent()
    }

    private val json = Json { ignoreUnknownKeys = true }

    fun kindOf(tags: Map<String, String>): PlaceKind? = when {
        tags["tourism"] == "viewpoint" -> PlaceKind.VIEWPOINT
        tags["natural"] == "peak" -> PlaceKind.PEAK
        tags["waterway"] == "waterfall" -> PlaceKind.WATERFALL
        tags["man_made"] == "lighthouse" -> PlaceKind.LIGHTHOUSE
        tags["historic"] == "castle" -> PlaceKind.CASTLE
        tags["historic"] == "ruins" -> PlaceKind.RUINS
        tags["historic"] == "monument" -> PlaceKind.MONUMENT
        tags["man_made"] == "tower" -> PlaceKind.TOWER
        tags["amenity"] == "place_of_worship" || tags["building"] == "cathedral" -> PlaceKind.CHURCH
        tags["water"] == "lake" -> PlaceKind.LAKE
        tags["natural"] == "beach" -> PlaceKind.BEACH
        tags["natural"] == "arch" -> PlaceKind.ARCH
        tags["tourism"] == "attraction" -> PlaceKind.ATTRACTION
        else -> null
    }

    /** Legge la risposta JSON di Overpass. */
    fun parse(body: String): List<PhotoPlace> {
        val root = json.parseToJsonElement(body).jsonObject
        val elements = root["elements"]?.jsonArray ?: return emptyList()
        return elements.mapNotNull { e ->
            val o = e.jsonObject
            val tags = (o["tags"] as? JsonObject)?.mapValues { it.value.jsonPrimitive.contentOrNull.orEmpty() } ?: emptyMap()
            val kind = kindOf(tags) ?: return@mapNotNull null
            val center = o["center"]?.jsonObject
            val lat = (o["lat"] ?: center?.get("lat"))?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            val lon = (o["lon"] ?: center?.get("lon"))?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            val name = tags["name:it"] ?: tags["name"] ?: kind.label
            PhotoPlace(
                id = o["id"]?.jsonPrimitive?.longOrNull ?: 0L,
                name = name,
                kind = kind,
                lat = lat,
                lon = lon,
                viewDirection = parseDirection(tags["direction"]),
            )
        }.distinctBy { it.name.lowercase() + it.kind }
    }

    /** "270", "W", "NE", "90-180" → gradi (per gli intervalli, la direzione centrale). */
    fun parseDirection(raw: String?): Double? {
        val s = raw?.trim()?.uppercase() ?: return null
        s.toDoubleOrNull()?.let { return (it % 360 + 360) % 360 }
        val range = Regex("^(\\d+(?:\\.\\d+)?)-(\\d+(?:\\.\\d+)?)$").find(s)
        if (range != null) {
            val a = range.groupValues[1].toDouble()
            var b = range.groupValues[2].toDouble()
            if (b < a) b += 360
            return ((a + b) / 2) % 360
        }
        val winds = listOf("N", "NNE", "NE", "ENE", "E", "ESE", "SE", "SSE", "S", "SSW", "SW", "WSW", "W", "WNW", "NW", "NNW")
        val i = winds.indexOf(s)
        return if (i >= 0) i * 22.5 else null
    }

    /** Distanza in km (formula dell'emisenoverso). */
    fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val p1 = Math.toRadians(lat1)
        val p2 = Math.toRadians(lat2)
        val dp = p2 - p1
        val dl = Math.toRadians(lon2 - lon1)
        val a = sin(dp / 2) * sin(dp / 2) + cos(p1) * cos(p2) * sin(dl / 2) * sin(dl / 2)
        return 2 * 6371.0 * asin(sqrt(a))
    }

    /** Direzione iniziale (gradi da nord) per andare dal punto 1 al punto 2. */
    fun bearing(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val p1 = Math.toRadians(lat1)
        val p2 = Math.toRadians(lat2)
        val dl = Math.toRadians(lon2 - lon1)
        val y = sin(dl) * cos(p2)
        val x = cos(p1) * sin(p2) - sin(p1) * cos(p2) * cos(dl)
        return (Math.toDegrees(atan2(y, x)) + 360) % 360
    }
}
