package it.r10schede.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.r10schede.AppViewModel
import it.r10schede.calc.PhotoCalc
import it.r10schede.calc.PlaceLight
import it.r10schede.calc.SpotPlanner
import it.r10schede.calc.SunMoon
import it.r10schede.data.Places
import it.r10schede.data.SavedSpot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val S_DAY = DateTimeFormatter.ofPattern("d MMM", Locale.ITALIAN)
private val S_HM = DateTimeFormatter.ofPattern("HH:mm")

/**
 * Posizione precisa per salvare un punto di ripresa: usa il GPS se acceso, altrimenti la rete.
 * Il punto resta solo sul telefono: non viene inviato a nessun servizio.
 */
@SuppressLint("MissingPermission")
fun findPreciseLocation(context: Context, onResult: (Location?) -> Unit) {
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    val providers = lm.getProviders(true)
    val last = providers.mapNotNull { p -> runCatching { lm.getLastKnownLocation(p) }.getOrNull() }
        .filter { System.currentTimeMillis() - it.time < 2 * 60 * 1000 }
        .minByOrNull { if (it.hasAccuracy()) it.accuracy else 9999f }
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) { onResult(last); return }
    val provider = when {
        LocationManager.GPS_PROVIDER in providers -> LocationManager.GPS_PROVIDER
        LocationManager.NETWORK_PROVIDER in providers -> LocationManager.NETWORK_PROVIDER
        else -> null
    }
    if (provider == null) { onResult(last); return }
    try {
        lm.getCurrentLocation(provider, null, ContextCompat.getMainExecutor(context)) { loc -> onResult(loc ?: last) }
    } catch (e: Exception) {
        onResult(last)
    }
}

private fun coords(lat: Double, lon: Double) = "${PhotoCalc.formatDecimal(lat, 5)}, ${PhotoCalc.formatDecimal(lon, 5)}"

private fun directionText(d: Double?) = d?.let { "Inquadri verso ${SunMoon.cardinal(it)} (${it.roundToInt()}°)" } ?: "Direzione dell'inquadratura non registrata"

/** Scheda "I miei punti di ripresa" della schermata Luoghi. */
@Composable
fun MySpotsContent(vm: AppViewModel) {
    var editing by rememberSaveable { mutableStateOf<Long?>(null) }
    if (editing == null) {
        Button(onClick = { editing = -1L }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.AddLocationAlt, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("Salva il punto in cui sei")
        }
    }
    if (editing == -1L) SpotEditor(vm, null) { editing = null }
    if (vm.spots.isEmpty() && editing == null) {
        Text(
            "Nessuna location salvata. Quando trovi un bel punto di ripresa, salvalo qui con la direzione in cui inquadri: " +
                "l'app ti dirà i giorni migliori dell'anno per fotografarlo. Puoi anche salvare un luogo dalla scheda \"Luoghi vicini da scoprire\".",
            fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    for (s in vm.spots) {
        if (editing == s.id) SpotEditor(vm, s) { editing = null }
        else SpotCard(vm, s) { editing = s.id }
    }
    ToolGuide(SPOTS_GUIDE)
}

@Composable
private fun SpotEditor(vm: AppViewModel, initial: SavedSpot?, onDone: () -> Unit) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    var name by rememberSaveable { mutableStateOf(initial?.name ?: "") }
    var note by rememberSaveable { mutableStateOf(initial?.note ?: "") }
    var lat by rememberSaveable { mutableStateOf(initial?.lat) }
    var lon by rememberSaveable { mutableStateOf(initial?.lon) }
    var accuracy by remember { mutableStateOf<Float?>(null) }
    var direction by rememberSaveable { mutableStateOf(initial?.direction) }
    var msg by remember { mutableStateOf("") }
    val compass by rememberCompass(lat ?: settings.lat, lon ?: settings.lon)

    fun locate() {
        msg = "Cerco il segnale GPS… all'aperto bastano pochi secondi."
        findPreciseLocation(context) { loc ->
            if (loc == null) {
                msg = "Posizione non trovata: controlla che la localizzazione sia attiva, esci all'aperto e riprova."
            } else {
                lat = loc.latitude
                lon = loc.longitude
                accuracy = if (loc.hasAccuracy()) loc.accuracy else null
                msg = ""
            }
        }
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        when {
            res[Manifest.permission.ACCESS_FINE_LOCATION] == true -> locate()
            res[Manifest.permission.ACCESS_COARSE_LOCATION] == true -> {
                locate()
                msg = "Hai concesso solo la posizione approssimativa: il punto può sbagliare di qualche km. " +
                    "Per la posizione precisa: Impostazioni › App › PhotoSupport › Autorizzazioni › Posizione."
            }
            else -> msg = "Senza il permesso di posizione non posso rilevare il punto."
        }
    }

    Column(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.shapes.large).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(if (initial == null) "Nuova location" else "Modifica location", fontSize = 17.sp, fontWeight = FontWeight.Bold)
        OutlinedTextField(name, { name = it }, label = { Text("Nome, per esempio Belvedere sul lago") }, singleLine = true, modifier = Modifier.fillMaxWidth())

        SectionLabel("1 · Punto di ripresa")
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                lat?.let { la -> lon?.let { lo -> coords(la, lo) + (accuracy?.let { " (±${it.roundToInt()} m)" } ?: "") } } ?: "Non ancora rilevato",
                fontSize = 14.sp, modifier = Modifier.weight(1f),
            )
            OutlinedButton(onClick = {
                val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED
                if (fine) locate() else launcher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
            }) {
                Icon(Icons.Filled.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (lat == null) "Rileva GPS" else "Rileva di nuovo")
            }
        }
        if (msg.isNotBlank()) Text(msg, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

        SectionLabel("2 · Direzione dell'inquadratura")
        Text(directionText(direction), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        val c = compass
        Text(
            if (c == null) "Bussola non disponibile."
            else "Tieni il telefono in verticale con la fotocamera verso il soggetto: ora punta verso ${SunMoon.cardinal(c.heading)} (${c.heading.roundToInt()}°)." +
                if (c.unreliable) " Bussola poco precisa: muovi il telefono disegnando un 8." else "",
            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { c?.let { direction = (it.heading * 10).roundToInt() / 10.0 } }, enabled = c != null) {
                Icon(Icons.Filled.Explore, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Usa questa direzione")
            }
            if (direction != null) TextButton(onClick = { direction = null }) { Text("Togli") }
        }

        OutlinedTextField(note, { note = it }, label = { Text("Note (facoltative)") }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val la = lat
            val lo = lon
            Button(
                onClick = {
                    if (la != null && lo != null) {
                        val now = System.currentTimeMillis()
                        vm.saveSpot(SavedSpot(initial?.id ?: now, name.trim(), la, lo, direction, note.trim(), initial?.createdAt ?: now))
                        onDone()
                    }
                },
                enabled = name.isNotBlank() && la != null && lo != null,
            ) { Text("Salva") }
            TextButton(onClick = onDone) { Text("Annulla") }
        }
    }
}

@Composable
private fun SpotCard(vm: AppViewModel, s: SavedSpot, onEdit: () -> Unit) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    var showPlan by rememberSaveable(s.id) { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val km = Places.distanceKm(settings.lat, settings.lon, s.lat, s.lon)

    Column(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.large).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(s.name, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        if (s.note.isNotBlank()) Text(s.note, fontSize = 14.sp)
        Text(
            coords(s.lat, s.lon) + " · " + (if (km < 1) "${(km * 1000).roundToInt()} m" else "${PhotoCalc.formatDecimal(km, 1)} km") + " da ${settings.placeName}",
            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(directionText(s.direction), fontSize = 14.sp)
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (showPlan) OutlinedButton(onClick = { showPlan = false }) { Text("Nascondi") }
            else Button(onClick = { showPlan = true }) { Text("Periodo migliore") }
            OutlinedButton(onClick = {
                val uri = Uri.parse("geo:${s.lat},${s.lon}?q=${s.lat},${s.lon}(${Uri.encode(s.name)})")
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
            }) { Text("Mappa") }
            TextButton(onClick = onEdit) { Text("Modifica") }
            TextButton(onClick = { confirmDelete = true }) { Text("Elimina", color = MaterialTheme.colorScheme.error) }
        }
        if (showPlan) SpotPlanView(s)
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Eliminare \"${s.name}\"?") },
            text = { Text("La location verrà tolta dal telefono.") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; vm.deleteSpot(s.id) }) { Text("Elimina") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Annulla") } },
        )
    }
}

private fun day(d: LocalDate) = d.format(S_DAY)

private fun periodText(p: SpotPlanner.Period, bestLabel: String): String {
    val span = if (p.from == p.to) "il ${day(p.from)}" else "dal ${day(p.from)} al ${day(p.to)}"
    val best = if (p.from != p.to) " · $bestLabel il ${day(p.best)}" + (p.bestTime?.let { " alle ${it.format(S_HM)}" } ?: "")
    else p.bestTime?.let { " alle ${it.format(S_HM)}" } ?: ""
    return span + best
}

@Composable
private fun PlanSection(title: String, periods: List<SpotPlanner.Period>, bestLabel: String, extra: String? = null, empty: String = "Mai nei prossimi 12 mesi.") {
    Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
    if (periods.isEmpty()) Text(empty, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    for (p in periods.take(4)) Text("• " + periodText(p, bestLabel), fontSize = 14.sp)
    extra?.let { Text(it, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary) }
}

private fun alignedText(list: List<ZonedDateTime>, what: String): String? =
    if (list.isEmpty()) null else "Allineamento perfetto ($what esattamente al centro): " +
        list.joinToString(" e ") { "${day(it.toLocalDate())} alle ${it.format(S_HM)}" }

@Composable
private fun SpotPlanView(s: SavedSpot) {
    val zone = remember { ZoneId.systemDefault() }
    val plan by produceState<SpotPlanner.Plan?>(null, s) {
        value = withContext(Dispatchers.Default) { SpotPlanner.plan(s.lat, s.lon, s.direction, LocalDate.now(), zone) }
    }
    val today = remember(s) { PlaceLight.compute(s.lat, s.lon, s.direction, LocalDate.now(), zone, true) }

    Column(Modifier.fillMaxWidth().padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        SectionLabel("Oggi")
        if (s.direction != null) {
            LightLine("Luce frontale", today.front?.let { "${it.time.format(S_HM)}" + if (it.golden) " (luce dorata)" else "" } ?: "il sole non arriva alle tue spalle")
            LightLine("Controluce", today.back?.let { it.time.format(S_HM) } ?: "il sole non tramonta né sorge dietro il soggetto")
        }
        LightLine(
            "Ora blu",
            listOfNotNull(
                today.blueMorning?.let { "${it.first.format(S_HM)}–${it.second.format(S_HM)}" },
                today.blueEvening?.let { "${it.first.format(S_HM)}–${it.second.format(S_HM)}" },
            ).joinToString(" e ").ifEmpty { "—" },
        )

        SectionLabel("Nei prossimi 12 mesi")
        val p = plan
        if (p == null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(10.dp))
                Text("Calcolo sole, luna e Via Lattea giorno per giorno…", fontSize = 14.sp)
            }
            return@Column
        }
        if (p.direction == null) {
            Text(
                "Registra la direzione dell'inquadratura (Modifica) per sapere quando il sole e la luna piena sorgono o tramontano nella tua foto.",
                fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            PlanSection("Sole che sorge nell'inquadratura", p.sunriseInFrame, "più centrato", alignedText(p.sunriseAligned, "sole che sorge"))
            PlanSection("Sole che tramonta nell'inquadratura", p.sunsetInFrame, "più centrato", alignedText(p.sunsetAligned, "sole che tramonta"))
            PlanSection("Luce dorata frontale all'alba", p.frontMorning, "sole più alle spalle")
            PlanSection("Luce dorata frontale al tramonto", p.frontEvening, "sole più alle spalle")
            Text("Luna piena nell'inquadratura", fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
            if (p.fullMoon.isEmpty()) Text("Mai nei prossimi 12 mesi.", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            for (m in p.fullMoon.take(6)) {
                Text(
                    "• ${day(m.time.toLocalDate())} alle ${m.time.format(S_HM)}: " + (if (m.rising) "sorge" else "tramonta") +
                        " verso ${SunMoon.cardinal(m.azimuth)}, illuminata al ${(m.fraction * 100).roundToInt()}%",
                    fontSize = 14.sp,
                )
            }
        }
        PlanSection(
            if (p.direction == null) "Notti buone per la Via Lattea" else "Via Lattea nell'inquadratura",
            p.milkyWay, "meglio", empty = "Nessuna notte adatta nei prossimi 12 mesi.",
        )
        Text(
            "Calcolo astronomico senza contare montagne ed edifici all'orizzonte: dietro un rilievo il sole sorge più tardi e tramonta prima.",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private val SPOTS_GUIDE = ToolInfo(
    purpose = "Il tuo **archivio di punti di ripresa**: salvi con il GPS il punto da cui scatti e la direzione in cui inquadri, " +
        "e l'app calcola per i prossimi 12 mesi **quando** conviene tornarci: sole che sorge o tramonta nella foto, luce dorata frontale, " +
        "luna piena allineata con il soggetto, Via Lattea nella direzione giusta.",
    steps = listOf(
        "Sul posto premi **Salva il punto in cui sei**, dai un nome e premi **Rileva GPS**.",
        "Tieni il telefono in verticale con la fotocamera verso il soggetto e premi **Usa questa direzione**.",
        "Premi **Salva**. Poi, da casa, apri **Periodo migliore** per vedere i giorni giusti, con gli orari.",
    ),
    tips = listOf(
        "Le location restano **solo sul telefono**: la posizione precisa non viene inviata a nessun servizio.",
        "**Allineamento perfetto**: il giorno in cui il sole sorge o tramonta esattamente al centro dell'inquadratura, come a \"Manhattanhenge\".",
        "La **luna piena** sorge al tramonto e tramonta all'alba: è il momento ideale, con il cielo ancora chiaro e il paesaggio illuminato.",
        "L'inquadratura considerata è di circa 50° (18 mm sulla R10): con un teleobiettivo il periodo utile si restringe attorno al giorno migliore.",
        "Puoi salvare anche un luogo trovato in **Luoghi vicini da scoprire** con il pulsante **Salva**: la direzione è quella dal punto in cui eri verso il luogo.",
    ),
)
