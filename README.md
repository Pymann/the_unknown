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

Jeder Spieler hinterlegt nach der Account-Anlage seinen eigenen API-Schluessel.
Der Schluessel bleibt im Browser; der WASM-Client ruft Claude direkt auf und
schickt das erzeugte Fragment an den Server.  Der Server prueft es, speichert
das erste gueltige und verteilt es an alle.  Diagramm:
[doc/charts/arch/architektur.md](doc/charts/arch/architektur.md).

## Ordner

| Ordner | Inhalt |
| --- | --- |
| `src/` | AIML-Quellen; `main.aiml` ist der (noch leere) Einstieg |
| `src/shared/` | Models, die Client und Server teilen |
| `src/server/`, `src/static/` | Spielserver und Static-Host |
| `src/client/` | Client: Retro-UI (`ui/`), Demo-Daten, Einstieg |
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
| Weltdienst | `src/server/world_service.aiml` | laedt Weltbibel und Startort, bindet neue Zonen an (erstes gueltiges gewinnt) |
| GameServer | `src/server/game_server.aiml` | RPCs `join`, `zone_get`, `fragment_submit`; Integrationstest mit zwei Clients |
| RPC-Models | `src/shared/net/` | Anfragen und Antworten |
| API-Antworten | `src/generated/` | aus den offiziellen Schemas von PixelLab und Claude erzeugt (`aiml build gen-hooks -c exodus-schemas.json`, [doc/spec/api_schemas.md](doc/spec/api_schemas.md)) |
| Server | `src/server/server_main.aiml` | lauscht auf ws://0.0.0.0:8765 |
| Static-Host | `src/static/static_main.aiml` | HTTP auf 8080 fuer den Client |
| Weltbibel | `data/world/world_bible.yaml` | Ton, Rassen, Kataloge (Platzhalter) |
| Startort | `data/world/start_town.json` | Nebelfurt, handgeschrieben |
| Einstieg | `src/main.aiml` | leer |
| Client-UI | `src/client/` | Retro-UI mit Demo-Daten, alle Bildschirme getestet ([doc/spec/ui_style.md](doc/spec/ui_style.md)) |
| Client-Welt | – | Schritt 6 |
| KI-Anbindung | – | Schritt 2 bis 5 |

Der Plan steht in [doc/spec/plan_vertical_slice.md](doc/spec/plan_vertical_slice.md), die
Machbarkeitsanalyse in [doc/spec/feasibility.md](doc/spec/feasibility.md).

## Starten

```bash
. ~/aiml-venv/env              # aiml auf PATH (aiml venv, spec/68)
./run_tests.sh                 # Unit-Tests + Server-Rauchtest, ohne Netz
aiml src/server/server_main.aiml   # Server per JIT
aiml --asset-roots=assets src/client/client_main.aiml   # Client-UI (Demo), TU_PORTRAIT=1 fuer Hochformat
```

Bauen: `exodus build` (Root-`exodus.json`, baut `src/main.aiml`); Server, Static-Host und Client mit `-c exodus-server.json`, `-c exodus-static.json` bzw. `-c exodus-client.json`.

API-Schluessel gehoeren dem Spieler und bleiben in seinem Browser.  Der Server
speichert keine Schluessel, und ins Repo kommt nie einer.
