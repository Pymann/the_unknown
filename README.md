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

```
Browser-Client (WASM, 2D-Prefabs)      kein KI-Schluessel, keine Spielregeln
        |  WebSocket (mirror: Delta-Sync + RPCs)
        v
Spielserver (AIML, autoritativ)
  WeltDienst ........ Welt im Speicher, nimmt gepruefte Fragmente an
  WeltValidator ..... prueft jedes Fragment gegen die Weltbibel
  (Schritt 3-5) LLM-Client, Tool-Registry, Generierungs-Warteschlange
        |                         |
        v HTTPS                   v
  Claude API / OpenAI API       AionDB (Zonen, Kanon, Generierungs-Log)
```

Grundsatz: Das Modell erzeugt **Daten in einem festen Regelwerk**
(`WeltFragment`: Zone, Orte, NPCs aus Katalogen der Weltbibel), keinen
ausfuehrbaren Code.  Jedes Fragment laeuft durch den Validator, bevor es
Teil der Welt wird.

## Stand

| Teil | Datei | Stand |
| --- | --- | --- |
| Weltmodell | `sources/shared/welt/` | Zone, Ausgang, Ort, NPC, WeltFragment |
| Charakter | `sources/shared/spieler/charakter.aiml` | Name, Rasse, Klasse (leer) |
| Validator | `sources/server/welt_validator.aiml` | getestet |
| Weltdienst | `sources/server/welt_dienst.aiml` | laedt Weltbibel und Startort |
| Server | `sources/server/server_main.aiml` | lauscht auf ws://0.0.0.0:8765 |
| Static-Host | `sources/static/static_main.aiml` | HTTP auf 8080 fuer den Client |
| Weltbibel | `data/welt/weltbibel.yaml` | Ton, Rassen, Kataloge (Platzhalter) |
| Startort | `data/welt/startort.json` | Nebelfurt, handgeschrieben |
| Client | – | Schritt 6 |
| KI-Anbindung | – | Schritt 2 bis 5 |

Der Plan steht in [doc/plan_durchstich.md](doc/plan_durchstich.md), die
Machbarkeitsanalyse in [doc/machbarkeit.md](doc/machbarkeit.md).

## Starten

```bash
. ~/aiml-venv/env              # aiml auf PATH (aiml venv, spec/68)
./run_tests.sh                 # Unit-Tests + Server-Rauchtest, ohne Netz
aiml sources/server/server_main.aiml   # Server per JIT
```

Bauen als Binary: `exodus build -c exodus-server.json` (analog `exodus-static.json`).

KI-Schluessel (`ANTHROPIC_API_KEY`, `OPENAI_API_KEY`) gehoeren nur in die
Umgebung des Servers, nie in den Client und nie ins Repo.
