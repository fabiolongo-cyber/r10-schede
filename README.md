# PhotoSupport

App Android personale che aiuta a usare la **Canon EOS R10 con RF-S 18-150**: scegli la situazione dalla lista oppure descrivila a voce, e l'app apre la scheda con le impostazioni consigliate e come regolarle sulla macchina. La scheda si può anche farsi leggere a voce. In più: misura della luce con la fotocamera del telefono, calcoli di scatto (stelle senza scie, foto non mosse, zona nitida, time-lapse), sole e luna, cielo notturno con realtà aumentata, luoghi vicini e i tuoi punti di ripresa con il periodo migliore. Quasi tutto funziona **offline**: internet serve solo per scaricare le orbite dei satelliti e per cercare luoghi vicini su OpenStreetMap.

Progetto completo: [docs/PROGETTO.md](docs/PROGETTO.md) · Schema dei dati: [docs/DATI.md](docs/DATI.md)

## Funzioni

- **35 schede** (Giorno, Azione, Poca luce, Altro) con foto, impostazioni, "come si imposta" (tocca la riga) e consiglio.
- **Descrivi la scena**: premi il microfono e parla, per esempio "bambini che giocano a calcio al tramonto". L'app apre la scheda migliore e propone fino a 2 alternative. Puoi anche scrivere la frase.
- **Chiedi**: sulla scheda aperta, "come imposto l'ISO?" evidenzia e legge solo quella riga.
- **Lettura vocale**, con la modalità scelta nelle Impostazioni:
  - valori + come si imposta;
  - valori + consiglio;
  - passo-passo guidato, con i comandi vocali "avanti", "ripeti", "indietro" e "stop".
- **Calcoli di scatto**: stelle senza scie (regola 500 e NPF), foto non mosse, zona nitida (profondità di campo e iperfocale), time-lapse.
- **Sole e luna**: ora d'oro e ora blu, dove sorgono e tramontano sole e luna (GPS o città, calcolo offline).
- **Misura la luce**, **Cielo notturno**, **Trova nel cielo** (realtà aumentata e mappa del cielo), **Luoghi** (luoghi vicini e i tuoi punti di ripresa).
- **Scorciatoie**:
  - riquadro "Descrivi la scena" nel pannello rapido;
  - pressione lunga sull'icona → "Descrivi la scena" o "Calcoli di scatto".

## Installare l'app sul telefono

1. Dal telefono apri la pagina **Releases** del repository e scegli la più recente (*Latest*).
2. Tocca il file `PhotoSupport-1.0.N.apk` per scaricarlo.
3. Aprilo. La prima volta Android chiede di consentire "Installa app sconosciute" per il browser: consenti e torna indietro.
4. Gli aggiornamenti si installano sopra la versione precedente, mantenendo le impostazioni.

**Componenti offline (una volta sola).** Su Samsung vai in *Impostazioni › Gestione generale › Lingua*. Lì scarica l'italiano sia per il *riconoscimento vocale* sia per la *sintesi vocale*. Nell'app, *Impostazioni › Componenti offline* mostra se sono installati.

## Come funziona la compilazione

Ogni **push su `main`** avvia [.github/workflows/build.yml](.github/workflows/build.yml), che:

1. esegue i test (tra cui ~100 frasi di prova per il riconoscimento della scena);
2. compila l'APK firmata;
3. crea una **Release** `build-N` con l'APK allegata.

Le pull request eseguono solo test e build di verifica.

### Chiave di firma (una volta sola)

L'APK deve essere firmata sempre con la stessa chiave, altrimenti gli aggiornamenti non si installano sopra. La chiave **non va mai nel repository**: si salva nei GitHub Secrets.

1. Genera la chiave sul PC (PowerShell; scegli tu una password e conservala):

   ```powershell
   keytool -genkeypair -v -keystore r10schede.jks -alias r10schede -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=R10 Schede"
   ```

2. Convertila in testo base64:

   ```powershell
   [Convert]::ToBase64String([IO.File]::ReadAllBytes("$PWD\r10schede.jks")) | Set-Content keystore.b64
   ```

3. Su GitHub apri *Settings › Secrets and variables › Actions › New repository secret* e crea:

   | Nome | Valore |
   |---|---|
   | `KEYSTORE_BASE64` | il contenuto di `keystore.b64` |
   | `KEYSTORE_PASSWORD` | la password scelta |
   | `KEY_ALIAS` | `r10schede` |
   | `KEY_PASSWORD` | la stessa password |

4. Conserva `r10schede.jks` in un posto sicuro (non nel repo). Se la perdi, dovrai disinstallare l'app per installare le versioni firmate con una chiave nuova.

## Modificare i contenuti

I dati sono in `app/src/main/assets/`. Basta modificarli e fare push: GitHub ricompila e pubblica una nuova Release.

| File | Cosa contiene |
|---|---|
| `scenarios.json` | Le schede: titolo, categoria, impostazioni, come si imposta, consiglio, foto |
| `img/<id>.jpg` | Una foto per scheda (max 1080 px) |
| `keywords.json` | Parole chiave per riconoscere la scena dalla frase. Le regole sono nel campo `_info`. Se aggiungi una scheda, aggiungi anche le sue parole chiave: un test lo verifica |
| `tts_dictionary.json` | Pronuncia di sigle e simboli per la lettura vocale |
| `credits.json` | Autore e licenza delle foto |

Se il riconoscimento sbaglia una frase che usi spesso, aggiungi la frase in `SceneMatcherTest.kt` e una parola chiave in `keywords.json`.

## Struttura del codice

```
app/src/main/java/it/r10schede/
  data/       modelli e lettura dei JSON
  match/      motore frase → scenario (offline, parole chiave)
  voice/      riconoscimento vocale, sintesi vocale, normalizzatore del testo parlato
  calc/       calcolatori foto e orari del sole
  settings/   preferenze (DataStore)
  ui/         schermate Jetpack Compose
  tile/       riquadro del pannello rapido
```

Kotlin + Jetpack Compose (Material 3), minSdk 29, targetSdk 36. Nessuna libreria di rete o tracciamento.

## Crediti delle foto

Le foto vengono da Wikimedia Commons, con licenze libere. Le licenze CC BY e CC BY-SA richiedono di citare autore e licenza: i crediti sono qui sotto e nell'app (*Impostazioni › Crediti foto e info*). Sono state solo ridimensionate.

| Scheda | Foto | Autore | Licenza |
|---|---|---|---|
| Il tuo obiettivo: RF-S 18-150 | [Canon EOS R50 mit Canon RF-S 18-150mm F3.5-6.3 IS STM Objektiv 31.12.2025.jpg](https://commons.wikimedia.org/wiki/File:Canon_EOS_R50_mit_Canon_RF-S_18-150mm_F3.5-6.3_IS_STM_Objektiv_31.12.2025.jpg) | SmallSonMarex | CC0 |
| Auto-tutto / famiglia | [Family Picnic Near Orchard Point Marina.jpg](https://commons.wikimedia.org/wiki/File:Family_Picnic_Near_Orchard_Point_Marina.jpg) | Rick Obst | CC BY 2.0 |
| Modi SCN utili (ghiera su SCN) | [Canon EOS R10 22 nov 2022c.jpg](https://commons.wikimedia.org/wiki/File:Canon_EOS_R10_22_nov_2022c.jpg) | 昼落ち | CC BY-SA 4.0 |
| Paesaggio | [Lake Sylvester during the sunrise, Kahurangi, New Zealand.jpg](https://commons.wikimedia.org/wiki/File:Lake_Sylvester_during_the_sunrise,_Kahurangi,_New_Zealand.jpg) | Michal Klajban | CC BY-SA 4.0 |
| Ritratto | [Fashionable woman and bokeh (Unsplash).jpg](https://commons.wikimedia.org/wiki/File:Fashionable_woman_and_bokeh_(Unsplash).jpg) | chelsea ferenando chelferen | CC0 |
| Gruppo / amici | [Girls at Columbia University.jpg](https://commons.wikimedia.org/wiki/File:Girls_at_Columbia_University.jpg) | Presta | CC BY-SA 2.0 |
| Sport / azione / bambini | [Osaka07 D6A M200M final race.jpg](https://commons.wikimedia.org/wiki/File:Osaka07_D6A_M200M_final_race.jpg) | Eckhard Pecher (Arcimboldo) | CC BY 2.5 |
| Animali / uccelli / natura | [Kaka flying with wings spread.jpg](https://commons.wikimedia.org/wiki/File:Kaka_flying_with_wings_spread.jpg) | Pseudopanax at English Wikipedia | Public domain |
| Panning (auto, moto, bici) | [QJMOTOR Race 600 on Chaoyang North Road.jpg](https://commons.wikimedia.org/wiki/File:QJMOTOR_Race_600_on_Chaoyang_North_Road.jpg) | TurnOnTheNight | CC BY-SA 4.0 |
| Viaggio / città / strada | [Sunset In The Old Town Bucharest Romania Travel Photography (214564767).jpeg](https://commons.wikimedia.org/wiki/File:Sunset_In_The_Old_Town_Bucharest_Romania_Travel_Photography_(214564767).jpeg) | Giuseppe Milo | CC BY 3.0 |
| Architettura / chiese | [Finishing of the Western facade of the Kazan Cathedral.jpg](https://commons.wikimedia.org/wiki/File:Finishing_of_the_Western_facade_of_the_Kazan_Cathedral.jpg) | Александр Байдуков | CC BY-SA 4.0 |
| Interni / poca luce | [DZ6 2644 Cozy candlelit dinner tables set for an intimate evening at a charming Thai restaurant.jpg](https://commons.wikimedia.org/wiki/File:DZ6_2644_Cozy_candlelit_dinner_tables_set_for_an_intimate_evening_at_a_charming_Thai_restaurant.jpg) | PattayaPatrol | CC BY-SA 4.0 |
| Concerti / teatro / spettacoli | [Guitarist performs on stage during a nighttime concert.jpg](https://commons.wikimedia.org/wiki/File:Guitarist_performs_on_stage_during_a_nighttime_concert.jpg) | Shixart1985 | CC BY 2.0 |
| Notte / stelle (treppiede) | [Copper Breaks State Park with the Milky Way Galaxy.jpg](https://commons.wikimedia.org/wiki/File:Copper_Breaks_State_Park_with_the_Milky_Way_Galaxy.jpg) | Matthew T Rader | CC BY-SA 4.0 |
| Fuochi d'artificio (treppiede) | [Fireworks in night sky, Rostov-on-Don, Russia.jpg](https://commons.wikimedia.org/wiki/File:Fireworks_in_night_sky,_Rostov-on-Don,_Russia.jpg) | Vyacheslav Argenberg | CC BY 4.0 |
| Acqua setosa / cascate (treppiede) | [Khlong Lan Waterfall 2.jpg](https://commons.wikimedia.org/wiki/File:Khlong_Lan_Waterfall_2.jpg) | WWinnz | CC BY-SA 4.0 |
| Tramonto / controluce | [Leigh-on-Sea beach sunset (Unsplash).jpg](https://commons.wikimedia.org/wiki/File:Leigh-on-Sea_beach_sunset_(Unsplash).jpg) | Joshua Fuller joshuafuller | CC0 |
| Neve / spiaggia / luce forte | [Mountains in snow, Mountain lake, Chola Valley, Nepal, Himalayas.jpg](https://commons.wikimedia.org/wiki/File:Mountains_in_snow,_Mountain_lake,_Chola_Valley,_Nepal,_Himalayas.jpg) | Vyacheslav Argenberg | CC BY 4.0 |
| Fiori / dettagli ravvicinati | [Pink flower macro (8984430014).jpg](https://commons.wikimedia.org/wiki/File:Pink_flower_macro_(8984430014).jpg) | Sheila Sund from Salem, United States | CC BY 2.0 |
| Cibo / still life | [Margherita pizza on plate 2.jpg](https://commons.wikimedia.org/wiki/File:Margherita_pizza_on_plate_2.jpg) | Shisma | CC BY 4.0 |
| Con flash incorporato | [The built in flash of a SLR camera, Pentax MZ-30, firing 1.jpg](https://commons.wikimedia.org/wiki/File:The_built_in_flash_of_a_SLR_camera,_Pentax_MZ-30,_firing_1.jpg) | W.carter | CC BY-SA 4.0 |
| Time-lapse | [Warner Wetlands big sky time-lapse video (49985262447).jpg](https://commons.wikimedia.org/wiki/File:Warner_Wetlands_big_sky_time-lapse_video_(49985262447).jpg) | BLM Oregon & Washington | Public domain |
| Video | [Video recording behind Shibuya Stream.jpg](https://commons.wikimedia.org/wiki/File:Video_recording_behind_Shibuya_Stream.jpg) | Syced | CC0 |
| Luna (treppiede) | [Full moon over Gullmarn fjord at Holma Marina 2.jpg](https://commons.wikimedia.org/wiki/File:Full_moon_over_Gullmarn_fjord_at_Holma_Marina_2.jpg) | W.carter | CC BY-SA 4.0 |
| Scie di luci di auto (treppiede) | [Long exposure of Hong Kong street (125873797).jpg](https://commons.wikimedia.org/wiki/File:Long_exposure_of_Hong_Kong_street_(125873797).jpg) | Jan Philipp Kohrs | CC BY 3.0 |
| Feste e cerimonie al chiuso | [Italy - birthday cake with candles 5.jpg](https://commons.wikimedia.org/wiki/File:Italy_-_birthday_cake_with_candles_5.jpg) | Francesca Cesa Bianchi, Milano | CC BY-SA 3.0 it |
| Zoo e acquario (dietro un vetro) | [Giraffes - Copenhagen Zoo - DSC09012.JPG](https://commons.wikimedia.org/wiki/File:Giraffes_-_Copenhagen_Zoo_-_DSC09012.JPG) | Daderot | CC0 |
| Escursioni / montagna | [Hiking trail at Námafjall Mountain, Iceland, 20240716 1140 1373.jpg](https://commons.wikimedia.org/wiki/File:Hiking_trail_at_N%C3%A1mafjall_Mountain,_Iceland,_20240716_1140_1373.jpg) | Jakub Hałun | CC BY 4.0 |
| Animali domestici in casa | [Domestic shorthair cat portrait in grass.jpg](https://commons.wikimedia.org/wiki/File:Domestic_shorthair_cat_portrait_in_grass.jpg) | <a href="https://pixnio.com/media/grey-domestic-cat-nose- | CC0 |
| Selfie e vlog | [A woman taking selfie on Luoyang Bridge, Quanzhou (20201001150243).jpg](https://commons.wikimedia.org/wiki/File:A_woman_taking_selfie_on_Luoyang_Bridge,_Quanzhou_(20201001150243).jpg) | N509FZ | CC BY-SA 4.0 |
| Panoramica e alto contrasto | [Sumas Mountain panorama.jpg](https://commons.wikimedia.org/wiki/File:Sumas_Mountain_panorama.jpg) | The Cosmonaut | CC BY-SA 2.5 ca |
| Nebbia, foschia e pioggia | [Morning fog at some trees by Keravanjoki river in Vantaa, Finland, 2021 October.jpg](https://commons.wikimedia.org/wiki/File:Morning_fog_at_some_trees_by_Keravanjoki_river_in_Vantaa,_Finland,_2021_October.jpg) | Ximonic (Simo Räsänen) | CC BY 3.0 |
| Da finestra, auto o treno | [Train window landscape (24014361208).jpg](https://commons.wikimedia.org/wiki/File:Train_window_landscape_(24014361208).jpg) | James Petts from London, England | CC BY-SA 2.0 |
| Silhouette | [Silhouette of a fisherman standing on his pirogue at sunset with orange clouds in Don Det Si Phan Don Laos.jpg](https://commons.wikimedia.org/wiki/File:Silhouette_of_a_fisherman_standing_on_his_pirogue_at_sunset_with_orange_clouds_in_Don_Det_Si_Phan_Don_Laos.jpg) | Basile Morin | CC BY-SA 4.0 |
| Se qualcosa non va | [Olympus mirrorless camera.jpg](https://commons.wikimedia.org/wiki/File:Olympus_mirrorless_camera.jpg) | AlbertGy | CC BY 4.0 |
