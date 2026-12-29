---
title: Getting started
description: Install Lifepath, pick a species and a trade, and learn the three keys.
keywords: [install, download, begin, keys, keybind, controls, screen, hud, fabric, forge, neoforge]
---

{{ picture("start", "A Human and a Dwarf set out together. Your species changes your size, your strengths and your food.", "A player in red and a shorter player carrying a pickaxe walk beside a lake.") }}

## Install { #install }

1. Install the loader for your Minecraft version.
2. Download the file for that loader from [CurseForge](https://www.curseforge.com/minecraft/mc-mods/lifepath/files).
3. Put it in the `mods` folder.

| Minecraft | Loader | Also needed |
|---|---|---|
| 1.21.1 | NeoForge 21.1 or newer | nothing |
| 1.21.1 | Fabric Loader 0.16.10 or newer | [Fabric API](https://www.curseforge.com/minecraft/mc-mods/fabric-api) 0.116.0 or newer |
| 1.20.1 | Forge | nothing |
| 1.20.1 | Fabric | Fabric API |

To play on a server, **both you and the server need the mod, in the same version**.

This wiki describes version {{ version() }}. Both Minecraft versions have the same species, skills and numbers.

## Your first minutes { #first }

1. **Join a world.** The species picker opens by itself. Click a card to read what it gives you and what it costs, then **Confirm**. Not sure? [Human](species/human.md) has no weaknesses and [Dwarf](species/dwarf.md) is hard to kill.
2. **Pick a specialization.** It makes one skill start at level 20 and grow faster. It locks nothing: you can still level every skill. [Compare all 17](specializations.md).
3. **Play.** Mine and Mining goes up. Kill something and Athletics goes up. Every ten levels bring two perks.

!!! warning "Choose with care on a server"
    By default, only an admin can change your species or specialization later. In single player you can change your species whenever you like, but not your specialization. [Details](guides/change-species.md)

{{ shot("07-species", "The species picker") }}

## Three keys { #keys }

| Key | What it does |
|---|---|
| <kbd>O</kbd> | opens your character screen |
| <kbd>G</kbd> | uses your ability |
| <kbd>H</kbd> | switches to your next ability, if you have more than one |

Change them in **Options > Controls > Key Binds**, under **Lifepath**. If a key does nothing, another mod may be using it: Minecraft shows clashing keys in red there.

## The character screen { #character }

Press <kbd>O</kbd>. You see your species, your specialization, your conditions, your attunements and every ability you own. Point at an ability to read it. Click one to put it on <kbd>G</kbd>.

- **Skills** lists all 20 skills. Click a skill to see its next perk and how to raise it.
- **View Species** opens the picker again.
- **HUD** moves, scales or hides what Lifepath draws on your screen.

{{ shot("18-character", "The character screen") }}

{{ shot("15-milestones", "One skill, with the perks to come") }}
