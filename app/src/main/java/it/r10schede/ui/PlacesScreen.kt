package it.r10schede.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.r10schede.AppViewModel
import it.r10schede.PlacesUi
import it.r10schede.calc.PlaceLight
import it.r10schede.calc.SunMoon
import it.r10schede.data.AppData
import it.r10schede.data.PhotoPlace
import it.r10schede.data.PlaceKind
import it.r10schede.data.Places
import it.r10schede.data.SavedSpot
import kotlin.math.abs
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val P_HM = DateTimeFormatter.ofPattern("HH:mm")
private val P_DAY = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ITALIAN)
private fun phm(t: ZonedDateTime?) = t?.format(P_HM) ?: "—"

/** Direzione in cui si inquadra il luogo: quella indicata su OSM, altrimenti da te verso il luogo. */
private fun cameraDirection(p: PhotoPlace, lat: Double, lon: Double): Double? {
    p.viewDirection?.let { return it }
    // da un panorama si guarda lontano dal punto, non verso di esso: direzione ignota
    if (p.kind == PlaceKind.VIEWPOINT || p.kind == PlaceKind.TOWER || p.kind == PlaceKind.PEAK) return null
    if (Places.distanceKm(lat, lon, p.lat, p.lon) < 0.3) return null
    return Places.bearing(lat, lon, p.lat, p.lon)
}

@Composable
fun PlacesScreen(vm: AppViewModel, data: AppData) {
    var radius by rememberSaveable { mutableIntStateOf(10) }
    var offset by rememberSaveable { mutableIntStateOf(0) }
    val zone = remember { ZoneId.systemDefault() }
    val date = LocalDate.now().plusDays(offset.toLong())
    val ui = vm.placesUi
    var tab by rememberSaveable { mutableIntStateOf(0) }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Luoghi", onBack = { vm.back() })
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PillChip("Luoghi vicini da scoprire", tab == 0) { tab = 0 }
            PillChip("I miei punti di ripresa" + if (vm.spots.isNotEmpty()) " (${vm.spots.size})" else "", tab == 1) { tab = 1 }
        }
        if (tab == 1) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) { MySpotsContent(vm) }
            return@Column
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            LocationBar(vm)
            SectionLabel("Raggio di ricerca")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (r in listOf(5, 10, 25)) PillChip("$r km", radius == r) { radius = r }
            }
            Button(
                onClick = { vm.searchPlaces(radius) },
                enabled = ui !is PlacesUi.Loading,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Cerca luoghi intorno a me")
            }
            Text(
                "La ricerca usa OpenStreetMap: viene inviata solo la posizione arrotondata a circa 1 km, e solo quando premi Cerca.",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            when (ui) {
                PlacesUi.Idle -> Unit
                PlacesUi.Loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("Cerco su OpenStreetMap…", fontSize = 14.sp)
                }
                is PlacesUi.Error -> Text(ui.message, color = MaterialTheme.colorScheme.error, fontSize = 14.sp)
                is PlacesUi.Ready -> {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { offset -= 1 }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Giorno prima") }
                        Text(
                            "Orari per " + date.format(P_DAY), fontSize = 16.sp, fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { offset += 1 }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Giorno dopo") }
                    }
                    if (offset != 0) TextButton(onClick = { offset = 0 }, modifier = Modifier.fillMaxWidth()) { Text("Torna a oggi") }
                    Text(
                        if (ui.places.isEmpty()) "Nessun luogo trovato entro ${ui.radiusKm} km: prova un raggio più ampio."
                        else "${ui.places.size} luoghi entro ${ui.radiusKm} km, dal più vicino",
                        fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                    )
                    for (p in ui.places) PlaceCard(vm, data, p, ui.lat, ui.lon, date, zone)
                }
            }
            ToolGuide(PLACES_GUIDE)
        }
    }
}

@Composable
private fun PlaceCard(vm: AppViewModel, data: AppData, p: PhotoPlace, lat: Double, lon: Double, date: LocalDate, zone: ZoneId) {
    val context = LocalContext.current
    val dir = remember(p, lat, lon) { cameraDirection(p, lat, lon) }
    val light = remember(p, date, dir) { PlaceLight.compute(p.lat, p.lon, dir, date, zone, p.kind.night) }
    val km = Places.distanceKm(lat, lon, p.lat, p.lon)
    val scenario = data.scenarios.firstOrNull { it.id == p.kind.scenario }

    Column(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.large).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(p.name, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Text(
            "${p.kind.label} · " + (if (km < 1) "${(km * 1000).roundToInt()} m" else "${String.format(Locale.ITALIAN, "%.1f", km)} km") +
                " verso ${SunMoon.cardinal(Places.bearing(lat, lon, p.lat, p.lon))}",
            fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (dir != null) {
            Text(
                (if (p.viewDirection != null) "Vista verso " else "Inquadrando da qui, verso ") + SunMoon.cardinal(dir),
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LightLine(
                "Luce frontale",
                light.front?.let { "${phm(it.time)}" + if (it.golden) " (luce dorata)" else " (sole alto ${it.sunAltitude.roundToInt()}°)" }
                    ?: "il sole non arriva alle tue spalle",
            )
            LightLine("Controluce", light.back?.let { "${phm(it.time)}, sole basso dietro il soggetto" } ?: "il sole non tramonta né sorge dietro il soggetto")
        } else {
            Text(
                "Direzione dell'inquadratura non nota: valgono le ore di luce morbida qui sotto.",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LightLine(
            "Ora blu",
            listOfNotNull(
                light.blueMorning?.let { "${phm(it.first)}–${phm(it.second)}" },
                light.blueEvening?.let { "${phm(it.first)}–${phm(it.second)}" },
            ).joinToString(" e ").ifEmpty { "—" },
        )
        light.milkyWay?.let {
            LightLine("Via Lattea", "${phm(it)} sopra il soggetto, luna al ${(light.moonFraction * 100).roundToInt()}%")
        }
        Row(Modifier.padding(top = 6.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val saved = vm.spots.any { it.name == p.name && abs(it.lat - p.lat) < 1e-5 && abs(it.lon - p.lon) < 1e-5 }
            OutlinedButton(
                onClick = {
                    val now = System.currentTimeMillis()
                    vm.saveSpot(SavedSpot(now, p.name, p.lat, p.lon, dir, p.kind.label, now))
                },
                enabled = !saved,
            ) { Text(if (saved) "Salvato" else "Salva") }
            if (scenario != null) {
                OutlinedButton(onClick = { vm.openCard(scenario.id) }) {
                    Text("Scheda ${scenario.number()}")
                }
            }
            OutlinedButton(onClick = {
                val label = Uri.encode(p.name)
                val uri = Uri.parse("geo:${p.lat},${p.lon}?q=${p.lat},${p.lon}($label)")
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
            }) {
                Icon(Icons.Filled.Map, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Mappa")
            }
        }
    }
}

@Composable
internal fun LightLine(label: String, value: String) {
    Row {
        Text("$label: ", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Text(value, fontSize = 14.sp, modifier = Modifier.weight(1f))
    }
}

private val PLACES_GUIDE = ToolInfo(
    purpose = "Trova **luoghi da fotografare** intorno a te (panorami, cime, cascate, fari, castelli, laghi…) da OpenStreetMap " +
        "e calcola per ognuno l'**orario migliore**: luce frontale, controluce, ora blu e, di notte, la Via Lattea.",
    steps = listOf(
        "Premi **GPS** nella barra del luogo (o lascia quello salvato) e scegli il **raggio**.",
        "Premi **Cerca**: l'elenco parte dal luogo più vicino.",
        "Scegli il **giorno** con le frecce e leggi gli orari; apri la **scheda** consigliata per le impostazioni della R10 o la **mappa** per arrivarci.",
    ),
    tips = listOf(
        "**Luce frontale**: il sole è alle tue spalle e illumina il soggetto, colori pieni. **Controluce**: il sole è dietro il soggetto, ideale per silhouette e riflessi.",
        "La direzione dell'inquadratura viene da OpenStreetMap quando è indicata, altrimenti è quella da dove sei tu verso il luogo: se lo fotograferai da un altro lato, gli orari cambiano.",
        "Per i punti panoramici senza direzione valgono l'ora d'oro e l'ora blu: per la direzione del sole usa Sole e luna → Dove sorgono sole e luna.",
        "I dati sono di OpenStreetMap (© contributori OpenStreetMap, licenza ODbL).",
    ),
)
