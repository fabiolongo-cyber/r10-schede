package it.r10schede.ui

import android.content.Intent
import android.provider.Settings
import android.speech.tts.TextToSpeech
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.r10schede.AppViewModel
import it.r10schede.BuildConfig
import it.r10schede.Screen
import it.r10schede.data.AppData
import it.r10schede.settings.ReadMode
import it.r10schede.settings.ThemeMode
import it.r10schede.ui.theme.LocalIsDark
import it.r10schede.ui.theme.okColor
import it.r10schede.voice.OfflineSpeech

@Composable
fun SettingsScreen(vm: AppViewModel) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val tts by vm.tts.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val dark = LocalIsDark.current

    LaunchedEffect(Unit) { vm.checkOffline() }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Impostazioni", onBack = { vm.back() })
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // ---- lettura ----
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("Modalità di lettura")
                Group {
                    ReadMode.entries.forEachIndexed { i, m ->
                        Row(
                            Modifier.fillMaxWidth().clickable { vm.updateSettings { it.copy(readMode = m) } }.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = settings.readMode == m, onClick = { vm.updateSettings { it.copy(readMode = m) } })
                            Column(Modifier.padding(start = 4.dp)) {
                                Text(m.label, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                Text(m.description, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                            }
                        }
                        if (i < ReadMode.entries.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
                Text("Titolo e valori vengono sempre letti.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }

            // ---- voce ----
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("Voce")
                Group(Modifier.padding(14.dp)) {
                    LabeledSlider("Velocità", fmt1(settings.rate) + "×", settings.rate, 0.6f..1.6f, steps = 9) { v ->
                        vm.updateSettings { it.copy(rate = (v * 10).toInt() / 10f) }
                    }
                    LabeledSlider("Tono", fmt1(settings.pitch), settings.pitch, 0.7f..1.4f, steps = 6) { v ->
                        vm.updateSettings { it.copy(pitch = (v * 10).toInt() / 10f) }
                    }
                    if (tts.voices.isNotEmpty()) {
                        Text("Voce italiana", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
                        VoiceRow("Automatica (migliore offline)", settings.voiceName == null) { vm.updateSettings { it.copy(voiceName = null) } }
                        tts.voices.forEachIndexed { i, v ->
                            VoiceRow("Voce ${i + 1} · ${if (v.offline) "offline" else "richiede rete"}", settings.voiceName == v.name) {
                                vm.updateSettings { it.copy(voiceName = v.name) }
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = { vm.speak("Ciao! Questa è la voce che leggerà le schede della tua R 10.") },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        enabled = tts.ready,
                    ) { Text("Prova voce") }
                }
            }

            // ---- tema ----
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("Tema")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (t in ThemeMode.entries) PillChip(t.label, settings.theme == t) { vm.updateSettings { it.copy(theme = t) } }
                }
            }

            // ---- componenti offline ----
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("Componenti offline")
                Group {
                    val (sttText, sttOk) = when (vm.offlineSpeech) {
                        OfflineSpeech.CHECKING -> "Verifica…" to null
                        OfflineSpeech.INSTALLED -> "Installato" to true
                        OfflineSpeech.DOWNLOADING -> "In download" to null
                        OfflineSpeech.NOT_INSTALLED -> "Da installare" to false
                        OfflineSpeech.UNKNOWN -> "Da verificare" to null
                    }
                    StatusRow("Riconoscimento vocale italiano", sttText, sttOk, dark)
                    if (vm.offlineSpeech == OfflineSpeech.NOT_INSTALLED || vm.offlineSpeech == OfflineSpeech.UNKNOWN) {
                        Row(Modifier.padding(start = 6.dp, bottom = 4.dp)) {
                            if (vm.offlineSpeech == OfflineSpeech.NOT_INSTALLED) {
                                TextButton(onClick = { if (!vm.downloadOfflineSpeech()) openVoiceInputSettings(context) }) { Text("Scarica italiano") }
                            }
                            TextButton(onClick = { openVoiceInputSettings(context) }) { Text("Impostazioni voce") }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    val ttsText = when {
                        tts.failed -> "Non disponibile"
                        !tts.ready -> "Verifica…"
                        tts.italianOffline -> "Installata"
                        else -> "Da installare"
                    }
                    StatusRow("Voce italiana (sintesi)", ttsText, if (tts.ready) tts.italianOffline else if (tts.failed) false else null, dark)
                    if (tts.failed || (tts.ready && !tts.italianOffline)) {
                        TextButton(onClick = {
                            runCatching {
                                context.startActivity(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                        }, modifier = Modifier.padding(start = 6.dp, bottom = 4.dp)) { Text("Installa voce italiana") }
                    }
                }
                Text(
                    "Su Samsung: Impostazioni › Gestione generale › Lingua › Riconoscimento vocale e Sintesi vocale. Scarica l'italiano per usarli senza rete.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, lineHeight = 17.sp,
                )
            }

            Row(
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.large)
                    .clickable { vm.navigate(Screen.Credits) }.padding(horizontal = 14.dp, vertical = 15.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Crediti foto e info", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("Versione ${BuildConfig.VERSION_NAME}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
        }
    }
}

private fun fmt1(v: Float): String = String.format(java.util.Locale.ITALIAN, "%.1f", v)

private fun openVoiceInputSettings(context: android.content.Context) {
    val intents = listOf(
        Intent("com.android.settings.VOICE_INPUT_SETTINGS"),
        Intent(Settings.ACTION_VOICE_INPUT_SETTINGS),
        Intent(Settings.ACTION_SETTINGS),
    )
    for (i in intents) {
        val ok = runCatching { context.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
        if (ok) return
    }
}

@Composable
private fun Group(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.large).then(modifier)) {
        content()
    }
}

@Composable
private fun VoiceRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected = selected, onClick = onClick)
        Text(label, fontSize = 14.sp)
    }
}

@Composable
private fun StatusRow(label: String, status: String, ok: Boolean?, dark: Boolean) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text(
            status, fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
            color = when (ok) {
                true -> okColor(dark)
                false -> MaterialTheme.colorScheme.error
                null -> MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}

@Composable
fun CreditsScreen(vm: AppViewModel, data: AppData) {
    val context = LocalContext.current
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Crediti e info", onBack = { vm.back() })
        LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
            item {
                Text(
                    "Valori indicativi di partenza. Fonti: ${data.meta.source}.\n\nFoto da Wikimedia Commons con licenze libere (CC0, CC BY, CC BY-SA): tocca una foto per aprirne la pagina con autore e licenza.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, lineHeight = 19.sp,
                    modifier = Modifier.padding(bottom = 12.dp),
                )
            }
            items(data.scenarios, key = { it.id }) { sc ->
                Row(
                    Modifier.fillMaxWidth().clickable { openUrl(context, sc.photo.url) }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AssetImage(sc.photo.file, contentDescription = null, maxWidth = 160,
                        modifier = Modifier.size(54.dp).background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(8.dp)))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("${sc.number()} · ${sc.title}", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text("${sc.photo.author} · ${sc.photo.license}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(sc.photo.title, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text("Apri", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.padding(start = 8.dp))
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}
