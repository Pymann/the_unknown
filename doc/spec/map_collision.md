# Kachelkarte, Kollision und Tueren (11.12.2026)

Frage aus dem PixelLab-Test: Woher weiss das Spiel bei einem Dorf, wo man
laufen kann und wo eine Tuer ist?  Antwort: **nicht aus dem Bild.**  Die Grafik
(Tileset, Objekt-Sprites, z. B. von PixelLab) ist nur die Haut.  Begehbarkeit
und Tueren sind Daten in `WorldFragment.map` und laufen durch den Validator.
Ein fertig gemaltes Szenenbild taugt deshalb nicht als Spielkarte.

Baut auf [assets_and_maps.md](assets_and_maps.md) auf (Schritt 1 dort:
Kachelkarte und Erreichbarkeits-Validator).  Der `MapPlan` von der KI und
der Generator, der daraus die Kachelkarte baut, folgen spaeter.  Bis dahin
kann ein Fragment die Kachelkarte direkt mitbringen (handgeschrieben wie der
Startort) oder keine haben (`width` 0).

## Daten

Quelle: `src/shared/world/tile_map.aiml`, Feld `map` am Ende von
`WorldFragment`.

```json
"karte": {
  "breite": 20, "hoehe": 15,
  "boden": ["^^^^^^^..=..^^^~~..#", "..."],
  "objekte": [
    { "object_id": "herberge", "art": "haus", "pos_x": 3, "pos_y": 3,
      "breite": 4, "hoehe": 3,
      "has_door": true, "door_dx": 1, "door_dy": 2,
      "door_target_place_id": "start_town_inn" }
  ]
}
```

- **Boden**: eine Zeile je Kachelreihe, ein Zeichen je Kachel (32 × 32 px).

  | Zeichen | Boden | begehbar |
  | --- | --- | --- |
  | `.` | Gras | ja |
  | `=` | Weg | ja |
  | `:` | Sand | ja |
  | `~` | Wasser | nein |
  | `#` | Fels | nein |
  | `^` | Dichter Wald | nein |
  | `+` | Steg (Hafen, ohne eigene Kacheln) | ja |

- **Objekte** (Haus, Baum, Zaun, Brunnen …; Katalog `object_kinds` in der
  Weltbibel) blockieren ihre ganze Grundflaeche; ausgenommen die
  begehbaren Arten `MapCollision.passable` (Stege, Teppich, Torhaus,
  [settlements.md](settlements.md)).
- **Tuer**: eine Kachel am Rand der Grundflaeche (`door_dx`, `door_dy`
  relativ zur linken oberen Ecke).  Die Kachel davor (ausserhalb) ist der
  Zugang.  Wer die Tuerkachel betritt, wechselt zum Place `door_target_place_id`
  (Innenraum).  Bei einer Ecke zaehlt zuerst unten, dann oben, links, rechts.

## Kollision

`MapCollision.grid(map)` liefert je Kachel 0 frei, 1 blockiert, 2 Tuer.
Client (Laufen) und Server (Validator) benutzen dieselbe Klasse, also
dieselbe Auslegung.  `enterable` erlaubt freie und Tuerkacheln, `door_at`
nennt das Objekt, dessen Tuer auf einer Kachel liegt.

## Validator

`src/shared/world/map_validator.aiml`, aufgerufen vom `WorldValidator`, wenn
`map.width > 0`:

1. Groesse 8..128 je Seite; genau `height` Zeilen zu je `width` Zeichen aus
   dem Bodenkatalog.
2. Objekte: id eindeutig, Art im Katalog, ganz auf der Karte, keine
   Ueberlappung.
3. Tuer am Rand, Zugang auf der Karte, Ziel ist ein Place dieser Zone.
4. Erreichbarkeit (Flutfuellung ueber freie Kacheln, Tueren werden nicht
   durchlaufen): Jeder Ausgang hat eine freie Kachel an seinem Kartenrand,
   alle Ausgaenge haengen zusammen, jeder Tuerzugang ist erreichbar.

Schritt 4 laeuft nur, wenn 1–3 fehlerfrei sind.  Die Meldungen gehen wie beim
WorldValidator an das Modell zurueck.

## Grafik dazu (PixelLab-Test, 11.12.2026)

- Boden: PixelLab `create-tileset` liefert 16 Wang-Kacheln (32 px) fuer zwei
  Boeden mit Uebergang; der Client waehlt die Kachel nach den vier Ecken.
- Objekte: einzeln mit transparentem Hintergrund (`map-objects` bzw.
  `create-1-direction-object`), Groesse = Grundflaeche × 32 px.  Die
  Tuerposition geht als Text in den Prompt; massgeblich sind die Daten.

## Innenraeume

Ein Place kann einen Innenraum haben: `Place.inside` ist eine eigene Kachelkarte
(Boden `_` Dielen, `|` Wand).  Der Ausgang liegt immer am **unteren Rand**:
Der Validator prueft den Innenraum wie eine Zone mit einem Ausgang `south`.
Seine Meldungen beginnen mit `Interior from '<place_id>':`.  Tueren im
Innenraum fuehren (noch) nirgends hin.

## Client

`src/client/world/`:

- `HeroMovement`: Fusspunkt in Karten-Pixeln, Fussrechteck 18 × 7 px,
  Achsen getrennt gegen das Kollisionsraster (gleitet an Waenden entlang),
  88 px/s, Blickrichtung nach der staerkeren Achse.
- `MapView`: Doppelraster aus Wang-Kacheln (`assets/map/tile_<sentence>_<mask>`,
  Maske NW 8, NE 4, SW 2, SE 1), Objekte unten mittig auf ihrer
  Grundflaeche, Held in vier Richtungen.  Kamera folgt dem Helden und bleibt
  in der Karte; kleinere Karten stehen mittig.  Objekte wechseln die
  Zeichenebene, je nachdem ob ihre Fusslinie unter oder ueber dem Helden liegt.
- `WorldScene`: Tasten WASD/Pfeile oder Tap/Hold auf die Karte (der Held
  laeuft zum Ziel, bis er ankommt oder anstoesst), Tuer betreten → Innenraum
  des Orts (Held unten, Blick nach Norden), unterste Reihe drinnen → zurueck
  vor die Tuer.  Meldungen gehen ins HUD.

Die Grafik in `assets/map/` ist mit PixelLab erzeugt (11.12.2026):
Tilesets water, forest, rock (je Gras ↔ Boden) und inside (Dielen ↔
Wand), Objekte house, tree, well, fence, bar_counter, table, barrel, der Held
(`hero_<facing>`).  Der Weg-Satz `tile_path_*` ist seit 16.12.2026 Nikolais
Dark-Fantasy-Satz (Gras ↔ Erde, Quelle `doc/assets/dark_fantasy_path_sheet.png`,
4 × 4 Kacheln à 32 px).  Zuordnung Blatt → Maske, Zeile fuer Zeile von links
oben: 15 7 11 3 / 14 6 10 2 / 13 5 9 1 / 12 4 8 0.  Alle Kanten treffen die
Kachelkante bei Pixel 16 und sind ueber jede erlaubte Nachbarschaft
pixelgleich.  Die anderen Saetze haben noch das helle PixelLab-Gras; bis sie
im selben Stil nachkommen, sieht man um Wasser, Wald und Fels hellere Flecken.

Weitere Saetze von Nikolai (16.12.2026) als **Haut** einer Karte
(`TileMap.skin`, Feld am Ende): Grund und Weg (draussen) bzw. Grund und Wand
(drinnen) kommen dann aus `tile_<skin>_<mask>`, Grund = Maske 0.

| Haut | Quelle | Grund ↔ Boden | Wo |
| --- | --- | --- | --- |
| (leer) | `dark_fantasy_path_sheet.png` | dunkles Gras ↔ Erdweg | Startort, Wald-Zonen |
| `meadow` | `meadow_sheet.png` | olives Gras ↔ Erdweg | Huegel-Zonen |
| `cursed` | `cursed_sheet.png` | verfluchter Boden ↔ Erdweg | Sumpf-Zonen |
| `dungeon` | `dungeon_sheet.png` | Erdboden ↔ Steinwand | Hoehlen (innen) |

Die Blaetter nutzen die Eckbits aus `doc/assets/autotiles.json` (NW 1, NE 2,
SE 4, SW 8, Bit = zweiter Boden).  Umgerechnet: `roh = NW·8 + NE·4 + SW·2 +
SE`; bei meadow und cursed ist der Weg der Sonderboden, also Maske
`15 − roh`, bei dungeon die Wand, also `roh`.  Kanten pixelgleich geprueft.
Der MapValidator laesst nur diese Haeute zu.  Die Platzhalter-Grafik
ignoriert die Haut.

Wasser und Fels (`tile_water_*`, `tile_rock_*`) sind seit 16.12.2026 ebenfalls
Nikolais Dark-Fantasy-Saetze (`water_dark_sheet.png`, `rock_dark_sheet.png`,
`terrain.json`: Eckbit = Gras-Ecke, also Maske `15 − roh`).  Ihr Gras ist
pixelgleich mit dem Weg-Satz.  Fuer die Haeute meadow und cursed gibt es
`tile_water_<skin>_*` und `tile_rock_<skin>_*`: dieselben Kacheln, nur die
Graspixel durch den Grund der Haut ersetzt (Pixel fuer Pixel an derselben
Stelle).  Die mitgelieferten Kollisionsmasken (`*_collision.png`) liegen in
`doc/assets/`, werden aber nicht benutzt: Kollision bleibt je Kachel, damit
Client und Server-Validator gleich rechnen; die Kunst weicht nur an den
Rundungen um wenige Pixel ab.

Welche Grafik gezeichnet wird, waehlt der Knopf im Menue ("B/W" bzw.
"Pixel art", gespeichert unter `tu_graphics`); `TU_GRAPHICS` geht vor
(Tests, Rechner).  `test/unit/test_map_assets.aiml` prueft, dass jede Datei,
nach der ImageGraphics fragt, vorhanden ist.

## Zonen am Rand

Wer draussen auf einer Randkachel nach aussen drueckt (oder dorthin tippt)
und die Zone dort einen Ausgang hat, meldet `WorldScene` `@exit:<direction>`;
`ZoneTravel` (`src/client/world/zone_travel.aiml`) uebernimmt:

- Ausgang mit bekanntem Ziel → hinueber, Ankunft an der Gegenseite (auf dem
  Weg, eine Kachel nach innen).
- Ausgang ins Unbekannte → `ZoneGenerator` (`src/shared/world/zone_generator.aiml`)
  baut aus einem Seed eine 20 × 15-Zone: Gras, Flecken des Zonen-Bodens (wald
  `^`, huegel `#`, sumpf `~`), Wege von jedem Ausgang zur Mitte, Baeume.  Der
  erste Ausgang fuehrt zurueck.  Jede Zone geht durch den `MapValidator`;
  faellt sie durch, wird mit dem naechsten Seed neu gebaut (bis zu 10 Mal).
  Gleicher Seed = gleiche Zone, nativ wie in WASM (Zufall ganz in i32).
- Hat der Spieler einen PixelLab-Schluessel hinterlegt (Feld in der
  Charaktererstellung, gespeichert nur im Browser unter
  `pixellab_key`), malt der Server (`PixelLabGateway`, GameApi `tileset_order`) den Zonen-Boden als
  Wang-Tileset (`POST /v2/create-tileset` mit Gras-Referenzbild
  `assets/map/grass_reference.txt`, dann `GET /v2/tilesets/{id}` alle 5 s,
  423 = malt noch, ~1–1,5 min).  Gemalt wird **je Bodentyp einmal**: die
  Kacheln landen als Texturen `@sentence_<terrain>_<mask>` und auf dem Geraet;
  jede weitere Zone dieses Typs setzt sich nur aus ihnen zusammen.  Die Karte
  merkt sich den Satz in `sentence_layer` / `sentence_trunk` (Felder am Ende von
  `TileMap`).  Solange gemalt wird, steht der Held am Rand ("Der Nebel
  lichtet sich ...").
- Ohne Schluessel oder bei Fehlern (401 ungueltig, 402 Guthaben, 429
  beschaeftigt, Zeitueberschreitung nach ~5 min) gibt es die mitgelieferten
  Kacheln; die Meldung nennt den Grund, nie den Schluessel.

Die erzeugten Zonen leben bis zum Zonen-Sync nur auf dem Geraet
(`GameStorage`, `src/client/world/game_storage.aiml`, localStorage):
`tu_save_state` (Name, Volk, Zone, Kachel, Blick; alle 2 s, wenn der Held
weitergegangen ist), `tu_zones` (alle bekannten Zonen, bei jedem Wechsel),
`tu_sentence_<terrain>` (gemalter Kachelsatz).  Beim Start laedt der Client den
Stand und ueberspringt die Charaktererstellung.  Der Server prueft Zonen
spaeter erneut mit dem Validator.

## Darstellbare Uebergaenge

Ein Kachelsatz zeigt immer Grund (Gras bzw. Dielen) und genau einen Boden.
Treffen zwei Sonder-Boeden (Weg, Wasser, Wald, Fels, Wand) in einem
2×2-Fenster zusammen, gibt es keine passende Kachel, und der spaeter
gezeichnete Satz schneidet den frueheren hart ab.  Der `MapValidator`
lehnt solche Karten ab (`transition_check`); der `ZoneGenerator` laesst
Gras zwischen Weg und Zonen-Boden und glaettet einzelne Auslaeufer.  Eine
Furt oder Bruecke braucht deshalb ein eigenes Objekt-Bild, keinen Weg ueber
Wasser.

## Offen

- Laufanimation (PixelLab `animate-character`), NPCs auf der Karte.
- Erzeugte Zonen speichern und mit dem Server teilen; Zonenplan vom
  Sprachmodell statt nur aus dem Seed.
- Objekte, die nur teilweise blockieren (Baumkrone ueber dem Weg).

## Tuer laut Katalog

Eine Tuer muss dort sitzen, wo das Bild der Objektart sie malt (`DoorCatalog`, `src/shared/world/door_catalog.aiml`). `MapValidator` prueft das bei jeder Karte, auf dem Server fuer alles, was ein Client oder ein Modell schickt (WorldValidator), auch in Innenraeumen.

- Haeuser aus dem `VillageCatalog`: Tuerspalte des Katalogs, unterste Reihe der Grundflaeche. Arten mit Tuerspalte -1 (Beiwerk, `potion_tent`, `house_small_west`) haben keine Tuer.
- Teile aus dem `PropCatalog` (Kueste, Klippen, Mine) haben keine Tuer, ausser dem Stolleneingang `mine_tunnel_track` (1, 0).
- `castle_keep` (4, 2) und `cave` (0, unterste Reihe), wie SettlementBuilder und ZoneFurnisher sie setzen.
- Arten ohne Bildkatalog (`house` der Startstadt, aeltere oder erzeugte Arten) pruefen nur die allgemeinen Regeln (Rand, Kachel davor, Ziel), damit gespeicherte Zonen lesbar bleiben.

Meldungen: "Door of '<id>' must be at x,y where the picture of '<art>' has it, not at x,y" und "Door of '<id>': a '<art>' has no door in its picture".
