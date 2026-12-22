"""Lifepath GUI icons (original pixel art), following docs/VISUAL_IDENTITY.md:
16x16, transparent, light from the top-left, 1 px outline in a darker shade of
the fill (never #000), 2-3 hue families plus a neutral, distinct silhouettes.

Each ability = a motif (what it is) in its species palette, plus at most one
corner mark (what it does to you): up = buff, down = drawback, plus = heal,
x = immunity/negation. Regenerate with:
    python3 tools/icons/lifepath_art/lifepath_icons.py [--preview DIR]
"""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from px import S, RAMPS, hexrgb, sheet
from motifs import T

MARKS = {
    'up':   ['..M..', '.MMM.', 'MMMMM', '..M..', '..M..'],
    'down': ['..M..', '..M..', 'MMMMM', '.MMM.', '..M..'],
    'plus': ['..M..', '..M..', 'MMMMM', '..M..', '..M..'],
    'x':    ['M...M', '.M.M.', '..M..', '.M.M.', 'M...M'],
}
PLUS_GLYPH = ['..W..', '..W..', 'WWWWW', '..W..', '..W..']
MARK_MAT = {'up': 'amber', 'down': 'crimson', 'plus': 'verdant', 'x': 'crimson'}

def icon(tpl, P, S_=None, A=None, N='bone', mark=None, ticks=False, crack=False,
         sparkle=False, flip=False, extra=None):
    s = S()
    rows = [r for r in T[tpl].strip('\n').split('\n')]
    if flip: rows = [r[::-1] for r in rows]
    key = {'P': P, 'S': S_ or P, 'A': A or S_ or P, 'N': N, 'I': 'stone', 'K': None}
    dark = []
    for y, r in enumerate(rows):
        for x, c in enumerate(r):
            if c in '.': continue
            if c == 'K':
                dark.append((x, y)); s.p(x, y, P); continue
            s.p(x, y, key[c.upper()])
    if ticks:   # motion lines on the left edge
        for y in (5, 8, 11):
            for x in range(0, 3): s.p(x, y, 'sky' if P != 'sky' else 'snow')
    if extra: extra(s)
    if mark:
        for y in range(10, 16):            # knock out a 1 px gap around the mark
            for x in range(10, 16): s.p(x, y, None)
    img = s.render()
    px = img.load()
    if mark:   # bright glyph with its own darker outline, drawn after shading
        ramp = RAMPS[MARK_MAT[mark]]
        cells = {(11 + i, 11 + j) for j, r in enumerate(MARKS[mark]) for i, c in enumerate(r) if c == 'M'}
        for (x, y) in cells: px[x, y] = hexrgb(ramp[3])
        for (x, y) in cells:
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                q = (x + dx, y + dy)
                if q not in cells and 10 <= q[0] < 16 and 10 <= q[1] < 16: px[q] = hexrgb(ramp[0])
        for (x, y) in cells:
            if (x - 1, y) not in cells or (x, y - 1) not in cells: px[x, y] = hexrgb(ramp[4])
    for x, y in dark:
        px[x, y] = hexrgb(RAMPS[P][0])
    if crack:   # zig-zag crack in the primary's outline colour
        for x, y in ((7, 3), (8, 4), (7, 5), (6, 6), (7, 7), (8, 8), (9, 9)):
            if px[x, y][3]: px[x, y] = hexrgb(RAMPS[P][0])
    if sparkle:
        for x, y in ((13, 0), (12, 1), (13, 1), (14, 1), (13, 2)):
            px[x, y] = hexrgb(RAMPS['snow'][4] if (x, y) == (13, 1) else RAMPS['amber'][3])
    return img

A = {}   # ability id -> callable
def ab(name, *a, **k): A[name] = lambda: icon(*a, **k)

# air attunement
ab('air_featherweight', 'feather', 'sky', 'stone', mark='down')
ab('air_leap', 'boot', 'sky', 'stone', mark='up', ticks=True)
# amphibian: green + water
ab('amphibian_dry_skin', 'drop', 'amber', crack=True, mark='down')
ab('amphibian_gills', 'bubbles', 'water')
ab('amphibian_slick_swimmer', 'fish', 'verdant', mark='up')
ab('amphibian_tidal_mend', 'drop', 'water', mark='plus')
# anima: warm brown + amber
ab('anima_beast_soothe', 'paw', 'brown', mark='plus')
ab('anima_hollow_bones', 'bone', 'brown', crack=True, mark='down')
ab('anima_morph', 'paw', 'amber', sparkle=True)
ab('anima_pack_heart', 'heart', 'brown', mark='up')
# automaton: iron + brass
ab('automaton_devour_iron', 'ingot', 'stone', mark='plus')
ab('automaton_iron_frame', 'shield', 'stone', 'brass')
ab('automaton_no_breath', 'bubbles', 'stone', mark='x')
ab('automaton_overclock', 'gear', 'brass', mark='up', sparkle=True)
ab('automaton_rust', 'gear', 'rust', mark='down')
ab('bountiful_harvest_i', 'wheat', 'amber', 'verdant', mark='up')
# celestial: gold + white
ab('celestial_exile', 'star', 'amber', crack=True, mark='down')
ab('celestial_radiance', 'sun', 'amber', mark='up')
ab('celestial_smite', 'beam', 'amber', 'snow')
ab('celestial_starfall', 'falling_star', 'amber', 'snow')
ab('deepvein_sense_i', 'gem', 'cyan', sparkle=True)
# dragonborn: red + ember
ab('dragonborn_breath', 'cone', 'crimson', 'ember', 'amber')
ab('dragonborn_fire_blood', 'drop', 'crimson', mark='x')
ab('dragonborn_frost_vulnerability', 'snowflake', 'ice', mark='down')
ab('dragonborn_molten_core', 'orb', 'crimson', crack=True, mark='up')
# dwarf: stone + amber
ab('dwarf_compact_frame', 'person_small', 'skin', 'brown', mark='down')
ab('dwarf_sink_stone', 'block', 'stone', mark='down', extra=lambda s: [s.p(x, y, 'water') for x, y in ((2, 2), (3, 1), (12, 3), (13, 2))])
ab('dwarf_stoneform', 'fist', 'stone', 'amber')
ab('dwarf_sturdy_frame', 'helmet', 'stone', 'amber', mark='up')
ab('dwarf_subterranean', 'arch', 'stone', extra=lambda s: [s.p(x, y, 'amber') for x, y in ((7, 8), (8, 8), (7, 9), (8, 9))])
# earth attunement: umber
ab('earth_anchor', 'anchor', 'stone')
ab('earth_stone_skin', 'hexplate', 'stone', mark='up', extra=lambda s: [s.p(x, y, 'brown') for x, y in ((4, 4), (5, 5), (6, 6), (7, 6), (8, 6), (9, 7), (10, 8), (6, 7), (5, 8), (5, 9))])
# enderian: void purple
ab('enderian_blink', 'swirl', 'voidlit', ticks=True)
ab('enderian_pearl_blood', 'orb', 'void', 'cyan', mark='x')
ab('enderian_void_attunement', 'eye', 'void', 'cyan', 'void')
ab('enderian_water_burn', 'drop', 'water', crack=True, mark='down')
ab('forge_mastery_i', 'hammer', 'stone', 'brown', mark='up')
# goliath: stone + bronze
ab('goliath_big_target', 'target', 'crimson', 'bone', 'crimson')
ab('goliath_large_frame', 'person_big', 'skin', 'brass', mark='up')
ab('goliath_thunderous_step', 'boot', 'brass', 'stone', crack=False, extra=lambda s: [s.p(x, 14, 'volt') for x in (1, 3, 5, 9, 11, 13)])
ab('goliath_warcry', 'mouth', 'skin', 'bone', 'volt')
# hellborn: crimson + black
ab('hellborn_immolate', 'ring', 'ember', extra=lambda s: [s.rect(6, 6, 9, 9, 'crimson')])
ab('hellborn_infernal_heat', 'thermo', 'crimson', mark='x')
ab('hellborn_nether_vigor', 'flame', 'crimson', 'ember', 'amber', mark='up')
ab('hellborn_water_aversion', 'drop', 'water', mark='x')
ab('hold_the_line', 'shield', 'stone', 'crimson', crack=True)
# iceborn: ice blue
ab('iceborn_arid_heat', 'sun', 'ember', mark='down')
ab('iceborn_cold_biome', 'mountain', 'snow', 'ice')
ab('iceborn_coolant', 'block', 'ice', sparkle=True)
ab('iceborn_frostbite', 'claw', 'ice', sparkle=True)
ab('iceborn_flash_freeze', 'snowflake', 'ice', sparkle=True)
ab('iceborn_settle', 'thermo', 'ice', mark='up')
ab('iceborn_heat_sources', 'torch', 'brown', 'brown', 'ember', mark='down')
ab('iceborn_ice_nearby', 'gem', 'ice', mark='up')
ab('iceborn_lava_nearby', 'drop', 'ember', 'ember', mark='down')
ab('iceborn_overheat', 'thermo', 'ember', mark='down')
# lightning attunement: electric yellow
ab('lightning_discharge', 'bolt', 'volt', sparkle=True, extra=lambda s: [s.p(x, y, 'volt') for x, y in ((1, 5), (2, 4), (13, 10), (14, 11))])
ab('lightning_grounded', 'bolt', 'volt', mark='x')
ab('lightning_storm_charge', 'cloud', 'volt', 'volt', N='stone', mark='up')
# lycanthropy: bone + amber
ab('lycanthropy_feral_senses', 'eye', 'brown', 'amber', 'brown')
ab('lycanthropy_full_moon', 'moon_full', 'bone', mark='up')
ab('lycanthropy_moon_fury', 'claw', 'crimson', extra=lambda s: [s.disc(2.5, 12.5, 2.4, 'bone')])
ab('patient_waters_i', 'hook', 'stone', mark='up', extra=lambda s: [s.p(x, 14, 'water') for x in range(9, 16)])
# phantom: pale cyan + grey
ab('phantom_drift', 'ghost', 'sky', ticks=True)
ab('phantom_insubstantial', 'ghost', 'sky', mark='x')
ab('phantom_phase', 'ghost', 'stone', 'sky', extra=lambda s: [s.p(x, y, None) for y in range(16) for x in range(8, 16) if (x + y) % 2])
ab('phantom_sunflare', 'sun', 'amber', mark='down', extra=lambda s: [s.rect(6, 6, 9, 9, 'sky')])
# phoenix: orange + gold
ab('phoenix_fire_blood', 'feather', 'ember', 'amber', mark='x')
ab('phoenix_flare', 'flame', 'ember', 'amber', 'snow', sparkle=True)
ab('phoenix_flight_drain', 'wing', 'ember', 'amber', mark='down')
ab('phoenix_quench', 'flame', 'ember', 'amber', mark='down', extra=lambda s: [s.p(x, y, 'water') for x, y in ((1, 1), (1, 2), (0, 2), (2, 2), (1, 3))])
ab('phoenix_rebirth_frailty', 'egg', 'ember', crack=True, mark='down')
ab('phoenix_rise', 'wing', 'amber', 'ember', mark='up')
ab('phoenix_warmth', 'heart', 'ember', mark='plus')
ab('phoenix_wings', 'wing', 'ember', 'amber', sparkle=True, flip=True)
# sylvian: verdant + bone
ab('sylvian_arid_nausea', 'vial', 'rot', mark='down')
ab('sylvian_arid_slow', 'leaf', 'amber', 'brown', mark='down')
ab('sylvian_forest_affinity', 'tree', 'verdant', 'brown', mark='up')
ab('sylvian_grass_walker', 'grass', 'verdant', 'brown', ticks=True)
ab('sylvian_nature_purification', 'leaf', 'verdant', 'brown', sparkle=True)
ab('sylvian_necrotic_vulnerability', 'leaf', 'rot', 'brown', crack=True, mark='down')
ab('sylvian_verdant_bloom', 'flower', 'pinkish', 'verdant', 'amber')
# undead + vampirism
ab('undead_death_sight', 'skull', 'cyan', N='bone')
ab('undead_sun_burn', 'skull', 'ember', N='bone', mark='down', sparkle=True)
ab('vampirism_apex_regen', 'heart', 'crimson', mark='plus', extra=lambda s: [s.p(x, y, 'bone') for x, y in ((2, 3), (3, 3), (2, 4))])
ab('vampirism_blood_frenzy', 'drop', 'crimson', mark='up', ticks=True)
ab('vampirism_drain', 'fangs', 'crimson', 'crimson', N='bone')
ab('vampirism_night_eyes', 'eyes2', 'black', 'crimson', 'crimson')
ab('vampirism_sun_sickness', 'sun', 'amber', mark='down', extra=lambda s: [s.rect(6, 6, 9, 9, 'crimson')])

# Icons outside the ability folder: output path under textures/gui -> icon.
OTHER = {
    'skill/athletics': lambda: icon('boot', 'brown', 'stone', ticks=True),
    'skill/smithing': lambda: icon('hammer', 'stone', 'brown', sparkle=True),
    'resource/flame': lambda: icon('flame', 'crimson', 'ember', 'amber'),
}

if __name__ == '__main__':
    here = os.path.dirname(os.path.abspath(__file__))
    out = os.path.join(here, '..', '..', '..', 'common/src/main/resources/assets/lifepath/textures/gui/ability')
    imgs = [(n, f()) for n, f in A.items()]
    if '--preview' in sys.argv:
        d = sys.argv[sys.argv.index('--preview') + 1]
        sheet(imgs, os.path.join(d, 'abilities.png'), scale=5, cols=11)
    else:
        for n, img in imgs: img.save(os.path.join(out, n + '.png'))
        for n, f in OTHER.items(): f().save(os.path.join(out, '..', n + '.png'))
        print('wrote', len(imgs))
