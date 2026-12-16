package it.r10schede.data

import android.content.Context
import kotlinx.serialization.json.Json

data class AppData(
    val meta: Meta,
    val scenarios: List<Scenario>,
    val keywords: KeywordConfig,
    val ttsDictionary: TtsDictionary,
    val sceneLabels: it.r10schede.match.SceneLabelConfig = it.r10schede.match.SceneLabelConfig(),
) {
    private val byId = scenarios.associateBy { it.id }
    fun scenario(id: String): Scenario? = byId[id]
}

/** Legge i dati inclusi nell'APK (cartella assets). */
class Repository(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }

    private fun asset(name: String): String =
        context.assets.open(name).bufferedReader(Charsets.UTF_8).use { it.readText() }

    fun load(): AppData {
        val file = json.decodeFromString<ScenarioFile>(asset("scenarios.json"))
        return AppData(
            meta = file.meta,
            scenarios = file.scenarios.sortedBy { it.order },
            keywords = json.decodeFromString<KeywordConfig>(asset("keywords.json")),
            ttsDictionary = json.decodeFromString<TtsDictionary>(asset("tts_dictionary.json")),
            sceneLabels = json.decodeFromString<it.r10schede.match.SceneLabelConfig>(asset("scene_labels.json")),
        )
    }
}
