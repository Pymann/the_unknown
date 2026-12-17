# Local episode ledger and acceptance reservation

The ledger persists offered drafts and reservations. The acceptance handoff
adds the uniquely reserved quest to the existing server-owned QuestBook as
active. `reserved` is an intermediate durable allocation; `accepted` is
returned only after the QuestBook entry is confirmed and the ledger finalized.
Neither status grants rewards or completes a quest. Initially this path only
supports quests without claims; canonical fact adoption is a separate step.

One server-owned ledger value under a new collection (episode_ledger/v1)
contains all records for the embedded server. Memory and device backends are
supported; other backends are rejected explicitly until their schema and
transaction implementation have been tested. One local server loop is the
writer. Read back the serialized record after each write. No native-only DB
calls or new schema required for the local backend. This is not a safe
cross-process lock or crash-atomic multi-row database transaction.

Entry identity is (character_id, request_id), no key included. Persist
running intent before paid generation; on a fresh process, a running entry
is reported as interrupted, never automatically charged again. Successful
drafts become offered; failed drafts rejected. Repeated polls/submissions
return the same persisted terminal state. An offer is not an allocation.

Accept requires the owner/request, a previously validated offer, a live
NPC in the saved character's current zone and current deterministic quest
validation. Reserve at most once. Same accepted request returns the same
reservation. Reject allocation of a duplicate under a different request.

Initial duplicate policy is deliberately conservative: compare the full
length-framed sequence of quest giver, step kinds and target IDs, ignoring
title, wording, counts, rewards and model-generated quest IDs. This blocks
structural duplicates even if reworded, but may also reject different
stories with identical gameplay. Revisit semantic equivalence with a richer
episode grammar. It is not a proof of semantic novelty for all possible
quests. No global spend of an unaccepted draft. Bound the initial ledger
to 256 records, fail closed when full; do not prune accepted signatures
automatically. Future storage uses transactional indexed records instead
of a single local value.

Tests before implementation: duplicate offers, acceptance only, restart
(using a new ledger object with the same backend), cross-owner rejection,
same-request replay and non-replay of interrupted paid work. Integration
must keep existing AI and JSON interface paths working.

## QuestBook handoff

After validation, reserve the signature first, read the current QuestBook,
append the quest and its matching active progress if absent, verify storage,
then mark the reservation accepted. If interrupted after reservation, retry
acceptance with the same request to complete the handoff without another AI
call. If interrupted after the book write, detect the same quest ID and
preserve its existing progress. Reject malformed parallel quest/progress
lists or conflicting quest IDs. Never consume a second signature, append a
second quest, or reset already recorded progress on a repeated accept.
The existing embedded single writer constraint still applies: this is a
recoverable two-write protocol, not an atomic multi-key transaction.
The legacy client must reload the book after successful acceptance before
saving progress; UI wiring and authoritative multiplayer progress are not
part of this increment. Existing standard quests are untouched.

Regression: after a duplicate offer is accepted, the existing QuestBook
contains exactly one new active quest; replay still has one entry and keeps
progress. The competing offer remains a conflict; strangers cannot accept.
