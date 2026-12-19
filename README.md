# the_unknown

Ein 2D-MMORPG, dessen Welt, Geschichte und Assets waehrend des Spiels von
KI erzeugt werden.  Wer beitritt, waehlt Name und Rasse und taucht im
gemeinsamen Startort auf.  Eine Klasse gibt es anfangs nicht.  Alles hinter
dem ersten Ausgang ist unbekannt: die Nachbarzone entsteht in dem Moment,
in dem der erste Spieler sie betritt, und gilt danach fuer alle.

Geschrieben in [AIML](https://github.com/Pymann/aiml).  Das Weltmodell ist
aus DataCreatures abgeleitet; Server, Static-Host und Bauplaene folgen
demselben Muster.

## Architektur

Client und Server stehen getrennt im selben Code.  Der Client spricht den
Server nur ueber den Vertrag `GameApi` an; heute laeuft der Server im selben
Prozess (Stub `ServerLink`, jede Anfrage und Antwort als JSON), spaeter per
RPC.  Der Server (Classgroup `ServerCore`) ruft Claude und PixelLab auf,
prueft alles mit den Validatoren und haelt alle Daten.  Die API-Schluessel
des Spielers bleiben im Client und gehen nur mit dem jeweiligen Auftrag an
den Server, der sie nicht speichert.  Diagramm:
[doc/charts/arch/architektur.md](doc/charts/arch/architektur.md).

## Ordner

| Ordner | Inhalt |
| --- | --- |
| `src/` | AIML-Quellen; `main.aiml` ist der (noch leere) Einstieg |
| `src/shared/` | Models, die Client und Server teilen; `api/` ist der Vertrag `GameApi` |
| `src/server/`, `src/static/` | Spielserver (`server_core.aiml`, `api/`, `ai/`, `pixellab/`, `store/`) und Static-Host |
| `src/tools/` | Werkzeuge fuer Entwickler (Asset-Sets aufbereiten) |
| `src/client/` | Client: Retro-UI (`ui/`), Welt, Story, `net/` (ServerLink, AiClient), Demo-Daten, Einstieg |
| `assets/` | Pixelschriften (SIL OFL), Pixel-Symbole |
| `test/ui/` | UI-Tests mit echten Klicks (xvfb), Fotos nach `logs/ui/` |
| `test/unit/`, `test/integration/` | Unit- und Integrationstests; `test/help/` Test-Hilfen |
| `data/world/` | Weltbibel und Startort |
| `doc/spec/` | Plan, Machbarkeit, Spezifikation |
| `doc/issues/{backlog,fixed,postponed}/` | Issues nach Stand |
| `doc/charts/arch/` | Architektur-Diagramme |

Grundsatz: Das Modell erzeugt **Daten in einem festen Regelwerk**
(`WorldFragment`: Zone, Orte, NPCs aus Katalogen der Weltbibel), keinen
ausfuehrbaren Code.  Jedes Fragment laeuft durch den Validator, bevor es
Teil der Welt wird.

## Stand

| Teil | Datei | Stand |
| --- | --- | --- |
| Weltmodell | `src/shared/world/` | Zone, Ausgang, Place, NPC, WorldFragment |
| Character | `src/shared/player/character.aiml` | Name, Rasse, Klasse (leer) |
| Validator | `src/server/world_validator.aiml` | getestet |
| Skills | `src/shared/skill/` | Skill-Model, Katalog (`skills:` in der Weltbibel), SkillValidator, SkillRules (sechs gekoppelte Fokus-Regler, Taten, Einsichten), LoreRules (Essenzen, Buecher, Runen ...), KI-Art `skill_generate` ([doc/spec/skills.md](doc/spec/skills.md)) |
| Raetsel | `src/shared/puzzle/`, `src/client/world/puzzle_world.aiml` | Acht, Kreis, Reihenfolge, Feuerschalen, verborgener Schritt; KI-Art `puzzle_plan`, Pruefung auf Loesbarkeit und faire Hinweise, versiegelte Portale, Quest-Schritt `solve` ([doc/spec/puzzles.md](doc/spec/puzzles.md)) |
| Weltdienst | `src/server/world_service.aiml` | laedt Weltbibel und Startort, bindet neue Zonen an (erstes gueltiges gewinnt) |
| Vertrag Client/Server | `src/shared/api/` | `interface GameApi` und ihre Anfrage-/Antwort-Models ([doc/spec/rpc.md](doc/spec/rpc.md)) |
| Server-Kern | `src/server/server_core.aiml` | Classgroup `ServerCore`: GameApiServer, Welt, Validatoren, Claude, PixelLab, Spielstaende |
| Speicher | `src/server/store/` | DataStore, Repositories, Backends Memory/Geraet/AionDB ([doc/spec/server_storage.md](doc/spec/server_storage.md)) |
| Client-Stub | `src/client/net/` | `ServerLink` (GameApi im selben Prozess, JSON-Rundreise), `AiClient` |
| GameServer | `src/server/game_server.aiml` | mirror vor der ServerCore: `join`, `zone_get`, `fragment_submit`; Integrationstest mit zwei Clients |
| API-Antworten | `src/generated/` | aus den offiziellen Schemas von PixelLab und Claude erzeugt (`aiml build gen-hooks -c exodus-schemas.json`, [doc/spec/api_schemas.md](doc/spec/api_schemas.md)) |
| Server | `src/server/server_main.aiml` | lauscht auf ws://0.0.0.0:8765 |
| Static-Host | `src/static/static_main.aiml` | HTTP auf 8080 fuer den Client |
| Weltbibel | `data/world/world_bible.yaml` | Ton, Rassen, Kataloge (Platzhalter) |
| Startort | `data/world/start_town.json` | Nebelfurt, handgeschrieben |
| Einstieg | `src/main.aiml` | leer |
| Client-UI | `src/client/` | Retro-UI mit Demo-Daten, alle Bildschirme getestet ([doc/spec/ui_style.md](doc/spec/ui_style.md)) |
| Client-Welt | – | Schritt 6 |
| Gilden, Ereignisse | `src/server/guild/`, `src/client/world/world_events.aiml` | Gildenkaempfe, Dorfverteidigung, Beute fuer Sammelquests ([doc/spec/guilds.md](doc/spec/guilds.md)) |
| KI-Anbindung | `src/server/ai/`, `src/server/pixellab/` | Claude und PixelLab auf der Server-Seite |
| Asset-Werkzeug | `src/shared/assetprep/`, `src/tools/asset_prep_main.aiml` | Asset-Sets freistellen, pixelgenau auf 32-px-Kacheln, Palette, Vorschau ([doc/spec/asset_prep.md](doc/spec/asset_prep.md)) |

Der Plan steht in [doc/spec/plan_vertical_slice.md](doc/spec/plan_vertical_slice.md), die
Machbarkeitsanalyse in [doc/spec/feasibility.md](doc/spec/feasibility.md).

## Starten

```bash
. ~/aiml-venv/env              # aiml auf PATH (aiml venv, spec/68)
./run_tests.sh                 # Unit-Tests + Server-Rauchtest, ohne Netz
aiml src/server/server_main.aiml   # Server per JIT
aiml --asset-roots=assets src/client/client_main.aiml   # Client-UI (Demo), TU_PORTRAIT=1 fuer Hochformat
aiml src/tools/asset_prep_main.aiml -- sheet.png --out /tmp/set   # Asset-Set auf Kachelgroesse (doc/spec/asset_prep.md)
```

Bauen: `exodus build` (Root-`exodus.json`, baut `src/main.aiml`); Server, Static-Host und Client mit `-c exodus-server.json`, `-c exodus-static.json` bzw. `-c exodus-client.json`.

APK: `aiml build -c exodus-apk.json` baut den Web-Client und packt ihn per Gradle nach
`out/the_unknown_<versionCode>_<commit>.apk`.  Der Hook `tools/hooks/android_toolchain.aiml` nimmt
vorhandenes JDK 17 und Android-SDK und laedt sonst das Fehlende in den Cache der venv
(`__exodus_cache/android`), `tools/hooks/apk.aiml` baut und prueft Schluessel und versionCode.  Das
Android-SDK wird nur mit `ANDROID_SDK_LICENSE=accept` geladen
([Lizenz](https://developer.android.com/studio/terms)).

API-Schluessel gehoeren dem Spieler und bleiben in seinem Browser.  Der Server
speichert keine Schluessel, und ins Repo kommt nie einer.
