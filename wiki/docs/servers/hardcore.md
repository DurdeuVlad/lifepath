---
title: Hardcore rules
description: Level gates, failed crafts and inventory weight. What they do and how to switch each one on or off.
keywords: [hardcore, gates, level required, can't use, weight, encumbrance, heavy, slow, failed craft, botch, too low level]
---

These rules are off by default. The `hardcore` [rule set](index.md#profiles) switches them all on. You can also mix them:

```
/lifepath config set gates.enabled true
/lifepath config set skills.outcome_penalties true
/lifepath config set encumbrance.enabled true
```

## Level gates { #gates }

Better gear and richer ore need a skill level. If you are below it:

- **Ore and blocks** break at about a third of the normal speed.
- **Weapons** do 1 damage.
- **Armor** cannot be put on, and **items** cannot be used.
- **Iron, diamond and netherite gear** cannot be crafted below Smithing 10, 50 and 70.

Creative players are not affected.

{{ gates() }}

Many items of other mods have a level too. To make everything easier at once, halve all levels:

```
/lifepath config set gates.level_multiplier 0.5
```

Modpack makers can change single levels with a [datapack](../packs/index.md#gates).

## Failed crafts and smaller yields { #results }

Below level 20 your work is worse than normal:

| | Level 0 | Level 1 to 19 |
|---|---|---|
| Amount from mining, farming, chopping, foraging, hunting | 40% | 70% |
| Amount from fishing and archery kills | 50% | 80% |
| Chance to spoil food | 35% | 15% |
| Chance to spoil gear | 30% | 13% |
| Chance to spoil a book or map | 25% | 10% |
| Chance to spoil a potion | 15% | 8% |
| Cost of anvil repairs | 3 times | 2 times |

From level 20 on everything is normal, and from level 40 on [better than normal](../levelling.md#results).

## Weight { #weight }

Everything you carry has a weight. You can carry 400. A [Dwarf](../species/dwarf.md) carries 15% more, a [Goliath](../species/goliath.md) 50% more, and a [Miner](../specializations.md#miner) 20% more.

| Load | What happens |
|---|---|
| up to 50% | nothing |
| up to 75% | Slowness I |
| up to 90% | Slowness II and Weakness I |
| more | Slowness III, Weakness II and Mining Fatigue I |

Most items weigh 1. Some are heavier: stone and logs 2, an iron block 18, a gold block 30, an anvil 40. Feathers, sticks and torches weigh almost nothing. A shulker box or bundle counts for three quarters of what is inside.
