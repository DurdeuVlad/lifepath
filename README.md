# Lifepath

**Build a character by playing, not by picking from a list.** Lifepath is a
character-progression mod for Minecraft 1.20.1 (Forge and Fabric; the `main`
branch is the 1.21.1 version for NeoForge and Fabric). You pick
a species and a trade, then level 20 skills by actually doing them.

Stable release. Runs in singleplayer and on dedicated servers, on its own or
inside a modpack. Works with no other mod installed.

## The three pillars

- **Species is what you are.** Fifteen species, from Amphibian to Undead, each
  with its own strengths, weaknesses and abilities. Three of them are secret.
- **Specialization is your starting focus.** Seventeen trades (Blacksmith,
  Medic, Bard, Scholar, ...) make some skills grow faster and never fall below
  a floor. Nothing is locked: anyone can learn anything.
- **Skills are what you practice.** Twenty skills level by doing: mine to raise
  Mining, throw healing potions to raise Treatment. Every 10 levels brings a
  named perk, and every skill can be trained in an unmodded world.

## Two rule sets

Set `profile` in `config/lifepath/general.toml`, then run `/lifepath reload`.

| | `standard` (new installs) | `hardcore` |
|---|---|---|
| Idea | Skill only ever rewards you | Low skill also costs you |
| Gear, ore and crafting level gates | Off | On |
| Failed crafts and smaller yields | Off | On |
| Inventory weight | Off | On |
| Skill XP | 5x | 1x |

Servers and worlds that ran 1.1.x keep `hardcore` automatically, because those
were the only rules then. Modpacks that want level gates should ship
`general.toml` with `profile = "hardcore"`.

## Make it your own

Every rule can be changed without touching the mod, in the files in
`config/lifepath/` or with `/lifepath config` (in the game or from the console,
applied at once and saved to the file). Some examples:

| You want | Command |
|---|---|
| Species, but no trades | `/lifepath config set selection.specializations_enabled false` |
| Skills only, no species | `/lifepath config set selection.species_enabled false` |
| One species gone from the picker | `/lifepath config add selection.disabled_species lifepath:goliath` |
| A skill switched off | `/lifepath config add skills.disabled_skills lifepath:music` |
| No vampires or werewolves | `/lifepath config add abilities.disabled_conditions *` |
| Players may change species for 30 levels, once a day | `/lifepath config set selection.species_change everyone`, then `/lifepath config set selection.change_cost_levels 30` |
| Slower levelling | `/lifepath config set skills.global_xp_multiplier 2` |
| Vampires may eat a food of another mod | `/lifepath config add diets.vampire_extra_foods somemod:blood_pie` |
| Undead may not eat raw beef | `/lifepath config add diets.undead_forbidden_foods minecraft:beef` |
| Vein mining only while sneaking | `/lifepath config set skills.vein_mining_when sneaking` |

Switching something off never deletes a player's progress: switch it on again
and it is back. All settings, with defaults and limits, are in
[docs/CONFIGURATION.md](docs/CONFIGURATION.md).

- **Staff without operator rights**: every admin command has its own permission
  for LuckPerms and similar mods, such as `lifepath.config`. The list is in
  [docs/ADMIN_COMMANDS.md](docs/ADMIN_COMMANDS.md#permissions).
- **Modpacks**: ship the files you changed in the pack's `config/lifepath/`.
- **New species, trades, skills, abilities and XP values** come from datapacks,
  see [docs/DATAPACK_API.md](docs/DATAPACK_API.md).

## How progression works

- Your **aptitude** in a skill (D through S) sets how fast you learn it and how
  slowly it fades. It comes from your species and specialization.
- Skills decay **only when unused**, after 48 hours, and never below level 25.
  Decay can be turned off in `decay.toml`.
- Progress lives on the server, saves with the world and survives death.

## What you'll see

- A **character screen** with your species, trade, traits, conditions and
  attunements.
- A **skills screen** with each skill's level, next perk and how to raise it.
- A small **HUD** with resource bars and cooldowns. Move, scale or hide it with
  the HUD button on the character screen.

## Install

Lifepath ships one jar per loader: **Forge is the primary loader**,
Fabric is supported secondarily. Same version and same core content; most
integrations with other mods are Forge only.

| Loader | File | Requirements |
|---|---|---|
| **Forge** (primary) | `lifepath-<ver>+mc1.20.1-forge.jar` | Forge 47.1.10+ (47.4.x recommended), or NeoForge 47.1.x for Minecraft 1.20.1 |
| **Fabric** (secondary) | `lifepath-<ver>+mc1.20.1-fabric.jar` | Fabric Loader 0.16.10+ **and** Fabric API 0.92.2+ |

1. Install the loader for **Minecraft 1.20.1** (Forge 47.1.10+ or Fabric
   0.16.10+; Fabric also needs Fabric API).
2. Drop the matching Lifepath jar into `mods`: on **both** the client and
   the server, in the **same version** (the server owns your progress).
3. Java 17 or newer required.

## First minutes

1. Start a world: the species picker opens itself on first join (reopen
   anytime: Character screen → "Choose Species", default key `O`, rebindable
   under Controls → "Lifepath").
2. Click a card to see what it gives you, then Confirm: the pick is
   applied by the server, so `unlocked` species only open up when you hold
   their unlock.
3. Next the picker offers your specialization: your starting focus, not a
   contract: you can still train anything. That choice is one-time unless
   the server allows changes (`selection.specialization_change`).
4. Go play. Skills level from play: watch them grow on the skills screen,
   and press the ability key (default `G`) to fire an active ability.
   With two of them, `H` switches, or click one on the character screen.

## Compatibility

Lifepath needs no other progression mod. On Forge it has optional
integrations with 31 mods (Create, Farmer's Delight, Overgeared, Kaleidoscope
Cookery, Steam 'n' Rails and more), each active only when its mod is there.
See [docs/COMPAT.md](docs/COMPAT.md).

The 1.20.1 version was tested in a Forge client beside 48 mods, including
Create, Farmer's Delight, Vampirism, Overgeared, Naturalist and Curios. The
memory-leak and speed runs were made on 1.21.1: see [docs/PERFORMANCE.md](docs/PERFORMANCE.md).

## Support

- Bugs and feedback: [GitHub Issues](https://github.com/DurdeuVlad/lifepath/issues)
- Datapack authors and server admins: the `docs/` folder covers the full
  content API, configuration, and admin commands.

## For datapack authors & admins

| Document | Contents |
|---|---|
| [docs/GAMEDESIGN.md](docs/GAMEDESIGN.md) | Design intent: character model, species, skills, decay, ability engine |
| [docs/API.md](docs/API.md) | The frozen 1.0 public surface: domains, ids, commands, config keys, wire ids |
| [docs/DATAPACK_API.md](docs/DATAPACK_API.md) | Content schema for every domain + worked example |
| [docs/ABILITIES.md](docs/ABILITIES.md) | Ability primitive vocabulary (conditions/actions/targets) |
| [docs/CONFIGURATION.md](docs/CONFIGURATION.md) | Every config key, default, range, and reload behavior |
| [docs/ADMIN_COMMANDS.md](docs/ADMIN_COMMANDS.md) | The `/lifepath` command tree |
| [docs/MIGRATIONS.md](docs/MIGRATIONS.md) | Save-compatibility rules |
| [docs/COMPAT.md](docs/COMPAT.md) | External-mod compatibility validation |
| [docs/TIMELINE.md](docs/TIMELINE.md) | Milestone plan M0 to M11 and execution contracts |
| [docs/VISUAL_IDENTITY.md](docs/VISUAL_IDENTITY.md) | The art contract for generated assets |

## Tech

Minecraft 1.20.1 · Forge (primary) + Fabric (secondary) · Java 17 (Gradle itself runs on Java 21) · Gradle

## License

Copyright (C) 2026 Vlad Durdeu: see `NOTICE`.

**LGPL-3.0-only**: full text in `LICENSE`, plus the GPL-3.0 it extends in
`LICENSE.GPL`.
