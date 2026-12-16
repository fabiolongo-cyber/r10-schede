package it.r10schede

import it.r10schede.data.KeywordConfig
import it.r10schede.data.ScenarioFile
import it.r10schede.data.TtsDictionary
import kotlinx.serialization.json.Json
import java.io.File

/** Legge gli stessi file JSON inclusi nell'APK. */
object TestData {
    private val json = Json { ignoreUnknownKeys = true }

    private fun asset(name: String): String {
        val candidates = listOf(File("src/main/assets/$name"), File("app/src/main/assets/$name"))
        return candidates.first { it.exists() }.readText(Charsets.UTF_8)
    }

    val scenarios by lazy { json.decodeFromString<ScenarioFile>(asset("scenarios.json")).scenarios }
    val keywords by lazy { json.decodeFromString<KeywordConfig>(asset("keywords.json")) }
    val tts by lazy { json.decodeFromString<TtsDictionary>(asset("tts_dictionary.json")) }
    val sceneLabels by lazy { json.decodeFromString<it.r10schede.match.SceneLabelConfig>(asset("scene_labels.json")) }
}
