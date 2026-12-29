---
title: Change your species
description: How to change your species (race) or your specialization, in single player and on servers.
keywords: [change race, race, respec, reset, switch species, change specialization, change trade, change job, change class]
---

## Change your species { #species }

1. Press <kbd>O</kbd> and click **View Species**. If you see **Choose Focus** there, pick a specialization first.
2. Click the species you want, then **Confirm**.

Who may do this:

| Where you play | Who can change |
|---|---|
| Single player | you, at any time, for free |
| Server, by default | admins only |
| Server that allows it | everyone, once every 24 hours |

**What you keep:** all skills, levels, perks, attunements, conditions and unlocked species.

**What you lose:** the abilities and meters of the old species, and your animal form if you were an Anima.

Do you want one of the three secret species? Unlock it first: [how to unlock them](../species/index.md#hidden).

## Change your specialization { #specialization }

This is stricter. By default nobody can do it in the picker, not even in single player. Two ways:

- An admin sets it for you. In single player that is you, if cheats are on:

    ```
    /lifepath specialization set <player> lifepath:miner
    ```

- The owner allows it, for admins or for everyone:

    ```
    /lifepath config set selection.specialization_change everyone
    ```

A new specialization gives its faster learning, but **no starting levels**. You keep the levels you have.

## For server owners { #owners }

```
/lifepath config set selection.species_change everyone
/lifepath config set selection.change_cooldown_hours 72
/lifepath config set selection.change_cost_levels 30
```

The first line opens the change to everyone, the second sets the wait in real hours, the third takes 30 experience levels per change. The first pick is always free.

To let single players change without any wait, give them the permission `lifepath.respec`. See [Commands and permissions](../servers/commands.md#permissions).
