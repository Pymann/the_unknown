# Landschafts-CLI (18.12.2026)

Nikolai: „versuche doch mal den landschaftsgenerator zusätzlich über cli
zugänglich zu machen.“  `src/tools/landscape_main.aiml` erzeugt Zonen mit dem
`ZoneGenerator` wie im Spiel, aber ohne Fenster, und schreibt sie als PNG und
Textkarte.  So lässt sich die Qualität der Landschaft schnell ansehen und
vergleichen, auch in CI oder ohne Display.

```
aiml src/tools/landscape_main.aiml -- --seed 7 --settlement village --out /tmp/zones
aiml src/tools/landscape_main.aiml -- --seed 1 --count 6 --settlement wild --overlay true
```

| Option | Bedeutung |
| --- | --- |
| `--seed`, `--count` | erster Seed und Anzahl Zonen (Seeds `seed` bis `seed + count - 1`) |
| `--settlement` | `""` würfeln wie im Spiel, `village`, `castle`, `harbor`, `mine`, `wild` (keine Siedlung) |
| `--terrain` | `forest`, `hills`, `swamp` über einen `ZonePlan`; `""` würfeln |
| `--exit` | Richtung, in die man die Vorgängerzone verlassen hat (Standard `north`) |
| `--overlay` | Grundflächen rot (begehbare Arten türkis), offene Türen gelb, geschlossene Türen laut `VillageCatalog` orange |
| `--png` | `false` = nur Textkarte (schnell) |
| `--out`, `--assets` | Ausgabeordner, Bildordner (Standard `assets/map`) |

Ausgabe je Zone: `<out>/zone_<art>_<seed>.png` (32 px je Kachel) und `.txt`
(Bodenzeichen der `TileMap`, Objekte als `o`, offene Türen als `D`), dazu eine
Zeile mit Größe, Gelände, Objekt- und Ortszahl und dem Ergebnis des
`MapValidator`.  Orte mit Innenraum (Thronsaal, Stollen) werden zusätzlich als
`<out>/zone_<art>_<seed>_<ortstyp>.png` gezeichnet.  Der Rückgabewert zählt
ungültige Zonen.

Den Boden malt `ZonePicture` (`src/tools/zone_picture.aiml`) als Farbe je
Bodenzeichen mit Schachbrett, nicht mit den Kachelsätzen der MapView; es geht
um Anordnung, nicht um die Haut.  Objekte kommen aus `obj_<art>.png` (sonst
`object_<art>.png`), unten mittig auf der Grundfläche und nach Fußlinie
sortiert wie in der MapView.  Arten ohne Bilddatei werden als grauer Kasten
gemalt und am Ende aufgelistet.

Test: `test/unit/test_landscape_cli.aiml` (Bildgröße, Boden gemalt, alle Arten
im Dorf haben ein Bild, Textkarte, gleicher Seed ergibt dieselbe Zone).
