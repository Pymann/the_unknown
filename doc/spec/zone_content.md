# Zonen-Inhalt: Gold, Händler, Höhlen, Portale, Karte (13.12.2026)

Nikolai: "Im Moment sind die Zonen einfach zu langweilig. Da müsste mal einer
rumstehen, ein Händler, bau auch erstmal eine Währung ein. Es müsste auch mal
eine Höhle kommen oder ein Portal. ... rauszoomen ... ganz ausgefüllter
Bildschirm mit der Karte, wo man hin und her bewegen kann."

## Währung (Gold)

- `Inventory.gold` (am Ende angehängt), gespeichert in `SaveState.gold`.
- Quellen: besiegte Enemy (`trade.loot_gold` x Stufe), Quest-Belohnungen
  (`reward.gold`), Höhlentruhen (`trade.chest_gold`, dazu ein Heiltrank).
- Anzeige: HUD-Plakette ("GOLD n"), Beutel-Fenster, Handelsfenster.

## Händler

- Waren und Preise stehen in der Weltbibel unter `trade:`; Verkaufen bringt
  `sale_percent` des Listenpreises (mindestens 1), Unbekanntes 1 Gold.
- `TradeLogic` (src/shared/player/trade.aiml) rechnet, `TradeWindow`
  zeigt: oben Waren (5 je Seite), unten der Beutel (3 je Seite); Tippen
  kauft bzw. verkauft sofort.
- Der Händler steht vor seinem Marktstand (Objekt `progress`, Place ohne
  Innenraum).  Im Dialog (Rolle `merchant`) gibt es zusätzlich die Antwort
  "Lass uns handeln.", die das Handelsfenster öffnet.
- "Reden" nimmt den nächsten NPC bis 3 Kacheln Abstand
  (`WorldScene.next_npc`), sonst wie bisher den NPC des Orts.

## Ansprechen

- Wer neben einem NPC steht, sieht einen Gruß im HUD ("Name: ... (Reden)").
- Tippen auf eine Figur läuft hin und öffnet das Gespräch.
- Der Dialog hat oben rechts ein X; es schließt jederzeit.

## Bewohner, Höhlen, Portale

`ZoneFurnisher` (src/shared/world/zone_furnisher.aiml) würfelt je neue Zone
mit eigenem Seed: Händler (30 %), Bewohner am Rastplatz (25 %), Höhle (25 %)
oder Portal (15 %).  Höchstens zwei Leute je Zone, mit Händler nur ein Bewohner
(Nikolai: "viel zu viele NPCs"; gilt auch für Claude-Pläne).  Alles läuft danach durch den MapValidator.

- Höhle: 2x2-Eingang mit Tür in einen 14x10-Innenraum, darin 1-2 Enemy
  (Riesenspinne, Nebelgeist) und eine Truhe.  Wer neben der Truhe steht,
  öffnet sie (`SpecialPlaces`), sie verschwindet.
- Portal (rund, violett auf der Karte): verbindet Zonen derselben Ebene.
  Wer daneben tritt, reist in eine neue Zone mit Gegenportal
  (`ZoneTravel.portal_travel`); beide sind verbunden.
- Tor (Steinrahmen, türkis auf der Karte): führt in eine ganz neue Ebene
  (eine über der höchsten bekannten), dort steht das Gegentor.  Von 100
  Durchgängen sind etwa 40 Tore (`gate_percent`).
- Ebene: Zonen-Tag `layer_<n>` (ohne Tag Ebene 0; `Layers`, kein neues
  Model-Feld).  Neue Zonen über Ausgänge erben die Ebene.
- Erst nach einem Schritt weg ist ein Portal/Gate wieder aktiv.
- Zonen-Tags `merchant`, `cave`, `portal` zeigt die Karte als Marken.

## Zonenplan von Claude

Ist ein Claude-Schlüssel gesetzt und die KI an, fragt `ZoneTravel` beim
Betreten eines unbekannten Ausgangs einen `ZonePlan` an (Art `zone_plan`,
Schema data/schemas/zone_plan.json): Name, Beschreibung, Terrain, Händler
yes/no_answer, Sonderort, bis zu 2 Bewohner, 1-3 Gegnerarten.  Das Modell liefert
nur diese Daten; `ZonePlanChecker` prüft sie (Listen, Längen, Namen ohne
Digits/SpecialChars, Enemy nur aus dem Katalog).  Ungültig, Zeitüberschreitung
oder ohne Schlüssel: die Zone entsteht wie bisher per Zufall.

## Karte (Vollbild)

- `ZoneMap` füllt den ganzen Bildschirm: Leiste oben ("-", "+", "MITTE",
  X), Infozeile unten.  Das Bild malt `OverviewMap`: 21x21-Raster um die
  aktuelle Zone, 16 px je Zelle, Terrainfarben, Wege, Nebel "?",
  Marken (gelb Händler, schwarz Höhle, violett Portal), goldener Rand + weißer
  Punkt = hier bist du.
- Ziehen verschiebt, Mausrad und -/+ (auch Num+/Num-) zoomen (0,75x bis 6x),
  Tippen wählt ein Feld (Name, Terrain, Besonderheiten).
- Die Karte liest alle gemerkten Fragmente (`GameUi.map_zones`), damit
  Ausgänge, die erst nach dem ersten Besuch verbunden wurden, stimmen.
  Zonen ohne Weg zur aktuellen (hinter einem Portal) liegen als Inseln daneben.
- Die Karte zeigt eine Ebene (Titel "EBENE n", für Spieler ab 1 gezählt).
  Feld mit Portal oder Tor antippen: "ZUM ANDEREN ENDE" (oder nochmal
  tippen) springt zur Zone am anderen Ende, bei Toren in deren Ebene.
  MITTE führt zurück zu dir.  Solange die Karte
  offen ist, bekommt die Spielwelt keine Eingaben (`WorldScene.locked`).

## Zonengröße und Wegstein (16.12.2026)

Nikolai: "Machen wir es doch variabel?", "Eine Wildnis kann auch ruhig mal groß
sein und eine Höhle auch."

- Jede neue Zone würfelt ihre Größe aus dem Seed (`ZoneGenerator.size_roll`):
  20x15 (40 %), 32x24 (30 %), 48x36 (18 %) oder 64x48 (12 %).  Plant Claude
  eine Siedlung (Händler oder zwei Bewohner), wird sie mindestens 48x36.
  Flecken, Bäume und Gegner wachsen mit der Fläche (`area`, Einheiten von
  20x15); der EnemyValidator erlaubt `per_zone * zone_area` Gegner.
- Höhlen innen: 14x10, 22x14 oder 30x18, Ausgang unten in der Mitte.
- MapView legt nur die Bildkacheln der sichtbaren Zellen als Instanzen an
  (Vorrat `tiles`, neu belegt beim Überschreiten einer Zellgrenze); eine
  64x48-Zone braucht so etwa 300 statt über 3000 Instanzen.
- Wegstein (`src/client/ui/waystone_window.aiml`): jeder Held hat einen im
  Beutel.  "USE" öffnet drei Plätze: MARK merkt den Ort draußen, GO springt
  dorthin (`ZoneTravel.jump`).  Die Orte stehen im SaveState (`waypoints`).
  Test: `test/unit/test_waystone.aiml`.
- Jede Höhle ist begehbar (Nikolai: "nicht jede Höhle ist begehbar"): beim
  Laden einer Zone bekommt jedes Objekt `cave` ohne Tür oder Innenraum einen
  Höhlenraum (`ZoneFurnisher.caves_open`, aus seiner Lage gewürfelt).  Die
  ganze untere Reihe einer Höhle ist Eingang, weil die Öffnung im Bild mittig
  liegt (`MapCollision`).  Test: `test/unit/test_cave_open.aiml`.

## Himmelstrommel und Drachenflug (17.12.2026)

Nikolai: "einen Drachen oder Pegasus oder Luftschiff, das einen abholen kann
und zu beliebiger Map fliegen kann (später ist natürlich eine bestimmte Quest
Voraussetzung)", "wir machen es à la Secret of Mana, wenn wir mit der Trommel
den Drachen rufen".  Übernommen ist nur die Mechanik (Trommel ruft Reittier);
Name, Aussehen und Bilder sind eigen.

- Himmelstrommel (`src/client/ui/sky_drum_window.aiml`, Item `sky_drum`,
  Symbol `drum`): liegt im Beutel, sobald sie erlaubt ist.  "USE" öffnet die
  Liste der bekannten Zonen außer der aktuellen (4 je Seite), je Zeile "FLY".
  Drinnen (Haus, Höhle) hört der Drache die Trommel nicht.
- Flug (`src/client/world/dragon_flight.aiml`, `DragonFlight`): Anflug von
  links oben, Landung am Helden, Aufsteigen (das Heldenbild sitzt im
  Sattel, die Aura ist aus), Abflug nach rechts; dann lädt die Zielzone
  (`ZoneTravel.jump` nahe der Kartenmitte), Anflug mit Reiter, Absteigen, der Drache fliegt
  davon.  Etwa 7,4 Sekunden; der Held ist so lange gesperrt.
- Quest-Haken: `SkyDrum.quest_needed` (quest_id).  Leer = gleich frei (heute).
  Mit einer Quest kommt die Trommel erst in den Beutel und klingt erst, wenn
  `QuestBook.status` "done" meldet.
- Bilder von PixelLab (MCP `create_image_pixflux`, 1 Generierung, dann
  `animate_image`, 8 Bilder, 2 Generierungen): `assets/map/dragon_fly_<0..7>`
  (128x128, doppelt groß gezeigt), dazu `dragon_shadow`.  Die REST-API nimmt
  die 5 Tagesgenerierungen erst, wenn das Testkontingent ganz leer ist; über
  die MCP-Schnittstelle gehen sie.
- Tests: `test/unit/test_sky_drum.aiml`, `test/ui/test_dragon_flight.aiml`
  (Bildschirmfotos `logs/ui/dragon_*.png`).
- Landeplatz nahe der Mitte, auch wenn dort Gegner stehen (Nikolai: "das
  ist nicht schlimm").

## Noch offen

- Ausrüstung gibt noch keine Werte-Boni (Kurzschwert, Wams usw. sind nur
  Gegenstände).
