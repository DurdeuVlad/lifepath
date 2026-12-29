---
title: For mod developers
description: The Java API to read and raise Lifepath skills from another mod.
keywords: [api, java, developer, mod, integration, addon, kubejs]
---

Since version 1.5.0, on Minecraft 1.21.1, other mods can use `com.dwurdy.lifepath.api.LifepathApi`. All methods are static and must be called on the server thread. Nothing in it is changed or removed in 1.x.

| Method | What it returns |
|---|---|
| `version()` | the version of the API, now 1 |
| `skills()`, `species()`, `specializations()` | the ids in use. What the server switched off is missing |
| `skillName(id)`, `speciesName(id)`, `specializationName(id)` | the name to show to players |
| `maxLevel(skill)` | the highest level, or 0 when the skill is off |
| `level(player, skill)`, `xp(player, skill)` | where the player stands |
| `species(player)`, `specialization(player)` | the id, or null |
| `addXp(player, skill, amount, multiplied)` | gives XP and returns how much arrived. With `multiplied` true, the multipliers of server and character apply |
| `addLevels(player, skill, levels)` | gives levels and returns how many arrived |

## Use it as an optional mod { #optional }

1. Get the source and build the API jar: `./gradlew :common:apiJar`. It lands in `common/build/libs/`.
2. Compile against it. Do not put it into your own jar.
3. Call `LifepathApi` only from a class that you load after checking that the mod `lifepath` is installed.

[Dwurdy's StoryNPCs](https://www.curseforge.com/minecraft/mc-mods/dwurdys-storynpcs) does it this way: its quests can ask for a skill level.

New conditions, actions and activity sources are possible too. They are described in [API.md](https://github.com/DurdeuVlad/lifepath/blob/v{{ version() }}/docs/API.md).
