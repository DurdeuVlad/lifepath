---
title: Server owners
description: Choose a rule set, decide what players may change, and switch off what you do not want.
keywords: [server, admin, owner, setup, config, configure, profile, standard, hardcore, disable]
---

Lifepath works without any setup. Everything here can be changed while the server runs, with a command or in a file.

## First, choose a rule set { #profiles }

| | `standard` | `hardcore` |
|---|---|---|
| The idea | Skill only ever helps you | Low skill also holds you back |
| Skill XP | 5 times | 1 time |
| First 20 levels | up to 4 times faster | normal |
| [Level needed](hardcore.md#gates) for gear and ore | no | yes |
| [Failed crafts and smaller yields](hardcore.md#results) | no | yes |
| [Inventory weight](hardcore.md#weight) | no | yes |

New servers start with `standard`. To switch:

```
/lifepath config set general.profile hardcore
```

This rewrites the settings that differ between the two. After it you can still change each one by itself.

## Then, common wishes { #recipes }

| You want | Command |
|---|---|
| Players may change species | `/lifepath config set selection.species_change everyone` |
| It costs 30 levels | `/lifepath config set selection.change_cost_levels 30` |
| Skills only, no species | `/lifepath config set selection.species_enabled false` |
| Species, but no specializations | `/lifepath config set selection.specializations_enabled false` |
| No Goliath | `/lifepath config add selection.disabled_species lifepath:goliath` |
| No Music skill | `/lifepath config add skills.disabled_skills lifepath:music` |
| No vampires or werewolves | `/lifepath config add abilities.disabled_conditions *` |
| No teleporting | `/lifepath config add abilities.disabled_abilities lifepath:enderian_blink` |
| Slower levelling | `/lifepath config set skills.global_xp_multiplier 2` |
| Skills never fade | `/lifepath config set decay.enabled false` |
| No vein mining | `/lifepath config set skills.vein_mining_enabled false` |
| Longer cooldowns | `/lifepath config set abilities.cooldown_multiplier 2` |

Switching something off deletes nothing. Players get it back when you switch it on again.

## How the commands work { #config }

| Command | What it does |
|---|---|
| `/lifepath config` | lists all files, and what you changed |
| `/lifepath config list skills` | shows one file with its values |
| `/lifepath config get decay.grace_hours` | explains one setting |
| `/lifepath config set <file.key> <value>` | changes it, now |
| `/lifepath config reset <file.key>` | goes back to the default |
| `/lifepath config add <file.key> <entry>` | adds to a list |
| `/lifepath config remove <file.key> <entry>` | takes out of a list |

A change works at once and is saved. If you like files better, edit `config/lifepath/<file>.toml` and run `/lifepath reload`.

All settings are on the [settings page](settings.md). Staff who are not operators can get single commands through [permissions](commands.md#permissions).

## Updating { #updating }

Stop the server, replace the file in `mods`, start it again, and tell players to update too. Worlds and characters carry over. Back up before every update.
