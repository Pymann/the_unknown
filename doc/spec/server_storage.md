# Speicherarchitektur des Servers (Stand 15.12.2026)

Alles, was dauerhaft ist, gehoert dem Server.  Der Client haelt nur die
Schluessel des Spielers und was er gerade anzeigt.

## Schichten

```
GameApiServer                 Spiellogik, prueft jede Anfrage (Validator)
  |
Repositories / Dienste        CharacterRepository, WorldService, AiService, PixelLabGateway
  |                           wissen, welche Sammlung welches Model haelt
DataStore                     ein Zugang, ein Backend (read / write / remove)
  |
KvBackend (Interface)         Sammlung + Schluessel -> Text (Model als JSON)
  ├─ MemoryBackend            Tests, kurzlebige Server
  ├─ DeviceBackend            Server im Client: storage.* (localStorage), altes Layout
  └─ AionBackend              eigenstaendiger Server: AionDB, je Sammlung eine persistente Kv
```

Dateien: `src/server/store/` (Backends, DataStore, CharacterRepository),
`src/server/world_service.aiml`, `src/server/ai/ai_service.aiml`,
`src/server/ai/chronicle_keeper.aiml`, `src/server/ai/token_ledger.aiml`,
`src/server/pixellab/pixellab_gateway.aiml`.  Verdrahtet werden sie in der
Classgroup `ServerCore` (`src/server/server_core.aiml`): jedes Repository
sieht `data`, keins sieht das Backend.

Den Backend waehlt der Gastgeber: `ServerCore` startet mit `use_memory`; der
`ServerLink` im Client schaltet auf `use_device`, der `GameServer` mit
`persistent` auf ein `AionBackend` (Speicherort `AIONDB_PATH`, sonst
`db.set_path`, sonst `./aiondb/`, aiml spec/31 §6.4).  Nur der Server-Einstieg
importiert `aion_backend.aiml`; im Client (auch WASM) gibt es kein AionDB.

## Sammlungen

| Sammlung | Schluessel | Wert (Model) | Besitzer | Geraete-Schluessel (DeviceBackend) |
| --- | --- | --- | --- | --- |
| `characters` | character_id | `SaveState` | CharacterRepository | `<id>save_state` |
| `character_zones` | character_id | `ZoneProgress` | CharacterRepository | `<id>zones` |
| `quest_books` | character_id | `QuestBookProgress` | CharacterRepository | `<id>quests` |
| `character_index` | `slots` | `SlotListOf` | CharacterRepository | `tu_slots` |
| `world_zones` | zone_id, `_index` | `WorldFragment`, `IdList` | WorldService | `tu_world_zones_<id>` |
| `tilesets` | terrain | `TileSentence` | PixelLabGateway | `tu_sentence_<terrain>` |
| `ai_cache` | `<kind>_<cache_key>`, mit Gedaechtnis `<kind>_<cache_key>_<crc32>` | JSON der Art (z. B. `DialogTurn`) | AiService | `tu_ai_<kind>_<key>` |
| `chronicles` | character_id | `ChronicleBook` | ChronicleKeeper | `tu_chronicles_<id>` |
| `character_facts` | character_id | `FactList` | CharacterRepository (geschrieben bei `ai_submit`, `quest_check`, abgeholten KI-Ergebnissen) | `tu_character_facts_<id>` |
| `ai_usage` | kind | `UsageTally` (Tokens je Art) | TokenLedger (AiService) | `tu_ai_usage_<kind>` |

Die Geraete-Schluessel sind genau die, die der Client vor der Trennung selbst
geschrieben hat: alte Spielstaende bleiben ohne Umzug lesbar
(`test_server_storage`).  Eine character_id ist deshalb heute der alte
Praefix (`tu_`, `tu_s2_` ...).

## Regeln

- Werte sind Models als JSON.  Neue Felder nur am Ende anhaengen
  (CLAUDE.md), damit gespeicherte Staende lesbar bleiben.
- `""` heisst "nicht vorhanden"; ein leerer Name im `SaveState` heisst "kein Stand".
- Was ein Client schickt, prueft der Server vor dem Schreiben: Zonen mit dem
  Welt-Validator (`zones_save`, `fragment_submit`), Quests mit dem
  StoryValidator (`quest_check`), KI-Antworten im AiService.
- Keine Schluessel der Spieler im Speicher, in keiner Sammlung.
- Je AionDB-Store genau eine Oeffnungsstelle (`AionBackend.open`, spec/31 §6.10).

## Offen

- Fakten des Charakters: liegen jetzt auch in `character_facts` (bei
  `ai_submit` geprueft und gespeichert, Claims fortgeschrieben).  Der Client
  haelt seine Kopie im `SaveState` noch (doc/spec/ai_workflow.md, Stufe 2c).
- Konten und Login: bewusst noch nicht.  Dann bekommt `characters` einen
  Besitzer, und `character_index` gilt je Konto.
- Geteilte Welt im Client: die Zonen eines Charakters (`character_zones`)
  und die Welt des Servers (`world_zones`) wachsen noch getrennt; der
  Zonen-Sync ueber `fragment_submit` fuehrt sie zusammen.
