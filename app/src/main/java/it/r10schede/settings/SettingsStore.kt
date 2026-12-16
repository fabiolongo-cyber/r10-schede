package it.r10schede.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ReadMode(val label: String, val description: String) {
    HOWTO("Valori + come si imposta", "Legge ogni valore e i passaggi su tasti e ghiere"),
    TIP("Valori + consiglio", "Legge i valori e il consiglio finale"),
    GUIDE("Passo-passo guidato", "Un'impostazione alla volta: \"avanti\", \"ripeti\", \"indietro\""),
}

enum class ThemeMode(val label: String) { SYSTEM("Sistema"), LIGHT("Chiaro"), DARK("Scuro") }

data class AppSettings(
    val readMode: ReadMode = ReadMode.HOWTO,
    val rate: Float = 1.0f,
    val pitch: Float = 1.0f,
    val theme: ThemeMode = ThemeMode.LIGHT,
    val voiceName: String? = null,
    val lat: Double = 45.46,
    val lon: Double = 9.19,
    val placeName: String = "Milano",
)

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsStore(private val context: Context) {
    private object K {
        val readMode = stringPreferencesKey("read_mode")
        val rate = floatPreferencesKey("rate")
        val pitch = floatPreferencesKey("pitch")
        // Chiave nuova: con il tema chiaro predefinito il valore salvato dalla 1.0.7 viene ignorato.
        val theme = stringPreferencesKey("theme_v2")
        val voice = stringPreferencesKey("voice")
        val lat = doublePreferencesKey("lat")
        val lon = doublePreferencesKey("lon")
        val place = stringPreferencesKey("place")
    }

    val flow: Flow<AppSettings> = context.dataStore.data.map { p ->
        val d = AppSettings()
        AppSettings(
            readMode = p[K.readMode]?.let { runCatching { ReadMode.valueOf(it) }.getOrNull() } ?: d.readMode,
            rate = p[K.rate] ?: d.rate,
            pitch = p[K.pitch] ?: d.pitch,
            theme = p[K.theme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: d.theme,
            voiceName = p[K.voice]?.takeIf { it.isNotBlank() },
            lat = p[K.lat] ?: d.lat,
            lon = p[K.lon] ?: d.lon,
            placeName = p[K.place] ?: d.placeName,
        )
    }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.dataStore.edit { p ->
            val cur = AppSettings(
                readMode = p[K.readMode]?.let { runCatching { ReadMode.valueOf(it) }.getOrNull() } ?: ReadMode.HOWTO,
                rate = p[K.rate] ?: 1f,
                pitch = p[K.pitch] ?: 1f,
                theme = p[K.theme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.LIGHT,
                voiceName = p[K.voice]?.takeIf { it.isNotBlank() },
                lat = p[K.lat] ?: 45.46,
                lon = p[K.lon] ?: 9.19,
                placeName = p[K.place] ?: "Milano",
            )
            val n = transform(cur)
            p[K.readMode] = n.readMode.name
            p[K.rate] = n.rate
            p[K.pitch] = n.pitch
            p[K.theme] = n.theme.name
            p[K.voice] = n.voiceName ?: ""
            p[K.lat] = n.lat
            p[K.lon] = n.lon
            p[K.place] = n.placeName
        }
    }
}
