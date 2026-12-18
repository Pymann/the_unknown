# Dörfer aus dem Asset-Katalog (18.12.2026)

Wunsch von Nikolai: Die Landschaft soll echte Dörfer zeigen, nicht ein
einzelnes Haus, dessen Tür an der falschen Stelle sitzt.  Diese Spec baut auf
dem Asset-Platzierungskatalog aus PR 88 auf (`asset_placement_catalog.md`,
`asset_layout_validation.md`) und beschreibt die fehlenden Schritte bis zum
spielbaren Dorf.

## Ist-Stand

- **main:** Gewöhnliche Zonen baut `ZoneGenerator` mit `ZoneFurnisher`.  Dort
  gibt es Händlerstand, Bewohner, Höhle oder Portal, aber keine Häuser.  Häuser
  mit Tür gibt es nur im festen `start_town` (ein Haus, 4 × 3) sowie in den
  Vorlagen von `SettlementBuilder` (Burg, Hafen).
- **Tür:** `MapObject` speichert `door_dx`/`door_dy` frei.  Wo das Bild die Tür
  zeichnet, weiß niemand.  Der `MapValidator` prüft nur, dass die Tür am Rand
  der Grundfläche liegt und erreichbar ist.  Ob sie zur gemalten Tür passt,
  prüft er nicht.  Dadurch entsteht der Fehler „Tür an falscher Stelle“.
- **PR 88:** `AssetPlacementCatalog` speichert pro Bildversion Grundfläche,
  Masken (`S` fest, `V` nur sichtbar), Zeichenebene und Ports.  Der
  `AssetLayoutValidator` prüft ein Layout.  Beides ist nicht an
  Zonengenerierung, `TileMap` oder `MapView` angeschlossen, und Türen kennt der
  Katalog nicht.

## Ziel

1. Die Tür gehört zum Bild, nicht zum Generator.  Jede Bildversion mit Tür
   nennt ihre Türkachel im Katalog.  Generator und KI wählen sie nie selbst.
2. Ein deterministischer `VillageBuilder` setzt aus Katalogversionen ein Dorf
   zusammen: Platz, Wege, Häuser mit Tür zum Weg, Zäune und Gärten.
3. Der Server lehnt jede Karte ab, deren Tür nicht zur Katalogversion passt.

```mermaid
flowchart TD
  K[(Asset-Katalog: Masken, Ports, Tuer)] --> B
  P[ZonePlan von Claude: settlement = village, Ton, Groesse] --> B
  S[Seed + Ausgaenge] --> B[VillageBuilder]
  B --> L[AssetLayout]
  L --> V1[AssetLayoutValidator]
  V1 --> T[TileMap: Boden, Wege, MapObjects mit asset_version]
  T --> F[ZoneFurnisher: Bewohner in Haeuser]
  F --> V2[MapValidator + Tuer-gegen-Katalog-Pruefung]
  V2 --> W[WorldService]
```

## 1. Tür im Katalog

`AssetPort` bekommt **am Ende** ein Feld `role` (Enum `AssetPortRole`:
`join`, `door`).  Der Standardwert `join` hält gespeicherte Kataloge lesbar.

Regeln für einen Port mit `role: door`:

- Die Zelle liegt auf einer `S`-Zelle am Rand der festen Maske.
- `direction` zeigt nach außen.  Die Nachbarzelle in dieser Richtung ist im
  Bild keine feste Zelle.
- Eine Version hat höchstens eine Tür.  Gebäude ohne Tür (Scheune, Ruine) haben
  keinen Tür-Port.
- Türen verbinden sich nie über `AssetJoin` und tauchen nicht in
  `AssetLayoutLink` auf.

`AssetPlacementCatalog.register_batch` lehnt Versionen ab, die diese Regeln
verletzen.  Das ganze Batch wird abgelehnt, wie bei den anderen Fehlern.

## 2. Kurator für vorhandene Bilder

Die Bilder, die schon im Spiel sind, kommen als Daten in den Katalog, nicht als
Code: `data/assets/placement/village.json` (eine `AssetPlacementBatch`).  Die
Werte stammen aus dem Bild und werden einmal von Hand geprüft.

- Erster Satz: `object_house` (128 × 96 px, 4 × 3 Kacheln, Tür unten in Spalte
  1, so wie das Bild sie zeichnet), `obj_house`, `harbor_house`,
  `object_well`, `object_fence` (Ports West/Ost), `stall`, `tree`, `rock`.
- Der Server lädt die Datei beim Start (`ServerCore`) über `register_batch`.
  Eine fehlerhafte Datei lässt den Start fehlschlagen, statt Dörfer mit
  falschen Türen zu bauen.
- Neue Hausbilder (später von PixelLab) gehen über
  `finish_asset_metadata` (`generated_asset_commit.md`).  Die Türkachel
  schlägt das Textmodell vor, und ein Mensch oder ein Bildtest bestätigt sie,
  bevor die Version registriert wird.

## 3. VillageBuilder

`src/shared/world/village_builder.aiml`, deterministisch aus dem Seed wie
`SettlementBuilder`.  Er liest nur den Katalog, nie Bilddateien.

Eingabe: Zonengröße, Ausgänge, Dorfprofil (`size`: `hamlet` 3–5 Häuser,
`village` 6–10 Häuser; `style` z. B. `meadow`, `swamp`; optional ein
Volk).  Höchstens 64 Instanzen (Grenze des Layout-Validators).

Ablauf:

1. **Platz:** Ein freies Rechteck nahe der Mitte bekommt Brunnen oder Stand.
2. **Wege:** Vom Platz zu jedem Ausgang läuft ein Weg (`=`), wie
   `path_to_middle` in `SettlementBuilder`.
3. **Grundstücke:** Entlang der Wege entstehen Grundstücke.  Ein Haus passt auf
   ein Grundstück, wenn seine Tür zum Weg zeigt.  Bilder werden nicht gedreht;
   der Builder wählt eine Version mit passender Türrichtung.  Zwischen Häusern
   bleibt mindestens eine freie Kachel.
4. **Türpfad:** Von der Kachel vor jeder Tür führt ein kurzer Weg zum
   nächsten Weg.  Die Türkachel selbst ist nie Teil eines Wegs.
5. **Zäune und Gärten:** Zaunstücke werden nur über ihre `join`-Ports
   verbunden.  Ein Zaun läuft nie über einen Türpfad.
6. **Natur:** Bäume und Felsen außerhalb von Wegen und Grundstücken; Kronen
   (`V`) dürfen Häuser nur mit erlaubtem `AssetCover` überdecken.

Ausgabe: ein `AssetLayout` und daraus die `TileMap`.  Das Layout geht zuerst
durch den `AssetLayoutValidator`.  Bei Fehlern versucht der Builder einen
neuen Seed, wie `ZoneGenerator` (höchstens 10 Versuche).  Danach fällt er auf
eine Zone ohne Dorf zurück.

## 4. Von Layout zu TileMap

`MapObject` bekommt **am Ende** ein Feld `asset_version` (string, leer = alte
Objekte).  Beim Umwandeln gilt:

- `kind`, `pos_x`/`pos_y`, `width`/`height` kommen aus Version und Pose.
- `has_door`, `door_dx`, `door_dy` kommen ausschließlich aus dem Tür-Port.
- Häuser mit Innenraum bekommen `door_target_place_id`.  Häuser ohne
  Innenraum bekommen `has_door: false`; die gemalte Tür ist dann verschlossen.

Innenräume: Ein schlichter Raumgenerator (Dielen, Wände, Bett, Tisch, Truhe)
analog zu `hall_map`.  Beim Bau haben 1 bis 3 Häuser einen Innenraum: das Haus
eines Bewohners und, falls geplant, Herberge oder Händler.

**Häuser öffnen sich mit der Zeit** (Nikolai, 18.12.2026: „Vllt werden alle
mal betretbar von zeit zu zeit“).  Jedes Haus mit Tür-Port kann später einen
Innenraum bekommen:

- Ein Haus ohne Innenraum behält seine Version und Position; nur `has_door`
  ist `false`.  Die Türkachel ist durch den Katalog schon festgelegt.
- Ein Ereignis auf dem Server öffnet ein Haus: ein Quest braucht den Ort, ein
  neuer Bewohner zieht ein, oder es vergeht genug Spielzeit.  Das Ereignis
  legt einen neuen `Place` mit Innenraum an und setzt am bestehenden Objekt
  `has_door: true` und `door_target_place_id`.  Sonst ändert sich an der Zone
  nichts.
- Die geänderte Zone geht durch `MapValidator` und die Prüfung aus
  Abschnitt 5, bevor der `WorldService` sie speichert.  Öffnen ist eine
  Weltänderung für alle Spieler, kein Clientwunsch.
- Ein Haus öffnet sich höchstens einmal und schließt sich nicht wieder.
- Wann und wie oft das passiert, legt eine Regel im Server fest (Vorschlag:
  höchstens ein Haus pro Zone und Spieltag).  Der Inhalt des Innenraums kann
  später aus einem `ZonePlan` oder einer Episode kommen.

`MapView` zeichnet Objekte weiter über den alten Texturweg nach `kind`.  Die
`asset_version` ändert die Darstellung erst, wenn der verwaltete Cache NEAREST
kann (siehe `agentic_generation_runtime.md`).

## 5. Prüfung auf dem Server

Der `WorldValidator` ergänzt für jedes `MapObject` mit `asset_version`:

- Die Version ist im Katalog bekannt, und `kind` sowie die Grundfläche stimmen.
- Hat das Objekt eine Tür, liegt sie genau auf dem Tür-Port der Version.
  Hat die Version keinen Tür-Port, darf das Objekt keine Tür haben.

Damit wird eine falsch platzierte Tür abgelehnt, egal ob sie vom Generator,
vom Client oder aus einer alten Datei kommt.  Objekte ohne `asset_version`
laufen weiter nur durch die alten Regeln.

## 6. Anschluss an Generierung und KI

- `ZoneGenerator.settlement_roll` bekommt die Art `village` mit eigenem
  Prozentwert (Vorschlag 20 %).  Burg und Hafen bleiben unverändert.
- `ZonePlan` bekommt **am Ende** `settlement` (`""`, `village`, `hamlet`).
  `ZonePlanChecker` erlaubt nur diese Werte.  Claude wählt die Art und den Ton
  des Dorfs, nie Koordinaten, Bilder oder Türen.
- Der `ZoneFurnisher` setzt Bewohner auf Kacheln vor ihren Haustüren statt
  frei in die Zone.
- `start_town` bleibt vorerst.  Der Startort nach Volk
  (`doc/issues/backlog/start_town_to_people.md`) kann später ein Dorfprofil
  pro Volk nutzen.

## Tests (vor der Umsetzung)

- `test_asset_door_port`: Tür am Rand ok, Tür innen, zwei Türen, Tür mit
  `AssetJoin` werden abgelehnt; alter Katalog ohne `role` liest sich als `join`.
- `test_village_catalog_seed`: `village.json` registriert sich; die Tür von
  `object_house` liegt in Spalte 1, Zeile 2.
- `test_village_builder`: gleicher Seed ergibt gleiches Dorf; 3–10 Häuser je
  nach Profil; jede Tür zeigt auf einen Pfad; alle Türvorderkacheln und
  Ausgänge hängen zusammen; kein Zaun auf einem Türpfad; Layout und TileMap
  bestehen beide Validatoren; zu kleine Zone ergibt eine Zone ohne Dorf.
- `test_village_door_validation`: Server lehnt ein Haus mit verschobener Tür
  und eine Tür an einer Version ohne Tür ab; alte Objekte ohne
  `asset_version` bleiben gültig.
- `test_village_house_open`: ein geschlossenes Haus öffnen ergibt Tür genau am
  Katalog-Port und einen neuen Place; zweites Öffnen wird abgelehnt; die
  übrige Karte bleibt gleich.
- `test_zone_plan_settlement`: `village` aus dem Plan erzwingt ein Dorf;
  unbekannte Werte werden abgelehnt.
- UI-Test: Screenshot einer Dorfzone in `logs/ui/`.

## Reihenfolge

1. PR 88 mergen (Katalog und Layout-Validator).
2. Tür-Port und Kurator-Datei (Abschnitte 1 und 2).
3. `VillageBuilder` mit `MapObject.asset_version` (Abschnitte 3 und 4).
4. Serverprüfung und Anschluss an `settlement_roll` und `ZonePlan`
   (Abschnitte 5 und 6).
5. Häuser öffnen mit der Zeit (Ende von Abschnitt 4).
6. Später: neue Hausbilder über PixelLab, Startort nach Volk, Darstellung über
   den verwalteten Cache.

## Ohne neue Bilder (Nikolai, 18.12.2026)

Für neue PixelLab-Bilder sind keine Tokens übrig.  Der erste Satz kommt
deshalb nur aus Bildern, die schon in `assets/map/` liegen:

- **Häuser:** `object_house`, `obj_house`, `harbor_house`.  Alle haben die Tür
  unten.  Der `VillageBuilder` legt Häuser daher nur so, dass ihre Tür nach
  Süden auf einen Weg zeigt: Häuserreihen stehen nördlich der Wege.
- **Abwechslung** kommt aus Anordnung und Beiwerk statt aus neuen Häusern:
  Zäune, Brunnen, Stände, Fässer, Kisten, Säcke, Laternen, Bäume, Felsen.
- **Spiegeln** wäre eine billige zweite Variante (Tür in der anderen Spalte).
  `MapView` kann Objekte heute nicht gespiegelt zeichnen.  Eine gespiegelte
  Version kommt erst dazu, wenn der Renderer das kann; sie bekommt dann eine
  eigene Versions-ID mit gespiegelter Maske und Tür.
- Neue Hausbilder (Tür nach Osten, Westen, Norden) kommen später über den Weg
  aus Abschnitt 2, wenn wieder PixelLab-Guthaben da ist.  Der Builder braucht
  dafür keine Änderung, nur neue Katalogeinträge.

## Häuser-Sheet und Haus-Generator (Nikolai, 18.12.2026)

Seit dem Häuser-Sheet gibt es neue Hausbilder ohne PixelLab:

- **Katalog:** `VillageCatalog` (`src/shared/world/village_catalog.aiml`)
  nennt je Haus Grundfläche, Bildgröße und die Türspalte in der untersten
  Reihe, so wie das Bild die Tür malt.  Bis PR 88 (`AssetPlacementCatalog`)
  da ist, ist das der Tür-Port; die Werte ziehen später in
  `data/assets/placement/village.json` um.
- **Häuser:** 11 Häuser aus dem Sheet und 8 aus dem Haus-Generator
  (`doc/spec/house_kit.md`) haben eine Tür; `house_small_west` und das
  Trankzelt haben keine.
- **Richtungsvarianten:** Das Sheet zeigt ein kleines Haus von vier Seiten.
  Jede Ansicht hat ihre sichtbare Tür aber auf der Vorderwand (Süden), in
  einer anderen Spalte; die Westansicht hat keine.  Häuser mit Tür nach Osten,
  Westen oder Norden fehlen weiter.
- **Dorf-Zonen:** `ZoneGenerator.settlement_roll` würfelt neben Burg und Hafen
  jetzt auch ein Dorf (`village_percent`, 12 %).  `SettlementBuilder.village_lay`
  legt eine Hauptstraße und eine zweite Straße weiter südlich; Häuser stehen
  in Reihen nördlich davon, ganz innerhalb der Straßenlänge, die Türkachel
  (`door_dx`/`door_dy` aus dem Katalog) liegt direkt über der Straße.  Die
  Türen bleiben zu (`has_door: false`), bis ein Haus einen Innenraum bekommt.
  Brunnen, Wegweiser, Zelt, Wagen und Fässer stehen auf dem Platz, Laternen an
  der Straße, Blumen, Büsche und Bäume verteilt.  Das ist ein erster
  `VillageBuilder` im Sinn von Abschnitt 3, noch ohne Grundstücke, Zäune und
  Serverprüfung der Türen.
- **Tests:** `test_village_catalog` (Bilder, Größen, Türspalten, Generator),
  `test_settlement_builder` (Dorf: jede Tür zeigt auf erreichbare Straße),
  `test/ui/test_village_walk` (Bildschirmfotos `logs/ui/village_*.png`).

## Minen und Gelände (Nikolai, 18.12.2026: „Minen und klippen.“)

- `ZoneGenerator.settlement_roll` würfelt auch eine Mine (`mine_percent`, 8 %).
  Stolleneingang mit Gleis oben, Weg zur Mitte, davor Loren, Kisten, Fässer,
  Winde, Zelte.  Seit der zweiten Runde (unten) mit Stollen-Innenraum
  (`MineBuilder`).
- Zonen ohne Siedlung bekommen über `wild_lay` 3 bis 5 Teile je Flächeneinheit
  aus dem Klippen-Sheet: Hügel Klippenblöcke, Felsen, Ruinen, Höhlenmund;
  Wald Bäume, Büsche, Blumen; Sumpf knorrige Bäume, Knochen, Gräber, Statue.
- Tests: `test_prop_catalog`, Mine und `wild_lay` in `test_settlement_builder`,
  UI `test_mine_walk` (`logs/ui/mine_*.png`).

## Erste Qualitätsrunde mit dem Landschafts-CLI (18.12.2026)

Bewertet mit `src/tools/landscape_main.aiml` (`doc/spec/landscape_cli.md`):

- **Siedlungskern:** `SettlementBuilder.core` ist das Rechteck des Orts.
  `core_set` macht dort Fels, Sumpfwasser und Dichtwald zu Gras, und der
  `ZoneGenerator` setzt dort keine Zufallsbäume.  Dorf, Burg und Mine setzen
  einen Kern, der Hafen nicht (sein Meer bleibt).
- **Dorf kompakt:** Hauptstraße über zwei Drittel der Breite, je eine Gasse 8
  Reihen nördlich und südlich (wenn Platz ist), mit Querwegen verbunden; drei
  Häuserreihen mit Tür zur Straße.  Südlich der Hauptstraße ein gepflasterter
  Platz (7 × 2) mit Brunnen, Wegweiser, Stand, Wagen und Fässern ringsum.  In
  den Lücken zwischen den Häusern Hecke oder Zaun (2 Kacheln) bzw. Blumen oder
  Busch (1 Kachel).  Bäume und Felsen nur außerhalb des Kerns
  (`avoid_core`).
- **Klippen an Felskanten:** In Hügelzonen stellt `edge_place` Klippen und
  Höhlenmünder an die Südkante der Felsflächen (Grundfläche auf Fels, Reihe
  darunter Gras), statt sie einzeln ins Gras zu setzen.
- **Mine im Berg:** Felsband am Nordrand (2 bis 4 Reihen), der Stollen sitzt
  davor; Erz und Kristalle nur in der oberen Hälfte.
- **Tests:** `test_settlement_builder` prüft im Dorfkern: kein Fels, Wasser
  oder Dichtwald, keine Zufallsbäume, mindestens 8 Häuser.

Offen: Häuser einer Reihe stehen noch sehr gleichmäßig; Gärten hinter den
Häusern, Felder am Dorfrand; Hafen und Burg nutzen den Rest der Zone noch nicht.

## Zweite Runde: Anschlüsse, Küste, Stollen (18.12.2026)

- **Anschlüsse:** `TileJoins` sagt je Art, in welche Richtung sie kachelt und
  womit (doc/spec/tile_joins.md).  Klippenwände an Felsrücken bestehen aus
  passenden Teilen gleicher Höhe.
- **Hafen:** eigener Baumeister `HarborBuilder`; Küste mit Buchten und
  Landzungen, Stege als Ketten passender Teile.
- **Mine:** eigener Baumeister `MineBuilder` (src/shared/world/mine_builder.aiml).
  Nikolai: „Das Minengelände hat irgendwie alles aus dem Inneren vor der
  Tür.“  Der Stolleneingang hat jetzt eine Tür (door_dx 1) zum Ort
  `<zone>_mine_shaft` (Ortstyp `mine_shaft`, Weltbibel).  Der Innenraum ist
  18 × 12: Felswände, Ausgang unten in der Mitte, Gleis mit Prellbock an der
  Westwand, zwei Loren, Erzadern, Kristalle und Tropfsteine an den Wänden,
  Werkbank, Schrank, Gerüst, Leiter, Stützen; die Arten wechseln je Zone.
  Draußen stehen nur noch Loren, Kisten, Fässer, Erzsäcke, Winde, Zelte,
  Paletten sowie Felsbrocken und etwas Erz.
- **CLI:** Innenräume (Thronsaal, Stollen) werden als
  `<stem>_<ortstyp>.png` mitgezeichnet.
- **Tests:** `test_coast_cliffs` (Küste, Stege, Klippenwände);
  `test_settlement_builder` prüft den Stollen (Ort, gültiger Innenraum, Gleis,
  Loren, Erz) und dass Kristalle, Tropfsteine, Tische, Schränke, Gerüste,
  Leitern und Banner nicht draußen stehen.

