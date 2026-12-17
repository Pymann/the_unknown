# Quests, NPC-Profile und Dialoge (Stand 13.12.2026)

Ausfuehrlicher Vorschlag mit Begruendung: Claude-Dokument "Quests, NPCs und
Dialoge mit der Claude API: Architekturvorschlag" (im Projekt verlinkt).  Hier
steht, was davon im Code gilt.

## Grundsaetze

- Das Modell liefert Daten (`Quest`, `NpcProfile`, `DialogTurn`), nie Code, und
  waehlt Arten, Ziele, Aktionen nur aus `story:` in `data/world/world_bible.yaml`.
- Alles laeuft durch den `StoryValidator`, im Client und noch einmal auf dem Server.
- Ohne Schluessel ist alles spielbar: jede KI-Stelle hat eine Vorlage (Schritt 2).

## Weltkonsistenz

Die `FactBasis` haelt `WorldFact`e, eindeutig je (art, subjekt).  Jeder
generierte Text bringt seine Aussagen als `Claim`en mit.  Der Validator meldet:

- einen anderen Wert als der Fakt (Herberge ist keine Schmiede, Maren bleibt Bierbrauerin),
- eine Art, die ein Text nicht neu einfuehren darf (Krieg, Wetter, Herrscher: nur Ereignisse),
- zwei verschiedene Werte im selben Text (Hoehle im Norden und im Sueden).

Bestaendigkeit je Art (`fixed`, `slow`, `fleeting`) steht in der Weltbibel.
Geruechte (`rumor: true`) und Arten in `NpcProfile.lies_about` sind gewollte
Unwahrheiten und werden nicht als Widerspruch gewertet; Geruechte werden nie Fakt.

## Offene Inhalte

Ein Quest-Schritt darf auf einen `ContentNeed` derselben Quest zeigen: etwas,
das es noch nicht gibt.  Der Steckbrief (feste Behauptungen) und die Lage
(`<direction>:<near|far>` von `ref_zone`) sind verbindlich.  Platzieren
(neue Zone, sonst Notfall durch den Welt-Takt) kommt mit dem Server-Schritt.

## Code

| Datei | Inhalt |
| --- | --- |
| `src/shared/story/quest.aiml` | `QuestStep`, `Reward`, `Quest` |
| `src/shared/story/world_fact.aiml` | `WorldFact`, `Claim`, `ContentNeed` |
| `src/shared/story/dialog.aiml` | `DialogAnswer`, `DialogAction`, `DialogTurn` |
| `src/shared/story/npc_profile.aiml` | `NpcProfile`, `QuestProgress` |
| `src/shared/story/story_catalogs.aiml` | Kataloge und Grenzen aus der Weltbibel |
| `src/shared/story/fact_basis.aiml` | Fakten, Widerspruchspruefung |
| `src/shared/story/story_validator.aiml` | Quest, Profil, Dialog, Bedarfe |
| `src/shared/story/story_runtime.aiml` | classgroup `StoryRuntime` (Kataloge, Fakten, Validator; fuer den Server) |
| `src/shared/story/template_sentence.aiml`, `templates.aiml` | Dialogbaeume und Quests je Rolle aus `data/world/templates.json` |
| `src/client/story/quest_book.aiml` | QuestBook: Quests, Fortschritt ueber Ereignisse, Speichern (`tu_quests`) |
| `src/client/story/conversation.aiml` | Conversation durch einen Dialogbaum, jeder Zug durch den Validator |
| `src/client/story/game_story.aiml` | classgroup `GameStory` fuer den Client |
| `src/server/ai/` | Claude-Client, Abruf im Thread, AiService (Server) |
| `src/client/net/ai_client.aiml` | AiClient: Auftraege ueber die GameApi |

## Ereignisse aus dem Spiel

`GameUi` meldet dem QuestBook: Place betreten und Zone betreten (`go_to`), NPC
angesprochen (`talk_with`), Enemy besiegt (`defeat`, Art des Gegners), Ding
untersucht (`examine`, Art des Dings) und Sammelding eingesammelt (`gather`,
Art).
Reden spricht den NPC des Raums an, draussen einen der Zone.  Belohnungen:
Gegenstaende in den Beutel; Gold wird nur gemeldet, bis der SaveState Gold kennt.

Templates fuer den Wirt (Maren), wenn Claude aus ist oder ausfaellt: "Das Fass
hinter der Theke" (Fass untersuchen, mit Maren reden), "Der Geist am Brunnen"
(Nebelgeist besiegen, mit Maren reden) und "Pilze fuer die Suppe" (vier Pilze
sammeln, mit Maren reden).  Alle anderen Rollen bekommen die allgemeine Vorlage `*`.

Einschraenkung: `GameStory` wiederholt die drei Instanzen der `StoryRuntime`,
weil aiml v2.0.0.16 eine classgroup aus einer anderen Datei nicht als Subgroup
findet ("unknown group").

## Claude-Client

`src/server/ai/`: `ClaudeJob` (Modell, Effort, max_tokens, stabiler Teil,
Kontext, Aufgabe, Spielereingabe, Schema) wird mit `ClaudeClient.request` zu
Request-JSON fuer `POST /v1/messages`:

- `system[0]` ist der stabile Teil mit `cache_control: ephemeral`, danach der
  Kontext ohne Cache, zuletzt die Nachricht mit Aufgabe und Eingabe.
- Die Spielereingabe steht in `<player_input>`, `<` wird zu `&lt;`.
- `output_config.format` ist `json_schema` mit einem Schema aus `data/schemas/`
  (Quest, NpcProfile, DialogTurn, streng, Enums aus der Weltbibel).
  `test_claude_client` prueft, dass die Schemas zu den Models passen.
- Opus bekommt `fallbacks: "default"` und den Beta-Header, Haiku nicht.

`ClaudeClient.evaluate(status, text, attempt)` liefert ein `ClaudeResult`:
`ok` (Text des letzten Textblocks), `repeat` (429, 529, 5xx; Wartezeit 5 s,
verdoppelt je Versuch), `key` (401/403), `rejection` (refusal),
`cut` (max_tokens), `error` (sonst, auch Status 0 = keine Verbindung).
Der Schluessel erscheint in keiner Meldung.

`AiLine` (`ai_fetch.aiml`) schickt den Abruf mit `http.fetch_start`
(aiml ab v2.0.0.17, PR 160; spec/32_2 F32-2-67…73): im Browser und in der APK als
`fetch().then()` ohne Asyncify, nativ in einem Thread der Runtime.  Der Takt
fragt `ready()`, `collect()` wertet aus; ein `retry-after` der API ersetzt
die eigene Wartezeit.  Hoechstens ein Abruf je Leitung.  `test_ai_fetch` laeuft
gegen einen lokalen Mock-Server, der 300 ms wartet, und prueft, dass der Takt
weiterlaeuft.  (Bis dahin lief der Abruf ueber `spawn`, das im WASM-Build
nie anlief; der AiService schaltet in so einem Fall nach 1,5 s auf Templates.)

## AiService

`src/server/ai/ai_service.aiml`, Instanz `claude` in der Server-Classgroup `ServerCore`.
Der Client spricht ihn ueber die GameApi an (`ai_submit`, `ai_poll`; `AiClient`, Instanz
`ai_client` in `GameStory`, gleiche Methodennamen).  Das Spiel
gibt einen `AiJob` (Art, Cache-Schluessel, Kontext, Aufgabe,
Spielereingabe, bei `dialog_turn` das Profil) und holt ein `AiResult` mit
`source` "cache", "ki" oder "vorlage".  Bei "vorlage" nimmt es die Vorlage.

- Arten, Modelle, Effort, max_tokens und Schemas: `ai:` in der Weltbibel;
  die Regeln fuer den stabilen Prompt-Teil: `data/world/ai_rules.txt`.
- Cache des Servers: Sammlung `ai_cache`, Schluessel `<kind>_<key>` (auf dem
  Geraet `tu_ai_<kind>_<key>`); ein Eintrag zaehlt nur, wenn er
  heute noch durch den Validator kommt.
- Ohne Schluessel oder ausgeschaltet: sofort Vorlage.
- 429, 529, 5xx: bis zu `repetitions` Mal nach der Wartezeit.
- Ungueltige Antwort: eine Reparaturrunde mit der Fehlerliste, dann Vorlage.
- Ablehnung, Abschneiden, falscher Schluessel, Zeitlimit (20 s): Vorlage.
  Ein nach dem Zeitlimit noch laufender Abruf wird verworfen.

`test_ai_service` spielt alle Faelle ueber AiClient, ServerLink und AiService gegen
einen lokalen Mock-Server durch.
## KI im Conversation

Mit Claude-Schluessel und eingeschalteter KI schreibt Claude die Zuege eines
Gespraechs (`dialog_turn`, Haiku 5.5).  Das Profil und die anbietbaren Quests
kommen aus der Vorlage der Rolle; der Kontext enthaelt die Fakten der Zone
und den bisherigen Verlauf, die gewaehlte Antwort steht als Spielereingabe in
`<player_input>`.  Waehrend Claude schreibt, zeigt die DialogBox "...".
Faellt Claude aus, beginnt das Conversation nach Vorlage oder endet mitten drin
neutral.  Der Dank nach einer erledigten Quest kommt immer aus der Vorlage;
Geschenke verteilt nur die Vorlage.  Cache: `tu_ai_dialog_turn_<npc>_<path>`.

Schluessel: Feld "CLAUDE-KEY" in der Charaktererstellung und im Menue
waehrend des Spiels (Knopf "Menü" in der Leiste oder Esc; OK speichert,
leer + OK entfernt, ON/OFF schaltet).  Dort steht auch der PixelLab-Key.  Er liegt
nur in `localStorage` (`claude_key`, Schalter `claude_off`), wird nie
angezeigt und geht nur an api.anthropic.com.  Test: `test_ai_conversation`.

## Anzeige: Dialogfenster, Questlog, Dinge im Raum

- **Dialogfenster** (`DialogBox`): Der Text wird auf die Fensterbreite umgebrochen
  (`engine.text_width`, Szenenschrift pixelify 16) und seitenweise gezeigt, vier Zeilen
  je Seite.  Tippen zeigt erst die ganze Seite, dann die naechste; `^` blaettert zurueck,
  `v` zeigt, dass noch etwas kommt.  Antworten erscheinen erst auf der letzten Seite, zu
  lange werden mit "..." gekuerzt.  Claude soll kurz antworten (Antwort hoechstens sechs
  Woerter, Text hoechstens drei Saetze).
- **Questbuch** (`QuestLog`, HUD-Knopf "Quests", Taste J): eine Quest pro Seite (Nikolai,
  17.12.2026).  Links das Verzeichnis (`PageIndex`, acht Zeilen, "!" aktiv, "+" erledigt,
  die offene Quest in Gold; aktive vor erledigten), darunter "<" und ">" zum Blaettern.
  Rechts die Seite in einer scrollbaren `textbox`: Titel, Auftraggeber und Stand, Anlass,
  die erledigten Schritte ("+ Step 1: ..."), der naechste Schritt (mit Zaehler) mit
  "Where: ...", wie viele Schritte danach noch kommen, und die Belohnung.
- **Dinge im Raum** (`DialogThing` am Ende von `DialogTurn`): Erwaehnt ein Zug etwas, das
  sichtbar im Raum stehen soll ("ein Fass hinter der Theke"), steht es unter `things`
  (art aus `story.thing_kinds`, `near` = Objektart daneben oder leer, kurze Beschreibung,
  hoechstens `story.limits.thing_max`).  Der StoryValidator prueft das wie den Rest des
  Zugs.  Das Spiel stellt es als `MapObject` mit der id `thing_<npc>_<kind>` auf die
  aktuelle Karte: erst ueber das Objekt `near` ("dahinter"), dann left/right, dann davor,
  sonst neben den Helden; gibt es die id schon, passiert nichts (ein Cache-Treffer stellt
  nichts doppelt).  Die Karte im Fragment aendert sich mit und wird mit der Zone
  gespeichert; das HUD meldet die Beschreibung.  Was schon im Raum steht, geht als
  "Im Raum stehen: ..." in den Kontext.

## Quests von Claude (Dezember 2026)

Mit Schluessel und eingeschalteter KI erfindet Claude die Quest selbst, bevor
der NPC zu sprechen beginnt (`Conversation.ai_quest_requests`, Art
`quest_generate`, Opus, Effort low):

- **Wann:** wenn der NPC keine aktive Quest beim Spieler hat.  id und
  Cache-Schluessel sind `ai_<npc_id>_<erledigte Quests dieses NPC>`: bis eine
  erledigt ist, bietet er dieselbe Quest an (auch nach Ablehnen), danach eine
  neue.
- **Was Claude waehlen darf:** zwei bis drei Schritte aus `defeat` (Gegnerart
  aus `enemy_kinds`), `gather` (aus `gather_kinds`), `examine` (aus
  `thing_kinds`), `talk_with`/`go_to` (ids aus den Fakten), `bring`
  (Item); der letzte Schritt fuehrt zum Auftraggeber zurueck.  `needs`
  bleibt vorerst leer (Platzieren neuer NPCs/Places ist Schritt 5).
- **Pruefung:** Der AiService prueft die Antwort mit `quest_check` (Reparatur-
  runde bei Fehlern).  Danach setzt das Spiel quest_id, Auftraggeber und
  Herkunft selbst und prueft noch einmal.  Erst dann ist sie die einzige
  Quest, die der NPC im folgenden Dialog anbieten darf.  Faellt etwas aus,
  bleiben die Templates.

## Quest-Teile in der Welt (QuestWorld)

Was eine angenommene Quest braucht, erscheint draussen in der Zone
(`src/client/world/quest_world.aiml`; beim Laden eines Stands fuer alle aktiven
Quests, idempotent):

| Schritt | in der Welt |
| --- | --- |
| `defeat` | die Enemy (hoechstens drei je Schritt), durch den EnemyValidator |
| `examine` | ein Ding dieser Art draussen, wenn es in der Zone (auch drinnen) keines gibt |
| `gather` | so viele Sammeldinge draussen, wie fuer `count` fehlen (hoechstens acht) |

Wer neben einem Ding steht, das ein aktueller Schritt verlangt, sammelt es
(es verschwindet von der Karte) oder untersucht es (je Ding einmal); das
Ereignis geht ans QuestBook.  Sammeldinge haben Platzhalter-Grafiken (Pilz,
Kraut, Beeren).

## Wegweiser: Quest-Pfeil, "Where" im Questbuch, Portalschilder (16.12.2026)

Nikolai: "einen offenen Quest findet man nie wieder", "welches Portal zu
welchem fuehrt, ist unklar".

- `QuestCompass` (`src/client/story/quest_compass.aiml`, ohne GL) bestimmt fuer
  den aktuellen Schritt der ersten aktiven Quest die Zielzone: `talk_with` die
  Zone des NPC, `bring` die des Auftraggebers, `go_to` die Zone des Ortes oder
  Objekts, sonst die aktuelle Zone (QuestWorld stellt Gegner und Dinge dorthin).
  `first_hop` sucht per Breitensuche ueber bekannte Ausgaenge und benutzte
  Portale den ersten Schritt ("north" ... oder "portal" mit `via` = object_id).
- Questbuch: unter jedem Schritt "Where: ..." (`QuestLog.locate`), z. B.
  "Grey Hollow, leave to the north", "..., through the portal",
  "here in Mistford (follow the arrow)", "not on your map yet".
- `WayMarks` (`src/client/world/way_marks.aiml`): goldener Pfeil (acht
  Richtungen) am Helden zum Ziel: NPC auf der Karte, sonst Tuer seines Hauses;
  Ort, naechster passender Gegner oder naechstes Ding; in einer anderen Zone
  der Ausgang oder das Portal des ersten Schritts; drinnen der Ausgang.  Nah
  am Ziel verschwindet er.
- Ueber jedem Portal und Tor steht "TO <ZONE>" oder "UNKNOWN", solange es nie
  benutzt wurde.
- Test: `test/unit/test_quest_compass.aiml`.

## Schritte

1. [x] Models, Kataloge, Faktenbasis, StoryValidator (`test/unit/test_story_validator.aiml`)
2. [x] Templates (`data/world/templates.json`), QuestBook, DialogBox an Templates
3. [x] Claude-Client mit Abruf im Thread (`test_claude_client`, `test_ai_fetch`)
4. [x] AiService: Auftragsarten, Reparaturrunde, Cache, Fallback (`test_ai_service`)
5. [ ] Server: `story_get`, `story_submit`, Fakten, Wetter-Takt, Bedarfe platzieren
6. [ ] Weltzustand aus `story_and_quests.md`
