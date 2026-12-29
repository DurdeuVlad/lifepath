![Lifepath](https://media.forgecdn.net/attachments/2448/988/banner-png.png)

**Lifepath gives every player a character: a species, a trade and 20 skills that grow only by doing the thing.** Mine to raise Mining, cook to raise Cooking, take hits to raise Defence. Mastery brings milestone perks and better crafting. Works in singleplayer, on servers and in any modpack, with nothing else installed.

Most skill mods add levels on top of a game you already play. Lifepath changes who your players are: a Dragonborn who shrugs off fire but suffers in the cold, a Dwarf who mines faster in the dark, an Anima who turns into a wolf, a Phoenix who comes back from death. On a server, players specialize, so players trade.

## Pick who you are

| | |
|---|---|
| **15 species** | Amphibian, Anima, Automaton, Dragonborn, Dwarf, Enderian, Goliath, Hellborn, Human, Iceborn, Sylvian and Undead are open from the start. Each has real strengths, real weaknesses and active abilities. |
| **3 secret species** | Phoenix opens when you offer a Totem of Undying. Phantom opens when you enter the End (or, rarely, after fighting phantoms). Celestial is granted only by an admin. |
| **17 specializations** | Alchemist, Bard, Blacksmith, Builder, Cook, Engineer, Farmer, Fisherman, Forester, Herbalist, Medic, Miner, Rancher, Scholar, Soldier, Tavernkeep, Wanderer. A trade is a head start, not a lock: its skills grow faster and never decay below a floor. |
| **A picker, not a command** | The species picker opens on first join. Click a card to read exactly what it gives and what it costs, then confirm. |

## Species that change how you play

- **Dragonborn:** fire can't hurt you and feeds your molten core; freezing hurts half again as much. Your breath is a cone of flame.
- **Phoenix:** take to the air, set it on fire, and rise again after death, weakened for two minutes while the flame returns.
- **Iceborn:** a body temperature meter. Frost keeps you sharp and heals you; heat and lava drag you down. Flash Freeze locks the mobs around you and turns water to ice under your feet.
- **Anima:** shift into a wolf, fox, cat, rabbit, goat, panda, polar bear or sheep. Animals never hunt you.
- **Goliath:** a bigger frame, harder hits and a war cry. Arrows find you more easily.
- **Undead and Automaton:** different diets. Undead eat only raw or rotten meat, from other mods too, and walk among undead mobs unharmed; Automatons eat iron and don't drown, but water stiffens their joints.
- **Hellborn, Sylvian, Dwarf, Enderian, Amphibian:** piglins treat Hellborn as kin, forests strengthen Sylvians, darkness speeds a Dwarf's hands, Enderians blink where they look, Amphibians breathe underwater.

On top of a species, players can catch **conditions** and earn **attunements**:

- **Vampirism** from a bloodsucker's bite: feed on kills, burn in daylight, three stages. A golden apple cures it.
- **Lycanthropy** from a wolf's bite: power at night, strongest in its last, feral stage. An enchanted golden apple cures it.
- **Attunements:** Air (release a phantom membrane), Earth (a rare reward for mining long enough) and Lightning (a lightning strike can bond you to the storm; after that lightning no longer hurts you).

## Pick your rules

| | Standard (default) | Hardcore |
|---|---|---|
| **Idea** | Skill only ever rewards you | Low skill also costs you |
| **Level gates on gear, ores and crafting** | Off | On |
| **Failed crafts, smaller yields, inventory weight** | Off | On |
| **Skill XP** | 5x, with an extra boost for the first 20 levels | 1x |

One line in `config/lifepath/general.toml` switches between them, and every rule can also be set on its own.

## Make it your own

Every rule can be changed without touching the mod: in the files in `config/lifepath/`, or with `/lifepath config` in the game or from the console. A change applies at once and is saved.

| You want | Command |
|---|---|
| **Species, but no trades** | `/lifepath config set selection.specializations_enabled false` |
| **Skills only, no species** | `/lifepath config set selection.species_enabled false` |
| **One species gone from the picker** | `/lifepath config add selection.disabled_species lifepath:goliath` |
| **A skill switched off** | `/lifepath config add skills.disabled_skills lifepath:music` |
| **No vampires or werewolves** | `/lifepath config add abilities.disabled_conditions *` |
| **Players may change species, for 30 levels** | `/lifepath config set selection.species_change everyone`, then `/lifepath config set selection.change_cost_levels 30` |
| **Slower or faster levelling** | `/lifepath config set skills.global_xp_multiplier 2` |
| **Vein mining only while sneaking** | `/lifepath config set skills.vein_mining_when sneaking` |

Switching something off never deletes a player's progress. All settings are explained in the [settings guide](https://github.com/DurdeuVlad/lifepath/blob/main/docs/CONFIGURATION.md). Players move, resize or hide the HUD with the HUD button on the character screen.

## 20 skills, levelled by doing

Archery, Athletics, Brewing, Construction, Cooking, Defence, Diagnosis, Engineering, Farming, Fishing, Foraging, Hunting, Husbandry, Mining, Music, Performance, Scholarship, Smithing, Treatment, Woodcutting.

- **A milestone every 10 levels** on every skill, with a named perk. 440 skill perks in total.
- **Every skill works in plain Minecraft.** Raise Treatment by healing pets, golems and friends, Diagnosis with a spyglass, Music with note blocks, discs and goat horns, Performance with fireworks or a crowd.
- **Vein mining** from Mining 20: connected ores break together, 4 to 32 at once. Sneak to mine one block. Servers can change the sizes or switch it off.
- **Hardcore gates every 10 levels:** ore tiers, armor, weapons, bows and tools need skill. Under-levelled ores mine slowly and under-levelled weapons hit at fist level. Diamond armor needs Defence 50. Gates never lock doors or chests.
- **A skills screen** with each skill's roadmap: what you have now, what the next milestone gives, and how to raise it.
- **Quality crafting:** with Overgeared or Kaleidoscope Cookery installed, skill decides output and quality tier, and experts sign their work.

## Decay that respects your time

- Levels 0 to 25 never decay.
- A skill only starts to slip after 48 hours without use.
- Your specialization's skills have a floor they never drop below.
- At level 100, surplus XP is banked and absorbs decay first.
- A breadth tax makes off-trade mastery decay faster, so nobody maxes everything. Generalists pay half.
- Don't like decay? Turn it off in `decay.toml`.

## For modpack makers and server owners

- **37 optional integrations on NeoForge 1.21.1, 31 on Forge 1.20.1,** each active only when its mod is present: Create, Create Horsepower, Steam 'n' Rails, Farmer's Delight, Farmer's Respite, Kaleidoscope Cookery, Brewin' and Chewin', Butchery, Overgeared, TimberTales, First Aid, Icy's Better Horses, Naturalist, Hexalia, Vinery, Chipped, Map Atlases, Immersive Melodies, Cook's Collection, Romanian Delight, Woodworks and more. Their machines, crops, meals, instruments and tools feed the matching skills.
- **Everything is a datapack:** species, specializations, skills, abilities, gates, XP sources, conditions, diets, morph forms and unlocks are JSON under `data/lifepath/`. Add a species without writing Java.
- **Server-authoritative:** progress lives in the world, survives death and is safe on dedicated servers.
- **Tested in a pack:** run on a NeoForge server beside 27 mods, including Create, Create Aeronautics, Vampirism, Better Combat, Lithium and ModernFix, with memory-leak runs that show no growth from Lifepath.
- Modpacks: free to include in any modpack, public or private. No need to ask.
- **Shipping level gates in your pack?** Include `config/lifepath/general.toml` with `profile = "hardcore"`. New installs start in standard.
- **Config that can't crash you:** `config/lifepath/*.toml`, live reload with `/lifepath reload`, and a broken file falls back to defaults instead of crashing.
- **Admin commands** for settings, species, specialization, conditions, attunements, unlocks, morphs and cooldowns, each with its own permission for LuckPerms and similar mods, such as `lifepath.config`. Without one, operators can use them.
- **English and Romanian** translations.

## Controls

- **O** opens the character screen (species, trade, conditions, abilities and the skills screen).
- **G** uses your active ability.
- **H** switches to your next active ability, for species that have more than one.

All are rebindable under Controls, Lifepath.

## Requirements

- **Minecraft 1.21.1** (Java 21): NeoForge 21.1+, or Fabric Loader 0.16.10+ with Fabric API 0.116.0+
- **Minecraft 1.20.1** (Java 17): Forge 47.1.10+ (47.4.x recommended), or Fabric Loader 0.16.10+ with Fabric API 0.92.2+
- Install the same version on the server and on every client.

## Links

- Source: [github.com/DurdeuVlad/lifepath](https://github.com/DurdeuVlad/lifepath)
- Issues: [github.com/DurdeuVlad/lifepath/issues](https://github.com/DurdeuVlad/lifepath/issues)
- License: LGPL-3.0

***

Found a bug, or have an idea for this mod? Tell us in the [Dwurdy Workshop Discord](https://discord.gg/JEEffxDDMW), where we maintain it. Developers, testers, 3D modellers and 2D artists are welcome, and any help is appreciated.

We also maintain: [Create: Contour](https://www.curseforge.com/minecraft/mc-mods/create-contour), [Dawnmine](https://www.curseforge.com/minecraft/mc-mods/dawnmine), [Dungeon World](https://www.curseforge.com/minecraft/mc-mods/dungeon-world), [Dwurdy Sharks](https://www.curseforge.com/minecraft/mc-mods/dwurdy-sharks), [Gatehouse](https://www.curseforge.com/minecraft/mc-mods/gatehousemc), [HeapHammer](https://www.curseforge.com/minecraft/mc-mods/heaphammer), [ItemGraph](https://www.curseforge.com/minecraft/mc-mods/itemgraph), [Straja](https://www.curseforge.com/minecraft/mc-mods/straja).
