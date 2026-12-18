# Asset-Werkzeug: Sets auf Kachelgroesse bringen (17.12.2026)

`src/tools/asset_prep_main.aiml` liest Asset-Sets ein und macht daraus
Spielgrafik im 32-px-Raster: KI-Sheets (PixelLab, gpt-image), Tilesheets und
Ordner mit schon geschnittenen Bildern.  Es arbeitet nur mit Bilddaten; ein
Modell liefert dabei nie Code (CLAUDE.md).  Die Klassen liegen in
`src/shared/assetprep/`, damit der Server sie spaeter fuer PixelLab-Antworten
nutzen kann (Nachbearbeitung, assets_and_maps.md „Figuren“ Schritt 3).

```bash
. ~/aiml-venv/env
# KI-Sheet mit vielen Objekten, Namen in Lesereihenfolge, Farben der Welt:
aiml src/tools/asset_prep_main.aiml -- sheet.png --out /tmp/set --names namen.txt --palette assets/map
# Ordner mit geschnittenen Bildern (je Datei ein Objekt):
aiml src/tools/asset_prep_main.aiml -- tileset_assets/set1 --out /tmp/set
# Bodenkacheln (randlos deckend), mit Naht-Pruefung:
aiml src/tools/asset_prep_main.aiml -- boden.png --mode tiles --out /tmp/boden
```

Ergebnis je Eingabe in `<out>/<stamm>/`: ein PNG je Objekt oder Kachel,
`manifest.json` und `vorschau.png`.

```mermaid
flowchart LR
  A[Sheet / Ordner] --> B[PixelGrid<br/>Raster messen]
  B --> C[BackgroundCutter<br/>freistellen]
  C --> D[Downscaler<br/>pixelgenau]
  D --> E[PaletteFit<br/>optional]
  E --> F{Modus}
  F -->|objects| G[ObjectFinder]
  F -->|tiles| H[32er-Raster + Naht]
  F -->|single| I[knapp zuschneiden]
  G --> J[auf Kacheln auffuellen]
  H --> K[PNG + manifest.json + vorschau.png]
  I --> J --> K
```

## 1. Optionen

| Option | Vorgabe | Bedeutung |
| --- | --- | --- |
| *Eingaben* | – | Bilddateien (PNG/JPG/WebP) oder Ordner |
| `--out` | `asset_out` | Zielordner |
| `--mode` | `auto` | `objects` (Sheet zerlegen), `tiles` (32er-Raster), `single` (ganzes Bild ist ein Objekt); `auto`: Datei = objects, Ordner = single |
| `--pixel` | 0 = messen | Bildpunkte je Kunst-Pixel der Quelle |
| `--tile` | 32 | Kachelgroesse des Spiels |
| `--tolerance` | 0 = aus dem Rand | Abstand zur Hintergrundfarbe |
| `--step` | 24 | groesster Farbsprung, ueber den die Freistellung weiterlaeuft |
| `--spill` | 2 | Ringe Farbsaum, die bei Magenta/Gruen mit entfernt werden |
| `--gap` | 1 | Teile so nah beieinander gehoeren zu einem Objekt |
| `--min-area` | 6 | kleinere Objekte (Pixel) fallen weg |
| `--cover` | 50 | Deckung in %, ab der ein verkleinertes Pixel deckt |
| `--pad` | 1 | auf ganze Kacheln auffuellen (unten mittig); 0 = knapp |
| `--palette` | – | Vorlage (PNG oder Ordner, z. B. `assets/map`) fuer die Farben |
| `--colors` | 64 | Groesse der Palette |
| `--names` | – | Textdatei, ein Name je Zeile (`#` = Kommentar), Lesereihenfolge |
| `--zoom` | 2 | Vergroesserung der Vorschau |
| `--ignore-alpha` | 0 | 1 = Alphakanal der Quelle verwerfen, Hintergrund nur nach Farbe |
| `--pocket` | 8 | eingeschlossene Flaechen in Hintergrundfarbe ab so vielen Quellpixeln freistellen (nur heller Grund oder Schluesselfarbe); 0 = aus |
| `--boxes` | – | Textdatei mit Rahmen `name x y breite hoehe` (Quellpixel) statt Objektsuche |
| `--fringe` | 3 | Ringe Saum an weichen Kanten entfernen bzw. entmischen (flood-Fall); 0 = aus |
| `--soft` | 250 | Alpha-Quellen: halb durchsichtige Pixel in Hintergrundfarbe unter diesem Alpha zaehlen mit (weiche Schatten); 128 = nur Alpha, haelt duenne Beine |
| `--frames` | 0 | 1 = mit `--boxes` jeden Rahmen ganz ablegen (Animationsbilder mit gleichem Fusspunkt) |

Namen werden klein geschrieben, alles ausser `a-z 0-9 _ -` wird `_` (keine
Pfade aus Namen).  Ohne Namensliste heissen die Teile `<stamm>_00`, `_01` …

## 2. Hintergrund (BackgroundCutter)

Drei Faelle, im Protokoll als `background`:

- **alpha** – der Rand ist schon durchsichtig: Alpha < 128 ist Hintergrund.
  Dazu kommen halb durchsichtige Pixel in Hintergrundfarbe, die daran haengen
  (weiche Schattenreste einer frueheren Freistellung).  Deckende Pixel bleiben.
- **key** – satte Schluesselfarbe am Rand (Magenta, Gruen): alles nahe dieser
  Farbe und alles im selben Farbton (dunkler oder blasser, also Schlagschatten
  auf Magenta) wird durchsichtig, solange es am Hintergrund haengt; danach
  `spill` Ringe eingefaerbter Saumpixel.  Lila Kristalle (R und B deutlich
  verschieden) bleiben, weil ihr Farbton nicht passt.
- **flood** – unbunter, unruhiger Grund (dunkles Papier): Flutfuellung vom
  Rand, solange die Farbe nahe am Median des Randes liegt **und** der Sprung
  zum Nachbarn hoechstens `step` ist.  Der zweite Teil haelt an Umrisslinien
  an: das dunkle Innere einer Hoehle bleibt stehen.
- **Taschen** – eingeschlossene Flaechen in Hintergrundfarbe (zwischen
  Zaunstaeben, in Takelage, im Torbogen) erreicht die Flutfuellung vom Rand
  nicht.  Bei hellem Grund oder Schluesselfarbe waechst von jedem Pixel nahe
  der Hintergrundfarbe (Abstand <= Toleranz/2) eine eigene Fuellung nach
  denselben Regeln; ab `pocket` Quellpixeln wird sie Hintergrund.
- **Saum** (FringeCleaner, nur flood) – weiche Kanten bestehen aus
  Mischpixeln P = a·F + (1-a)·K aus Objektfarbe F und Hintergrund K; auf
  weissem Grund bleibt sonst ein heller Rand stehen.  Fuer jedes Objektpixel
  am Hintergrund ist F das Innenpixel im 5x5-Fenster mit dem groessten
  Abstand zu K, a die Projektion von P-K auf F-K.  a < 1/2: Pixel faellt weg;
  sonst wird es entmischt (P' = K + (P-K)/a).  Das laeuft `fringe` Ringe nach
  innen.  Randpixel ohne Innenpixel daneben (duenne Linien) fallen nur weg,
  wenn sie naeher als 2,5 x Toleranz an K liegen.
- **none** – im Modus `tiles`: Bodenkacheln sind randlos deckend, es wird nur
  der Alphakanal gehaertet.

## 3. Raster und Verkleinern (PixelGrid, Downscaler)

KI-Bilder zeichnen Pixel-Art vergroessert, aber nicht genau auf einem
ganzzahligen Raster.  PixelGrid misst je Zeile und Spalte die
Autokorrelation der Farbspruenge und sucht die Periode zwischen 2,5 und 16,
deren Vielfache am deutlichsten hervortreten (kleinste fast gleich gute, dann
Feinsuche).  Phasenverschiebungen zwischen Bildteilen stoeren so nicht.
Gemalte Sheets ohne Raster melden `detected: 0`; dann nimmt das Werkzeug 4
und schreibt einen Hinweis ins Protokoll.  Bilder unter 128 px gelten als schon
verkleinert (Pixel 1).

Gemessen an den Beispielen in `tileset_assets/`: Portal 6,0, Figuren-Sheet
(Magenta) 4, 3x-Kachelbild 3,0; das gemalte Objekt-Sheet hat kein Raster (4).

Der Downscaler nimmt je Zielpixel den Block der Quelle und daraus den Medoid
der inneren Blockhaelfte: eine Farbe, die wirklich vorkommt, kein Mittelwert.
So entstehen keine Mischfarben und kein Verwischen.  Ein Zielpixel deckt, wenn
mindestens `cover` % des Blocks Objekt sind; einzelne Loecher mit drei
deckenden Nachbarn werden geschlossen (zwei Durchgaenge), und Durchsicht, die
nicht mit dem Rand verbunden ist (Loch mitten im Objekt), bekommt die
Objektfarbe ihres Blocks.

Tipp: Sheets mit weicher, loechriger Freistellung (das Objekt-Sheet `1a9b…`,
Alpha in Blaettern und Steinen nur 40–110) mit `--cover 15` verarbeiten; mit
50 werden Baumkronen und Hoehlen fleckig.  So sind die Kartenobjekte in
`assets/map/obj_*.png` entstanden (doppelt vergroessert, siehe unten).

## 4. Objekte (ObjectFinder)

Zusammenhaengende Flaechen (8er-Nachbarschaft); Teile, deren Rahmen bis auf
`gap` Pixel zusammenkommen, werden ein Objekt.  Ist ein Teil weniger als ein
Viertel so gross wie sein Nachbar, reichen `gap + 2` (Stammfuss unter der
Tanne, Funken).  Zwei gleich grosse Grabsteine bleiben getrennt.  Reihenfolge
wie beim Lesen: Zeilen von oben, darin von links; in dieser Reihenfolge gelten
die Namen aus `--names`.

Jedes Objekt wird auf ganze Kacheln aufgefuellt, unten mittig (der Fuss steht
auf der Kachelkante).  `manifest.json` nennt beide Groessen.

Grenzen: Praesentations-Sheets mit Ueberschriften und Rahmen (Beispiel
`6a9c…`) zerfallen nicht sauber, weil Beschriftung und Rahmen Objekte sind.
Am besten taugen Sheets auf glattem Grund (Magenta, transparent, einfarbig).

## 5. Palette (PaletteFit)

`--palette` lernt aus allen deckenden Pixeln der Vorlage ein Histogramm (5 Bit
je Kanal) und nimmt die haeufigsten Farben, die sich um mindestens 24
unterscheiden, bis `--colors`.  Jede Farbe wird durch die naechste
Palettenfarbe ersetzt; Helligkeit zaehlt einfach, Buntheit (R−G, B−G) doppelt.
So wird helles Gras dunkles Gras (nicht braun), und neue Sets passen zur
dunklen Welt.  Farben, die die Vorlage nicht hat (blaues Dach), werden zur
naechsten vorhandenen (grau-blau).

## 6. Kacheln und Naht

`--mode tiles` schneidet das (verkleinerte) Bild in `tile` × `tile` ab der
linken oberen Ecke; Zellen mit weniger als einem Viertel Deckung fallen weg.
`seam` im Protokoll ist der mittlere Farbsprung je Kanal zwischen
gegenueberliegenden Raendern (der groessere von links/rechts und oben/unten):
0 = nahtlos kachelbar, ab etwa 15 sieht man die Kante, wenn die Kachel neben
sich selbst liegt (die „kantigen Uebergaenge“).

## 7. manifest.json

```json
{
  "source": "sheet.png", "mode": "objects", "pixel": 4.0, "detected": 1,
  "background": "key", "palette_colors": 64,
  "items": [ { "name": "house_red", "file": "house_red.png", "width": 64, "height": 64,
               "tiles_wide": 2, "tiles_high": 2, "left": 4, "top": 9, "seam": -1,
               "art_width": 63, "art_height": 62 } ],
  "notes": []
}
```

`left`/`top` ist die Lage auf dem verkleinerten Sheet, `art_*` die Groesse
vor dem Auffuellen.

## 8. Tests

`test/unit/test_asset_prep.aiml`: PNG-Rundreise, Raster 4 in einem
4x-Pseudozufallsbild (und keins in einem leeren), pixelgenau ohne
Mischfarben, Magenta mit Schatten und lila Kristall, dunkler Grund mit dunklem
Inneren, Objekte (getrennt / Fuss am Baum / Krume weg, Lesereihenfolge),
weisse Taschen, Saum auf Weiss (wegfallen und entmischen, `fringe 0`),
Sheet ohne Raster (`test/fixtures/asset_prep_no_grid.png`, frueher Absturz),
Palette (helles Gras wird dunkles Gras), ganzer Lauf mit Namensliste
(inklusive `../`), Auffuellen unten mittig, Protokoll, Vorschau, Naht-Wert
und falsche Eingaben.

## 9. Kartenobjekte im Spiel

`assets/map/obj_{house,tree,well,rock,stall,cave,standing_stone,dead_tree,crystal,brazier,stele}.png`
kommen aus dem Objekt-Sheet: `--pad 0 --cover 15 --palette assets/map`
(Kristall und Feuerschale ohne Palette, damit sie leuchten), dann pixelgenau
doppelt vergroessert.  `obj_brazier_cold.png` ist die Feuerschale ohne Flamme.
Die Groessen stehen in `ObjectImages` (src/client/world/sprite_images.aiml),
je Groesse gibt es ein Prefab `MapImage<b>x<h>` in map_view.aiml;
`test_sprite_images` prueft Bildgroesse = Tabelle, Prefab vorhanden und dass
die unterste Bildzeile gedeckt ist (nichts abgeschnitten, Beispiel: der
Brunnen war unten abgeschnitten).

## 10. Animierte Gegner

Spritesheets mit Animationen (Riesenspinne, Goblin, Ork) werden mit einer
Rahmenliste geschnitten, ein Rahmen je Bild, alle gleich gross und so gesetzt,
dass die Fuesse jeder Reihe auf derselben Zeile stehen:

    aiml src/tools/asset_prep_main.aiml -- spinne.png --pixel 2 --soft 128 --frames 1 --boxes doc/assets/boxes/giant_spider.txt
    aiml src/tools/asset_prep_main.aiml -- goblin.png --pixel 5 --soft 128 --frames 1 --boxes doc/assets/boxes/goblin.txt
    aiml src/tools/asset_prep_main.aiml -- ork.png    --pixel 4 --soft 128 --frames 1 --boxes doc/assets/boxes/orc.txt

Danach doppelt vergroessert (naechster Nachbar) nach
`assets/map/enemy_<art>_<walk|attack|death>_<blick>_<n>.png`; das Standbild
`enemy_<art>_<blick>.png` ist Laufbild 0.  Kantenlaenge, Fusszeile und
Bildzahlen stehen in `EnemyImages.animation_table`
(Spinne 96/84, 4/4/4; Goblin 74/68, 6/3/2; Ork 90/82, 6/3/3), die Prefabs
`MapEnemy<kante>` in `map_view.aiml`.  `EnemyAnimation` spielt Laufen (beim
Bewegen), Angriff (bei jedem Schlag) und Tod (`CombatField.fall`, das Bild
bleibt kurz liegen).  Tests: `test_enemy_animation.aiml`,
`test/ui/test_enemy_anim.aiml`.

## 11. Alle Saetze neu (17.12.2026)

Nach Saum- und Taschen-Fix sind alle Saetze im Spiel noch einmal durch das
Werkzeug gelaufen:

- **NPC-Figuren** (`npc_<rolle>_<blick>`, Magenta-Blatt `figuren`):
  `--pad 0`, Pixel 4 gemessen, 1:1 unten mittig in 68 x 68 (Fuss Zeile 55).
  Kein Magenta-Saum mehr; kleine eingeschlossene Taschen im Farbton der
  Schluesselfarbe (Loch im Hexenstab) fallen weg (bis 8 x `pocket` Pixel,
  groessere lila Flaechen bleiben).  Der Wegelagerer behaelt seine Groesse,
  nur seine Magenta-Saumpixel sind entfernt.
- **Runenportal** (`obj_portal`, `obj_gate`): `--mode single --pixel 10.15
  --pocket 0` (der lila Wirbel ist eine grosse Flaeche im Magenta-Farbton),
  unten mittig in 120 x 120.
- **Objekt-Sheet** (`obj_*`): Quelle mit Alphakanal; Saum- und Taschen-Fix
  greifen dort nicht, die Ausgabe ist bitgleich mit der vorigen.
- **Bodenkacheln**: deckend, Modus `tiles` stellt nichts frei; unveraendert.

## 12. Häuser-Sheet (18.12.2026)

Nikolais Sheet mit Häusern, Bausatz, Böden und Beiwerk
(`doc/assets/village_sheet_source.png`, 1536 × 1024, weiche Alpha-Maske).
Geschnitten mit Rahmen, damit Beschriftungen und Rauch draußen bleiben:

```
aiml src/tools/asset_prep_main.aiml -- doc/assets/village_sheet_source.png --pixel 2 --boxes doc/assets/boxes/village_sheet.txt
```

- Pixel 2 statt der gemessenen 4: die Häuser sind mit halben Pixeln gemalt;
  Pixel 4 verliert Fenstersprossen und Steinfugen.
- `--boxes` schneidet jetzt jeden Rahmen mit FrameTrim nach: Stücke vom
  Nachbarn am Rahmenrand (die Blume neben dem roten Baum) fallen weg
  (Test `boxes_run`).
- Ins Spiel kamen 12 Häuser und das Zelt, 24 Beiwerk-Teile
  (`assets/map/obj_<art>.png`, Liste im `VillageCatalog`).  Bausatzteile gehen
  an den Haus-Generator (`doc/spec/house_kit.md`).  Die Bodenstücke sind
  44 px groß und nicht nahtlos; sie sind nicht im Spiel.

## 13. Klippen- und Minen-Sheet (18.12.2026)

Zwei Sheets ohne Alphakanal auf dunklem Grund (`doc/assets/coast_sheet_source.png`,
`doc/assets/mine_sheet_source.png`).  Die Rahmen kamen aus einer Maske „Abstand
zur Grundfarbe > 30“, von Hand benannt und wo Teile zusammenhängen geteilt
(`doc/assets/boxes/coast_sheet.txt`, `mine_sheet.txt`).

```
aiml src/tools/asset_prep_main.aiml -- doc/assets/coast_sheet_source.png --pixel 2 --tolerance 16 --step 8 --boxes doc/assets/boxes/coast_sheet.txt
aiml src/tools/asset_prep_main.aiml -- doc/assets/mine_sheet_source.png --pixel 2 --tolerance 16 --step 8 --boxes doc/assets/boxes/mine_sheet.txt
```

- Mit der Toleranz aus dem Rand (Vorgabe) lief die Freistellung in dunkle
  Felsen, Tannennadeln und Baumhöhlen.  `--tolerance 16 --step 8` hält sie.
- Weggelassen: Laternen (der Lichtschein bleibt als dunkler Fleck), zwei
  kahle Bäume und die gelbe Tanne (Grund zwischen den Ästen bzw. ein Stück
  der Nachbartanne bleibt stehen), die Bodenkacheln (nicht im 32er-Raster),
  die Felsen im Wasser (Wasser als Grund) und die zwei Minen-Szenenbilder.
- Ergebnis: 58 Klippen-/Küstenteile `coast_*`, 104 Minenteile `mine_*`
  (`PropCatalog`, `src/shared/world/prop_catalog.aiml`).

## 14. Bausätze kachelbar machen: JoinKit (18.12.2026)

Nikolai: „Ja versuche es und zeige mir die Vorschaus.“  ChatGPT malt auch mit
Bausatz-Prompt (doc/spec/tile_joins.md) jedes Teil als freistehende Säule mit
Kontur an allen Seiten; nebeneinander entsteht an jeder Fuge eine Kerbe.
`JoinKit` (src/shared/assetprep/join_kit.aiml) richtet die Teile danach aus:

1. knapp um den Inhalt schneiden,
2. quer zur Fuge auf `--size` Pixel bringen (pixelgenau, Seitenverhältnis bleibt),
3. längs auf `--span` Pixel schneiden (0 = nächstes Vielfaches der Kachel);
   Mittelteile mittig (`--keep middle`) oder ab Anfang (`--keep start`, Stege:
   das untere Pfostenpaar fällt weg, das nächste Teil bringt seins mit),
   Endstücke (`--first`, `--last`) behalten ihre Außenseite,
4. Fugen angleichen: die ersten und letzten `--edge` Spalten (Achse `v`:
   Zeilen) jedes Teils werden dieselbe Randspalte aus dem ersten Mittelteil.
   Die Außenseite eines Endstücks bleibt.
5. optional `--unkey 1`: Magenta-Reste in Taschen (unter Seilen, hinter
   Bannern) durchsichtig machen; nicht bei lila Teilen.

```bash
aiml src/tools/asset_prep_main.aiml -- klippen.png --pad 0 --out /tmp/set
aiml src/tools/join_kit_main.aiml -- /tmp/set/klippen --axis h --size 96 --span 32 \
     --first klippen_06 --last klippen_07 --out /tmp/kit
aiml src/tools/join_kit_main.aiml -- /tmp/set/steg --axis v --size 48 --span 64 \
     --keep start --unkey 1 --last steg_04 --ground water --out /tmp/steg
```

Ergebnis: je Teil `<out>/<name>.png` und `vorschau.png` (Anfangsstücke,
Mittelteile, Endstücke aneinander, auf Gras oder Wasser).

Erster Satz im Spiel: der Klippen-Bausatz aus Nikolais Sheet, 8 Teile zu
32 × 96 px (`cliff_wall_a`, `_b`, `_crack`, `_vines`, `_flowers`, `_falls`,
`cliff_end_left`, `cliff_end_right`; PropCatalog, TileJoins-Familie
`cliff_wall`, Weltbibel).  `SettlementBuilder.ridges` beginnt jeden Felsrücken
mit `cliff_end_left`; `edge_chain` setzt Mittelteile und das rechte Endstück
genau dort, wo der Fels endet.

Test: `test/unit/test_join_kit.aiml` (Größe, gleiche Fugenspalten in beide
Richtungen, Endstück behält Kontur, Achse v, Magenta-Reste).
