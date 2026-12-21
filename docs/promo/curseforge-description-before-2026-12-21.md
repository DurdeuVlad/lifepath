# Lifepath

A character progression mod for Minecraft 1.21.1. Your character is shaped by three things: your species, your specialization, and the skills you actually use.

## Species

There are 15 playable species, from amphibian to undead. Each has its own traits and signature abilities. A species sets where you start. It is not a fixed class.

## Specialization

There are 13 trades, including Blacksmith, Hunter, Scholar and Farmer. A trade gives you skill aptitude and a protected floor, so its skills cannot decay below a guaranteed level. Nothing is locked. Anyone can learn anything, and a specialization only makes some paths faster.

## Skills

There are 13 skills, and they level by use. Mining ores raises Mining. Cooking meals raises Cooking. Skill milestones unlock abilities, such as an Iceborn's frost or a Phoenix's rebirth. 79 abilities ship with the mod.

## Decay

Skills only fade if you ignore them:

*   Nothing below level 25 ever decays.
*   Decay starts only after an inactivity grace period.
*   Your specialization protects a floor you will not fall under.

## In game

*   A character screen for species, specialization, traits and conditions. Every entry has an icon.
*   A skills screen with level bands and milestone progress. Click a skill for details.
*   A compact HUD with resource bars and cooldown and state icons.
*   Progression is controlled by the server. It is safe on dedicated servers, survives death, and works in singleplayer.

## Install

*   Minecraft 1.21.1.
*   NeoForge 21.1 or newer (main loader): use `lifepath-<ver>-neoforge.jar`.
*   Fabric 0.16.10 or newer (secondary): use `lifepath-<ver>-fabric.jar` with Fabric API 0.116.0 or newer.
*   Put Lifepath in `mods` on both client and server. The server holds character state.
*   Java 21.

## Compatibility

Lifepath is standalone. It does not need Origins or any other progression mod, and it does not change vanilla progression. It is meant to sit under content mods. An adapter for Overgeared-style smithing is included in the jar. When a compatible mod is present, forged-output crafting gives Smithing XP. This was tested live with Overgeared on NeoForge 1.21.1. On Fabric the adapter stays off because Overgeared has no Fabric 1.21.1 build. The project repo lists the exact compatibility state.

## First minutes

1.  Open the character screen. The default key is `C`, and the Controls menu lists both Lifepath keys.
2.  Pick a species with `/lifepath species choose`. Tab-completion lists the species, and its description prints when you pick.
3.  A server admin assigns specializations with `/lifepath specialization set`. In singleplayer with cheats you can set your own.
4.  Play. Watch the skills screen fill in. Press the ability key (default `G`) to use an active ability. Click an ability row on the character screen to choose which one.

## Status

Close to 1.0. The mod is feature-complete and in release-candidate testing. Content and UI are final for 1.0, but balance may still change. Report issues on the GitHub tracker: [https://github.com/DurdeuVlad/lifepath/issues](https://github.com/DurdeuVlad/lifepath/issues)

***

Found a bug, or have an idea for this mod? Tell us in the [Dwurdy Workshop Discord](https://discord.gg/JEEffxDDMW), where we maintain it. Developers, testers, 3D modellers and 2D artists are welcome, and any help is appreciated.

We also maintain: [Create: Contour](https://www.curseforge.com/minecraft/mc-mods/create-contour), [Dawnmine](https://www.curseforge.com/minecraft/mc-mods/dawnmine), [Dungeon World](https://www.curseforge.com/minecraft/mc-mods/dungeon-world), [Dwurdy Sharks](https://www.curseforge.com/minecraft/mc-mods/dwurdy-sharks), [Gatehouse](https://www.curseforge.com/minecraft/mc-mods/gatehousemc), [HeapHammer](https://www.curseforge.com/minecraft/mc-mods/heaphammer), [ItemGraph](https://www.curseforge.com/minecraft/mc-mods/itemgraph), [Straja](https://www.curseforge.com/minecraft/mc-mods/straja).

<!-- Old CurseForge summary: Pick a species and a starting focus, then level 13 skills by using them. Skills only decay once you stop using them. -->
<!-- Old gallery (kept on CurseForge, unfeatured after the revamp): 01-species-selection, 02-specialization-selection, 03-character-screen, 04-skills-screen, 05-skill-detail, 06-ability-frost-walk, 08-hud-cooldown (x2), from art/release-gallery (1.0.0-beta.1). -->
