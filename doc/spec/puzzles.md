# Raetsel (Stand 16.12.2026)

Nikolai (16.12.2026): Umgebungsraetsel wie in klassischen Konsolen-RPGs, z. B.
"um zwei Palmen eine Acht laufen, damit sich ein Portal oeffnet" — erzeugt von
der KI.  Vorbild ist das *Gefuehl* solcher Raetsel, nicht ihr Inhalt: Bausteine,
Texte und Orte sind eigene; der Prompt verbietet ausdruecklich, aus bestehenden
Spielen zu borgen.

Es gilt dieselbe Regel wie fuer Zonen und Quests: **die KI erzeugt Daten, nie
Code**.  Sie fuellt einen `PuzzlePlan` (Teile mit Namen, Reihenfolge, Richtung,
Rundenzahl, Inschrift, Hinweis eines Bewohners).  Wo die Teile stehen, wie die
Loesung geprueft wird und ob das Raetsel loesbar und fair ist, entscheidet die
Engine.

## Machbarkeit: was die KI kann und was nicht

| Aufgabe | Wer | Warum |
| --- | --- | --- |
| Raetselart waehlen | Engine | feste Bausteine, deren Loesung die Engine pruefen kann |
| Namen der Teile, Titel, Inschrift (Raetseltext), Hinweis des Bewohners | KI | Sprache und Stimmung, das kann sie gut |
| Reihenfolge, Drehsinn, Runden, Schritte, Startzustand der Feuerschalen | KI (in Grenzen) | Daten, vom Validator geprueft |
| Platz auf der Karte | Engine (`PuzzleBuilder`) | erreichbar, frei, nicht im Weg |
| Loesung erkennen | Engine (`PuzzleTracker`) | Heldenposition je Takt |
| klarer Hinweis (`clue`) | Engine (`PuzzleRules.clue`) | immer richtig, aus den Daten erzeugt |

Ergebnis: Ja, das geht — wenn die KI nur Bedeutung und Text liefert und die
Engine Form, Ort und Loesung haelt.  Ein Modell, das frei "ein Raetsel" erfindet,
erzeugt oft unloesbare oder unfaire Aufgaben (Hinweis passt nicht zur Loesung).
Deshalb prueft `PuzzleRules` jeden Plan auf **Form**, **Loesbarkeit** und
**Fairness**; faellt er durch, nimmt das Spiel eine Vorlage (`PuzzleTemplates`).

## Raetselarten (erste Bausteine)

| Art | Teile auf der Karte | Loesung | Pruefung der Fairness |
| --- | --- | --- | --- |
| `figure_eight` | 2 Anker (Menhir, toter Baum, Kristall) | eine Acht: abwechselnd um den einen und den anderen Anker, mit entgegengesetztem Drehsinn, `count` Mal | Inschrift nennt beide Anker und ein Acht-Wort (`eight`, `knot`, ...) |
| `circle` | 1 Anker | `count` volle Runden in `turn` (sunwise/widdershins) | Inschrift nennt Anker, Drehsinn und Zahl (Wort oder Ziffer) |
| `sequence` | 3–5 Steine oder Kristalle | in `order` beruehren (daneben treten) | Inschrift oder Hinweis nennt die Teile in genau dieser Reihenfolge |
| `braziers` | 3–5 Feuerschalen, teils kalt | jede Beruehrung schaltet die Schale und ihre Nachbarn (`links`) um; alle muessen brennen | kuerzeste Loesung braucht 2..n Zuege (alle Kombinationen von Beruehrungen durchprobiert); Inschrift erklaert die Nachbarregel |
| `hidden_step` | 1 Anker | `count` Schritte in eine Himmelsrichtung vom Anker, dort stehen | Inschrift nennt Anker, Richtung und Zahl; die Zielkachel ist frei und erreichbar |

Grenzen stehen in der Weltbibel (`data/world/world_bible.yaml`, `puzzles:`):
Laenge von Titel, Namen und Hinweisen, 3–5 Teile, hoechstens 3 Runden, 2–4
Schritte, erlaubte Woerter fuer Drehsinn und Acht, `seal_percent` (wie oft ein
neues Portal versiegelt wird; jetzt 100, Portale sind ohnehin selten).

## Models (`src/shared/puzzle/puzzle.aiml`)

```yaml
PuzzlePiece: { piece_id, kind, label, pos_x, pos_y, lit, links }
PuzzlePlan:  { kind, title, pieces, order, turn, count, riddle, npc_hint }   # was die KI liefert
Puzzle:      { puzzle_id, zone_id, kind, title, pieces, order, turn, count,
               riddle, npc_hint, npc_id, clue, seal, seal_id, solved, origin }
```

`WorldFragment` hat am Ende das Feld `puzzles: list<Puzzle>`; gespeicherte Zonen
bleiben lesbar.  `seal` ist `portal` (das Portal der Zone ist versiegelt) oder
`quest` (eine Stele fuer einen Quest-Schritt `solve`).

## Hinweis-Leiter

Niemand soll haengen bleiben.  Am Siegel (Portal oder Stele):

1. erster Besuch: die Inschrift (`riddle`, von der KI);
2. zweiter Besuch: dazu der Hinweis des Bewohners (`npc_hint`), wenn kein
   Bewohner (ausser Haendlern) in der Zone ist; sonst gruesst der Bewohner selbst damit ("Hm? A
   new face." wird zu seinem Hinweis), solange das Raetsel offen ist;
3. ab dem dritten Besuch: der klare Hinweis (`clue`) der Engine, z. B.
   "Walk a figure eight: once around The split ash, then the other way round
   The heron stone."

Waehrend des Laufens nennt das HUD einmal den Namen eines Teils, wenn der Held
in die Naehe kommt; Feuerschalen zeigen ihren Zustand direkt auf der Karte
(`brazier` / `brazier_cold`).

## Loesung erkennen (`PuzzleTracker`)

- Kreis und Acht: Winkel (atan2) des Helden um jeden Anker, aufsummiert.  Eine
  Runde zaehlt, wenn seit der letzten Runde ein voller Kreis (2π) in eine
  Richtung zusammenkommt (gemessen von Minimum bzw. Maximum, damit Hin- und
  Hergehen nichts zaehlt).  Wer sich weiter als 192 px entfernt, faengt neu an.
  Die Acht verlangt abwechselnde Anker mit entgegengesetztem Vorzeichen.
- Reihenfolge und Feuerschalen: eine Beruehrung ist das *neue* Danebenstehen;
  falsche Reihenfolge setzt zurueck.
- Verborgener Schritt: Heldenkachel = Zielkachel.

## Ablauf im Spiel

1. Der Held betritt eine neue Zone mit Portal (nicht durch ein Portal
   angekommen).  `PuzzleWorld.ensure` waehlt eine Art und fragt Claude
   (`AiClient`, Auftrag `puzzle_plan`, Schema `data/schemas/puzzle_plan.json`).
   Ohne Schluessel, bei Fehler oder Zeitueberschreitung: Vorlage.
2. Der Server prueft die Antwort (`AiService.check` → `PuzzleRules.plan_check`),
   der Client prueft sie noch einmal.
3. `PuzzleBuilder` stellt die Teile in einen freien, vom Portal aus
   erreichbaren Bereich (Flutfuellung), nicht direkt ans Portal.
4. Am Portal: Hinweis statt Reise (`SpecialPlaces.tick` meldet 3).  Geloest
   (4): Meldung, Quest-Ereignis `solve <art>`, Tat `solve` (Logik, Intuition),
   Speichern; danach fuehrt das Portal wie gewohnt.
5. Was ein Client an Zonen schickt, prueft der Server mit `WorldValidator`
   erneut, auch die Raetsel (Form, Fairness, Platz auf der Karte).

## Raetsel in Quests

Quest-Schritt `solve` mit `target_id` = Raetselart.  `QuestWorld` stellt in der
naechsten passenden Zone eine Stele mit einem Raetsel dieser Art auf.  Erste
Vorlagen-Quest: "The Song of the Stones" (`stones_{npc}` in
`data/world/templates.json`, vierte Arbeit des Wirts): Steine in der richtigen
Reihenfolge beruehren, dann zurueck zum Auftraggeber.

## Dateien

| Datei | Inhalt |
| --- | --- |
| `src/shared/puzzle/puzzle.aiml` | Models |
| `src/shared/puzzle/puzzle_catalog.aiml` | Katalog aus der Weltbibel |
| `src/shared/puzzle/puzzle_rules.aiml` | Form, Loesbarkeit, Fairness, `clue` |
| `src/shared/puzzle/puzzle_templates.aiml` | Vorlagen (ohne KI) |
| `src/shared/puzzle/puzzle_builder.aiml` | Platz auf der Karte, Objekte |
| `src/shared/puzzle/puzzle_tracker.aiml` | Loesung erkennen |
| `src/client/world/puzzle_world.aiml` | Ablauf im Spiel, KI-Auftrag, Hinweis-Leiter |
| `test/unit/test_puzzle_*.aiml`, `test/ui/test_puzzle_walk.aiml` | Tests (alle fuenf Arten werden gelaufen) |

## Spaeter

- Mehr Bausteine: Spiegel/Licht, Druckplatten, Tageszeit, Gegenstand ablegen.
- Raetsel ueber mehrere Zonen (Hinweis in Zone A, Loesung in Zone B).
- Mehrspieler: geteilter Zustand je Zone (geloest bleibt offen) oder eigener
  Zustand je Spieler; Server haelt den Zustand.
- Raetsel-Raeume mit Raster (Bloecke schieben, Schalter) als eigener Place.
