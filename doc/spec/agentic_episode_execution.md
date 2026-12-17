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
