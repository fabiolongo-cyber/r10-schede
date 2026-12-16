package it.r10schede.data

import kotlinx.serialization.Serializable

@Serializable
data class ScenarioFile(
    val meta: Meta,
    val scenarios: List<Scenario>,
)

@Serializable
data class Meta(
    val title: String = "",
    val language: String = "it",
    val camera: String = "",
    val lens: String = "",
    val source: String = "",
    val notes: String = "",
    val categories: Map<String, String> = emptyMap(),
)

@Serializable
data class Scenario(
    val order: Int,
    val id: String,
    val title: String,
    val category: String,
    val settings: List<Setting>,
    val tip: String = "",
    val photo: Photo,
)

@Serializable
data class Setting(
    val label: String,
    val value: String,
    val howto: String? = null,
)

@Serializable
data class Photo(
    val file: String,
    val scene: String = "",
    val title: String = "",
    val author: String = "",
    val license: String = "",
    val url: String = "",
)

/** Configurazione del motore di ricerca (assets/keywords.json). */
@Serializable
data class KeywordConfig(
    val scenarios: Map<String, List<String>>,
    val context: List<ContextRule> = emptyList(),
    val settingSynonyms: List<SettingSynonym> = emptyList(),
)

@Serializable
data class ContextRule(val triggers: List<String>, val boost: List<String>)

@Serializable
data class SettingSynonym(val words: List<String>, val key: String)

/** Dizionario di pronuncia (assets/tts_dictionary.json). */
@Serializable
data class TtsDictionary(
    val terms: Map<String, String> = emptyMap(),
    val symbols: Map<String, String> = emptyMap(),
)

enum class Category(val key: String, val label: String) {
    DAY("day", "Giorno"),
    ACTION("action", "Azione"),
    LOWLIGHT("lowlight", "Poca luce"),
    OTHER("other", "Altro");

    companion object {
        fun of(key: String): Category = entries.firstOrNull { it.key == key } ?: OTHER
    }
}
