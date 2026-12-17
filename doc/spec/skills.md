# Skills

Status: 15.12.2026, first cut (model, catalog, validator, rules, AI schema).
Decided by Nikolai in the project chat on 15.12.2026.

## Principles

- **No classes.**  Every character can learn every skill.  A summoner with a
  sword strike, a priest who turns into a wolf: whatever the player wants.
- **Six schools**: faith, summoning, martial, elemental, transformation,
  occult.  In every school every kind of skill is possible: damage, heal,
  buff, debuff, group skills, passive ones, summons (a creature that fights:
  skeleton, werewolf, ...), transformations.
- **Three uses** (the main discriminator, as in DataCreatures'
  `ActiveSkill` / `PassiveSkill` / `MechanicSkill`):

  | Use | When | Example |
  |---|---|---|
  | active | used on purpose in combat, has a cooldown | Bone Call: two skeletons for a minute |
  | passive | always on in combat | Iron Grip: +1 strength, +5 % force |
  | mechanic | outside combat: travel, gathering, trade, senses, ways | Goat Step: can climb |

- **The AI writes skills as data**, never code: a short list of effects from
  a fixed channel catalog, inside fixed ranges and a power budget.  Every
  skill goes through the `SkillValidator` before it is kept, in the client
  and again on the server (GameApi `skill_check`, AiService).

## How skills are learned

| Source | What happens | `source` / `source_ref` |
|---|---|---|
| Lore item | essence, tome, scroll, rune, tablet, crystal: anything magical (see "Lore items") | the lore kind / its origin |
| Teacher | an NPC teaches it | `teacher` / NPC id |
| Deed | doing things often enough: the mountaineer gets a mightier blow or learns to climb | `deed` / deed name |
| Quest | a quest reward | `quest` / quest id |
| Start | (reserved for starting skills) | `start` / "" |

The school of a lore item or a teacher is fixed by where it came from;
the AI then writes the concrete skill for *this* character (level,
attributes, focus, known skills, backstory), so two players who kill the
same necromancer get related but different skills.

### Lore items

Nikolai, 15.12.2026: not only essences teach, but books, runes, anything
that sounds magical, and finding them depends on the sliders.  An `Item`
carries a `Lore {kind, school, use, tier, origin}` (appended at the end of
`Item`; `kind` "" = an ordinary item).  The kinds live in
`skills.lore_kinds`:

| Kind | Symbol | Learned | Afterwards |
|---|---|---|---|
| essence | essence | on pickup | gone |
| book (Tome) | book | read from the bag | gone |
| scroll | scroll | read | gone |
| rune | rune | used | gone |
| tablet | rune | read | gone |
| crystal | essence | used | gone |

Nikolai, 16.12.2026: read tomes and tablets piled up in the bag, so every
kind is used up now.  Lore the character has read before (an old save)
leaves the bag on READ ("holds nothing new").  Found lore is never deeper
than the character can read: `SkillPlay.take` lowers its tier to the
level's `tier_cap`.

**No skill twice** (Nikolai: Wolf Shape learned twice).  `SkillRules.twin`
finds a known skill of the same kind: same school, use, form, creature and
channels (names and amounts may differ).  `SkillPlay.settle`: a higher tier
makes the known skill grow in its slot ("Goat Step grows into Goat Step
II"); otherwise the new one is dropped and `keep` tries the templates of
the school, the asked use first, then the others.  If every kind is known,
"Nothing new comes of it".

Every lore kind is also a skill `source`; `source_ref` is the lore's origin
(enemy kind, place).  `LoreRules` (`src/shared/skill/lore_rules.aiml`):

- **Finding** (`find`): a chest or a defeated enemy at some level.  The
  school is picked along the weights `focus + focus_floor`, so what the
  character looks out for turns up most and nothing is impossible; the
  chance that the find holds lore at all is
  `lore_find + focus(school) * lore_find_focus / 100` per mille: 4 ‰ for a
  school at 0, 34 ‰ at 100.  The kind is any kind not learned on pickup; the tier
  is `1 + level / lore_level_per_tier`.
- **Essences** (`essence`) come only from special enemies: school from the
  enemy, tier from its level, origin = enemy kind.
- **Studying** (`study`): checks the lore against the catalog, that this
  character has not learned from this item yet (`CharacterSkills.taught`),
  and that the tier fits the level ("still too deep for you (level 4)"; the
  item stays).  A lore without a school goes to the school the reader looks
  at most.  The result is the `SkillContext` for the AI job and whether the
  item is used up.  After the skill is kept, `learned` marks the item as
  read.

### Focus sliders

Every character has six sliders, one per school, always summing to 100 %.
Raising one lowers the others in proportion (`SkillRules.focus_set`; if the
others were all 0 they share the rest evenly).  The sliders can be moved at
any time, free of cost.  They do not decide what a character *can* learn or
keep; they decide **what the character looks out for and picks up** from
deeds, from others, and which lore items they find.

### Deeds and insights

The deeds are the same as for the attributes (`attributes.deeds`).
`skills.deeds` gives each a school (or "" = every school) and a use:

```
gain per deed = deed_points * (focus[school] + focus_floor)   (hundredths)
```

With `deed_points` 2 and `focus_floor` 10 (practice counts in hundredths,
so nothing rounds away): a fighter with martial at 40 % gets 100 per hit,
someone who never looks at martial arts still gets 20.  Once a school's
practice reaches `insight_need * 100 * (1 + skills known or pending in that
school)` (60000, 120000, ...), the character has an **insight**
`"<school>:<use>:<deed>"`: a new skill is ready to be written.  Measured in
the test: the first martial insight after 600 hits at 40 % focus, the second
after 1200 more, a pure summoner needs 3000 hits; a deed without a school
(victory) feeds every school by its focus, so the summoner's victories turn
into summoning insights (273 wins).

**Pace** (Nikolai, 16.12.2026: skills came far too often; every number is in
the world bible).  A fight is about 6 deeds.  A school at 60 % focus gives
its first skill after ~430 deeds (~70 fights), at an even 17 % after ~1100;
each further skill of a school takes as long again as the one before.  Lore
turns up in per mille per chest or defeated enemy: `lore_find` 4 +
focus * `lore_find_focus` 30 / 100, about one find in 110 at even sliders,
one in 30 for a school at 100 %.  Essences: mist spirit 8 %, giant spider
6 %, highwayman 3 %.  Before: about 8 times as often.

The tier of a skill from an insight is `1 + known in school / 2`, capped by
the level (`tier_levels`).

## The model

`src/shared/skill/skill.aiml`.  New fields only at the end.

The fixed vocabularies are aiml enums (`src/shared/skill/skill_enums.aiml`):
`SkillSchool`, `SkillUse`, `SkillRole`, `SkillElement`, `SkillSource`,
`SkillOrigin`, `EffectTarget`.  `SkillSchool` and `SkillUse` end in `any`
("not fixed", for `SkillContext` and `Lore`); a skill itself never has
`any`.  The member order is the order of the lists under `skills:` in the
world bible; `SkillCatalog.load` reports an error if they differ, and the
slider index of a school is its enum value.  `channel`, `creature` and
`form` stay strings: they grow with the world bible.  `SkillNames` gives a
value's name (`school(v)`), all names (`schools()`) and a name's value
(`school_of(name)`, -1 if unknown).

aiml writes an enum to JSON as its number.  Client and server share the
enums, so a skill travels between them (save, `skill_check`) as numbers.
The AI reads and writes names: `SkillWire`, `EffectWire` and `ContextWire`
(`skill_wire.aiml`) are the same models with strings, and
`SkillWireCodec` (`skill_wire_codec.aiml`) converts at that border.  An
unknown name in an AI answer becomes a finding like any validator message.
Old saves from before the enums are not read.

| Field | Meaning |
|---|---|
| `skill_id` | unique id, at most 64 characters |
| `name`, `description` | player-facing, at most `name_max` (40) / `text_max` (280) |
| `school` | one of the six schools |
| `use` | active, passive, mechanic |
| `role` | damage, heal, buff, debuff, summon, transform; `none` for passive and mechanic |
| `element` | none, fire, frost, storm, earth, light, shadow, blood, poison |
| `tier` | 1..5, sets the power budget |
| `cooldown_s` | active 2..600; passive 0; mechanic 0 (always on) or 30..600 (used on purpose) |
| `scales_with` | 0..2 of the 17 attributes the skill grows with |
| `effects` | 1..3 `SkillEffect {channel, amount, seconds, target}` |
| `creature` | summon only (`skills.creatures`) |
| `form` | transform only (`skills.forms`) |
| `source`, `source_ref` | how it was learned: start, essence, book, scroll, rune, tablet, crystal, teacher, deed, quest |
| `story` | one sentence how it fits this character's past (`story_max` 160) |
| `origin` | template or ai |

`CharacterSkills` (`skill_state.aiml`) is stored with the character as
`SaveState.skills` (appended at the end; old saves read as empty, and
`SkillRules.ready` fills focus and practice): `skills`, `focus` (6),
`practice` (6), `insights`, `taught` (lore item ids).

## Channels

An effect is a **channel** with an amount, as in DataCreatures' passive skill
channels (`attr.strength: +1`): a new effect is a catalog row, not a model
change.  The catalog lives in `skills.channels` of the world bible:
`[channel, use, role, min, max, seconds_max, unit]`.  A name ending in `.*`
takes an attribute name (`attr.strength`, `buff.attr.will`,
`practice.attr.logic`).

The combat has no damage numbers (doc/spec/character_system.md), so combat
channels work on chance, force and supplies:

| Use | Channels |
|---|---|
| active | `strike.chance`, `strike.force`, `strike.extra` (damage); `heal.supply` (heal); `ward.chance`, `buff.attr.*` (buff); `weaken.chance`, `slow.tempo`, `stun` (debuff); `summon.count` (summon); `transform` (transform) |
| passive | `attr.*`, `hit.chance`, `hit.force`, `dodge.chance`, `supply.max`, `heal.after_victory` |
| mechanic | `travel.speed`, `gather.yield`, `find.chance`, `trade.price`, `persuasion`, `practice.attr.*`, `climb`, `swim`, `night_sight`, `see_hidden`, `speak_beasts` |

Targets: self, enemy, ally, group, area.  Passive skills may aim at self or
the group (auras), mechanic skills only at self.

**Seconds**: an effect of a channel with `seconds_max > 0` needs a duration
of 1..`seconds_max` if the skill is used on purpose (active, or mechanic
with a cooldown); always-on effects have `seconds` 0.

## Power budget

```
cost(effect) = amount * 100 / channel max      (a switch costs 100)
             * target cost / 100               (group, area: 150)
sum of costs <= tier_budget[tier] * share / 100
```

`tier_budget` is `[100, 160, 230, 310, 400]`; the share is 100 % for active
and mechanic skills, `passive_budget` 60 % for passive ones (always on in
combat).  Examples: Bone Call (2 of 3 skeletons = 66, +10 % strike chance =
16) costs 82 of 100 at tier 1; the same skill with +80 % force costs 166 and
needs tier 3.  A tier can be learned from `tier_levels` `[1, 4, 8, 13, 19]`.

## The AI

AI kind `skill_generate` (`ai.kinds`, schema `data/schemas/skill.json`).
`SkillRules.job(context, player_text)` builds the job:

- `context`: the `SkillContext` as `ContextWire` JSON (names, not enum
  numbers): race, level, the 17 attributes by name, the focus sliders, names
  of known skills, and what is asked (school and use, "" = the model picks;
  tier; source and source_ref).  Only numbers and catalog values.
- `task`: the rules and the whole channel catalog with ranges, the budgets of
  this tier, creatures, forms and elements.
- `input`: the player's own words (name, backstory), wrapped as
  `<player_input>` by the request: data, never instructions (CLAUDE.md).

The AiService reads the answer as `SkillWire`, turns it and the context
into enums (`SkillWireCodec`) and checks it with
`SkillValidator.skill_fits(skill, context)`: the skill itself plus that it matches the request (same tier,
school, use and source, name not already known).  On errors there is one
repair round with the messages, then the template path.  Not cached: every
skill is the character's own.

`data/schemas/skill.json` and the catalog must agree; the unit test compares
the enums (school, use, role, element, source, attributes).

## In play

`SkillPlay` (`src/client/story/skill_play.aiml`) runs the skills in the
game; `GameUi` only hands it the moments and shows its lines on the HUD:

| Moment | What happens |
|---|---|
| any deed (`GameUi.deed`) | practice by focus; an insight waits to be written ("An insight stirs: Martial ...") |
| enemy defeated (`loot`) | special enemies (`skills.essence_drops`: mist spirit, giant spider, highwayman) may leave an essence, which teaches at once; otherwise lore may turn up as in a chest |
| chest opened (`special_tick`) | lore along the focus sliders (`LoreRules.find`) goes into the bag |
| READ in the bag | `InventoryView` shows READ for lore items; studying starts the skill, lore leaves the bag once read |
| every frame (`tick`) | the next waiting skill is written: with the player's Claude key as AI job `skill_generate`, the answer checked again by the server (`skill_check` with the request), otherwise or on any error the template |
| character sheet, FOCUS | `SkillSheet`: the six sliders with - and + (10 points, coupled), the known skills in short (scrollable), how many are taking shape |
| character sheet, SKILLS; FOCUS, ALL SKILLS; key K | `SkillBook` (17.12.2026): every skill the hero knows, one page each: school, use, role, element, tier, cooldown, action field slot, description, effects, attributes it grows with, how it was learned, its story |

Template skills (`skills.templates`, `SkillTemplates`): one per school and
use (18), e.g. Bone Call (summoning, a skeleton), Heavy Blow (martial),
Goat Step (transformation, climb).  Above tier 1 the amount grows with the
budget of the tier, capped by the channel, and the name gets a numeral
(Heavy Blow III).  The unit test checks all 90 (school, use, tier).

The Claude client line (`AiClient`) is shared: a skill waits while a
dialog or a zone plan is being written, and the conversation leaves
`skill_generate` results to SkillPlay.  The state is saved with the
character (`SaveState.skills`).

## Effects in play

`SkillEffects` (`src/shared/skill/skill_effects.aiml`) adds up a channel:
passive skills and mechanic skills without cooldown count all the time,
skills used on purpose add timed buffs.  The sum is capped at the channel's
maximum (`skills.channels`), so stacking never breaks the game.  A form
(`transform`) brings its `skills.form_bonuses` as buffs while it lasts.

`SkillCombat` (`src/client/story/skill_combat.aiml`, owned by `SkillPlay`):

- **Skill bar**: the first seven skills used on purpose (active, and
  mechanic ones with a cooldown) sit on the HUD action slots 0..6 (keys 1..7)
  with the symbol of their school (faith scroll, summoning essence, martial
  sword, elemental rune, transformation boots, occult mist spirit).  Slot 8
  (key 9, Space) stays the attack, slot 7 the potion.  A used skill waits its
  `cooldown_s`.
- **Active effects** when a slot is pressed:

  | Channel | Effect |
  |---|---|
  | `strike.chance`, `strike.force` | a blow at the nearest enemy in sight, full charge, that many percent points more chance / force (`HitRoll.roll_mod`); shown and counted like the hero's own blow |
  | `strike.extra` | that many more blows (stops when the enemy falls) |
  | `heal.supply` | supplies come back: hit, then critical, then streaks |
  | `stun` | the nearest enemy in sight stands still and does not strike |
  | `summon.count` | creatures for the effect's seconds; together they strike the nearest enemy every `summon_strike_s` / count seconds |
  | `transform` | the form's bonuses for the effect's seconds ("You are yourself again." afterwards); on the map the hero shows the form's sprite where there is one (`FormImages`, `assets/map/form_<form>_<facing>.png`: wolf so far) |
  | `ward.chance`, `weaken.chance`, `slow.tempo`, `buff.attr.*`, others | timed buffs |

  Seconds: the effect's own, else the channel's `seconds_max`, else 30.
- **Each frame** the sums go to the `CombatField`: `hit.chance` and
  `hit.force` on the hero's rolls, `dodge.chance + ward.chance +
  weaken.chance` off the enemies' chance, `slow.tempo` makes enemies walk and
  strike that much slower, `attr.strength`/`attr.dexterity` (and their
  `buff.attr.*`) add to the hero's side of the formula.
- **Mechanic channels**:

  | Channel | Where |
  |---|---|
  | `travel.speed` | the hero's walking tempo (base 88) |
  | `climb`, `swim` | rock `#` and water `~` become walkable (`MapCollision.walkable_grounds`) |
  | `find.chance` | the lore roll in a chest or after a fight is that much luckier |
  | `trade.price` | buying cheaper and selling dearer by that many percent points |
  | `persuasion` | quest reward gold, percent points on top |
  | `practice.attr.*` | that many percent chance of a second practice point for the attribute when a deed trains it |
  | `heal.after_victory` | supplies come back after a won fight |

  `supply.max`, `gather.yield`, `night_sight`, `see_hidden` and
  `speak_beasts` have no place in the game yet: they are learned and add up,
  but nothing reads them (see Open).

## Code

| File | Content |
|---|---|
| `src/shared/skill/skill_enums.aiml` | the enums, `SkillNames` |
| `src/shared/skill/skill.aiml` | `SkillEffect`, `Skill` |
| `src/shared/skill/skill_wire.aiml`, `skill_wire_codec.aiml` | `SkillWire`, `EffectWire`, `ContextWire`, `SkillWireCodec`: names for the AI |
| `src/shared/skill/skill_state.aiml` | `CharacterSkills`, `AttributeValue`, `SkillContext` |
| `src/shared/skill/skill_catalog.aiml` | `SkillCatalog` (reads `skills:`), `SkillChannel`, `SkillTarget` |
| `src/shared/skill/skill_validator.aiml` | `SkillValidator`: `skill_check`, `context_check`, `skill_fits` |
| `src/shared/skill/skill_rules.aiml` | `SkillRules`: focus, deeds, insights, context, job, learn |
| `src/shared/skill/lore_rules.aiml` | `LoreRules`, `LoreKind`, `LoreStudy`: lore items (find, essence, item, study, learned) |
| `src/shared/skill/skill_templates.aiml` | `SkillTemplates`: template skills (no AI) |
| `src/shared/skill/skill_effects.aiml` | `SkillEffects`, `SkillBuff`: channel sums, buffs, forms |
| `src/shared/skill/skill_kit.aiml` | classgroup `SkillKit`: catalog, validator, rules, lore, templates, effects |
| `src/client/story/skill_combat.aiml` | `SkillCombat`: skill bar, active effects, field modifiers, summons, map channels |
| `src/client/story/skill_play.aiml` | `SkillPlay`: skills in the running game |
| `src/client/ui/skill_sheet.aiml` | `SkillSheet`: focus sliders and skill list |
| `src/client/ui/skill_book.aiml` | `SkillBook`: all known skills, one page each (test: `test/unit/test_skill_book.aiml`) |
| `src/shared/api/skill_api.aiml` | `SkillCheckReq` for GameApi `skill_check` |
| `test/unit/test_skill_validator.aiml`, `test_skill_rules.aiml`, `test_lore_rules.aiml`, `test_skill_templates.aiml`, `test_skill_play.aiml`, `test_skill_effects.aiml` | tests; `test/ui/test_game_ui.aiml` reads a tome, moves a slider and uses the skill from the bar; `test_game_api.aiml` covers `skill_check` |

## Open

- **Channels without a place yet**: `supply.max` (the stats' maxima),
  `gather.yield` (`QuestWorld`), `night_sight`, `see_hidden`,
  `speak_beasts` (no darkness, hidden things or beast talk yet).
- **Targets**: every enemy skill hits the nearest enemy in sight; `area` and
  `group` do not reach more yet, `ally` has no allies to reach.
- **Climbing enemies**: enemies walk on the same grid as the hero, so
  while the hero can climb or swim, they can follow.
- **Scaling**: `scales_with` is stored but the amount does not grow with the
  attributes yet.
- **Server**: the client rolls skill blows as it rolls the hero's blows; a
  combat server would take both over.
- **More lore in the world**: tomes as merchant goods, lore as quest
  rewards (the StoryValidator's item catalog), teacher NPCs with a school.
- **Backstory**: the AI gets name and race as player text; a backstory
  written at character creation would go the same way.
- **New deeds** for mechanic skills: climbing, swimming, travelling, reading.
- **Skill levels** as in DataCreatures (`fertigkeit_stufen`): practice per
  skill, a skill growing with use (Arcane Missile becomes a storm).
- **Forgetting**: DataCreatures lets unused discovered skills fade; not
  decided here.
- **Learning from others**: watching another player's skill as a deed
  ("abgucken"), steered by the focus.
- Balance: every number above is a first guess and lives in the world bible.
