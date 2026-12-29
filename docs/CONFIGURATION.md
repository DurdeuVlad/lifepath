# Lifepath settings

For server admins and modpack makers. Every number and switch below can be
changed without touching the mod or restarting the server.

There are two ways, and they edit the same files:

- **Files**: `config/lifepath/<name>.toml` on the server. Run
  `/lifepath reload` after an edit.
- **Commands**: `/lifepath config`, in the game, from the console or from a
  command block. A change applies at once and is written to its file, so it
  survives a restart.

What the content itself does (which species exist, what an ability does, how
much XP an ore gives, which level a pickaxe needs) is datapack data, see
[DATAPACK_API.md](DATAPACK_API.md).

## Commands

They need operator level 2, or the permission `lifepath.config` from a mod
like LuckPerms. A key is the file name, a dot and the key.

| Command | What it does |
|---|---|
| `/lifepath config` | Lists the files and how many settings differ from the default. |
| `/lifepath config list skills` | Lists one file with its values. Changed ones are yellow. Click a line to edit it, point at it to read what it does. |
| `/lifepath config get skills.global_xp_multiplier` | One setting: value, meaning, allowed values, default. |
| `/lifepath config set skills.global_xp_multiplier 2` | Changes it. |
| `/lifepath config reset skills.global_xp_multiplier` | Puts the default back. |
| `/lifepath config add selection.disabled_species lifepath:goliath` | Adds an entry to a list. |
| `/lifepath config remove selection.disabled_species lifepath:goliath` | Takes it out again. |

## Good to know

- **Lists of ids** (`disabled_species` and the like) take ids such as
  `lifepath:human`. `*` stands for anything: `*` alone is everything,
  `lifepath:skill_*` is every skill perk. Without a namespace, `lifepath:` is
  meant.
- **Switching something off never deletes anything.** Players keep their
  species, levels and perks in their saved character, and get them back when
  you switch it on again.
- **A wrong value** goes back to its default, with a warning in the log. A file
  that can't be read is renamed to `<name>.toml.invalid` and written anew.
- **An unknown key** is ignored, with a warning in the log.
- **Modpacks**: put the files you changed in the pack's `config/lifepath/`.
  Keys you leave out get their default.

## `general.toml`

| Key | Default | Allowed | What it does |
|---|---|---|---|
| `profile` | `standard` | standard, hardcore | Rule set. standard only ever rewards skill and fits any modpack. hardcore adds penalties for low skill: level gates on gear, ores and crafting, failed crafts, smaller yields, inventory weight and slower XP. Changing this rewrites every setting that differs between the two; edit single settings afterwards to mix them. |
| `profile_applied` | `standard` | written by the mod | Written by the mod, do not edit: the profile the files match now. |
| `debug_logging` | `false` | true, false | Write details about abilities to the log. The LIFEPATH_DEBUG environment variable also turns this on. |

### Profiles

Changing `profile` rewrites the settings that differ between the two rule
sets. Edit single settings afterwards to mix them.

| Setting | `standard` | `hardcore` |
|---|---|---|
| `gates.toml` `enabled` | `false` | `true` |
| `skills.toml` `global_xp_multiplier` | `5.0` | `1.0` |
| `skills.toml` `early_level_boost` | `4.0` | `1.0` |
| `skills.toml` `outcome_penalties` | `false` | `true` |
| `skills.toml` `quality_stamps` | `gear` | `all` |
| `encumbrance.toml` `enabled` | `false` | `true` |

An install whose `general.toml` has no `profile` line (1.1.x and older) is set
to `hardcore` on first start, so its rules don't change. **Modpacks that want
level gates should ship `general.toml` with `profile = "hardcore"`.**

## `selection.toml`

Which species and specializations players can pick, and who may change them
later. Admins can always set both with `/lifepath species set` and
`/lifepath specialization set`.

| Key | Default | Allowed | What it does |
|---|---|---|---|
| `species_enabled` | `true` | true, false | Species as a whole. false: nobody picks one, and species that players already have do nothing until this is true again. |
| `specializations_enabled` | `true` | true, false | Specializations as a whole. false: nobody picks one, and those that players already have give no bonuses until this is true again. Levels and aptitudes they already gave stay. |
| `disabled_species` | `[]` | a list of ids | Species nobody can pick. Players who already have one keep it. List of ids such as "lifepath:human", with * as a wildcard; without a namespace, lifepath is meant. |
| `disabled_specializations` | `[]` | a list of ids | Specializations nobody can pick. Players who already have one keep it. List of ids such as "lifepath:human", with * as a wildcard; without a namespace, lifepath is meant. |
| `species_change` | `operators` | nobody, operators, everyone | Who may pick another species after the first one. operators also means the player in a single player world, and anybody with the permission lifepath.respec. |
| `specialization_change` | `nobody` | nobody, operators, everyone | Who may pick another specialization after the first one. The new one gives no starting levels, and takes back the aptitudes and protected floors of the old one. |
| `change_cooldown_hours` | `24.0` | 0 to 87600 | Real hours a player waits between two picks when a change is allowed to everyone. Species and specialization count apart. Operators never wait. |
| `change_cost_levels` | `0` | whole number 0 to 10000 | Vanilla experience levels a player pays for a change when it is allowed to everyone. The first pick and operators are free. |

## `skills.toml`

| Key | Default | Allowed | What it does |
|---|---|---|---|
| `band_untrained` | `0` | whole number only 0 | First level of the Untrained rank: must stay 0. |
| `band_novice` | `1` | whole number 1 to 100 | First level of the Novice rank. |
| `band_apprentice` | `20` | whole number 1 to 100 | First level of the Apprentice rank. |
| `band_skilled` | `40` | whole number 1 to 100 | First level of the Skilled rank. |
| `band_expert` | `60` | whole number 1 to 100 | First level of the Expert rank. |
| `band_master` | `80` | whole number 1 to 100 | First level of the Master rank. |
| `band_legendary` | `95` | whole number 1 to 100 | First level of the Legendary rank. |
| `disabled_skills` | `[]` | a list of ids | Skills that are switched off: hidden, no XP, no perks, no level gates and no effect on results. Levels are kept for when the skill comes back. List of ids such as "lifepath:human", with * as a wildcard; without a namespace, lifepath is meant. |
| `global_xp_multiplier` | `5.0` (hardcore `1.0`) | 0 to 1000 | Multiplies the XP of every skill. 0 stops all XP. |
| `early_level_boost` | `4.0` (hardcore `1.0`) | 1 to 100 | XP multiplier at level 0. It fades out evenly until the level in early_level_boost_until, so the first levels of every skill come quickly. 1 turns it off. |
| `early_level_boost_until` | `20` | whole number 1 to 100 | Level at which early_level_boost has faded out. |
| `mining_xp_multiplier` | `1.0` | 0 to 1000 | Multiplies the XP of the mining skill. 0 stops it. |
| `farming_xp_multiplier` | `1.0` | 0 to 1000 | Multiplies the XP of the farming skill. 0 stops it. |
| `smithing_xp_multiplier` | `1.0` | 0 to 1000 | Multiplies the XP of the smithing skill. 0 stops it. |
| `fishing_xp_multiplier` | `1.0` | 0 to 1000 | Multiplies the XP of the fishing skill. 0 stops it. |
| `foraging_xp_multiplier` | `1.0` | 0 to 1000 | Multiplies the XP of the foraging skill. 0 stops it. |
| `engineering_xp_multiplier` | `1.0` | 0 to 1000 | Multiplies the XP of the engineering skill. 0 stops it. |
| `archery_xp_multiplier` | `1.0` | 0 to 1000 | Multiplies the XP of the archery skill. 0 stops it. |
| `athletics_xp_multiplier` | `1.0` | 0 to 1000 | Multiplies the XP of the athletics skill. 0 stops it. |
| `brewing_xp_multiplier` | `1.0` | 0 to 1000 | Multiplies the XP of the brewing skill. 0 stops it. |
| `construction_xp_multiplier` | `1.0` | 0 to 1000 | Multiplies the XP of the construction skill. 0 stops it. |
| `cooking_xp_multiplier` | `1.0` | 0 to 1000 | Multiplies the XP of the cooking skill. 0 stops it. |
| `defence_xp_multiplier` | `1.0` | 0 to 1000 | Multiplies the XP of the defence skill. 0 stops it. |
| `diagnosis_xp_multiplier` | `1.0` | 0 to 1000 | Multiplies the XP of the diagnosis skill. 0 stops it. |
| `hunting_xp_multiplier` | `1.0` | 0 to 1000 | Multiplies the XP of the hunting skill. 0 stops it. |
| `husbandry_xp_multiplier` | `1.0` | 0 to 1000 | Multiplies the XP of the husbandry skill. 0 stops it. |
| `music_xp_multiplier` | `1.0` | 0 to 1000 | Multiplies the XP of the music skill. 0 stops it. |
| `performance_xp_multiplier` | `1.0` | 0 to 1000 | Multiplies the XP of the performance skill. 0 stops it. |
| `scholarship_xp_multiplier` | `1.0` | 0 to 1000 | Multiplies the XP of the scholarship skill. 0 stops it. |
| `treatment_xp_multiplier` | `1.0` | 0 to 1000 | Multiplies the XP of the treatment skill. 0 stops it. |
| `woodcutting_xp_multiplier` | `1.0` | 0 to 1000 | Multiplies the XP of the woodcutting skill. 0 stops it. |
| `aptitude_d_xp_multiplier` | `0.7` | 0 to 100 | XP multiplier for aptitude grade D. |
| `aptitude_c_xp_multiplier` | `0.9` | 0 to 100 | XP multiplier for aptitude grade C. |
| `aptitude_b_xp_multiplier` | `1.0` | 0 to 100 | XP multiplier for aptitude grade B. |
| `aptitude_a_xp_multiplier` | `1.25` | 0 to 100 | XP multiplier for aptitude grade A. |
| `aptitude_s_xp_multiplier` | `1.5` | 0 to 100 | XP multiplier for aptitude grade S. |
| `aptitude_d_decay_multiplier` | `1.25` | 0 to 100 | Skill decay multiplier for aptitude grade D. |
| `aptitude_c_decay_multiplier` | `1.1` | 0 to 100 | Skill decay multiplier for aptitude grade C. |
| `aptitude_b_decay_multiplier` | `1.0` | 0 to 100 | Skill decay multiplier for aptitude grade B. |
| `aptitude_a_decay_multiplier` | `0.8` | 0 to 100 | Skill decay multiplier for aptitude grade A. |
| `aptitude_s_decay_multiplier` | `0.6` | 0 to 100 | Skill decay multiplier for aptitude grade S. |
| `unmapped_sources_award_xp` | `true` | true, false | true: things without their own entry in an xp_source file give the base_xp of that file. false: only listed things give XP. |
| `outcome_scaling_enabled` | `true` | true, false | Skill changes results: amounts, quality, anvil cost. false: all results are vanilla. |
| `outcome_penalties` | `false` (hardcore `true`) | true, false | false: low skill never makes a result worse than vanilla: no failed crafts, no reduced yields, no extra anvil cost and no crude or poor quality. High-skill bonuses still apply. |
| `quality_stamps` | `gear` (hardcore `all`) | off, gear, all | Which items carry a quality and crafter line: off, gear (only items that don't stack) or all. With all, the same ore or food from two players no longer stacks together. |
| `vein_mining_enabled` | `true` | true, false | Skilled miners break connected ores together. |
| `vein_mining_when` | `standing` | standing, sneaking, always | When a break takes the whole vein: standing (sneaking mines a single block), sneaking (only while sneaking) or always. |
| `vein_mining_sizes` | `[20:4, 40:8, 60:16, 80:32]` | a list of level:blocks, level 0 to 100, blocks 0 to 256 | Extra ores one break takes, by Mining level. "20:4" means up to 4 more from level 20 on. |
| `outcome_max_failure_chance` | `0.5` | 0 to 1 | Highest chance of a failed craft, whatever a datapack asks for. |
| `outcome_min_count_mult` | `0.25` | 0 to 100 | Lowest multiplier for the amount of a result. |
| `outcome_max_count_mult` | `2.0` | 0 to 100 | Highest multiplier for the amount of a result. |

A skill that a datapack adds gets its own multiplier the same way: add
`<skill>_xp_multiplier = 2.0` for a skill named `<skill>`, or use
`/lifepath config set skills.<skill>_xp_multiplier 2`.

## `gates.toml`

The required levels are datapack data: `gate/*.json`, and `material_gates` in
`outcome_rule/*.json`.

| Key | Default | Allowed | What it does |
|---|---|---|---|
| `enabled` | `false` (hardcore `true`) | true, false | Level gates: gear, ores and crafts that need a skill level first. The levels are datapack data (gate/*.json, and material_gates in outcome_rule/*.json). |
| `break` | `true` | true, false | Gate block breaking (slower mining, never a full stop). |
| `use` | `true` | true, false | Gate using and right-click-equipping items. |
| `attack` | `true` | true, false | Gate weapon damage. |
| `equip` | `true` | true, false | Gate armour slots. |
| `interact` | `true` | true, false | Gate interacting with some animals. |
| `craft` | `true` | true, false | Gate crafting and forging tiered gear. |
| `level_multiplier` | `1.0` | 0 to 2 | Scales every required level. 0.5 halves them. |
| `low_level_mining_speed` | `0.35` | 0.01 to 1 | Mining speed on a block whose level the player lacks, as a part of normal speed. 0.35 is about a third. |
| `low_level_damage` | `1.0` | 0 to 1000 | Most damage a hit does with a weapon whose level the player lacks. |

## `decay.toml`

A skill that was not used for `grace_hours` starts to lose levels. How fast
depends on its level: `band_N_upper` is the highest level of a band,
`band_N_rate` the levels lost per real day in it.

| Key | Default | Allowed | What it does |
|---|---|---|---|
| `enabled` | `true` | true, false | Skills that are not used for a while lose levels. |
| `grace_hours` | `48.0` | 0 to 87600 | Real hours after the last use of a skill before it starts to decay. |
| `maintenance_minutes` | `60.0` | 0 to 14400 | Minutes between two decay checks of online players. 0: only when a player logs in or uses the skill. |
| `band_1_upper` | `25` | whole number 0 to 100 | Highest level of decay band 1. |
| `band_1_rate` | `0.0` | 0 to 100 | Levels lost per real day inside decay band 1. |
| `band_2_upper` | `50` | whole number 0 to 100 | Highest level of decay band 2. |
| `band_2_rate` | `0.05` | 0 to 100 | Levels lost per real day inside decay band 2. |
| `band_3_upper` | `75` | whole number 0 to 100 | Highest level of decay band 3. |
| `band_3_rate` | `0.1` | 0 to 100 | Levels lost per real day inside decay band 3. |
| `band_4_upper` | `90` | whole number 0 to 100 | Highest level of decay band 4. |
| `band_4_rate` | `0.2` | 0 to 100 | Levels lost per real day inside decay band 4. |
| `band_5_upper` | `100` | whole number 0 to 100 | Highest level of decay band 5. |
| `band_5_rate` | `0.35` | 0 to 100 | Levels lost per real day inside decay band 5. |
| `max_level_xp_buffer` | `true` | true, false | XP earned beyond the highest level is used up by decay before the level drops. It only delays the loss. |
| `max_level_xp_buffer_drain` | `1.0` | above 0, up to 100 | How fast decay uses up that extra XP. 2.0 is twice as fast. |
| `breadth_enabled` | `true` | true, false | Many trained skills decay faster: each skill at or above breadth_threshold speeds up the decay of your other skills. Skills of your specialization don't count. |
| `breadth_threshold` | `25` | whole number 0 to 100 | Skills at or above this level count for breadth_per_skill. |
| `breadth_per_skill` | `0.2` | 0 to 100 | Extra decay for each counted skill. 0.20 is 20 percent. |
| `breadth_cap` | `1.5` | 0 to 100 | Highest extra decay from the number of skills. 1.5 is 150 percent. |
| `breadth_generalist_discount` | `0.5` | 0 up to, not including, 1 | Part of that extra decay which a specialization without skills of its own (Wanderer) is spared. |

## `abilities.toml`

| Key | Default | Allowed | What it does |
|---|---|---|---|
| `enabled` | `true` | true, false | Abilities as a whole. false: no passives, no ability key, no damage changes. |
| `disabled_abilities` | `[]` | a list of ids | Abilities and skill perks that nobody has while they are listed. "lifepath:enderian_blink" is one ability, "skill_*" is every skill perk. List of ids such as "lifepath:human", with * as a wildcard; without a namespace, lifepath is meant. |
| `disabled_conditions` | `[]` | a list of ids | Conditions such as lycanthropy that nobody can catch. For players who have one it does nothing while it is listed. List of ids such as "lifepath:human", with * as a wildcard; without a namespace, lifepath is meant. |
| `disabled_attunements` | `[]` | a list of ids | Attunements that nobody can gain. For players who have one it does nothing while it is listed. List of ids such as "lifepath:human", with * as a wildcard; without a namespace, lifepath is meant. |
| `passive_interval_ticks` | `20` | whole number 1 to 1200 | Ticks between two checks of passive abilities. |
| `nearby_max_radius` | `32` | whole number 1 to 64 | Highest radius in blocks for abilities that look for nearby blocks or mobs, whatever a datapack asks for. |
| `cooldown_multiplier` | `1.0` | 0 to 100 | Multiplies every ability cooldown that starts from now on. 0: no cooldowns. |
| `persist_min_seconds` | `5.0` | 0 to 3600 | Cooldowns with no more than this many seconds left are gone after logging in again. |

## `resources.toml`

| Key | Default | Allowed | What it does |
|---|---|---|---|
| `tick_interval_ticks` | `20` | whole number 1 to 1200 | Ticks between two updates of meters such as temperature. |

## `diminishing.toml`

The same action again and again (the same type on the same block, item or mob)
gives less and less XP within `window_hours`.

| Key | Default | Allowed | What it does |
|---|---|---|---|
| `enabled` | `true` | true, false | Repeating the same action over and over gives less XP. |
| `window_hours` | `4.0` | 0.0167 to 720 | Real hours in which repeats of the same action are counted. |
| `tier_1_count` | `64` | whole number 1 to 4096 | Up to this many repeats get tier_1_multiplier. |
| `tier_1_multiplier` | `1.0` | 0 to 10 | XP multiplier up to tier_1_count repeats. |
| `tier_2_count` | `256` | whole number 1 to 4096 | Up to this many repeats get tier_2_multiplier. |
| `tier_2_multiplier` | `0.5` | 0 to 10 | XP multiplier up to tier_2_count repeats. |
| `tier_3_multiplier` | `0.1` | 0 to 10 | XP multiplier above tier_2_count repeats. |
| `signature_cap` | `4096` | whole number 64 to 4096 | Most repeats remembered per action and player. |

## `diets.toml`

Changes what vampires and Undead can eat. The menus themselves are the item
tags `lifepath:vampire_foods` and `lifepath:undead_foods`; these lists come on
top. Raw meat of most mods is on both menus already, raw fish on that of the
vampires. An id without a namespace means `minecraft:`. The cures (golden apple
for vampirism, enchanted golden apple for lycanthropy) can be eaten by whoever
has the illness, whatever the menu says; a `forbidden` list still wins.

| Key | Default | Allowed | What it does |
|---|---|---|---|
| `vampire_extra_foods` | `[]` | a list of item ids such as "minecraft:beef", item tags such as "#c:foods/raw_meat", or ids with * as a wildcard such as "alexsmobs:*" | Foods that also feed players with vampirism, on top of the item tag lifepath:vampire_foods. * alone lets them eat everything. |
| `vampire_forbidden_foods` | `[]` | a list of item ids such as "minecraft:beef", item tags such as "#c:foods/raw_meat", or ids with * as a wildcard such as "alexsmobs:*" | Foods that players with vampirism can't eat, even if the tag or vampire_extra_foods has them. |
| `undead_extra_foods` | `[]` | a list of item ids such as "minecraft:beef", item tags such as "#c:foods/raw_meat", or ids with * as a wildcard such as "alexsmobs:*" | Foods that also feed the Undead species, on top of the item tag lifepath:undead_foods. * alone lets them eat everything. |
| `undead_forbidden_foods` | `[]` | a list of item ids such as "minecraft:beef", item tags such as "#c:foods/raw_meat", or ids with * as a wildcard such as "alexsmobs:*" | Foods that the Undead species can't eat, even if the tag or undead_extra_foods has them. |

## `encumbrance.toml`

| Key | Default | Allowed | What it does |
|---|---|---|---|
| `enabled` | `false` (hardcore `true`) | true, false | A heavy inventory slows the player down. |
| `capacity` | `400.0` | above 0, up to 1000000 | Weight a player can carry, before the multipliers of species and specialization. |
| `default_item_weight` | `1.0` | 0 to 10000 | Weight of one item without an entry in an item_weight file. |
| `container_contents_factor` | `0.75` | 0 to 1 | Part of its contents' weight that a bundle or shulker box still has. |
| `scan_interval_ticks` | `40` | whole number 10 to 1200 | Ticks between two weight checks. Lower reacts faster and costs more. |

## `character.toml`

| Key | Default | Allowed | What it does |
|---|---|---|---|
| `flush_interval_ticks` | `6000` | whole number 200 or more | Ticks between two saves of changed characters while the server runs. Characters are always saved on disconnect and when the server stops, so this only limits what a crash can lose. |

## `client.toml`

Each player's own file. In the game: the **HUD** button on the character
screen (key O), or on NeoForge the Config button in the mod list. A modpack can
ship its own defaults here too.

| Key | Default | Allowed | What it does |
|---|---|---|---|
| `hud_enabled` | `true` | true, false | Show the Lifepath HUD (meters, cooldowns, conditions). |
| `hud_position` | `top_left` | top_left, top_right, bottom_left, bottom_right | Screen corner of the HUD. |
| `hud_scale` | `1.0` | 0.5 to 2 | Size of the HUD. |
| `hud_margin_x` | `8` | whole number 0 to 400 | Distance of the HUD from the left or right edge, to make room for other mods. |
| `hud_margin_y` | `8` | whole number 0 to 400 | Distance of the HUD from the top or bottom edge. |
| `skill_messages` | `chat` | chat, action_bar, off | Where messages about level-ups, new perks and lost levels show. |
| `onboarding_auto_open` | `true` | true, false | Open the species picker on join while no species is picked. The Choose button of the character screen works either way. |
