# Agentic runtime – implementation status

Working branch: `codex/agentic-world-runtime` ([PR #88](https://github.com/Pymann/the_unknown/pull/88)).
Native compiler: released AIML `v2.0.0.24` (PR 170); the client still hosts its
server behind the existing JSON interface. This is a tested incremental runtime,
not a completed MMORPG or a release-ready Android build.

## Data flow

```mermaid
flowchart TD
    A[Player / existing game client] --> B[Existing JSON server API]
    B --> C[Personal NPC episode / quest service]
    C --> D[Bounded character and shared NPC context]
    D --> E[Claude / Gemini / OpenAI adapters]
    E --> F[Rules and episode validation]
    F --> G[Durable offers and acceptance ledger]
    G --> A
    B --> H[Shared world and public NPC story]
    H --> D
    I[Generation planner] --> J[Validated asset candidate metadata]
    J --> K[Versioned placement catalogue]
    K --> L[Asset layout validator and AIML cache bridge]
    M[Trusted progression commands] --> N[Combat evolution / craft training rules]
    N --> O[Persistent character progression snapshot]
    P[Server idle budget queue] -. Future worker .-> I
    L -. Future rendering integration .-> A
    O -. Future gameplay events .-> A
```

## Verified implementation

| Area | Implemented and locally tested | Remaining integration |
|---|---|---|
| Personal storyline | Scoped NPC context; per-player episode proposals, durable offer and unique acceptance, validated quest handoff to client; text-only path | Long-term retrieval/ranking across larger world, full episode variety and multiplayer load tests |
| Shared storyline | Public NPC facts and reciprocal world connections, bounded context | World age participation rules, NPC death and consequences across all gameplay systems, portals and realms, guild progression |
| Text providers | Existing Claude route plus OpenAI/Gemini codecs and dispatch, provider choice in client model, mock async client/server tests, token accounting | Provider selection UI, real provider smoke tests with authorized credentials; not every per-provider episode variant is end-to-end tested |
| Assets | Versioned footprint, solid/visual mask, draw layer, directed overlap, ports, full layout validation, verified asset manifest and AIML cache bridge | Actual TileMap/renderer and collision integration, publication of layouts with world fragments, PixelLab download/generation worker |
| Movement | Persisted swimming/climbing gates; the active character’s server-derived rank controls the hero collision grid on gated maps, without changing the NPC or legacy grid | Live rank refresh after new training, visual feedback and multiplayer enforcement |
| Combat skills | 25 combat skill limit in new book; stages 0–IV; 3 ultimates; V–VI only when configured; lost V–VI histories on demotion; material and original delivery identity preserved | Connect legacy SkillBook, combat usage, evolution prompts including teacher RAG, VFX creation; define V/VI thresholds |
| Crafting | Composition, tags, quality, recipe and output rules, tag/effect predictor interfaces, mocked model tests | DataCreatures trained-model adapters, inventory transaction, actual recipes and UI |
| Training | Use/teach experience, one online craft/harvest training slot, mechanical skills, no offline XP; persisted per character; trusted revision-checked commands | Bind actual authenticated session clock, connect harvesting, crafting and movement/combat gameplay; configure XP policies |
| Idle generation | Persistent quota reservations, observed free quota, no player credentials | Real server-owned worker and candidate publication; embedded host cannot run once application closes |
| Server storage | Memory/device-backed snapshots and reference validation; existing API preserved | Multi-process concurrency, transactional AionDB deployment, durable world/asset publication across records |
| CI | Native local tests using released AIML; APK workflow updated to that release and includes unit/integration globs | Full APK/WASM and full-repo CI green; investigate failed run with missing job steps/logs |

## Decisions and constraints

- The learned base is stage 0; usage thresholds 100 / 1,000 / 10,000 / 50,000
  unlock I–IV. V/VI thresholds are configuration, not guessed game rules.
- Only confirmed gameplay events can invoke trusted progression commands. The
  revision is a replay/staleness check on the serialized server loop, not an
  atomic multi-process transaction or authorization mechanism.
- Online passive training applies to a selected craft/harvest skill; mechanical
  skills gain XP via application/teaching. The 60-second tick cap prevents long
  missed ticks from awarding arbitrary offline XP.
- Text provider dispatch uses concrete wire codecs: passing an owned interface
  pointer through the asynchronous request line was unstable on AIML v2.0.0.24.
  The existing public provider interface and Claude default remain unchanged.
- No real paid calls were made in tests; mock HTTP responses were used.
- The new progression and placement services are not a substitute for migration
  and integration of the existing game systems. Preserve the old interfaces.
- GitHub Actions reported APK failure without job steps/logs, so the cause is
  not known. No merge was performed.

## Local verification

25/25 available local unit and integration programs passed at commit
`4e6e64a3b1557c6054bb876cf2e504cd7d094eea`.
The additional `test_character_progression_commands` passed and the
`test_agentic_server_core` was re-run successfully after wiring the service
(commit `055ca06cdcce3f13122aaf7e2e82aa9b64d4b693`).
These numbers describe the available local suite (not every test in the full
repository, nor an Android build).

Next priorities: integrate asset placement and gate feedback into the playable maps;
connect authoritative skill/craft events; implement bounded idle and asset
workers; connect actual crafting models; comprehensive compile and CI verification.
