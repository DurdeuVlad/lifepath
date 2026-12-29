---
title: Attunements
description: Air, Earth and Lightning. How to get each one, and how to use it.
keywords: [attunement, attune, air, earth, lightning, how to use, discharge, membrane, element]
---

{{ picture("attunements", "Air: a phantom membrane in your hand. Earth: breaking blocks. Lightning: standing next to a lightning rod in a storm.", "Three players: one holds a phantom membrane on a cliff, one mines stone, one in iron armor stands beside a lightning rod that is struck.") }}

An attunement is a bond with an element. **You can have all three at once.** They are for every species, they stay when you die, and they stay when you change species.

Two of them work by themselves. Only [Lightning](#lightning) has something to press.

| | How to get it | How to use it |
|---|---|---|
| [Air](#air) | Right click with a phantom membrane | Nothing to do |
| [Earth](#earth) | Break blocks, 2% chance each | Nothing to do |
| [Lightning](#lightning) | Get hit by lightning and live, 60% chance | Press <kbd>G</kbd> |

Press <kbd>O</kbd> to see which ones you have, under **Attunements**.

!!! note "No message yet"
    In version 1.5.1 nothing tells you when you gain one, so look at your character screen. The next version says it in the chat.

## Air { #air }

**Get it:** hold a phantom membrane and right click. One membrane is used up, and it always works. Phantoms drop membranes. They come at night when you have not slept for three nights.

{{ ability("air_featherweight", "air_leap") }}

## Earth { #earth }

**Get it:** break blocks by hand. Every natural block has a 2% chance, so it takes about 50 blocks on average, and sometimes 150. Dirt, stone, logs and leaves all count. Blocks that you placed yourself do not. Ore that vein mining takes along does not count either.

{{ ability("earth_stone_skin", "earth_anchor") }}

## Lightning { #lightning }

**Get it:** let lightning hurt you, and survive. Each strike that hurts you has a 60% chance.

1. Put a lightning rod on open ground, away from anything that burns.
2. Wait for a thunderstorm.
3. Eat, put on armor, and stand right next to the rod.
4. Lightning strikes the rod and hurts everything within 3 blocks. It does about 2.5 hearts and sets you on fire, so keep a water bucket ready.

A trident with **Channeling** also calls lightning: have a friend throw it at you in a thunderstorm.

**Use it:** press <kbd>G</kbd> for Discharge. If your species has an ability of its own, press <kbd>H</kbd> until the line above your hotbar says **Ability: Discharge**, then press <kbd>G</kbd>.

{{ ability("lightning_discharge", "lightning_grounded", "lightning_storm_charge") }}

## For admins { #admins }

```
/lifepath attunement add <player> lifepath:air
/lifepath attunement remove <player> lifepath:air
/lifepath attunement get <player>
```

The ids are `lifepath:air`, `lifepath:earth` and `lifepath:lightning`. To switch one off for the whole server:

```
/lifepath config add abilities.disabled_attunements lifepath:lightning
```
