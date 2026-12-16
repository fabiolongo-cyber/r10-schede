package it.r10schede.ui

import android.Manifest
import android.content.pm.ActivityInfo
import android.hardware.GeomagneticField
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.r10schede.AppViewModel
import it.r10schede.SatUi
import it.r10schede.Screen
import it.r10schede.calc.NightSky
import it.r10schede.calc.Planets
import it.r10schede.calc.SatPasses
import it.r10schede.calc.SkyChart
import it.r10schede.calc.StarCatalog
import it.r10schede.calc.SunMoon
import it.r10schede.calc.Tle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.tan

private val V_HM = DateTimeFormatter.ofPattern("HH:mm")
private val V_DHM = DateTimeFormatter.ofPattern("EEE d, HH:mm", java.util.Locale.ITALIAN)
private val PLANE = SkyChart.galacticPlane(4)
private val SKY_BG = Color(0xFF060A14)
private val LINE_BLUE = Color(0xFF5C8DFF)
private val HORIZON = Color(0xFF8BC34A)
private val TRACK = Color(0xFFFFA726)
private val TARGET = Color(0xFFFF4081)

private enum class Kind { SUN, MOON, PLANET, CORE, DEEP, STAR }

private data class SkyObject(val id: String, val label: String, val kind: Kind, val az: Double, val alt: Double, val mag: Double, val color: Color)

private class SkyScene(
    val stars: List<StarCatalog.Star>,
    val starVec: Array<DoubleArray>,
    val starPos: Array<SunMoon.Position>,
    val segments: List<Pair<Int, Int>>,
    val constellations: List<Pair<String, SunMoon.Position>>,
    val plane: List<SunMoon.Position>,
    val objects: List<SkyObject>,
)

/** Percorso di sole e luna nella giornata mostrata, con alba, tramonto, sorgere e tramonto della luna. */
private class DayPaths(val sun: List<SkyChart.PathPoint>, val moon: List<SkyChart.PathPoint>, val info: SunMoon.DayInfo)

private val SUN_PATH = Color(0xFFFFCA28)
private val MOON_PATH = Color(0xFFCFD8DC)
private val V_DAY = DateTimeFormatter.ofPattern("d MMMM", java.util.Locale.ITALIAN)

private fun DrawScope.drawDayPaths(paths: DayPaths, measurer: TextMeasurer, d: Float, map: (Double, Double) -> Offset?) {
    drawBodyPath(paths.sun, SUN_PATH, measurer, d, map)
    drawBodyPath(paths.moon, MOON_PATH, measurer, d, map)
    val events = listOf(
        Triple(paths.info.sunrise, "Alba", SUN_PATH),
        Triple(paths.info.sunset, "Tramonto", SUN_PATH),
        Triple(paths.info.moonrise, "Sorge la Luna", MOON_PATH),
        Triple(paths.info.moonset, "Tramonta la Luna", MOON_PATH),
    )
    for ((ev, name, color) in events) {
        if (ev == null) continue
        val o = map(ev.azimuth, 0.0) ?: continue
        drawCircle(color, radius = 6f * d, center = o)
        drawCircle(Color.Black.copy(alpha = 0.6f), radius = 6f * d, center = o, style = Stroke(1.2f * d))
        text(measurer, "$name ${ev.time.format(V_HM)}", o.x, o.y + 8 * d, label(measurer, 12f, color, bold = true), centered = true)
    }
}

/** Linea del percorso (solo sopra l'orizzonte) con l'ora segnata a ogni ora piena. */
private fun DrawScope.drawBodyPath(points: List<SkyChart.PathPoint>, color: Color, measurer: TextMeasurer, d: Float, map: (Double, Double) -> Offset?) {
    val path = Path()
    var open = false
    for (p in points) {
        val o = if (p.altitude > -1) map(p.azimuth, p.altitude) else null
        if (o == null) { open = false; continue }
        if (open) path.lineTo(o.x, o.y) else { path.moveTo(o.x, o.y); open = true }
    }
    drawPath(path, color.copy(alpha = 0.85f), style = Stroke(width = 2f * d, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f * d, 5f * d))))
    for (p in points) {
        if (p.time.minute != 0 || p.altitude < 1) continue
        val o = map(p.azimuth, p.altitude) ?: continue
        drawCircle(color, radius = 2.5f * d, center = o)
        text(measurer, "${p.time.hour}", o.x + 4 * d, o.y - 14 * d, label(measurer, 10f, color))
    }
}

private class SatTrack(val id: String, val name: String, val pass: SatPasses.Pass, val points: List<SatPasses.Point>)

/** Oggetto da trovare, con la posizione all'istante mostrato. */
private data class Target(val id: String, val label: String, val az: Double, val alt: Double, val note: String?)

private fun buildScene(
    stars: List<StarCatalog.Star>,
    segments: List<Pair<Int, Int>>,
    members: List<Pair<StarCatalog.Constellation, List<Int>>>,
    t: Instant, lat: Double, lon: Double,
): SkyScene {
    val pos = SkyChart.starPositions(stars, t, lat, lon)
    val vec = Array(pos.size) { SkyChart.vector(pos[it].azimuth, pos[it].altitude) }
    val labels = members.mapNotNull { (c, ids) ->
        if (ids.size < 2) return@mapNotNull null
        val v = DoubleArray(3)
        for (i in ids) { v[0] += vec[i][0]; v[1] += vec[i][1]; v[2] += vec[i][2] }
        c.name to SkyChart.direction(v)
    }
    val objects = ArrayList<SkyObject>()
    val sun = SunMoon.sunPosition(t, lat, lon)
    objects += SkyObject("sun", "Sole", Kind.SUN, sun.azimuth, sun.altitude, -26.7, Color(0xFFFFD54F))
    val moon = SunMoon.moonPosition(t, lat, lon)
    val fraction = SunMoon.moonIllumination(t).fraction
    objects += SkyObject("moon", "Luna ${(fraction * 100).roundToInt()}%", Kind.MOON, moon.azimuth, moon.altitude, -10.0, Color(0xFFECEFF1))
    for (p in Planets.Planet.entries) {
        val ps = Planets.position(p, t, lat, lon)
        objects += SkyObject("planet:${p.name}", p.label, Kind.PLANET, ps.azimuth, ps.altitude, Planets.state(p, t).magnitude, planetColor(p, true))
    }
    val core = NightSky.corePosition(t, lat, lon)
    objects += SkyObject("core", "Centro della Via Lattea", Kind.CORE, core.azimuth, core.altitude, 4.0, Color(0xFFB3C7FF))
    for (d in StarCatalog.DEEP_SKY) {
        val dp = SunMoon.horizontal(d.ra, d.dec, t, lat, lon)
        objects += SkyObject("deep:${d.name}", d.name, Kind.DEEP, dp.azimuth, dp.altitude, d.mag, Color(0xFFCE93D8))
    }
    val seen = HashSet<String>()
    stars.forEachIndexed { i, s ->
        val name = StarCatalog.NAMES[s.key] ?: return@forEachIndexed
        if (seen.add(s.key)) objects += SkyObject("star:${s.key}", name, Kind.STAR, pos[i].azimuth, pos[i].altitude, s.mag, Color.White)
    }
    return SkyScene(stars, vec, pos, segments, labels, PLANE.map { SunMoon.horizontal(it[0], it[1], t, lat, lon) }, objects)
}

private fun shortName(p: SatPasses.Pass) = when (p.catalog) {
    SatPasses.ISS -> "ISS"
    SatPasses.TIANGONG -> "Tiangong"
    SatPasses.HUBBLE -> "Hubble"
    else -> p.name.trim().take(14)
}

private fun passId(p: SatPasses.Pass) = "sat:${p.catalog}:${p.start.time.epochSecond}"

/** Punto del percorso all'istante [t]: prima del passaggio il punto in cui appare, dopo quello in cui sparisce. */
private fun trackPoint(track: SatTrack, t: Instant): SatPasses.Point {
    val pass = track.pass
    if (t.isBefore(pass.start.time)) return pass.start
    if (t.isAfter(pass.end.time)) return pass.end
    return track.points.minByOrNull { abs(Duration.between(it.time, t).seconds) } ?: pass.max
}

private fun guidanceText(pose: SkyChart.Pose, target: Target): String {
    val cam = pose.camera()
    val sep = SkyChart.separation(cam.azimuth, cam.altitude, target.az, target.alt)
    if (sep < 3) return "Ci sei: è al centro del mirino."
    val parts = ArrayList<String>()
    val dAz = SkyChart.azimuthDelta(cam.azimuth, target.az)
    val dAlt = target.alt - cam.altitude
    if (abs(dAz) >= 3 && cam.altitude < 80) parts += (if (dAz > 0) "gira a destra di " else "gira a sinistra di ") + "${abs(dAz).roundToInt()}°"
    if (abs(dAlt) >= 3) parts += (if (dAlt > 0) "alza di " else "abbassa di ") + "${abs(dAlt).roundToInt()}°"
    if (parts.isEmpty()) parts += "sei a ${sep.roundToInt()}°"
    return parts.joinToString(" e ").replaceFirstChar { it.uppercase() }
}

@Composable
fun SkyViewScreen(vm: AppViewModel, screen: Screen.SkyView) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val lat = settings.lat
    val lon = settings.lon

    // il mirino funziona solo in verticale: si blocca la rotazione finché la schermata è aperta
    DisposableEffect(Unit) {
        val activity = context.findActivity()
        val previous = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        onDispose { activity?.requestedOrientation = previous }
    }

    var mode by rememberSaveable { mutableIntStateOf(0) }
    var offsetMin by rememberSaveable { mutableIntStateOf(0) }
    var targetId by rememberSaveable { mutableStateOf(screen.target) }
    var cameraOn by rememberSaveable { mutableStateOf(true) }
    var frameFocal by rememberSaveable { mutableIntStateOf(18) }
    var northUp by rememberSaveable { mutableStateOf(false) }
    var showHelp by remember { mutableStateOf(false) }
    var granted by remember { mutableStateOf(vm.hasCameraPermission()) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }

    LaunchedEffect(Unit) { vm.loadSatellites(force = false) }
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(Unit) {
        while (true) { delay(5_000); now = Instant.now() }
    }
    val t = now.plusSeconds(offsetMin * 60L)

    val stars by produceState<List<StarCatalog.Star>?>(null) { value = withContext(Dispatchers.IO) { runCatching { vm.stars() }.getOrDefault(emptyList()) } }
    val starList = stars
    val segments = remember(starList) { starList?.let { StarCatalog.segments(it) } ?: emptyList() }
    val members = remember(starList) { starList?.let { StarCatalog.members(it) } ?: emptyList() }
    val scene = remember(starList, t, lat, lon) { starList?.let { buildScene(it, segments, members, t, lat, lon) } }

    val sat = vm.satUi as? SatUi.Ready
    val passes = remember(sat, now) {
        sat?.passes?.filter { it.end.time.isAfter(now) && it.start.time.isBefore(now.plusSeconds(24 * 3600L)) }?.take(8) ?: emptyList()
    }
    val tleByCatalog: Map<Int, Tle> = remember(sat) { sat?.satellites?.associateBy { it.catalog } ?: emptyMap() }
    val tracks = remember(passes, targetId, t, lat, lon, tleByCatalog) {
        passes.filter { p ->
            passId(p) == targetId ||
                (!t.isBefore(p.start.time.minusSeconds(180)) && !t.isAfter(p.end.time.plusSeconds(180)))
        }.mapNotNull { p ->
            val tle = tleByCatalog[p.catalog] ?: return@mapNotNull null
            SatTrack(passId(p), shortName(p), p, SatPasses.track(tle, p, lat, lon))
        }
    }

    val zone = remember { ZoneId.systemDefault() }
    var pathsOn by rememberSaveable { mutableStateOf(true) }
    val day = t.atZone(zone).toLocalDate()
    val paths = remember(day, lat, lon) {
        DayPaths(
            SkyChart.dayPath(day, zone) { SunMoon.sunPosition(it, lat, lon) },
            SkyChart.dayPath(day, zone) { SunMoon.moonPosition(it, lat, lon) },
            SunMoon.day(lat, lon, day, zone),
        )
    }
    val target: Target? = remember(targetId, scene, tracks, t, paths) {
        val id = targetId ?: return@remember null
        if (id.startsWith("event:")) {
            val (ev, name, verb) = when (id) {
                "event:sunrise" -> Triple(paths.info.sunrise, "Alba", "Il sole sorge qui")
                "event:sunset" -> Triple(paths.info.sunset, "Tramonto", "Il sole tramonta qui")
                "event:moonrise" -> Triple(paths.info.moonrise, "Sorgere della Luna", "La luna sorge qui")
                else -> Triple(paths.info.moonset, "Tramonto della Luna", "La luna tramonta qui")
            }
            if (ev == null) return@remember null
            Target(id, name, ev.azimuth, 0.0, "$verb alle ${ev.time.format(V_HM)} del ${ev.time.format(V_DAY)}")
        } else if (id.startsWith("sat:")) {
            val tr = tracks.firstOrNull { it.id == id } ?: return@remember null
            val pt = trackPoint(tr, t)
            val pass = tr.pass
            val note = when {
                t.isBefore(pass.start.time) -> "Appare qui alle ${pass.start.time.atZone(zone).format(V_HM)}"
                t.isAfter(pass.end.time) -> "Passaggio finito"
                else -> "In transito: più alto alle ${pass.max.time.atZone(zone).format(V_HM)} (${pass.max.elevation.roundToInt()}°)"
            }
            Target(id, tr.name, pt.azimuth, pt.elevation, note)
        } else {
            val o = scene?.objects?.firstOrNull { it.id == id } ?: return@remember null
            Target(id, o.label, o.az, o.alt, if (o.alt < 0) "Ora è sotto l'orizzonte" else null)
        }
    }

    val orientation = rememberOrientation()
    val hasSensor = remember {
        (context.getSystemService(android.content.Context.SENSOR_SERVICE) as? android.hardware.SensorManager)
            ?.getDefaultSensor(android.hardware.Sensor.TYPE_ROTATION_VECTOR) != null
    }
    val declination = remember(lat, lon) { GeomagneticField(lat.toFloat(), lon.toFloat(), 0f, System.currentTimeMillis()).declination.toDouble() }
    val northOffset = declination + vm.skyCorrection
    val optics = remember { backCameraOptics(context) }
    val measurer = rememberTextMeasurer(cacheSize = 160)

    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ScreenHeader("Trova nel cielo", onBack = { vm.back() }, modifier = Modifier.weight(1f))
            IconButton(onClick = { showHelp = true }) { Icon(Icons.Filled.Info, contentDescription = "Guida") }
        }
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PillChip("Mirino", mode == 0) { mode = 0 }
            PillChip("Mappa del cielo", mode == 1) { mode = 1 }
            PillChip("Percorso sole e luna", pathsOn) { pathsOn = !pathsOn }
            if (mode == 0) {
                PillChip("Immagine dal vivo", cameraOn && granted) {
                    if (!granted) { cameraOn = true; launcher.launch(Manifest.permission.CAMERA) } else cameraOn = !cameraOn
                }
                for (f in listOf(18, 35, 50, 150)) PillChip("R10 $f mm", frameFocal == f) { frameFocal = if (frameFocal == f) 0 else f }
            } else {
                PillChip("Nord in alto", northUp) { northUp = !northUp }
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth().background(SKY_BG)) {
            val showCamera = mode == 0 && cameraOn && granted
            if (showCamera) SkyCameraPreview(Modifier.fillMaxSize())
            val sc = scene
            if (sc != null) {
                Canvas(Modifier.fillMaxSize()) {
                    val reading = orientation.value
                    if (mode == 0) {
                        if (reading == null) return@Canvas
                        val pose = SkyChart.Pose(reading.matrix, northOffset)
                        val f = if (showCamera && optics != null) {
                            SkyChart.previewFocalPx(size.width.toDouble(), size.height.toDouble(), optics.focalMm, optics.sensorLongMm, optics.sensorShortMm)
                        } else size.height / 2.0 / tan(Math.toRadians(32.0))
                        drawViewfinder(sc, tracks, target, pose, f, frameFocal, measurer, zone, dimSky = showCamera, paths = paths.takeIf { pathsOn })
                    } else {
                        val pose = reading?.let { SkyChart.Pose(it.matrix, northOffset) }
                        val up = if (northUp || pose == null) 0.0 else pose.heading()
                        drawDome(sc, tracks, target, pose, up, measurer, zone, paths = paths.takeIf { pathsOn })
                    }
                }
            }
            if (mode == 0 && !hasSensor) {
                Text(
                    "Questo telefono non ha i sensori di orientamento necessari per il mirino: usa la Mappa.",
                    color = Color.White, modifier = Modifier.align(Alignment.Center).padding(24.dp),
                )
            }
        }

        BottomPanel(
            vm = vm, target = target, orientation = orientation, northOffset = northOffset,
            t = t, offsetMin = offsetMin, onOffset = { offsetMin = it }, zone = zone,
            chips = targetChips(scene, passes, zone, paths.info), targetId = targetId,
            onTarget = { id ->
                targetId = if (targetId == id) null else id
                // per un passaggio di satellite si porta l'orario a poco prima che appaia
                passes.firstOrNull { passId(it) == id }?.let { p ->
                    val min = Duration.between(Instant.now(), p.start.time).toMinutes() - 1
                    offsetMin = min.coerceIn(0L, 1440L).toInt()
                }
            },
            loadingSatellites = vm.satUi is SatUi.Loading,
        )
    }

    if (showHelp) {
        AlertDialog(
            onDismissRequest = { showHelp = false },
            confirmButton = { TextButton(onClick = { showHelp = false }) { Text("Chiudi") } },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) { ToolGuide(SKYVIEW_GUIDE) } },
        )
    }
}

/** Oggetti da trovare: luna, pianeti, Via Lattea, prossimi passaggi, stelle note sopra l'orizzonte, sole. */
private fun targetChips(scene: SkyScene?, passes: List<SatPasses.Pass>, zone: ZoneId, info: SunMoon.DayInfo): List<Pair<String, String>> {
    if (scene == null) return emptyList()
    val out = ArrayList<Pair<String, String>>()
    val byId = scene.objects.associateBy { it.id }
    byId["moon"]?.let { out += it.id to "Luna" }
    info.sunrise?.let { out += "event:sunrise" to "Alba ${it.time.format(V_HM)}" }
    info.sunset?.let { out += "event:sunset" to "Tramonto ${it.time.format(V_HM)}" }
    info.moonrise?.let { out += "event:moonrise" to "Sorge la Luna ${it.time.format(V_HM)}" }
    info.moonset?.let { out += "event:moonset" to "Tramonta la Luna ${it.time.format(V_HM)}" }
    scene.objects.filter { it.kind == Kind.PLANET }.sortedByDescending { it.alt > 0 }.forEach { out += it.id to it.label }
    out += "core" to "Via Lattea"
    for (p in passes) out += passId(p) to "${shortName(p)} ${p.start.time.atZone(zone).format(V_HM)}"
    scene.objects.filter { it.kind == Kind.DEEP && it.alt > 0 }.forEach { out += it.id to it.label }
    scene.objects.filter { it.kind == Kind.STAR && it.alt > 5 }.sortedBy { it.mag }.take(14).forEach { out += it.id to it.label }
    out += "sun" to "Sole"
    return out
}

@Composable
private fun BottomPanel(
    vm: AppViewModel,
    target: Target?,
    orientation: State<OrientationReading?>,
    northOffset: Double,
    t: Instant,
    offsetMin: Int,
    onOffset: (Int) -> Unit,
    zone: ZoneId,
    chips: List<Pair<String, String>>,
    targetId: String?,
    onTarget: (String) -> Unit,
    loadingSatellites: Boolean,
) {
    val haptic = LocalHapticFeedback.current
    val guidance by remember(target, northOffset) {
        derivedStateOf { orientation.value?.let { r -> target?.let { guidanceText(SkyChart.Pose(r.matrix, northOffset), it) } } }
    }
    val pointing by remember(northOffset) {
        derivedStateOf {
            orientation.value?.let { r ->
                val cam = SkyChart.Pose(r.matrix, northOffset).camera()
                if (cam.altitude < -60) "Telefono in piano: sollevalo e punta la fotocamera verso il cielo"
                else "Stai puntando verso ${SunMoon.cardinal(cam.azimuth)}, ${cam.altitude.roundToInt()}° " +
                    if (cam.altitude >= 0) "sopra l'orizzonte" else "sotto l'orizzonte"
            }
        }
    }
    val unreliable by remember { derivedStateOf { orientation.value?.unreliable == true } }
    val aligned by remember(target, northOffset) {
        derivedStateOf {
            val r = orientation.value
            if (r == null || target == null) false
            else {
                val cam = SkyChart.Pose(r.matrix, northOffset).camera()
                SkyChart.separation(cam.azimuth, cam.altitude, target.az, target.alt) < 3
            }
        }
    }
    LaunchedEffect(aligned) { if (aligned) haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
    val canAlign by remember(target, northOffset) {
        derivedStateOf {
            val r = orientation.value
            if (r == null || target == null || target.alt < 2) false
            else {
                val cam = SkyChart.Pose(r.matrix, northOffset).camera()
                val sep = SkyChart.separation(cam.azimuth, cam.altitude, target.az, target.alt)
                sep in 1.5..25.0
            }
        }
    }

    Column(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (target != null) {
            Text(
                "${target.label} · verso ${SunMoon.cardinal(target.az)}, ${target.alt.roundToInt()}° di altezza",
                fontWeight = FontWeight.Bold, fontSize = 15.sp,
            )
            target.note?.let { Text(it, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            guidance?.let { Text(it, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary) }
        } else {
            pointing?.let { Text(it, fontSize = 14.sp) }
            Text("Scegli qui sotto cosa vuoi trovare.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (unreliable) {
            Text("Bussola poco precisa: muovi il telefono disegnando un 8 nell'aria.", fontSize = 13.sp, color = MaterialTheme.colorScheme.error)
        }
        if (canAlign || vm.skyCorrection != 0.0) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (canAlign && target != null) {
                    OutlinedButton(onClick = {
                        orientation.value?.let { r ->
                            val cam = SkyChart.Pose(r.matrix, northOffset).camera()
                            val delta = SkyChart.azimuthDelta(cam.azimuth, target.az)
                            vm.skyCorrection = ((vm.skyCorrection + delta + 540) % 360) - 180
                        }
                    }) { Text("È al centro: allinea") }
                }
                if (vm.skyCorrection != 0.0) {
                    val c = vm.skyCorrection.roundToInt()
                    Text("Correzione ${if (c > 0) "+" else ""}$c°", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = { vm.skyCorrection = 0.0 }) { Text("Azzera") }
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (offsetMin == 0) "Adesso" else "${t.atZone(zone).format(V_DHM)} (tra ${offsetMin / 60} h ${offsetMin % 60} min)",
                fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f),
            )
            if (offsetMin != 0) TextButton(onClick = { onOffset(0) }) { Text("Adesso") }
        }
        Slider(
            value = offsetMin.toFloat(),
            onValueChange = { onOffset(((it / 5).roundToInt() * 5).coerceIn(0, 1440)) },
            valueRange = 0f..1440f,
        )
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((id, label) in chips) PillChip(label, id == targetId) { onTarget(id) }
            if (loadingSatellites) Text("Carico i satelliti…", fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

// ------------------------------------------------------------------ disegno

private fun label(measurer: TextMeasurer, size: Float, color: Color, bold: Boolean = false, italic: Boolean = false) = TextStyle(
    color = color, fontSize = size.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
    fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
)

private fun DrawScope.text(measurer: TextMeasurer, s: String, x: Float, y: Float, style: TextStyle, centered: Boolean = false) {
    val layout = measurer.measure(s, style)
    val dx = if (centered) -layout.size.width / 2f else 0f
    val px = (x + dx).coerceIn(2f, maxOf(2f, size.width - layout.size.width - 2f))
    val py = y.coerceIn(2f, maxOf(2f, size.height - layout.size.height - 2f))
    // ombra scura per leggere il testo sopra l'immagine della fotocamera
    drawText(layout, color = Color.Black.copy(alpha = 0.7f), topLeft = Offset(px + 1.5f, py + 1.5f))
    drawText(layout, topLeft = Offset(px, py))
}

private fun starRadius(mag: Double, scale: Float): Float = ((5.6 - mag).coerceIn(0.6, 7.0) * scale * 0.75).toFloat()

private fun DrawScope.drawViewfinder(
    sc: SkyScene,
    tracks: List<SatTrack>,
    target: Target?,
    pose: SkyChart.Pose,
    f: Double,
    frameFocal: Int,
    measurer: TextMeasurer,
    zone: ZoneId,
    dimSky: Boolean,
    paths: DayPaths?,
) {
    val cx = size.width / 2.0
    val cy = size.height / 2.0
    val w = size.width
    val h = size.height
    val d = density
    fun projVec(v: DoubleArray) = SkyChart.project(pose.toDevice(v), f, cx, cy)
    fun proj(az: Double, alt: Double) = projVec(SkyChart.vector(az, alt))
    fun visible(p: SkyChart.ScreenPoint, m: Float = 40f) = p.front && p.x > -m && p.x < w + m && p.y > -m && p.y < h + m

    fun polyline(points: List<Pair<Double, Double>>): Path {
        val path = Path()
        var open = false
        for ((az, alt) in points) {
            val p = proj(az, alt)
            if (!p.front || abs(p.x) > 4 * w || abs(p.y) > 4 * h) { open = false; continue }
            if (open) path.lineTo(p.x, p.y) else { path.moveTo(p.x, p.y); open = true }
        }
        return path
    }

    // Via Lattea
    val band = polyline(sc.plane.map { it.azimuth to it.altitude })
    drawPath(band, Color(0xFFCFD8FF).copy(alpha = if (dimSky) 0.10f else 0.13f), style = Stroke(width = (f * 0.30).toFloat(), cap = StrokeCap.Round))
    drawPath(band, Color(0xFFCFD8FF).copy(alpha = 0.35f), style = Stroke(width = 1.2f * d, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f * d, 8f * d))))

    // orizzonte e punti cardinali
    val horizon = polyline((0..360 step 3).map { it.toDouble() to 0.0 })
    drawPath(horizon, HORIZON, style = Stroke(width = 2.5f * d))
    val names = listOf("N", "NE", "E", "SE", "S", "SO", "O", "NO")
    names.forEachIndexed { i, n ->
        val p = proj(i * 45.0, 0.0)
        if (visible(p)) text(measurer, n, p.x, p.y + 4 * d, label(measurer, 15f, HORIZON, bold = true), centered = true)
    }

    // costellazioni
    for ((a, b) in sc.segments) {
        if (sc.starPos[a].altitude < -5 && sc.starPos[b].altitude < -5) continue
        val pa = projVec(sc.starVec[a])
        val pb = projVec(sc.starVec[b])
        if (!pa.front || !pb.front) continue
        if (!visible(pa, 2 * w) || !visible(pb, 2 * w)) continue
        drawLine(LINE_BLUE.copy(alpha = 0.55f), Offset(pa.x, pa.y), Offset(pb.x, pb.y), strokeWidth = 1.3f * d)
    }
    for ((name, pos) in sc.constellations) {
        if (pos.altitude < 0) continue
        val p = proj(pos.azimuth, pos.altitude)
        if (visible(p, 0f)) text(measurer, name, p.x, p.y, label(measurer, 12f, LINE_BLUE.copy(alpha = 0.95f), italic = true), centered = true)
    }

    // stelle
    for (i in sc.stars.indices) {
        if (sc.starPos[i].altitude < 0) continue
        val p = projVec(sc.starVec[i])
        if (!visible(p, 4f)) continue
        drawCircle(Color.White, radius = starRadius(sc.stars[i].mag, d), center = Offset(p.x, p.y))
    }

    // oggetti
    for (o in sc.objects) {
        val p = proj(o.az, o.alt)
        if (!visible(p)) continue
        val alpha = if (o.alt < 0) 0.45f else 1f
        val c = Offset(p.x, p.y)
        when (o.kind) {
            Kind.SUN -> drawCircle(o.color.copy(alpha = alpha), radius = (f * 0.0047).toFloat().coerceAtLeast(9 * d), center = c)
            Kind.MOON -> drawCircle(o.color.copy(alpha = alpha), radius = (f * 0.0045).toFloat().coerceAtLeast(9 * d), center = c)
            Kind.PLANET -> {
                drawCircle(o.color.copy(alpha = alpha), radius = 5.5f * d, center = c)
                drawCircle(Color.White.copy(alpha = 0.6f * alpha), radius = 8f * d, center = c, style = Stroke(1f * d))
            }
            Kind.CORE -> drawCircle(o.color.copy(alpha = alpha), radius = 14f * d, center = c, style = Stroke(1.5f * d, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f * d, 4f * d))))
            Kind.DEEP -> drawOval(o.color.copy(alpha = alpha), topLeft = Offset(c.x - 8 * d, c.y - 5 * d), size = Size(16 * d, 10 * d), style = Stroke(1.3f * d))
            Kind.STAR -> Unit
        }
        val big = o.kind != Kind.STAR || o.mag < 1.6
        if (big || o.id == target?.id) {
            text(measurer, o.label, c.x + 10 * d, c.y - 8 * d, label(measurer, if (o.kind == Kind.STAR) 11f else 13f, o.color.copy(alpha = alpha), bold = o.kind != Kind.STAR))
        }
    }

    // percorsi di sole e luna, poi dei satelliti
    val onView: (Double, Double) -> Offset? = { az, alt -> proj(az, alt).takeIf { it.front && abs(it.x) < 4 * w && abs(it.y) < 4 * h }?.let { Offset(it.x, it.y) } }
    paths?.let { drawDayPaths(it, measurer, d, onView) }
    for (tr in tracks) drawTrack(tr, measurer, zone, d, onView)

    // riquadro della R10
    if (frameFocal > 0) {
        val (hw, hh) = SkyChart.r10Frame(frameFocal.toDouble(), f)
        drawRect(
            Color.White.copy(alpha = 0.85f),
            topLeft = Offset((cx - hw).toFloat(), (cy - hh).toFloat()),
            size = Size((2 * hw).toFloat(), (2 * hh).toFloat()),
            style = Stroke(1.5f * d, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f * d, 6f * d))),
        )
        text(measurer, "R10 · $frameFocal mm", (cx - hw).toFloat() + 6 * d, (cy - hh).toFloat() + 4 * d, label(measurer, 12f, Color.White))
    }

    // mirino centrale
    val ctr = Offset(cx.toFloat(), cy.toFloat())
    drawCircle(Color.White.copy(alpha = 0.9f), radius = 18f * d, center = ctr, style = Stroke(1.5f * d))
    drawLine(Color.White.copy(alpha = 0.9f), ctr.copy(x = ctr.x - 28 * d), ctr.copy(x = ctr.x - 10 * d), 1.5f * d)
    drawLine(Color.White.copy(alpha = 0.9f), ctr.copy(x = ctr.x + 10 * d), ctr.copy(x = ctr.x + 28 * d), 1.5f * d)

    // oggetto da trovare: cerchio se è nel mirino, altrimenti freccia sul bordo
    if (target != null) {
        val dev = pose.toDevice(SkyChart.vector(target.az, target.alt))
        val p = SkyChart.project(dev, f, cx, cy)
        val margin = 30 * d
        if (p.front && p.x in margin..(w - margin) && p.y in margin..(h - margin)) {
            drawCircle(TARGET, radius = 24f * d, center = Offset(p.x, p.y), style = Stroke(3f * d))
            text(measurer, target.label, p.x, p.y + 28 * d, label(measurer, 14f, TARGET, bold = true), centered = true)
        } else {
            val dx: Double
            val dy: Double
            if (p.front) { dx = p.x - cx; dy = p.y - cy } else { dx = dev[0]; dy = -dev[1] }
            val len = hypot(dx, dy).takeIf { it > 1e-6 } ?: 1.0
            val ux = dx / len
            val uy = if (len == 1.0 && dx == 0.0) 1.0 else dy / len
            val r = min(w, h) / 2.0 - 46 * d
            val ax = (cx + ux * r).toFloat()
            val ay = (cy + uy * r * (h / w).coerceAtMost(1.6f)).toFloat()
            val angle = Math.toDegrees(atan2(uy, ux)).toFloat()
            rotate(angle, pivot = Offset(ax, ay)) {
                val path = Path().apply {
                    moveTo(ax + 26 * d, ay)
                    lineTo(ax - 14 * d, ay - 18 * d)
                    lineTo(ax - 6 * d, ay)
                    lineTo(ax - 14 * d, ay + 18 * d)
                    close()
                }
                drawPath(path, TARGET)
            }
            text(measurer, target.label, ax, ay + 22 * d, label(measurer, 13f, TARGET, bold = true), centered = true)
        }
    }
}

private fun DrawScope.drawTrack(tr: SatTrack, measurer: TextMeasurer, zone: ZoneId, d: Float, map: (Double, Double) -> Offset?) {
    val path = Path()
    var open = false
    for (pt in tr.points) {
        val o = map(pt.azimuth, pt.elevation)
        if (o == null) { open = false; continue }
        if (open) path.lineTo(o.x, o.y) else { path.moveTo(o.x, o.y); open = true }
    }
    drawPath(path, TRACK, style = Stroke(width = 2.5f * d, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f * d, 5f * d))))
    // un segno ogni minuto, con l'orario all'inizio, al punto più alto e alla fine
    var lastMinute = -1L
    for (pt in tr.points) {
        if (pt.time.isBefore(tr.pass.start.time) || pt.time.isAfter(tr.pass.end.time)) continue
        val minute = pt.time.epochSecond / 60
        if (minute == lastMinute) continue
        lastMinute = minute
        map(pt.azimuth, pt.elevation)?.let { drawCircle(TRACK, radius = 3f * d, center = it) }
    }
    val marks = listOf(tr.pass.start to "appare", tr.pass.max to "max", tr.pass.end to "sparisce")
    for ((pt, what) in marks) {
        val o = map(pt.azimuth, pt.elevation) ?: continue
        drawCircle(TRACK, radius = 5f * d, center = o)
        text(measurer, "${tr.name} $what ${pt.time.atZone(zone).format(V_HM)}", o.x + 8 * d, o.y + 4 * d, label(measurer, 12f, TRACK, bold = true))
    }
}

private fun DrawScope.drawDome(
    sc: SkyScene,
    tracks: List<SatTrack>,
    target: Target?,
    pose: SkyChart.Pose?,
    up: Double,
    measurer: TextMeasurer,
    zone: ZoneId,
    paths: DayPaths?,
) {
    val d = density
    val cx = size.width / 2.0
    val cy = size.height / 2.0
    val radius = min(size.width, size.height) / 2.0 - 30 * d
    fun at(az: Double, alt: Double, minAlt: Double = 0.0) = SkyChart.dome(az, alt, up, cx, cy, radius, minAlt)?.let { Offset(it.first, it.second) }
    val centre = Offset(cx.toFloat(), cy.toFloat())

    drawCircle(Color(0xFF0B1630), radius = radius.toFloat(), center = centre)
    for (ring in listOf(30.0, 60.0)) {
        drawCircle(
            Color.White.copy(alpha = 0.18f), radius = (radius * (90 - ring) / 90).toFloat(), center = centre,
            style = Stroke(1f * d, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f * d, 5f * d))),
        )
    }
    drawCircle(HORIZON, radius = radius.toFloat(), center = centre, style = Stroke(2f * d))
    listOf("N", "NE", "E", "SE", "S", "SO", "O", "NO").forEachIndexed { i, n ->
        val p = SkyChart.dome(i * 45.0, 0.0, up, cx, cy, radius + 16 * d) ?: return@forEachIndexed
        text(measurer, n, p.first, p.second - 9 * d, label(measurer, 14f, if (i == 0) Color(0xFFFF6E6E) else HORIZON, bold = true), centered = true)
    }

    // Via Lattea
    val band = Path()
    var open = false
    for (pp in sc.plane) {
        val o = at(pp.azimuth, pp.altitude)
        if (o == null) { open = false; continue }
        if (open) band.lineTo(o.x, o.y) else { band.moveTo(o.x, o.y); open = true }
    }
    drawPath(band, Color(0xFFCFD8FF).copy(alpha = 0.13f), style = Stroke(width = (radius * 18 / 90).toFloat(), cap = StrokeCap.Round))

    for ((a, b) in sc.segments) {
        val pa = at(sc.starPos[a].azimuth, sc.starPos[a].altitude) ?: continue
        val pb = at(sc.starPos[b].azimuth, sc.starPos[b].altitude) ?: continue
        drawLine(LINE_BLUE.copy(alpha = 0.55f), pa, pb, strokeWidth = 1.2f * d)
    }
    for ((name, pos) in sc.constellations) {
        val o = at(pos.azimuth, pos.altitude, 5.0) ?: continue
        text(measurer, name, o.x, o.y, label(measurer, 11f, LINE_BLUE, italic = true), centered = true)
    }
    for (i in sc.stars.indices) {
        val o = at(sc.starPos[i].azimuth, sc.starPos[i].altitude) ?: continue
        drawCircle(Color.White, radius = starRadius(sc.stars[i].mag, d * 0.8f), center = o)
    }
    for (o in sc.objects) {
        val p = at(o.az, o.alt) ?: continue
        when (o.kind) {
            Kind.SUN, Kind.MOON -> drawCircle(o.color, radius = 7f * d, center = p)
            Kind.PLANET -> drawCircle(o.color, radius = 4.5f * d, center = p)
            Kind.CORE -> drawCircle(o.color, radius = 10f * d, center = p, style = Stroke(1.5f * d))
            Kind.DEEP -> drawOval(o.color, topLeft = Offset(p.x - 6 * d, p.y - 4 * d), size = Size(12 * d, 8 * d), style = Stroke(1.2f * d))
            Kind.STAR -> Unit
        }
        if (o.kind != Kind.STAR || o.mag < 1.2 || o.id == target?.id) {
            text(measurer, o.label, p.x + 7 * d, p.y - 7 * d, label(measurer, if (o.kind == Kind.STAR) 10f else 12f, o.color, bold = o.kind != Kind.STAR))
        }
    }
    paths?.let { p -> drawDayPaths(p, measurer, d) { az, alt -> at(az, alt, -1.0) } }
    for (tr in tracks) drawTrack(tr, measurer, zone, d) { az, alt -> at(az, alt, -1.0) }

    // dove guarda la fotocamera
    var camPoint: Offset? = null
    if (pose != null) {
        val cam = pose.camera()
        if (cam.altitude > -30) {
            val p = at(cam.azimuth, cam.altitude.coerceAtLeast(0.0))
            if (p != null) {
                camPoint = p
                drawCircle(Color.White, radius = 12f * d, center = p, style = Stroke(2f * d))
                drawCircle(Color.White, radius = 2.5f * d, center = p)
                text(measurer, "fotocamera", p.x, p.y + 14 * d, label(measurer, 11f, Color.White), centered = true)
            }
        }
    }
    if (target != null) {
        val p = at(target.az, target.alt.coerceAtLeast(0.0))
        if (p != null) {
            camPoint?.let { drawLine(TARGET.copy(alpha = 0.7f), it, p, strokeWidth = 2f * d, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f * d, 6f * d))) }
            drawCircle(TARGET, radius = 16f * d, center = p, style = Stroke(3f * d))
            text(measurer, target.label + if (target.alt < 0) " (sotto l'orizzonte)" else "", p.x, p.y + 18 * d, label(measurer, 13f, TARGET, bold = true), centered = true)
        }
    }
}

/** Anteprima della fotocamera posteriore in formato 4:3, senza analisi delle immagini. */
@Composable
private fun SkyCameraPreview(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val view = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    DisposableEffect(owner) {
        var provider: ProcessCameraProvider? = null
        var disposed = false
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            if (disposed) return@addListener
            val p = runCatching { future.get() }.getOrNull() ?: return@addListener
            provider = p
            val preview = Preview.Builder()
                .setResolutionSelector(ResolutionSelector.Builder().setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY).build())
                .build()
            preview.setSurfaceProvider(view.surfaceProvider)
            runCatching {
                p.unbindAll()
                p.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview)
            }
        }, ContextCompat.getMainExecutor(context))
        onDispose {
            disposed = true
            provider?.unbindAll()
        }
    }
    AndroidView(factory = { view }, modifier = modifier)
}

private val SKYVIEW_GUIDE = ToolInfo(
    purpose = "Ti mostra **dove si trovano** nel cielo pianeti, Luna, Via Lattea, stelle, costellazioni e il percorso dei satelliti, " +
        "e ti guida con una freccia finché non li hai al centro. Così sai dove puntare la R10 anche se non conosci il cielo.",
    steps = listOf(
        "Nel **Mirino** tieni il telefono in verticale e puntalo verso il cielo: sopra l'immagine compaiono i nomi di quello che c'è.",
        "Tocca un oggetto nella riga in basso (per esempio **Giove** o **ISS 18:42**): una **freccia** ti dice dove girarti e quanto alzare il telefono. Quando ci sei, il telefono vibra.",
        "Sposta il **cursore del tempo** per vedere il cielo più tardi, per esempio dove sarà la Via Lattea a mezzanotte. Per i satelliti l'orario va da solo a poco prima del passaggio.",
        "**Percorso sole e luna**: le linee tratteggiate gialla (sole) e grigia (luna) mostrano il loro cammino nella giornata, con l'ora segnata e i punti di **alba, tramonto, sorgere e tramonto della luna** sull'orizzonte. Toccando per esempio **Tramonto 16:45** la freccia ti porta al punto esatto in cui il sole scomparirà.",
        "Il **riquadro R10** mostra cosa entra nella foto con la focale scelta (18, 35, 50 o 150 mm).",
        "La **Mappa del cielo** mostra tutto il cielo sopra di te: il centro è sopra la tua testa, il bordo è l'orizzonte e in alto c'è la direzione in cui guardi (o il nord, con \"Nord in alto\").",
    ),
    tips = listOf(
        "La bussola del telefono può sbagliare di 5–10°. Se vedi la Luna o un pianeta, mettilo al centro del mirino e premi **È al centro: allinea**: l'errore viene corretto per tutti gli oggetti.",
        "Se compare l'avviso di bussola poco precisa, muovi il telefono disegnando un **8** nell'aria per qualche secondo.",
        "Tieni il telefono lontano dalla R10 e da oggetti metallici: disturbano la bussola. Trova la direzione con il telefono, poi punta la fotocamera nello stesso punto.",
        "Di notte l'immagine della fotocamera è quasi nera: puoi spegnerla (**Immagine dal vivo**) e usare solo il disegno del cielo.",
        "I satelliti compaiono quando le orbite sono state scaricate (Cielo notturno → ISS e satelliti). Le stelle vengono dal Bright Star Catalogue di Yale (pubblico dominio).",
    ),
)
