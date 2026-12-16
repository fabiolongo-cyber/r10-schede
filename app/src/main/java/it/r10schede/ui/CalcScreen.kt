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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.r10schede.AppViewModel
import it.r10schede.Screen
import it.r10schede.calc.PhotoCalc
import it.r10schede.calc.SunCalc
import it.r10schede.calc.TimeLapseCalc
import androidx.compose.foundation.clickable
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

private val TABS = listOf("Stelle senza scie", "Foto non mosse", "Zona nitida", "Time-lapse")

/** Guida di ogni scheda, in CALC_GUIDES. */
private val TAB_GUIDE = listOf(0, 3, 4, 5)

@Composable
fun CalcScreen(vm: AppViewModel, screen: Screen.Calc) {
    var tab by rememberSaveable { mutableIntStateOf(screen.tab.coerceIn(0, TABS.lastIndex)) }
    var focal by rememberSaveable { mutableIntStateOf(18) }
    var aperture by rememberSaveable { mutableDoubleStateOf(3.5) }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Calcoli di scatto", onBack = { vm.back() })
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
            val t = tab.coerceIn(0, TABS.lastIndex)
            ToolGuide(CALC_GUIDES[TAB_GUIDE[t]])
            if (t != 3) {
                LabeledSlider("Focale", "$focal mm", focal.toFloat(), PhotoCalc.MIN_FOCAL.toFloat()..PhotoCalc.MAX_FOCAL.toFloat()) {
                    focal = it.roundToInt()
                    aperture = aperture.coerceAtLeast(PhotoCalc.maxAperture(focal))
                }
            }
            if (t == 0 || t == 2) {
                val effective = aperture.coerceAtLeast(PhotoCalc.maxAperture(focal))
                Text("Diaframma", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (a in PhotoCalc.aperturesFor(focal)) PillChip(PhotoCalc.formatAperture(a), a == effective) { aperture = a }
                }
            }
            val n = aperture.coerceAtLeast(PhotoCalc.maxAperture(focal))
            when (t) {
                0 -> StarsTab(focal, n)
                1 -> ShutterTab(focal)
                2 -> DofTab(focal, n)
                else -> TimeLapseTab()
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

@Composable
private fun TimeLapseTab() {
    var fromClip by rememberSaveable { mutableStateOf(false) }
    var duration by rememberSaveable { mutableIntStateOf(60) }
    var clip by rememberSaveable { mutableIntStateOf(10) }
    var interval by rememberSaveable { mutableIntStateOf(5) }
    var fps by rememberSaveable { mutableIntStateOf(25) }
    var format by rememberSaveable { mutableStateOf(TimeLapseCalc.Format.CRAW) }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PillChip("Parto dalla durata della ripresa", !fromClip) { fromClip = false }
        PillChip("Parto dal video", fromClip) { fromClip = true }
    }
    if (!fromClip) {
        Text("Durata della ripresa", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (m in listOf(10, 20, 30, 45, 60, 90, 120, 180, 240)) PillChip(TimeLapseCalc.formatDuration(m * 60.0), duration == m) { duration = m }
        }
    } else {
        Text("Lunghezza del video", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (s in listOf(5, 10, 15, 20, 30, 45, 60)) PillChip("$s s", clip == s) { clip = s }
        }
    }
    Text("Intervallo tra gli scatti", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (s in listOf(1, 2, 3, 5, 10, 15, 20, 30)) PillChip("$s s", interval == s) { interval = s }
    }
    Text("Fotogrammi al secondo e formato", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (f in listOf(24, 25, 30)) PillChip("$f fps", fps == f) { fps = f }
        for (f in TimeLapseCalc.Format.entries) PillChip(f.label, format == f) { format = f }
    }

    val i = interval.toDouble()
    val shots = if (fromClip) TimeLapseCalc.shotsForClip(clip.toDouble(), fps) else TimeLapseCalc.shots(duration.toDouble(), i)
    val minutes = if (fromClip) TimeLapseCalc.durationMin(shots, i) else duration.toDouble()
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StatCard("Scatti", "$shots", Modifier.weight(1f), highlight = true)
        if (fromClip) StatCard("Durata ripresa", TimeLapseCalc.formatDuration(minutes * 60), Modifier.weight(1f), highlight = true)
        else StatCard("Video finale", TimeLapseCalc.formatClip(TimeLapseCalc.clipSeconds(shots, fps)), Modifier.weight(1f), highlight = true, note = "minuti:secondi")
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StatCard("Memoria", PhotoCalc.formatDecimal(TimeLapseCalc.memoryGb(shots, format), 1) + " GB", Modifier.weight(1f), note = "circa, in ${format.label}")
        StatCard("Posa massima", PhotoCalc.formatShutter(TimeLapseCalc.maxShutter(i)), Modifier.weight(1f), note = "per non saltare scatti")
    }
    Text(
        "Il tempo nel video scorre ${TimeLapseCalc.speedUp(i, fps)} volte più veloce: 1 minuto reale dura " +
            PhotoCalc.formatDecimal(60.0 / TimeLapseCalc.speedUp(i, fps), 1) + " s nel video.",
        fontSize = 14.sp, lineHeight = 21.sp,
    )
    if (shots > 400) {
        Text(
            "Oltre 400 scatti: carica bene la batteria e portane una di scorta, la ripresa potrebbe esaurirla.",
            fontSize = 13.sp, color = MaterialTheme.colorScheme.error,
        )
    }

    SectionLabel("Intervallo consigliato")
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.large)) {
        TimeLapseCalc.PRESETS.forEachIndexed { idx, p ->
            Row(
                Modifier.fillMaxWidth().clickable { interval = p.interval }.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(p.subject, fontSize = 14.sp, fontWeight = if (interval == p.interval) FontWeight.Bold else FontWeight.Normal)
                    Text(p.note, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text("${p.interval} s", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
            if (idx < TimeLapseCalc.PRESETS.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GoldenTab(vm: AppViewModel) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    var dateEpochDay by rememberSaveable { mutableStateOf(LocalDate.now().toEpochDay()) }
    val date = LocalDate.ofEpochDay(dateEpochDay)
    var showPicker by remember { mutableStateOf(false) }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Giorno", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        OutlinedButton(onClick = { showPicker = true }) {
            Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(date.format(DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.ITALIAN)))
        }
    }
    if (date != LocalDate.now()) {
        TextButton(onClick = { dateEpochDay = LocalDate.now().toEpochDay() }, modifier = Modifier.fillMaxWidth()) { Text("Torna a oggi") }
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
fun findLocation(context: Context, onResult: (Location?) -> Unit) {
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
