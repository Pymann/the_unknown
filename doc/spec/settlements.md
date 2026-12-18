# Burgen und Häfen (17.12.2026)

Nikolai hat drei Sheets geliefert: Burg mit Requisiten, Hafendorf, Schiffe
und Wracks (weißer Grund).  Daraus entstehen zwei neue Zonenarten.

## Bilder

Mit dem Asset-Werkzeug (doc/spec/asset_prep.md) in doppelter Größe
geschnitten.  Die Rahmen und Namen liegen in `doc/assets/boxes/`, die
Quell-Sheets im Projektordner `burgen_haefen/quellen/`:

```bash
aiml src/tools/asset_prep_main.aiml -- castle.png --out /tmp/set --pixel 2 --boxes doc/assets/boxes/castle.txt
aiml src/tools/asset_prep_main.aiml -- harbor.png --out /tmp/set --pixel 2 --boxes doc/assets/boxes/harbor.txt
aiml src/tools/asset_prep_main.aiml -- ships.png  --out /tmp/set --pixel 2 --names doc/assets/boxes/ships_names.txt
```

Ergebnis: 85 Bilder `assets/map/obj_<art>.png`.  Die Arten und Größen stehen in
`SettlementImages` (src/client/world/settlement_images.aiml), je Größe ein
Prefab in `settlement_prefabs.aiml`.  Das Segelboot aus dem Hafen-Sheet fehlt,
weil sein Rahmen nicht frei von Nachbarteilen zu schneiden ist.

## Zonen

`ZoneGenerator.settlement_roll` macht aus 8 % der neuen Zonen eine Burg und
aus 10 % einen Hafen, jeweils mindestens 48 × 36 Kacheln groß.  Den Boden und
die Bauten legt `SettlementBuilder` (src/shared/world/settlement_builder.aiml),
deterministisch aus dem Seed.  Danach geht die Zone wie jede andere durch den
MapValidator, und der Server prüft sie mit dem Katalog aus der Weltbibel
(`object_kinds`, Ortstypen `castle_hall` und `mine_shaft`).  Hafen und Mine
haben eigene Baumeister: `HarborBuilder` und `MineBuilder`
(doc/spec/tile_joins.md, doc/spec/village_generation.md).

```mermaid
flowchart TD
  A[ZoneGenerator.generate] --> B[settlement_roll]
  B --> C[build: Boden, Ausgaenge, Wege]
  C --> D{settlement}
  D -->|harbor| E[Meer, Stege, Boote, Schiffe, Kai]
  D -->|castle| F[Bergfried + Thronsaal, Mauer, Hof, Uebungsplatz]
  E --> G[Glaetten, Baeume ausserhalb der Bilder]
  F --> G
  G --> H[ZoneFurnisher] --> I[MapValidator]
```

**Hafen.**  Ein Drittel der Karte wird Meer.  Es liegt im Süden, außer man
kommt von dort, dann im Norden.  Auf der Meerseite gibt es keinen Ausgang.

- **Stege:** 2 bis 3 Stege aus 2 bis 3 Abschnitten ragen ins Wasser.  Sie
  liegen auf dem neuen Boden `+` (Steg, begehbar), und ihre Objekte sind
  begehbar.
- **Boote und Schiffe:** Neben den Stegen liegen Ruderboote.  Vor dem ersten
  Steg ankert ein Schiff.  Selten ist es ein Geisterschiff, manchmal liegt ein
  Wrack draußen, und Wrackteile liegen am Ufer.
- **Kai:** Leuchtturm, Kran, Poller, Laternen, Anker.
- **Hinter dem Kai:** Hafenhäuser, Fisch- und Fleischstand, Kisten, Fässer,
  Säcke, Netze, Ankertor.

**Burg.**  Der Bergfried (9 × 3 Kacheln Grundfläche) steht oben in einer Ecke,
abseits der Wege von den Ausgängen.

- **Thronsaal:** Die Tür des Bergfrieds führt in den Thronsaal (16 × 10, mit
  Thron, Teppichen, Tafeln, Regalen, Kerzen, Rittern und einer Goldtruhe).
- **Weg:** Von der Tür führt ein Weg zur Mitte, durch das Torhaus in der
  Vordermauer.  Das Torhaus ist begehbar, der Held geht unter dem Bogen durch.
- **Hof:** Feuerschalen, Löwen, Banner, Brunnen, Ritterstatuen und
  Flaggentürme.
- **Vor der Mauer:** ein Übungsplatz mit Zielscheiben, Puppen, Waffenständern
  und Wagen.  Irgendwo in der Zone steht eine Ruine.

## Begehbare Objekte

`MapCollision.passable(kind)` nennt die Arten, die nicht blockieren:

- die Stege `pier_*` (ohne die Wrackstege)
- die Kaitreppe `quay_steps`
- den Teppich `carpet`
- das Torhaus `castle_gatehouse`

Stege und Teppiche (`SettlementImages.flat`) zeichnet die MapView immer
hinter Figuren.  Der Boden `+` hat keine eigenen Kacheln.  Das Bild des Stegs
liegt darüber, und das Wasser zeichnet seinen Rand darum herum.

## Tests

- `test/unit/test_settlement_builder.aiml` prüft je 16 Seeds Hafen und Burg:
  - **Hafen:** Validator, Meer ohne Ausgang, alle Stegkacheln vom Land
    erreichbar, Schiffe.
  - **Burg:** Bergfried mit erreichbarer Tür, Thronsaal besteht den
    Validator.
  - **Häufigkeit:** In 60 freien Zonen gibt es Burgen und Häfen, aber nicht
    zu viele.
  - **Weltbibel:** Alle Arten stehen im Katalog.
- `test/ui/test_settlement_walk.aiml` geht im Spiel auf einen Steg und durch
  die Tür in den Thronsaal.  Bildschirmfotos: `logs/ui/settlement_*.png`.
