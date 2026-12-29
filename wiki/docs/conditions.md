---
title: Vampires and werewolves
description: Vampirism and lycanthropy. How you catch them, what they do, and how to cure them.
keywords: [vampire, vampirism, werewolf, lycanthropy, condition, curse, blood, cure, wolf, golden apple]
---

You can catch these two in the wild, whatever your species is. Press <kbd>O</kbd> to see whether you have one, under **Conditions**.

## Vampirism { #vampirism }

{{ picture("vampire", "A hit from a drowned can give you vampirism.", "A drowned reaches out to strike a player at the water's edge at sunset.") }}

**How you catch it:** a hit from a drowned. Each hit has a 35% chance.

**How you cure it:** with a **golden apple**, but version 1.5.1 has a bug: a vampire is refused every golden apple. Until the next version, do one of these:

- In your own world, or as the server owner, let vampires eat it. After that the apple cures them:

    ```
    /lifepath config add diets.vampire_extra_foods minecraft:golden_apple
    ```

    No commands in your world? Close the game, open `config/lifepath/diets.toml`, and write `vampire_extra_foods = ["minecraft:golden_apple"]`.

- An admin can cure you at once: `/lifepath condition remove <player> lifepath:vampirism`

It has three stages, and you keep what the earlier ones gave you.

| Stage | You get there by | What it adds |
|---|---|---|
| Fledgling | being bitten | the two below |
| Ravenous | 3 kills, or 20 minutes | Blood Frenzy |
| Apex | 6 more kills | Drain and Apex Regeneration |

{{ ability("vampirism_night_eyes", "vampirism_sun_sickness", "vampirism_blood_frenzy", "vampirism_drain", "vampirism_apex_regen") }}

### Your blood { #blood }

A blood meter shows on your screen. It starts at 60 and falls by 1 every 10 seconds.

| Blood | What happens |
|---|---|
| 41 to 100 | nothing |
| 16 to 40 | Weakness I |
| 0 to 15 | Weakness II and Slowness I |

Only the last stage can fill it again, with kills. So either hunt your way to Apex quickly, or [get cured](#vampirism).

### What a vampire eats { #vampire-food }

Raw meat, raw fish, rotten flesh and spider eyes. This replaces the menu of your species. Bread and cooked food give you nothing.

## Lycanthropy { #lycanthropy }

{{ picture("werewolf", "A wolf bite can give you lycanthropy.", "A wolf bites a player in the snow while a second wolf approaches under the moon.") }}

**How you catch it:** a bite from a wolf. Each bite has a 35% chance.

**How you cure it:** eat an **enchanted golden apple**. In version 1.5.1, Undead, Automaton and vampires are refused it. An admin can cure them: `/lifepath condition remove <player> lifepath:lycanthropy`

It has no bad side. All of its powers work every night, not only at full moon.

| Stage | You get there by | What it adds |
|---|---|---|
| Dormant | being bitten | Moon Fury |
| Moonbound | 40 minutes | Feral Senses |
| Feral | 5 kills | Full Moon |

{{ ability("lycanthropy_moon_fury", "lycanthropy_feral_senses", "lycanthropy_full_moon") }}

{{ shot("16-werewolf", "Wolves at night") }}

## For server owners { #owners }

```
/lifepath config add abilities.disabled_conditions *
/lifepath condition remove <player> lifepath:vampirism
```

The first line switches off both. Nobody can catch them, and players who have one feel nothing of it. The second one cures a single player. The other id is `lifepath:lycanthropy`.
