---
title: All settings
description: Every setting of Lifepath, with its default, its limits and what it does.
keywords: [config, settings, toml, options, configuration, server settings]
---

Change any of these with `/lifepath config set <name> <value>`, or in `config/lifepath/`. [How that works](index.md#config).

Where the two [rule sets](index.md#profiles) differ, you see both defaults.

Lists of ids take ids such as `lifepath:human`. You may leave out `lifepath:`. A `*` stands for anything, so `skill_*` is every skill perk.

## general.toml { #general }
{{ settings("general") }}
## selection.toml { #selection }
{{ settings("selection") }}
## skills.toml { #skills }
{{ settings("skills") }}
## gates.toml { #gates }
{{ settings("gates") }}
## decay.toml { #decay }
{{ settings("decay") }}
## abilities.toml { #abilities }
{{ settings("abilities") }}
## resources.toml { #resources }
{{ settings("resources") }}
## diminishing.toml { #diminishing }
{{ settings("diminishing") }}
## diets.toml { #diets }
{{ settings("diets") }}
## encumbrance.toml { #encumbrance }
{{ settings("encumbrance") }}
## character.toml { #character }
{{ settings("character") }}
## client.toml { #client }

This file belongs to each player. In the game, use the **HUD** button on the character screen. Do not use `/lifepath config` for it.

{{ settings("client") }}
