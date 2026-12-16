package it.r10schede.data

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/** Punto di ripresa salvato dall'utente: posizione precisa e direzione dell'inquadratura (gradi dal nord), se registrata. */
@Serializable
data class SavedSpot(
    val id: Long,
    val name: String,
    val lat: Double,
    val lon: Double,
    val direction: Double? = null,
    val note: String = "",
    val createdAt: Long = 0,
)

@Serializable
private data class SpotFile(val spots: List<SavedSpot> = emptyList())

/** Le location salvate restano solo sul telefono, nel file spots.json dell'app. */
class SpotStore(context: Context) {
    private val file = File(context.filesDir, "spots.json")
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = false }

    fun load(): List<SavedSpot> = runCatching {
        if (!file.exists()) emptyList() else json.decodeFromString<SpotFile>(file.readText(Charsets.UTF_8)).spots
    }.getOrDefault(emptyList())

    fun save(spots: List<SavedSpot>) {
        val tmp = File(file.parentFile, "spots.json.tmp")
        tmp.writeText(json.encodeToString(SpotFile.serializer(), SpotFile(spots)), Charsets.UTF_8)
        if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
    }
}
