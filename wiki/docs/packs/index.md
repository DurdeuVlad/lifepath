---
title: Modpacks and datapacks
description: Ship your own settings, and make your own species, specializations, skills, abilities and XP values without code.
keywords: [datapack, modpack, custom species, custom skill, json, create species, pack, kubejs]
---

## Ship settings with your pack { #settings }

Put only the files you changed into your pack's `config/lifepath/`. Anything you leave out gets its default.

For level gates and the other strict rules, ship a `general.toml` with one line:

```toml
profile = "hardcore"
```

All names and limits are on the [settings page](../servers/settings.md).

## Change content with a datapack { #datapack }

Species, specializations, skills, abilities and XP are JSON files. A normal datapack can change ours or add new ones. The path of the file is its id: `data/mypack/species/giant.json` is `mypack:giant`.

| Folder in `data/<your pack>/` | What it defines |
|---|---|
| `species/` | a species |
| `specialization/` | a trade |
| `skill/` | a skill and its perks |
| `skill/curve/` | how much XP the levels need |
| `xp_source/` | what gives XP, and how much |
| `ability/` | an ability or perk |
| `resource/` | a meter, like blood or temperature |
| `condition/` | an illness or curse with stages |
| `attunement/` | an attunement |
| `unlock/` | how a secret species is unlocked |
| `diet/` | what a species can eat |
| `relation/` | which mobs leave a species alone |
| `morph_form/` | an animal form |
| `outcome_rule/` | what a rank does to amounts and quality |
| `gate/` | which level an item or block needs |
| `item_weight/` | how heavy items are |

After a change run `/lifepath reload`. It names every file with a mistake and says what is wrong.

To change one of our files, copy it from [the mod's data folder](https://github.com/DurdeuVlad/lifepath/tree/v{{ version() }}/common/src/main/resources/data/lifepath) to the same path in your pack, and edit the copy.

## Example: a new species { #species }

A giant that is a quarter taller, hits harder, sinks in water and shakes the ground. Two files.

`data/mypack/species/giant.json`

```json
{
  "display_name": "Giant",
  "description": "Slow to anger. Hard to miss.",
  "icon": "species/goliath",
  "selection": "open",
  "passive_abilities": [
    "lifepath:goliath_large_frame",
    "lifepath:dwarf_sink_stone"
  ],
  "active_abilities": ["mypack:stomp"],
  "strengths": ["Hits harder", "Shakes the ground"],
  "weaknesses": ["Sinks in water"]
}
```

`data/mypack/ability/stomp.json`

```json
{
  "display_name": "Stomp",
  "description": "Hurts and slows everything around you.",
  "icon": "ability/goliath_thunderous_step",
  "trigger": { "type": "active" },
  "target": {
    "type": "lifepath:entities_in_radius",
    "radius": 6,
    "harmful": true
  },
  "actions": [
    { "type": "lifepath:damage", "amount": 4.0, "source": "magic" },
    {
      "type": "lifepath:apply_effect",
      "effect": "minecraft:slowness",
      "duration": 100,
      "amplifier": 1
    }
  ],
  "cooldown": { "seconds": 60 }
}
```

Damage counts in half hearts, durations in ticks (20 is one second), and `amplifier` 1 means level II.

To make the species secret, set `"selection": "unlocked"` and `"visibility": "hidden"`, and add `data/mypack/unlock/giant.json`:

```json
{
  "display_name": "Giant Blood",
  "unlocks": ["mypack:giant"],
  "sources": [
    { "type": "item", "item": "minecraft:nether_star", "consume": true }
  ]
}
```

## Example: XP for a modded ore { #ore }

Mining gives XP for every block that needs a pickaxe. To give your ore its own amount:

`data/mypack/xp_source/mythril.json`

```json
{
  "activity": "lifepath:mining",
  "skill": "lifepath:mining",
  "player_caused_only": true,
  "per_subject": { "mymod:mythril_ore": 1.2 },
  "required_tags": ["lifepath:minable"]
}
```

`per_subject` takes single blocks, `per_tag` takes tags.

## Example: another level for an item { #gates }

Level gates work on tags. To require Defense 80 for one sword, on [hardcore rules](../servers/hardcore.md):

`data/mypack/tags/item/hero_swords.json`

```json
{ "values": ["mymod:hero_sword"] }
```

`data/mypack/gate/hero_swords.json`

```json
{
  "skill": "lifepath:defence",
  "attack": { "mypack:hero_swords": 80 }
}
```

## Every field { #reference }

The complete reference is in the repository, for exactly this version:

- [Datapack format](https://github.com/DurdeuVlad/lifepath/blob/v{{ version() }}/docs/DATAPACK_API.md): every file type and every field.
- [Abilities](https://github.com/DurdeuVlad/lifepath/blob/v{{ version() }}/docs/ABILITIES.md): all triggers, conditions, targets and actions.
