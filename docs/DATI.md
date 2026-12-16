# Dati base – Schede Canon EOS R10 + RF-S 18-150

Contenuto della cartella:
- `scenarios.json` – 35 schede/scenari (fonte unica dei dati dell'app)
- `img/<id>.jpg` – una foto per scenario (Wikimedia Commons, licenze libere)
- `credits.json` – autore/licenza/URL delle foto (da mostrare nell'app: obbligo CC BY / BY-SA)

## Schema di `scenarios.json`
- `meta`: titolo, lingua (it), fotocamera, obiettivo, fonte, note, `categories` (day/action/lowlight/other → etichetta)
- `scenarios[]`: `order`, `id` (= nome file immagine), `title`, `category`,
  `settings[]` → `{label, value, howto|null}` (howto = come impostarlo con tasti/ghiere/menu),
  `tip` (consiglio), `photo` → `{file, scene, title, author, license, url}`
- Testi con markdown leggero (**grassetto**, *corsivo*). Nomi di menu in italiano con originale inglese tra [parentesi].

## Glossario dei comandi R10 (per icone/UI)
Ghiera modi (A+, SCN, Fv, P, Tv, Av, M, B, C1/C2, video) · Ghiera principale (sopra, vicino allo scatto) · Ghiera rapida (posteriore) · M-Fn (sopra; + ghiera: ISO, drive, AF, WB, comp. flash) · Q/SET (menu rapido) · MENU · INFO · ▲ ISO · ◄ drive/autoscatto · ★ blocco esposizione (AE lock) · AF start · Multi-controller (joystick) · Blocco multifunzione · Anello obiettivo unico fuoco/controllo (il 18-150 non ha interruttori IS né AF/MF).

## Funzioni dell'app originale (web, da replicare o estendere)
Griglia di schede con foto, filtri per categoria, interruttore "mostra come si imposta", legenda icone, stampa A4 a 2 colonne.

## Note
Valori indicativi, verificati sulla guida avanzata Canon R10 e su fonti di esperti. Alcune foto sono approssimazioni della scena (low, fl, tl, vid) e alcune mostrano persone riconoscibili (grp, port, selfie, vid): valuta se sostituirle in un'app pubblica.
