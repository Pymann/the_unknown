# Craft/harvest/mechanical skill training

A training book stores arbitrarily many learned craft, harvesting and mechanical skills (no combat-skill slot cap). Exactly one existing craft or harvesting skill may be selected for passive online training, or none. Mechanical skills gain confirmed application/teaching XP, but do not consume or use that passive slot in this increment.
The trusted game host defines strictly increasing cumulative XP thresholds for quality ranks, and integer XP rates for application, teaching and online seconds. No rates or ultimate thresholds are invented. The character's current rank is derived from its XP and the provided policy for that skill.
A TrainingSession is transient and character-local. On login, begin(now) resets its time cursor; no offline time is credited. tick(now) credits only the currently selected eligible skill for elapsed online seconds; caller supplies a trusted monotonic clock. To bound accidental catch-up, a single tick processes at most 60 seconds; skipped time is discarded. Switching selects at the current cursor after settling the old skill up to the supplied time. On logout, ending the session stops accrual. Selection can persist while the session cannot. A clock rollback does not award XP.
The host supplies verified application/teaching events (one call for one completed event). No client RPC accepts XP itself. The rules are deterministic; persistence, session creation, gameplay action hooks and configurable actual progression rates still have to be integrated into the embedded server.

## Im Spiel

Angeschlossen sind bisher die mechanischen Trainings mit fester Id, `swimming` und `climbing` (Handwerk und Ernte folgen mit dem Crafting). Server: `TrainingService` hinter `TrainingApi` (`src/shared/api/training_api.aiml`); Client: `SkillTrainingPlay`.

- **Zahlen**: `data/world/world_bible.yaml`, Abschnitt `training`. Startwerte (von Nikolai bestaetigt, 18.12.2026): 10 EP je Anwendung, 50 je Unterricht, 1 je Online-Sekunde, Raenge 2..5 ab 100 / 500 / 2.000 / 10.000 EP, hoechstens eine Anwendung je 300 ms. `mechanics` ordnet einem Kanal die feste Id zu (`swim` -> `swimming`, `climb` -> `climbing`).
- **Lernen** (`training_learn`): beim Laden und nach jedem neuen Skill schickt der Client seine mechanischen Skills. Der Server beginnt ein Training nur aus einem Skill, den der SkillValidator annimmt und der einen Kanal mit fester Id hat. Ein neues Training hat Rang 1.
- **Anwenden** (`training_use`): betritt der Held eine Wasser- (`~`) oder Fels-Kachel (`#`) und hat er das passende Training, zaehlt das als Anwendung (`WorldScene.entered_ground`). Der Client meldet hoechstens alle 5 s, je Training 1..20. Der Server zaehlt nach seiner eigenen Uhr hoechstens `1 + Zeit / application_gap_ms` (erste Meldung 3, hoechstens 20).
- **Rang**: die Antwort traegt das MovementProfile. Steigt ein Rang, gibt GameUi das Profil sofort an die Welt (`WorldScene.movement_profile_set`); Tore mit hoeherem Mindestrang oeffnen sich ohne neues Laden. Das HUD sagt "Your climbing grows to rank 2.".
- Unterricht und Online-Training haben noch keinen Ausloeser im Spiel.
