# Welten und Portale (Entwurf, 11.12.2026)

Nicht jeder Spieler bekommt eine eigene Welt, aber eine Welt hat Platz fuer
eine begrenzte Zahl von Spielern.  Die Zahl ist ein Parameter der
Weltbibel (`limits.player_each_world`) und noch nicht festgelegt: 20 bei kleinen
Welten oder etwa 100 bei einer sehr grossen Welt.  Ist sie voll, entsteht eine
neue Welt.  Welten sind ueber Portale verbunden.

## Begriffe

| Begriff | Bedeutung |
| --- | --- |
| Welt (`realm_id`) | eigene Geschichte, eigene Zonen, eigener Weltzustand (Fraktionen, Chronik, siehe `story_and_quests.md`) |
| Heimatwelt | die Welt, in der ein Character angelegt wurde |
| Portal | besonderer Place, der eine Zone der einen Welt mit einer Zone einer anderen verbindet |
| Kapazitaet | Zahl der Charaktere mit dieser Heimatwelt (nicht: gerade online) |

`Zone` hat schon `realm_id`.  `Character` bekommt am Ende `heimat_realm_id`
und `realm_id` (wo er gerade ist).

## Wann eine Welt voll ist

Gezaehlt werden Heimat-Charaktere, die in den letzten n Tagen aktiv waren.
Ab der Kapazitaet (`limits.player_each_world`) nimmt die Welt keine neuen Charaktere
mehr auf.  Besucher durch Portale zaehlen nicht, aber eine Obergrenze fuer
gleichzeitig Anwesende schuetzt den Server.

## Neue Welt anlegen

1. Ein neuer Spieler tritt bei, alle offenen Welten sind voll.
2. Der Server legt eine Welt an: neue `realm_id`, eigener Startort.  Den
   Startort und die Gruendungsgeschichte (Fraktionen, Herrscher, erste
   Spannungen) erzeugt die KI mit dem Schluessel dieses Spielers, Validator wie
   immer.  Bis das fertig ist, steht ein fester Startort aus der Weltbibel
   bereit.
3. Die Welt bekommt einen eigenen Ton aus der Weltbibel (Thema, Klima,
   Leitkonflikt), damit Welten sich unterscheiden.
4. Eine bestehende Welt bekommt ein Portal zur neuen (siehe unten).

Startort-Zuweisung beim Beitritt (`join`): die aelteste Welt, die noch
Platz hat; Spieler koennen spaeter optional eine Welt waehlen (Freunde
zusammen).  Erst wenn keine Platz hat, wird eine neue angelegt.

## Portale

- Ein Portal ist ein Place (`place_type: portal`) in einer Zone mit Ziel
  `realm_id` + `zone_id`.  Es gibt immer ein Gegenportal.
- Neue Welten werden an bestehende angeschlossen; daraus entsteht ein Netz,
  kein Stern, damit es keine Mitte gibt, durch die alle muessen.
- Portale koennen selbst Story sein: ein `fund`-Ereignis entdeckt ein Portal,
  eine Quest oeffnet es, ein Raetsel sperrt es (`puzzles.md`).
- Beim Durchschreiten wechselt der Character die Welt; Ausruestung,
  Attribute und Stufe kommen mit.  Ruf gilt je Welt.

## Server und Sharding

Ein Server-Prozess (`GameServer`) fuehrt eine oder mehrere Welten.  Welten
sind die natuerliche Grenze: kein Kampf, kein Raetsel und kein Ereignis reicht
ueber Welten hinweg, nur Portalwechsel.

| Schritt | Aufbau |
| --- | --- |
| jetzt | ein Prozess, eine Welt (`start_town`) |
| bald | ein Prozess, mehrere Welten; `player` und Zonen-Speicher je `realm_id` |
| spaeter | ein Prozess je Welt (oder Gruppe), ein kleiner Verteiler beim Beitritt, der den Client an den richtigen Prozess schickt; Portal = Wechsel der Verbindung mit Uebergabe des Charakters |

Speicherung je Welt getrennt (eigener Ordner bzw. eigener Bereich in Kontor),
damit eine Welt einzeln gesichert, verschoben oder zurueckgesetzt werden kann.

## Umsetzung in Schritten

1. `realm_id` in Character (am Ende), `WorldService` haelt Zonen je Welt.
2. Kapazitaet und Startort-Zuweisung in `join`, mit Test (Kapazitaet
   im Test klein setzen, der naechste Spieler landet in einer neuen Welt).
3. Place-Typ `portal`, RPC `portal_enter`, Gegenportal beim Anlegen.
4. KI-Gruendung neuer Welten.
5. Mehrere Prozesse und Verteiler.

## Offen

- Kapazitaet: 20, 100 oder je nach Serverlast?  Wird spaeter festgelegt;
  bei 100 muss die Welt entsprechend gross werden (mehr Zonen je Welt,
  mehr Fraktionen und parallele Story-Faeden).
- Was passiert mit Welten, in denen niemand mehr aktiv ist (ruhen lassen,
  zusammenlegen)?
- Duerfen Spieler ihre Heimatwelt wechseln?
