# Changelog

All notable changes to Lifepath, newest first. Each release ships two jars on
GitHub Releases. This branch is the Minecraft 1.20.1 line: `-forge` for Forge
47.x and `-fabric` for Fabric 0.16.x. Sections without `+mc1.20.1` were
released for Minecraft 1.21.1. SHA-256 checksums are attached to each
release.

Report bugs: <https://github.com/DurdeuVlad/lifepath/issues> — use the "Bug
report" template, include loader, version, and repro steps.

## [1.6.0+mc1.20.1] - 2026-12-30

### Fixed

- **Vampires can cure themselves again.** A vampire was refused the golden apple
  that cures vampirism, and Undead, Automaton and vampires were refused the
  enchanted golden apple that cures lycanthropy. Whoever has the illness can now
  eat its cure, whatever their diet. If you added `minecraft:golden_apple` to
  `diets.vampire_extra_foods` as a workaround, you can take it out. To keep a
  cure away from players, put it on a `forbidden` list.
- **Enderians take a quarter of the damage from their own ender pearls**, as the
  species always promised. The passive never worked.
- **Brewing XP depends on the potion.** Every bottle paid the same. Now strong
  and extended potions pay more, mundane and thick ones less, and water almost
  nothing. A splash potion pays 1.4 times and a lingering one twice the XP of
  its kind. Shift-clicking a bottle out of a brewing stand now pays the
  same XP as picking it up normally.
- **Descriptions that said something else than the ability does:** Stoneform
  (120 s cooldown, not 240), Exile from the Sky (the Nether, not the End), Pearl
  Blood (ender pearls only), Hollow Bones (falls only), Cold-Blooded and the
  Dragonborn card (50% more, not twice as much), Full Moon (every night),
  Overclock (speed and haste, not strength), Void Attunement, and the cards of
  Enderian and Hellborn.
- **The Romanian translation covers all perks, conditions and
  specializations.** About 800 texts were still English.
- `docs/ADMIN_COMMANDS.md` lists every command.

### Added

- **A chat message when you gain or lose an attunement**, for example "Gained:
  Air attunement". Until now it only appeared on the character screen, so
  players could not tell that a phantom membrane, a lightning strike or a long
  day of mining had worked. Only the server needs the update to show it. The
  Romanian text also needs the update on the player's side.
- For datapacks: `subject_multipliers` in `xp_source` files.

### Changed

- New mod logo.

## [1.5.1+mc1.20.1] - 2026-12-26

Vampires and Undead can eat raw meat from other mods. Until now they refused
almost all of it, because Lifepath asked for an item tag that most mods don't
fill. Only the server needs this update: players with 1.3.x or later can still
join.

### Fixed

- **Vampires eat raw meat and raw fish from other mods**: Naturalist, Butchery,
  Aquaculture, Tide, Goated, The Undergarden, Alex's Mobs, Alex's Caves, Ice and
  Fire, My Nether's Delight, End's Delight and every other mod that uses the
  common food tags, plus some that don't. What they eat from the base game has
  not changed.
- **Undead eat raw meat from other mods too.** Fish stays off their menu, except
  where its mod counts it as raw meat (Butchery does).

### Changed

- **Undead eat raw beef, pork, mutton, chicken and rabbit on every loader.**
  Until now that depended on which other mods were installed. To go back, add the
  ones you don't want to `diets.undead_forbidden_foods`.
- The Undead description in the species picker says "raw and rotten meat"
  instead of "necrotic flesh".

### Added

- **Four lists to change these menus without a datapack**, in
  `config/lifepath/diets.toml` or with `/lifepath config`:
  `vampire_extra_foods`, `vampire_forbidden_foods`, `undead_extra_foods` and
  `undead_forbidden_foods`. They take items, item tags and `*`, for example
  `/lifepath config add diets.undead_extra_foods #forge:raw_fishes`
  (on Fabric `#c:foods/raw_fishes`).
- For datapacks: the item tags `lifepath:vampire_foods` and
  `lifepath:raw_meats`, next to the existing `lifepath:undead_foods`.

## [1.5.0+mc1.20.1] - 2026-12-26

Other mods can now work with Lifepath. The first one is Dwurdy's StoryNPCs for
Forge: from version 1.6.2 on, a character can talk differently to a goliath than
to a dwarf, a quest can ask for mining level 20 and pay in skill XP, and
trainers can teach skills for a price. Only the server needs this update:
players with 1.3.x or 1.4.0 can still join.

### Added

- **A small API for other mods**, `com.dwurdy.lifepath.api.LifepathApi`: read
  a player's skill levels, species and specialization, and give skill XP or
  levels. It is the same as on Minecraft 1.21.1, is listed in `docs/API.md`
  and stays stable in all 1.x versions. Whatever you switched off in the
  settings stays off for other mods too.

## [1.4.0+mc1.20.1] - 2026-12-26

Server admins and modpack makers can now shape Lifepath without touching the
mod: switch parts of it off, let players change species, and change every
setting with a command. Nothing plays differently until you change something.
Only the server needs this update: players with 1.3.x can still join.

### Added

- **`/lifepath config`.** Read and change every setting in the game or from
  the console: `list`, `get`, `set`, `reset`, and `add` and `remove` for lists.
  A change applies at once and is saved to its file.
- **Switch things off.** Single species, specializations, skills, abilities,
  conditions and attunements (`disabled_*` lists), or species and
  specializations as a whole. Players keep their progress and get it back when
  you switch the thing on again.
- **Players can change species or specialization**, if you allow it, for a
  price in experience levels and with a waiting time (`selection.toml`).
  Operators can still change species for free, as before.
- **Vein mining settings:** on or off, while standing or sneaking, and how many
  blocks each Mining level takes.
- **More numbers in the files:** an XP multiplier for each of the 20 skills,
  the length of the early level boost, mining speed and damage below a gate,
  weight inside bundles and shulker boxes, limits on craft results, and which
  items carry a quality line.
- **A permission for each admin command** (`lifepath.config`,
  `lifepath.species` and so on) for LuckPerms and similar mods. Without one,
  operator level 2 is needed as before.
- **HUD button on the character screen:** position, size, distance from the
  edge and where level-up messages show. On Forge the same screen opens from
  the mod list.

### Changed

- `/lifepath reload` applies every setting at once, also to players who are
  online.
- Each key in the config files has a comment with its limits and default. Your
  values stay as they are.

### Fixed

- Vein mining could break a few blocks more than the level allows.
- The weight bar stayed on screen after inventory weight was switched off.

## [1.3.2+mc1.20.1] - 2026-12-25

Scrolling in the skills screens is clean now. Only the players' game needs this
update: 1.3.2 works with servers on 1.3.0.

### Fixed

- **Scrolling the skills list left cut-off text behind.** Slivers of the rows
  above and below showed at the edges of the list. It now moves by whole rows,
  so every skill you see is complete, and slow touchpad scrolling still works.
- **Skill names and levels touched the next row.** Rows have a little more room.
- **The skill page and the character page cut their lines in half while
  scrolling,** and hidden lines on the skill page still opened their tooltip
  over the title. Only complete lines show now, and only lines you can see
  have a tooltip.
- **Tooltips flashed from skill to skill while scrolling.** They wait until the
  list stands still.

### Added

- The skill page has a scroll bar when it is longer than the window.

## [1.3.0+mc1.20.1] - 2026-12-25

Lifepath 1.3.0 for Minecraft 1.20.1, on Forge and Fabric. Everything from
1.3.0 for 1.21.1 is here: all 15 species, 17 specializations, 20 skills and
every ability. **Update the client and the server together.**

- **Forge** 47.1.10 or newer (47.4.x recommended). The same file runs on
  NeoForge 47.1.x for 1.20.1.
- **Fabric** Loader 0.16.10 or newer, with Fabric API 0.92.2 or newer.
- Java 17.

### What differs from the 1.21.1 version

- Perks and species that change body size, step height, safe falls, digging
  speed or reach work the same. Minecraft 1.20.1 has no attributes for these,
  so Lifepath brings its own.
- Links to other mods use their 1.20.1 versions. Animal Husbandry, BioForge,
  Productive Farming, Romanian's Delight, Timber Tales Composting and
  Wildlore have no matching 1.20.1 version, so their links are not included.
- Forge only: skill XP from other mods' stations and animals, as on NeoForge.
- Blocks, items and mobs that 1.20.1 does not have (mace, wind charge,
  armadillo, bogged, tuff bricks) are left out of the skill lists.
- Worlds cannot be moved between Minecraft 1.20.1 and 1.21.1 with their
  characters, because Minecraft cannot open newer worlds in an older version.

## [1.3.0] - 2026-12-22

Abilities you can see, aim and trust, and first levels within minutes.
**Update the client and the server together.**

### Fixed

- **New Anima players never got to choose a specialization.** After picking an
  animal form, the picker went back to the form page with every card marked
  "Already chosen".
- **An overheated Iceborn burned forever,** also after dying. Their temperature
  now sinks back to a comfortable level by itself.
- **Area attacks hurt your own pets** and ignored the PvP setting. Dragon
  Breath, Immolate, Flare, Smite, Lightning Discharge, War Cry and Flash
  Freeze now spare pets, teammates and players who are protected from PvP.
  Kills with an ability count as yours, loot included.
- Phoenix flight no longer cuts out every two seconds, and when the flame runs
  out you glide down instead of falling.
- Changing species clears the old species' meters, cooldowns and animal shape.
  Old saves are cleaned up on the next join.
- With Pehkui installed, Dwarves and Goliaths were resized twice.
- The "ability ready" message no longer appears for passive abilities.

### New

- **The first levels come quickly.** Skill XP starts at 4 times the normal rate
  at level 0 and fades to normal by level 20. Set `early_level_boost = 1.0` in
  `skills.toml` to turn it off. The `hardcore` profile is unchanged.
- **Abilities show what they do.** Dragon Breath is a cone of flame aimed where
  you look, and the other active abilities got particles and sounds.
- **Enderians blink where they look,** up to 14 blocks and stopping at walls.
  With no room ahead they land on a random safe spot nearby.
- **Flash Freeze turns the water around you to ice.**
- **Press `H` to switch** to your next active ability.
- Using an ability with nobody in range says so, and costs nothing.
- New icons for Flash Freeze, Cool Blood, Void Step, the Flame meter, Athletics
  and Smithing.

### Easier to read

- The character screen lists abilities first and shows only the highest tier of
  each perk. `O` closes it, and Esc on the skills screen goes back to it.
- The skills screen uses the full window height and has a scrollbar.
- The species picker shows all details of the selected card.
- Your own effects no longer fill the view with particles.
- The welcome message mentions the ability key only if your species has an
  active ability.

### For datapack authors

- Abilities: `cast_actions` and `needs_target`. Targets: `harmful` and
  `cone_degrees`. Conditions: `all_of`. Actions: `radius` on `freeze_water`,
  `forward` on `random_teleport`, `shape` on `spawn_particle`, `visible` on
  `apply_effect`. See `docs/ABILITIES.md`.

### Tested

- Played in a real NeoForge client against a dedicated server.
- NeoForge dedicated server beside 27 other mods, plus a HeapHammer leak run
  and 40 player joins and leaves: nothing from Lifepath stays in memory.
- Fabric and NeoForge servers start with the release jars on every build.

## [1.2.0] - 2026-12-22

Safer saves, working perks, and a gentler default mode that fits any modpack.
**Update the client and the server together.**

### Fixed

- **Skill progress could be wiped by automation.** A Create deployer (or any
  other fake player) that acted while its owner was offline replaced the
  owner's saved character with an empty one. Fake players no longer load, earn
  or save a character.
- **Milestone perks disappeared on every relog.** They are kept now, and perks
  lost to this bug come back the next time the player joins. Trades that start
  a skill above level 10 also get the perks for those levels.
- **Ore gates did nothing on NeoForge.** Under-levelled ores broke at full
  speed. In `hardcore` they now mine slowly, as described. Set `break = false`
  in `gates.toml` to keep the old behaviour.
- Characters are saved together with the world, so a crash no longer rolls
  skills back further than the world itself.
- Vein mining asks claim and protection mods about every block it breaks, and
  mines a single block while you sneak.
- Level gates that could lock a player out of the items needed to train the
  gated skill are gone.

### New

- **Two rule sets**, chosen with `profile` in `general.toml`:
  - `standard` (new installs): skill only rewards. No level gates, no failed
    crafts, no inventory weight, and skill XP is 5 times faster.
  - `hardcore`: the 1.1.x rules. Existing installs keep these automatically.
    **Modpacks that rely on level gates should ship `profile = "hardcore"`.**
- `gates.toml` switches each kind of gate (mining, using, attacking, wearing,
  crafting, animals) and scales all required levels.
- **Every skill can be trained without other mods.** Music: note blocks, discs
  and goat horns. Performance: fireworks, or playing for an audience.
  Treatment: healing pets and golems by hand, curing zombie villagers, and
  throwing healing potions on the wounded. Diagnosis: looking at creatures
  through a spyglass.
- New settings: `quality_stamps`, `outcome_penalties` and
  `vein_mining_enabled` in `skills.toml`.

### Faster

- A skill gain sends about 8 KB to the player instead of 159 KB.
- Perks look at the surrounding blocks once instead of once per perk, and the
  work for different players is spread over different ticks.

### Tested

- NeoForge dedicated server beside 27 other mods, plus HeapHammer leak runs
  with no growth from Lifepath. The Fabric server start is checked on every
  change.

## [1.1.2] - 2026-12-21

New icons. No gameplay changes.

- All 87 ability icons are redrawn as shaded pixel art. Each ability has its own shape in its species' colours, with a corner mark for what it does: up arrow for a buff, down arrow for a drawback, plus for healing, x for immunity. Seven abilities that showed another ability's icon (Devour Iron, Compact Frame, Frostbite, Wingbeat, Rebirth Frailty, True Wings, Sun Scorned) now show their own.
- The 15 species icons are portraits (Goliath and Enderian were plain squares), and the 8 Wild Shape forms show animal faces instead of tinted spawn eggs (#231).

## [1.1.1] - 2026-11-29

Hotfix.

- Fix a client crash (NullPointerException) when right-clicking a horse with an item that is not horse gear while Icy's Better Horses is installed. The Better Horses gear and cart compat mixins now handle a null interaction result.

## [1.1.0] — 2026-10-24

Stable promotion of the verified professions milestone. Code is
identical to .1.0-beta.1\ - the feature set below was proven live
on dedicated servers running the shipped artifacts (gate A/B, decay,
integrations, XP bank). See the beta entries for the full log.

- Milestone signature perks on all 20 skills' 10-level marks
- Level-100 XP bank: surplus absorbs decay before the level slips
- Scholar integrations: Enchanting Infuser, Enchantment Library,
  XP Storage (\scholarly\ tags, craft XP, level-40 use-gate)
- TimberTales forester bridge (NeoForge)
- Dispenser-equip gate fix; localized \lifepath.gate.denied  (Romanian included)
- Known limitations unchanged from the beta line: modded
  \Bucketable\ funnels need targeted compat entries; NeoForge
  in-play client interaction is unverified (no compatible client).

## [1.1.0-beta.1] — 2026-10-23

First beta on the 1.1.0 line: the professions milestone ships as a
verified set. Game content is identical to 1.0.0-beta.14 - this tag
promotes the live-verified milestone to the minor line and adds the
test tooling used to prove it. See the beta.12-beta.14 entries below
for the full feature log; the summary is what's-in now.

### What's in

- **Milestone signature perks** - every 10-level milestone on all 20
  skills grants a concrete situational effect on top of its passive
  attribute training.
- **Level-100 XP bank** - surplus XP above the cap absorbs decay at
  curve price before the level slips. Finite delay, never immunity.
- **Scholar integrations** - Enchanting Infuser, Enchantment Library,
  and XP Storage stations/books tagged \scholarly\, craft XP wired,
  and the \scholarly_tier_arcana\ use-gate at level 40.
- **Forester integration** - TimberTales hollow logs join the log tags
  and the fell bridge fires on the real \TimberTalesEvents\ seam
  (NeoForge).
- **Gate hardening** - dispenser equips respect gear gates; denied
  actions send a localized \lifepath.gate.denied\ message (Romanian
  included, 922 keys per shipped jar).

### Verified in-game (dedicated servers, shipped jars)

- Boot: Fabric + NeoForge dedicated servers reach \Done\ with zero
  mixin errors on these exact artifacts.
- Live: gate deny/allow UX, dispenser equip A/B, slow-mining (2.83x
  crack pacing at gate), mace damage clamp (1.0 vs 6.0), milestone
  attribute pulse, bucket-pickup husbandry XP (cod + axolotl),
  XP Storage gate + real XP consumption, Enchanting Infuser gate +
  real grid craft paying scholarship XP with quality stamping,
  Enchantment Library block placement + block-entity data, and the
  full level-100 XP-bank drain/exhaustion cycle.
- TimberTales fell award is mixin-application-verified on a real
  NeoForge + TT 1.1.3 boot; in-play award needs a NeoForge client.

### Added - test tooling

- \	ools/bot\: slot-based equip (\holdslot\), inventory \slots\ dump,
  entity \interact\, and a passive crack-animation \watcher.js\ for
  mining-speed pacing measurement.

### Known limitations

- Modded \Bucketable\ implementations that invoke the helper from
  their own \mobInteract\ can't be reached through a single seam;
  Naturalist's catchables already emit \cared\ through their own
  compat mixins.
- NeoForge in-game client interaction is unproven - no compatible
  protocol client exists yet; common code is byte-identical across
  loaders and every injection resolves at apply time.

## [1.0.0-beta.14] — 2026-10-20

Hotfix: the beta.11–13 Fabric jars crash during server startup.

### Fixed

- **Dedicated-server boot crash on Fabric.** `BucketablePickupMixin`
  injected into `Bucketable.bucketMobPickup`, a static *interface*
  method — Mixin rejects injectors inside interface mixins outright,
  so the server dies during class loading on Fabric's mixin stack.
  (NeoForge's newer Mixin tolerated the declaration, which is why the
  pack-side server still booted.) The husbandry `cared` emit is now a
  caller-side `@WrapOperation` on the two vanilla call sites:
  `AbstractFish.mobInteract` (all fish + tadpoles) and
  `Axolotl.mobInteract`. Verified live on a dedicated Fabric server —
  bucket-catching a cod and an axolotl each award husbandry XP.

### Known limitations

- Modded `Bucketable` implementations that invoke the helper from
  their own `mobInteract` can't be reached through a single seam;
  Naturalist's catchables already emit `cared` through their own
  compat mixins. Further modded funnels need targeted compat entries.

## [1.0.0-beta.13] — 2026-10-20

Data audit of the milestone perk drop: several registry references were
silently no-oping in-game, the perk tuning lands, and a build-time
integrity test now guards the whole shipped ability set.

### Fixed

- **Dead registry ids resolved.** `generic.sneaking_speed` and
  `generic.sweeping_damage_ratio` moved to `player.*` in 1.21.1, and
  `luck_of_the_sea` was referenced as a mob effect where only
  `minecraft:luck` exists. Foraging, hunting, performance, and
  woodcutting passives plus the fishing luck perks pointed at ids that
  never resolved — those bonuses silently did nothing. All references
  now resolve.
- **Perk descriptions match their triggers.** "Well fed", "bright
  light", and "bloodied" conditions stay at thresholds the text actually
  promises — no situationally-labelled perks that fire nearly always.

### Changed — milestone perks

- **Athletics** jump-boost perks also add safe fall distance.
- **Foraging** Bushwhacker perks add movement efficiency; **Hunting**
  night perks add sneak speed.
- **Farming** growth pulses strengthened (up to six rolls at level 100);
  crop- and leaf-nearby detection radii widened.
- **Cooking**: `Pantry Snack IV` renamed `Pantry Snack III` — the
  series has three perks.
- **Scholarship**: `xp_book2`/`xp_book3` added to craft XP (live on
  pre-1.6 XP Storage; deprecated but still registered upstream).

### Added — build-time data guard

- **Shipped-ability integrity test.** Every shipped ability file decodes
  through the production path and every registry reference resolves
  against the vanilla registries — a typo'd id now fails the build
  instead of silently no-oping in-game.

## [1.0.0-beta.12] — 2026-10-19

Mastery now pays rent. Every ten-level milestone grants a real signature
perk on top of its passive training, level 100 keeps a bank of XP that
absorbs decay before your level slips, and the last bypasses in the gate
system are closed. Scholars get their enchanting-service mods wired in,
and the forester's TimberTales integration is code-complete.

### Added — Milestone signature perks

- **Every milestone grants a signature perk.** All 20 skills' 10-level
  milestones (10 through 100) now carry a concrete situational effect in
  addition to the existing passive attribute boosts — conditional
  abilities expressed through the ability engine (effects under the right
  conditions, utility attributes, resource interactions). The passive
  track is unchanged; the perk is the memorable part.

### Added — Level-100 XP bank

- **Surplus XP defends level 100.** Awards earned at max level now bank
  above the level threshold instead of vanishing. When decay comes for a
  capped skill, it spends the bank at the curve's price for the levels it
  would remove — the level only starts falling once the bank is empty.
  Practice keeps you sharp *and* stocked. Tunable via
  `max_level_xp_buffer` / `max_level_xp_buffer_drain` in `decay.toml`.

### Added — Scholar enchanting-service integrations

- **Enchanting Infuser, Enchantment Library, XP Storage** content joins
  the scholarship track: their stations and books are tagged `scholarly`,
  crafting them pays scholarship XP at fitting multipliers, and the
  enchanting stations sit behind the new `scholarly_tier_arcana` use-gate
  at level 40. All entries are optional — absent jars degrade gracefully.
  Enchant-completion XP (use-time, not craft-time) awaits the mod jars.

### Changed — TimberTales code-complete

- **Hollow logs are real logs now.** TimberTales' hollow log blocks join
  `minecraft:logs` (block and item tags), so chopping them pays
  woodcutting XP, matches outcome rules, and counts for log-nearby
  ability checks — plus a `lifepath:exotic_log` XP premium for the
  level-60 tier. The tree-fell bridge now respects the placed-block
  re-mine guard like vanilla breaks. Integration is code-complete
  pending the pack's NeoForge upgrade.

### Fixed — Gates and config

- **Dispensers can't dress you in gear you haven't earned.** A dispenser
  facing you could force-equip gated armour or an elytra past the equip
  gate; it now respects your level and leaves the item inside on denial.
- **Breadth-tax config actually works.** `breadth_enabled`,
  `breadth_threshold`, `breadth_per_skill`, `breadth_cap`, and
  `breadth_generalist_discount` were read but never declared in the
  `decay.toml` spec — values set there were silently ignored. Declared
  now; tuning applies.

### Localization

- **Romanian translation synced.** `lifepath.gate.denied` and the gate
  messaging now render in `ro_ro`.

## [1.0.0-beta.11] — 2026-10-18

Skill now shapes what you're **allowed to use**, not just how well you
perform. Every one of the 20 skills unlocks real capabilities at each
ten-level band — and every profession's flagship mod feeds the skill it
belongs to. The miner digs deeper veins, the soldier earns the right to
draw steel, the scholar handles the maps; nobody skips the ladder.

### Added — Skill-unlock gates

- **Capability unlocks every 10 levels, all 20 skills.** Skills gate real
  access through data-driven `data/lifepath/gate/*.json` files and new
  tier tags: mining gates ore tiers (coal at 10 → ancient debris at 80),
  defence gates weapon/armour/shield tiers, archery gates bow tiers,
  construction gates wand tiers and premium blocks, engineering gates
  Create component tiers, and every other skill gets its own ladder —
  instruments, medical kits, exotic animals, brewing stations, rods,
  scholarly tools.
- **Gates are honest, not walls.** Underlevelled ores *slow-mine* at
  35% speed — everyone can still mine, it just respects experience.
  Underlevelled weapons swing but hit like fists (enchant bonuses and
  special attack bonuses included — a mace can't cheat the cap).
  Underlevelled held items refuse to activate; underlevelled entity
  interactions and armour/elytra equip are denied. A rate-limited
  actionbar hint tells you what level unlocks it.
- **Denials are surgical.** Holding a gated axe doesn't lock you out of
  doors, chests, or buttons — only the item's own use is refused.
  Creative and spectator players are never gated, and if a character
  can't be resolved the gate fails open rather than deadlocking play.

### Changed — decay & gate tiers

- **Breadth tax is stiffer**: `breadth_per_skill` 0.15 → 0.20, so holding
  many high-level off-spec skills decays meaningfully faster.
- **Generalist specs pay half the breadth tax** (new
  `breadth_generalist_discount`, default 0.5) — Wanderer keeps its
  flexibility edge without becoming a free one-man army.
- **Vanilla crossbow unlocks at archery 20** (was 30 — it sits next to
  the bow, not the heavy crossbows).
- **First Aid plaster & bandage unlock at treatment 10** (was 20) —
  basic self-care shouldn't be a mid-level privilege.

### Fixed

- **Missing optional mods no longer break skill gates.** Tag entries
  pointing at optional-mod content were being rejected wholesale by the
  vanilla tag loader — with e.g. Hexalia absent, the *entire* tag
  (including its vanilla entries) failed to load, leaving those items
  ungated. 386 entries across 79 tag files are now optional. Verified on
  a real dedicated-server boot.
- **Schema tier list fix**: the scholar "scribe" tier referenced
  `minecraft:empty_map`, which doesn't exist as a 1.21.1 item id — the
  empty/filled maps are `minecraft:map` and `minecraft:filled_map`.
- **Early server shutdown no longer crashes** — a server that dies
  before finishing init (e.g. a port bind failure) used to hit an NPE
  in the character save flush on its way down.
- **Build guard restored**: NeoForge-only compat mixins no longer live
  in the shared `common/` source set — they're NeoForge-only code in
  the NeoForge source set, satisfying the no-loader-imports check.

### Added — Rustic Craft pack integration pass (M27)

- **Kaleidoscope Cookery deep integration**: five new take-out seams on the
  NeoForge `requiredMods`-gated `lifepath.compat.kaleidoscope` mixin config —
  wok (`takeOutProduct`), stockpot (`takeOutProduct`), steamer (`takeFood`),
  chopping board (`onTakeOut`), and shawarma spit (`onTakeCookedItem`). Every
  take is attributed to the taker and resolved through the cooking datapack,
  so KC dishes now pay Cooking XP and roll lifepath quality like FD meals.
  Mob-driven stations (millstone) intentionally emit nothing.
- **Pack-wide datapack coverage**: `lifepath:cookable_foods` now spans
  `#c:foods`/`#c:drinks`, `#kaleidoscope_cookery:meals`/`:feasts`,
  `#butchery:cooked_*`, `#brewinandchewin:fermented_drinks`, and explicit
  Romanian Delight / Cook's Collection / Cultural Delights dishes;
  `xp_source/cooking` adds feast-tier XP multipliers; `diet/herbivore` and
  `diet/blood` recognize pack meals (`#c:foods/raw_meats`, blood stew, raw
  offal); `undead_foods` covers KC dark cuisine; `item_weight` gains generic
  `#c:ingots/nuggets/raw_materials/gems/ores/dusts` entries.
- **Gate coverage for Epic Knights: Magistu's Armory** — 29 weapons per tier
  added to `smithing_tier_iron/steel/diamond/netherite/copper`, closing the
  bypass where pack-forged EK weapons (via `overgeared_epic_knights` casts or
  vanilla crafting) dodged material gates.
- **Undead coverage**: `lifepath:undead` now includes `#minecraft:undead` and
  `#minecraft:skeletons` tag refs so any mod contributing to the vanilla tags
  (e.g. Block Factory's Bosses) counts for undead slaying.
- **Domain power on the milestone curve** (vanilla viability): milestones
  Lv30+ now grant activity-relevant attributes, keeping Lv≈25 near vanilla
  parity and scaling experts into powerhouse territory — mining/woodcutting
  `player.block_break_speed` (+0.92 at Lv100), foraging half-ramp, farming
  `player.block_interaction_range`, fishing `generic.luck`, athletics
  `movement_speed`, defence `armor` + `max_health`, hunting `attack_damage`,
  engineering `player.block_interaction_range`. Output-side domains
  (cooking/smithing/brewing/scholarship) already scale through outcome bands.
- **RightClickHarvest seam** (`RightClickHarvestBridge`, NeoForge,
  mod-presence gated): RCH harvests crops without breaking the block, so
  every right-click harvest paid zero Farming XP. Subscribes reflectively to
  `AfterHarvest` → `onExternalHarvest`; farmable-gated, automation-excluded.
- **Engineering grows by building**: placing `lifepath:engineering_blocks`
  members (Create machines/rails/contraptions) emits the crafting activity
  for the placed block id, paying `xp_source/engineering` per_subject rates.
  Machine/contraption output still pays nothing (FakePlayer-gated).
- **Spartan Weaponry coverage**: 154 `spartan_weaponry_unofficial` weapons
  mapped into material tiers (bronze folded into iron tier) so crafted and
  overgeared-forged spartan gear hits material gates.
- **Skipped by design**: armory/arsenal/weaponmaster (class-themed RPG sets
  with no material tiers — not gateable), realmrpg_skeletons (decorative
  blocks, no living entities), KC millstone (mob-bound automation).
- **Smith-scaled anvil repairs** (community request): `anvil_cost_mult` now
  applies to *repairs only* — detected as the left input returning with
  restored durability, so material repairs and same-item merges scale while
  renames and enchant combines pay vanilla price. Retuned curve: untrained
  3.0× (very expensive), apprentice 1.0× parity at ~Lv25, master/legendary
  0.30×/0.25× flooring common repairs at 1–2 XP levels.

### Changed — anti-one-man-army economy pass

- **Breadth tax on skill decay** (`decay.toml`: `breadth_enabled`,
  `breadth_threshold` 25, `breadth_per_skill` 0.15, `breadth_cap` 1.5) —
  each *non-specialization* skill at or above the threshold inflates this
  skill's decay rate by 15%, capped at +150%. A player holding six
  unrelated skills at high level pays real upkeep; a specialist's own
  skills are exempt — the tax punishes breadth, not depth.
- **Sharper low-skill outcome bands** across all crafting/gathering
  skills: untrained pays 3.0× anvil repair cost with 30% botch chance and
  0.35× output (smithing), novice 2.0× / 13% / 0.5×. Experts keep their
  edge — master/legendary repair multipliers fall to 0.30×/0.25×, landing
  common repairs at 1–2 levels, and master yields rise. Doing the work
  without the skill now *costs* you.
- **Quality gets real teeth via deps.** Stamped `lifepath:quality` tiers
  are now also written onto the owning mod's quality component
  reflectively: Overgeared `overgeared:forging_quality`
  (crude→POOR … masterwork→MASTER — real durability/speed multipliers)
  and Kaleidoscope Cookery `kaleidoscope_cookery:quality`
  (crude→POOR … masterwork→SUPERB — real food-effect scaling). Absent
  mods degrade to the lore stamp as before; no compile-time dep.
- **Material gates on the Overgeared anvil** (NeoForge): smithing
  `outcome_rule` gains `material_gates` — iron-tier output needs
  Smithing 10, steel 30, diamond 50. A **blueprint in the anvil's
  blueprint slot bypasses the level check** — blueprints become the
  tradeable chokepoint: specialists draft, customers forge.
- **Blueprint drafting is skilled work.** `blueprint_min_level: 20` on the
  smithing rule — below it, the Blueprint Workbench refuses the draft,
  so non-smiths can't self-supply the bypass.

### Fixed — live-verification follow-ups

- **Vanilla leak closure.** Material gates now also bind the vanilla
  crafting grid (`CraftingMenu.slotChangedCraftingGrid` clears denied
  results — covers click, shift-click, and pick-all) and the vanilla
  smithing table (`SmithingMenu.createResult` clears denied transform/trim
  results). Netherite joins the ladder at `smithing_tier_netherite`: 70.
- **Blueprint workbench gate actually fires.** The menu keeps no player
  reference — the check now resolves the drafter through the menu's slots
  (previously it silently found nothing and never denied).
- **Anvil output seam.** Overgeared 1.6.19 writes forged results into the
  anvil's output slot instead of dropping them — outcome scaling, quality
  stamping, and the `forging_quality` bias now inspect that slot too.
- **Denial no longer NPEs** for players with no recorded progress on the
  gated skill (treated as level 0).
- **Anvil gate fails closed.** A forge completing while its session owner
  is offline cancels gated output instead of producing it unlicensed;
  results merged into an existing output-slot stack are scaled by their
  crafted delta, not the whole stack. Deny messaging is rate-limited
  per-player instead of globally.
- **Tier tags now cover Overgeared intermediate parts** (blades, heads,
  plates) so blueprint-licensed recipes are actually gated.
- `debug open <player> <pos>` opens any container GUI (block-entity menus
  plus `BlockState.getMenuProvider` blocks like the drafting table) and
  `debug forge <pos>` fires the anvil's real craft path — admin tooling for
  autonomous verification.

### Added

- **Brewer specialization + Brewing skill** — potion take-outs from a
  brewing stand pay Brewing XP weighted by potion strength (splash >
  drinkable < lingering; strong/extended variants pay more, mundane /
  water pay scraps). Brewer starts Brewing 20 / Scholarship 15 /
  Foraging 10, aptitude A on brewing, brewing floor 30, +35% brewing XP.
  Brewing outcomes scale like other crafting skills — crude early vials,
  masterwork elixirs.

### Changed

- **Level curve is now linear.** Each level costs `40 + 5·level` XP (was a
  growing ~8%/level ramp): level 20→21 drops from 325 → 145 XP, total to
  100 drops ~78k → 29k. Early levels are cheap, late levels still climb.
- **Smithing XP covers all Overgeared materials.** New tier tags
  `smithing_tier_steel` (3.0 — `overgeared:steel_*` gear, steel arrows,
  `#c:forged/steel`), `smithing_tier_copper` (1.0), `smithing_tier_stone`
  (0.75); `smithing_materials` now references `#overgeared:tool_parts`,
  `heated_metals`, `hot_items` and `c:ingots/nuggets/plates/*` — addon mods
  (Spartan, Epic Knights) that register into those tags are covered
  automatically. All foreign entries are `required:false`. Fixes steel
  work paying untagged base XP.

### Added

- **`conditional_bonuses` on xp_source** — player-state-gated XP
  multipliers via the ability condition vocabulary (species/faction/
  condition/season-scoped material bonuses, no Java). Ships a ×1.5
  vampire-steel forging bonus (`vampirism:vampire` faction or the
  `lifepath:vampirism` condition) — compensation for vampires' silver/gold
  allergy.
- **A milestone every 10 levels.** Each of the 13 skills now also grants a
  milestone at 10/30/50/70/90/100 — a second thematic passive line per
  skill (e.g. *Smith's Strength* I–VI, *Quick Draw*, *Riverborn*), on top of
  the existing 20/40/60/80/95 landmark abilities. 78 new ability defs.
- **Soldier specialization** — defence `a` / archery `b` / athletics `c`,
  defence floor 30, signature *Hold the Line* (Resistance I below 3 hearts).
  Covers the previously orphan combat skills — no spec touched archery or
  defence before. **Hunter** now also starts with archery 10 and `b`
  aptitude (hunters shoot things).
- **Progression transparency (UX).** The skill detail screen now shows the
  real numbers: an "At your level" odds block (yield ×, quality tier, botch
  %, anvil cost, signature) and a scrollable **Roadmap** — every milestone
  level as a hoverable row revealing its band odds, unlocks, and XP cost
  ("4,675 XP total · 3,100 to go"). Skills list tooltips show a compact
  odds line. Powered by new sync fields (`roadmap`, `bands`,
  `bandThresholds`, `xpTotal`) resolved server-side — the client never
  trusts its own config.

### Fixed

- **Automatons can actually eat.** Allowed non-food items (`#automaton_foods`
  — iron ingots/nuggets) now consume on right-click and feed 3 hunger /
  0.4 saturation, gated by new `nutrition`/`saturation_modifier` diet fields
  (diets without them stay gate-only). Previously the items were legal but
  vanilla never started an eat on non-food items — dead clicks. Bread still
  correctly refuses with the diet deny message.
- **Character screen overflow** — content taller than the viewport used to
  push the Skills/Choose buttons off the bottom of the screen. The panel now
  caps below the viewport and the body scrolls (scissor + wheel + a thin
  scrollbar), title and key hints stay pinned.
- **"Defence" → "Defense"** in English UI text (skill name, Soldier
  strengths). Internal ids unchanged — datapack compatibility preserved.
- **Broken icon refs** — Defence/Engineering/Smithing skill icons pointed at
  `minecraft:textures/item/{shield,piston,anvil}.png`, which don't exist as
  flat item sprites (now: iron chestplate, redstone, anvil block texture).
  Eight ability defs referenced PNGs that never shipped (`anima_morph`,
  `hold_the_line`, and vanilla paths like `blue_ice`). A new test walks every
  shipped `icon` field and fails on dangling lifepath refs.
- **Morph picker icons** — spawn-egg texture paths like
  `minecraft:textures/item/cat_spawn_egg.png` don't exist in 1.21.1 (the egg
  is a tinted base sprite, not per-mob art). Morph icons now ship as real
  tinted vanilla spawn-egg sprites under `gui/morph/` — extracted from the
  client jar, tinted with the exact colors from `Items.<clinit>`.
- **Noise icons.** The ability/species icon sets were procedurally generated
  per-pixel noise — visually meaningless at 16×16 and the source of the
  "passives look weird" report. Regenerated as flat two-tone semantic
  glyphs (gear, bolt, flame, moon, paw…) tinted per species group, matching
  the skill-icon style. Generator lives at `tools/icons/make_icons.py`.
- **Milestone hover descriptions** — roadmap rows, milestone effects, and
  "Current bonuses" rows now carry the referenced ability's description on
  the wire (`Entry.description`), so hovering "Stone Skin I" or
  "Fine Calibration I" actually says what it does instead of just naming it.
- **`fabric:runClient` gets its own game dir + auto-join** — it used to share
  `fabric/run` with `runServer`, so a running dev server held file locks that
  made the client launch fail (`latest.log`, `.fabric/processedMods`). Now
  `run-client/` is separate and the client auto-connects to
  `localhost:25565` (same convention as `neoforge:runClient`).
- **Selection card body text was clipped.** Species descriptions and the
  green/red "+/-" specialization trade-off lines rendered at full font and
  ellipsized inside the 150px card — most of the text was hidden. Card body
  rows now render at 70% scale (four readable lines per card), and hovering a
  card without a description shows the full detail list as a tooltip, so no
  clipped line is permanently lost.

## [1.0.0-beta.10] — 2026-10-08

Outcome-scaling economy (M21–M25) + soft-dep compat layer.

Skill now shapes what you **produce**, not just what you earn. The player
doing the work gets the XP and the outcome — novices craft worse, masters
craft better, and experts sign their work.

### Added

- **Outcome scaling for 11 skills.** Every product-bearing skill maps rank
  bands (`untrained`…`legendary`) to output modifiers: count multiplier,
  failure chance, quality tier (`Crude`/`Poor`/`Fine`/`Masterwork` — visible
  in item lore), and `Crafted by <name>` signatures at expert+. Datapack-
  driven via `data/lifepath/outcome_rule/*.json` — see `docs/BALANCE.md`
  for the full matrix and `docs/DATAPACK_API.md` for the schema.
- **Smithing**: Overgeared forges bias native `ForgingQuality` (POOR→MASTER)
  by band; vanilla anvil repair/rename costs scale ±25%/−50%; failed rolls
  produce a `Crude` partial result at reduced count.
- **Cooking, engineering, scholarship**: crafted/smelted outputs scale
  (subjects discriminated so shared `crafting` activity doesn't collide).
- **Mining, woodcutting, foraging, farming**: drops roll probabilistically —
  at untrained ~40% of stack drops never land; at legendary ~60% bonus.
- **Hunting + archery**: kill loot scales; projectile kills use archery,
  melee uses hunting (`lifepath:animals` tag). Mob-grinder kills get
  vanilla drops — scaling requires a real player damage source.
- **Fishing**: catches scale per stack; at expert+ junk catches can upgrade
  to rolled fish (`junk_upgrade_chance` 25/40/60%).
- **`/lifepath debug skill <player> <skill> set <level>`** — admin/tester
  setter for band verification (uses the existing XP service path).
- **Pehkui species scale (soft-dep, #153)**: optional `scale` field on
  `species/` applies `pehkui:base` size when Pehkui is installed — shipped
  dwarf `0.7`, goliath `1.4`. Applied on species set, re-applied on
  join/respawn, persistent through death. Without Pehkui the field is
  inert — no classes load, no crash, identical behavior.
- **`lifepath:season` condition (soft-dep, #154)**: SpecNode condition
  composable anywhere conditions are — `seasons` list matches coarse
  (`winter`), sub-season (`early_winter`), and tropical (`wet`/`dry`)
  names via Serene Seasons when installed; fail-closed with a one-time
  warning when absent.

### Changed

- **Attribution audit** (`docs/ATTRIBUTION.md`): verified every XP producer
  credits the actor — Overgeared's anvil owner is the hammer-swinger, not
  the placer (bytecode-confirmed; earlier assumption corrected).

### For testers

- Try crafting/smelting/mining at a fresh character — expect fewer, `Crude`
  outputs and occasional botches. Then have a skilled player do it — more
  output, signed, better quality.
- Re-mine a block you placed: expect plain vanilla drops (anti-exploit).
- Verification matrix + live evidence: `docs/BALANCE.md`; tester steps:
  `docs/TESTING.md` → "Outcome scaling".

## [1.0.0-beta.9] — 2026-10-06

Tester bug-set remediation and a species balance pass. Every species now has
a kit worth picking — humans included.

### Added

- **Species kit list on the character screen.** The O screen permanently
  lists your species' strengths and weaknesses under its name. This is the
  root cause of the "Undead has nothing" report — diet and mob-neutrality
  rules were working but invisible.
- **Human: Resolve** — dropping below 3 hearts grants Regen II + Speed
  (120s cooldown).
- **Human: Fortune** — standing +1 luck.
- **Undead: Grave Vigour** — Strength I at night.
- **Undead: Rotting Touch** — attacks apply Wither (12s cooldown).
- **Iceborn: Flash Freeze** — active ability: freezes and slows all mobs
  within 4 blocks (90s cooldown). Iceborn's first active.

### Changed

- **Stoneform**: duration 5s → 30s, cooldown 240s → 120s.
- **Sink Like Stone**: gravity 0.08 → 0.16; swimming up can no longer beat
  the sink.
- **"Nether Vigor" renamed to Infernal Vigor** — the passive activates near
  fire, lava, and arid biomes; it never required the Nether.
- **Skill icons** replaced with vanilla item art (bow, pickaxe, piston,
  anvil…); **morph-form icons** use spawn-egg art. The previous custom
  sprites were unreadable at GUI scale.
- **Skill tooltips** now show the training hint alongside the description.

### For testers

- Check that the kit list on the O screen matches what actually happens
  for your species.
- New UI elements (kit lines, icons, tooltips) are verified logically but
  not pixel-checked — screenshot anything that looks wrong.
- Sink-vs-swim feel for dwarves is flagged for playtest.

## [1.0.0-beta.8] — 2026-10-05

Hidden species, diet enforcement, and a player/tester/admin journey pass —
exercised end-to-end on a live server with a headless client.

### Added

- **Phoenix — hidden species.** Offer a Totem of Undying to unlock it: fire
  immunity, flame heals you, flight while the inner fire burns. Death is a
  molt — you return frail and earthbound (weakness, slowness, no wings)
  until Rebirth Molt ends. Invisible in the picker until unlocked; admins
  manage it via `/lifepath unlock` and `character inspect`.
- **Frostbite (Iceborn)** replaces Frost Walk: attacks freeze the victim's
  frost meter and slow them (8s cooldown), driven by the new
  `damage_dealt` trigger and `victim` target resolver.
- **Ability-engine vocabulary**: `inventory_contains`, `food_level`,
  biome/temperature conditions; `freeze_ticks`, `feed`, `consume_item`,
  flight-grant actions. All content stays datapack-driven.
- **Skill panel** on the character screen lists every skill with level,
  progress, and aptitude.
- **`/lifepath help`** maps the admin command tree; unlocks now announce
  themselves ("Unlocked: Phoenix"); first-identity messages show your
  actual keybind names.
- Tester tooling: GitHub bug-report template and `docs/TESTING.md`
  checklist.

### Changed

- **Diets hard-block eating** — three enforcement layers (use-start,
  use-item, direct-eat backstop); denied food is never consumed. Denial
  messages are per-diet, and Automaton's `Devour Iron` turns nuggets and
  ingots into real meals.
- **Java namespace → `com.dwurdy`** (Maven group too). The `lifepath` mod
  id and datapack namespace are unchanged — worlds and datapacks keep
  working.

### Fixed

- MixinExtras owner-type crash on `damage_dealt` — found only by booting
  the packaged jar; dev runs never hit it.

## [1.0.0-beta.7] — 2026-10-01

Anima species can become an animal — picked once at species-select, locked
like the species itself.

### Added

- **Anima morph.** New `morph_form` content domain; a second picker step
  grants one form — fox, wolf, cat, rabbit, goat, panda, polar bear, or
  sheep — toggled by the `anima_morph` ability with a cooldown both ways.
- **You are the animal**: hitbox and eye height swap to the form's; HP
  carries proportionally both directions; stats mirror the mob's vanilla
  profile. A lethal hit force-demorphs and carries overflow damage onto
  your human bar instead of killing you.
- **Restrictions while morphed**: no mining, stations, crafting/furnace/
  anvil/trade/loom output (shift-click and double-click included), item
  use, or trading. Melee bite stays.
- Clients render a posed look-alike entity via vanilla entity data — other
  players see the morph with no extra packets.
- Admin surface: `/lifepath morph get|set|clear <player>`; `species set`
  keeps morph state consistent.

### Fixed

- Production hardening found only in the packaged jar: mixin refmaps
  declared for every injector type; malformed morph form ids fall back to
  vanilla dimensions instead of a zero-size hitbox; the hitbox seam ran
  dead code on `LivingEntity`; armor-stand interact-at denied; result-slot
  deny moved before the take (dupe vector); species swap retires a
  stranded morph.

## [1.0.0-beta.6] — 2026-09-30

Compatibility release — verified against the Rustic Craft 2 server files —
plus the skills payoff milestone.

### Added

- **Skill milestone abilities.** All 13 skills grant a tiered passive at
  levels 20/40/60/80/95 — mining digs faster, farming/fishing gain
  contextual luck, defence hardens, engineering reaches further, etc.
  Grants survive decay once earned.
- **Pack data sweep**: Naturalist and Hybrid Birds animals feed Hunting;
  Farmer's Delight meals/snacks/sweets feed Cooking; Create machines get
  engineering XP values and encumbrance weights; steel is properly heavy;
  vampire/werewolf abilities defer to Vampirism's faction system when that
  mod is installed.

### Fixed

- **Fake players no longer level skills** — a loader-neutral check gates
  every player-attributed XP path (Create deployers were earning real XP).
- **Overgeared forging awards Smithing XP** — forging completes inside the
  block entity with no vanilla event; a mod-gated mixin attributes the
  forge to its owner.
- **Farmer's Delight pot and skillet award Cooking XP** to whoever takes
  the food (no craft event on NeoForge).

### Changed

- **Encumbrance rebalance**: more leeway at low/mid load, same wall at the
  top; sacks 60%, backpacks 50%.

## [1.0.0-beta.5] — 2026-09-30

### Fixed

- Picker card tooltips rendered inside the grid scissor, so later cards
  painted over the tooltip and the frame clipped — visible as icons
  bleeding through on right-column hovers. The hovered tooltip now renders
  after the grid pass. **Take this build over beta.4.**

## [1.0.0-beta.4] — 2026-09-30

### Fixed

- Picker and character screens called `super.render` after drawing, so the
  framebuffer blur pass ran a second time — smearing every card and label
  while vanilla buttons stayed sharp. Widgets now render explicitly after
  content. **Take this build over beta.3.**

## [1.0.0-beta.3] — 2026-09-30

### Fixed

- The NeoForge jar bundled night-config via JarJar even though NeoForge
  provides it — launchers with Sinytra Connector died at discovery with
  `reads more than one module named com.electronwill.nightconfig.toml`.
  night-config is now compile-only on NeoForge. Fabric still bundles it
  (no TOML library on that loader). **NeoForge testers: take this build
  over beta.2.**

## [1.0.0-beta.2] — 2026-09-30

### Added

- **Guided selection screen** — species + specialization picker auto-opens
  on first join; cards show icon, name, description, and a "what you get"
  strip. Reopen via the Character screen's Choose button (key `O`;
  `client.toml onboarding_auto_open` toggles auto-open). `/lifepath` is
  admin-only — players never touch commands.
- **Picker UX**: draggable scrollbar, collapsing details strip, word-wrap
  with `…` + hover tooltips, green `+` / red `-` pros/cons on every card —
  plain language, no assumed Origins knowledge.
- **Specialization pros/cons** — same `+`/`-` lines: XP rates, decay
  floors, carry bonuses, trade-offs.
- **Full localization** — all player-facing text lives in editable YAML at
  `common/src/main/lang/*.yaml`; the build generates lang JSON. Content
  text travels as `translatableWithFallback`, so each client renders its
  own locale while custom datapack prose works with no lang file.
  Romanian (`ro_ro`) ships complete: 435/435 keys.
- Docs: `docs/TRANSLATIONS.md`, `docs/DATAPACK_API.md`
  (`strengths`/`weaknesses` on species + spec).

### Fixed

- Picker auto-open no longer races the terrain-loading screen.
- Screens call `super.render` — widgets always draw.
- Character-screen key moved `C` → `O` (vanilla save-toolbar conflict made
  `C` unreachable).

## [1.0.0-beta.1] — 2026-09-27

First public beta. Feature-complete through milestone M10.

### Added

- **Character core** — server-authoritative `PlayerCharacterData`:
  species, specialization, skills (XP, levels, aptitudes, protected
  floors), resources, conditions, attunements, unlocks, cooldowns.
  Per-player persistence with the v0→v1→v2 migration chain
  (`docs/MIGRATIONS.md`).
- **15 species** — open, `unlocked` (Phantom/Phoenix/Celestial gated by
  `unlock/` definitions), `admin_only`, and `hidden` visibility tiers.
- **13 specializations** — aptitude grades, XP/decay modifiers, signature
  abilities, protected floors, encumbrance capacity multipliers.
- **13 skills** — gathering/crafting/combat/physical/knowledge categories,
  milestone ladders, rank bands, per-grade aptitude multipliers.
- **Progression systems** — diminishing returns, real-time skill decay,
  encumbrance (inventory load → resource bands), diets, mob dispositions.
- **Ability engine** — 79 data-driven abilities over 22 conditions, 18
  actions, 3 targets; passive/active/event/damage-taken triggers.
- **Conditions & attunements** — staged conditions (Vampirism,
  Lycanthropy) and flat attunements (Air, Earth, Lightning), all
  data-defined.
- **UI** — character screen, skill list/detail, HUD, feedback events. The
  Abilities list binds the ability key to ACTIVE rows; pressing the key
  with nothing bound auto-picks the first owned active server-side.
- **Ops surface** — full `/lifepath` admin tree
  (`docs/ADMIN_COMMANDS.md`), 9 config files
  (`docs/CONFIGURATION.md`), datapack API for every content domain
  (`docs/DATAPACK_API.md`), live content validation on boot/reload.

### Known limitations (beta scope)

- Designed to run **without** Origins/Apoli/KubeJS — do not install them
  for baseline testing; the Overgeared smithing adapter is dormant without
  that mod.
- Multiplayer desync soak is the purpose of this beta — report character-
  state drift after death, relog, or dimension travel.
- `hidden` species and Celestial unlocks are intentionally admin-gated.
- Alchemy skill deferred (no brewing-station attribution primitive);
  Melee and Enchanting rejected at M8-3 (subsumed / too rare).
