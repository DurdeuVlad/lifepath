# Lifepath capture notes (2026-12-21)

The raw shots in `raw/` were taken in a dev client (`runClient`, NeoForge 1.21.1) on Vlad's PC, driving the game with `/lifepath` admin commands. The gallery cards in
`../out/` are built from them by `../src/build.py`.

## Shots that could not be taken

- **Quality items and signatures:** vanilla items show no quality. The tiers only appear
  through Overgeared or Kaleidoscope Cookery, which were not in the dev client.
- **A mining gate firing:** mining diamond ore at Mining 0 did not show the gate message.
- **Enderian blink and Phantom phase:** nothing visible to photograph (see bugs 7).
- **A milestone earned in normal play:** the milestone shot shows the message triggered by
  a `skill set` command instead.

## Bugs and rough edges seen while capturing

All fixed in 1.2.0 and 1.3.0, except the greyed-out Config button in the Mods list:
settings live in `config/lifepath/*.toml`.

1. The mining gate did not fire at Mining 0 on diamond ore.
2. The HUD cooldown row shows raw ids, and it stays after a species change.
3. The selected active ability is not reset on a species change.
4. The Temperature bar stays on the HUD after leaving Iceborn.
5. Dragon Breath says "not available" when there are simply no targets, and it has no
   visible cone.
6. Phoenix flight cuts out about every 2 seconds.
7. Enderian blink particles appear at the old position; Phantom phase has no visible effect.
8. Large potion swirl particles clutter the view while abilities are active.
9. Superseded tiers are listed together on the character screen (Smith's Strength I, II,
   III and so on).
10. Placeholder icons: the Goliath species, the Blacksmith specialization and the Smithing
    skill are grey squares or blobs. Athletics and Performance share the feather icon;
    Phoenix True Wings and Inner Flame reuse the phoenix_flare icon.
11. The skills screen shows empty bars right after a level is set, and only 9 of 20 rows
    fit without scrolling.
12. The "Press G" hint overlaps the last ability row.
13. Docs drift: the README says the character key is `C`, the code binds `O`
    (`LifepathClient.java`). `species/goliath.json` says scale 1.4, in game it looks like
    1.25. The Config button in the Mods list is greyed out.
14. `/lifepath morph set` alone does not change the model until Wild Shape is used with G.
15. Iceborn have no water freezing.
