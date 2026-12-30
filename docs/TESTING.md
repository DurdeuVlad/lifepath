# Testing Lifepath — Beta verification guide

How to verify a beta build and file reports we can act on. The evidence
convention: **a claim needs a repro or a screenshot** — see
`docs/evidence/m13-6/` for the shape (one image per claim).

## Reporting

- File bugs at [GitHub Issues](https://github.com/DurdeuVlad/lifepath/issues)
  — the bug template asks for loader, version, repro, and evidence.
- Get your mod version in-game: `/lifepath version`.
- Report on the loader you actually ran; if it reproduces on both
  NeoForge and Fabric, say so — that's signal.
- Broken datapack content? `/lifepath reload` prints a per-domain
  OK/FAIL summary — paste it into the report.

## 1.20.1 brewing regression

Use a fresh survival player on a disposable flat server with default settings.
Select Human and Builder. Place an empty brewing stand at 0 -60 2.
From the console run `lifepath debug skill Tester lifepath:brewing` before
starting and after each row below. Replace Tester with the player name.
Clear the player inventory before each row. Load one bottle using e.g.
`item replace block 0 -60 2 container.0 with potion{Potion:"minecraft:awkward"}`.
Open the stand as the player, perform the action, then close it. Check the
bottle arrived in the inventory except on the last row.

| Slot | Bottle | Action | Total XP |
|---|---|---|---|
| 0 | Awkward | Shift-click | 4 |
| 1 | Healing | Shift-click | 14 |
| 2 | Swiftness | Shift-click | 24 |
| 0 | Splash swiftness | Shift-click | 38 |
| 0 | Lingering swiftness | Shift-click | 58 |
| 0 | Swiftness | Normal pickup | 67.625 |
| 0 | Swiftness | Fill inventory with 2304 stone, then shift-click | 67.625 |

The last potion must stay in the stand. Run
`python tools/ci/check_brewing.py logs/latest.log Tester` with just these eight
skill readouts in the log. This checks missed awards and duplicate payments.

## Beta 8 verification checklist

Each fix below is shippable if it reproduces as described on a real
server (dev-world-only proof doesn't count — that bit us in beta.7).

| Area | How to verify |
|---|---|
| Iceborn Frostbite | Hit a mob in melee → victim gains freeze ticks + Slowness. No frost path on water — Frost Walk is gone. |
| Iceborn Flash Freeze | As Iceborn press the ability key → every mob within ~4 blocks freezes solid + slows (90s cooldown). |
| Phoenix flight | Unlock via Totem of Undying use → species appears in picker → `Unlocked: Phoenix` chat line. Flight drains flame; below 20 you drop. |
| Phoenix rebirth | Die as Phoenix → `Gained: Rebirth` → 120s frail (small, weak, earthbound) → True Form restored. |
| Diet hard-block | As Automaton, try to eat bread → actionbar "only iron nourishes you", item never consumed. Eat an iron ingot via Devour Iron → hunger restored. |
| Undead kit | As Undead: zombies/skeletons ignore you; rotten flesh eats, bread doesn't; **at night you hit harder** (Strength) and your strikes apply a brief Wither (12s cooldown); sun still burns you in daylight. |
| Human kit | As Human: drop below ~3 hearts (any cause) → a surge of Regen + Speed fires (once per 2min); you carry standing luck. |
| Dwarf Stoneform | Press it → Resistance II + Slowness for **30s**, cooldown **120s** (was 5s/240s). |
| Dwarf Sink Like Stone | Submerge fully (eyes under water) → you sink even while paddling. |
| Hellborn | "Infernal Vigor" (renamed from Nether Vigor): passives fire near fire/lava/arid land — no Nether needed. |
| Character screen | O → species row shows your kit as green "+"/red "−" lines under the name — diet and mob-kin rules included. |
| Skill tooltip | Skills screen → hover a skill name → tooltip shows what it does **and how to train it**. |
| Skill detail UI | Character screen (O) → Skills → a skill → panel shows milestone effects; resize the window small → panel clips, nothing overflows. |
| Icons | Skills use vanilla item art (bow, pickaxe, piston, axe…); morph forms use spawn-egg art; cards/HUD rows show real icons — no text placeholders. |
| Key hint | Pick a species → chat prints the Character/Ability keybind names once. |

## Outcome scaling (skill → what you produce)

Admins can jump straight to a band: `/lifepath debug skill <player> <skill> set <level>`.

| Area | How to verify |
|---|---|
| Cooking yield | Untrained cook (`set 0`): smelt food → ~75% count, `Crude` lore line. Legendary (`set 95`): ~150% count, `Masterwork` + `Crafted by <name>`. |
| Smithing cost | Vanilla anvil repair: untrained pays ~1.25× levels; master+ pays half. |
| Smithing quality | Forge/repair at legendary → item lore shows `Masterwork` + your name. Untrained → `Crude`, occasional botch (partial output + break sound + actionbar line). |
| Gather drops | Dig ore/logs/crops at level 0 → some drops simply don't land (~40% loss) and survivors are `Crude`-stamped. At 95 → bonus rolls, `Masterwork`+signed. |
| Hunting | Kill animals (melee) → drops scale with hunting. Kill with a bow → scales with archery instead. Mob-grinder kills (no player damage) get vanilla drops. |
| Fishing | Catch at 0 → `Crude`. At 95 → `Masterwork`+signed catches and junk occasionally upgrades to fish. |
| Re-mine guard | Place an ore yourself then re-break it → vanilla drops, no stamp (placed blocks are excluded). |

## Admin-side checks

- `/lifepath` bare → version + a pointer to `/lifepath help`.
- `/lifepath help` → lists every subcommand.
- `/lifepath reload` after a datapack edit → per-domain OK/FAIL lines.
- `/lifepath character reset <player> confirm` — refuses without `confirm`.
