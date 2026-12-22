# Lifepath Configuration (M10-3)

Every config file lives under `config/lifepath/<name>.toml`. Each file is a
registered spec: **unknown keys warn and are ignored**, missing keys take
their default, and a file that fails to parse is renamed to
`<name>.toml.invalid` while defaults apply: a broken config never crashes
or silently half-loads. A `.toml` file with no registered spec name warns
(usually a typo'd filename).

**Reload**: `/lifepath reload` re-reads all config files live; data files are
re-read by datapack reload (`/reload` or `/lifepath reload`). Restart is
never required for a documented key.

`default` below is the shipped value; `range` is the validator bound: values
outside it are rejected and the default applies.

---

## `general.toml`

| Key | Default | Range | Effect |
|---|---|---|---|
| `profile` | `standard` | `standard`, `hardcore` | Rule set, see below. |
| `profile_applied` | `standard` | written by the mod | The profile the files match now. Do not edit. |
| `debug_logging` | `false` | bool | Verbose dev logging. `LIFEPATH_DEBUG` env var also forces it on. |

### Profiles

Changing `profile` and running `/lifepath reload` rewrites the settings that
differ between the two rule sets. Edit single settings afterwards to mix them.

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

## `gates.toml` (level gates)

The required levels are datapack data: `gate/*.json`, and `material_gates` in
`outcome_rule/*.json`.

| Key | Default | Range | Effect |
|---|---|---|---|
| `enabled` | `false` (hardcore `true`) | bool | Master switch for every gate. |
| `break` | `true` | bool | Under-levelled blocks mine slower, never a full stop. |
| `use` | `true` | bool | Using items and right-click equipping. |
| `attack` | `true` | bool | Weapon damage. |
| `equip` | `true` | bool | Armour slots. |
| `interact` | `true` | bool | Interacting with some animals. |
| `craft` | `true` | bool | Crafting and forging tiered gear. |
| `level_multiplier` | `1.0` | `0 to 2` | Scales every required level. `0.5` halves them. |

## `character.toml`

| Key | Default | Range | Effect |
|---|---|---|---|
| `flush_interval_ticks` | `6000` | `≥ 200` | Ticks between periodic flushes of dirty character data to the persistent attachment. Saves also run on disconnect and server stop: this only bounds the crash-loss window. |

## `skills.toml`

| Key | Default | Range | Effect |
|---|---|---|---|
| `band_untrained` | `0` | `= 0` | Rank-band floor for "Untrained" (fixed: the level-0 band). |
| `band_novice` | `1` | `0 < v ≤ 100` | Level where "Novice" starts. |
| `band_apprentice` | `20` | `0 < v ≤ 100` | "Apprentice" starts. |
| `band_skilled` | `40` | `0 < v ≤ 100` | "Skilled" starts. |
| `band_expert` | `60` | `0 < v ≤ 100` | "Expert" starts. |
| `band_master` | `80` | `0 < v ≤ 100` | "Master" starts. |
| `band_legendary` | `95` | `0 < v ≤ 100` | "Legendary" starts. |
| `global_xp_multiplier` | `5.0` (hardcore `1.0`) | `0 ≤ v ≤ 1000` | Multiplies all skill XP awards (the `lifepath:global_multiplier` modifier). |
| `early_level_boost` | `4.0` (hardcore `1.0`) | `1 to 100` | XP multiplier at level 0. It fades out evenly until level 20, so the first levels of a skill come within minutes. `1` turns it off. |
| `mining/farming/smithing/fishing/foraging/engineering_xp_multiplier` | `1.0` | `0 ≤ v ≤ 1000` | Per-skill XP multiplier: shipped keys cover these six original skills only; newer skills are governed by `global_xp_multiplier` and aptitude/species modifiers. |
| `aptitude_{d,c,b,a,s}_xp_multiplier` | `0.70 / 0.90 / 1.00 / 1.25 / 1.50` | `0 ≤ v ≤ 100` | XP multiplier per aptitude grade. |
| `aptitude_{d,c,b,a,s}_decay_multiplier` | `1.25 / 1.10 / 1.00 / 0.80 / 0.60` | `0 ≤ v ≤ 100` | Decay-rate multiplier per aptitude grade (lower grades decay faster). |
| `unmapped_sources_award_xp` | `true` | bool | When `false`, `xp_source` rules only pay out on a specific `per_subject`/`per_tag` hit: the `base_xp` fallback is suppressed (strict whitelist). |
| `outcome_scaling_enabled` | `true` | bool | Master switch for skill-based crafting results. Off = all outputs are vanilla. |
| `outcome_penalties` | `false` (hardcore `true`) | bool | When `false`, low skill never makes a result worse than vanilla. High-skill bonuses still apply. |
| `quality_stamps` | `gear` (hardcore `all`) | `off`, `gear`, `all` | Which items carry a quality and crafter line. With `all`, the same ore or food from two players no longer stacks. |
| `vein_mining_enabled` | `true` | bool | Mining 20+ breaks connected ores together (4 to 32 by level). Sneaking mines one block. |
| `outcome_max_failure_chance` | `0.5` | `0 to 1` | Cap on any rule's failure chance. |
| `outcome_min_count_mult` / `outcome_max_count_mult` | `0.25` / `2.0` | `0 to 100` | Limits for output amount scaling. |

## `decay.toml`: skill decay ladder (SkillDecayService)

Decay applies per skill once `grace_hours` of real time pass since its last
meaningful use; bands slice progress by level (`band_N_upper` = top of the
band, `band_N_rate` = levels lost per real day while inside it).

| Key | Default | Range | Effect |
|---|---|---|---|
| `enabled` | `true` | bool | Master switch for decay (GAMEDESIGN §9). |
| `grace_hours` | `48.0` | `0 – 87600` | Real hours after last meaningful use before decay starts. |
| `maintenance_minutes` | `60.0` | `0 – 14400` | Minutes between the low-frequency decay maintenance pass. |
| `band_1_upper` / `band_1_rate` | `25` / `0.0` | `0 – 100` | Levels 0–25: no decay. |
| `band_2_upper` / `band_2_rate` | `50` / `0.05` | `0 – 100` | Levels 26–50 decay rate/day. |
| `band_3_upper` / `band_3_rate` | `75` / `0.10` | `0 – 100` | Levels 51–75. |
| `band_4_upper` / `band_4_rate` | `90` / `0.20` | `0 – 100` | Levels 76–90. |
| `band_5_upper` / `band_5_rate` | `100` / `0.35` | `0 – 100` | Levels 91–100. |
| `max_level_xp_buffer` | `true` | bool | XP banked above the max-level threshold absorbs decay before the level drops: the bank pays the curve price of the decayed levels. |
| `max_level_xp_buffer_drain` | `1.0` | `0 < v ≤ 100` | Multiplier on the XP price decay charges the banked surplus (2.0 drains twice as fast). |
| `breadth_enabled` | `true` | bool | Master switch for the breadth tax: skills at or above `breadth_threshold` raise decay on your other skills. |
| `breadth_threshold` | `25` | `0 – 100` | Skills at or above this level count toward the breadth tax. |
| `breadth_per_skill` | `0.20` | `0 – 100` | Decay-rate surcharge added per over-threshold non-specialization skill. |
| `breadth_cap` | `1.5` | `0 – 100` | Maximum total surcharge the breadth tax can add. |
| `breadth_generalist_discount` | `0.5` | `0 ≤ v < 1` | Fraction of the breadth tax a generalist specialization is spared (0.5 = pays half). |

## `abilities.toml`

| Key | Default | Range | Effect |
|---|---|---|---|
| `enabled` | `true` | bool | Master switch for the ability system: passive sweeps, actives, damage modifiers. |
| `passive_interval_ticks` | `20` | `1 – 1200` | Base cadence of the passive-ability sweep. |
| `nearby_max_radius` | `32` | `1 – 64` | Hard cap on `entities_in_radius`/`blocks_in_radius`/`entity_nearby` params (bigger values clamp). |
| `cooldown_multiplier` | `1.0` | `0 – 100` | Scales every ability cooldown. |
| `persist_min_seconds` | `5.0` | `0 – 3600` | Cooldowns with ≤ this remaining at shutdown don't persist to the save. |

## `resources.toml`

| Key | Default | Range | Effect |
|---|---|---|---|
| `tick_interval_ticks` | `20` | `1 – 1200` | Cadence of the resource regen/band sweep. |

## `diminishing.toml`: diminishing returns (DiminishingReturns)

Rolling-window anti-grind: identical action signatures (per `type|sourceId`)
within `window_hours` get progressively less XP.

| Key | Default | Range | Effect |
|---|---|---|---|
| `enabled` | `true` | bool | Master switch (GAMEDESIGN §11.1). |
| `window_hours` | `4.0` | `0.0167 – 720` | Rolling real-time window counting identical signatures; older entries age out. |
| `tier_1_count` / `tier_1_multiplier` | `64` / `1.0` | count `1 – 4096`, mult `0 – 10` | Counts ≤ tier_1 get full XP. |
| `tier_2_count` / `tier_2_multiplier` | `256` / `0.5` | same | Counts between the tiers get half. |
| `tier_3_multiplier` | `0.1` | `0 – 10` | Counts above tier_2_count get 10%. |
| `signature_cap` | `4096` | `64 – 4096` | Max timestamps kept per signature (persistence bound). |

## `encumbrance.toml`: inventory load (M9-3)

| Key | Default | Range | Effect |
|---|---|---|---|
| `enabled` | `false` (hardcore `true`) | bool | Master switch; off = no load bookkeeping or penalties. |
| `capacity` | `400.0` | `0 < v ≤ 1e6` | Base carry capacity before species/specialization multipliers. |
| `default_item_weight` | `1.0` | `0 – 1e4` | Weight of items with no `item_weight` entry. |
| `container_contents_factor` | `0.75` | `0 – 1` | Fraction of contents weight containers still impose; `<id>@contents` entries in `item_weight` tables override per container. |
| `scan_interval_ticks` | `40` | `10 – 1200` | Inventory recount cadence (batched, not per-tick). |

## `client.toml`: client-side only

| Key | Default | Range | Effect |
|---|---|---|---|
| `hud_enabled` | `true` | bool | Show the Lifepath HUD element. |
| `hud_position` | `top_left` | `top_left`, `top_right`, `bottom_left`, `bottom_right` | HUD anchor corner. |
| `hud_scale` | `1.0` | `0.5 – 2.0` | HUD render scale. |
| `onboarding_auto_open` | `true` | bool | Open the species picker on join while no species is picked. |
