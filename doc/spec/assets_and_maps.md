# Karten und Grafik von der KI (Entwurf, 11.12.2026)

Ziel: Auch die 2D-Karten und alle Figuren (Spieler, NPCs, Enemy) samt Grafik
entstehen durch die KI.  Es gelten dieselben Regeln wie fuer Zonen, Enemy und
Raetsel: Die KI liefert **Daten** (Kartenlayout, Bilder), nie Code; alles geht
durch einen Validator; die Kosten traegt der Schluessel des Spielers, der die
Erzeugung ausloest (BYOK).

Der Plan trennt zwei Dinge, die die KI unterschiedlich gut kann:

| Teil | Wer | Warum |
| --- | --- | --- |
| **Kartenlayout** (welche Kachel wo) | Sprachmodell (Claude/ChatGPT) liefert eine Beschreibung, ein Generator im Code legt die Kacheln | Sprachmodelle sind schlecht darin, 64 × 64 Zeichen fehlerfrei zu zaehlen, aber gut in „Fluss von Nord nach Sued, Dorf am Ostufer“ |
| **Grafik** (Kacheln, Sprites) | Bild-API (z. B. OpenAI `gpt-image-*`) | nur Bildmodelle erzeugen Bilder; Claude kann sie beurteilen, aber nicht malen |

## Platzhalter-Grafik (Stand 13.12.2026)

Bis echte Grafik feststeht, zeichnet der Client die Karte in Schwarz-Weiss.
Die Haut ist austauschbar: `MapView` fragt nur das Interface
`MapGraphics` (src/client/world/map_graphics.aiml) nach Textur-Namen und
Bildgroessen.

| Grafik | Woher | Wahl |
| --- | --- | --- |
| `PlaceholderGraphics` | zur Laufzeit gemalt (`PlaceholderPainter`), Asset-Cache `pl_*` | Standard |
| `ImageGraphics` | Dateien in assets/map/ (PixelLab) und PixelLab-Saetze neuer Zonen | `TU_GRAPHICS=images` |

Platzhalter: Boden als Muster (Weg Punktraster, Wasser Wellenstriche, Wald
schwarz mit Tupfen, Fels Kreuzschraffur, Wand schwarz, Dielen Fugen), Kanten
als schwarze Linie.  Objekte als Umrisse: Haus = Rechteck mit Tuer und zwei
Fenstern, Baum = Kreis auf Stamm, Zaun, Theke, Tisch, Brunnen (Ring mit
Wellen); Gegenstaende (Fass, Kiste, Truhe) = Quadrat mit Punkt; NPCs = Smiley
(nahe der Kartenmitte, ihre Kachel ist blockiert);
unbekannte Arten als Rechteck mit Kreuz.  Der Held bleibt das vorhandene
Sprite (`hero_image 1`), sonst ein Strichmaennchen.  Eine neue Grafik
implementiert `MapGraphics` und kommt in `MapView.graphics_choose`.

## Karten

### Aufbau

Eine Zone ist eine Kachelkarte, z. B. 64 × 48 Kacheln zu **32 × 32 Pixeln**
(festgelegt am 11.12.2026), mit
Layers: Boden, Hindernisse, Deko, Kollision (aus den Kacheln abgeleitet).

### Ablauf

1. **Plan von der KI** (Teil von `WorldFragment`, neues Feld am Ende
   `map: MapPlan`): grobe Bereiche und Merkmale aus einem Katalog, z. B.
   `fluss`, `path`, `forest_dense`, `clearing`, `felswand`, `see`, `siedlung`,
   je mit Lage (Richtung oder grobe Koordinaten im 8 × 6-Raster), Groesse und
   Verbindungen.  Orte, NPCs, Enemy und Raetsel bekommen eine Lage im Plan.
2. **Generator im Server (Code, deterministisch mit Seed)**: macht aus dem Plan
   die Kachelkarte: Rauschen fuer natuerliche Raender, Wege per Pfadsuche,
   Autotiling fuer Uebergaenge (Gras↔Wasser).  Gleicher Plan + Seed ergibt
   immer dieselbe Karte; gespeichert werden nur Plan und Seed (klein), die
   Karte kann jederzeit neu gebaut werden.
3. **Validator** prueft die fertige Karte:
   - Jeder Ausgang ist von jedem anderen Ausgang aus erreichbar (Flutfuellung).
   - Jeder Place, NPC, Raetsel-Eingang ist erreichbar.
   - Ausgaenge liegen am richtigen Rand und passen zur Nachbarzone (Uebergang
     an derselben Stelle).
   - Kein Enemy steht auf der Startkachel; Anteil begehbarer Flaeche in Grenzen.
   Ist etwas nicht erreichbar, repariert der Generator (Weg schlagen) oder der
   Plan geht mit Fehlermeldung an die KI zurueck.

### Tilesets

Ein Tileset je Terrain (`forest`, `swamp`, `coast` …) mit festen Kachel-Rollen
(Boden, Rand-Varianten fuer Autotiling, Hindernis, Deko).  Phasen:

1. **Fester Satz** (handgemacht oder einmal generiert und kuratiert): sofort
   spielbar, einheitlicher Stil.
2. **Generierte Varianten**: Die Bild-API erzeugt je Welt oder Region eine
   Abwandlung (Farbstimmung, Deko-Kacheln), auf Basis der festen Vorlage als
   Referenzbild, damit Kanten und Raster passen.

## Figuren und Sprites

### Was gebraucht wird

Je Figur ein Spritesheet, 32 × 32 Pixel je Bild (eine Kachel; grosse
Enemy belegen 2 × 2 Kacheln), vier Richtungen,
Bewegungen `stand`, `gehen` (4 Bilder), `strike` (3 Bilder), `was_hit`,
spaeter `zaubern`.

### Ablauf

1. **Beschreibung von der KI** (Sprachmodell): Aussehen aus Marken, Rasse,
   Ausruestung, Fraktion, Stilvorgaben der Welt; als Datensatz mit
   Grundgestalt aus einem Katalog (`humanoid`, `vierbeiner`, `flieger`,
   `kriecher`, `schwebend`), Groesse und Farbpalette.
2. **Bild von der Bild-API**: Zuerst ein Referenzbild der Figur in Seitenansicht
   im Stil der Welt (Pixel-Art, begrenzte Palette, transparenter Hintergrund).
   Daraus die Bilder fuer Richtungen und Bewegungen, mit dem Referenzbild als
   Eingabe, damit die Figur gleich aussieht.
3. **Nachbearbeitung im Code**: auf Raster herunterrechnen, Palette auf die
   Weltpalette zwingen (Farben quantisieren), Hintergrund entfernen, in das
   Spritesheet-Raster legen.  Das macht den Stil einheitlich, auch wenn das
   Bildmodell schwankt.  Werkzeug dafuer: `src/shared/assetprep/`
   ([asset_prep.md](asset_prep.md)).
4. **Validator** (Code, optional plus Sprachmodell mit Bildeingabe):
   Abmessungen, Transparenz am Rand, Farben nur aus der Palette, Figur fuellt
   das Raster (nicht leer, nicht abgeschnitten), aufeinanderfolgende Bilder
   aehnlich genug.  Claude kann zusaetzlich ein Kontaktblatt ansehen und
   pruefen, ob die Bilder dieselbe Figur zeigen und nichts Unpassendes
   enthalten.

Faellt eine Pruefung durch oder fehlt Geld/Key, nimmt das Spiel ein
**Ersatz-Sprite** aus dem festen Satz je Grundgestalt, eingefaerbt mit der
Palette der Figur.  Das Spiel bleibt immer spielbar.

### Realistische Erwartung

Bildmodelle liefern heute gute Einzelbilder, aber saubere, gleichmaessige
Animationsbilder sind noch der unsichere Teil.  Darum zwei Stufen:

- **Stufe A**: Generiert wird das Aussehen (Kopf, Kleidung, Farben) als
  Teile, die auf ein festes, animiertes Grundgeruest je Grundgestalt gelegt
  werden (Paper-Doll).  Animation stabil, Aussehen individuell.
- **Stufe B**: Ganze Spritesheets generiert, wenn Qualitaet und Pruefung
  reichen.

## Ablage und Cache

- Bilder werden nach Inhalts-Hash (SHA-256) abgelegt, z. B. in Kontor
  (`assets/<realm_id>/<hash>.png`), mit einem Eintrag, wer sie wann mit welchem
  Prompt erzeugt hat (ohne Schluessel).
- Erzeugt wird **einmal je Figur bzw. Tileset**, nicht je Spieler: Wer eine
  Zone betritt, laedt die vorhandenen Bilder.  Ein NPC wird erst gemalt, wenn
  ihn zum ersten Mal jemand sieht.
- Der Client cached Bilder lokal (Browser-Cache, Hash im Namen, unveraenderlich).
- Der Server nimmt hochgeladene Bilder nur nach seinem eigenen Validator an
  (Format, Groesse, Palette), wie bei allem, was ein Client schickt.

## Kosten je Spieler-Schluessel

Grobe Rechnung, Preise aendern sich und muessen vor dem Start geprueft werden
(Preisliste der Anbieter):

| Erzeugung | Haeufigkeit | Groessenordnung |
| --- | --- | --- |
| Kartenplan (Text) | je neue Zone | wenige Cent oder weniger |
| Figur Stufe A (Referenz + Teile) | je neue Figur, einmal | einige Cent |
| Figur Stufe B (ganzes Spritesheet, mehrere Bilder) | je neue Figur, einmal | einige Cent bis ueber zehn Cent |
| Tileset-Variante | je World/Region, selten | einige Cent bis ueber zehn Cent |

Bildpreise liegen bei OpenAI je nach Modell, Groesse und Qualitaet grob
zwischen unter einem Cent und knapp zwanzig Cent pro Bild.  Weil alles nach dem
ersten Erzeugen geteilt wird, zahlt der Entdecker einer Zone mehr als ein
Spieler, der durch bekannte Gegenden laeuft.  Deshalb:

- Der Client zeigt vor dem Erzeugen die geschaetzten Kosten und ein
  Tagesbudget, das der Spieler selbst setzt.
- Ohne Budget oder Schluessel: Ersatz-Sprites und fester Tileset, Spiel geht
  weiter.
- Auf dem Bildschirm sieht man, wer eine Figur oder Gegend „gemalt“ hat
  (kleine Ehre fuer den Entdecker).

## Umsetzung in Schritten

1. Kachelkarte und Generator aus festem Plan (ohne KI), Erreichbarkeits-
   Validator mit Tests; fester Tileset, Ersatz-Sprites je Grundgestalt.
2. `MapPlan` von der KI, Rueckmeldung bei Fehlern.
3. Bild-Pipeline Stufe A (Paper-Doll), Nachbearbeitung, Palette, Ablage nach
   Hash, Kostenanzeige und Budget im Client.
4. Tileset-Varianten je Welt.
5. Stufe B, wenn die Qualitaet reicht.

## Offen

- Weltpalette festlegen (Kachelgroesse steht: 32 Pixel).
- Bild-API nur OpenAI oder auch andere Anbieter (Schluessel je Anbieter)?
  Bildaufrufe aus dem Browser brauchen ggf. den Proxy ohne Speicherung
  (siehe Architektur).
- Wer bezahlt die Spieler-Figur beim Anlegen, wenn noch kein Schluessel da ist
  (Ersatz-Sprite, spaeter nachmalen)?

## Wald-Satz und PixelLab-Böden (16.12.2026)

Nikolai: "helle Grasstellen und kantige Sachen".  Ursache: `tile_forest_*` war
noch der helle PixelLab-Satz (Limettengras), neben Nikolais dunklem Gras
(`tile_path_0`) entstanden helle Ränder und eckige Kanten.  Jetzt:

- `tile_forest_*` umgefärbt: das helle Gras jeder Kachel ist pixelgenau durch
  `tile_path_0` ersetzt, der Wald abgedunkelt.  Übergänge sind nahtlos, der
  Wald bleibt aber eine flache Fläche.
- Keine von PixelLab gemalten Boden-Sätze mehr (`ZoneTravel.paint_ground` 0,
  `ImageGraphics.painted_ground` 0).
- Gewünscht von Nikolai: ein dunkler Wald-Satz wie Wasser/Fels (16
  Wang-Kacheln, 32 px, Grund = `tile_path_0`, Wald = dichtes Unterholz oder
  Baumkronen), dann ersetzt er die umgefärbten Kacheln 1:1.
