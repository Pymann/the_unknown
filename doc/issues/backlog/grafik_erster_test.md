# Grafik aus dem ersten PixelLab-Test: Befunde (11.12.2026)

Festgestellt von Nikolai beim Rundgang durch Nebelfurt (PR 6).  Absichtlich
noch nicht neu erzeugt: Wir sind in der Testphase und sammeln nur.

## Fluss sieht abgeschnitten aus

**Stand 11.12.2026 abends:** Ursache behoben, nicht die Grafik.  Der Validator
verbietet zwei Boeden im selben 2x2-Fenster (doc/spec/karten_kollision.md,
"Darstellbare Uebergaenge"); im Startort endet der Fluss jetzt mit Ufer vor dem
Weg.  Offen: eine echte Furt/Bruecke als Objekt-Bild und die ungleichen
Uferkanten der Wasser-Kacheln 5/10.

- An der Furt (Reihe 7) zeichnet die Weg-Ebene ueber das Wasser.  Die
  Weg-Kacheln enthalten Gras statt Wasser als Grund, deshalb endet der Fluss
  ober- und unterhalb der Furt mit einer harten waagrechten Kante und Gras.
  Ursache ist die Ebenen-Reihenfolge in `KartenAnsicht` (Weg zuletzt), nicht
  das Tileset.
- Das rechte Ufer wirkt gerade und ohne Kante, das linke hat einen hellen
  Uferstrich.  Die Wasser-Kacheln 5 und 10 (halbe Kachel Wasser) sind nicht
  spiegelgleich gezeichnet.
- Moegliche Loesungen: Furt/Bruecke als eigener Boden (z. B. `H`), gezeichnet
  als Wasser plus Bruecken-Bild obendrauf (ein Bild, kein Tileset); Wasser-
  Tileset neu erzeugen, wenn es Varianten gibt.

## Haus zu klein

- Das Haus (`objekt_haus`, 128 × 96) fuellt seine Grundflaeche von 4 × 3
  Kacheln nur zu etwa zwei Dritteln; neben dem Helden (ca. 46 px) wirkt es wie
  ein Puppenhaus.  Der Prompt hat keinen Massstab mitgegeben.
- Beim naechsten Erzeugen: Groesse relativ zur Figur in den Prompt (Tuer
  ungefaehr 1,5 Figuren hoch), Bild groesser als die Grundflaeche erlauben
  (Dach ragt nach oben), und nach dem Erzeugen auf die Bounding-Box
  zuschneiden und pruefen, dass es die Grundflaeche ausfuellt.

## Pruefung der Wang-Kacheln

Ein Quadranten-Test (jedes Viertel einer Kachel muss zur Maske passen) findet
schiefe Kacheln: `wald` 6 und 14, `innen` 9 und 13 fallen durch.  Der Test
gehoert in die Bild-Pipeline (doc/spec/assets_und_karten.md, Validator fuer
Bilder), damit schlechte Tilesets vor dem Speichern auffallen.
