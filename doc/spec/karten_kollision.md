# Kachelkarte, Kollision und Tueren (11.12.2026)

Frage aus dem PixelLab-Test: Woher weiss das Spiel bei einem Dorf, wo man
laufen kann und wo eine Tuer ist?  Antwort: **nicht aus dem Bild.**  Die Grafik
(Tileset, Objekt-Sprites, z. B. von PixelLab) ist nur die Haut.  Begehbarkeit
und Tueren sind Daten in `WeltFragment.karte` und laufen durch den Validator.
Ein fertig gemaltes Szenenbild taugt deshalb nicht als Spielkarte.

Baut auf [assets_und_karten.md](assets_und_karten.md) auf (Schritt 1 dort:
Kachelkarte und Erreichbarkeits-Validator).  Der `KartenPlan` von der KI und
der Generator, der daraus die Kachelkarte baut, folgen spaeter.  Bis dahin
kann ein Fragment die Kachelkarte direkt mitbringen (handgeschrieben wie der
Startort) oder keine haben (`breite` 0).

## Daten

Quelle: `src/shared/welt/kachel_karte.aiml`, Feld `karte` am Ende von
`WeltFragment`.

```json
"karte": {
  "breite": 20, "hoehe": 15,
  "boden": ["^^^^^^^..=..^^^~~..#", "..."],
  "objekte": [
    { "objekt_id": "herberge", "art": "haus", "pos_x": 3, "pos_y": 3,
      "breite": 4, "hoehe": 3,
      "hat_tuer": true, "tuer_dx": 1, "tuer_dy": 2,
      "tuer_ziel_ort_id": "startort_herberge" }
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

- **Objekte** (Haus, Baum, Zaun, Brunnen …; Katalog `objekt_arten` in der
  Weltbibel) blockieren ihre ganze Grundflaeche.
- **Tuer**: eine Kachel am Rand der Grundflaeche (`tuer_dx`, `tuer_dy`
  relativ zur linken oberen Ecke).  Die Kachel davor (ausserhalb) ist der
  Zugang.  Wer die Tuerkachel betritt, wechselt zum Ort `tuer_ziel_ort_id`
  (Innenraum).  Bei einer Ecke zaehlt zuerst unten, dann oben, links, rechts.

## Kollision

`KartenKollision.raster(karte)` liefert je Kachel 0 frei, 1 blockiert, 2 Tuer.
Client (Laufen) und Server (Validator) benutzen dieselbe Klasse, also
dieselbe Auslegung.  `betretbar` erlaubt freie und Tuerkacheln, `tuer_bei`
nennt das Objekt, dessen Tuer auf einer Kachel liegt.

## Validator

`src/server/karten_validator.aiml`, aufgerufen vom `WeltValidator`, wenn
`karte.breite > 0`:

1. Groesse 8..128 je Seite; genau `hoehe` Zeilen zu je `breite` Zeichen aus
   dem Bodenkatalog.
2. Objekte: id eindeutig, Art im Katalog, ganz auf der Karte, keine
   Ueberlappung.
3. Tuer am Rand, Zugang auf der Karte, Ziel ist ein Ort dieser Zone.
4. Erreichbarkeit (Flutfuellung ueber freie Kacheln, Tueren werden nicht
   durchlaufen): Jeder Ausgang hat eine freie Kachel an seinem Kartenrand,
   alle Ausgaenge haengen zusammen, jeder Tuerzugang ist erreichbar.

Schritt 4 laeuft nur, wenn 1–3 fehlerfrei sind.  Die Meldungen gehen wie beim
WeltValidator an das Modell zurueck.

## Grafik dazu (PixelLab-Test, 11.12.2026)

- Boden: PixelLab `create-tileset` liefert 16 Wang-Kacheln (32 px) fuer zwei
  Boeden mit Uebergang; der Client waehlt die Kachel nach den vier Ecken.
- Objekte: einzeln mit transparentem Hintergrund (`map-objects` bzw.
  `create-1-direction-object`), Groesse = Grundflaeche × 32 px.  Die
  Tuerposition geht als Text in den Prompt; massgeblich sind die Daten.

## Innenraeume

Ein Ort kann einen Innenraum haben: `Ort.innen` ist eine eigene Kachelkarte
(Boden `_` Dielen, `|` Wand).  Der Ausgang liegt immer am **unteren Rand**:
Der Validator prueft den Innenraum wie eine Zone mit einem Ausgang `sued`.
Seine Meldungen beginnen mit `Innenraum von '<ort_id>':`.  Tueren im
Innenraum fuehren (noch) nirgends hin.

## Client

`src/client/welt/`:

- `HeldBewegung`: Fusspunkt in Karten-Pixeln, Fussrechteck 18 × 7 px,
  Achsen getrennt gegen das Kollisionsraster (gleitet an Waenden entlang),
  88 px/s, Blickrichtung nach der staerkeren Achse.
- `KartenAnsicht`: Doppelraster aus Wang-Kacheln (`assets/karte/kachel_<satz>_<maske>`,
  Maske NW 8, NE 4, SW 2, SE 1), Objekte unten mittig auf ihrer
  Grundflaeche, Held in vier Richtungen.  Kamera folgt dem Helden und bleibt
  in der Karte; kleinere Karten stehen mittig.  Objekte wechseln die
  Zeichenebene, je nachdem ob ihre Fusslinie unter oder ueber dem Helden liegt.
- `WeltSzene`: Tasten WASD/Pfeile, Tuer betreten → Innenraum des Orts (Held
  unten, Blick nach Norden), unterste Reihe drinnen → zurueck vor die Tuer.
  Meldungen gehen ins HUD.

Die Grafik in `assets/karte/` ist mit PixelLab erzeugt (11.12.2026):
Tilesets weg, wasser, wald, fels (je Gras ↔ Boden) und innen (Dielen ↔
Wand), Objekte haus, baum, brunnen, zaun, theke, tisch, fass, der Held.

## Offen

- Laufen per Tippen/Wischen auf dem Telefon (heute nur Tasten).
- Laufanimation (PixelLab `animate-character`), NPCs auf der Karte.
- Uebergang in Nachbarzonen ueber die Ausgaenge am Kartenrand.
- Objekte, die nur teilweise blockieren (Baumkrone ueber dem Weg).
