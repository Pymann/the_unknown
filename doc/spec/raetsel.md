# Raetsel (Entwurf, 11.12.2026)

Neben Gegnern gibt es Raetsel: Orte, an denen man nicht mit dem Schwert,
sondern mit Ueberlegen weiterkommt.  Vorbild ist das Gefuehl von Action-RPGs
mit Dungeons und Schreinen, nicht deren Inhalt: Mechaniken, Raeume und Texte
sind eigene.

Es gilt dieselbe Regel wie fuer Zonen und Gegner: **die KI erzeugt Daten, nie
Code**.  Sie setzt ein Raetsel aus einem festen Baustein-Katalog der Weltbibel
zusammen, und der Validator prueft, dass es loesbar ist, bevor es gespeichert
wird.

## Aufbau eines Raetsels

Ein Raetsel liegt in einer Zone, an einem Ort, und besteht aus:

| Teil | Inhalt |
| --- | --- |
| Raster | kleines Feld (hoechstens 12 × 12), Zellen: Boden, Wand, Abgrund, Wasser |
| Elemente | Bausteine aus dem Katalog, je mit Position und wenigen Werten |
| Verbindungen | welcher Ausloeser welches Element schaltet (`schalter_3 → tor_1`) |
| Ziel | ein Zustand, z. B. „Tor zum Ausgang offen“ oder „Truhe erreichbar“ |
| Hinweise | Texte fuer Tafeln oder NPCs, die auf die Loesung deuten |
| Belohnung | Gegenstand, Ausgang, Wissen (Quest-Fortschritt, siehe `story_und_quests.md`) |

Als Model (neue Felder nur am Ende, CLAUDE.md):

```yaml
# src/shared/welt/raetsel.aiml (Skizze, nicht final)
Raetsel:  { raetsel_id, zone_id, ort_id, titel, breite, hoehe, zellen: string,
            elemente: list<RaetselElement>, verbindungen: list<RaetselVerbindung>,
            ziel: string, hinweise: list<string>, belohnung: string, modus: string }
RaetselElement:     { element_id, art, spalte, zeile, wert }
RaetselVerbindung:  { von_id, nach_id, wirkung }
```

`WeltFragment` bekommt am Ende das Feld `raetsel: list<Raetsel>`.

## Baustein-Katalog (Weltbibel)

Startsatz, bewusst klein und kombinierbar:

| Baustein | Verhalten |
| --- | --- |
| `schalter` | umschalten durch Schlag; an/aus |
| `druckplatte` | aktiv, solange Spieler, Block oder Gegner darauf steht |
| `block` | kann geschoben werden, eine Zelle pro Stoss, nicht gezogen |
| `tor` | offen/zu, wird von Verbindungen geschaltet |
| `schluessel` / `schloss` | Schluessel wird getragen, oeffnet genau ein Schloss |
| `kristall` | lenkt einen Lichtstrahl um 90°; drehbar durch Schlag |
| `lichtquelle` / `lichtsockel` | Sockel ist aktiv, wenn Licht ihn trifft |
| `becken` | Wasserstand hoch/niedrig; niedrig macht Wasserzellen begehbar |
| `glocke` | Teil einer Folge: Glocken in der richtigen Reihenfolge schlagen |
| `zeitschalter` | bleibt nach Ausloesen n Takte aktiv, dann aus |

Verbindungs-Wirkungen: `oeffnet`, `schliesst`, `schaltet_um`, `hebt_wasser`,
`senkt_wasser`.  Mehrere Ausloeser auf ein Ziel sind UND-verknuepft
(alle aktiv), sofern nicht `wert: "oder"` gesetzt ist.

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

Die Welt ist geteilt; ein Raetsel auch.  Pro Raetsel gibt es einen `modus`:

| Modus | Verhalten | Wofuer |
| --- | --- | --- |
| `geteilt` | ein Zustand fuer alle in der Zone; einmal geloest, bleibt offen, bis die Welt es zuruecksetzt | Tore, Bruecken, Wege in der offenen Welt |
| `je_spieler` | jeder Spieler hat eigenen Zustand (eigene Instanz) | Pruefungen, Belohnung pro Person |
| `gemeinsam` | geteilt, aber Ziel verlangt mehrere Spieler (z. B. zwei Druckplatten gleichzeitig) | Gruppenraetsel |

Der Server haelt den Zustand und entscheidet jeden Zug (wie beim Kampfwurf);
der Client zeigt an und meldet Aktionen.  Bei `geteilt` kann ein anderer
Spieler das Raetsel „kaputt“ schieben; dafuer gibt es einen **Zuruecksetzen-
Hebel** am Eingang, der den Startzustand wiederherstellt.  Geteilte Raetsel
setzen sich ausserdem nach einer Weile ohne Spieler selbst zurueck.

## Raetsel als Sperre

Ein Raetsel kann einen Zonenausgang sperren: Der Ausgang hat dann ein Ziel,
das erst nach der Loesung gilt (`ZoneExit` bekommt am Ende ein Feld
`gesperrt_durch: string` mit der `raetsel_id`).  Der Server laesst den Wechsel
in die Nachbarzone erst zu, wenn das Raetsel geloest ist.  Bei `geteilt` gilt
das fuer alle, bei `je_spieler` nur fuer den, der es geloest hat.

## Ablauf der Erzeugung

1. Die Zone wird erzeugt (wie bisher).  Der Prompt enthaelt den Baustein-
   Katalog, die Grenzen der Zonenstufe und den Ort.
2. Die KI liefert das Raetsel als Teil des `WeltFragment`.
3. Der Validator prueft Form, Grenzen und Loesbarkeit.  Ist es unloesbar, geht
   die Fehlermeldung an die KI zurueck (hoechstens zwei weitere Versuche),
   sonst bleibt der Ort ohne Raetsel.
4. Der Server speichert Raetsel und Loesung; Clients bekommen das Raetsel ohne
   Loesung.

## Umsetzung in Schritten

1. Model `Raetsel` und Katalog in der Weltbibel; Validator fuer Form.
2. Loeser (Breitensuche) mit Bausteinen `schalter`, `druckplatte`, `block`, `tor`;
   Tests mit handgeschriebenen loesbaren und unloesbaren Raetseln.
3. Server-Zustand und RPC `raetsel_aktion` (Modus `geteilt`), Sync per `mirror`.
4. Restliche Bausteine, Modi `je_spieler` und `gemeinsam`, Ausgangssperre.
5. Erzeugung durch die KI mit Rueckmeldung bei Fehlern.

## Offen

- Darstellung: Raetselraster als eigener Raum oder Teil der Zonenkarte?
- Kampf im Raetsel (Gegner auf Druckplatten) erst spaeter?
- Werden Hinweise bei langem Haengen staerker (Hinweis-Stufen aus der Loesung)?
- Wie oft setzt sich ein geteiltes Raetsel zurueck?
