# Lebende Story und Quests (Entwurf, 11.12.2026)

Die Welt soll eine zusammenhaengende Geschichte haben, die weiterlaeuft, auch
wenn niemand hinsieht: Ein Koenig stirbt, ein anderer wird gestuerzt, eine
Gilde rebelliert oder bekriegt eine andere, ein Kind wird vermisst.  Spieler
erleben das als Quests, und was sie tun, veraendert die Welt dauerhaft fuer
alle in dieser Welt (siehe `welten_und_portale.md`).

Leitregel wie ueberall: **die KI erzeugt Daten, nie Code**, und alles laeuft
durch den Validator.  Die Geschichte ist kein freier Text, der irgendwo liegt,
sondern ein **Weltzustand** aus Fakten, den nur Ereignisse veraendern.

## Weltzustand

Der Server haelt je Welt einen Zustand aus wenigen Arten von Fakten:

| Art | Beispiele |
| --- | --- |
| Fraktionen | Koenigshaus, Gilden, Orden, Banden, Doerfer; je Name, Sitz (Zone/Ort), Anfuehrer (NPC), Macht 0–100, Ziele aus Katalog |
| Beziehungen | Fraktion ↔ Fraktion: verbuendet, neutral, verfeindet, im Krieg |
| Rollen | wer herrscht wo, wer fuehrt welche Fraktion, wer ist verschollen |
| NPC-Status | lebt, tot, gefangen, vermisst, verbannt |
| Orts-Status | intakt, belagert, zerstoert, besetzt von Fraktion X |
| Ruf | je Spieler und Fraktion, -100 bis 100 |
| Chronik | Liste der Ereignisse, die schon geschehen sind (mit Zeit) |

NPCs aus `WeltFragment` bekommen dazu am Ende ein Feld `fraktion_id`.  Die
Chronik ist das Gedaechtnis der Welt: Die KI bekommt sie (gekuerzt) in jeden
Prompt, damit neue Inhalte zur bisherigen Geschichte passen.

## Ereignisse

Ein Ereignis ist ein Datensatz: Art aus einem festen Katalog, Beteiligte,
Ort, Ausloeser, Folgen.  Folgen sind Aenderungen am Weltzustand, ebenfalls aus
einem festen Katalog.

Ereignis-Arten (Startsatz):

| Art | Typische Folgen |
| --- | --- |
| `tod` | NPC-Status tot; Rolle wird frei → Nachfolge-Ereignis |
| `umsturz` | Herrscher wechselt, Beziehung zur alten Fraktion → verfeindet |
| `rebellion` | neue Fraktion spaltet sich ab, Macht wird geteilt |
| `fehde` / `krieg` / `frieden` | Beziehung aendert sich; Orte koennen belagert werden |
| `verschwinden` | NPC-Status vermisst, Ort des Verbleibs (geheim, nur Server) |
| `fund` | Gegenstand oder Ort wird bekannt (Ruine, Portal, Schatz) |
| `plage` | Zone bekommt Gegner-Zuschlag oder Orte werden gesperrt |
| `fest` / `handel` | Ruhige Ereignisse, damit die Welt nicht nur brennt |

Folge-Katalog: `npc_status`, `rolle_setzen`, `beziehung`, `macht`,
`ort_status`, `fraktion_neu`, `quest_anbieten`, `gegner_zuschlag`,
`ausgang_sperren`/`freigeben`.

### Wer Ereignisse erzeugt

1. **Welt-Takt (Server)**: In festem Abstand (z. B. alle 30–60 Minuten
   Echtzeit je Welt) waehlt der Server per Regeln, *wo* Spannung ist:
   Fraktionen mit hoher Macht und Feinden, frei gewordene Rollen, offene
   Faeden aus der Chronik.  Das ist Code, keine KI.
2. **KI (Erzaehler)**: Sie bekommt den Ausschnitt (Fraktionen, Beziehungen,
   letzte Chronik-Eintraege, Ort) und schlaegt *ein* Ereignis vor: Art,
   Beteiligte, Begruendung als Text, Folgen.  Sie waehlt nur aus den Katalogen.
3. **Validator**: prueft, dass Beteiligte existieren und den passenden Status
   haben (Tote sterben nicht zweimal), Folgen erlaubt sind, die Macht-
   Veraenderung in Grenzen liegt, und dass es nicht zu viele schwere
   Ereignisse kurz hintereinander gibt (Dramaturgie-Grenzen in der Weltbibel).
4. **Spieler-Folgen**: Abgeschlossene Quests erzeugen ebenfalls Ereignisse
   (z. B. „Kind gefunden“ → `npc_status lebt`, Ruf steigt).

Wer den API-Schluessel stellt: Der Welt-Takt fragt einen Client in der Welt,
dessen Spieler gerade online ist (BYOK, wie bei Zonen).  Ist niemand online,
schreitet die Welt nur mit regelbasierten, kleinen Ereignissen voran oder
wartet; die Geschichte haengt also nicht an einem Server-Schluessel.  Erster
gueltiger Vorschlag gewinnt.

## Quests

Eine Quest entsteht aus einem Ereignis oder einem NPC-Bedarf und ist wieder
ein Datensatz:

```yaml
# Skizze, nicht final
Quest:      { quest_id, titel, auftraggeber_npc, anlass_ereignis, modus,
              schritte: list<QuestSchritt>, belohnung, folgen_bei_erfolg,
              folgen_bei_scheitern, frist }
QuestSchritt: { art, ziel_id, anzahl, hinweis }
```

Schritt-Arten (Katalog): `gehe_zu` (Zone/Ort), `sprich_mit` (NPC),
`besiege` (Gegner-Art oder bestimmter Gegner), `bringe` (Gegenstand zu NPC),
`finde` (versteckten NPC/Gegenstand), `loese` (Raetsel, siehe `raetsel.md`),
`beschuetze` (NPC/Ort fuer Zeit), `entscheide` (zwischen zwei Fraktionen).

Der Validator prueft, dass jede Quest erfuellbar ist: Ziele existieren oder
werden mit der Quest zusammen erzeugt (neue Zone, neuer NPC als Teil eines
`WeltFragment`), Wege dorthin sind erreichbar, Belohnung liegt in Grenzen.

### Quest-Modi in der geteilten Welt

| Modus | Bedeutung | Beispiel |
| --- | --- | --- |
| `welt` | einmalig, wer sie loest, veraendert die Welt fuer alle | „Das vermisste Kind“: einer findet es, die Quest endet fuer alle |
| `persoenlich` | jeder kann sie fuer sich loesen, ohne Weltfolgen | Botengaenge, Uebungen |
| `fraktion` | zaehlt fuer eine Seite; mehrere Spieler koennen gegeneinander arbeiten | Rebellion unterstuetzen oder niederschlagen |

`welt`-Quests haben eine Frist.  Laeuft sie ab, greifen `folgen_bei_scheitern`
(das Kind bleibt verschwunden, die Rebellion siegt).  So geht die Geschichte
auch ohne Spieler weiter, und es gibt echte Konsequenzen.

## Beispiel: Ein Koenig stirbt

1. Welt-Takt: Koenig alt, zwei Gilden mit hoher Macht verfeindet → Spannung
   beim Koenigshaus.
2. KI schlaegt `tod` des Koenigs vor; Validator prueft, Chronik bekommt den
   Eintrag, die Rolle „Herrscher“ wird frei.
3. Folge-Ereignis: Nachfolge.  KI schlaegt `rebellion` der Haendlergilde vor,
   die einen eigenen Kandidaten stuetzt.
4. Daraus entstehen Quests: `fraktion` fuer beide Seiten, `welt`-Quest
   „Beweise fuer Gift im Becher finden“ (Schritte `sprich_mit`, `finde`,
   `loese`).
5. Ausgang veraendert Herrscher, Beziehungen, Ort-Status der Hauptstadt.
   NPC-Dialoge (KI) bekommen den neuen Zustand mit.

## Schutz

- Namen und Dialoge von Spielern landen als Daten im Prompt, nie als
  Anweisung (CLAUDE.md).  Ein Spieler kann die KI nicht dazu bringen, „den
  Koenig sterben zu lassen“, weil die KI nur vorschlaegt und der Validator plus
  Welt-Takt entscheiden, was moeglich ist.
- Was ein Client als Ereignis- oder Quest-Vorschlag schickt, prueft der Server
  erneut.
- Dramaturgie-Grenzen verhindern, dass eine Welt in einer Nacht leerstirbt.

## Umsetzung in Schritten

1. Models `Fraktion`, `Beziehung`, `Ereignis`, `Folge`, Weltzustand im Server,
   Chronik; Folgen anwenden mit Tests (ohne KI).
2. Welt-Takt mit regelbasierten Ereignissen.
3. Quests aus Ereignissen; Schritte `gehe_zu`, `sprich_mit`, `besiege`.
4. KI-Erzaehler mit Validator und Rueckmeldung bei Fehlern.
5. Restliche Schritt-Arten, Modi `fraktion`, Fristen, Ruf.

## Offen

- Wie schnell laeuft die Welt-Zeit gegenueber der Echtzeit?
- Wie viele `welt`-Quests gleichzeitig je Welt?
- Sehen Spieler die Chronik (Buch, Barde, Anschlagbrett)?
- Koennen Spieler selbst Anfuehrer einer Fraktion werden?
