---
title: Become a Phoenix
description: Use a Totem of Undying to unlock the Phoenix, then change to it. With what to do when it does not work.
keywords: [phoenix, change race, change species, race, totem, unlock, hidden, fly, respec]
---

{{ picture("phoenix", "Use the totem, become a Phoenix, fly. You can burn without being hurt.", "A player holds up a Totem of Undying. Behind, the same player flies burning above the badlands.") }}

## In single player { #single }

1. **Get a Totem of Undying.** Evokers drop it, in woodland mansions and in raids.
2. **Hold it and right click.** The totem is used up. The chat says **Unlocked: Phoenix**.
3. **Press <kbd>O</kbd>** and click **View Species**.
4. **Click Phoenix**, then **Confirm**.

That is all. You need no cheats, and you keep your skills.

If the character screen shows **Choose Focus** instead, pick a specialization first. **View Species** appears after that.

## On a server { #server }

Unlocking works the same: totem in hand, right click. The change itself is up to the server.

**By default only admins may change species.** Ask the owner to do one of these:

- Change just you. This works at once, even without a totem:

    ```
    /lifepath species set <player> lifepath:phoenix
    ```

- Allow it for everyone, from now on. The owner runs this once:

    ```
    /lifepath config set selection.species_change everyone
    ```

    Needs Lifepath 1.4.0 or newer. Each player then waits 24 hours between two changes, and the first pick counts too.

## It does not work { #problems }

**Nothing happens when I right click the totem.**
You may have the Phoenix already. Look in the picker. Otherwise check that you hold the totem in your hand, and right click in the air, not at a chest or a door.

**Phoenix is not in the list.**
It only shows after you unlock it. Secret species are not even listed as locked.

**The card says "Already chosen".**
The server does not let players change species. See [On a server](#server).

**It says "You can change again in 23 h 10 min."**
The server allows changes, and you have to wait. The clock runs while you are offline.

**I died and now I am small and cannot fly.**
That is the rebirth molt. It passes after 2 minutes. More on the [Phoenix page](../species/phoenix.md).
