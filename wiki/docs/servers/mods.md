---
title: Other mods
description: How Lifepath works together with Create, Farmer's Delight, Vampirism and other mods.
keywords: [compatibility, compatible, create, farmers delight, vampirism, werewolves, overgeared, integration, mods]
---

What you do in these mods raises your skills too. There are 37 of these integrations on NeoForge 1.21.1 and 31 on Forge 1.20.1. On Fabric most of them are missing, but items still count when the other mod puts them in the usual tags.

| Mod | What it adds |
|---|---|
| Create, Steam 'n' Rails | Building and crafting machines trains [Engineering](../skills/engineering.md) |
| Farmer's Delight, Farmer's Respite, Kaleidoscope Cookery, Romanian Delight | Their stations train [Cooking](../skills/cooking.md) or [Brewing](../skills/brewing.md) |
| Overgeared | Forging at its anvil trains [Smithing](../skills/smithing.md), and your rank decides the quality |
| First Aid | Bandaging trains [Treatment](../skills/treatment.md) |
| Immersive Melodies | Its instruments train [Music](../skills/music.md) |
| Map Atlases | Atlases train [Scholarship](../skills/scholarship.md) |
| Icy's Better Horses, Naturalist | Caring for their animals trains [Husbandry](../skills/husbandry.md) |

{{ shot("17-create", "Create machines train Engineering") }}

## Vampirism and Werewolves { #vampirism }

Both can run beside Lifepath's own [vampires and werewolves](../conditions.md). If a player already is a vampire in the Vampirism mod, Lifepath's vampire powers stay quiet for them, so nothing doubles. To use only the other mod, switch ours off:

```
/lifepath config add abilities.disabled_conditions *
```

## Another levelling mod { #levelling }

Players then get the rewards of both. To switch off a skill here:

```
/lifepath config add skills.disabled_skills lifepath:mining
```
