"""Everything about the other Earths that is not code: textures of their ground, world files, recipes, texts."""
import numpy as np
from PIL import Image

EARTHS = dict(cinder=('E-417', 'Cinder'), viridia=('E-088', 'Viridia'), rime=('E-1206', 'Rime'), prisma=('E-733', 'Prisma'))
BLOCKS = dict(ash='Ash', cinder_rock='Cinder Rock', ember_ore='Ember Ore', lumen_moss='Lumen Moss', viridian_rock='Viridian Rock', lumen_ore='Lumen Ore', lumen_stem='Lumen Stem', lumen_cap='Lumen Cap',
              rime_rock='Rime Rock', cryon_ore='Cryon Ore', prism_sand='Prism Sand', prismite='Prismite', prism_ore='Prism Ore')
ITEMS = dict(rift_shard='Rift Shard', ember_crystal='Ember Crystal', lumen_spore='Lumen Spore', cryon_crystal='Cryon Crystal', prism_crystal='Prism Crystal',
             omega_alloy='Omega Alloy', entangled_core='Entangled Core', quantum_cell='Quantum Energy Cell', field_coil='Field Coil', singularity_lens='Singularity Lens', living_metal='Living Metal')
MACHINES = dict(multiverse_monitor='Multiverse Monitor', omega_forge='Omega Forge', dimensional_scanner='Dimensional Scanner', spatial_anchor='Spatial Anchor', reality_stabilizer='Reality Stabilizer', earthbreaker='Earthbreaker')
BIG = ('omega_forge', 'reality_stabilizer', 'earthbreaker')
ORES = dict(ember_ore=('ember_crystal', 'cinder', 'cinder_rock', (-60, 90)), lumen_ore=('lumen_spore', 'viridia', 'viridian_rock', (-60, 170)), cryon_ore=('cryon_crystal', 'rime', 'rime_rock', (-60, 80)), prism_ore=('prism_crystal', 'prisma', 'prismite', (-60, 180)))

# what the Omega Forge builds: ingredients, count, energy, ticks
FORGE = dict(
    omega_alloy=(dict(gold_titanium_ingot=8, netherite_ingot=1, ember_crystal=4), 4, 120_000, 400),
    field_coil=(dict(omega_alloy=2, lumen_spore=4, precision_circuit=4, copper_block=2), 2, 160_000, 400),
    quantum_cell=(dict(omega_alloy=1, cryon_crystal=4, power_cell=6, helium_3=2), 2, 240_000, 500),
    entangled_core=(dict(quantum_processor=2, prism_crystal=6, exotic_core=1, omega_alloy=2), 1, 300_000, 600),
    singularity_lens=(dict(prism_crystal=8, rift_shard=4, omega_alloy=4, nether_star=1), 1, 500_000, 800),
    living_metal=(dict(nanites=24, omega_alloy=4, ember_crystal=4, lumen_spore=4, cryon_crystal=4, prism_crystal=4, rift_shard=1, helium_3=4), 8, 1_000_000, 1200),
    rift_shard=(dict(ember_crystal=1, lumen_spore=1, cryon_crystal=1, prism_crystal=1), 2, 80_000, 300),
    dimensional_scanner=(dict(gold_titanium_plate=12, quantum_processor=4, precision_circuit=12, pulsar_emitter=4, ender_eye=8, exotic_core=1), 1, 400_000, 1000),
    spatial_anchor=(dict(omega_alloy=4, field_coil=2, quantum_cell=1, heavy_servo=2, gold_titanium_plate=8), 1, 400_000, 900),
    reality_stabilizer=(dict(omega_alloy=12, field_coil=6, quantum_cell=4, entangled_core=2, fusion_core=1, rift_shard=4), 1, 1_500_000, 2000),
    earthbreaker=(dict(omega_alloy=24, field_coil=8, quantum_cell=8, entangled_core=4, singularity_lens=2, fusion_core=2, exotic_core=2, heavy_servo=12), 1, 4_000_000, 3600))
FAB = dict(multiverse_monitor=(dict(gold_titanium_plate=4, quantum_processor=2, precision_circuit=6, hud_visor=1, flux_core=1, ender_eye=2), 1, 80_000, 400),
           omega_forge=(dict(assembly_gantry=1, titanium_block=8, heavy_servo=8, quantum_processor=4, fusion_core=1, gold_titanium_plate=32), 1, 400_000, 1200))


# ---------------------------------------------------------------- textures
def textures(img):
    S = 16
    def tile(seed, k):
        r = np.random.default_rng(seed)
        return sum(np.array(Image.fromarray(np.tile((r.random((o, o)) * 255).astype(np.uint8), (3, 3))).resize((48, 48), 3), float)[16:32, 16:32] / 255 / (i + 1) for i, o in enumerate(k))
    norm = lambda a: (a - a.min()) / np.ptp(a)
    def ramp(n, *cols):
        n = np.clip(n, 0, .9999) * (len(cols) - 1); i = n.astype(int); f = (n - i)[..., None]; c = np.array(cols, float); return np.dstack([c[i] * (1 - f) + c[i + 1] * f, np.full(n.shape, 255.)])
    def cells(seed, n=9):
        r = np.random.default_rng(seed); p = r.random((n, 2)) * S; y, x = np.mgrid[0:S, 0:S] + .5
        d = np.stack([np.hypot((x - a + 8) % S - 8, (y - b + 8) % S - 8) for a, b in p]); i = np.argsort(d, 0); s = np.take_along_axis(d, i, 0); return s[1] - s[0], r.random(n)[i[0]]
    def gems(a, seed, cols, spots):
        r = np.random.default_rng(seed); a = a.copy()
        for bx, by in spots:
            for dy in range(-2, 3):
                for dx in range(-2, 3):
                    if abs(dx) + abs(dy) * .8 <= 2.1 - r.random() * .7:
                        a[(by + dy) % S, (bx + dx) % S, :3] = cols[2 if dx + dy < -1 else 1 if dx + dy < 1 else 0]
            a[(by + 2) % S, (bx + 1) % S, :3] *= .5
        return a
    spots = ((4, 4), (11, 6), (6, 12), (13, 13))
    b = 'textures/block/'
    img(ramp(norm(tile(101, (4, 8, 16))), (52, 47, 46), (68, 62, 60), (86, 78, 75)), b + 'ash.png')
    e, k = cells(102); g = ramp(norm(tile(103, (4, 8, 16))) * .6 + k * .4, (48, 34, 32), (70, 48, 43), (88, 62, 54)); g[e < .9, :3] = (34, 23, 23); glow = (e < .55) & (norm(tile(104, (3, 5))) > .62); g[glow, :3] = (214, 84, 22)
    img(g, b + 'cinder_rock.png'); img(gems(g, 1, ((168, 44, 10), (255, 128, 28), (255, 224, 128)), spots), b + 'ember_ore.png')
    n = norm(tile(105, (4, 8, 16))); m = ramp(n, (14, 66, 58), (26, 104, 82), (54, 142, 98)); r = np.random.default_rng(106)
    for _ in range(9): m[r.integers(0, S), r.integers(0, S), :3] = (128, 255, 206)
    img(m, b + 'lumen_moss.png')
    e, k = cells(107, 7); v = ramp(norm(tile(108, (4, 8, 16))) * .7 + k * .3, (30, 58, 62), (44, 80, 82), (60, 102, 100)); v[e < .8, :3] *= .74; img(v, b + 'viridian_rock.png'); img(gems(v, 2, ((18, 150, 116), (70, 236, 176), (216, 255, 236)), spots), b + 'lumen_ore.png')
    x = np.arange(S); s = ramp(np.broadcast_to(.5 + .32 * np.sin(x * 1.9) + .18 * np.sin(x * 4.7 + 1), (S, S)) * .7 + norm(tile(109, (3, 16))) * .3, (20, 64, 72), (38, 102, 104), (74, 148, 138)); s[3:13:5, 2::6, :3] = (132, 255, 214); img(s, b + 'lumen_stem.png')
    y, x = np.mgrid[0:S, 0:S] + .5 - 8; rr = np.maximum(abs(x), abs(y)); t = ramp(.5 + .4 * np.cos(rr * 2.2), (34, 84, 88), (96, 190, 168)); t[rr > 7, :3] = (20, 64, 72); img(t, b + 'lumen_stem_top.png')
    e, k = cells(110, 12); c = ramp(np.clip(e / 3, 0, 1) * .6 + k * .4, (30, 150, 112), (70, 220, 160), (176, 255, 214)); c[e < .5, :3] = (22, 108, 92); img(c, b + 'lumen_cap.png')
    e, k = cells(111, 8); i = ramp(norm(tile(112, (4, 8, 16))) * .5 + k * .5, (112, 136, 168), (140, 164, 194), (174, 196, 220)); i[e < .7, :3] = (92, 114, 148); img(i, b + 'rime_rock.png'); img(gems(i, 3, ((38, 108, 210), (110, 196, 255), (240, 252, 255)), spots), b + 'cryon_ore.png')
    p = ramp(norm(tile(113, (4, 8, 16))), (186, 122, 168), (212, 150, 192), (236, 182, 214)); r = np.random.default_rng(114)
    for _ in range(12): p[r.integers(0, S), r.integers(0, S), :3] = ((255, 236, 250), (170, 196, 255), (198, 120, 236))[r.integers(0, 3)]
    img(p, b + 'prism_sand.png')
    e, k = cells(115, 10); q = ramp(k * .75 + norm(tile(116, (8, 16))) * .25, (66, 42, 104), (96, 62, 142), (134, 92, 180)); q[e < .6, :3] = (168, 128, 214); img(q, b + 'prismite.png'); img(gems(q, 4, ((196, 60, 200), (255, 140, 240), (255, 240, 255)), spots), b + 'prism_ore.png')

    n = np.random.default_rng(120); F = sum(np.array(Image.fromarray(np.tile((n.random((o * 2, o)) * 255).astype(np.uint8), (3, 3))).resize((192, 192), 3), float)[64:128, 64:128] / 255 / (i + 1) for i, o in enumerate((3, 6, 12, 24)))
    F = norm(F); img(np.dstack([200 + 55 * F, 200 + 55 * F, 200 + 55 * F, 255 * np.clip(F * 1.5 - .1, 0, 1)]), 'textures/fx/funnel.png')

    ice(img)


def ice(img):
    norm = lambda a: (a - a.min()) / (a.max() - a.min())
    def fbm(seed, S, octs):
        n = np.random.default_rng(seed); return norm(sum(np.array(Image.fromarray(np.tile((n.random((o, o)) * 255).astype(np.uint8), (3, 3))).resize((S * 3, S * 3), 3), float)[S:2 * S, S:2 * S] / 255 / (i + 1) for i, o in enumerate(octs)))
    def cells(seed, S, k):
        n = np.random.default_rng(seed); P = n.random((k, 2)) * S; yy, xx = np.mgrid[0:S, 0:S] + .5; a = np.full((S, S), 9e9); b = a.copy()
        for px, py in P:
            dx = np.abs(xx - px); dy = np.abs(yy - py); e = np.hypot(np.minimum(dx, S - dx), np.minimum(dy, S - dy)); b = np.where(e < a, a, np.minimum(b, e)); a = np.minimum(a, e)
        return a, b - a
    S = 64; f = fbm(5, S, (4, 8, 16, 32)); a, e = cells(6, S, 46); a2, e2 = cells(9, S, 150)
    # frost: fine needles between soft patches
    k = np.clip(.30 + .55 * f + .42 * np.clip(1 - e / 2.2, 0, 1) + .22 * np.clip(1 - e2 / 1.3, 0, 1), 0, 1); tone = 205 + 50 * np.clip(.35 + .5 * f + .5 * np.clip(1 - e / 1.8, 0, 1), 0, 1)
    img(np.dstack([tone * .96, tone * .985, np.minimum(255, tone * 1.03), 255 * k]), 'textures/fx/frost.png')
    # ice: clear blue with white cracks and trapped air
    a, e = cells(12, S, 20); crack = np.clip(1 - e / 1.5, 0, 1); f = fbm(13, S, (3, 6, 12)); air = (fbm(14, S, (32, 64)) > .80) * .5; v = np.clip(.30 + .42 * f + .55 * crack + air, 0, 1)
    img(np.dstack([148 + 104 * v, 196 + 58 * v, 228 + 27 * v, 168 + 84 * np.clip(.35 + .5 * f + .6 * crack, 0, 1)]), 'textures/fx/ice.png')
    # frost that grows over the visor from its edge, in three steps
    S = 256; yy, xx = (np.mgrid[0:S, 0:S] + .5) / S * 2 - 1; edge = np.maximum(np.abs(xx) ** 2.2, np.abs(yy) ** 2.2) * .55 + .45 * (xx * xx + yy * yy) / 2 * 1.25; f = fbm(21, S, (4, 8, 16, 32, 64)); a, e = cells(22, S, 420); needle = np.clip(1 - e / 2.0, 0, 1); a, e = cells(23, S, 90); big = np.clip(1 - e / 2.4, 0, 1)
    for i, at in enumerate((.86, .66, .44)):
        q = edge + .34 * (f - .5) + .07 * needle; k = np.clip((q - at) / .30, 0, 1); rim = np.exp(-((q - at - .05) / .05) ** 2); al = np.clip(k * (.52 + .30 * f + .25 * needle) + rim * (.35 * big + .25 * needle), 0, .96); tone = 205 + 50 * np.clip(f * .6 + needle * .5 + big * .4, 0, 1)
        img(np.dstack([tone * .93, tone * .98, np.minimum(255, tone * 1.04), 255 * al]), f'textures/gui/frost_{i}.png')


# ---------------------------------------------------------------- data
def write(w, S, ID):
    A, DT = 'assets/orbitwright', 'data/orbitwright'
    for b in BLOCKS:
        if b == 'lumen_stem':
            w(f'{A}/models/block/{b}.json', {'parent': 'minecraft:block/cube_column', 'textures': {'end': S('block/lumen_stem_top'), 'side': S('block/' + b)}})
            w(f'{A}/models/block/{b}_horizontal.json', {'parent': 'minecraft:block/cube_column_horizontal', 'textures': {'end': S('block/lumen_stem_top'), 'side': S('block/' + b)}})
            w(f'{A}/blockstates/{b}.json', {'variants': {'axis=x': {'model': S(f'block/{b}_horizontal'), 'x': 90, 'y': 90}, 'axis=y': {'model': S('block/' + b)}, 'axis=z': {'model': S(f'block/{b}_horizontal'), 'x': 90}}})
        else:
            w(f'{A}/models/block/{b}.json', {'parent': 'minecraft:block/cube_all', 'textures': {'all': S('block/' + b)}})
            w(f'{A}/blockstates/{b}.json', {'variants': {'': [{'model': S('block/' + b), **({'y': y} if y else {})} for y in (0, 90, 180, 270)]}})
        w(f'{A}/models/item/{b}.json', {'parent': S('block/' + b)})
    for i in ITEMS: w(f'{A}/models/item/{i}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': S('item/' + i)}})
    for b in (*BLOCKS, *MACHINES):
        if b not in ORES: w(f'{DT}/loot_table/blocks/{b}.json', {'type': 'minecraft:block', 'pools': [{'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': S(b)}], 'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})
    for o, (drop, earth, rock, (lo, hi)) in ORES.items():
        w(f'{DT}/loot_table/blocks/{o}.json', {'type': 'minecraft:block', 'pools': [{'rolls': 1, 'entries': [{'type': 'minecraft:alternatives', 'children': [
            {'type': 'minecraft:item', 'name': S(o), 'conditions': [{'condition': 'minecraft:match_tool', 'predicate': {'predicates': {'minecraft:enchantments': [{'enchantments': 'minecraft:silk_touch', 'levels': {'min': 1}}]}}}]},
            {'type': 'minecraft:item', 'name': S(drop), 'functions': [{'function': 'minecraft:set_count', 'count': {'type': 'minecraft:uniform', 'min': 1, 'max': 2}}, {'function': 'minecraft:apply_bonus', 'enchantment': 'minecraft:fortune', 'formula': 'minecraft:ore_drops'}, {'function': 'minecraft:explosion_decay'}]}]}]}]})
        def ore(n, state, size, count, lo, hi):
            w(f'{DT}/worldgen/configured_feature/{n}.json', {'type': 'minecraft:ore', 'config': {'size': size, 'discard_chance_on_air_exposure': 0., 'targets': [{'target': {'predicate_type': 'minecraft:block_match', 'block': S(rock)}, 'state': {'Name': ID(state)}}]}})
            w(f'{DT}/worldgen/placed_feature/{n}.json', {'feature': S(n), 'placement': [{'type': 'minecraft:count', 'count': count}, {'type': 'minecraft:in_square'}, {'type': 'minecraft:height_range', 'height': {'type': 'minecraft:uniform', 'min_inclusive': {'absolute': lo}, 'max_inclusive': {'absolute': hi}}}, {'type': 'minecraft:biome'}]})
            return S(n)
        rich = dict(cinder=('minecraft:gold_ore', 'minecraft:ancient_debris'), viridia=('minecraft:emerald_ore', 'minecraft:copper_ore'), rime=('minecraft:diamond_ore', 'minecraft:lapis_ore'), prisma=('minecraft:redstone_ore', 'titanium_ore'))[earth]
        features = [ore(f'{earth}_{o}', o, 6, 9, lo, hi), ore(f'{earth}_rich', rich[0], 8, 8, -60, 90), ore(f'{earth}_deep', rich[1], 4, 3 if rich[1].endswith('debris') else 12, -60, 30)]
        mobs = dict(cinder=dict(monster=[('magma_cube', 30, 1, 3), ('wither_skeleton', 12, 1, 2), ('blaze', 8, 1, 2)], creature=[('strider', 20, 1, 3)]), viridia=dict(monster=[('bogged', 30, 1, 3), ('slime', 25, 1, 3), ('spider', 20, 1, 2)], creature=[('frog', 20, 2, 4), ('mooshroom', 10, 2, 4), ('armadillo', 8, 1, 3)], water_ambient=[('tropical_fish', 20, 4, 8)], underground_water_creature=[('glow_squid', 20, 2, 5)]),
                    rime=dict(monster=[('stray', 60, 1, 3), ('creeper', 15, 1, 2)], creature=[('polar_bear', 12, 1, 2), ('fox', 12, 2, 4), ('rabbit', 10, 2, 4)]), prisma=dict(monster=[('enderman', 30, 1, 3), ('endermite', 15, 1, 2), ('phantom', 4, 1, 1)], creature=[('llama', 10, 2, 4)]))[earth]
        look = dict(cinder=(0x5A3A2E, 0x7A4A32, 0x3A1408, 0x2A0A04, 2.0, True), viridia=(0x9FE8D0, 0x62D6C4, 0x1AA890, 0x0B4A44, .9, True), rime=(0xB8C8E8, 0x8FA4D8, 0x4A78C0, 0x18284A, -.5, True), prisma=(0xE8C0F0, 0xB890E8, 0x8A5AD8, 0x2A1450, 1.4, False))[earth]
        effects = {'fog_color': look[0], 'sky_color': look[1], 'water_color': look[2], 'water_fog_color': look[3], 'mood_sound': {'sound': 'minecraft:ambient.cave', 'tick_delay': 6000, 'block_search_extent': 8, 'offset': 2.0}}
        if earth == 'cinder': effects['particle'] = {'options': {'type': 'minecraft:ash'}, 'probability': .03}
        if earth == 'viridia': effects |= {'grass_color': 0x2FA083, 'foliage_color': 0x2FA083, 'particle': {'options': {'type': 'minecraft:warped_spore'}, 'probability': .006}}
        w(f'{DT}/worldgen/biome/{earth}.json', {'has_precipitation': look[5], 'temperature': look[4], 'downfall': .6, 'effects': effects, 'carvers': {}, 'spawn_costs': {}, 'features': [[], [], [], [], [], [], features],
            'spawners': {k: [{'type': 'minecraft:' + m, 'weight': a, 'minCount': b, 'maxCount': c} for m, a, b, c in v] for k, v in mobs.items()}})
        kind = dict(ultrawarm=False, natural=True, coordinate_scale=1, has_skylight=True, has_ceiling=False, ambient_light=dict(cinder=.05, viridia=.04, rime=.06, prisma=.05)[earth], piglin_safe=False, bed_works=True, respawn_anchor_works=False, has_raids=False, infiniburn='#minecraft:infiniburn_overworld',
                    monster_spawn_light_level={'type': 'minecraft:uniform', 'min_inclusive': 0, 'max_inclusive': 7}, monster_spawn_block_light_limit=0, min_y=-64, height=384, logical_height=384, effects=S('earth_' + earth))
        if earth == 'rime': kind['fixed_time'] = 12350
        w(f'{DT}/dimension_type/earth_{earth}.json', kind)
        w(f'{DT}/dimension/earth_{earth}.json', {'type': S('earth_' + earth), 'generator': {'type': S('alternate_earth'), 'earth': earth, 'biome_source': {'type': 'minecraft:fixed', 'biome': S(earth)}}})
    li = lambda d: [{'ingredient': {'item': ID(k)}, 'count': v} for k, v in d.items()]
    for n, (d, c, e, t) in FORGE.items(): w(f'{DT}/recipe/strategic/{n}.json', {'type': S('strategic'), 'ingredients': li(d), 'result': {'id': S(n), 'count': c}, 'energy': e, 'time': t})
    w(f'{DT}/damage_type/debris.json', {'message_id': 'orbitwright.debris', 'exhaustion': .1, 'scaling': 'never'})
    tag = lambda p, v: w(f'{DT}/tags/block/{p}.json', {'replace': False, 'values': v})
    tag('tornado_loose', ['#minecraft:leaves', '#minecraft:flowers', '#minecraft:saplings', *('minecraft:' + n for n in 'short_grass tall_grass fern large_fern dead_bush snow vine cobweb sugar_cane brown_mushroom red_mushroom sweet_berry_bush moss_carpet azalea flowering_azalea bamboo_sapling hanging_roots warped_roots crimson_roots melon pumpkin hay_block'.split())])
    tag('tornado_fragile', ['#minecraft:wool', '#minecraft:wool_carpets', '#minecraft:planks', '#minecraft:wooden_fences', '#minecraft:wooden_stairs', '#minecraft:wooden_slabs', '#c:glass_blocks', '#c:glass_panes', '#minecraft:crops'])


ADV = [
    ('sealed', 'computer', 'rift_shard', 'Mind the Gap', 'Close a fracture in reality by shooting it', 'task', None),
    ('omega_forge', 'fusion', 'omega_forge', 'Bigger Problems', 'Build the Omega Forge', 'goal', 'omega_forge'),
    ('scanner', 'omega_forge', 'dimensional_scanner', 'Is Anybody There?', 'Build a Dimensional Scanner', 'task', 'dimensional_scanner'),
    ('other_earth', 'scanner', 'prism_crystal', 'Another Earth', 'Set foot on an alternate Earth', 'challenge', None),
    ('omega_alloy', 'other_earth', 'omega_alloy', 'Not From Around Here', 'Forge an alloy with crystals from another Earth', 'task', 'omega_alloy'),
    ('held', 'sealed', 'reality_stabilizer', 'Hold the Line', 'Be there when reality holds', 'goal', None),
    ('severed', 'omega_alloy', 'earthbreaker', 'The Hard Way', 'Watch the Earthbreaker end an Earth', 'challenge', None),
    ('remnant', 'sealed', 'rift_shard', 'The Day After', 'Live through the collision of two Earths', 'challenge', None),
    ('new_earth', 'remnant', 'grass_block', 'Plan B', 'Leave your Earth while it breaks apart and begin again on another one', 'challenge', None)]


def strings(L):
    NS = 'orbitwright'
    for k, v in {**BLOCKS, **MACHINES}.items(): L[f'block.{NS}.{k}'] = v
    for k, v in ITEMS.items(): L[f'item.{NS}.{k}'] = v
    L[f'earth.{NS}.home'] = 'Home'
    for k, (d, n) in EARTHS.items(): L[f'earth.{NS}.{k}'] = n; L[f'place.{NS}.earth_{k}'] = f'{d} {n}'
    for k, v in dict(anomalies='Anomalies', instability='Reality Instability', emergence='Emergence', critical='Critical Incursion', final='Final Resolution').items(): L[f'incursion.{NS}.phase.{k}'] = v
    for k, v in dict(prevented='Reality Holds', stabilized='Stabilized', severed='Earth Destroyed', collapse='Worlds Collide').items(): L[f'incursion.{NS}.outcome.{k}'] = v
    for k, v in dict(seal='close fractures', anchor='Spatial Anchors', stabilizer='Reality Stabilizer', earthbreaker='Earthbreaker', none='none, it is being resolved').items(): L[f'incursion.{NS}.option.{k}'] = v
    C = lambda k, v: L.__setitem__(f'command.{NS}.incursion.{k}', v)
    for k, v in {'started': '%s "%s" is approaching. Phase %s: %s', 'already': 'There is an incursion already: %s, %s. Use /incursion stop first', 'ending': 'The incursion of %s is being resolved right now', 'none': 'There is no incursion here',
                 'no_earth': 'No other Earth is left that could come. Use /incursion reset to bring them back', 'unknown_earth': 'No Earth called "%s" can come now', 'stopped': 'The incursion was stopped and the sky is clear again', 'resolved': 'Reality holds: %s moves away',
                 'advanced': 'Phase %s: %s', 'last_phase': 'This is the final phase already. It resolves itself in %s', 'reset': 'All incursion data was reset. %s exchanged blocks were put back. Players and worlds were not touched',
                 'probability': 'Every check now has a chance of %s %%', 'probability_is': 'Every check has a chance of %s %%', 'interval': 'A check now happens every %s minutes', 'interval_is': 'A check happens every %s minutes',
                 'check_nothing': 'Checked with a chance of %s %%: nothing happened', 'check_hit': 'Checked with a chance of %s %%: %s is approaching!',
                 'status.title': '--- %s "%s" ---', 'status.calm': 'No incursion. Reality is stable', 'status.next': 'Next check in %s, chance %s %%, every %s minutes', 'status.off': 'Incursions are switched off in the config', 'status.phase': 'Phase: %s', 'status.progress': 'Progress: %s', 'status.target': 'Approaching Earth: %s',
                 'status.left': 'Time to the next phase: %s', 'status.stability': 'Reality stability: %s', 'status.options': 'What can be done: %s'}.items(): C(k, v)
    for k, v in {'weather': 'Weather set to %s', 'tornado': 'A tornado forms %s m away', 'tornado_none': 'There is no weather here', 'earth_list': 'Earths of this save: %s. Home is Earth %s', 'earth_gone': 'There is no Earth %s in this save'}.items(): L[f'command.{NS}.{k}'] = v
    N = lambda k, v: L.__setitem__(f'notice.{NS}.{k}', v)
    for k, v in dict(remnant='YOU ARE STILL HERE. SO IS PART OF THEM', anomaly='ANOMALOUS READINGS', instability='WARNING: REALITY INSTABILITY', emergence='ANOTHER EARTH IS EMERGING', critical='CRITICAL INCURSION. ACT NOW', final='WORLDS IN CONTACT', held='REALITY HOLDS', stabilized='REALITY STABILIZED', severed='TARGET EARTH DESTROYED', target_locked='TARGET EARTH LOCKED', collapse='COLLISION UNAVOIDABLE', icing_heavy='ICE IS WEIGHING DOWN THE SUIT', icing_severe='THRUSTERS ABOUT TO FREEZE', ice_gone='ARMOR FREE OF ICE', escaped='YOU GOT OUT. YOUR EARTH DID NOT', new_earth='ANOTHER EARTH. THIS ONE IS WHOLE').items(): N(k, v)
    L[f'death.attack.{NS}.debris'] = '%1$s was hit by flying debris'; L[f'death.attack.{NS}.debris.player'] = '%1$s was hit by flying debris while fighting %2$s'
    L[f'entity.{NS}.rift'] = 'Fracture'; L[f'hud.{NS}.ice'] = 'ICE %s%%'; L[f'hud.{NS}.degrees'] = '%s °C'; L[f'command.{NS}.ice'] = 'Ice on %s suits set to %s%%'
    for k, v in dict(stability='REALITY STABILITY', next_phase='NEXT PHASE IN %s:%s', over_in='OVER IN %s:%s', escape='GET OFF THE PLANET: %s M TO SPACE', clear='YOU ARE CLEAR OF THE PLANET', escaped='YOU ESCAPED').items(): L[f'hud.{NS}.{k}'] = v
    T = lambda k, *v: L.update({f'tooltip.{NS}.{k}': v[0]})
    for k, v in dict(multiverse_monitor='Shows every known Earth, how stable reality is and what can be done', omega_forge='Fabricates what no gantry can: alloys, quantum parts and strategic devices', dimensional_scanner='Finds other Earths, marks a target and opens a gate to it',
                     spatial_anchor='Holds space together in a radius of 48 blocks and slows an incursion', reality_stabilizer='Pushes an approaching Earth away, if somebody keeps it in resonance', earthbreaker='Destroys the chosen alternate Earth. For good').items(): T(k, v)
    T('machine_space', 'Needs %s × %s × %s blocks of free space')
    for k, v in {'machine_space': 'Not enough room: %s × %s × %s blocks have to be free', 'rescued': 'That Earth is gone. You were pulled back home', 'new_earth': 'Welcome to Earth %s. Seed: %s', 'scan_found': 'Found: %s', 'scan_nothing': 'Nothing new out there', 'gate_space': 'There is no room for a gate in front of the scanner',
                 'breaker_countdown': 'Earthbreaker fires in %s', 'breaker_aborted': 'The Earthbreaker was stopped'}.items(): L[f'message.{NS}.{k}'] = v
    X = lambda p, **d: [L.__setitem__(f'screen.{NS}.{p}.{k}', v) for k, v in d.items()]
    X('omega', projects='PROJECTS', select='Choose a project', cost='%s SE', made='built: %s', progress='FABRICATION', hoppers='HOPPERS', draw='Draws %s SE/t', left='%s s left', power='Stored: %s / %s SE', start='FABRICATE', abort='ABORT', repeat_on='REPEAT: ON', repeat_off='REPEAT: OFF')
    X('omega.stage', preparation='Preparing materials', fabrication='Fabricating parts', assembly='Assembling', energizing='Charging the core', calibration='Calibrating')
    X('omega.status', idle='No project', missing='Materials missing', ready='Ready', running='Running', no_power='Not enough energy', blocked='Output is full')
    X('monitor', chart='KNOWN EARTHS', log='PAST INCURSIONS', log_empty='None so far', no_power='NO ENERGY', unknown='Unknown signal', day='Day %s', km='%s km', mkm='%s M km', state='Status', distance='Distance', risk='Risk', checks='Chance', chance='%s %% every %s min', anchors='Anchors', incursion='Incursion', progress='Progress', stability='Stability', left='Time left', hold='slowed by %s %%', options='Can help: %s')
    L[f'screen.{NS}.monitor.hold'] = '-%s %% (%s anchors)'
    X('monitor.label', hold='Held back')
    X('monitor.state', gone='Destroyed', here='You are here', apart='Apart', affected='Incursion here', coming='Approaching')
    for i, v in enumerate(('None', 'Drifting closer', 'Incursion', 'Extreme')): L[f'screen.{NS}.monitor.risk.{i}'] = v
    X('scanner', view='SCANNER', found='EARTHS', scan='SCAN', gate_open='OPEN GATE', gate_close='CLOSE GATE', scanning='Listening ...', nothing='No target chosen')
    X('anchor', on='SWITCH ON', off='SWITCH OFF', state='Status', holding='Holding', no_power='No energy', is_off='Off', radius='Radius', blocks='%s blocks', draw='Draws', se='%s SE/t', closed='Fractures closed', others='Anchors on this Earth', effect='Fractures in its field close. Every anchor slows an incursion down.')
    X('stabilizer', resonance='RESONANCE', start='START', stop='STOP', lock='Lock', heat='Heat', cooling='Overheated. Cooling down: %s s', done='Reality is locked', help='Keep the needle in the green with A and D', nothing='There is no incursion to work against', power='Needs at least %s SE to start', ready='Ready to push %s away')
    X('stabilizer.state', idle='STANDBY', running='STABILIZING', cooling='OVERHEATED', done='LOCKED')
    X('breaker', targets='TARGETS', checks='BEFORE FIRING', need_target='Target chosen', need_power='Fully charged', need_lens='Singularity Lens in place', need_sky='Open sky above', energy='Energy: %s / %s SE', fire='FIRE', confirm='PRESS AGAIN TO FIRE', abort='ABORT', no_target='NO TARGET')
    X('breaker.state', idle='STANDBY', charging='CHARGING', firing='FIRING', cooling='COOLING DOWN')
    for k, v in dict(forge_run='Omega Forge works', forge_stage='Forge changes its stage', forge_arm='Forge arm moves', forge_triumph='Project completed', anchor_hum='Spatial Anchor hums', scan_ping='Scanner pings', stabilizer_run='Reality Stabilizer resonates', stabilizer_fail='Reality Stabilizer fails', ring_spin='Rings turn', breaker_charge='Earthbreaker charges', breaker_fire='Earthbreaker fires', earth_shatter='An Earth breaks apart',
                     gate_cross='Somebody crosses a gate', rift_open='Reality tears open', rift_close='A fracture closes', rift_hit='A fracture is hit', rift_hum='A fracture hums', incursion_begin='The air feels wrong', incursion_phase='Reality groans', incursion_crack='The planet cracks', incursion_tremor='The ground trembles', incursion_whisper='Echoes from another Earth', incursion_held='Reality settles', incursion_collapse='Two worlds collide',
                     ice_grow='Ice creaks', ice_break='Ice breaks off', ice_drip='Water drips', storm_wind='Wind howls', tornado_roar='A tornado roars', thunder_near='Thunder cracks', thunder_far='Distant thunder', incursion_drone='The sky hums', forge_done='The piece is done').items(): L.setdefault(f'subtitles.{NS}.{k}', v)
