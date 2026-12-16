# Progetto – App Android "R10 Schede" (Canon EOS R10 + RF-S 18-150)

Stato: **validato** · Data: 16/12/2026

## 1. Obiettivo

App Android personale (Samsung S24) che, a partire dalla situazione di scatto, scelta da lista o descritta a voce, mostra la scheda con le impostazioni consigliate per Canon EOS R10 + RF-S 18-150 e, se richiesto, la spiega a voce. Funziona **completamente offline**.

## 2. Decisioni prese

| Tema | Scelta |
|---|---|
| Utente / distribuzione | Solo tu, APK installata a mano (sideload) dalle Release GitHub |
| Repository | GitHub **pubblico** (crediti foto nel README del repo e nell'app) |
| Lingua | Solo italiano |
| Connettività | 100% offline; l'app **non chiede il permesso Internet** |
| Avvio voce | Pulsante microfono; la registrazione si ferma da sola quando smetti di parlare |
| Frase ambigua | Apre la scheda migliore + chip "Forse cercavi…" con 2 alternative |
| Lettura vocale | Nelle impostazioni scegli **una sola** modalità: *Valori + come si imposta* · *Valori + consiglio* · *Passo-passo guidato*. Titolo e valori vengono sempre letti |
| Comandi vocali extra | Domande su un'impostazione della scheda aperta ("come imposto l'ISO?") |
| Navigazione manuale | Lista compatta + filtri per categoria |
| "Come si imposta" | Tocchi la riga per espanderla, più "espandi tutto" |
| Funzioni extra v1 | Calcolatori: stelle (500/NPF), ora d'oro/blu, tempo minimo, profondità di campo/iperfocale · Scorciatoia microfono (pannello rapido + scorciatoia sull'icona) |
| Stampa / PDF / condivisione | No |
| Aggiornamento contenuti | Modifica di `scenarios.json` nel repo → nuova build GitHub → reinstallazione sopra la precedente |
| Tecnologia | Kotlin + Jetpack Compose (Material 3) |
| Firma | Chiave di release fissa salvata nei GitHub Secrets |

## 3. Schermate

### 3.1 Home
- Barra in alto: titolo, icona **Calcolatori**, menu (Impostazioni, Crediti e info).
- Chip di categoria: Tutte · Giorno · Azione · Poca luce · Altro.
- **Lista compatta** dei 35 scenari nell'ordine di `order`: icona della categoria, titolo e una sottoriga con il "modo" consigliato (es. "Av · f/8 · ISO 100").
- **Pulsante microfono grande** (in basso al centro, sempre visibile).

### 3.2 Ascolto (pannello sopra la Home)
- Animazione mentre registra, trascrizione in tempo reale e pulsante Annulla.
- A fine frase cerca lo scenario e apre la scheda migliore.
- Se nessuno scenario supera la soglia minima: "Non ho capito bene, forse intendi:" seguito da 3 risultati da toccare, più "Riprova".

### 3.3 Scheda scenario
- Foto in alto **piccola e comprimibile**: si riduce e scompare scorrendo verso il basso (barra che collassa), con crediti piccoli sovrapposti (autore · licenza). Sotto: titolo e categoria.
- Chip **"Forse cercavi: X · Y"**, solo se aperta da voce con alternative valide.
- Righe *impostazione → valore* (markdown leggero reso in grassetto/corsivo). Toccando una riga si apre il suo "come si imposta"; in alto c'è "Espandi tutto".
- Riquadro **Consiglio**.
- Barra azioni: **▶ Ascolta** / ■ Stop (legge secondo la modalità scelta nelle impostazioni; con *Passo-passo* apre la modalità guidata) · **🎤 Chiedi** (domanda su un'impostazione).
- Lo schermo resta acceso mentre la scheda è aperta.

### 3.4 Modalità guidata passo-passo
- Attiva quando nelle impostazioni la modalità di lettura è *Passo-passo guidato*.
- Mostra un'impostazione alla volta, a tutto schermo e con testo grande, e legge valore e come si imposta.
- Avanzamento con pulsanti grandi **Indietro · Ripeti · Avanti** e anche a voce ("avanti", "ripeti", "indietro", "stop") con microfono in ascolto tra un passo e l'altro.
- Alla fine legge il consiglio.

### 3.5 Calcolatori (4 schede)
1. **Stelle**: focale (18–150), diaframma, ISO → tempo massimo con la regola 500 (`500 / (focale × 1,6)`) e con la regola NPF (più precisa, pixel pitch R10 ≈ 3,72 µm). Suggerisce anche ISO e diaframma di partenza.
2. **Ora d'oro / ora blu**: data (oggi di default) e posizione GPS (permesso di localizzazione solo qui; in alternativa città o coordinate inserite a mano). Calcolo astronomico offline (algoritmo NOAA): alba, tramonto, ora d'oro (sole tra −4° e +6°) e ora blu (tra −6° e −4°), mattino e sera.
3. **Tempo minimo**: focale e IS on/off → tempo minimo contro il micromosso (`1/(focale × 1,6)`, guadagno IS impostabile, default 3 stop "prudenti"); tabella di tempi consigliati per soggetto (persona che cammina, bambini, sport, uccelli in volo, auto).
4. **Profondità di campo**: focale, diaframma, distanza → limite vicino/lontano, PdC totale e iperfocale (cerchio di confusione APS-C Canon 0,019 mm).

### 3.6 Impostazioni
- Modalità di lettura (scelta unica): ◉ Valori + come si imposta · ○ Valori + consiglio · ○ Passo-passo guidato.
- Velocità e tono della voce, voce TTS italiana (tra quelle installate), test "Prova voce".
- Tema: Sistema / Chiaro / Scuro.
- Verifica componenti offline: controlla che riconoscimento vocale italiano offline e voce TTS italiana siano installati, con link alle impostazioni Android per scaricarli.

### 3.7 Scorciatoia microfono
- **Riquadro nel pannello rapido** Android ("R10 Ascolta"), da aggiungere alle impostazioni rapide del S24: apre l'app direttamente in ascolto.
- **Scorciatoia sull'icona** (pressione lunga sull'icona dell'app → "Descrivi la scena"), trascinabile sulla schermata Home del telefono.

### 3.8 Crediti e info
- Elenco delle 35 foto: miniatura, titolo, autore, licenza e link (si apre nel browser esterno, quindi l'app non ha bisogno di Internet).
- Fonti dei dati (`meta.source`), nota "valori indicativi", versione dell'app.

## 4. Riconoscimento della scena (offline)

**Riconoscimento vocale**: Android `SpeechRecognizer`. Su Android 13+ prova prima il riconoscitore on-device (`createOnDeviceSpeechRecognizer`), altrimenti usa quello standard con `EXTRA_PREFER_OFFLINE`, lingua `it-IT`.

**Dalla frase allo scenario** (nuovo file `keywords.json`, che preparo io e potrai modificare nel repo):

```json
{ "sport": { "keywords": ["sport","calcio","partita","corsa","bambini che giocano","azione"],
             "weight": { "calcio": 3, "partita": 2 }, "negative": ["fermo"] } }
```

Algoritmo:
1. Normalizza la frase: minuscole, accenti, punteggiatura, parole vuote ("voglio", "fotografare", "un", "il"…), riduzione semplice al tema delle parole (gatti→gatt, montagne→montagn).
2. Assegna un punteggio per scenario (parole chiave e frasi di 2-3 parole, pesi, tolleranza agli errori di riconoscimento tipo "tramonti/tramonto").
3. Considera i modificatori di contesto: "treppiede", "notte", "dentro/al chiuso", "controluce", "flash", "vetro" alzano gli scenari corrispondenti.
4. Ordina i risultati: il migliore apre la scheda, il 2° e il 3° diventano chip se superano il 40% del punteggio del primo.

**Domanda su un'impostazione** (scheda aperta): confronta la frase con le `label` delle impostazioni e con sinonimi ("sensibilità"→ISO, "tempo/otturatore"→Tempo, "fuoco"→AF…) e legge solo quella riga (valore + come si imposta).

Sarà inclusa una serie di test automatici con ~100 frasi realistiche e lo scenario atteso, eseguita a ogni build.

## 5. Lettura vocale (TTS)

Android `TextToSpeech`, `it-IT`, voce offline. Prima della lettura un normalizzatore trasforma il testo per la voce:
- toglie il markdown (`**`, `*`) e i nomi inglesi tra `[...]`;
- `→` diventa una pausa o "poi"; `·` diventa una pausa;
- `f/3.5` → "f tre virgola cinque"; `1/250 s` → "un duecentocinquantesimo di secondo"; `30 s` → "trenta secondi"; `ISO 100` → "ISO cento";
- `A+`, `Av`, `Tv`, `M-Fn`, `AF`, `IS`, `WB`, `AE` → pronuncia corretta da un dizionario modificabile;
- `≈` → "circa", `±` → "più o meno", `mm` → "millimetri".

## 6. Dati e risorse

- `scenarios.json` e `credits.json` copiati **senza modifiche** nella cartella `assets`.
- `keywords.json` (nuovo) e `tts_dictionary.json` (nuovo).
- Foto: le 35 JPG (~5,6 MB) ridimensionate a max 1280 px e convertite in WebP in fase di build → circa 2 MB.
- Preferenze salvate in locale (Jetpack DataStore).

## 7. Architettura tecnica

- **Linguaggio / UI**: Kotlin, Jetpack Compose, Material 3, Navigation Compose.
- **SDK**: minSdk 29 (Android 10), targetSdk 35, compileSdk 35. Il S24 (Android 14/15/16) è ampiamente coperto.
- **Struttura** (un modulo, package separati): `data` (lettura JSON con kotlinx.serialization), `match` (motore parole chiave), `voice` (riconoscimento vocale, TTS, normalizzatore), `calc` (calcolatori, solo logica, testati), `ui` (schermate), `settings`.
- **Permessi**: `RECORD_AUDIO` (chiesto al primo tocco del microfono) e `ACCESS_COARSE_LOCATION` (chiesto solo nel calcolatore ora d'oro). **Nessun permesso Internet.**
- **Librerie**: solo AndroidX/Jetpack e kotlinx.serialization; nessun Google Play Services, nessun tracciamento.

## 8. Build e rilascio con GitHub Actions

- Workflow `.github/workflows/build.yml`:
  - a ogni **push su `main`**: test + `assembleRelease` + **GitHub Release** automatica (tag `build-<n>`) con l'APK firmata allegata, pronta da scaricare sul telefono; l'ultima è sempre marcata "Latest";
  - a ogni pull request: solo test + build di verifica (nessuna Release).
- `versionCode` = numero della run, `versionName` = `1.0.<n>`.
- Firma: la keystore viene generata una sola volta (ti fornisco il comando) e caricata nei Secrets `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`. La keystore non finisce mai nel repo.
- Installazione sul S24: apri la Release dal browser del telefono → scarica l'APK → consenti "Installa app sconosciute" per il browser (solo la prima volta).

## 9. Fuori dalla v1 (possibili evoluzioni)

Preferiti/recenti/ricerca · modalità notte rossa · checklist e quiz · export PDF/condivisione · procedura guidata a domande · aggiornamento dati senza reinstallare · schede personali · collegamento alla R10 (Canon CCAPI) · interpretazione con AI cloud · inglese · widget sulla Home del telefono.

## 10. Rischi e mitigazioni

| Rischio | Mitigazione |
|---|---|
| Pacchetto vocale italiano offline non installato | Controllo al primo avvio + guida per scaricarlo |
| Riconoscimento impreciso all'aperto (vento) | Trascrizione visibile, alternative e "Riprova" |
| Frasi non previste | Test con ~100 frasi; `keywords.json` facilmente modificabile nel repo |
| Pronuncia strana dei termini tecnici | Dizionario TTS modificabile |
| Valori dei calcolatori presi come assoluti | Indicati come "valori di partenza" |

## 11. Piano di lavoro

1. Setup del repo, progetto Android e workflow GitHub con APK firmata (APK vuota installabile).
2. Lettura dei dati, Home con lista e filtri, Scheda con righe espandibili, Crediti.
3. TTS + normalizzatore + impostazioni di lettura + modalità guidata.
4. Riconoscimento vocale + motore parole chiave + alternative + domande su un'impostazione + test delle frasi.
5. Calcolatori (4) + scorciatoia microfono.
6. Rifiniture, verifica componenti offline, prima Release completa.

Sviluppo **tutte le fasi di fila**; la prova sul S24 si fa alla fine, sull'ultima Release.
