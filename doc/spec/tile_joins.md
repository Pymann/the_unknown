# Kachel-Anschlüsse: TileJoins (18.12.2026)

Nikolai, 18.12.2026: „Wir brauchen im Generator einen Eintrag, der sagt, ob
das Element tileable ist in bestimmter Richtung und mit welchen Teilen es
zusammenpasst.“  „Z. B. die Stege sind in bestimmte Richtungen tileable.“
„Das mit den Klippen funktioniert überhaupt noch nicht.  Der Generator weiß
nicht, was er nebeneinander setzen kann.“

## Eintrag

`TileJoins` (src/shared/world/tile_joins.aiml) hat je Art einen Eintrag
`"nord,ost,süd,west"`.  Jede Stelle nennt die Familie des Anschlusses auf
dieser Seite, leer heißt: kein Anschluss.  Zwei Teile passen in Richtung `d`
aneinander, wenn die Familie von A auf Seite `d` gleich der Familie von B auf
der Gegenseite ist und nicht leer.

| Familie | Arten | Richtung |
|---|---|---|
| `pier` | pier_short, pier_rail, pier_post, pier_wide | Nord–Süd |
| `pier_ew` | pier_long | Ost–West |
| `pier` + `pier_ew` | pier_corner | Nord, Süd, West |
| `wall` | Burgmauern, Türme, Torhaus | Ost–West |
| `iron_fence`, `net`, `fence`, `hedge` | Zäune, Netze, Hecken | Ost–West |
| `rail` | Gleise nord–süd; Kreuzung alle vier; Prellbock nur Nord; Stolleneingang und Stollengleis nur Süd | |
| `rock_wall`, `plank` | Felswände und Bretterwand der Mine | Ost–West |
| `cliff` | hohe Klippen (96 px): a, c–i, flowers, vines, gap | Ost–West |
| `cliff_low` | niedrige Klippen (64 px): wide, b, small | Ost–West |

Hohe und niedrige Klippen passen nicht aneinander, weil ihre Oberkanten
springen würden.

Methoden: `socket(kind, dir)`, `tileable(kind, dir)`,
`fits(a, dir, b)` (symmetrisch: `fits(a, east, b) = fits(b, west, a)`),
`partners(kind, dir)`.

## Nutzer

- **Klippen** (`SettlementBuilder.ridges`, `edge_place`, `edge_chain`): In
  Hügelzonen entstehen 1 bis 2 Felsrücken je Flächeneinheit (8 bis 15 Kacheln
  breit, 3 Reihen Fels, darunter eine Reihe Gras).  Das erste Klippenteil steht
  am linken Ende der Südkante; `edge_chain` setzt nach Osten bis zu 5 Teile, die
  laut `partners(letztes, east)` passen, mit gleicher Unterkante und ohne Lücke.
- **Stege** (`HarborBuilder.pier`): Kette aus schmalen Nord–Süd-Teilen in
  Richtung Meer, 2 bis 3 Glieder, oft mit breitem Kopf (`pier_wide`) am Ende.
- **Stollen** (`MineBuilder.shaft_map`): Gleis an der Westwand aus
  `mine_rail_straight`, Prellbock am Südende.

## Küste

`HarborBuilder.coast`: Die Wasserlinie weicht je Spalte um −2 bis +3 Reihen von
der Grundlinie ab (Zufallsweg: Buchten und Landzungen).  An jedem Steg und zwei
Spalten daneben bleibt sie auf der Grundlinie, damit der Steg am Kai beginnt.
Die Randreihe auf der Meerseite ist immer Wasser.

## Später

Die Einträge sollen in die Ports und Joins des `AssetPlacementCatalog`
(doc/spec/asset_placement_catalog.md) übergehen, sobald der Katalog die
vorhandenen Bilder kennt.

## Tests

- `test_tile_joins`: Richtungen der Stege, langer Steg, Ecke, Mauer und
  Torhaus, hohe Klippen in Reihe, hoch und niedrig passen nicht, unbekannte
  Arten, Gleiskreuzung; jede Art hat vier Einträge und steht in einem
  Bilderkatalog; `fits` ist symmetrisch.
- `test_coast_cliffs`: 8 Häfen mit mindestens 3 verschiedenen Wassertiefen
  je Spalte; aneinanderstoßende Stegteile passen; in 12 Hügelzonen passen alle
  nebeneinanderstehenden Klippenteile, und die längste Wand hat mindestens 3
  Teile.
