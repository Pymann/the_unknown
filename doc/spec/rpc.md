# GameApi: Schnittstelle zwischen Client und Server (Stand 15.12.2026)

Client und Server stehen im selben Code, aber getrennt: der Server ist die
Classgroup `ServerCore` (`src/server/server_core.aiml`), der Client spricht
ihn nur ueber den Vertrag `GameApi` (`src/shared/api/game_api.aiml`) an.
Jede Methode nimmt **ein** Anfrage-Model und gibt **ein** Antwort-Model
zurueck; beide sind reine Daten (`src/shared/api/`).

| Seite | Klasse | Datei |
| --- | --- | --- |
| Vertrag | `interface GameApi` | `src/shared/api/game_api.aiml` |
| Server | `GameApiServer` (Instanz `api` der `ServerCore`) | `src/server/api/game_api_server.aiml` |
| Client-Stub | `ServerLink` (Instanz `link` der `GameStory`) | `src/client/net/server_link.aiml` |
| mirror-Transport | `GameServer` | `src/server/game_server.aiml` |

Beide Seiten erklaeren `implements: [GameApi]`; der Compiler prueft sie gegen
den Vertrag.  `test_game_api` laesst denselben Ablauf gegen beide laufen.

## Heute: Stub im selben Prozess

Der `ServerLink` haelt eine eigene `ServerCore` und tut so, als laege eine
Leitung dazwischen: jede Anfrage wird mit `sys.serialize` zu JSON und auf der
Server-Seite mit `sys.deserialize` neu gelesen, jede Antwort ebenso.  Kein
Zeiger und kein gemeinsamer Zustand kreuzen die Grenze.  Nur diese eine Datei
importiert Server-Code.

Ausserhalb der GameApi hat der Link zwei Methoden, die ein RPC-Link anders
fuellt:

- `pump(now_ms)`: die Zeit des Servers weiterschieben (laufende Abrufe an
  Claude und PixelLab).  Heute je Bild aus `GameUi`; spaeter pumpt der Link
  das Netz, und der Server hat seinen eigenen Takt.
- `close()`: beim Beenden laufende Abrufe freigeben.

## Spaeter: RPC

Ein RPC-Link ersetzt den `ServerLink`: Methodenname = RPC-Name, Anfrage und
Antwort = dieselben Models, Transport mirror (`send_and_await`, Antwort per
`reply_rpc(..., "set_result", ...)`).  Der `GameServer` reicht jeden RPC an
`ServerCore.api` weiter; heute tut er das fuer `join`, `zone_get` und
`fragment_submit` (Integrationstest `test_join_zone_sync`).  Zustand pro
Verbindung haengt an `peer_id`.  Offen fuer diesen Schritt: Sitzungen (heute
gibt es je Server eine KI- und eine PixelLab-Leitung, im Client reicht das),
Login (bewusst noch nicht) und welche Charaktere ein Client sehen darf.

## Methoden

| Methode | Anfrage | Antwort | Regeln |
| --- | --- | --- | --- |
| `join` | `JoinReq {name, race}` | `JoinResp {success, notice, character, zone_json}` | Name 2 bis 24 Zeichen, Rasse aus `world_bible.yaml`; Start immer in `start_town` |
| `zone_get` | `ZoneReq {zone_id}` | `ZoneResp {success, notice, zone_json}` | `zone_json` ist ein `WorldFragment` als JSON |
| `fragment_submit` | `FragmentReq {from_zone_id, direction, fragment}` | `FragmentResp {success, zone_id, error}` | siehe unten; ueber mirror nur nach `join` |
| `character_list` | `CharacterRef {}` | `CharacterListResp {character_ids, states}` | alle Charaktere, aeltester zuerst, mit Stand (Auswahl) |
| `character_new` | `CharacterRef {}` | `CharacterListResp {character_ids: [neue id]}` | id ist frei, aber noch nicht in der Liste |
| `character_load` | `CharacterRef {character_id}` | `CharacterListResp {states: [stand], found}` | leerer Name = kein Stand |
| `character_save` | `CharacterSaveReq {character_id, state, enlist}` | `CheckResp {error}` | id 1 bis 40 Zeichen, Name hoechstens 24; `enlist` nimmt in die Liste auf; `state.facts` wird nie gespeichert (alter Stand: Umzug nach `character_facts`) |
| `character_erase` | `CharacterRef {character_id}` | `CheckResp` | Stand, Zonen, Quests, Chronik weg, aus der Liste |
| `zones_load` | `CharacterRef` | `ProgressResp {fragments}` | Zonen, die der Charakter kennt |
| `zones_save` | `ProgressSaveReq {character_id, fragments}` | `ProgressResp {success, error}` | jede Zone durch den Welt-Validator; eine ungueltige: nichts geschrieben |
| `quests_load` | `CharacterRef` | `ProgressResp {book}` | `QuestBookProgress` |
| `quests_save` | `ProgressSaveReq {character_id, book}` | `ProgressResp` | `quests` und `states` gleich lang |
| `quest_check` | `QuestCheckReq {quest, facts, character_id}` | `CheckResp {error}` | StoryValidator gegen den Faktenstand; vor jeder Annahme einer Quest; bei Erfolg werden neue Claims Fakten des Charakters |
| `skill_check` | `SkillCheckReq {skill, context}` | `CheckResp {error}` | SkillValidator; mit `context.tier > 0` auch die Passung zur Anfrage (doc/spec/skills.md); bevor ein Charakter einen Skill behaelt |
| `tileset_get` | `TilesetReq {terrain}` | `TilesetResp {state, sentence}` | state 2 = gespeichert, 0 = keiner |
| `tileset_order` | `TilesetReq {terrain, layer, reference, api_key}` | `TilesetResp` | schon da: 2; sonst malt PixelLab (1) oder Fehler (3, `notice`) |
| `tileset_poll` | `TilesetReq {}` | `TilesetResp` | 1 malt noch; 2 fertig (Satz liegt schon im Speicher); 3 Fehler |
| `ai_submit` | `AiSubmitReq {api_key, job, facts, character_id}` | `AiStatusResp {accepted, state, result}` | eine Leitung; ohne Schluessel Cache oder Vorlage; `character_id` = wessen Chronik erinnert wird (doc/spec/ai_workflow.md) |
| `ai_poll` | `AiPollReq {take}` | `AiStatusResp` | state 3 = fertig; `take` holt ab und gibt die Leitung frei |
| `chronicle_note` | `ChronicleNoteReq {character_id, entry}` | `CheckResp {error}` | ein Erlebnis fuer die Chronik; Art aus `ChronicleRules`, Text 1 bis 160 Zeichen, hoechstens 8 Subjekte (doc/spec/ai_workflow.md §4) |
| `chronicle_load` | `CharacterRef` | `ChronicleResp {book}` | die Chronik des Charakters (leer, wenn keine) |
| `facts_load` | `CharacterRef` | `FactList {facts}` | Faktenstand des Charakters auf dem Server |
| `facts_save` | `FactSaveReq {character_id, facts}` | `CheckResp {error}` | ersetzt den Faktenstand; Arten aus der Weltbibel, Laengen, kein (Art, Subjekt) doppelt |

## Schluessel der Spieler

Claude- und PixelLab-Schluessel liegen nur im Client (`storage.*`, im Browser
localStorage).  Sie gehen mit genau dem Auftrag an den Server, der sie braucht
(`ai_submit.api_key`, `tileset_order.api_key`).  Der Server reicht sie an die
API weiter, speichert und loggt sie nie und vergisst sie, sobald das Ergebnis
abgeholt ist (CLAUDE.md).  Ueber eine echte Leitung nur mit TLS.

## Faktenstand

Der StoryValidator prueft Quests und KI-Antworten gegen die Fakten des
Charakters.  `quest_check` schickt den Stand des Clients mit.  Bei
`ai_submit` mit `character_id` speichert der Server einen gueltigen Stand
in `character_facts` und meldet `facts_stored`; danach schickt der Client
Fakten nur, wenn sich ihre Pruefsumme aendert, und der Server nimmt sonst
den gespeicherten.

## fragment_submit

Der Client hat die Zone erzeugt.  Der Server:

1. Ist der Ausgang schon verbunden, gilt die bestehende Zone: `success = 0`,
   `zone_id` = bestehende Zone, `error` leer.  Der Client laedt sie mit `zone_get`.
2. Sonst prueft er: Ausgang existiert, `zone_id` ist neu, die neue Zone hat einen
   Ausgang in Gegenrichtung (north/south, east/west), und der Validator nimmt sie an.
   Fehler kommen als `error`-Liste zurueck; der Client gibt sie dem Modell als
   Tool-Ergebnis zur Reparatur.
3. Bei Erfolg traegt er beide Richtungen ein und speichert beide Zonen
   (`world_zones`).  Erstes gueltiges Fragment gewinnt.
