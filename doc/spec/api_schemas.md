# API-Antworten aus den offiziellen Schemas

Stand: 2026-12-14.  Die Models fuer die Antworten von PixelLab und Claude sind
nicht handgeschrieben: der Schema-Generator von aiml (spec/77, `schemed_model`)
erzeugt sie aus den offiziellen Schemas.  Was die APIs schicken, wird so genau
in der Form gelesen, die der Anbieter beschreibt; Aenderungen an einer API
laufen ueber ein neues Schema, nicht ueber Handarbeit am Parser.

## Quellen

| Datei | Quelle | Wurzeltypen |
|---|---|---|
| `data/api_schemas/pixellab_openapi.json` | `https://api.pixellab.ai/v2/openapi.json` (unveraendert) | `CreateTilesetBackgroundResponse` (POST /create-tileset, 202), `CreateTilesetResponse` (GET /tilesets/{id}, 200) |
| `data/api_schemas/anthropic_messages.json` | offizielles Python-SDK `anthropic` 2.20.0, JSON Schema der pydantic-Typen (siehe unten) | `BetaMessage` (POST /v1/messages, 200), `BetaErrorResponse` (Fehler) |

Anthropic veroeffentlicht kein frei abrufbares OpenAPI-Dokument mehr.  Die
SDKs werden aus dem internen OpenAPI-Dokument generiert; ihre Typen sind die
offizielle maschinenlesbare Beschreibung.  Exportiert mit (in einem venv mit
`pip install anthropic`):

```python
import json, anthropic
from pydantic.json_schema import models_json_schema
from anthropic.types.beta import BetaMessage
from anthropic.types.beta_error_response import BetaErrorResponse
_, top = models_json_schema([(BetaMessage, "serialization"), (BetaErrorResponse, "serialization")],
                            ref_template="#/$defs/{model}")
doc = {"title": "Anthropic Messages API (beta) responses",
       "description": f"... SDK {anthropic.__version__} ...", "$defs": top["$defs"]}
json.dump(doc, open("data/api_schemas/anthropic_messages.json", "w"), indent=1, ensure_ascii=False)
```

Beta-Typen, weil der Client den Beta-Header fuer Server-Fallbacks schickt
(`fallback`-Bloecke, `usage.fallback_credit`).

## Erzeugen

```bash
aiml build gen-hooks -c exodus-schemas.json   # schreibt src/generated/
```

`exodus-schemas.json` nennt die Schemas (`schemed_model`) und schreibt nach
`src/generated/` (`schemed_model_out_dir`).  Die erzeugten Dateien liegen im
Repo, damit JIT-Laeufe, Tests und die Web-/Android-Builds sie ohne
Generator-Lauf importieren.  `./run_tests.sh` erzeugt sie in ein
Temp-Verzeichnis neu und bricht ab, wenn sie nicht mehr zum Schema passen.

Braucht aiml ab v2.0.0.22 (Generator mit `pointer`, `stem` und
`"union": "merge"`, aiml PR #166); der Compiler findet den mitgelieferten
Generator selbst.  `AIML_SCHEMAGEN` setzt nur, wer einen anderen Generator
testen will.

## Abbildung

- Ein Typ je Datei unter `src/generated/<stem>/`, das Barrel
  `src/generated/<stem>.aiml` importiert alle.  Importiert wird nur ueber
  `src/server/ai/claude_answer.aiml` bzw. `src/server/pixellab/pixellab_answer.aiml`.
- Kurze Schluessel bekommen einen Feldnamen und einen `alias`: `id` ->
  `id_key`, PixelLab-Ecken `NW`/`NE`/`SW`/`SE` -> `nw_key` ... `se_key`.
- Optionale Felder (`anyOf: [X, null]`) sind einfach `X`; `null` laesst den
  Default stehen.
- Claudes `content`-Bloecke sind ein `oneOf` mit `"type"` als
  Unterscheidung.  Mit `"union": "merge"` werden alle Blockarten ein flaches
  Model `BetaMessageContentItem`; `type` sagt, welche es ist.  Schluessel, die
  je Blockart einen anderen Typ haben (`content`, `caller`), und freie Werte
  (`input`) sind als Kommentar vermerkt und werden beim Lesen uebersprungen.
- `generation_parameters` (PixelLab) ist frei geformt und wird uebersprungen.

## Nicht generiert

Die Anfragen (`ClaudeRequest`, PixelLab-JSON in `PixelLabGateway.request`) und
die Spiel-Schemas in `data/schemas/` (das, was Claude als Spieldaten liefert)
bleiben, wie sie sind.
