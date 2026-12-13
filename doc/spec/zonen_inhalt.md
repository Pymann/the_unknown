# Zonen-Inhalt: Gold, Händler, Höhlen, Portale, Karte (13.12.2026)

Nikolai: "Im Moment sind die Zonen einfach zu langweilig. Da müsste mal einer
rumstehen, ein Händler, bau auch erstmal eine Währung ein. Es müsste auch mal
eine Höhle kommen oder ein Portal. ... rauszoomen ... ganz ausgefüllter
Bildschirm mit der Karte, wo man hin und her bewegen kann."

## Währung (Gold)

- `Inventar.gold` (am Ende angehängt), gespeichert in `Spielstand.gold`.
- Quellen: besiegte Gegner (`handel.beute_gold` x Stufe), Quest-Belohnungen
  (`belohnung.gold`), Höhlentruhen (`handel.truhe_gold`, dazu ein Heiltrank).
- Anzeige: HUD-Plakette ("GOLD n"), Beutel-Fenster, Handelsfenster.

## Händler

- Waren und Preise stehen in der Weltbibel unter `handel:`; Verkaufen bringt
  `verkauf_prozent` des Listenpreises (mindestens 1), Unbekanntes 1 Gold.
- `HandelsLogik` (src/shared/spieler/handel.aiml) rechnet, `HandelsFenster`
  zeigt: oben Waren (5 je Seite), unten der Beutel (3 je Seite); Tippen
  kauft bzw. verkauft sofort.
- Der Händler steht vor seinem Marktstand (Objekt `stand`, Ort ohne
  Innenraum).  Im Dialog (Rolle `haendler`) gibt es zusätzlich die Antwort
  "Lass uns handeln.", die das Handelsfenster öffnet.
- "Reden" nimmt den nächsten NPC bis 3 Kacheln Abstand
  (`WeltSzene.naechster_npc`), sonst wie bisher den NPC des Orts.

## Ansprechen

- Wer neben einem NPC steht, sieht einen Gruß im HUD ("Name: ... (Reden)").
- Tippen auf eine Figur läuft hin und öffnet das Gespräch.
- Der Dialog hat oben rechts ein X; es schließt jederzeit.

## Bewohner, Höhlen, Portale

`ZonenAusstatter` (src/shared/welt/zonen_ausstatter.aiml) würfelt je neue Zone
mit eigenem Seed: Händler (30 %), Bewohner am Rastplatz (25 %), Höhle (25 %)
oder Portal (15 %).  Höchstens zwei Leute je Zone, mit Händler nur ein Bewohner
(Nikolai: "viel zu viele NPCs"; gilt auch für Claude-Pläne).  Alles läuft danach durch den KartenValidator.

- Höhle: 2x2-Eingang mit Tür in einen 14x10-Innenraum, darin 1-2 Gegner
  (Riesenspinne, Nebelgeist) und eine Truhe.  Wer neben der Truhe steht,
  öffnet sie (`SonderOrte`), sie verschwindet.
- Portal (rund, violett auf der Karte): verbindet Zonen derselben Ebene.
  Wer daneben tritt, reist in eine neue Zone mit Gegenportal
  (`ZonenReise.portal_reisen`); beide sind verbunden.
- Tor (Steinrahmen, türkis auf der Karte): führt in eine ganz neue Ebene
  (eine über der höchsten bekannten), dort steht das Gegentor.  Von 100
  Durchgängen sind etwa 40 Tore (`tor_prozent`).
- Ebene: Zonen-Tag `ebene_<n>` (ohne Tag Ebene 0; `Ebenen`, kein neues
  Model-Feld).  Neue Zonen über Ausgänge erben die Ebene.
- Erst nach einem Schritt weg ist ein Portal/Tor wieder aktiv.
- Zonen-Tags `haendler`, `hoehle`, `portal` zeigt die Karte als Marken.

## Zonenplan von Claude

Ist ein Claude-Schlüssel gesetzt und die KI an, fragt `ZonenReise` beim
Betreten eines unbekannten Ausgangs einen `ZonenPlan` an (Art `zonen_plan`,
Schema data/schemas/zonen_plan.json): Name, Beschreibung, Terrain, Händler
ja/nein, Sonderort, bis zu 2 Bewohner, 1-3 Gegnerarten.  Das Modell liefert
nur diese Daten; `ZonenPlanPruefer` prüft sie (Listen, Längen, Namen ohne
Ziffern/Sonderzeichen, Gegner nur aus dem Katalog).  Ungültig, Zeitüberschreitung
oder ohne Schlüssel: die Zone entsteht wie bisher per Zufall.

## Karte (Vollbild)

- `ZonenKarte` füllt den ganzen Bildschirm: Leiste oben ("-", "+", "MITTE",
  X), Infozeile unten.  Das Bild malt `UebersichtsKarte`: 21x21-Raster um die
  aktuelle Zone, 16 px je Zelle, Terrainfarben, Wege, Nebel "?",
  Marken (gelb Händler, schwarz Höhle, violett Portal), goldener Rand + weißer
  Punkt = hier bist du.
- Ziehen verschiebt, Mausrad und -/+ (auch Num+/Num-) zoomen (0,75x bis 6x),
  Tippen wählt ein Feld (Name, Terrain, Besonderheiten).
- Die Karte liest alle gemerkten Fragmente (`SpielUi.karten_zonen`), damit
  Ausgänge, die erst nach dem ersten Besuch verbunden wurden, stimmen.
  Zonen ohne Weg zur aktuellen (hinter einem Portal) liegen als Inseln daneben.
- Die Karte zeigt eine Ebene (Titel "EBENE n", für Spieler ab 1 gezählt).
  Feld mit Portal oder Tor antippen: "ZUM ANDEREN ENDE" (oder nochmal
  tippen) springt zur Zone am anderen Ende, bei Toren in deren Ebene.
  MITTE führt zurück zu dir.  Solange die Karte
  offen ist, bekommt die Spielwelt keine Eingaben (`WeltSzene.gesperrt`).

## Noch offen

- Ausrüstung gibt noch keine Werte-Boni (Kurzschwert, Wams usw. sind nur
  Gegenstände).
