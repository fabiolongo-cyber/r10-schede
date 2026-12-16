package it.r10schede.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.r10schede.AppViewModel
import it.r10schede.Screen
import it.r10schede.data.AppData

@Composable
fun ListenScreen(vm: AppViewModel, data: AppData, screen: Screen.Listen, requestMic: MicRequest) {
    val stt by vm.stt.state.collectAsStateWithLifecycle()
    val ui = vm.listenUi
    var typed by rememberSaveable(screen) { mutableStateOf("") }
    val cardTitle = screen.cardId?.let { data.scenario(it)?.title }
    val available = vm.stt.available

    LaunchedEffect(screen) {
        if (screen.autoStart && available) requestMic { vm.startListening() }
    }

    val pulse by animateFloatAsState(if (stt.listening) 1f + stt.level * 0.35f else 1f, label = "pulse")
    val transcript = when {
        stt.listening && stt.partial.isNotBlank() -> "“${stt.partial}”"
        ui.heard.isNotBlank() -> "“${ui.heard}”"
        screen.ask -> "es. “come imposto l'ISO?”"
        else -> "es. “bambini che giocano a calcio al tramonto”"
    }
    val transcriptIsHint = !(stt.listening && stt.partial.isNotBlank()) && ui.heard.isBlank()

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { vm.back() }) { Text("Annulla") }
            Spacer(Modifier.weight(1f))
            Text(
                if (screen.ask) "Domanda su: ${cardTitle.orEmpty()}" else "Descrivi la scena",
                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp,
            )
        }

        Column(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(150.dp)) {
                if (stt.listening) {
                    Box(Modifier.size(112.dp).scale(pulse * 1.25f).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.25f), CircleShape))
                }
                Box(
                    Modifier
                        .size(112.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape)
                        .clickable(enabled = available) {
                            if (stt.listening) vm.stt.stop() else requestMic { vm.startListening() }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Mic, contentDescription = if (stt.listening) "Termina ascolto" else "Parla", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(48.dp))
                }
            }
            Text(
                when {
                    !available -> "Riconoscimento vocale non disponibile: scrivi qui sotto"
                    stt.listening -> "Sto ascoltando…"
                    else -> "Tocca il microfono e parla"
                },
                fontSize = 18.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
            )
            Text(
                transcript,
                fontSize = 20.sp, lineHeight = 26.sp, textAlign = TextAlign.Center,
                fontStyle = if (transcriptIsHint) FontStyle.Italic else FontStyle.Normal,
                color = if (transcriptIsHint) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.heightIn(min = 52.dp),
            )
            ui.error?.let { Text(it, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center, fontSize = 14.sp) }
        }

        if (ui.suggestions.isNotEmpty()) {
            Column(
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.large).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Non ho capito bene, forse intendi:", color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.SemiBold)
                for (id in ui.suggestions) {
                    val sc = data.scenario(id) ?: continue
                    OutlinedButton(onClick = { vm.pickSuggestion(id) }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                        Text("${sc.number()} · ${sc.title}", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Start)
                    }
                }
                TextButton(onClick = { requestMic { vm.startListening() } }, enabled = available) { Text("Riprova") }
            }
        }

        Spacer(Modifier.height(8.dp))

        OutlinedTextField(
            value = typed,
            onValueChange = { typed = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Oppure scrivi") },
            placeholder = { Text(if (screen.ask) "come imposto il tempo?" else "tramonto al mare con mia figlia") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { vm.submit(typed) }),
            trailingIcon = {
                IconButton(onClick = { vm.submit(typed) }, enabled = typed.isNotBlank()) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Cerca")
                }
            },
        )
    }
}
