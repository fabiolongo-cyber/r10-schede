package it.r10schede.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Guida di uno strumento: a cosa serve, come si usa, consigli. Testi con **grassetto**. */
data class ToolInfo(
    val purpose: String,
    val steps: List<String>,
    val tips: List<String> = emptyList(),
)

/** Riquadro guida richiudibile, in cima a ogni calcolatore e strumento fotocamera. */
@Composable
fun ToolGuide(info: ToolInfo, modifier: Modifier = Modifier) {
    // le guide partono chiuse: si aprono solo quando servono
    var open by rememberSaveable(info.purpose) { mutableStateOf(false) }
    val on = MaterialTheme.colorScheme.onPrimaryContainer
    Column(
        modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.shapes.large)
            .clickable { open = !open }
            .padding(horizontal = 14.dp, vertical = if (open) 12.dp else 9.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("Come funziona", color = on, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
            Text(if (open) "Chiudi" else "Apri la guida", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        }
        if (!open) return@Column

        GuideHeading("A cosa serve")
        Text(md(info.purpose), color = on, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 4.dp))

        GuideHeading("Come si usa")
        info.steps.forEachIndexed { i, s ->
            Row(Modifier.padding(top = 6.dp)) {
                Text(
                    "${i + 1}", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.background(MaterialTheme.colorScheme.primary, CircleShape).size(20.dp).padding(top = 2.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(md(s), color = on, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.weight(1f))
            }
        }

        if (info.tips.isNotEmpty()) {
            GuideHeading("Buono a sapersi")
            for (t in info.tips) {
                Row(Modifier.padding(top = 6.dp)) {
                    Text("•", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.width(20.dp), textAlign = TextAlign.Center)
                    Spacer(Modifier.width(10.dp))
                    Text(md(t), color = on, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun GuideHeading(text: String) {
    Text(
        text.uppercase(), color = MaterialTheme.colorScheme.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold,
        letterSpacing = 0.8.sp, modifier = Modifier.padding(top = 12.dp),
    )
}

/** Guide dei calcolatori, nello stesso ordine delle schede (Stelle, Ora d'oro, Sole e Luna, Tempo, PdC). */
val CALC_GUIDES = listOf(
    ToolInfo(
        purpose = "Per fotografare il **cielo stellato** e la **Via Lattea**. La Terra ruota: se la posa è troppo lunga le stelle " +
            "diventano trattini invece di punti. Il calcolatore ti dice **quanti secondi puoi esporre al massimo** con la focale e il diaframma scelti.",
        steps = listOf(
            "Scegli la **focale** e il **diaframma** che userai sul treppiede.",
            "Leggi il **tempo massimo** di posa nei due riquadri.",
            "Imposta sulla R10 in **M** il valore **NPF** o poco meno, poi regola gli ISO per la luminosità.",
        ),
        tips = listOf(
            "**Regola 500**: facile da ricordare ma approssimativa, con i sensori moderni lascia già un po' di mosso.",
            "**NPF**: tiene conto della densità del sensore della R10 e del diaframma. È quella da seguire.",
            "Più corta è la focale, più lunga può essere la posa: per la Via Lattea resta a **18 mm**.",
            "Foto troppo scura? Non allungare il tempo oltre il limite: alza gli **ISO** (3200–6400).",
        ),
    ),
    ToolInfo(
        purpose = "Per **pianificare l'uscita**: ti dice a che ora c'è la luce migliore in un luogo e in una data. " +
            "Funziona **offline**, con un calcolo astronomico.",
        steps = listOf(
            "Controlla il **luogo** nella barra in alto: **GPS**, oppure **Cambia** per scegliere una città o scrivere le coordinate.",
            "Scegli la **data** con il calendario.",
            "Leggi gli orari di **ora blu**, **ora d'oro**, **alba** e **tramonto** e arriva sul posto un po' prima.",
        ),
        tips = listOf(
            "**Ora d'oro**: sole basso (sotto i 6°), luce calda e morbida con ombre lunghe. Ideale per ritratti e paesaggi.",
            "**Ora blu**: sole appena sotto l'orizzonte, cielo blu intenso. Dura 20–40 minuti, ideale per città illuminate con il **treppiede**.",
            "Montagne e palazzi all'orizzonte anticipano il tramonto reale rispetto all'orario calcolato.",
            "Per un altro luogo scrivi le coordinate: le trovi su Maps tenendo premuto un punto della mappa.",
        ),
    ),
    ToolInfo(
        purpose = "Per sapere **da dove** sorgono e tramontano sole e luna, in che **fase** è la luna e quando il cielo è **completamente buio**. " +
            "Serve a scegliere il punto di ripresa: il sole dietro il monumento, la luna che sorge sopra la montagna, una notte senza luna per la Via Lattea.",
        steps = listOf(
            "Controlla il **luogo** nella barra in alto e scegli il **giorno** con le frecce.",
            "Tieni il telefono **in piano** o in verticale come per scattare: il quadrante ruota e la **tacca in alto** indica dove stai guardando.",
            "Girati finché la tacca coincide con il segno di alba, tramonto o luna: quella è la direzione in cui li vedrai.",
        ),
        tips = listOf(
            "Cerchi **vuoti** = direzione di alba, tramonto e sorgere/tramonto della luna nel giorno scelto. Cerchi **pieni** = dove sono sole e luna adesso.",
            "Tieni il telefono lontano da oggetti metallici e magneti (custodie con calamita, auto): falsano la bussola. Se è imprecisa, muovilo disegnando un **8**.",
            "Per la **Via Lattea** servono buio completo e luna poco illuminata o sotto l'orizzonte.",
            "La **luna piena** sorge più o meno al tramonto: è il momento migliore per fotografarla sopra un paesaggio ancora illuminato.",
            "Gli orari valgono per un orizzonte piatto: montagne e palazzi li spostano di qualche minuto.",
        ),
    ),
    ToolInfo(
        purpose = "Per evitare le **foto mosse a mano libera**. Il tremolio delle mani si vede di più con lo zoom spinto: " +
            "a 150 mm serve un tempo molto più veloce che a 18 mm. Lo **stabilizzatore (IS)** dell'obiettivo ti fa guadagnare qualche stop.",
        steps = listOf(
            "Imposta la **focale** che stai usando e se lo **stabilizzatore** è attivo.",
            "Leggi il **tempo più lento** che puoi usare senza foto mosse.",
            "Se il soggetto si muove guarda la **tabella**: vale il tempo più veloce tra i due.",
        ),
        tips = listOf(
            "Lo stabilizzatore compensa il tremolio delle mani, **non** il movimento del soggetto.",
            "Se la luce non basta, alza gli **ISO** o apri il diaframma invece di rallentare il tempo.",
            "Il guadagno IS \"prudente\" è inferiore a quello dichiarato da Canon: meglio stare larghi.",
            "Nei casi al limite scatta una **raffica** di 2–3 foto: almeno una sarà nitida.",
        ),
    ),
    ToolInfo(
        purpose = "Per sapere **cosa sarà a fuoco**. La profondità di campo (PdC) è la zona nitida davanti e dietro il punto di messa a fuoco: " +
            "**stretta** per ritratti con lo sfondo sfocato, **ampia** per paesaggi nitidi dal primo piano all'orizzonte.",
        steps = listOf(
            "Imposta **focale**, **diaframma** e **distanza** dal soggetto.",
            "Leggi la zona **nitida da… fino a…** e la profondità di campo totale.",
            "Per i paesaggi metti a fuoco alla distanza **iperfocale** indicata.",
        ),
        tips = listOf(
            "Diaframma più chiuso (numero f più alto) = **più zona nitida**.",
            "Più sei vicino al soggetto, più la zona nitida si riduce: in macro sono pochi millimetri.",
            "**Iperfocale**: mettendo a fuoco lì, è nitido tutto da metà di quella distanza all'infinito.",
            "Oltre f/11 la nitidezza generale cala per la diffrazione: per i paesaggi **f/8** è un buon compromesso.",
            "Sfondo molto sfocato: focale lunga, diaframma tutto aperto, soggetto vicino e sfondo lontano.",
        ),
    ),
    ToolInfo(
        purpose = "Per preparare un **time-lapse**: tante foto scattate a intervalli regolari e poi montate in un video, così nuvole, stelle, " +
            "traffico o un tramonto scorrono velocissimi. Ti dice quanti scatti servono, quanto dura la ripresa, quanto sarà lungo il video e quanto spazio occupa.",
        steps = listOf(
            "Scegli se partire dalla **durata della ripresa** (per esempio un tramonto di 60 minuti) o dalla **lunghezza del video** che vuoi ottenere.",
            "Scegli l'**intervallo** tra uno scatto e l'altro: tocca un soggetto nell'elenco per l'intervallo consigliato.",
            "Leggi scatti, durata, memoria e **posa massima**, poi sulla R10: menu di scatto → **Timer intervallo**, imposta intervallo e numero di scatti.",
        ),
        tips = listOf(
            "Il video si monta a **25 fotogrammi al secondo** (o 24/30): 10 secondi di video = 250 scatti.",
            "Usa **M** con tempo, diaframma e ISO fissi, **bilanciamento del bianco manuale**, **fuoco manuale** e **IS Off** sul treppiede: altrimenti il video sfarfalla.",
            "La posa deve essere più corta dell'intervallo di almeno un secondo, per dare tempo alla R10 di salvare il file.",
            "Per molti scatti preferisci **C-RAW** o JPEG: la scheda si riempie meno e la batteria dura di più. Per riprese lunghe porta batterie di scorta.",
            "In alternativa la R10 ha la modalità **Filmato time-lapse**, che crea direttamente il video nella fotocamera (senza le singole foto RAW).",
        ),
    ),
)
