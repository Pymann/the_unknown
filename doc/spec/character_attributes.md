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
| | stamina | endurance, resistance to exhaustion (DC: endurance) | none yet (trained by taking hits) |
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

## Start values

Every character starts the same, whatever their race: all 17 attributes at
1 (`base`), plus 5 points (`free_points`) the player spends freely in the
second step of character creation (`AttributePoints`,
`src/client/ui/attribute_points.aiml`).  There are no race bonuses.

Saves from before the attributes carry 0 in the 14 new fields; on loading
they get `base` (`AttributeRules.fill_missing`).

## Growth: deeds and quests, not levels

A level-up raises only the three supplies.  Attributes grow almost only
through what the character does:

- **Deeds** (`deeds:` in the world bible): each deed gives one practice
  point to every attribute it trains.  An attribute rises by 1 once its
  practice reaches `practice_per_point` (4) times its current value, so the
  first points come quickly and later ones take longer.  Nothing grows past
  `max` (20).  The counters live in `CharacterStats.practice`.

  | Deed | Trains |
  |---|---|
  | hit (landing a blow) | strength, dexterity |
  | critical | power |
  | full_charge (striking fully charged) | control |
  | struck (taking a hit) | stamina |
  | victory | will |
  | trade (buying or selling) | charisma, logic |
  | talk (starting a conversation) | heart, feeling |
  | quest_accept | semantics, attraction |
  | quest_done | will, intelligence |
  | examine (quest thing) | intuition, focus |
  | gather | instinct |
  | discover (chest or portal) | clairvoyance |

- **Quest rewards**: `Reward.attribute_ids` (+1 per entry, at most
  `attribute_max` = 1 per quest, names checked by the StoryValidator).  The
  AI may pick one that fits the quest (a fight: strength, a riddle: logic);
  the template quests give intuition, will and instinct.

`npc` (2) is what ordinary folk bring along: NPCs have no attributes of
their own yet, so the hero is measured against this value.  Enemy
attributes in `combat:` are on the same scale (1 to 3).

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

- Dialog choices as deeds (a kind answer trains heart, a sharp one logic).
- NPC attributes: merchants and quest givers with their own values (a shrewd
  merchant, a suspicious guard) instead of the common `npc` value.
- The attributes without an effect yet (power, intelligence, focus, control,
  intuition, instinct, clairvoyance): e.g. seeing through lies (`lies_about`
  facts), hidden quest offers, magic.
- Alignment and corruption (-1..1, driven by events) from the DataCreatures
  draft are not taken over yet.
