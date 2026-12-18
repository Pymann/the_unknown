# Handwerk im Spiel (18.12.2026)

Nikolai: Crafting und die Queue laufen erst mit Ersatzklassen, die zufällige Dinge erzeugen; die Schnittstelle zwischen Modell und Generator wird dabei festgelegt. Die Regeln des Resolvers stehen in `craft_tag_resolution.md`, die Trainings in `craft_skill_training.md`.

## Modell und Generator

Alles, was später ein trainiertes Modell (DataCreatures) liefert, geht durch eine dieser Schnittstellen. Heute steht dahinter ein Zufalls-Ersatz. Resolver, Dienste und Client ändern sich nicht, wenn das Modell kommt.

| Schnittstelle | Eingabe | Ausgabe | Ersatz heute |
| --- | --- | --- | --- |
| `CraftTagPredictor.predict` (`src/shared/craft/craft_tag_predictor.aiml`) | `CraftTagInput`: Rezept-Id, Erzeugnis-Id, Rang, Qualität, die tatsächlichen Materialien | `CraftTagOutput`: success, Tags (eindeutig, je höchstens 64 Zeichen, höchstens 64) | `RandomCraftTagPredictor`: 1 bis 3 Tags aus `crafting.tags`, aus einer Prüfsumme der Eingabe |
| `CraftEffectPredictor.score` (`craft_effect_predictor.aiml`) | Tags des Gegenstands, Tags des Gegners | `CraftEffectOutput`: success, Wert | `RandomCraftEffectPredictor`: -100 bis 100 aus einer Prüfsumme |
| `IdleCandidateGenerator.generate` (`src/server/generation/idle_candidate_generator.aiml`) | `IdleCandidate` (Art skill/asset), Seed | `IdleGenerationOutput`: success, payload (Skill als JSON oder Bildverweis `obj_<art>`) | `RandomIdleGenerator`: Vorlagen-Skill mit Schule, Art und Stufe aus dem Seed, oder ein vorhandenes PropCatalog-Bild |

Regeln für jedes Modell hinter diesen Schnittstellen:

- Es liefert Daten, nie Code. Der Server prüft alles, bevor er es speichert (Resolver bzw. SkillValidator und PropCatalog).
- Gleiche Eingabe, gleiche Ausgabe (der Ersatz ist reproduzierbar, damit Tests und Server dasselbe sehen).
- Kein Modell (leerer Wortschatz, `success: false`): das Rezept löst nicht auf, der Kandidat wird verworfen. Nichts wird erfunden.
- Kein Spieler-Schlüssel für die Leerlauf-Queue.

Ein Modell wird gebunden, indem `CraftService.resolver.bind` bzw. `IdleWorker.bind` eine andere Implementierung bekommt. Wegen aiml-Befund 10 (`doc/issues/backlog/aiml_interface_findings.md`) geht das eigene Member erst über eine typisierte Variable an die Schnittstelle.

## Daten

`data/world/world_bible.yaml`, Abschnitt `crafting`: Materialien (`herb`, `berry`, `mushroom`), drei Probe-Rezepte (Heilsalbe, Waldtonikum, Beerenmus), die Handwerks-Skills `alchemy` und `cooking` mit ihrem garantierten Tag je Rang 1..5 und der Wortschatz des Ersatzes. Client und Server lesen dasselbe Buch (`CraftBookLoader`).

## Server

`CraftService` hinter `CraftApi` (`craft_book`, `craft_make`):

- Der Client schickt nur Rezept-Id, Material-Ids und Anzahlen. Der Server nimmt seine eigenen Definitionen; das Rezept muss genau passen (CraftResolver).
- Der Handwerks-Skill des Rezepts wird beim ersten Herstellen als Training gelernt (`TrainingKind.craft`, Zahlen wie in `training`). Jedes Herstellen ist eine Anwendung. Der Rang wählt die garantierten Tags.
- Die Materialien führt der Client im Beutel, wie Beute und Gold.

`IdleWorker` (ServerCore-Instanz `idle_worker`) arbeitet die Leerlauf-Queue ab, siehe `idle_generation_budget.md`, "Im Spiel".
