---
title: How levelling works
description: What gives XP, why it gets slower, aptitude, ranks and decay, with the numbers.
keywords: [xp, experience, level faster, grind, decay, lose levels, aptitude, rank, slow, diminishing, repeat]
---

{{ picture("levelling", "Harvesting ripe wheat earns Farming XP.", "A player with a diamond hoe breaks wheat in a golden field.") }}

## The short version { #short }

- **Do many different things.** The same action again and again pays less after 64 times.
- **Use your hands.** Machines, hoppers and blocks you placed yourself give nothing.
- **Come back every two days** to skills you want to keep above level 25.

## How much XP a level needs { #xp }

| Level | Total XP | Rank |
|---|---|---|
| 1 | 45 | Novice |
| 10 | 675 | Novice |
| 20 | 1,850 | Apprentice |
| 40 | 5,700 | Skilled |
| 60 | 11,550 | Expert |
| 80 | 19,400 | Master |
| 95 | 26,600 | Legendary |
| 100 | 29,250 | Legendary |

The tables on the skill pages show raw XP. What you really get is that number, times these:

| | Standard server | Hardcore server |
|---|---|---|
| Every skill | ×5 | ×1 |
| Extra at level 0, fading out by level 20 | ×4 | none |
| Your [aptitude](#aptitude) | ×0.7 to ×1.5 | ×0.7 to ×1.5 |
| Your specialization | up to ×1.35 | up to ×1.35 |

Example: a miner at level 30 breaks diamond ore on a standard server. 2 × 5 × 1.25 × 1.35 is about 17 XP.

## Repeats { #repeats }

The game counts how often you did the same thing to the same kind of block, item or creature in the last four real hours:

| Times | XP |
|---|---|
| 1 to 64 | all of it |
| 65 to 256 | half |
| more | a tenth |

Coal ore and iron ore count apart, and so do cows and sheep. So mine the whole cave and not only one kind of ore.

## Aptitude { #aptitude }

Aptitude is your talent for one skill. You see it on the page of that skill in the game.

| Grade | XP | Decay |
|---|---|---|
| S | 50% more | 40% slower |
| A | 25% more | 20% slower |
| B | normal | normal |
| C | 10% less | 10% faster |
| D | 30% less | 25% faster |

Everybody has B in everything. Your [specialization](specializations.md) changes some of them. A Dwarf never has less than B in Mining, and a Goliath never less than B in Athletics.

## Decay { #decay }

A skill you do not use fades, slowly:

- Nothing happens in the first **48 real hours** after you last used it.
- It **never falls below level 25**. The main skill of your specialization never falls below 30.
- **Perks stay.** You keep every perk you ever reached, even when the level drops.

| Level | Levels lost per real day |
|---|---|
| 26 to 50 | 0.05, one level in 20 days |
| 51 to 75 | 0.1, one level in 10 days |
| 76 to 90 | 0.2, one level in 5 days |
| 91 to 100 | 0.35, one level in 3 days |

It goes on while you are offline.

**Many high skills fade faster.** Each other skill at level 25 or more adds 20%, up to 150% in total. The skills of your specialization do not count and are not affected. A [Wanderer](specializations.md#wanderer) pays only half of it.

Owners can turn decay off:

```
/lifepath config set decay.enabled false
```

## What a high rank gives { #results }

Your rank also changes what you produce:

| Rank | From level | Amount from mining, farming, fishing, hunting, chopping | Quality |
|---|---|---|---|
| Apprentice | 20 | normal | normal |
| Skilled | 40 | 10% more | Fine |
| Expert | 60 | 25% more | Fine, with your name on it |
| Master | 80 | 50% more | Masterwork, with your name on it |
| Legendary | 95 | 70% more | Masterwork, with your name on it |

Below level 20 the amounts are normal on a standard server, and smaller on a [hardcore](servers/hardcore.md) one.

Quality is a line on tools, weapons and armor. It does not change their numbers, except with some other mods, such as Overgeared.
