# Agentic generation runtime — first increment

Extends the existing AI workflow (ai_workflow.md), rather than replacing it.
The ServerCore remains embedded in the client via ServerLink and its JSON
GameApi contract. No database migration or native-only imports in this increment.

## Local generation plan

A plan belongs to one character or server-owned preparation scope. It is an
in-memory, bounded dependency graph, not yet a durable published-world registry.
A job has an explicit kind (episode, NPC story, quest, location, monster,
skill/evolution, puzzle, art, asset metadata, canon). Dependencies must refer to
earlier jobs in the same plan, preventing cycles. An ID is unique within its
plan; a repeated ID is rejected without changing budget. Prices are not used
as game rewards.

Each job specifies upper bounds on text calls (including retries) and art calls.
The root plan limits the sum and size before accepting jobs. Zero-cost local
jobs are allowed. A text key alone permits narrative plans without art; absent
credentials wait, rather than charging another player. Existing static/standard
content remains available without credentials. A text-only plan rejects art
work before reservation. Jobs never contain credentials.

State transitions: queued -> running -> staged -> validated; or rejected.
Only validated prerequisites unlock their dependants; a rejected prerequisite
blocks/rejects the dependant. A staged draft is not public content. The new
runtime deliberately has no public publish operation until typed validators,
scope and atomic persistence are attached. A provider result alone cannot
advance to validated; the caller must explicitly supply the local validation
decision. This initial plan is scoped to one local server and is not an
authentication boundary. No automatic external calls.

## Next increments

1. Bind the plan executor to AiService, its existing CanonBuilder and
   MemoryRecall; keep provider-specific request/response formatting behind
   an interface (Claude, OpenAI, Gemini, other adapters).
2. Add scoped NPC history, individual quest offers and acceptance-only
   uniqueness, then transactional commit/recovery and shared world registry.
3. Add location/monster/puzzle/skill planners; use existing validators and
   typed cascade rules. Keep combat and skill training server-authoritative.
4. Bind art jobs to PixelLab MCP quota, asset metadata curator and AIML
   managed texture cache, only if missing verified assets.
5. Connect evolution, teaching, crafting, harvesting and movement access rules.

AIML release target: v2.0.0.24 (predicted, not yet released when specified).
The Exodus env tag records the intended toolchain; it does not automatically
install/select it. Existing compiler variable remains $AIML.

The new unit tests use no provider keys, GPU or network.

## Provider transport seam

`TextProvider` is the HTTP codec interface (endpoint, header_lines, request, evaluate). `ClaudeTextProvider` wraps the existing ClaudeClient by composition. The original AiLine and ClaudeClient remain unchanged. The new interface is not yet attached to the asynchronous transport: replacing the concrete type in AiLine caused a native crash in the legacy AI workflow regression test, although direct interface dispatch worked. Preserve the old working path until an independently tested executor can use the adapter. ClaudeJob/ClaudeResult are retained as compatibility DTOs for now, including usage counters; other adapters will normalize their outputs to this shape. The current model/key selection and transport remain unchanged. No additional provider is enabled by this increment. A fixture verifies the adapter's interface calls use the same request and normalized response without network.

## Episode planning

`GenerationPlanner.episode` builds a bounded graph based on resolved needs. Canon retrieval is a local prerequisite; NPC story, episode and quest always follow. Additional location, monster, puzzle and skill nodes depend on the episode. A missing asset adds art and metadata nodes, whereas an existing asset requires neither; these flags must ultimately come from the server registry, not LLM output. Quest depends on all needed nodes. The plan fails atomically if the requested graph does not fit the budget. A separate plan instance is returned per request. ServerCore owns the stateless planner; no new RPC or external calls until the executor and server-side needs resolution are connected. In this increment text_calls are reservations, not metered usage. Validated drafts are still not published.

## Asset registry first slice

A client-side ManagedAssetCatalog registers immutable version IDs for file-backed assets through gl.asset_register_path. It keeps metadata (semantic kind, style, tags, pixel dimensions, layer) separate from the opaque lease. It only accepts already curated, locally available versioned files; aliases are not persisted yet. Versions cannot be overwritten by the same catalog; no path supplied by a remote LLM may be registered directly. Metadata lookup by kind and required tags permits reuse before art generation. Acquire/release/evict delegate to the new engine lease API; the catalog does not assume ownership of live prefab pins. The existing map renderer continues using its legacy texture path until the managed cache exposes a NEAREST sampler/filter option; the current native loader uses GL_LINEAR, unlike MapView. Do not mix the caches or silently change pixel-art appearance. Spatial sockets, overlap masks, persistence, the curator and rendering migration remain explicit follow-up steps.

## NPC episode context (structured RAG)

NpcEpisodeContextReader retrieves an NPC from the already published WorldService zone, the selected local character's race, attributes and six skill-focus values from CharacterRepository, and scoped facts plus ChronicleKeeper history via the existing MemoryRecall ranking. It never uses another character's facts or profile. Unknown NPC, zone, or unsaved character returns an unsuccessful context. Missing stats/focus on older saves remain empty rather than invented. Memory is bounded to at most 4096 characters including headings; zero budget omits memory. No embeddings, LLM calls, fact mutations or new database collection. This is the server-side input for the future NPC story/quest executor; shared durable NPC story history and final uniqueness/acceptance ledger remain separate work. The embedded server owns this reader and does not expose a new RPC yet.

## Implementation continuation

The second increment is described in [agentic_episode_execution.md](agentic_episode_execution.md) and [episode_ledger.md](episode_ledger.md). The general executor and a real asynchronous text-only NPC episode offer route (with local mock tests), persisted dispatch intent and explicit reservation are now implemented. This does not yet update the player's legacy QuestBook or publish canon. The original GameApi and legacy dialog flow remain supported.
