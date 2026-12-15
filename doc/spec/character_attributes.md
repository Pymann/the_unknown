# Character attributes

The Unknown takes over the 17 character attributes of DataCreatures
(`sources/shared/character_attributes.aiml`, `attribut_tafel.aiml` and
`doc/architecture/character_attributes_2026-05-14.md` there).  Only the
attributes come over: no tags, items or other DataCreatures data.

## The 17 attributes

| Group | Attribute | Meaning | Effect today |
|---|---|---|---|
| Body | strength | raw physical force | combat: hit chance and force (HitRoll) |
| | dexterity | fine motor skill, sure handling (DC: agility) | combat: miss rate |
| | stamina | endurance, resistance to exhaustion (DC: endurance) | level-up with the other two |
| | power | intensity of the acting potential, magical weight | none yet |
| Mind | intelligence | general cognitive ability | none yet |
| | focus | concentration, mental stability | none yet |
| | logic | clean reasoning, consistency | haggling |
| | semantics | understanding meaning, symbols, language | persuasion |
| | control | regulating forces, discipline under pressure | none yet |
| Social | charisma | presence, effect on others | haggling, impression, persuasion (counts double) |
| | attraction | how drawn others are to the hero | impression |
| | heart | warmth, care, courage from connection | impression |
| | feeling | emotional resonance, empathy | impression |
| Insight | intuition | sensing the right direction | none yet |
| | instinct | quick inner reaction, survival sense | none yet |
| | clairvoyance | perceiving hidden patterns | none yet |
| | will | inner firmness, resisting influence | haggling, persuasion |

Order, names and access by name: `AttributeTable`
(`src/shared/player/attribute_table.aiml`).  The values live in
`CharacterStats` (`src/shared/player/stats.aiml`); the 14 new fields are
appended at the end, so older saves stay readable.

## Start values and races

`attributes:` in `data/world/world_bible.yaml`:

- `base` (5): every attribute beyond the body three at creation.  The body
  three keep their start values from the game setup.
- `races`: bonuses per race, added at creation, never below 1.
  human: charisma +2, will +1, heart +1, stamina +1;
  elf: intuition +2, clairvoyance +2, semantics +1, attraction +1, strength -1;
  dwarf: stamina +2, control +2, will +1, strength +1, attraction -1;
  mistborn: instinct +2, feeling +2, clairvoyance +1, dexterity +1, charisma -1.
- `npc` (6): what ordinary folk bring along.  NPCs have no attributes of
  their own yet; until they do, the hero is measured against this value.
- Saves from before the attributes carry 0 in the 14 new fields; on loading
  they get base plus race bonus (`AttributeRules.fill_missing`).

## Effects among people

Like the combat formula, attributes never count absolutely but against a
counterpart: factor `2^(spread * d)` with `d = (own - other) / (own + other)`.
With `spread` 0.5 (`price_spread`, `reward_spread` in the world bible) an
effect stays between about 71 % and 141 %.  Code: `SocialRules`
(`src/shared/player/social_rules.aiml`).

| Score | Formula | Used for |
|---|---|---|
| haggling | (2 charisma + logic + will) / 4 | buy price (`TradeLogic.buy_percent`) and sale value (`sell_percent`) at the merchant |
| impression | (2 charisma + attraction + heart + feeling) / 5 | one word (cold, wary, neutral, friendly, warm) plus the numbers in the AI dialog context |
| persuasion | (2 charisma + will + semantics) / 4 | quest reward gold when a quest is accepted, capped at `gold_max` |

Safety: the model never gets to set these numbers.  The impression goes into
the dialog context as data (numbers and a fixed word, no player text); the
reward is computed in the game after the validator has checked the quest as
written.

## Open

- Growth: level-up still raises only the body three.  The other attributes
  could grow through quests, dialog choices or class.
- NPC attributes: merchants and quest givers with their own values (a shrewd
  merchant, a suspicious guard) instead of the common `npc` value.
- The attributes without an effect yet (power, intelligence, focus, control,
  intuition, instinct, clairvoyance): e.g. seeing through lies (`lies_about`
  facts), hidden quest offers, magic.
- Alignment and corruption (-1..1, driven by events) from the DataCreatures
  draft are not taken over yet.
