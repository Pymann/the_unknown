# Agentic episode execution — second increment

Keep the embedded ServerCore and JSON transport. Extend, not replace, the existing
AiService, RAG and story validators. No direct client access to provider state.

## Bounded executor

One GenerationExecutor binds one GenerationPlan; its host owns the plan for the executor lifetime. It fetches queued jobs in
insertion (dependency) order. next(text_ready, art_ready) returns a single
GenerationWork with the job and validated dependency drafts. No work is returned
while a job is in flight. Jobs blocked by credentials remain queued; rejected
dependencies are propagated. Only the server-side worker supplies a completion,
not a public wire request.

finish(work_id, draft, valid) rejects mismatched, duplicate or late completions.
A draft must be nonempty and bounded (32768 characters); even if provided by a
provider, it is accepted only after the domain validator says valid. Store
accepted drafts in the executor, stage using the job ID as a local reference,
then mark validated. A failed/missing/oversized draft is rejected and its
dependants cannot run. A validated draft is NOT a published world modification.
A new executor is required for a new plan. No automatic retries or external calls
inside the executor; the provider worker owns the actual call budget.

## First gameplay-facing story slice (no new art)

To conserve tokens, the existing-NPC episode path uses one creative text request
for a personal Quest. The canonical NPC and scoped player attributes, skill focus,
facts and memory come from existing repositories, not additional LLM calls.
This is a distinct optimized plan (local canon/context -> quest) rather than
running the general multi-node planner unnecessarily.

The new worker uses a separately wired AiService with isolated FactBasis and
StoryValidator so legacy requests cannot read or consume its results. Add a
new bounded-start method on AiService: old start continues with the previous
retry policy; a bounded start refuses further dispatches beyond the cap,
including repair/retry. All keys stay transient in memory; no API key in
saved drafts or status. No PIXELLAB call in this path. Without a text key
the traditional, story-irrelevant templates remain available through existing
gameplay; new personal episode requests return an explicit no-credentials status.
No generated quest requiring uncreated assets or new ContentNeeds is accepted.

The worker uses existing quest schema and validator, requires the requested
NPC as giver, server-assigned quest ID, personal mode, no new ContentNeeds and no new canonical claims.
It creates a draft offer only. A draft does not mutate canon, quest book,
inventory or player progression. Explicit acceptance reserves the unique signature in the local episode ledger and then inserts the quest into the existing player QuestBook, with a replay-safe handoff (see [episode_ledger.md](episode_ledger.md)). Full semantic uniqueness, client refresh/UI wiring, end-to-end quest step execution and shared NPC-story updates remain follow-up work. Do not claim production MMORPG transaction safety.

The new local JSON entry points are a separate additive EpisodeApi interface implemented by ServerLink and GameApiServer. The existing GameApi interface remains unchanged. Status is correlated by character + request ID; no result
for another character/request. Local server has no real authentication yet;
do not expose the new routes via remote mirror. At most one episode request
at a time. In-flight request repeats are idempotent. Final status and in-flight intent are now persisted in the local episode ledger (see [episode_ledger.md](episode_ledger.md)). A previously in-flight request after restart returns interrupted and is never automatically dispatched again. Failed generation is not a quest.

## Verification

Run the new executor and episode tests against a deterministic local provider
fixture, including wrong owner, duplicate polls/completion, no key, invalid
draft, budget exhaustion and real StoryValidator. Run existing ai_workflow
regression before PR is ready. Test via installed AIML or the actual PR #170
artifact; no paid API requests.

## Client conversation integration

The existing Conversation entry point uses EpisodeApi for new personal quests
when the configured text key is ready and the NPC has no active quest. No
second model call is made to render an offer: build the dialog from the
validated quest title and occasion with explicit Accept/Decline choices.
No content is reserved on decline. Reopening the same NPC episode uses a stable
request derived from zone, NPC and completed-quest count; it must not spend
again. The server rejects reuse of a request ID for a different NPC/zone.
A credential-free or failed generation uses the existing template conversation;
it never falls back to the old paid quest generator. The legacy public AI
methods and active-quest dialog path remain unchanged.

The local QuestBook is saved before accepting a new offer, then reloaded only
after the server confirms accepted. A reserved/accepted retry does not upload
an old local snapshot before handoff. The accepted quest is announced once,
added to new_quests, and a personal chronicle entry is written. Ordinary
QuestBook events and reward processing remain unchanged; completion is recorded
by the existing quest_done chronicle path. The provider receives bounded
personal recall through the existing AiService memory lookup. Shared NPC
canonical history (not private player interactions) is a separate follow-up.
No automatic recharging after a rejected/interrupted generation in this slice.

Tests: exercise actual Conversation with mocked text provider, no-key fallback,
decline/reopen without another dispatch, accepted quest reloaded before the
next save, completion without double rewards, personal RAG isolation, and
legacy AI regression. Use the existing JSON boundary throughout.

Acceptance replay of an already accepted quest known to the local QuestBook
must preserve unsaved local progress; it must not reload an older server
snapshot. The following episode must receive actual prior completion memory
in the provider request (not just in a standalone memory reader).

Compatibility: an unbound legacy GameStory host (AiClient.character_id is
empty) continues using the original dialogue/quest generator. A configured
player slot uses the durable personal episode path. Keep the existing
`test_ai_conversation.aiml` unchanged; verify both old and new paths with the
released AIML compiler. The original conversation test covers gather tasks,
cache, multi-turn dialogue and persuasion-scaled rewards, and is not a
substitute for the new personal-episode integration test.
