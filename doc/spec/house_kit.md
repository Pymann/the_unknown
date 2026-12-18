# Haus-Generator aus Bausatzteilen (18.12.2026)

Nikolai: „Kann man nicht auch einen Generator schreiben, der Häuser generiert?
… einen lokalen zufälligen Generator?“  Das Häuser-Sheet vom 18.12.2026
enthält einen Bausatz: Mauerstücke, Dächer, Giebel, Kamine, Türen, Fenster.
`HouseKit` (`src/shared/assetprep/house_kit.aiml`) setzt daraus Hausbilder
zusammen.  Er läuft lokal, ohne Modell und ohne Netz; ein Haus kostet nichts.

```
aiml src/tools/house_kit_main.aiml -- --out assets/map --count 8 [--seed 1] [--prefix kit_house] [--kit doc/assets/house_kit]
```

Schreibt `<out>/obj_<prefix>_<n>.png` (Seed = `seed + n`) und je Haus eine
Zeile `art breite hoehe kacheln_breit tuerspalte`.  Die Zeilen kommen in den
`VillageCatalog` (`src/shared/world/village_catalog.aiml`).

## Teile

`doc/assets/house_kit/kit_<teil>.png`, aus dem Sheet mit dem Asset-Werkzeug
knapp geschnitten (Pixel 2, also Spielgröße):

```
grep '^kit_' doc/assets/boxes/village_sheet.txt > kit.txt
aiml src/tools/asset_prep_main.aiml -- doc/assets/village_sheet_source.png --pixel 2 --pad 0 --boxes kit.txt
```

## Raster

| Teil | Regel |
| --- | --- |
| Breite | 3 bis 5 Kacheln (32 px), Bild immer 4 Kacheln hoch |
| Mauer | 48 px hoch, auf der Unterkante, 4 px Einzug; ein Mauerteil (Stein, Bretter, Fachwerk) ohne seine 3-px-Kontur gekachelt |
| Dach | `roof_long` über die volle Breite: Giebel (52 px), Mittelstück wiederholt, rechter Rand (10 px); überlappt die Mauer um 8 px |
| Tür | ein Bogentor, mittig in der Türspalte, auf der Unterkante; die Türspalte ist nie eine Randspalte |
| Fenster | in den übrigen Spalten (je 4 von 5), mittig, 6 px unter der Mauerkante |
| Kamin | hinter dem Dach, rechts vom Giebel, ragt oben heraus |
| Spiegeln | im Schnitt jedes zweite Haus: Giebel rechts, Türspalte gespiegelt |

Alles kommt aus dem Seed (Park/Miller wie im `ZoneGenerator`), gleiches
Ergebnis nativ und in WASM.  Die Tür sitzt immer in der untersten Reihe, also
nach Süden; ihre Spalte geht als Tür-Port in den Katalog.

## Was die Teile nicht hergeben

- Alle Mauerteile sind Vorderansichten.  Seitenwände mit Tür (Osten, Westen)
  oder Rückwände gibt es im Bausatz nicht, also auch keine Häuser mit Tür nach
  Osten, Westen oder Norden.  Dafür braucht es Seitenansichten im Sheet.
- Türen sind 45 px hoch, Mauerteile nur 34 bis 38 px.  Darum ist die Mauer
  48 px hoch und wird gekachelt statt aus ganzen Teilen gesetzt.
- Der Bausatz hat nur ein langes Dach mit Giebel links.  Abwechslung kommt aus
  Breite, Mauer, Tür, Fenstern, Kamin und Spiegeln.

## Test

`test/unit/test_village_catalog.aiml`: gleicher Seed ergibt dasselbe Bild,
die Dateien `kit_house_0..7` im Spiel sind genau das, was der Generator baut,
die Türspalte stimmt mit dem Katalog und ist keine Randspalte.
