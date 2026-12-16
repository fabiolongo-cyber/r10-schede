package it.r10schede.ui

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.r10schede.AppViewModel
import it.r10schede.calc.PhotoCalc
import it.r10schede.calc.SunMoon
import it.r10schede.ui.theme.LocalIsDark
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val TIME = DateTimeFormatter.ofPattern("HH:mm")
private val DAY = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.ITALIAN)
private val SHORT_DAY = DateTimeFormatter.ofPattern("d MMM", Locale.ITALIAN)

private fun time(t: ZonedDateTime?) = t?.format(TIME) ?: "—"
private fun dir(az: Double) = "${az.roundToInt()}° ${SunMoon.cardinal(az)}"

private data class DialMark(val azimuth: Double, val color: Color, val label: String, val filled: Boolean)

@Composable
fun SunMoonTab(vm: AppViewModel, onChangePlace: () -> Unit) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val zone = remember { ZoneId.systemDefault() }
    var offset by rememberSaveable { mutableIntStateOf(0) }
    val date = LocalDate.now().plusDays(offset.toLong())
    val info = remember(settings.lat, settings.lon, date) { SunMoon.day(settings.lat, settings.lon, date, zone) }
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(Unit) {
        while (true) { delay(30_000); now = Instant.now() }
    }
    val compass by rememberCompass(settings.lat, settings.lon)
    val dark = LocalIsDark.current

    val sunColor = if (dark) Color(0xFFFFC468) else Color(0xFFD98200)
    val setColor = if (dark) Color(0xFFFF8A65) else Color(0xFFC0461B)
    val moonColor = if (dark) Color(0xFFB8C7E0) else Color(0xFF4A5D7E)

    // ---- luogo e data ----
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "${settings.placeName} · ${PhotoCalc.formatDecimal(settings.lat, 2)}, ${PhotoCalc.formatDecimal(settings.lon, 2)}",
            fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onChangePlace) { Text("Cambia luogo") }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { offset -= 1 }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Giorno prima") }
        Text(date.format(DAY), fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
        IconButton(onClick = { offset += 1 }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Giorno dopo") }
    }
    if (offset != 0) {
        TextButton(onClick = { offset = 0 }, modifier = Modifier.fillMaxWidth()) { Text("Torna a oggi") }
    }

    // ---- bussola ----
    val marks = buildList {
        info.sunrise?.let { add(DialMark(it.azimuth, sunColor, "Alba", false)) }
        info.sunset?.let { add(DialMark(it.azimuth, setColor, "Tramonto", false)) }
        info.moonrise?.let { add(DialMark(it.azimuth, moonColor, "Luna sorge", false)) }
        info.moonset?.let { add(DialMark(it.azimuth, moonColor, "Luna tramonta", false)) }
        if (offset == 0) {
            val s = SunMoon.sunPosition(now, settings.lat, settings.lon)
            if (s.altitude > -6) add(DialMark(s.azimuth, sunColor, "Sole ora", true))
            val m = SunMoon.moonPosition(now, settings.lat, settings.lon)
            if (m.altitude > 0) add(DialMark(m.azimuth, moonColor, "Luna ora", true))
        }
    }
    val c = compass
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        CompassDial(heading = c?.heading, marks = marks, modifier = Modifier.size(290.dp))
    }
    Text(
        when {
            c == null -> "Bussola non disponibile: il nord è in alto."
            else -> "Il telefono punta a ${dir(c.heading)}" + if (c.unreliable) "\nBussola imprecisa: muovi il telefono disegnando un 8 per calibrarla." else ""
        },
        fontSize = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        color = if (c?.unreliable == true) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        Legend(sunColor, "Sole")
        Spacer(Modifier.width(14.dp))
        Legend(setColor, "Tramonto")
        Spacer(Modifier.width(14.dp))
        Legend(moonColor, "Luna")
    }
    Text(
        "Cerchio vuoto = direzione di alba e tramonto · pieno = posizione adesso",
        color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
    )

    // ---- sole ----
    SectionLabel("Sole")
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StatCard("Alba", time(info.sunrise?.time), Modifier.weight(1f), note = info.sunrise?.let { dir(it.azimuth) } ?: "il sole non sorge")
        StatCard("Tramonto", time(info.sunset?.time), Modifier.weight(1f), note = info.sunset?.let { dir(it.azimuth) } ?: "il sole non tramonta")
    }
    StatCard(
        "Buio completo (per le stelle)",
        if (info.darkStart != null && info.darkEnd != null) "${time(info.darkStart)} → ${time(info.darkEnd)}" else "—",
        Modifier.fillMaxWidth(),
        note = if (info.darkStart != null) "Sole oltre 18° sotto l'orizzonte: il cielo è nero" else "Stanotte il cielo non diventa mai del tutto buio",
    )

    // ---- luna ----
    SectionLabel("Luna")
    val ill = info.illumination
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        MoonPhase(ill.phase, ill.fraction, Modifier.size(64.dp))
        StatCard(SunMoon.phaseName(ill.phase), "${(ill.fraction * 100).roundToInt()}%", Modifier.weight(1f), note = "superficie illuminata", highlight = true)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StatCard("Sorge", time(info.moonrise?.time), Modifier.weight(1f), note = info.moonrise?.let { dir(it.azimuth) } ?: "non sorge oggi")
        StatCard("Tramonta", time(info.moonset?.time), Modifier.weight(1f), note = info.moonset?.let { dir(it.azimuth) } ?: "non tramonta oggi")
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StatCard("Prossima piena", info.nextFull.format(SHORT_DAY), Modifier.weight(1f))
        StatCard("Prossima nuova", info.nextNew.format(SHORT_DAY), Modifier.weight(1f))
    }
    Text(
        md(
            if (ill.fraction < 0.25) "Luna poco luminosa: **buona notte per stelle e Via Lattea**."
            else "Luna luminosa: per le stelle scegli le ore di buio **senza luna** (guarda quando sorge e tramonta), oppure fotografa la luna stessa.",
        ),
        fontSize = 14.sp, lineHeight = 20.sp,
    )
}

@Composable
private fun Legend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).background(color, CircleShape))
        Spacer(Modifier.width(5.dp))
        Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Quadrante: ruota con la bussola, la tacca in alto indica dove punta il telefono. */
@Composable
private fun CompassDial(heading: Double?, marks: List<DialMark>, modifier: Modifier = Modifier) {
    val face = MaterialTheme.colorScheme.surfaceContainer
    val ring = MaterialTheme.colorScheme.outline
    val text = MaterialTheme.colorScheme.onSurface
    val north = MaterialTheme.colorScheme.error
    val pointer = MaterialTheme.colorScheme.primary
    Canvas(modifier) {
        val r = size.minDimension / 2
        val center = Offset(size.width / 2, size.height / 2)
        val rot = -(heading ?: 0.0)
        fun at(az: Double, radius: Float): Offset {
            val a = (az + rot) * PI / 180
            return Offset(center.x + radius * sin(a).toFloat(), center.y - radius * cos(a).toFloat())
        }

        drawCircle(face, r, center)
        drawCircle(ring, r - 1.dp.toPx(), center, style = Stroke(1.5.dp.toPx()))
        for (deg in 0 until 360 step 15) {
            val long = deg % 90 == 0
            drawLine(ring, at(deg.toDouble(), r - (if (long) 14.dp else 8.dp).toPx()), at(deg.toDouble(), r - 2.dp.toPx()), strokeWidth = (if (long) 2.dp else 1.dp).toPx())
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = 16.sp.toPx()
            isFakeBoldText = true
        }
        for ((deg, label) in listOf(0 to "N", 90 to "E", 180 to "S", 270 to "O")) {
            val p = at(deg.toDouble(), r - 28.dp.toPx())
            paint.color = (if (deg == 0) north else text).toArgb()
            drawContext.canvas.nativeCanvas.drawText(label, p.x, p.y + paint.textSize / 3, paint)
        }

        // linee e segni di sole e luna
        val small = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; textSize = 11.sp.toPx() }
        for (m in marks) {
            val outer = at(m.azimuth, r * 0.80f)
            drawLine(m.color.copy(alpha = 0.55f), center, outer, strokeWidth = 2.dp.toPx())
            if (m.filled) drawCircle(m.color, 9.dp.toPx(), outer)
            else drawCircle(m.color, 8.dp.toPx(), outer, style = Stroke(3.dp.toPx()))
            if (!m.filled) {
                val lp = at(m.azimuth, r * 0.58f)
                small.color = m.color.toArgb()
                drawContext.canvas.nativeCanvas.drawText(m.label, lp.x, lp.y, small)
            }
        }
        drawCircle(ring, 4.dp.toPx(), center)

        // tacca fissa in alto = direzione del telefono
        if (heading != null) {
            val tip = Offset(center.x, center.y - r - 2.dp.toPx())
            val path = Path().apply {
                moveTo(tip.x, tip.y + 16.dp.toPx())
                lineTo(tip.x - 9.dp.toPx(), tip.y - 2.dp.toPx())
                lineTo(tip.x + 9.dp.toPx(), tip.y - 2.dp.toPx())
                close()
            }
            drawPath(path, pointer)
        }
    }
}

/** Disegno della fase lunare: parte illuminata a destra in fase crescente, a sinistra in calante. */
@Composable
private fun MoonPhase(phase: Double, fraction: Double, modifier: Modifier = Modifier) {
    val lit = if (LocalIsDark.current) Color(0xFFF1F3F7) else Color(0xFFFFE9A8)
    val shadow = if (LocalIsDark.current) Color(0xFF2B3038) else Color(0xFF3A4049)
    Canvas(modifier) { drawMoon(phase, fraction, lit, shadow) }
}

private fun DrawScope.drawMoon(phase: Double, fraction: Double, lit: Color, shadow: Color) {
    val r = size.minDimension / 2
    val topLeft = Offset(size.width / 2 - r, size.height / 2 - r)
    val box = Size(2 * r, 2 * r)
    val p = ((phase % 1) + 1) % 1
    val waxing = p < 0.5
    drawCircle(shadow, r)
    // metà illuminata: destra se crescente (da -90° a +90°), sinistra se calante
    drawArc(lit, startAngle = if (waxing) -90f else 90f, sweepAngle = 180f, useCenter = true, topLeft = topLeft, size = box)
    // ellisse del terminatore: copre (falce) o estende (gibbosa) la parte illuminata
    val w = (r * abs(1 - 2 * fraction)).toFloat()
    val color = if (fraction < 0.5) shadow else lit
    drawOval(color, topLeft = Offset(size.width / 2 - w, size.height / 2 - r), size = Size(2 * w, 2 * r))
}
