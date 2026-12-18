# NPC public story and personal memory

A NPC's identity, role, race/appearance (where provided by world data) and location come from the canonical WorldService. A distinct public story book stores approved facts about events in that NPC's life, shared by players in the same world. Personal chronicle, character attributes and skill focus remain private per character. No personal quest, text, player name, private fact or API key is copied into the public book automatically.

```mermaid
flowchart LR
  W[WorldService] --> V[Existing NPC check]
  S[Server-approved public event] --> V
  V --> B[(NPC public story book)]
  B --> C[Scoped NPC context]
  P[(Personal character repositories)] --> C
  C --> T[One text-provider request]
```

Initial local-server slice:
- Server-only publishing method; not exposed through GameApi/EpisodeApi. It is called by authoritative gameplay/world systems after an event is confirmed, never directly from provider output or a client claim.
- Event identity is zone + NPC + event ID. The zone/NPC pair must exist in the canonical fragment. Immutable append: identical event replay succeeds, changed content for the same ID conflicts. Reject empty/oversized IDs and text. Store structured event ID and short public summary; no player identifiers in the model. The publishing caller must ensure summaries are public and canonical; content-level fact checking for generated changes comes later.
- Store by length-framed zone/NPC key in the new npc_public_story collection; no existing data migration. Memory/device local single-writer backends only in this slice. Max 128 events per NPC; fail closed at capacity, no implicit deletion. Indexed/transactional backend and archival are future work.
- Read last public events within 800 characters, newest first, no additional model call. The bounded public history is independent of the personal recall budget (including personal budget zero), and included in serialized NPC context for all players. No private memory aggregation.
- Tests: same public marker for two different characters, no cross-NPC leak, invalid NPC and conflicting replay rejected, idempotent append, shared story present in actual text-provider prompt, personal recall isolated.

The current slice does not automatically publish completed private quests as world canon, change NPC roles, kill or resurrect NPCs, or advance worlds without players. Those are authoritative world state transitions requiring their own validation and event producers.
