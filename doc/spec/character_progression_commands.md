# Trusted character progression commands

The progression store remains separate from the legacy SaveState. A server-owned
service connects the combat and training rules with persistence, without exposing
an unrestricted experience or skill-grant endpoint to clients.

- Each command loads the current character, applies exactly one existing rule,
  and commits the changed snapshot. Unknown characters and unsuccessful rule
  operations do not advance the revision. A failed commit is reported as failure.
- Commands run on the existing serialized server/game loop; they do not provide
  a cross-process lock or promise atomicity with inventory, combat or reward
  transactions. The caller must supply only confirmed, authorized gameplay events.
- Combat commands: learn, record confirmed uses, publish an approved evolution,
  select/deselect ultimate, forget. Training: learn a policy, record confirmed
  applications/teaching. Queries read the stored snapshot.
- The caller supplies an expected revision for each mutation, preventing replay
  with the same revision and rejecting stale asynchronous proposals. It must not
  blindly resubmit a failed command using a fresh revision.
- The online training cursor remains session-local. Online start/tick/selection
  require a character-bound authenticated game session and will be wired with that
  lifecycle, not exposed as a client-controlled timestamp.
- No modification of existing public APIs, SaveState, or skill validators.

Tests: unknown character; successful learning and application; stale-revision
replay; rejected proposal leaves revision unchanged; distinct character isolation;
combat progression survives a reload; ultimate deselection and forget; no direct
client JSON endpoint.
