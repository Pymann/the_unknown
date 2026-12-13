# Quests, NPC-Profile und Dialoge (Stand 13.12.2026)

Ausfuehrlicher Vorschlag mit Begruendung: Claude-Dokument "Quests, NPCs und
Dialoge mit der Claude API: Architekturvorschlag" (im Projekt verlinkt).  Hier
steht, was davon im Code gilt.

## Grundsaetze

- Das Modell liefert Daten (`Quest`, `NpcProfil`, `DialogZug`), nie Code, und
  waehlt Arten, Ziele, Aktionen nur aus `story:` in `data/welt/weltbibel.yaml`.
- Alles laeuft durch den `StoryValidator`, im Client und noch einmal auf dem Server.
- Ohne Schluessel ist alles spielbar: jede KI-Stelle hat eine Vorlage (Schritt 2).

## Weltkonsistenz

Die `FaktenBasis` haelt `WeltFakt`e, eindeutig je (art, subjekt).  Jeder
generierte Text bringt seine Aussagen als `Behauptung`en mit.  Der Validator meldet:

- einen anderen Wert als der Fakt (Herberge ist keine Schmiede, Maren bleibt Bierbrauerin),
- eine Art, die ein Text nicht neu einfuehren darf (Krieg, Wetter, Herrscher: nur Ereignisse),
- zwei verschiedene Werte im selben Text (Hoehle im Norden und im Sueden).

Bestaendigkeit je Art (`fest`, `langsam`, `fluechtig`) steht in der Weltbibel.
Geruechte (`geruecht: true`) und Arten in `NpcProfil.luegt_ueber` sind gewollte
Unwahrheiten und werden nicht als Widerspruch gewertet; Geruechte werden nie Fakt.

## Offene Inhalte

Ein Quest-Schritt darf auf einen `InhaltsBedarf` derselben Quest zeigen: etwas,
das es noch nicht gibt.  Der Steckbrief (feste Behauptungen) und die Lage
(`<richtung>:<nah|weit>` von `bezug_zone`) sind verbindlich.  Platzieren
(neue Zone, sonst Notfall durch den Welt-Takt) kommt mit dem Server-Schritt.

## Code

| Datei | Inhalt |
| --- | --- |
| `src/shared/story/quest.aiml` | `QuestSchritt`, `Belohnung`, `Quest` |
| `src/shared/story/welt_fakt.aiml` | `WeltFakt`, `Behauptung`, `InhaltsBedarf` |
| `src/shared/story/dialog.aiml` | `DialogAntwort`, `DialogAktion`, `DialogZug` |
| `src/shared/story/npc_profil.aiml` | `NpcProfil`, `QuestStand` |
| `src/shared/story/story_kataloge.aiml` | Kataloge und Grenzen aus der Weltbibel |
| `src/shared/story/fakten_basis.aiml` | Fakten, Widerspruchspruefung |
| `src/shared/story/story_validator.aiml` | Quest, Profil, Dialog, Bedarfe |
| `src/shared/story/story_runtime.aiml` | classgroup `StoryRuntime` (Kataloge, Fakten, Validator; fuer den Server) |
| `src/shared/story/vorlagen_satz.aiml`, `vorlagen.aiml` | Dialogbaeume und Quests je Rolle aus `data/welt/vorlagen.json` |
| `src/client/story/quest_buch.aiml` | QuestBuch: Quests, Fortschritt ueber Ereignisse, Speichern (`tu_quests`) |
| `src/client/story/gespraech.aiml` | Gespraech durch einen Dialogbaum, jeder Zug durch den Validator |
| `src/client/story/spiel_story.aiml` | classgroup `SpielStory` fuer den Client |
| `src/client/ki/` | Claude-Client, Abruf im Thread, KiDienst |

## Ereignisse aus dem Spiel

`SpielUi` meldet dem QuestBuch: Ort betreten und Zone betreten (`gehe_zu`), NPC
angesprochen (`sprich_mit`), Gegner besiegt (`besiege`, Art des Gegners), Ding
untersucht (`untersuche`, Art des Dings) und Sammelding eingesammelt (`sammle`,
Art).
Reden spricht den NPC des Raums an, draussen einen der Zone.  Belohnungen:
Gegenstaende in den Beutel; Gold wird nur gemeldet, bis der Spielstand Gold kennt.

Vorlagen fuer den Wirt (Maren), wenn Claude aus ist oder ausfaellt: "Das Fass
hinter der Theke" (Fass untersuchen, mit Maren reden), "Der Geist am Brunnen"
(Nebelgeist besiegen, mit Maren reden) und "Pilze fuer die Suppe" (vier Pilze
sammeln, mit Maren reden).  Alle anderen Rollen bekommen die allgemeine Vorlage `*`.

Einschraenkung: `SpielStory` wiederholt die drei Instanzen der `StoryRuntime`,
weil aiml v2.0.0.16 eine classgroup aus einer anderen Datei nicht als Subgroup
findet ("unknown group").

## Claude-Client

`src/client/ki/`: `ClaudeAuftrag` (Modell, Effort, max_tokens, stabiler Teil,
Kontext, Aufgabe, Spielereingabe, Schema) wird mit `ClaudeClient.anfrage` zu
Request-JSON fuer `POST /v1/messages`:

- `system[0]` ist der stabile Teil mit `cache_control: ephemeral`, danach der
  Kontext ohne Cache, zuletzt die Nachricht mit Aufgabe und Eingabe.
- Die Spielereingabe steht in `<spieler_eingabe>`, `<` wird zu `&lt;`.
- `output_config.format` ist `json_schema` mit einem Schema aus `data/schemas/`
  (Quest, NpcProfil, DialogZug, streng, Enums aus der Weltbibel).
  `test_claude_client` prueft, dass die Schemas zu den Models passen.
- Opus bekommt `fallbacks: "default"` und den Beta-Header, Haiku nicht.

`ClaudeClient.auswerten(status, text, versuch)` liefert ein `ClaudeErgebnis`:
`ok` (Text des letzten Textblocks), `wiederholen` (429, 529, 5xx; Wartezeit 5 s,
verdoppelt je Versuch), `schluessel` (401/403), `ablehnung` (refusal),
`abgeschnitten` (max_tokens), `fehler` (sonst, auch Status 0 = keine Verbindung).
Der Schluessel erscheint in keiner Meldung.

`KiLeitung` (`ki_abruf.aiml`) schickt den Abruf mit `http.fetch_start`
(aiml ab v2.0.0.17, PR 160; spec/32_2 F32-2-67…73): im Browser und in der APK als
`fetch().then()` ohne Asyncify, nativ in einem Thread der Runtime.  Der Takt
fragt `bereit()`, `abholen()` wertet aus; ein `retry-after` der API ersetzt
die eigene Wartezeit.  Hoechstens ein Abruf je Leitung.  `test_ki_abruf` laeuft
gegen einen lokalen Mock-Server, der 300 ms wartet, und prueft, dass der Takt
weiterlaeuft.  (Bis dahin lief der Abruf ueber `spawn`, das im WASM-Build
nie anlief; der KiDienst schaltet in so einem Fall nach 1,5 s auf Vorlagen.)

## KiDienst

`src/client/ki/ki_dienst.aiml`, Instanz `kidienst` in `SpielStory`.  Das Spiel
gibt einen `KiAuftrag` (Art, Cache-Schluessel, Kontext, Aufgabe,
Spielereingabe, bei `dialog_zug` das Profil) und holt ein `KiErgebnis` mit
`quelle` "cache", "ki" oder "vorlage".  Bei "vorlage" nimmt es die Vorlage.

- Arten, Modelle, Effort, max_tokens und Schemas: `ki:` in der Weltbibel;
  die Regeln fuer den stabilen Prompt-Teil: `data/welt/ki_regeln.txt`.
- Geraete-Cache `tu_ki_<art>_<schluessel>`; ein Eintrag zaehlt nur, wenn er
  heute noch durch den Validator kommt.
- Ohne Schluessel oder ausgeschaltet: sofort Vorlage.
- 429, 529, 5xx: bis zu `wiederholungen` Mal nach der Wartezeit.
- Ungueltige Antwort: eine Reparaturrunde mit der Fehlerliste, dann Vorlage.
- Ablehnung, Abschneiden, falscher Schluessel, Zeitlimit (20 s): Vorlage.
  Ein nach dem Zeitlimit noch laufender Abruf wird verworfen.

`test_ki_dienst` spielt alle Faelle gegen einen lokalen Mock-Server durch.
## KI im Gespraech

Mit Claude-Schluessel und eingeschalteter KI schreibt Claude die Zuege eines
Gespraechs (`dialog_zug`, Haiku 5.5).  Das Profil und die anbietbaren Quests
kommen aus der Vorlage der Rolle; der Kontext enthaelt die Fakten der Zone
und den bisherigen Verlauf, die gewaehlte Antwort steht als Spielereingabe in
`<spieler_eingabe>`.  Waehrend Claude schreibt, zeigt die DialogBox "...".
Faellt Claude aus, beginnt das Gespraech nach Vorlage oder endet mitten drin
neutral.  Der Dank nach einer erledigten Quest kommt immer aus der Vorlage;
Geschenke verteilt nur die Vorlage.  Cache: `tu_ki_dialog_zug_<npc>_<pfad>`.

Schluessel: Feld "CLAUDE-KEY" in der Charaktererstellung und im Menue
waehrend des Spiels (Knopf "Menü" in der Leiste oder Esc; OK speichert,
leer + OK entfernt, AN/AUS schaltet).  Dort steht auch der PixelLab-Key.  Er liegt
nur in `localStorage` (`claude_schluessel`, Schalter `claude_aus`), wird nie
angezeigt und geht nur an api.anthropic.com.  Test: `test_ki_gespraech`.

## Anzeige: Dialogfenster, Questlog, Dinge im Raum

- **Dialogfenster** (`DialogBox`): Der Text wird auf die Fensterbreite umgebrochen
  (`engine.text_width`, Szenenschrift pixelify 16) und seitenweise gezeigt, vier Zeilen
  je Seite.  Tippen zeigt erst die ganze Seite, dann die naechste; `^` blaettert zurueck,
  `v` zeigt, dass noch etwas kommt.  Antworten erscheinen erst auf der letzten Seite, zu
  lange werden mit "..." gekuerzt.  Claude soll kurz antworten (Antwort hoechstens sechs
  Woerter, Text hoechstens drei Saetze).
- **Questlog** (`QuestLog`, HUD-Knopf "Quests", Taste J): aktive Quests mit Auftraggeber,
  Anlass und naechstem Schritt (mit Zaehler), darunter die erledigten; in einer
  scrollbaren `textbox`.
- **Dinge im Raum** (`DialogDing` am Ende von `DialogZug`): Erwaehnt ein Zug etwas, das
  sichtbar im Raum stehen soll ("ein Fass hinter der Theke"), steht es unter `dinge`
  (art aus `story.ding_arten`, `bei` = Objektart daneben oder leer, kurze Beschreibung,
  hoechstens `story.grenzen.dinge_max`).  Der StoryValidator prueft das wie den Rest des
  Zugs.  Das Spiel stellt es als `KartenObjekt` mit der id `ding_<npc>_<art>` auf die
  aktuelle Karte: erst ueber das Objekt `bei` ("dahinter"), dann links/rechts, dann davor,
  sonst neben den Helden; gibt es die id schon, passiert nichts (ein Cache-Treffer stellt
  nichts doppelt).  Die Karte im Fragment aendert sich mit und wird mit der Zone
  gespeichert; das HUD meldet die Beschreibung.  Was schon im Raum steht, geht als
  "Im Raum stehen: ..." in den Kontext.

## Quests von Claude (Dezember 2026)

Mit Schluessel und eingeschalteter KI erfindet Claude die Quest selbst, bevor
der NPC zu sprechen beginnt (`Gespraech.ki_quest_anfragen`, Art
`quest_erzeugen`, Opus, Effort low):

- **Wann:** wenn der NPC keine aktive Quest beim Spieler hat.  id und
  Cache-Schluessel sind `ki_<npc_id>_<erledigte Quests dieses NPC>`: bis eine
  erledigt ist, bietet er dieselbe Quest an (auch nach Ablehnen), danach eine
  neue.
- **Was Claude waehlen darf:** zwei bis drei Schritte aus `besiege` (Gegnerart
  aus `gegner_arten`), `sammle` (aus `sammel_arten`), `untersuche` (aus
  `ding_arten`), `sprich_mit`/`gehe_zu` (ids aus den Fakten), `bringe`
  (Gegenstand); der letzte Schritt fuehrt zum Auftraggeber zurueck.  `bedarfe`
  bleibt vorerst leer (Platzieren neuer NPCs/Orte ist Schritt 5).
- **Pruefung:** Der KiDienst prueft die Antwort mit `quest_pruefen` (Reparatur-
  runde bei Fehlern).  Danach setzt das Spiel quest_id, Auftraggeber und
  Herkunft selbst und prueft noch einmal.  Erst dann ist sie die einzige
  Quest, die der NPC im folgenden Dialog anbieten darf.  Faellt etwas aus,
  bleiben die Vorlagen.

## Quest-Teile in der Welt (QuestWelt)

Was eine angenommene Quest braucht, erscheint draussen in der Zone
(`src/client/welt/quest_welt.aiml`; beim Laden eines Stands fuer alle aktiven
Quests, idempotent):

| Schritt | in der Welt |
| --- | --- |
| `besiege` | die Gegner (hoechstens drei je Schritt), durch den GegnerValidator |
| `untersuche` | ein Ding dieser Art draussen, wenn es in der Zone (auch drinnen) keines gibt |
| `sammle` | so viele Sammeldinge draussen, wie fuer `anzahl` fehlen (hoechstens acht) |

Wer neben einem Ding steht, das ein aktueller Schritt verlangt, sammelt es
(es verschwindet von der Karte) oder untersucht es (je Ding einmal); das
Ereignis geht ans QuestBuch.  Sammeldinge haben Platzhalter-Grafiken (Pilz,
Kraut, Beeren).

## Schritte

1. [x] Models, Kataloge, Faktenbasis, StoryValidator (`test/unit/test_story_validator.aiml`)
2. [x] Vorlagen (`data/welt/vorlagen.json`), QuestBuch, DialogBox an Vorlagen
3. [x] Claude-Client mit Abruf im Thread (`test_claude_client`, `test_ki_abruf`)
4. [x] KiDienst: Auftragsarten, Reparaturrunde, Cache, Fallback (`test_ki_dienst`)
5. [ ] Server: `story_holen`, `story_einreichen`, Fakten, Wetter-Takt, Bedarfe platzieren
6. [ ] Weltzustand aus `story_und_quests.md`
