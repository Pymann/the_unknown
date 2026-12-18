# Persisted movement gates and rank-aware collision

Extend TileMap by appending an optional list of MovementGate records (old JSON
without it remains valid). Shared MapCollision exposes a new grid_for_profile:
it starts from the legacy grid and opens only validated swimming (~) or climbing
(#) gate tiles whose minimum rank is met. No gate may overlap a legacy object's
footprint, including passable objects and doors. Duplicate positions, incorrect
terrain, out-of-bounds coordinates, rank <= 0 or > 256 gates are invalid. An
invalid map/gate set or negative profile returns an empty grid; callers must
fail closed. The legacy grid and enterable APIs remain unchanged.

MapValidator checks gates on all outdoor and indoor generated maps. Its existing
baseline reachability checks remain at rank zero, so ordinary exits and doors
do not suddenly become inaccessible to new players. Optional gated regions may
be traversable only with skills. Existing MovementGateValidator uses the shared
grid builder; its original explicit gates API remains, with new persisted-gate
callers able to use map.movement_gates. Do not mix unrelated external gate lists
with persisted gates in gameplay. Skill rank is a server-derived value, not
permission supplied by the LLM/client.

The existing WorldFragment serialization and WorldService persistence carry the
optional field without a separate datastore or schema migration. No movement
RPC schema changes. The actual character-rank-to-client movement loop is a
subsequent integration; the current ordinary grid stays rank zero until then.

Tests: old map round-trip; valid gate on water, threshold and profile isolation;
invalid overlapping/duplicate/wrong terrain/out-of-bounds gate rejected by
MapValidator; no legacy grid change; persisted world fragment retains gates,
invalid fragment rejected.
