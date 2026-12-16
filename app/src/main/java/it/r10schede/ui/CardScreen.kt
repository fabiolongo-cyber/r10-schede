package it.r10schede.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.r10schede.AppViewModel
import it.r10schede.Screen
import it.r10schede.data.AppData
import it.r10schede.data.Category
import it.r10schede.settings.ReadMode
import it.r10schede.ui.theme.LocalIsDark
import it.r10schede.ui.theme.categoryColor

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CardScreen(vm: AppViewModel, data: AppData, screen: Screen.Card) {
    val sc = data.scenario(screen.id) ?: run { vm.back(); return }
    val tts by vm.tts.state.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val dark = LocalIsDark.current
    val cat = Category.of(sc.category)
    val catColor = categoryColor(cat, dark)

    KeepScreenOn()

    val listState = rememberLazyListState()
    val expanded = remember(sc.id) { mutableStateMapOf<Int, Boolean>() }
    var allOpen by remember(sc.id) { mutableStateOf(false) }
    val collapsed by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 60 } }
    val photoHeight by animateDpAsState(if (collapsed) 64.dp else 230.dp, label = "photo")

    val hasHeard = !screen.heard.isNullOrBlank()
    val headerCount = 1 + (if (hasHeard) 1 else 0) + (if (screen.askMiss != null) 1 else 0) + 1

    LaunchedEffect(sc.id, screen.token) {
        if (screen.highlight >= 0) {
            expanded[screen.highlight] = true
            listState.animateScrollToItem(headerCount + screen.highlight)
        }
    }

    Column(Modifier.fillMaxSize()) {
        // ---- foto comprimibile ----
        Box(Modifier.fillMaxWidth().height(photoHeight).background(Color.Black)) {
            AssetImage(
                sc.photo.file, contentDescription = sc.title,
                modifier = Modifier.fillMaxSize(),
            )
            if (collapsed) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)))
            else Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.35f), 0.3f to Color.Transparent, 1f to Color.Transparent),
                ),
            )
            IconButton(
                onClick = { vm.back() },
                modifier = Modifier.padding(10.dp).size(40.dp),
                colors = IconButtonDefaults.iconButtonColors(containerColor = Color.Black.copy(alpha = 0.6f), contentColor = Color.White),
            ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Indietro") }
            if (collapsed) {
                Text(
                    "${sc.number()} · ${sc.title}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.CenterStart).padding(start = 62.dp, end = 16.dp),
                )
            } else {
                Text(
                    "Foto: ${sc.photo.author} · ${sc.photo.license}",
                    color = Color.White, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp).widthIn(max = 260.dp)
                        .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(10.dp)).padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }

        LazyColumn(Modifier.weight(1f), state = listState, contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
            item {
                Column(Modifier.padding(bottom = 14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "N. ${sc.number()}",
                            modifier = Modifier.background(catColor, RoundedCornerShape(10.dp)).padding(horizontal = 10.dp, vertical = 3.dp),
                            color = if (dark) Color(0xFF0F1419) else Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp,
                        )
                        Spacer(Modifier.width(10.dp))
                        Box(Modifier.size(8.dp).background(catColor, CircleShape))
                        Spacer(Modifier.width(6.dp))
                        Text(cat.label.uppercase(), color = catColor, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
                    }
                    Text(
                        sc.title, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 31.sp, letterSpacing = (-0.3).sp,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
            if (hasHeard) item {
                Column(
                    Modifier.fillMaxWidth().padding(bottom = 12.dp)
                        .background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.medium).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        if (screen.fromCamera) "Nell'inquadratura: ${screen.heard}"
                        else buildString { append("Hai detto: “"); append(screen.heard); append("”") },
                        color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, fontStyle = FontStyle.Italic,
                    )
                    if (screen.alts.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Forse cercavi:", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, modifier = Modifier.align(Alignment.CenterVertically))
                            for (id in screen.alts) {
                                val alt = data.scenario(id) ?: continue
                                SuggestionChip(
                                    onClick = { vm.switchAlternative(id) },
                                    label = { Text("${alt.number()} · ${alt.title}") },
                                    colors = SuggestionChipDefaults.suggestionChipColors(labelColor = MaterialTheme.colorScheme.secondary),
                                    border = SuggestionChipDefaults.suggestionChipBorder(enabled = true, borderColor = MaterialTheme.colorScheme.primary),
                                )
                            }
                        }
                    }
                }
            }
            if (screen.askMiss != null) item {
                Text(
                    "Non trovo “${screen.askMiss}” in questa scheda.",
                    color = MaterialTheme.colorScheme.error, fontSize = 14.sp, modifier = Modifier.padding(bottom = 12.dp),
                )
            }
            item {
                Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    SectionLabel("Impostazioni", Modifier.weight(1f))
                    TextButton(onClick = { allOpen = !allOpen; expanded.clear() }) {
                        Text(if (allOpen) "Chiudi tutto" else "Espandi tutto", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            itemsIndexed(sc.settings) { i, s ->
                val open = allOpen || expanded[i] == true
                val first = i == 0
                val last = i == sc.settings.lastIndex
                val shape = RoundedCornerShape(
                    topStart = if (first) 14.dp else 0.dp, topEnd = if (first) 14.dp else 0.dp,
                    bottomStart = if (last) 14.dp else 0.dp, bottomEnd = if (last) 14.dp else 0.dp,
                )
                val highlighted = i == screen.highlight
                val rot by animateFloatAsState(if (open) 180f else 0f, label = "chev")
                Column(
                    Modifier.fillMaxWidth()
                        .background(
                            if (highlighted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                            shape,
                        ),
                ) {
                    Row(
                        Modifier.fillMaxWidth()
                            .clickable(enabled = s.howto != null) {
                                if (allOpen) { allOpen = false; sc.settings.indices.forEach { expanded[it] = true } }
                                expanded[i] = !(expanded[i] ?: false)
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        Text(s.label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, modifier = Modifier.width(96.dp).padding(top = 1.dp))
                        Text(md(s.value), fontSize = 15.sp, lineHeight = 21.sp, modifier = Modifier.weight(1f))
                        if (s.howto != null) {
                            Icon(
                                Icons.Filled.ExpandMore, contentDescription = if (open) "Chiudi" else "Come si imposta",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 6.dp).size(20.dp).rotate(rot),
                            )
                        }
                    }
                    AnimatedVisibility(open && s.howto != null) {
                        Column(
                            Modifier.padding(start = 124.dp, end = 14.dp, bottom = 12.dp)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Text("COME SI IMPOSTA", color = MaterialTheme.colorScheme.secondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
                            Text(md(s.howto), fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                    if (!last) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
            if (sc.tip.isNotBlank()) item {
                Row(
                    Modifier.fillMaxWidth().padding(top = 14.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.shapes.large)
                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), MaterialTheme.shapes.large)
                        .padding(14.dp),
                ) {
                    Icon(Icons.Filled.Lightbulb, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("CONSIGLIO", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
                        Text(md(sc.tip), fontSize = 14.5.sp, lineHeight = 21.sp, color = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
            if (tts.ready.not() && tts.failed) item {
                Text(
                    "Sintesi vocale non disponibile: installa una voce italiana dalle Impostazioni dell'app.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(top = 12.dp),
                )
            }
        }

        // ---- azioni ----
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val guide = settings.readMode == ReadMode.GUIDE
            Button(
                onClick = { vm.readCard(sc) },
                modifier = Modifier.weight(1f).height(52.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
            ) {
                Icon(if (tts.speaking) Icons.Filled.Stop else Icons.Filled.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (tts.speaking) "Stop" else if (guide) "Passo-passo" else "Ascolta", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
            OutlinedButton(onClick = { vm.openListen(ask = true) }, modifier = Modifier.height(52.dp)) {
                Icon(Icons.Filled.Mic, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Chiedi", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            }
        }
    }
}
