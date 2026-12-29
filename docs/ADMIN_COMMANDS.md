# Lifepath Admin Command Reference (M10-3)

All commands live under `/lifepath` and work in the game, from the console and
from command blocks. Every subtree except `version` and `help` needs operator level 2 or
its permission node (see [Permissions](#permissions)). **Players never need
commands**: species and specialization are picked in the selection screen (it
opens on join while something is left to pick; reopen it with the Choose button
on the character screen). The screen follows the `selection` and `unlock` rules
on the server; the `set` commands below are the admin override.

| Command | Access | Effect |
|---|---|---|
| `version` | player | Print mod + data versions. |
| `help` | player | List the subcommands and name this file. |
| `reload` | admin | Re-run content + config reload; per-domain OK/FAIL summary, then the `content validation` report. |
| `config` and `config list [file]` | admin | List the settings files, or one file with its values; changed ones are yellow. |
| `config get <file.key>` | admin | One setting: value, meaning, allowed values, default. |
| `config set <file.key> <value>` | admin | Change a setting. Applies at once and is saved to its file. |
| `config reset <file.key>` | admin | Put the default back. |
| `config add / remove <file.key> <entry>` | admin | Add or take out one entry of a list, such as `selection.disabled_species`. |
| `character inspect <player>` | admin | Full character dump: species, specialization, skills + progress, traits, conditions, attunements, unlocks, resources, cooldowns, action signatures. |
| `character reset <player> confirm` | admin | Wipe the target's character to defaults. `confirm` is required — this is the destructive path. |
| `character resetall confirm` | admin | Wipe **every** character: players online at once, all others when they next join. It cannot be undone. |
| `species get <player>` | admin | Show the target's species. |
| `species set <player> <id>` | admin | Force a species, bypassing `selection` rules (the admin override path — the player path is the selection screen). |
| `specialization get <player>` | admin | Show the target's specialization. |
| `specialization set <player> <id>` | admin | Force a specialization. |
| `specialization clear <player>` | admin | Take the specialization away, so that the player can pick again. Levels, aptitudes and floors it gave stay. |
| `morph get <player>` | admin | Show the animal form of an Anima. |
| `morph set <player> <form>` | admin | Set the form, such as `lifepath:wolf`. Only for a species that can morph; the player takes the shape with Wild Shape. |
| `morph clear <player>` | admin | Take the form away. |
| `condition get <player>` | admin | List held conditions + stage/progress. |
| `condition add <player> <id>` | admin | Grant a condition (fails if unknown/already held). |
| `condition remove <player> <id>` | admin | Cure a held condition. |
| `condition stage <player> <id> <n>` | admin | Set a held condition's stage index directly. |
| `attunement get / add / remove` | admin | Same get/grant/revoke shape for attunements. |
| `unlock get / add / remove` | admin | Query / grant / revoke unlock-definition ids (grants the definition's gated content). |
| `debug character <player>` | admin | Verbose dump incl. active XP modifiers and diminishing-returns window hits. |
| `debug ability <player> <ability>` | admin | Owned? trigger, cooldown, cost state for one ability. |
| `debug skill <player> <skill>` | admin | Level, XP, decay projection, diminishing-return hits for one skill. |
| `debug skill <player> <skill> set <level>` | admin | Set a skill level. Perks and limits apply as if it were earned. |
| `debug open <player> <pos>` | admin | For testing: open the block at a position for a player. |
| `debug forge <pos>` | admin | For testing: make an Overgeared smithing anvil at a position finish its craft. |
| `cooldown clear <player> [ability]` | admin | End one cooldown, or all of them. |

## Permissions

With LuckPerms or a similar mod you can hand out single commands without making
anyone an operator. Without one, operator level 2 decides.

| Node | Gives |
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
| `lifepath.respec` | Changing species in the picker, free and at any time, as operators do. For specializations too once `selection.specialization_change` is `operators` or `everyone`. |

Settings are listed in [CONFIGURATION.md](CONFIGURATION.md).

## Notes

- `<id>` arguments are identifiers (`namespace:path`); `set`/`add`/`remove`
  target a *player*.
- `species set` (admin) ignores unlock enforcement; the selection screen is
  the path that enforces `selection`/`unlocked` rules (`hidden` species
  surface in the picker once the player holds their unlock).
- `unlock add <id>` takes an **unlock definition** id, not a content id — the
  definition's `content` list is what lands in `data.unlocks()`.
- `condition stage`'s `<n>` is clamped to the definition's stage range.
- `character reset <player>` and `character resetall` without the `confirm`
  literal are refused.

See `DATAPACK_API.md` for what unlocks/conditions/attunements grant.
