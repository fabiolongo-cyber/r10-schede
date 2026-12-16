package it.r10schede.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.r10schede.AppViewModel
import it.r10schede.SatUi
import it.r10schede.Screen
import it.r10schede.calc.NightSky
import it.r10schede.calc.Planets
import it.r10schede.calc.SunMoon
import it.r10schede.ui.theme.LocalIsDark
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val SKY_TABS = listOf("Pianeti visibili", "Via Lattea", "Stelle cadenti", "ISS e satelliti")
private val HM = DateTimeFormatter.ofPattern("HH:mm")
private val DAY_LONG = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ITALIAN)
private val DAY_SHORT = DateTimeFormatter.ofPattern("d MMM", Locale.ITALIAN)

private fun hm(t: ZonedDateTime?) = t?.format(HM) ?: "—"
private fun towards(az: Double) = "verso ${SunMoon.cardinal(az)}"
private fun mag(m: Double): String = (if (m < 0) "−" else "+") + String.format(Locale.ITALIAN, "%.1f", kotlin.math.abs(m))

@Composable
fun SkyScreen(vm: AppViewModel, screen: Screen.Sky) {
    var tab by rememberSaveable { mutableIntStateOf(screen.tab) }
    var offset by rememberSaveable { mutableIntStateOf(0) }
    val settings by vm.settings.collectAsStateWithLifecycle()
    val zone = remember { ZoneId.systemDefault() }
    val date = LocalDate.now().plusDays(offset.toLong())

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Cielo notturno", onBack = { vm.back() })
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SKY_TABS.forEachIndexed { i, t -> PillChip(t, tab == i) { tab = i } }
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            LocationBar(vm)
            Button(onClick = { vm.navigate(Screen.SkyView()) }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Explore, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Trova nel cielo: dove puntare")
            }
            if (tab == 0 || tab == 1) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { offset -= 1 }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Notte prima") }
                    Text(
                        "Notte di " + date.format(DAY_LONG), fontSize = 16.sp, fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { offset += 1 }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Notte dopo") }
                }
                if (offset != 0) TextButton(onClick = { offset = 0 }, modifier = Modifier.fillMaxWidth()) { Text("Torna a stanotte") }
            }
            when (tab) {
                0 -> PlanetsTab(settings.lat, settings.lon, date, zone) { vm.navigate(Screen.SkyView(it)) }
                1 -> MilkyWayTab(settings.lat, settings.lon, date, zone) { vm.navigate(Screen.SkyView("core")) }
                2 -> ShowersTab(settings.lat, settings.lon, zone)
                else -> SatellitesTab(vm, settings.lat, settings.lon)
            }
            ToolGuide(SKY_GUIDES[tab])
        }
    }
}

@Composable
private fun InfoCard(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.large).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) { content() }
}

// ---------------------------------------------------------------- pianeti

internal fun planetColor(p: Planets.Planet, dark: Boolean): Color = when (p) {
    Planets.Planet.MERCURY -> if (dark) Color(0xFFB0B4BA) else Color(0xFF6B7078)
    Planets.Planet.VENUS -> if (dark) Color(0xFFFFE6A3) else Color(0xFFB08400)
    Planets.Planet.MARS -> if (dark) Color(0xFFFF8A65) else Color(0xFFC0461B)
    Planets.Planet.JUPITER -> if (dark) Color(0xFFE9C79B) else Color(0xFF9A6B2F)
    Planets.Planet.SATURN -> if (dark) Color(0xFFF3D98B) else Color(0xFF8C7420)
}

@Composable
private fun PlanetsTab(lat: Double, lon: Double, date: LocalDate, zone: ZoneId, onShow: (String) -> Unit) {
    val list = remember(lat, lon, date) { Planets.night(lat, lon, date, zone) }
    val dark = LocalIsDark.current
    val visible = list.count { it.visible }
    Text(
        if (visible == 0) "Stanotte nessun pianeta ben visibile." else "Stanotte sono visibili $visible pianeti su 5.",
        fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
    )
    for (v in list.sortedByDescending { it.visible }) {
        InfoCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(12.dp).background(planetColor(v.planet, dark), CircleShape))
                Spacer(Modifier.width(8.dp))
                Text(v.planet.label, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("magnitudine ${mag(v.magnitude)}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
            }
            if (v.visible) {
                Text("Visibile dalle ${hm(v.from)} alle ${hm(v.to)}", fontSize = 14.sp)
                Text(
                    "Più alto alle ${hm(v.best)}: ${v.bestAltitude.roundToInt()}° sull'orizzonte, ${towards(v.bestAzimuth)}",
                    fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = { onShow("planet:${v.planet.name}") }) { Text("Mostrami dov'è") }
            } else {
                Text(
                    if (v.elongation in 0.1..10.0) "Non visibile: troppo vicino al Sole" else "Non visibile: sotto l'orizzonte quando il cielo è buio",
                    fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

// ---------------------------------------------------------------- Via Lattea

@Composable
private fun MilkyWayTab(lat: Double, lon: Double, date: LocalDate, zone: ZoneId, onShow: () -> Unit) {
    val night = remember(lat, lon, date) { NightSky.milkyWay(lat, lon, date, zone) }
    val good by produceState<List<NightSky.MilkyWayNight>?>(null, lat, lon) {
        value = withContext(Dispatchers.Default) { NightSky.nextGoodNights(lat, lon, LocalDate.now(), zone) }
    }

    InfoCard {
        if (night.visible) {
            Text(
                if (night.good) "Buona notte per la Via Lattea" else "Via Lattea visibile, ma con disturbi",
                fontSize = 17.sp, fontWeight = FontWeight.Bold,
                color = if (night.good) okColorForTheme() else MaterialTheme.colorScheme.onSurface,
            )
            Text("Centro della Via Lattea sopra l'orizzonte con il cielo buio: ${hm(night.from)} – ${hm(night.to)}", fontSize = 14.sp)
            Text(
                "Più alto alle ${hm(night.best)}: ${night.bestAltitude.roundToInt()}°, ${towards(night.bestAzimuth)}",
                fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "Luna illuminata al ${(night.moonFraction * 100).roundToInt()}%" +
                    if (night.moonUpShare > 0.05) ", sopra l'orizzonte per il ${(night.moonUpShare * 100).roundToInt()}% del tempo" else ", sotto l'orizzonte",
                fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = onShow) { Text("Mostrami dov'è") }
        } else {
            Text("Stanotte il centro della Via Lattea non è visibile", fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text(
                "Quando il cielo è completamente buio il centro galattico è sotto l'orizzonte (o il cielo non diventa mai del tutto buio).",
                fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    SectionLabel("Prossime notti buone")
    val g = good
    when {
        g == null -> Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(10.dp))
            Text("Calcolo i prossimi quattro mesi…", fontSize = 14.sp)
        }
        g.isEmpty() -> Text(
            "Nessuna notte adatta nei prossimi quattro mesi: il centro della Via Lattea torna visibile a fine inverno, prima dell'alba, ed è al meglio da maggio ad agosto.",
            fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        else -> for (n in g) {
            InfoCard {
                Text(n.date.format(DAY_LONG), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(
                    "${hm(n.from)} – ${hm(n.to)} · più alto alle ${hm(n.best)} (${n.bestAltitude.roundToInt()}°) · luna ${(n.moonFraction * 100).roundToInt()}%",
                    fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun okColorForTheme() = it.r10schede.ui.theme.okColor(LocalIsDark.current)

// ---------------------------------------------------------------- stelle cadenti

@Composable
private fun ShowersTab(lat: Double, lon: Double, zone: ZoneId) {
    val list = remember(lat, lon) { NightSky.upcomingShowers(lat, lon, LocalDate.now(), zone) }
    for ((i, s) in list.withIndex()) {
        InfoCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(s.shower.name, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(
                    s.date.format(DAY_SHORT), fontSize = 14.sp, fontWeight = FontWeight.Bold,
                    color = if (i == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
            }
            val rate = NightSky.expectedRate(s.shower.zhr, s.radiantAltitude, s.moonFraction)
            Text(
                "Fino a ${s.shower.zhr} meteore/ora in condizioni ideali, circa $rate/ora realistiche da qui",
                fontSize = 14.sp,
            )
            Text(
                "Luna al ${(s.moonFraction * 100).roundToInt()}%" +
                    (s.bestTime?.let { " · radiante più alto alle ${hm(it)} (${s.radiantAltitude.roundToInt()}°)" } ?: ""),
                fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(s.shower.note, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ---------------------------------------------------------------- satelliti

@Composable
private fun SatellitesTab(vm: AppViewModel, lat: Double, lon: Double) {
    LaunchedEffect(lat, lon) { vm.loadSatellites(force = false) }
    val ui = vm.satUi
    when (ui) {
        SatUi.Idle -> Unit
        is SatUi.Loading -> Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(10.dp))
            Text(ui.message, fontSize = 14.sp)
        }
        is SatUi.Error -> Text(ui.message, color = MaterialTheme.colorScheme.error, fontSize = 14.sp)
        is SatUi.Ready -> {
            val age = ((System.currentTimeMillis() - ui.fetchedAt) / 3_600_000L).toInt()
            Text(
                "Orbite aggiornate " + (if (age < 1) "da meno di un'ora" else if (age < 48) "$age ore fa" else "${age / 24} giorni fa") +
                    " · passaggi visibili nelle prossime 72 ore",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ui.warning?.let { Text(it, fontSize = 13.sp, color = MaterialTheme.colorScheme.error) }
            if (ui.passes.isEmpty()) {
                Text("Nessun passaggio ben visibile nei prossimi tre giorni.", fontSize = 15.sp)
            }
            for (p in ui.passes) {
                InfoCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            p.name, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f),
                            color = if (p.isStation) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                        val start = p.start.time.atZone(ZoneId.systemDefault())
                        Text("${start.format(DAY_SHORT)} · ${start.format(HM)}", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                    val minutes = ((p.end.time.epochSecond - p.start.time.epochSecond) / 60.0).roundToInt().coerceAtLeast(1)
                    Text(
                        "Appare ${towards(p.start.azimuth)} (${p.start.elevation.roundToInt()}°) → massimo ${p.max.elevation.roundToInt()}° ${towards(p.max.azimuth)} " +
                            "alle ${p.max.time.atZone(ZoneId.systemDefault()).format(HM)} → sparisce ${towards(p.end.azimuth)}",
                        fontSize = 14.sp,
                    )
                    Text("Visibile per circa $minutes min", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (p.start.time.isBefore(java.time.Instant.now().plusSeconds(24 * 3600L))) {
                        TextButton(onClick = { vm.navigate(Screen.SkyView("sat:${p.catalog}:${p.start.time.epochSecond}")) }) {
                            Text("Mostrami il percorso")
                        }
                    }
                }
            }
        }
    }
    OutlinedButton(onClick = { vm.loadSatellites(force = true) }, enabled = ui !is SatUi.Loading) {
        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("Aggiorna orbite")
    }
    Text(
        "Le orbite arrivano da CelesTrak; i passaggi sono calcolati sul telefono. La tua posizione non viene inviata.",
        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private val SKY_GUIDES = listOf(
    ToolInfo(
        purpose = "Ti dice quali **pianeti** sono visibili nella notte scelta, a che ora e in che direzione. " +
            "Venere, Giove e Saturno sono ottimi soggetti sopra un paesaggio o accanto alla luna.",
        steps = listOf(
            "Controlla il **luogo** (pulsante **GPS**) e scegli la **notte** con le frecce.",
            "Guarda gli orari di visibilità e la **direzione**: per trovarlo usa **Trova nel cielo** (pulsante in alto).",
            "Per un paesaggio con il pianeta: **treppiede**, focale corta, posa di qualche secondo, ISO 800–1600.",
        ),
        tips = listOf(
            "**Magnitudine**: più è bassa (anche negativa) più il pianeta è luminoso. Venere arriva a −4, Giove a −2,5: si vedono anche in città.",
            "Un pianeta \"troppo vicino al Sole\" si perde nel chiarore del crepuscolo.",
            "A 150 mm Giove è un puntino, ma su treppiede con 1/60 s puoi riprendere le sue lune come puntini allineati.",
        ),
    ),
    ToolInfo(
        purpose = "Per fotografare il **centro della Via Lattea**, la parte più luminosa e spettacolare, nella costellazione del Sagittario. " +
            "Serve il cielo completamente buio, il centro galattico sopra l'orizzonte e poca luna.",
        steps = listOf(
            "Guarda se stanotte è una **buona notte** e in che ore.",
            "Altrimenti scegli una delle **prossime notti buone** dall'elenco.",
            "Vai in un posto lontano dalle luci, guarda **verso sud** e usa le impostazioni della scheda Cielo stellato.",
        ),
        tips = listOf(
            "Dall'Italia il centro galattico resta **basso** (10–20°): serve un orizzonte sud libero da monti e città.",
            "La stagione va da **marzo** (prima dell'alba) a **settembre** (in prima serata); il periodo migliore è maggio–agosto.",
            "Per il tempo di posa usa Calcoli di scatto → **Stelle senza scie** (regola NPF) e resta a 18 mm.",
        ),
    ),
    ToolInfo(
        purpose = "Il calendario delle **stelle cadenti**: quando arrivano i principali sciami, quante meteore aspettarsi e quanto disturba la luna.",
        steps = listOf(
            "Scegli lo sciame e segnati la notte di **picco**.",
            "Esci nelle ore in cui il **radiante** (il punto da cui sembrano partire le meteore) è alto.",
            "Treppiede, 18 mm, diaframma aperto, ISO 1600–3200, pose da 15–20 s **in sequenza continua** con il telecomando o l'intervallometro.",
        ),
        tips = listOf(
            "Le meteore attraversano tutto il cielo: non serve inquadrare il radiante, anzi a 40–60° di distanza le scie sono più lunghe.",
            "Il numero \"ideale\" (ZHR) vale per un cielo perfetto con il radiante allo zenit: quello realistico è molto più basso.",
            "Con la luna piena si vedono solo le meteore più luminose.",
        ),
    ),
    ToolInfo(
        purpose = "I passaggi visibili della **Stazione Spaziale Internazionale** e dei satelliti più luminosi sopra di te. " +
            "Si vedono come puntini luminosi che attraversano il cielo in pochi minuti, poco dopo il tramonto o prima dell'alba.",
        steps = listOf(
            "Controlla il **luogo**: i passaggi cambiano molto anche a pochi chilometri.",
            "Scegli un passaggio alto (oltre 40°) e preparati qualche minuto prima, **guardando nella direzione** in cui appare.",
            "Per la scia: treppiede, 18 mm, ISO 400–800, f/5.6, pose da 20–30 s in sequenza, da unire poi in una sola foto.",
        ),
        tips = listOf(
            "La **ISS** è il satellite più luminoso: brilla come Venere e non lampeggia (un aereo invece ha luci intermittenti).",
            "I satelliti si vedono solo quando loro sono **illuminati dal Sole** e il cielo da te è già buio: per questo i passaggi visibili sono la sera e la mattina presto.",
            "Le orbite servono aggiornate: l'app le scarica da sola una volta al giorno quando c'è rete. Senza rete usa quelle salvate.",
        ),
    ),
)
