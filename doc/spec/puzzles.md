# Raetsel (Entwurf, 11.12.2026)

Neben Gegnern gibt es Raetsel: Orte, an denen man nicht mit dem Schwert,
sondern mit Ueberlegen weiterkommt.  Vorbild ist das Gefuehl von Action-RPGs
mit Dungeons und Schreinen, nicht deren Inhalt: Mechaniken, Raeume und Texte
sind eigene.

Es gilt dieselbe Regel wie fuer Zonen und Enemy: **die KI erzeugt Daten, nie
Code**.  Sie setzt ein Raetsel aus einem festen Baustein-Katalog der Weltbibel
zusammen, und der Validator prueft, dass es loesbar ist, bevor es gespeichert
wird.

## Aufbau eines Raetsels

Ein Raetsel liegt in einer Zone, an einem Place, und besteht aus:

| Teil | Inhalt |
| --- | --- |
| Raster | kleines Feld (hoechstens 12 × 12), Zellen: Boden, Wand, Abgrund, Wasser |
| Elemente | Bausteine aus dem Katalog, je mit Position und wenigen Werten |
| Verbindungen | welcher Ausloeser welches Element schaltet (`schalter_3 → gate_1`) |
| Ziel | ein Zustand, z. B. „Tor zum Ausgang offen“ oder „Truhe erreichbar“ |
| Hinweise | Texte fuer Tafeln oder NPCs, die auf die Loesung deuten |
| Reward | Item, Ausgang, Wissen (Quest-Fortschritt, siehe `story_and_quests.md`) |

Als Model (neue Felder nur am Ende, CLAUDE.md):

```yaml
# src/shared/world/puzzles.aiml (Skizze, nicht final)
Raetsel:  { puzzle_id, zone_id, place_id, titel, breite, hoehe, zellen: string,
            elemente: list<PuzzleElement>, verbindungen: list<PuzzleVerbindung>,
            ziel: string, hinweise: list<string>, belohnung: string, modus: string }
PuzzleElement:     { element_id, art, spalte, zeile, wert }
PuzzleVerbindung:  { from_id, to_id, wirkung }
```

`WorldFragment` bekommt am Ende das Feld `puzzles: list<Puzzles>`.

## Baustein-Katalog (Weltbibel)

Startsatz, bewusst klein und kombinierbar:

| Baustein | Verhalten |
| --- | --- |
| `schalter` | umschalten durch Schlag; on/off |
| `druckplatte` | aktiv, solange Spieler, Block oder Enemy darauf steht |
| `block` | kann geschoben werden, eine Zelle pro Stoss, nicht gezogen |
| `gate` | open/closed, wird von Verbindungen geschaltet |
| `key` / `lock` | Schluessel wird getragen, oeffnet genau ein Schloss |
| `crystal` | lenkt einen Lichtstrahl um 90°; drehbar durch Schlag |
| `lichtquelle` / `lichtsockel` | Sockel ist aktiv, wenn Licht ihn trifft |
| `becken` | Wasserstand high/niedrig; niedrig macht Wasserzellen begehbar |
| `glocke` | Teil einer Folge: Glocken in der richtigen Reihenfolge schlagen |
| `zeitschalter` | bleibt nach Ausloesen n Takte aktiv, dann aus |

Verbindungs-Wirkungen: `oeffnet`, `schliesst`, `schaltet_um`, `raises_water`,
`lowers_water`.  Mehrere Ausloeser auf ein Ziel sind UND-verknuepft
(alle aktiv), sofern nicht `value: "or"` gesetzt ist.

Neue Bausteine kommen nur durch Code ins Spiel (Mensch schreibt Verhalten und
Test), nie durch die KI.  Die KI kann Bausteine nur kombinieren, benennen und
beschreiben.

## Validator: Loesbarkeit

Der Validator baut aus dem Raetsel einen Zustandsraum und sucht per
Breitensuche einen Weg zum Ziel:

- **Zustand**: Position der Spielfigur, Positionen der Bloecke, Schalter- und
  Torzustaende, Wasserstand, getragene Schluessel, Fortschritt in Folgen.
- **Zuege**: gehen, Block schieben, Schalter schlagen, Kristall drehen,
  Schluessel aufheben/benutzen.
- **Grenzen**: hoechstens z. B. 200 000 Zustaende; wird das Ziel nicht
  gefunden, gilt das Raetsel als ungueltig (lieber verwerfen als hoffen).

Zusaetzlich zu „loesbar“ prueft er:

| Pruefung | Grund |
| --- | --- |
| kuerzeste Loesung hat mindestens n Zuege (je Zonenstufe) | kein Raetsel, das sich selbst loest |
| kuerzeste Loesung hat hoechstens m Zuege | kein Geduldsspiel ohne Ende |
| kein Zustand, aus dem das Ziel unerreichbar ist, ohne Rueckweg (Sackgasse) | sonst: Zuruecksetzen anbieten (siehe unten) |
| jedes Element ist Teil mindestens einer Verbindung oder des Ziels | keine Deko, die verwirrt |
| Hinweise: Laenge, keine Steuerzeichen, keine Anweisungen an Spieler ausserhalb des Spiels | wie bei Zonentexten |

Die gefundene kuerzeste Loesung wird mit gespeichert (nur auf dem Server).
Sie dient Tests, Balancing und spaeter einem Hinweis-System.

## Mehrspieler: wer sieht welchen Zustand

Die Welt ist geteilt; ein Raetsel auch.  Pro Raetsel gibt es einen `mode`:

| Modus | Verhalten | Wofuer |
| --- | --- | --- |
| `geteilt` | ein Zustand fuer alle in der Zone; einmal geloest, bleibt offen, bis die Welt es zuruecksetzt | Tore, Bruecken, Wege in der offenen Welt |
| `each_player` | jeder Spieler hat eigenen Zustand (eigene Instanz) | Pruefungen, Reward pro Person |
| `gemeinsam` | geteilt, aber Ziel verlangt mehrere Spieler (z. B. zwei Druckplatten gleichzeitig) | Gruppenraetsel |

Der Server haelt den Zustand und entscheidet jeden Zug (wie beim Kampfwurf);
der Client zeigt an und meldet Aktionen.  Bei `geteilt` kann ein anderer
Spieler das Raetsel „kaputt“ schieben; dafuer gibt es einen **Zuruecksetzen-
Hebel** am Eingang, der den Startzustand wiederherstellt.  Geteilte Raetsel
setzen sich ausserdem nach einer Weile ohne Spieler selbst zurueck.

## Raetsel als Sperre

Ein Raetsel kann einen Zonenausgang sperren: Der Ausgang hat dann ein Ziel,
das erst nach der Loesung gilt (`ZoneExit` bekommt am Ende ein Feld
`locked_through: string` mit der `puzzle_id`).  Der Server laesst den Wechsel
in die Nachbarzone erst zu, wenn das Raetsel geloest ist.  Bei `geteilt` gilt
das fuer alle, bei `each_player` nur fuer den, der es geloest hat.

## Ablauf der Erzeugung

1. Die Zone wird erzeugt (wie bisher).  Der Prompt enthaelt den Baustein-
   Katalog, die Grenzen der Zonenstufe und den Place.
2. Die KI liefert das Raetsel als Teil des `WorldFragment`.
3. Der Validator prueft Form, Grenzen und Loesbarkeit.  Ist es unloesbar, geht
   die Fehlermeldung an die KI zurueck (hoechstens zwei weitere Versuche),
   sonst bleibt der Place ohne Raetsel.
4. Der Server speichert Raetsel und Loesung; Clients bekommen das Raetsel ohne
   Loesung.

## Umsetzung in Schritten

1. Model `Puzzles` und Katalog in der Weltbibel; Validator fuer Form.
2. Loeser (Breitensuche) mit Bausteinen `schalter`, `druckplatte`, `block`, `gate`;
   Tests mit handgeschriebenen loesbaren und unloesbaren Raetseln.
3. Server-Zustand und RPC `puzzle_action` (Modus `geteilt`), Sync per `mirror`.
4. Restliche Bausteine, Modi `each_player` und `gemeinsam`, Ausgangssperre.
5. Erzeugung durch die KI mit Rueckmeldung bei Fehlern.

## Offen

- Darstellung: Raetselraster als eigener Raum oder Teil der Zonenkarte?
- Kampf im Raetsel (Enemy auf Druckplatten) erst spaeter?
- Werden Hinweise bei langem Haengen staerker (Hinweis-Stufen aus der Loesung)?
- Wie oft setzt sich ein geteiltes Raetsel zurueck?
