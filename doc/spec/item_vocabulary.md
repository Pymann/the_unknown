# Item vocabulary

Status: 15.12.2026, taken over from DC Train Corp at Nikolai's request.

## What it is

`data/world/item_vocabulary.yaml` is a pool of item **names**, sorted into
four groups and 33 categories (1068 names).  `ItemVocabulary`
(`src/shared/player/item_vocabulary.aiml`) loads it and answers whether a name
is in the pool, in which category and group (`has`, `has_in`, `category_of`,
`group_of`, `count`).  Test: `test/unit/test_item_vocabulary.aiml`.

It is not a catalog with game rules.  Items the game already knows (price,
slot, symbol) stay in the world bible (`story.items`, `trade.goods`).  The pool
gives generators and the AI a dark fantasy vocabulary to draw from, and lets a
validator check a generated item name against it.  The file is kept apart
from the world bible so it does not bloat the cached context of every AI call.

| Group | Categories |
|---|---|
| gear | weapon, armor, helmet, gloves, bracer, cape, trouser, boots, amulet, ring |
| trinkets | rune, socketable, key |
| goods | consumable, remedy, utility, tool, device, writing, skill_book, named_item |
| materials | metal, wood, stone, mineral, gem, animal, fiber, herb, fungus, food, liquid, essence |

## Link to the skill system

The skill system (`doc/spec/skills.md`) teaches skills through essences,
books and runes.  The pool only supplies names for them: `skill_book` (e.g.
`forbidden_skill_grimoire`), `essence` (e.g. `death_essence`, `soul_fragment`)
and `rune`.  School, tier and what the item teaches are decided there, not here.

## Source and filter

Source: DC Train Corp, `prophecy/data/names/items/` (22 item lists) and
`craft_materials/` (14 material lists).  The world is pure dark fantasy, so
the following were left out (157 names):

- the material lists `quantum` (qbits, coherence, plasma) and `tech`
  (circuits, chips, data) entirely;
- in every other list everything digital or technical: `data_*`, `neural_*`,
  `holo_*`, `signal_*`, HUD, VR, keycards, mag and grav boots, exo frames,
  plasma pistol, kinetic rifle, beam staff, scanners, sensors, transmitters,
  soldering iron, keyboards, monitors, blueprints and schematics;
- lab food and medicine (protein cubes, nutrient gel, gene serum, radiation
  sponge), modern metals (titanium, tungsten, palladium ...), industrial
  liquids (coolant, gear oil, solvent), clockwork and grenades among the named
  items, and `blink_shard` (teleporting).

Not taken over: `starter_items` (DC server ids), the DC tag lists (rejected
before, too surreal and data heavy) and the item generator training corpus
(`itemgen/data/items_augmented.txt`, recipe lines for DC's own database).

The test fails as soon as a name with a technical fragment (qbit, data_,
neural, holo, plasma, circuit, ...) gets into the pool.
