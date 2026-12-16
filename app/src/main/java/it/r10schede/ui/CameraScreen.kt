package it.r10schede.ui

import android.Manifest
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import it.r10schede.AppViewModel
import it.r10schede.Screen
import it.r10schede.calc.ExposureCalc
import it.r10schede.calc.KelvinCalc
import it.r10schede.calc.PhotoCalc
import it.r10schede.data.AppData
import it.r10schede.match.MatchResult
import it.r10schede.match.SceneLabels
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.ln
import kotlin.math.roundToInt

private val CAMERA_TABS = listOf("Esposizione", "Colore della luce", "Che scena è?")

/** Un solo thread per l'analisi dei fotogrammi, condiviso da tutta l'app. */
private val analysisExecutor by lazy { Executors.newSingleThreadExecutor() }

/** Da valore 0..255 del fotogramma a luce lineare. */
private val LINEAR = DoubleArray(256) { KelvinCalc.toLinear(it.toDouble()) }

/** Esposizione automatica scelta dal telefono per l'inquadratura. */
data class MeterReading(val ev100: Double, val phoneIso: Int, val phoneSeconds: Double, val phoneAperture: Double)

private sealed interface SceneUi {
    data object Idle : SceneUi
    data object Working : SceneUi
    data class Done(val words: List<String>, val light: String?, val result: MatchResult?) : SceneUi
    data class Failed(val message: String) : SceneUi
}

@Composable
fun CameraScreen(vm: AppViewModel, data: AppData, screen: Screen.Camera) {
    var tab by rememberSaveable { mutableIntStateOf(screen.tab) }
    var granted by remember { mutableStateOf(vm.hasCameraPermission()) }
    var asked by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LaunchedEffect(Unit) {
        if (!granted && !asked) { asked = true; launcher.launch(Manifest.permission.CAMERA) }
    }

    KeepScreenOn()

    var reading by remember { mutableStateOf<MeterReading?>(null) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var rbLog by remember { mutableStateOf<Double?>(null) }
    var scene by remember { mutableStateOf<SceneUi>(SceneUi.Idle) }
    val sceneRequest = remember { AtomicBoolean(false) }
    val labeler = remember {
        ImageLabeling.getClient(ImageLabelerOptions.Builder().setConfidenceThreshold(0.5f).build())
    }
    DisposableEffect(Unit) { onDispose { labeler.close() } }

    val currentTab by rememberUpdatedState(tab)
    val currentReading by rememberUpdatedState(reading)
    val main = remember { Handler(Looper.getMainLooper()) }
    val lastColor = remember { longArrayOf(0L) }

    // Analisi dei fotogrammi: gira sul thread di analisi, deve sempre chiudere l'immagine.
    val onFrame: (ImageProxy) -> Unit = { img ->
        try {
            when (currentTab) {
                1 -> {
                    val now = SystemClock.elapsedRealtime()
                    if (now - lastColor[0] > 300) {
                        lastColor[0] = now
                        val avg = averageRgb(img)
                        if (avg != null) {
                            val v = ln(avg[0] / avg[2])
                            main.post { rbLog = rbLog?.let { it * 0.7 + v * 0.3 } ?: v }
                        }
                    }
                }
                2 -> if (sceneRequest.getAndSet(false)) {
                    val bitmap = img.toBitmap()
                    val input = InputImage.fromBitmap(bitmap, img.imageInfo.rotationDegrees)
                    val ev = currentReading?.ev100
                    labeler.process(input)
                        .addOnSuccessListener { labels ->
                            val d = SceneLabels.describe(labels.map { SceneLabels.Detected(it.text, it.confidence) }, ev, data.sceneLabels)
                            scene = SceneUi.Done(d.words, ev?.let { ExposureCalc.describe(it) }, vm.matchScene(d.phrase))
                        }
                        .addOnFailureListener { scene = SceneUi.Failed("Riconoscimento non riuscito: riprova.") }
                }
            }
        } catch (e: Exception) {
            if (currentTab == 2) main.post { scene = SceneUi.Failed("Riconoscimento non riuscito: riprova.") }
        } finally {
            img.close()
        }
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Misura la luce", onBack = { vm.back() })
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CAMERA_TABS.forEachIndexed { i, t -> PillChip(t, tab == i) { tab = i; scene = SceneUi.Idle } }
        }

        if (!granted) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Per misurare la luce e riconoscere la scena serve il permesso di usare la fotocamera del telefono. " +
                        "Le immagini restano sul telefono e non vengono salvate.",
                    fontSize = 15.sp, lineHeight = 21.sp,
                )
                Button(onClick = { launcher.launch(Manifest.permission.CAMERA) }) {
                    Icon(Icons.Filled.PhotoCamera, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Consenti la fotocamera")
                }
                Text(
                    "Se hai negato il permesso in modo definitivo: Impostazioni di Android → App → PhotoSupport → Autorizzazioni → Fotocamera.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp,
                )
            }
            return@Column
        }

        Box(
            Modifier
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .fillMaxWidth()
                .height(250.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Color.Black),
        ) {
            CameraPreview(
                daylightWb = tab == 1,
                onMeter = { reading = it },
                onFrame = onFrame,
                onError = { cameraError = it },
                modifier = Modifier.fillMaxSize(),
            )
            if (tab == 1) {
                // area misurata: il centro dell'inquadratura
                Box(Modifier.align(Alignment.Center).size(110.dp).border(2.dp, Color.White, RoundedCornerShape(12.dp)))
            }
            reading?.let { r ->
                Text(
                    "EV ${PhotoCalc.formatDecimal(r.ev100, 1)}",
                    color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                    modifier = Modifier.align(Alignment.TopEnd).padding(10.dp)
                        .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(10.dp)).padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
            cameraError?.let {
                Text(it, color = Color.White, modifier = Modifier.align(Alignment.Center).padding(16.dp))
            }
        }

        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            when (tab) {
                0 -> MeterPanel(reading)
                1 -> KelvinPanel(rbLog?.let { KelvinCalc.estimate(kotlin.math.exp(it), 1.0) })
                else -> ScenePanel(vm, data, scene) {
                    scene = SceneUi.Working
                    sceneRequest.set(true)
                }
            }
            ToolGuide(CAMERA_GUIDES[tab])
        }
    }
}

// ---------------------------------------------------------------- esposimetro

@Composable
private fun MeterPanel(reading: MeterReading?) {
    var locked by remember { mutableStateOf<MeterReading?>(null) }
    var shutterMode by rememberSaveable { mutableStateOf(false) }
    var aperture by rememberSaveable { mutableDoubleStateOf(5.6) }
    var shutter by rememberSaveable { mutableDoubleStateOf(1 / 250.0) }
    var iso by rememberSaveable { mutableIntStateOf(0) } // 0 = automatico
    var comp by rememberSaveable { mutableIntStateOf(0) }

    val r = locked ?: reading
    if (r == null) {
        Text("Inquadra la scena: la misura compare tra un attimo.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
        return
    }
    val ev = r.ev100 - comp

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        StatCard("Luce misurata (EV)", PhotoCalc.formatDecimal(r.ev100, 1), Modifier.weight(1f), note = ExposureCalc.describe(r.ev100), highlight = true)
        OutlinedButton(onClick = { locked = if (locked == null) reading else null }) {
            Icon(if (locked != null) Icons.Filled.Lock else Icons.Filled.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (locked != null) "Sblocca" else "Blocca")
        }
    }

    Text("Cosa vuoi fissare", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PillChip("Diaframma (Av)", !shutterMode) { shutterMode = false }
        PillChip("Tempo (Tv)", shutterMode) { shutterMode = true }
    }
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (shutterMode) {
            for (t in ExposureCalc.SHUTTER_CHOICES) PillChip(ExposureCalc.formatShutter(t), t == shutter) { shutter = t }
        } else {
            for (a in ExposureCalc.APERTURE_CHOICES) PillChip(ExposureCalc.formatAperture(a), a == aperture) { aperture = a }
        }
    }
    Text("ISO", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        PillChip("Auto", iso == 0) { iso = 0 }
        for (i in ExposureCalc.ISOS) PillChip("$i", iso == i) { iso = i }
    }
    Text("Correzione (stop)", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (c in -2..2) PillChip(if (c > 0) "+$c" else "$c", comp == c) { comp = c }
    }

    val p = if (shutterMode) ExposureCalc.shutterPriority(ev, shutter, iso.takeIf { it > 0 })
    else ExposureCalc.aperturePriority(ev, aperture, iso.takeIf { it > 0 })

    SectionLabel("Imposta sulla R10 (modalità M)")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatCard("Tempo", ExposureCalc.formatShutter(p.seconds), Modifier.weight(1f), highlight = !shutterMode)
        StatCard("Diaframma", ExposureCalc.formatAperture(p.aperture), Modifier.weight(1f), highlight = shutterMode)
        StatCard("ISO", "${p.iso}", Modifier.weight(1f), highlight = iso == 0)
    }
    val warning = when {
        p.limit == ExposureCalc.Limit.TOO_DARK ->
            "Troppo buio anche così: alza gli ISO, apri il diaframma o usa il treppiede con una posa più lunga."
        p.limit == ExposureCalc.Limit.TOO_BRIGHT ->
            "Troppa luce: chiudi il diaframma, abbassa gli ISO o usa un filtro ND."
        p.seconds > 1 / 30.0 -> "Tempo lento: usa il treppiede o appoggia la fotocamera, e attiva l'IS se sei a mano libera."
        else -> null
    }
    if (warning != null) Text(warning, color = MaterialTheme.colorScheme.error, fontSize = 14.sp, lineHeight = 20.sp)
    Text(
        "Misura del telefono: ${ExposureCalc.formatShutter(r.phoneSeconds)} · f/${PhotoCalc.formatDecimal(r.phoneAperture, 1)} · ISO ${r.phoneIso}",
        color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp,
    )
}

// ---------------------------------------------------------------- temperatura colore

@Composable
private fun KelvinPanel(kelvin: Int?) {
    if (kelvin == null) {
        Text("Inquadra una superficie bianca o grigia: la stima compare tra un attimo.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
        return
    }
    val s = KelvinCalc.suggest(kelvin)
    val rounded = (kelvin + 50) / 100 * 100
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StatCard("Temperatura colore", "≈ $rounded K", Modifier.weight(1f), note = s.note, highlight = true)
        StatCard("Bilanciamento", s.preset, Modifier.weight(1f), note = "oppure K = ${s.kelvinSetting}")
    }
    // barra da luce calda a luce fredda con il segno della stima
    BoxWithConstraints(Modifier.fillMaxWidth().height(34.dp)) {
        val lo = ln(2500.0)
        val hi = ln(10000.0)
        val f = ((ln(rounded.toDouble().coerceIn(2500.0, 10000.0)) - lo) / (hi - lo)).toFloat()
        Box(
            Modifier.fillMaxWidth().height(14.dp).align(Alignment.Center).clip(RoundedCornerShape(7.dp))
                .background(Brush.horizontalGradient(listOf(Color(0xFFFF8A1E), Color(0xFFFFD9A0), Color(0xFFFFFFFF), Color(0xFFB9CCFF), Color(0xFF7FA2FF)))),
        )
        Box(
            Modifier.offset(x = (maxWidth - 6.dp) * f).width(6.dp).height(34.dp)
                .background(MaterialTheme.colorScheme.onSurface, RoundedCornerShape(3.dp)),
        )
    }
    Row(Modifier.fillMaxWidth()) {
        Text("2500 K calda", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.weight(1f))
        Text("10000 K fredda", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
    }
    Text(
        md("Sulla R10: menu rapido **Q** → **WB** → scegli **${s.preset}**, oppure **K** e imposta **${s.kelvinSetting}** con la ghiera."),
        fontSize = 14.sp, lineHeight = 20.sp,
    )
}

// ---------------------------------------------------------------- riconoscimento scena

@Composable
private fun ScenePanel(vm: AppViewModel, data: AppData, state: SceneUi, onRecognize: () -> Unit) {
    Button(
        onClick = onRecognize,
        enabled = state != SceneUi.Working,
        modifier = Modifier.fillMaxWidth().height(54.dp),
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
    ) {
        if (state == SceneUi.Working) {
            CircularProgressIndicator(Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
        } else {
            Icon(Icons.Filled.AutoAwesome, contentDescription = null)
        }
        Spacer(Modifier.width(10.dp))
        Text(if (state is SceneUi.Done) "Riconosci di nuovo" else "Riconosci la scena", fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }

    when (state) {
        SceneUi.Idle, SceneUi.Working -> Unit
        is SceneUi.Failed -> Text(state.message, color = MaterialTheme.colorScheme.error, fontSize = 14.sp)
        is SceneUi.Done -> {
            val seen = state.words.joinToString(", ")
            Text(
                md(
                    (if (seen.isNotBlank()) "Nell'inquadratura: **$seen**" else "Nessun soggetto noto riconosciuto") +
                        (state.light?.let { "  ·  Luce: $it" } ?: ""),
                ),
                fontSize = 14.sp, lineHeight = 20.sp,
            )
            val seenText = seen.ifBlank { state.light.orEmpty() }
            when (val r = state.result) {
                is MatchResult.Found -> {
                    val best = data.scenario(r.best)
                    if (best != null) {
                        Button(
                            onClick = { vm.openSceneCard(best.id, seenText, r.alternatives) },
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                        ) { Text("Apri ${best.number()} · ${best.title}", fontWeight = FontWeight.Bold) }
                    }
                    for (id in r.alternatives) {
                        val alt = data.scenario(id) ?: continue
                        OutlinedButton(
                            onClick = { vm.openSceneCard(alt.id, seenText, (listOf(r.best) + r.alternatives).filter { it != alt.id }) },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("${alt.number()} · ${alt.title}") }
                    }
                }
                is MatchResult.Unsure -> {
                    Text("Non sono sicuro: forse una di queste?", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                    for (id in r.suggestions) {
                        val sc = data.scenario(id) ?: continue
                        OutlinedButton(onClick = { vm.openSceneCard(sc.id, seenText, emptyList()) }, modifier = Modifier.fillMaxWidth()) {
                            Text("${sc.number()} · ${sc.title}")
                        }
                    }
                }
                null -> Text(
                    "Prova ad avvicinarti al soggetto, oppure usa la voce o la griglia delle schede.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp,
                )
            }
        }
    }
}

// ---------------------------------------------------------------- fotocamera

/**
 * Anteprima della fotocamera posteriore con analisi dei fotogrammi.
 * Legge dai metadati di ogni fotogramma l'esposizione scelta dal telefono (tempo, ISO, diaframma).
 * Con [daylightWb] blocca il bilanciamento del bianco su "luce diurna" per stimare il colore della luce.
 */
@androidx.annotation.OptIn(ExperimentalCamera2Interop::class)
@Composable
private fun CameraPreview(
    daylightWb: Boolean,
    onMeter: (MeterReading) -> Unit,
    onFrame: (ImageProxy) -> Unit,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    val meter by rememberUpdatedState(onMeter)
    val frame by rememberUpdatedState(onFrame)
    val reportError by rememberUpdatedState(onError)

    DisposableEffect(owner, daylightWb) {
        val main = Handler(Looper.getMainLooper())
        val last = longArrayOf(0L)
        var provider: ProcessCameraProvider? = null
        var analysis: ImageAnalysis? = null
        var disposed = false
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            if (disposed) return@addListener
            val p = try { future.get() } catch (e: Exception) { reportError("Fotocamera non disponibile."); return@addListener }
            provider = p

            val previewBuilder = Preview.Builder()
            val analysisBuilder = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)

            val callback = object : CameraCaptureSession.CaptureCallback() {
                override fun onCaptureCompleted(session: CameraCaptureSession, request: CaptureRequest, result: TotalCaptureResult) {
                    val now = SystemClock.elapsedRealtime()
                    if (now - last[0] < 250) return
                    last[0] = now
                    val ns = result.get(CaptureResult.SENSOR_EXPOSURE_TIME) ?: return
                    val iso = result.get(CaptureResult.SENSOR_SENSITIVITY) ?: return
                    if (ns <= 0L || iso <= 0) return
                    val boost = result.get(CaptureResult.CONTROL_POST_RAW_SENSITIVITY_BOOST) ?: 100
                    val n = (result.get(CaptureResult.LENS_APERTURE) ?: 1.8f).toDouble()
                    val seconds = ns / 1e9
                    val effIso = iso * boost / 100.0
                    val reading = MeterReading(ExposureCalc.ev100(n, seconds, effIso), effIso.roundToInt(), seconds, n)
                    main.post { meter(reading) }
                }
            }
            Camera2Interop.Extender(previewBuilder).setSessionCaptureCallback(callback)
            if (daylightWb) {
                Camera2Interop.Extender(previewBuilder)
                    .setCaptureRequestOption(CaptureRequest.CONTROL_AWB_MODE, CaptureRequest.CONTROL_AWB_MODE_DAYLIGHT)
                Camera2Interop.Extender(analysisBuilder)
                    .setCaptureRequestOption(CaptureRequest.CONTROL_AWB_MODE, CaptureRequest.CONTROL_AWB_MODE_DAYLIGHT)
            }

            val preview = previewBuilder.build()
            preview.setSurfaceProvider(previewView.surfaceProvider)
            val a = analysisBuilder.build()
            a.setAnalyzer(analysisExecutor) { img -> frame(img) }
            analysis = a
            try {
                p.unbindAll()
                p.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, a)
            } catch (e: Exception) {
                reportError("Impossibile avviare la fotocamera: ${e.message ?: "errore sconosciuto"}")
            }
        }, ContextCompat.getMainExecutor(context))

        onDispose {
            disposed = true
            analysis?.clearAnalyzer()
            provider?.unbindAll()
        }
    }

    AndroidView(factory = { previewView }, modifier = modifier)
}

/** Media lineare di rosso, verde e blu al centro del fotogramma (RGBA), ignorando pixel bruciati o neri. */
private fun averageRgb(img: ImageProxy): DoubleArray? {
    val plane = img.planes.firstOrNull() ?: return null
    val buf = plane.buffer
    val rowStride = plane.rowStride
    val pixelStride = plane.pixelStride
    val w = img.width
    val h = img.height
    var r = 0.0
    var g = 0.0
    var b = 0.0
    var n = 0
    var y = h / 4
    while (y < h * 3 / 4) {
        var x = w / 4
        while (x < w * 3 / 4) {
            val i = y * rowStride + x * pixelStride
            if (i + 2 < buf.limit()) {
                val rr = buf.get(i).toInt() and 0xFF
                val gg = buf.get(i + 1).toInt() and 0xFF
                val bb = buf.get(i + 2).toInt() and 0xFF
                val max = maxOf(rr, gg, bb)
                if (max in 12..249) {
                    r += LINEAR[rr]; g += LINEAR[gg]; b += LINEAR[bb]; n++
                }
            }
            x += 6
        }
        y += 6
    }
    if (n < 50 || r <= 0 || b <= 0) return null
    return doubleArrayOf(r / n, g / n, b / n)
}

/** Guide degli strumenti fotocamera (stesso ordine di CAMERA_TABS). */
private val CAMERA_GUIDES = listOf(
    ToolInfo(
        purpose = "Usa la fotocamera del telefono come **esposimetro**: misura la luce della scena e ti propone **tempo, diaframma e ISO** " +
            "da impostare sulla R10 in modalità **M**. Utile per partire subito con i valori giusti o per capire cosa farà la fotocamera in Av e Tv.",
        steps = listOf(
            "Inquadra il **soggetto principale** (non il cielo o una luce diretta).",
            "Tocca **Blocca** per fissare la misura, così puoi abbassare il telefono.",
            "Scegli cosa fissare: il **diaframma** (Av) o il **tempo** (Tv), poi l'**ISO** o lascia Auto.",
            "Imposta sulla R10 i tre valori proposti e fai uno scatto di prova.",
        ),
        tips = listOf(
            "**EV** è la quantità di luce: 15 pieno sole, 12 nuvoloso, 8 interni luminosi, 3 città di notte.",
            "Come la R10 in misurazione valutativa, il telefono porta la scena a un grigio medio: neve e sabbia lo ingannano (usa **+1**), un soggetto scuro su fondo scuro pure (usa **−1**).",
            "Con **ISO Auto** l'app sceglie l'ISO più basso che tiene il tempo intorno a 1/60 (Av) o il diaframma intorno a f/6.3 (Tv).",
            "Controlla l'**istogramma** sulla R10 dopo lo scatto di prova: è il giudice finale.",
        ),
    ),
    ToolInfo(
        purpose = "Stima la **temperatura colore** della luce (in Kelvin) e ti dice quale **bilanciamento del bianco** impostare. " +
            "Utile con luci artificiali, luci miste o quando l'automatico della R10 dà colori sbagliati.",
        steps = listOf(
            "Inquadra nel riquadro bianco una **superficie bianca o grigia** illuminata dalla luce da misurare (foglio, muro, tovaglia).",
            "Aspetta 2–3 secondi che il valore si stabilizzi.",
            "Imposta sulla R10 il **bilanciamento** suggerito oppure il valore **K**.",
        ),
        tips = listOf(
            "**2700–3300 K**: lampadine e candele, luce calda. **5200–5500 K**: sole. **6500–7500 K**: ombra e cielo coperto.",
            "L'anteprima usa il bilanciamento \"luce diurna\": se vira all'arancio la luce è calda, se vira al blu è fredda.",
            "È una **stima indicativa**: se scatti anche in RAW puoi sempre correggere dopo.",
        ),
    ),
    ToolInfo(
        purpose = "Inquadri la scena con il telefono e l'app **riconosce cosa c'è** (cane, tramonto, cibo, montagna…) e **quanta luce** c'è, " +
            "poi ti propone la **scheda** più adatta. È un'alternativa alla voce quando non sai come descrivere la scena.",
        steps = listOf(
            "Inquadra la scena con il soggetto ben visibile.",
            "Tocca **Riconosci la scena**.",
            "Controlla cosa ha visto e apri la scheda proposta, oppure una delle alternative.",
        ),
        tips = listOf(
            "Il riconoscimento avviene **sul telefono**, senza internet, e l'immagine non viene salvata.",
            "Funziona meglio con un soggetto grande e ben illuminato.",
            "Riconosce oggetti comuni; per situazioni particolari (panning, time-lapse, video) usa la voce o la griglia.",
        ),
    ),
)
