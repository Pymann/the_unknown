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

## Spielbar (19.12.2026)

Nikolai: "Gleich spielbar machen" (Sammeln in den Beutel, Werkbank-Fenster,
die drei Probe-Rezepte).

- **Sammeln** (`GatherWorld`, src/client/world/gather_world.aiml): betritt
  der Held in einer Sitzung zum ersten Mal eine Zone mit freiem Gras und liegt
  dort nichts Wildes, wachsen bis zu drei Sammeldinge aus den Materialien der
  Weltbibel (Objekt-Id `g_<zone>_<art>_<n>`, gespeichert mit der Zone).
  Neben einem davon verschwindet es, und ein Material liegt im Beutel.
  Quest-Sammeldinge (`q_...`) zaehlen weiter fuer die Quest und geben
  zusaetzlich das Material.
- **Material im Beutel** (`CraftPlay.material`): Item `mat_<id>`, Symbol
  `essence`, Tags `material` plus die Tags der Definition.  Gleiche
  Materialien und Erzeugnisse stapeln sich (character_system.md, "Beutel").
- **Werkbank** (`WorkbenchWindow`, im Beutel "WORKBENCH"): je Rezept eine
  Zeile "Erzeugnis xN (Skill): Material vorhanden/noetig", MAKE ist golden
  umrandet, wenn der Beutel reicht.  MAKE schickt nur Rezept-Id und Anzahlen
  (`craft_make`); erst wenn der Server zustimmt, gehen die Materialien aus
  dem Beutel und die Erzeugnisse hinein (Item `craft_<id>`, Tags vom Server).
  Passt das Ergebnis nicht in den Beutel, fragt der Client gar nicht erst.
- **Nutzen**: Healing Salve (`craft_salve`) heilt wie ein Heiltrank, wenn
  keiner mehr im Beutel ist.  Forest Tonic und Berry Mash haben noch keine
  Wirkung (Handel, Wirkungen der Tags: offen).

Tests: test/unit/test_craft_play.aiml (Wachsen, Sammeln, Werkbank ueber den
echten ServerLink), test/ui/test_game_ui.aiml (Beutel, WORKBENCH, MAKE).
