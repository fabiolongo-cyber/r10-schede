package it.r10schede.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.r10schede.AppViewModel
import it.r10schede.Screen
import it.r10schede.calc.PhotoCalc
import it.r10schede.calc.SunCalc
import it.r10schede.ui.theme.LocalIsDark
import it.r10schede.ui.theme.blueHourColor
import it.r10schede.ui.theme.sunColor
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val TABS = listOf("Stelle", "Ora d'oro", "Tempo", "PdC")

/** Istruzioni brevi, una per calcolatore (stesso ordine di TABS). */
private val HELP = listOf(
    listOf(
        "Scegli la **focale** e il **diaframma** che userai sul treppiede.",
        "Leggi il **tempo massimo** di posa prima che le stelle diventino strisce.",
        "Usa il valore **NPF** (più preciso) o poco meno; la regola 500 è solo indicativa.",
    ),
    listOf(
        "Scegli il **luogo**: GPS, una città o le coordinate.",
        "Scegli la **data** con il calendario.",
        "**Ora d'oro**: luce calda e morbida per ritratti e paesaggi. **Ora blu**: cielo blu intenso per città illuminate, con il treppiede.",
    ),
    listOf(
        "Imposta la **focale** che stai usando e se lo **stabilizzatore** è attivo.",
        "Leggi il **tempo più lento** che puoi usare a mano libera senza foto mosse.",
        "Se il soggetto si muove guarda la **tabella**: vale il tempo più veloce tra i due.",
    ),
    listOf(
        "Imposta **focale**, **diaframma** e **distanza** dal soggetto.",
        "Leggi la zona **nitida da… fino a…** e la profondità di campo.",
        "Paesaggi: metti a fuoco sull'**iperfocale**. Sfondo sfocato: focale lunga, diaframma aperto, soggetto vicino.",
    ),
)

/** Riquadro "Come si usa" richiudibile, in cima a ogni calcolatore. */
@Composable
private fun CalcHelp(steps: List<String>) {
    var open by rememberSaveable { mutableStateOf(true) }
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.shapes.large)
            .clickable { open = !open }
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                "Come si usa", color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.Bold, fontSize = 15.sp,
                modifier = Modifier.weight(1f),
            )
            Text(if (open) "Nascondi" else "Mostra", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        }
        if (open) {
            steps.forEachIndexed { i, s ->
                Row(Modifier.padding(top = 8.dp)) {
                    Text(
                        "${i + 1}", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp,
                        modifier = Modifier.background(MaterialTheme.colorScheme.primary, CircleShape).size(20.dp).padding(top = 2.dp),
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(md(s), color = MaterialTheme.colorScheme.onPrimaryContainer, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
fun CalcScreen(vm: AppViewModel, screen: Screen.Calc) {
    var tab by rememberSaveable { mutableIntStateOf(screen.tab) }
    var focal by rememberSaveable { mutableIntStateOf(18) }
    var aperture by rememberSaveable { mutableDoubleStateOf(3.5) }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Calcolatori", onBack = { vm.back() })
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TABS.forEachIndexed { i, t -> PillChip(t, tab == i) { tab = i } }
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            CalcHelp(HELP[tab])
            if (tab != 1) {
                LabeledSlider("Focale", "$focal mm", focal.toFloat(), PhotoCalc.MIN_FOCAL.toFloat()..PhotoCalc.MAX_FOCAL.toFloat()) {
                    focal = it.roundToInt()
                    aperture = aperture.coerceAtLeast(PhotoCalc.maxAperture(focal))
                }
            }
            if (tab == 0 || tab == 3) {
                val effective = aperture.coerceAtLeast(PhotoCalc.maxAperture(focal))
                Text("Diaframma", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (a in PhotoCalc.aperturesFor(focal)) PillChip(PhotoCalc.formatAperture(a), a == effective) { aperture = a }
                }
            }
            val n = aperture.coerceAtLeast(PhotoCalc.maxAperture(focal))
            when (tab) {
                0 -> StarsTab(focal, n)
                1 -> GoldenTab(vm)
                2 -> ShutterTab(focal)
                else -> DofTab(focal, n)
            }
        }
    }
}

@Composable
private fun StarsTab(focal: Int, n: Double) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StatCard("Regola 500", PhotoCalc.formatDecimal(PhotoCalc.rule500(focal), 1) + " s", Modifier.weight(1f), note = "500 ÷ (focale × 1,6)")
        StatCard("Regola NPF", PhotoCalc.formatDecimal(PhotoCalc.npf(focal, n), 1) + " s", Modifier.weight(1f), note = "più precisa", highlight = true)
    }
    Text(
        md("Punto di partenza: **M**, diaframma tutto aperto (${PhotoCalc.formatAperture(PhotoCalc.maxAperture(focal))}), **ISO 3200–6400**, " +
            "fuoco manuale su una stella luminosa con l'ingrandimento, autoscatto 2 s, **IS Off** sul treppiede. " +
            "Resta a 18 mm per il cielo più ampio e il tempo più lungo."),
        fontSize = 14.sp, lineHeight = 21.sp,
    )
}

@Composable
private fun ShutterTab(focal: Int) {
    var isOn by rememberSaveable { mutableStateOf(true) }
    var stops by rememberSaveable { mutableFloatStateOf(3f) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("Stabilizzatore (IS)", modifier = Modifier.weight(1f), fontSize = 15.sp)
        Switch(checked = isOn, onCheckedChange = { isOn = it })
    }
    if (isOn) {
        LabeledSlider("Guadagno IS prudente", PhotoCalc.formatDecimal(stops.toDouble(), 1) + " stop", stops, 0f..4.5f, steps = 8) {
            stops = (it * 2).roundToInt() / 2f
        }
    }
    StatCard(
        "Tempo minimo contro il micromosso",
        PhotoCalc.formatShutter(PhotoCalc.minShutter(focal, isOn, stops.toDouble())),
        Modifier.fillMaxWidth(), note = "Vale per soggetti fermi. Se il soggetto si muove conta lui:", highlight = true,
    )
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.large)) {
        val rows = listOf(
            "Persona che cammina" to "1/250 s", "Bambini che corrono" to "1/500 s", "Sport, calcio" to "1/1000 s",
            "Uccelli in volo" to "1/2000 s", "Panning auto o bici" to "1/30–1/125 s", "Acqua setosa (treppiede)" to "1/2–2 s",
        )
        rows.forEachIndexed { i, (s, t) ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp)) {
                Text(s, modifier = Modifier.weight(1f), fontSize = 14.sp)
                Text(t, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
            if (i < rows.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
private fun DofTab(focal: Int, n: Double) {
    var pos by rememberSaveable { mutableFloatStateOf(55f) }
    val dist = PhotoCalc.distanceFromSlider(pos)
    val d = PhotoCalc.dof(focal, n, dist)
    LabeledSlider("Distanza dal soggetto", PhotoCalc.formatMeters(dist), pos, 0f..100f) { pos = it }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StatCard("Nitido da", PhotoCalc.formatMeters(d.nearM), Modifier.weight(1f))
        StatCard("Nitido fino a", PhotoCalc.formatMeters(d.farM), Modifier.weight(1f))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StatCard("Profondità di campo", PhotoCalc.formatMeters(d.totalM), Modifier.weight(1f))
        StatCard("Iperfocale", PhotoCalc.formatMeters(d.hyperfocalM), Modifier.weight(1f), highlight = true)
    }
    Text(
        "Metti a fuoco sull'iperfocale e sarà nitido tutto da metà di quella distanza all'infinito. Cerchio di confusione APS-C: 0,019 mm.",
        fontSize = 14.sp, lineHeight = 21.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GoldenTab(vm: AppViewModel) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var dateEpochDay by rememberSaveable { mutableStateOf(LocalDate.now().toEpochDay()) }
    val date = LocalDate.ofEpochDay(dateEpochDay)
    var showPicker by remember { mutableStateOf(false) }
    var gpsMsg by remember { mutableStateOf("") }
    var latText by remember(settings.lat) { mutableStateOf(settings.lat.toString()) }
    var lonText by remember(settings.lon) { mutableStateOf(settings.lon.toString()) }

    fun saveLocation(loc: Location?) {
        if (loc == null) { gpsMsg = "Posizione non disponibile: esci all'aperto e riprova, oppure scegli una città."; return }
        val lat = (loc.latitude * 100).roundToInt() / 100.0
        val lon = (loc.longitude * 100).roundToInt() / 100.0
        vm.updateSettings { it.copy(lat = lat, lon = lon, placeName = "Posizione GPS") }
        gpsMsg = "Posizione aggiornata."
    }
    val locLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            gpsMsg = "Cerco la posizione…"
            findLocation(context) { saveLocation(it) }
        } else {
            gpsMsg = "Senza permesso di posizione puoi scegliere una città o scrivere le coordinate."
        }
    }

    Text(
        "${settings.placeName} · ${PhotoCalc.formatDecimal(settings.lat, 2)}, ${PhotoCalc.formatDecimal(settings.lon, 2)}",
        fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(onClick = {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                gpsMsg = "Cerco la posizione…"; findLocation(context) { saveLocation(it) }
            } else locLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
        }) {
            Icon(Icons.Filled.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Usa GPS")
        }
        OutlinedButton(onClick = { showPicker = true }) {
            Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(date.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ITALIAN)))
        }
    }
    if (gpsMsg.isNotBlank()) Text(gpsMsg, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (c in SunCalc.CITIES) PillChip(c.name, settings.placeName == c.name) {
            vm.updateSettings { it.copy(lat = c.lat, lon = c.lon, placeName = c.name) }
            gpsMsg = ""
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(latText, { latText = it }, label = { Text("Latitudine") }, singleLine = true, modifier = Modifier.weight(1f),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
        OutlinedTextField(lonText, { lonText = it }, label = { Text("Longitudine") }, singleLine = true, modifier = Modifier.weight(1f),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
    }
    val parsedLat = latText.replace(',', '.').toDoubleOrNull()
    val parsedLon = lonText.replace(',', '.').toDoubleOrNull()
    val canApply = parsedLat != null && parsedLon != null && parsedLat in -90.0..90.0 && parsedLon in -180.0..180.0 &&
        (parsedLat != settings.lat || parsedLon != settings.lon)
    if (canApply) {
        TextButton(onClick = { vm.updateSettings { it.copy(lat = parsedLat!!, lon = parsedLon!!, placeName = "Coordinate") } }) {
            Text("Usa queste coordinate")
        }
    }

    val t = SunCalc.times(settings.lat, settings.lon, date)
    val dark = LocalIsDark.current
    val blue = blueHourColor(dark)
    val sun = sunColor(dark)
    val gold = if (dark) MaterialTheme.colorScheme.primary else Color(0xFF8A5A00)
    SunCard("Mattino", listOf(
        Triple("Ora blu", range(t.blueMorningStart, t.goldenMorningStart), blue),
        Triple("Ora d'oro", range(t.goldenMorningStart, t.goldenMorningEnd), gold),
        Triple("Alba", fmt(t.sunrise), sun),
    ))
    SunCard("Sera", listOf(
        Triple("Tramonto", fmt(t.sunset), sun),
        Triple("Ora d'oro", range(t.goldenEveningStart, t.goldenEveningEnd), gold),
        Triple("Ora blu", range(t.goldenEveningEnd, t.blueEveningEnd), blue),
    ))
    Text("Calcolo astronomico offline: precisione di 1-2 minuti, senza contare montagne all'orizzonte.",
        color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)

    if (showPicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = date.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { dateEpochDay = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay() }
                    showPicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showPicker = false }) { Text("Annulla") } },
        ) { DatePicker(state = state) }
    }
}

private val HM = DateTimeFormatter.ofPattern("HH:mm")
private fun fmt(t: LocalTime?) = t?.format(HM) ?: "—"
private fun range(a: LocalTime?, b: LocalTime?) = if (a == null && b == null) "—" else "${fmt(a)} – ${fmt(b)}"

@Composable
private fun SunCard(title: String, rows: List<Triple<String, String, Color>>) {
    Column(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.large).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SectionLabel(title)
        for ((label, value, color) in rows) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).background(color, CircleShape))
                Spacer(Modifier.width(10.dp))
                Text(label, modifier = Modifier.weight(1f), fontSize = 15.sp)
                Text(value, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }
    }
}

@SuppressLint("MissingPermission")
private fun findLocation(context: Context, onResult: (Location?) -> Unit) {
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    val providers = lm.getProviders(true)
    val last = providers.mapNotNull { p -> runCatching { lm.getLastKnownLocation(p) }.getOrNull() }.maxByOrNull { it.time }
    val fresh = last != null && System.currentTimeMillis() - last.time < 30 * 60 * 1000
    if (fresh || Build.VERSION.SDK_INT < Build.VERSION_CODES.R) { onResult(last); return }
    val provider = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER, LocationManager.PASSIVE_PROVIDER)
        .firstOrNull { it in providers }
    if (provider == null) { onResult(last); return }
    try {
        lm.getCurrentLocation(provider, null, ContextCompat.getMainExecutor(context)) { loc -> onResult(loc ?: last) }
    } catch (e: Exception) {
        onResult(last)
    }
}

@Composable
fun PillChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, fontWeight = FontWeight.SemiBold) },
        shape = CircleShape,
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
        ),
    )
}

@Composable
fun LabeledSlider(label: String, value: String, current: Float, range: ClosedFloatingPointRange<Float>, steps: Int = 0, onChange: (Float) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth()) {
            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, modifier = Modifier.weight(1f))
            Text(value, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }
        Slider(value = current, onValueChange = onChange, valueRange = range, steps = steps)
    }
}
