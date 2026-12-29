---
title: Commands and permissions
description: Every /lifepath command, and the permission that allows it.
keywords: [commands, permission, luckperms, op, admin, reset player, give species, set level, unlock]
---

Players never need a command. Admins need operator level 2, or the permission in the second table. All commands work in the game, from the console and in command blocks.

Every id starts with `lifepath:`, such as `lifepath:dwarf` or `lifepath:mining`. Press <kbd>Tab</kbd> to complete them.

## Most used { #common }

| You want to | Command |
|---|---|
| Give a player a species | `/lifepath species set <player> lifepath:dwarf` |
| Unlock a secret species | `/lifepath unlock add <player> lifepath:phoenix_contract` |
| Give an attunement | `/lifepath attunement add <player> lifepath:air` |
| Cure a vampire | `/lifepath condition remove <player> lifepath:vampirism` |
| Set a skill level | `/lifepath debug skill <player> lifepath:mining set 50` |
| Start a player over | `/lifepath character reset <player> confirm` |

The three unlock ids are `phoenix_contract` for Phoenix, `phantom_touch` for Phantom and `celestial_blessing` for Celestial.

## All commands { #all }

Write `/lifepath` in front of each of these.

| Command | What it does |
|---|---|
| `help` | lists the commands (everyone may use it) |
| `version` | shows the version (everyone may use it) |
| `reload` | reads settings and datapack content again, and reports errors |
| `config ...` | reads and changes [settings](index.md#config) |
| `character inspect <player>` | shows everything about a character |
| `character reset <player> confirm` | wipes a character. It cannot be undone |
| `character resetall confirm` | wipes **every** character. It cannot be undone |
| `species get <player>` | shows the species |
| `species set <player> <id>` | sets it, even a secret one that is not unlocked |
| `specialization get <player>` | shows the specialization |
| `specialization set <player> <id>` | sets it |
| `specialization clear <player>` | removes it, so the player can pick again |
| `morph get <player>` | shows the animal form of an Anima |
| `morph set <player> <form>` | sets it, for example `lifepath:wolf` |
| `morph clear <player>` | removes it |
| `condition get <player>` | shows conditions and their stage |
| `condition add <player> <id>` | gives a condition |
| `condition remove <player> <id>` | cures it |
| `condition stage <player> <id> <number>` | sets the stage. 0 is the first |
| `attunement get <player>` | shows attunements |
| `attunement add <player> <id>` | gives one |
| `attunement remove <player> <id>` | takes it away |
| `unlock get <player>` | shows unlocks |
| `unlock add <player> <id>` | unlocks a secret species |
| `unlock remove <player> <id>` | locks it again |
| `cooldown clear <player> [ability]` | ends one cooldown, or all |
| `debug character <player>` | long report, for finding problems |
| `debug ability <player> <ability>` | why an ability does or does not work |
| `debug skill <player> <skill>` | level, XP and decay of one skill |
| `debug skill <player> <skill> set <level>` | sets the level |

## Permissions { #permissions }

With LuckPerms or a similar mod you can give single commands to staff who are not operators.

| Permission | Allows |
|---|---|
| `lifepath.config` | `/lifepath config`, every setting |
| `lifepath.reload` | `/lifepath reload` |
| `lifepath.character` | `/lifepath character` |
| `lifepath.species` | `/lifepath species` |
| `lifepath.specialization` | `/lifepath specialization` |
| `lifepath.morph` | `/lifepath morph` |
| `lifepath.condition` | `/lifepath condition` |
| `lifepath.attunement` | `/lifepath attunement` |
| `lifepath.unlock` | `/lifepath unlock` |
| `lifepath.cooldown` | `/lifepath cooldown` |
| `lifepath.debug` | `/lifepath debug` |
| `lifepath.respec` | changing species in the picker, free and without waiting. Specialization too, if `selection.specialization_change` is `operators` or `everyone` |
