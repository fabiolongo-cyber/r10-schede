package it.r10schede.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.r10schede.AppViewModel
import it.r10schede.Screen
import it.r10schede.data.AppData
import it.r10schede.ui.theme.LocalIsDark
import it.r10schede.ui.theme.okColor

@Composable
fun GuideScreen(vm: AppViewModel, data: AppData, screen: Screen.Guide, requestMic: MicRequest) {
    val sc = data.scenario(screen.id) ?: return
    val n = sc.settings.size
    val step = vm.guideStep.coerceIn(0, n)
    val dark = LocalIsDark.current

    KeepScreenOn()
    LaunchedEffect(screen) { vm.startGuide() }

    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { vm.back() }) { Text("Esci") }
            Spacer(Modifier.width(8.dp))
            Text("${sc.number()} · ${sc.title}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (i in 0..n) {
                Box(
                    Modifier.weight(1f).height(5.dp).background(
                        if (i <= step) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        RoundedCornerShape(3.dp),
                    ),
                )
            }
        }
        Text(if (step < n) "Passo ${step + 1} di $n" else "Ultimo passo", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (step < n) {
                val s = sc.settings[step]
                Text(s.label, fontSize = 32.sp, fontWeight = FontWeight.Bold, lineHeight = 38.sp)
                Text(md(s.value), fontSize = 25.sp, lineHeight = 33.sp)
                if (s.howto != null) {
                    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.large).padding(16.dp)) {
                        Text("COME SI IMPOSTA", color = MaterialTheme.colorScheme.secondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
                        Text(md(s.howto), fontSize = 19.sp, lineHeight = 27.sp, modifier = Modifier.padding(top = 6.dp))
                    }
                }
            } else {
                Text("Consiglio", fontSize = 32.sp, fontWeight = FontWeight.Bold)
                Text(md(sc.tip), fontSize = 22.sp, lineHeight = 31.sp)
            }
        }

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            if (vm.guideListening) {
                Box(Modifier.size(9.dp).background(okColor(dark), CircleShape))
                Spacer(Modifier.width(8.dp))
                Text("In ascolto: “avanti” · “ripeti” · “indietro” · “stop”", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
            } else {
                Text(
                    vm.guideHint.ifBlank { "Comandi vocali dopo la lettura" },
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, modifier = Modifier.weight(1f, fill = false),
                )
                IconButton(onClick = { requestMic { vm.listenCommand(0) } }) {
                    Icon(Icons.Filled.Mic, contentDescription = "Attiva comandi vocali", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilledTonalButton(onClick = { vm.guidePrev() }, modifier = Modifier.weight(1f).height(64.dp), shape = RoundedCornerShape(16.dp), enabled = step > 0) {
                Text("Indietro", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
            FilledTonalButton(onClick = { vm.guideRepeat() }, modifier = Modifier.weight(1f).height(64.dp), shape = RoundedCornerShape(16.dp)) {
                Text("Ripeti", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
            Button(onClick = { vm.guideNext() }, modifier = Modifier.weight(1f).height(64.dp), shape = RoundedCornerShape(16.dp)) {
                Text(if (step < n) "Avanti" else "Fine", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
