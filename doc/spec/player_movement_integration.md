# Player movement profile and actual walking

The existing character_load response appends a MovementProfile derived on the
server from persisted mechanical training skills with canonical IDs
`swimming` and `climbing`. Absent/wrong-kind skills have rank zero. Skill names
are display text and do not determine rank. SaveState and existing RPC methods
remain unchanged. The client never submits this profile as part of saving.

GameStorage holds the profile from the active character's load only; viewing
another character in the selection screen does not overwrite it. Reset on slot
change. GameUi adopts it before loading the saved map.

WorldScene uses a separate hero-only collision grid on maps with explicit
movement_gates. The normal grid remains for NPCs/monsters, legacy placement,
and arrival; unchanged on maps without gates. On a gated map a fresh default
MapCollision computes the rank-aware grid, independent of temporary legacy
combat effects that widen the walkable-terrain string. NPC footprints remain
blocked. Invalid gate grids fail closed to a default collision raster, not an
effect-widened grid. Rebuild the hero grid on map change, profile update, and
NPC placement. Hero step consumes it only on a gated map. Skill rank is read at
character load and refreshed whenever a TrainingApi answer brings a new
profile (craft_skill_training.md, "Im Spiel").
No movement RPC trust/online multiplayer position enforcement is claimed.

Tests use the real ServerLink JSON round-trip and WorldScene with graphics
disabled. A learned rank-1 player cannot cross a rank-2 water gate, a rank-2
player crosses, NPC/legacy grid stays blocked, another character is rank zero,
unrelated skill with matching ID but wrong kind does not grant swimming.
