"""Writes every JSON file of the mod: models, block states, language, recipes, loot, tags, world generation, advancements."""
import json, os, shutil
import quests, multiverse
BASE = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), 'src/main/resources')
NS = 'orbitwright'
n_files = 0


def w(path, obj):
    global n_files
    p = os.path.join(BASE, path); os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, 'w', encoding='utf-8', newline='\n') as f: json.dump(obj, f, indent=1, ensure_ascii=False)
    n_files += 1


A = f'assets/{NS}'; DT = f'data/{NS}'
S = lambda n: f'{NS}:{n}'
ID = lambda n: n if ':' in n else (S(n) if n in OWN else 'minecraft:' + n)

SUITS = ['mk_1', 'mk_2', 'mk_3', 'mk_4', 'mk_5', 'mk_42', 'mk_43', 'mk_44', 'mk_50', 'mk_85', 'mk_100']
SLOTS = ['helmet', 'chestplate', 'left_arm', 'right_arm', 'left_leg', 'right_leg']
MACHINES = {'flux_core_generator': 'Flux Core Generator', 'energy_storage': 'Energy Storage Unit', 'component_fabricator': 'Suit Component Fabricator', 'assembly_table': 'Advanced Assembly Table',
            'research_computer': 'Research Computer', 'holo_display': 'Holographic Suit Display', 'charging_station': 'Suit Charging Station', 'armor_bay': 'Armor Bay', 'robot_dock': 'Robot Charging Station', 'forge_anvil': 'Forge Anvil'}
ORES = {'titanium_ore': ('Titanium Ore', 'stone', 'titanium'), 'deepslate_titanium_ore': ('Deepslate Titanium Ore', 'deepslate', 'titanium'),
        'palladium_ore': ('Palladium Ore', 'stone', 'palladium'), 'deepslate_palladium_ore': ('Deepslate Palladium Ore', 'deepslate', 'palladium')}
ITEMS = dict(quest_book='Quest Book', scrap_metal='Scrap Metal', raw_titanium='Raw Titanium', titanium_ingot='Titanium Ingot', raw_palladium='Raw Palladium', palladium_ingot='Palladium Ingot', gold_titanium_ingot='Gold-Titanium Alloy Ingot',
             iron_plate='Iron Armor Plate', titanium_plate='Titanium Armor Plate', gold_titanium_plate='Gold-Titanium Armor Plate', nanites='Nanites', servo_motor='Servo Motor', heavy_servo='Heavy Servo Motor',
             hydraulic_piston='Hydraulic Actuator', precision_circuit='Precision Circuit Board', quantum_processor='Quantum Processor', pulsar_emitter='Pulsar Emitter', flight_thruster='Flight Thruster', hud_visor='HUD Visor',
             power_cell='Power Cell', data_chip='Research Data Chip', mini_flux_core='Miniature Flux Core', palladium_core='Palladium Reactor Core', flux_core='Flux Core', exotic_core='Exotic Matter Core',
             orbital_uplink='Orbital Uplink "Cradle"', jim_earpiece='JIM Earpiece', helium_3='Helium-3', fusion_core='Helium-3 Fusion Core', reactor_upgrade='Reactor Output Upgrade', thruster_upgrade='Thruster Efficiency Upgrade', pulsar_upgrade='Pulsar Focus Upgrade', plating_upgrade='Reinforced Plating Upgrade')
MOON = dict(moon_dust='Moon Dust', lunar_rock='Lunar Rock', lunar_basalt='Lunar Basalt', lunar_titanium_ore='Lunar Titanium Ore', lunar_ice='Lunar Ice', helium_crystal='Helium-3 Crystal', habitat_panel='Habitat Panel', habitat_lamp='Habitat Lamp', gold_foil='Gold Foil', life_support_unit='Life Support Unit')
SITES = dict(lunar_landing_site=(14, 5, 730114, 'Landing Site'), lunar_research_station=(26, 9, 730226, 'Abandoned Research Station'), lunar_foundry=(38, 14, 730338, 'Stark Solutions Foundry'))
PIECES = [f'{s}_{p}' for s in SUITS for p in SLOTS]
OWN = {*multiverse.ITEMS, *multiverse.BLOCKS, *multiverse.MACHINES, *ITEMS, *MACHINES, *ORES, *PIECES, *MOON, 'assembly_gantry', 'power_cable', 'titanium_block', 'mk_5_case', 'starship', 'forging_hammer', 'workshop_bot'}


# ---------------------------------------------------------------- models
def models():
    for i in ITEMS: w(f'{A}/models/item/{i}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': S('item/' + i)}})
    small = {'firstperson_righthand': {'rotation': [0, -90, 25], 'translation': [1.13, 3.2, 1.13], 'scale': [.34] * 3}, 'firstperson_lefthand': {'rotation': [0, 90, -25], 'translation': [1.13, 3.2, 1.13], 'scale': [.34] * 3},
             'thirdperson_righthand': {'rotation': [0, 0, 0], 'translation': [0, 3, 1], 'scale': [.26] * 3}, 'thirdperson_lefthand': {'rotation': [0, 0, 0], 'translation': [0, 3, 1], 'scale': [.26] * 3}}
    w(f'{A}/models/item/jim_earpiece.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': S('item/jim_earpiece')}, 'display': small})
    block_display = {'gui': {'rotation': [30, 45, 0], 'translation': [0, 0, 0], 'scale': [.625] * 3}, 'ground': {'rotation': [0, 0, 0], 'translation': [0, 3, 0], 'scale': [.3] * 3}, 'fixed': {'rotation': [0, 180, 0], 'translation': [0, 0, 0], 'scale': [.5] * 3},
                     'thirdperson_righthand': {'rotation': [75, 45, 0], 'translation': [0, 2.5, 0], 'scale': [.375] * 3}, 'firstperson_righthand': {'rotation': [0, 45, 0], 'translation': [0, 0, 0], 'scale': [.4] * 3},
                     'firstperson_lefthand': {'rotation': [0, 225, 0], 'translation': [0, 0, 0], 'scale': [.4] * 3}, 'head': {'scale': [1, 1, 1]}}
    for m in (*MACHINES, *multiverse.MACHINES, 'assembly_gantry', 'mk_5_case', 'starship', 'workshop_bot'): w(f'{A}/models/item/{m}.json', {'parent': 'minecraft:builtin/entity', 'textures': {'particle': S('block/machine')}, 'display': block_display})
    # held like any tool, but it is a real model
    w(f'{A}/models/item/forging_hammer.json', {'parent': 'minecraft:builtin/entity', 'textures': {'particle': S('block/machine')}, 'display': {
        'thirdperson_righthand': {'rotation': [0, -90, 55], 'translation': [0, 4, .5], 'scale': [.95] * 3}, 'thirdperson_lefthand': {'rotation': [0, 90, -55], 'translation': [0, 4, .5], 'scale': [.95] * 3},
        'firstperson_righthand': {'rotation': [0, -90, 25], 'translation': [1.13, 3.2, 1.13], 'scale': [.56] * 3}, 'firstperson_lefthand': {'rotation': [0, 90, -25], 'translation': [1.13, 3.2, 1.13], 'scale': [.56] * 3},
        'ground': {'translation': [0, 2, 0], 'scale': [.55] * 3}, 'fixed': {'rotation': [0, 180, 0]}, 'gui': {'rotation': [8, 14, 0], 'scale': [1.04] * 3}}})
    piece_display = {'gui': {'rotation': [12, 28, 0], 'scale': [1, 1, 1]}, 'ground': {'translation': [0, 3, 0], 'scale': [.5] * 3}, 'fixed': {'rotation': [0, 180, 0], 'scale': [.9] * 3},
                     'thirdperson_righthand': {'rotation': [60, 0, 0], 'translation': [0, 1.5, 1], 'scale': [.34] * 3}, 'firstperson_righthand': {'rotation': [4, -150, 0], 'translation': [1.1, 2.6, .8], 'scale': [.3] * 3}}
    for p in PIECES: w(f'{A}/models/item/{p}.json', {'parent': 'minecraft:builtin/entity', 'textures': {'particle': S('block/machine')}, 'display': piece_display})
    # machines are drawn by block entity renderers; the model only supplies break particles
    w(f'{A}/models/block/machine.json', {'textures': {'particle': S('block/machine')}})
    for m in (*MACHINES, *multiverse.MACHINES, 'assembly_gantry', 'mk_5_case'): w(f'{A}/blockstates/{m}.json', {'variants': {'': {'model': S('block/machine')}}})
    faces = lambda t: {d: {'uv': [0, 0, 16, 16], 'texture': t, 'cullface': d} for d in ('north', 'south', 'east', 'west', 'up', 'down')}
    for o, (_, base, metal) in ORES.items():
        side = 'minecraft:block/' + base; f = faces('#base')
        if base == 'deepslate':
            for d in ('up', 'down'): f[d] = {**f[d], 'texture': '#end'}
        w(f'{A}/models/block/{o}.json', {'parent': 'minecraft:block/block', 'textures': {'base': side, 'end': 'minecraft:block/deepslate_top' if base == 'deepslate' else side, 'ore': S(f'block/{metal}_ore_overlay'), 'particle': side},
                                         'elements': [{'from': [0, 0, 0], 'to': [16, 16, 16], 'faces': f}, {'from': [0, 0, 0], 'to': [16, 16, 16], 'faces': faces('#ore')}]})
        w(f'{A}/blockstates/{o}.json', {'variants': {'': {'model': S('block/' + o)}}}); w(f'{A}/models/item/{o}.json', {'parent': S('block/' + o)})
    w(f'{A}/models/block/titanium_block.json', {'parent': 'minecraft:block/cube_all', 'textures': {'all': S('block/titanium_block')}})
    w(f'{A}/blockstates/titanium_block.json', {'variants': {'': {'model': S('block/titanium_block')}}}); w(f'{A}/models/item/titanium_block.json', {'parent': S('block/titanium_block')})
    # the ground of the Moon is tinted by the sunlight that reaches it, see LunarLight
    w(f'{A}/models/block/lunar_cube.json', {'parent': 'minecraft:block/block', 'textures': {'particle': '#all'}, 'elements': [{'from': [0, 0, 0], 'to': [16, 16, 16], 'faces': {d: {'uv': [0, 0, 16, 16], 'texture': '#all', 'cullface': d, 'tintindex': 0} for d in ('north', 'south', 'east', 'west', 'up', 'down')}}]})
    for m in MOON:
        if m == 'helium_crystal':
            w(f'{A}/models/block/{m}.json', {'parent': 'minecraft:block/cross', 'textures': {'cross': S('block/' + m)}}); w(f'{A}/models/item/{m}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': S('block/' + m)}})
            w(f'{A}/blockstates/{m}.json', {'variants': {f'facing={d}': {'model': S('block/' + m), **r} for d, r in dict(up={}, down={'x': 180}, north={'x': 90}, south={'x': 90, 'y': 180}, east={'x': 90, 'y': 90}, west={'x': 90, 'y': 270}).items()}}); continue
        tinted = m in ('moon_dust', 'lunar_rock', 'lunar_basalt', 'lunar_titanium_ore')
        if m == 'life_support_unit': w(f'{A}/models/block/{m}.json', {'parent': 'minecraft:block/cube_bottom_top', 'textures': {'top': S('block/life_support_top'), 'bottom': S('block/machine'), 'side': S('block/' + m)}})
        else: w(f'{A}/models/block/{m}.json', {'parent': S('block/lunar_cube') if tinted else 'minecraft:block/cube_all', 'textures': {'all': S('block/' + m)}})
        w(f'{A}/blockstates/{m}.json', {'variants': {'': [{'model': S('block/' + m), **({'y': y} if y else {})} for y in (0, 90, 180, 270)] if m in ('moon_dust', 'lunar_rock', 'lunar_basalt') else {'model': S('block/' + m)}}})
        w(f'{A}/models/item/{m}.json', {'parent': S('block/' + m)})
    core = {'from': [5, 5, 5], 'to': [11, 11, 11], 'faces': {d: {'uv': [0, 0, 16, 16], 'texture': '#core'} for d in ('north', 'south', 'east', 'west', 'up', 'down')}}
    w(f'{A}/models/block/power_cable_core.json', {'parent': 'minecraft:block/block', 'textures': {'core': S('block/power_cable_core'), 'particle': S('block/power_cable')}, 'elements': [core]})
    arm = {'from': [5.5, 5.5, 0], 'to': [10.5, 10.5, 5], 'faces': {'north': {'uv': [5.5, 5.5, 10.5, 10.5], 'texture': '#core', 'cullface': 'north'}, 'east': {'uv': [0, 3, 5, 13], 'texture': '#cable'}, 'west': {'uv': [0, 3, 5, 13], 'texture': '#cable'},
                                                                   'up': {'uv': [0, 3, 5, 13], 'texture': '#cable', 'rotation': 90}, 'down': {'uv': [0, 3, 5, 13], 'texture': '#cable', 'rotation': 90}}}
    w(f'{A}/models/block/power_cable_side.json', {'parent': 'minecraft:block/block', 'textures': {'cable': S('block/power_cable'), 'core': S('block/power_cable_core'), 'particle': S('block/power_cable')}, 'elements': [arm]})
    rot = {'north': {}, 'east': {'y': 90}, 'south': {'y': 180}, 'west': {'y': 270}, 'up': {'x': 270}, 'down': {'x': 90}}
    w(f'{A}/blockstates/power_cable.json', {'multipart': [{'apply': {'model': S('block/power_cable_core')}}, *({'when': {d: 'true'}, 'apply': {'model': S('block/power_cable_side'), **r}} for d, r in rot.items())]})
    back = json.loads(json.dumps(arm)); back['from'], back['to'] = [5.5, 5.5, 11], [10.5, 10.5, 16]; back['faces']['south'] = {**back['faces'].pop('north')}
    for m in (arm, back):
        for f in m['faces'].values(): f.pop('cullface', None)
    w(f'{A}/models/item/power_cable.json', {'parent': 'minecraft:block/block', 'textures': {'cable': S('block/power_cable'), 'core': S('block/power_cable_core'), 'particle': S('block/power_cable')}, 'elements': [core, arm, back],
                                            'display': {'gui': {'rotation': [30, 225, 0], 'scale': [.9] * 3}}})
    for p, k in dict(thruster=[f'thruster_{i}' for i in range(6)], plasma=[f'plasma_{i}' for i in range(4)], shockwave=['shockwave'], spark=['spark'], nanite=['nanite'], flake=['flake'], steam=[f'steam_{i}' for i in range(4)], haze=[f'steam_{i}' for i in range(4)], moon_dust=[f'moon_dust_{i}' for i in range(3)], arc=[f'arc_{i}' for i in range(4)]).items(): w(f'{A}/particles/{p}.json', {'textures': [S(x) for x in k]})


# ---------------------------------------------------------------- recipes
CRAFT = {}      # name -> (pattern, key, result, count)
CRAFT.update(
    iron_plate=(['I', 'I'], dict(I='iron_ingot'), 'iron_plate', 2), titanium_plate=(['T', 'T'], dict(T='titanium_ingot'), 'titanium_plate', 2), gold_titanium_plate=(['T', 'T'], dict(T='gold_titanium_ingot'), 'gold_titanium_plate', 2),
    titanium_block=(['TTT', 'TTT', 'TTT'], dict(T='titanium_ingot'), 'titanium_block', 1),
    servo_motor=([' P ', 'CRC', ' P '], dict(P='iron_plate', C='copper_ingot', R='redstone'), 'servo_motor', 2),
    hydraulic_piston=(['P', 'V', 'S'], dict(P='iron_plate', V='piston', S='servo_motor'), 'hydraulic_piston', 2),
    heavy_servo=(['PSP', 'HBH', 'PSP'], dict(P='titanium_plate', S='servo_motor', H='hydraulic_piston', B='iron_block'), 'heavy_servo', 1),
    precision_circuit=(['CRC', 'RGR', 'CRC'], dict(C='copper_ingot', R='redstone', G='gold_ingot'), 'precision_circuit', 2),
    data_chip=(['LRL', ' C ', ' P '], dict(L='lapis_lazuli', R='redstone', C='precision_circuit', P='paper'), 'data_chip', 2),
    power_cell=(['PCP', 'GBG', 'PCP'], dict(P='iron_plate', C='copper_ingot', G='glass_pane', B='redstone_block'), 'power_cell', 2),
    mini_flux_core=(['CRC', 'RPR', 'CRC'], dict(C='copper_ingot', R='redstone', P='palladium_ingot'), 'mini_flux_core', 1),
    palladium_core=(['TPT', 'PMP', 'TPT'], dict(T='titanium_plate', P='palladium_ingot', M='mini_flux_core'), 'palladium_core', 1),
    power_cable=(['CCC', 'RRR', 'CCC'], dict(C='copper_ingot', R='redstone'), 'power_cable', 12),
    flux_core_generator=(['PGP', 'CMC', 'PBP'], dict(P='iron_plate', G='glass', C='precision_circuit', M='mini_flux_core', B='iron_block'), 'flux_core_generator', 1),
    energy_storage=(['PLP', 'LCL', 'PLP'], dict(P='iron_plate', L='power_cell', C='precision_circuit'), 'energy_storage', 1),
    component_fabricator=(['PGP', 'SCS', 'PHP'], dict(P='iron_plate', G='glass', S='servo_motor', C='precision_circuit', H='hydraulic_piston'), 'component_fabricator', 1),
    assembly_table=(['SPS', ' C ', 'PTP'], dict(S='servo_motor', P='iron_plate', C='precision_circuit', T='crafting_table'), 'assembly_table', 1),
    research_computer=(['GGG', 'CDC', 'PRP'], dict(G='glass_pane', C='precision_circuit', D='data_chip', P='iron_plate', R='redstone_block'), 'research_computer', 1),
    holo_display=([' A ', 'CGC', 'PPP'], dict(A='amethyst_shard', C='precision_circuit', G='glass', P='iron_plate'), 'holo_display', 1),
    charging_station=(['L L', 'SCS', 'PPP'], dict(L='power_cell', S='servo_motor', C='precision_circuit', P='iron_plate'), 'charging_station', 1),
    armor_bay=(['PLP', 'GCG', 'PSP'], dict(P='titanium_plate', L='power_cell', G='glass', C='charging_station', S='servo_motor'), 'armor_bay', 1),
    robot_dock=(['PCP', 'LSL', 'PPP'], dict(P='iron_plate', C='precision_circuit', L='power_cell', S='servo_motor'), 'robot_dock', 1),
    forging_hammer=(['III', 'ISI', ' S '], dict(I='iron_ingot', S='stick'), 'forging_hammer', 1), forge_anvil=(['SBS', 'SFS', 'CCC'], dict(S='scrap_metal', B='iron_block', F='campfire', C='cobblestone'), 'forge_anvil', 1),
    jim_earpiece=([' RC', 'PDA', ' P '], dict(R='redstone', C='precision_circuit', P='iron_plate', D='data_chip', A='amethyst_shard'), 'jim_earpiece', 1),
    starship=(['TGT', 'FRF', 'HCH'], dict(T='gold_titanium_plate', G='glass', F='flight_thruster', R='flux_core', H='heavy_servo', C='research_computer'), 'starship', 1),
    assembly_gantry=(['HSH', 'CMC', 'BPB'], dict(H='hydraulic_piston', S='servo_motor', C='precision_circuit', M='mini_flux_core', B='iron_block', P='power_cell'), 'assembly_gantry', 1))
CRAFT.update(
    habitat_panel=(['PQP', 'Q Q', 'PQP'], dict(P='iron_plate', Q='quartz'), 'habitat_panel', 8), habitat_lamp=(['PGP', 'GRG', 'PGP'], dict(P='habitat_panel', G='glowstone_dust', R='redstone'), 'habitat_lamp', 4),
    gold_foil=([' G ', 'GPG', ' G '], dict(G='gold_ingot', P='iron_plate'), 'gold_foil', 8), life_support_unit=(['PGP', 'CIC', 'PMP'], dict(P='titanium_plate', G='glass', C='precision_circuit', I='packed_ice', M='power_cell'), 'life_support_unit', 1),
    life_support_unit_from_lunar_ice=(['PGP', 'CIC', 'PMP'], dict(P='titanium_plate', G='glass', C='precision_circuit', I='lunar_ice', M='power_cell'), 'life_support_unit', 2))
SHAPELESS = dict(quest_book=(['book', 'copper_ingot'], 'quest_book', 1), scrap_metal=(['iron_ingot', 'cobblestone'], 'scrap_metal', 3), scrap_metal_from_raw_iron=(['raw_iron'], 'scrap_metal', 3), scrap_metal_from_bucket=(['bucket'], 'scrap_metal', 9), scrap_metal_from_minecart=(['minecart'], 'scrap_metal', 15), water_bucket=(['lunar_ice', 'lunar_ice', 'bucket'], 'minecraft:water_bucket', 1), gold_titanium_ingot=(['titanium_ingot'] * 3 + ['gold_ingot'], 'gold_titanium_ingot', 4), titanium_ingot_from_block=(['titanium_block'], 'titanium_ingot', 9))
SMELT = [('lunar_titanium_ore', 'titanium_ingot', .8), ('raw_titanium', 'titanium_ingot', .8), ('raw_palladium', 'palladium_ingot', 1.), *((o, m[2] + '_ingot', .8) for o, m in ORES.items())]
FAB = dict(     # ingredients, result count, energy, ticks
    iron_plate=(dict(iron_ingot=2), 3, 800, 40), titanium_plate=(dict(titanium_ingot=2), 3, 1200, 50), gold_titanium_plate=(dict(gold_titanium_ingot=2), 3, 1600, 60),
    servo_motor=(dict(iron_plate=2, copper_ingot=1, redstone=1), 4, 1200, 50), precision_circuit=(dict(copper_ingot=2, redstone=2, gold_ingot=1), 4, 1600, 60), heavy_servo=(dict(servo_motor=3, hydraulic_piston=2, titanium_plate=2), 1, 6000, 120),
    hud_visor=(dict(glass_pane=3, precision_circuit=2, amethyst_shard=1, titanium_plate=1), 1, 4000, 80), pulsar_emitter=(dict(titanium_plate=2, precision_circuit=1, power_cell=1, amethyst_shard=2), 1, 8000, 120),
    flight_thruster=(dict(titanium_plate=3, servo_motor=1, power_cell=1, blaze_powder=2), 1, 8000, 120), flux_core=(dict(palladium_core=1, power_cell=2, precision_circuit=3, titanium_plate=4), 1, 20000, 200),
    quantum_processor=(dict(precision_circuit=3, diamond=1, ender_pearl=1, amethyst_shard=4), 1, 16000, 160), nanites=(dict(gold_titanium_ingot=3, quantum_processor=1, redstone=8, netherite_scrap=1), 16, 40000, 240),
    workshop_bot=(dict(minecart=1, heavy_servo=2, servo_motor=6, precision_circuit=4, iron_plate=8, power_cell=4), 1, 30000, 300),
    orbital_uplink=(dict(heavy_servo=6, flux_core=3, quantum_processor=6, netherite_ingot=4, gold_titanium_plate=48, flight_thruster=6), 1, 900000, 900),
    exotic_core=(dict(flux_core=1, nether_star=1, palladium_ingot=8, amethyst_shard=16, quantum_processor=2), 1, 200000, 600),
    fusion_core=(dict(exotic_core=1, helium_3=12, quantum_processor=2, gold_titanium_plate=6), 1, 400000, 900),
    reactor_upgrade=(dict(flux_core=1, power_cell=4, quantum_processor=1, gold_titanium_plate=2), 1, 40000, 240), thruster_upgrade=(dict(flight_thruster=2, quantum_processor=1, gold_titanium_plate=2), 1, 40000, 240),
    pulsar_upgrade=(dict(pulsar_emitter=2, quantum_processor=1, gold_titanium_plate=2), 1, 40000, 240), plating_upgrade=(dict(gold_titanium_plate=8, hydraulic_piston=2, netherite_scrap=1, precision_circuit=2), 1, 40000, 240))
G = lambda h, c, a, l, e, t: dict(helmet=h, chest=c, arms=a, legs=l, energy=e, time=t)
IP, TP, GT, SV, HY, CI, VI, EM, TH, QP, NA, LM = 'iron_plate', 'titanium_plate', 'gold_titanium_plate', 'servo_motor', 'hydraulic_piston', 'precision_circuit', 'hud_visor', 'pulsar_emitter', 'flight_thruster', 'quantum_processor', 'nanites', 'living_metal'
FAB.update(multiverse.FAB)

GANTRY = dict(
    # not made in the gantry at all, but on an anvil: see ForgeBlockEntity
    mk_1=G({'scrap_metal': 6, 'leather': 1}, {'scrap_metal': 12, 'mini_flux_core': 1, 'leather': 2}, {'scrap_metal': 16, 'redstone': 4, 'flint_and_steel': 1}, {'scrap_metal': 18, 'piston': 2}, 0, 900),
    mk_2=G({TP: 5, VI: 1, CI: 2}, {TP: 10, 'palladium_core': 1, CI: 4, SV: 2}, {TP: 8, EM: 2, SV: 4}, {TP: 10, TH: 2, SV: 4, HY: 2}, 150_000, 1100),
    mk_3=G({GT: 5, VI: 1, CI: 3, 'red_dye': 1}, {GT: 12, 'flux_core': 1, CI: 5, SV: 3, 'red_dye': 3}, {GT: 9, EM: 2, SV: 5, 'tnt': 2, 'red_dye': 2}, {GT: 11, TH: 2, SV: 5, HY: 2, 'red_dye': 2}, 300_000, 1200),
    mk_4=G({GT: 6, VI: 1, CI: 4, 'red_dye': 1}, {GT: 13, 'flux_core': 1, 'power_cell': 4, CI: 6, 'red_dye': 3}, {GT: 10, EM: 3, SV: 6, 'diamond': 4, 'red_dye': 2}, {GT: 12, TH: 3, SV: 6, 'red_dye': 2}, 420_000, 1300),
    mk_5=G({TP: 4, VI: 1, CI: 3, 'red_dye': 1}, {TP: 9, 'flux_core': 1, CI: 4, SV: 6, 'red_dye': 2}, {TP: 6, EM: 2, SV: 6, 'red_dye': 1}, {TP: 8, TH: 2, SV: 6, HY: 4, 'red_dye': 1}, 380_000, 1200),
    mk_42=G({GT: 6, VI: 1, QP: 1}, {GT: 14, 'flux_core': 1, QP: 2, 'power_cell': 4, SV: 6}, {GT: 10, EM: 2, TH: 2, QP: 1, SV: 8}, {GT: 12, TH: 4, QP: 1, SV: 8}, 800_000, 1500),
    mk_43=G({GT: 8, VI: 1, QP: 2}, {GT: 18, 'flux_core': 2, QP: 3, 'power_cell': 6, SV: 6}, {GT: 14, EM: 4, TH: 2, QP: 2, SV: 8}, {GT: 16, TH: 4, QP: 2, SV: 8, HY: 4}, 1_200_000, 1600),
    mk_44=G({GT: 16, VI: 1, QP: 2, 'heavy_servo': 2}, {GT: 42, 'flux_core': 3, QP: 4, 'heavy_servo': 6, 'netherite_ingot': 2}, {GT: 32, EM: 4, 'heavy_servo': 8, 'netherite_ingot': 1, HY: 8}, {GT: 38, TH: 6, 'heavy_servo': 8, 'netherite_ingot': 1, HY: 8}, 2_500_000, 2400),
    mk_50=G({NA: 16, VI: 1, QP: 2}, {NA: 44, 'exotic_core': 1, QP: 4}, {NA: 28, EM: 3, QP: 2}, {NA: 32, TH: 4, QP: 2}, 3_500_000, 2000),
    mk_85=G({NA: 28, VI: 1, QP: 4, 'gold_titanium_ingot': 4}, {NA: 72, 'exotic_core': 2, QP: 6, 'netherite_ingot': 2, 'gold_titanium_ingot': 8}, {NA: 44, EM: 4, QP: 4, 'netherite_ingot': 1}, {NA: 52, TH: 6, QP: 4, 'netherite_ingot': 1}, 6_000_000, 2600),
    # needs all four other Earths, the Moon and a dozen nether stars
    mk_100=G({LM: 16, 'entangled_core': 1, 'singularity_lens': 1}, {LM: 48, 'fusion_core': 4, 'entangled_core': 2, 'netherite_block': 2}, {LM: 28, 'field_coil': 4, 'entangled_core': 2, 'singularity_lens': 1}, {LM: 36, 'quantum_cell': 6, 'entangled_core': 1, 'netherite_block': 1}, 24_000_000, 3600))


def recipes():
    ing = lambda n: {'item': ID(n)}
    def book(name, need):
        rid = S(name); w(f'{DT}/advancement/recipes/misc/{name}.json', {'parent': 'minecraft:recipes/root', 'criteria': {'has_item': {'trigger': 'minecraft:inventory_changed', 'conditions': {'items': [{'items': ID(need)}]}},
                         'has_the_recipe': {'trigger': 'minecraft:recipe_unlocked', 'conditions': {'recipe': rid}}}, 'requirements': [['has_the_recipe', 'has_item']], 'rewards': {'recipes': [rid]}})
    for n, (pat, key, res, c) in CRAFT.items():
        assert set(''.join(pat)) - {' '} == set(key), n
        w(f'{DT}/recipe/{n}.json', {'type': 'minecraft:crafting_shaped', 'category': 'misc', 'pattern': pat, 'key': {k: ing(v) for k, v in key.items()}, 'result': {'id': S(res), 'count': c}})
        book(n, next((v for v in key.values() if v in OWN), next(iter(key.values()))))
    for n, (l, res, c) in SHAPELESS.items(): w(f'{DT}/recipe/{n}.json', {'type': 'minecraft:crafting_shapeless', 'category': 'misc', 'ingredients': [ing(i) for i in l], 'result': {'id': ID(res), 'count': c}}); book(n, l[0])
    for src, res, xp in SMELT:
        for kind, t in (('smelting', 200), ('blasting', 100)):
            n = f'{res}_from_{kind}_{src}'; w(f'{DT}/recipe/{n}.json', {'type': 'minecraft:' + kind, 'category': 'misc', 'ingredient': ing(src), 'result': {'id': S(res)}, 'experience': xp, 'cookingtime': t}); book(n, src)
    li = lambda d: [{'ingredient': ing(k), 'count': v} for k, v in d.items()]
    for n, (d, c, e, t) in FAB.items(): assert len(d) <= 6; w(f'{DT}/recipe/fabricating/{n}.json', {'type': S('fabricating'), 'ingredients': li(d), 'result': {'id': S(n), 'count': c}, 'energy': e, 'time': t})
    assert set(GANTRY) == set(SUITS)
    for n, g in GANTRY.items():
        kinds = {k for p in ('helmet', 'chest', 'arms', 'legs') for k in g[p]}; assert len(kinds) <= 10, (n, kinds)
        w(f'{DT}/recipe/gantry/{n}.json', {'type': S('gantry_assembly'), 'suit': n, **{p: li(g[p]) for p in ('helmet', 'chest', 'arms', 'legs')}, 'energy': g['energy'], 'time': g['time']})


# ---------------------------------------------------------------- loot, tags, world
MULTI = {}      # blocks of several parts: only one of them drops


def world():
    self_drop = lambda b: {'type': 'minecraft:block', 'pools': [{'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': S(b)}], 'conditions': [{'condition': 'minecraft:survives_explosion'}]}]}
    for b in ('armor_bay',): MULTI[b] = {'condition': 'minecraft:block_state_property', 'block': S(b), 'properties': {'part': '0'}}
    blocks = [*MACHINES, 'assembly_gantry', 'power_cable', 'titanium_block', 'moon_dust', 'lunar_rock', 'lunar_basalt', 'lunar_ice', 'habitat_panel', 'habitat_lamp', 'gold_foil', 'life_support_unit']
    for b in blocks:
        t = self_drop(b)
        if b in MULTI: t['pools'][0]['conditions'].append(MULTI[b])
        w(f'{DT}/loot_table/blocks/{b}.json', t)
    w(f'{DT}/loot_table/blocks/mk_5_case.json', {'type': 'minecraft:block', 'pools': [{'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': S('mk_5_case'), 'functions': [{'function': 'minecraft:copy_components', 'source': 'block_entity', 'include': [S('packed')]}]}]}]})
    drops = {o: ('raw_' + m, None) for o, (_, _, m) in ORES.items()} | {'lunar_titanium_ore': ('raw_titanium', (1, 3)), 'helium_crystal': ('helium_3', (1, 2))}
    for o, (drop, many) in drops.items():
        w(f'{DT}/loot_table/blocks/{o}.json', {'type': 'minecraft:block', 'pools': [{'rolls': 1, 'entries': [{'type': 'minecraft:alternatives', 'children': [
            {'type': 'minecraft:item', 'name': S(o), 'conditions': [{'condition': 'minecraft:match_tool', 'predicate': {'predicates': {'minecraft:enchantments': [{'enchantments': 'minecraft:silk_touch', 'levels': {'min': 1}}]}}}]},
            {'type': 'minecraft:item', 'name': S(drop), 'functions': [*([{'function': 'minecraft:set_count', 'count': {'type': 'minecraft:uniform', 'min': many[0], 'max': many[1]}}] if many else []), {'function': 'minecraft:apply_bonus', 'enchantment': 'minecraft:fortune', 'formula': 'minecraft:ore_drops'}, {'function': 'minecraft:explosion_decay'}]}]}]}]})
    tag = lambda path, vals: w(f'data/{path}.json', {'replace': False, 'values': vals})
    tag('minecraft/tags/block/mineable/pickaxe', [S(b) for b in (*blocks, *ORES, 'lunar_titanium_ore', 'helium_crystal', *(b for b in (*multiverse.BLOCKS, *multiverse.MACHINES) if b not in ('ash', 'lumen_moss', 'lumen_stem', 'lumen_cap', 'prism_sand'))) if b != 'moon_dust'])
    tag('minecraft/tags/block/mineable/shovel', [S('moon_dust'), S('ash'), S('prism_sand')]); tag('minecraft/tags/block/mineable/hoe', [S('lumen_moss'), S('lumen_cap')]); tag('minecraft/tags/block/mineable/axe', [S('lumen_stem')]); tag('minecraft/tags/block/needs_diamond_tool', [S(o) for o in multiverse.ORES])
    tag('minecraft/tags/block/needs_iron_tool', [S(o) for o in (*ORES, 'lunar_titanium_ore')] + [S('titanium_block')]); tag('minecraft/tags/block/needs_stone_tool', [S(b) for b in (*MACHINES, 'assembly_gantry')])
    tag('minecraft/tags/block/beacon_base_blocks', [S('titanium_block')]); tag('minecraft/tags/block/features_cannot_replace', [S('assembly_gantry')])
    for kind in ('block', 'item'):
        for m in ('titanium', 'palladium'): tag(f'c/tags/{kind}/ores/{m}', [S(f'{m}_ore'), S(f'deepslate_{m}_ore'), *([S('lunar_titanium_ore')] if m == 'titanium' else [])])
        tag(f'c/tags/{kind}/ores', ['#c:ores/titanium', '#c:ores/palladium']); tag(f'c/tags/{kind}/storage_blocks/titanium', [S('titanium_block')])
    for m in ('titanium', 'palladium'): tag(f'c/tags/item/ingots/{m}', [S(m + '_ingot')]); tag(f'c/tags/item/raw_materials/{m}', [S('raw_' + m)])
    for n, k in dict(pulsar='pulsar', corebeam='corebeam', flamethrower='flamethrower', impact='impact').items(): w(f'{DT}/damage_type/{n}.json', {'message_id': f'{NS}.{k}', 'exhaustion': .1, 'scaling': 'when_caused_by_living_non_player', **({'effects': 'burning'} if n == 'flamethrower' else {})})
    w(f'{DT}/damage_type/vacuum.json', {'message_id': f'{NS}.vacuum', 'exhaustion': 0, 'scaling': 'never', 'effects': 'drowning'})
    for t in ('bypasses_armor', 'bypasses_shield'): tag(f'minecraft/tags/damage_type/{t}', [S('vacuum')])
    tag('minecraft/tags/damage_type/no_impact', [S('vacuum')])                 # no air is no blow: it must not stop a jump
    tag('minecraft/tags/damage_type/is_projectile', [S('pulsar')]); tag('minecraft/tags/damage_type/is_fire', [S('flamethrower')]); tag('minecraft/tags/damage_type/no_knockback', [S('corebeam'), S('flamethrower'), S('vacuum')])
    tag('minecraft/tags/damage_type/is_player_attack', [S(x) for x in ('pulsar', 'corebeam', 'flamethrower', 'impact')])
    for m, size, count, lo, hi, air in (('titanium', 7, 9, -48, 56, 0.), ('palladium', 4, 6, -64, 20, .4)):
        w(f'{DT}/worldgen/configured_feature/{m}_ore.json', {'type': 'minecraft:ore', 'config': {'size': size, 'discard_chance_on_air_exposure': air, 'targets': [
            {'target': {'predicate_type': 'minecraft:tag_match', 'tag': 'minecraft:stone_ore_replaceables'}, 'state': {'Name': S(f'{m}_ore')}}, {'target': {'predicate_type': 'minecraft:tag_match', 'tag': 'minecraft:deepslate_ore_replaceables'}, 'state': {'Name': S(f'deepslate_{m}_ore')}}]}})
        w(f'{DT}/worldgen/placed_feature/{m}_ore.json', {'feature': S(f'{m}_ore'), 'placement': [{'type': 'minecraft:count', 'count': count}, {'type': 'minecraft:in_square'},
            {'type': 'minecraft:height_range', 'height': {'type': 'minecraft:trapezoid', 'min_inclusive': {'absolute': lo}, 'max_inclusive': {'absolute': hi}}}, {'type': 'minecraft:biome'}]})

    moon(); multiverse.write(w, S, ID)


# ---------------------------------------------------------------- the Moon
LOGS = {
    'lunar_landing_site': ('Checklist, Page 40', 'Unknown', ['Flag: planted. Took both of us. The ground is hard as concrete a hand below the dust.', 'If you read this: the Earth never moves in this sky. Keep it at the same place in your visor and you will never be lost.']),
    'lunar_research_station': ('Station Log', 'Dr. E. Halvorsen', ['Day 212. The drill broke through again. There are halls down there, old lava tubes. Some have an opening in the plain. Look for the round, black holes.', 'Day 219. Blue crystals on the walls, where the sun has never been. They glow. The lab says helium-3. Stark Solutions wants all of it.', 'Day 240. Micrometeorites in module A. We leave with the last lander. The dust is already on the floor.']),
    'lunar_foundry': ('Site 7 Briefing', 'Stark Solutions', ['Welcome to Site 7. The hall and the garden have air as long as the Life Support Unit runs. Outside they do not.', 'Helium-3 goes into the fabricator with an Exotic Matter Core. The result runs a generator at 2400 SE per tick and never burns out.', 'You weigh a sixth up here. Your boots do not know that. Land early.'])}


def moon():
    # both worlds have no weather, no mobs and no day of their own; the sky is drawn by the mod
    kind = dict(ultrawarm=False, natural=False, coordinate_scale=1, has_skylight=True, has_ceiling=False, ambient_light=0, fixed_time=6000, piglin_safe=False, bed_works=True, respawn_anchor_works=False, has_raids=False, infiniburn='#minecraft:infiniburn_overworld', monster_spawn_light_level=0, monster_spawn_block_light_limit=0)
    w(f'{DT}/dimension_type/moon.json', {**kind, 'min_y': -64, 'height': 384, 'logical_height': 384, 'effects': S('moon')}); w(f'{DT}/dimension_type/deep_space.json', {**kind, 'min_y': 0, 'height': 256, 'logical_height': 256, 'effects': S('deep_space')})
    w(f'{DT}/dimension/moon.json', {'type': S('moon'), 'generator': {'type': S('moon'), 'biome_source': {'type': 'minecraft:fixed', 'biome': S('moon')}}})
    w(f'{DT}/dimension/deep_space.json', {'type': S('deep_space'), 'generator': {'type': 'minecraft:flat', 'settings': {'biome': S('deep_space'), 'lakes': False, 'features': False, 'layers': [{'block': 'minecraft:air', 'height': 1}], 'structure_overrides': []}}})
    ores = dict(lunar_titanium=('lunar_titanium_ore', 9, 14, -60, 120), lunar_ice=('lunar_ice', 26, 3, -60, 40), lunar_iron=('minecraft:iron_ore', 7, 7, -60, 110), lunar_gold=('minecraft:gold_ore', 6, 3, -60, 40), lunar_diamond=('minecraft:deepslate_diamond_ore', 5, 2, -62, -10))
    for n, (block, size, count, lo, hi) in ores.items():
        w(f'{DT}/worldgen/configured_feature/{n}.json', {'type': 'minecraft:ore', 'config': {'size': size, 'discard_chance_on_air_exposure': 0., 'targets': [{'target': {'predicate_type': 'minecraft:block_match', 'block': S(b)}, 'state': {'Name': ID(block)}} for b in ('lunar_rock', 'lunar_basalt')]}})
        w(f'{DT}/worldgen/placed_feature/{n}.json', {'feature': S(n), 'placement': [{'type': 'minecraft:count', 'count': count}, {'type': 'minecraft:in_square'}, {'type': 'minecraft:height_range', 'height': {'type': 'minecraft:uniform', 'min_inclusive': {'absolute': lo}, 'max_inclusive': {'absolute': hi}}}, {'type': 'minecraft:biome'}]})
    for b in ('moon', 'deep_space'):
        w(f'{DT}/worldgen/biome/{b}.json', {'has_precipitation': False, 'temperature': .5, 'downfall': 0., 'effects': {'fog_color': 0, 'water_color': 4159204, 'water_fog_color': 329011, 'sky_color': 0}, 'spawners': {}, 'spawn_costs': {}, 'carvers': {},
                                                'features': [[], [], [], [], [], [], [S(n) for n in ores]] if b == 'moon' else []})
    for n, (spacing, separation, salt, _) in SITES.items():
        w(f'{DT}/worldgen/structure/{n}.json', {'type': S('lunar_site'), 'site': n, 'biomes': S('moon'), 'spawn_overrides': {}, 'step': 'surface_structures', 'terrain_adaptation': 'none'})
        w(f'{DT}/worldgen/structure_set/{n}.json', {'structures': [{'structure': S(n), 'weight': 1}], 'placement': {'type': 'minecraft:random_spread', 'spacing': spacing, 'separation': separation, 'salt': salt}})
        title, author, pages = LOGS[n]
        w(f'{DT}/loot_table/chests/{n}.json', {'type': 'minecraft:chest', 'pools': [{'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': 'minecraft:written_book', 'functions': [{'function': 'minecraft:set_book_cover', 'title': title, 'author': author, 'generation': 1}, {'function': 'minecraft:set_written_book_pages', 'mode': 'replace_all', 'pages': [json.dumps({'text': t}) for t in pages]}]}]},
            {'rolls': {'type': 'minecraft:uniform', 'min': LOOT[n][0], 'max': LOOT[n][1]}, 'entries': [{'type': 'minecraft:item', 'name': ID(i), 'weight': wt, 'functions': [{'function': 'minecraft:set_count', 'count': {'type': 'minecraft:uniform', 'min': a, 'max': b}}]} for i, wt, a, b in LOOT[n][2]]}]})


LOOT = dict(lunar_landing_site=(4, 7, [('gold_foil', 10, 2, 6), ('iron_plate', 10, 2, 6), ('precision_circuit', 6, 1, 3), ('golden_carrot', 6, 2, 5), ('spyglass', 2, 1, 1), ('data_chip', 5, 1, 2), ('helium_3', 2, 1, 2), ('power_cell', 5, 1, 2)]),
            lunar_research_station=(5, 9, [('helium_3', 8, 1, 4), ('data_chip', 8, 1, 4), ('titanium_ingot', 10, 2, 6), ('precision_circuit', 8, 1, 5), ('servo_motor', 7, 1, 4), ('amethyst_shard', 6, 3, 8), ('quantum_processor', 2, 1, 1), ('diamond', 4, 1, 3), ('palladium_ingot', 5, 1, 4), ('bread', 6, 2, 5)]),
            lunar_foundry=(6, 10, [('helium_3', 8, 2, 5), ('gold_titanium_plate', 10, 3, 8), ('quantum_processor', 5, 1, 2), ('power_cell', 8, 2, 5), ('pulsar_emitter', 4, 1, 1), ('flight_thruster', 4, 1, 1), ('flux_core', 2, 1, 1), ('thruster_upgrade', 1, 1, 1), ('reactor_upgrade', 1, 1, 1), ('data_chip', 8, 2, 5), ('golden_apple', 3, 1, 2), ('diamond', 5, 1, 4)]))


ADV = [  # id, parent, icon, title, text, frame, item that completes it
    ('root', None, 'mini_flux_core', 'Stark Solutions', 'Build a miniature flux core', 'task', 'mini_flux_core'),
    ('titanium', 'root', 'titanium_ingot', 'Better Than Iron', 'Smelt a titanium ingot', 'task', 'titanium_ingot'),
    ('power', 'root', 'flux_core_generator', 'Clean Energy', 'Craft a Flux Core Generator', 'task', 'flux_core_generator'),
    ('gantry', 'power', 'assembly_gantry', 'The Workshop', 'Craft the Assembly Gantry', 'goal', 'assembly_gantry'),
    ('mk_1', 'root', 'mk_1_helmet', 'Built From Scrap', 'Forge all six parts of the MK 1 with a hammer, an anvil and scrap metal', 'challenge', None),
    ('computer', 'gantry', 'research_computer', 'Research and Development', 'Craft a Research Computer to unlock blueprints', 'task', 'research_computer'),
    ('mk_2', 'computer', 'mk_2_helmet', 'Thin Air', 'Assemble the MK 2', 'task', 'mk_2_chestplate'),
    ('mk_3', 'mk_2', 'mk_3_helmet', 'First in Line', 'Assemble the MK 3', 'goal', 'mk_3_chestplate'),
    ('mk_5', 'mk_3', 'mk_5_case', 'Carry-on Luggage', 'Fold the MK 5 into its case', 'task', 'mk_5_case'),
    ('mk_42', 'mk_3', 'mk_42_helmet', 'Loose Parts', 'Assemble the MK 42', 'goal', 'mk_42_chestplate'),
    ('mk_44', 'mk_42', 'mk_44_helmet', 'Walking Fortress', 'Assemble the MK 44 Mammoth', 'challenge', 'mk_44_chestplate'),
    ('orbital', 'mk_44', 'orbital_uplink', 'Long Way Down', 'Link up with the Mammoth carrier in orbit', 'challenge', 'orbital_uplink'),
    ('armory', 'mk_3', 'armor_bay', 'Suit Gallery', 'Craft an Armor Bay to put a suit away in', 'task', 'armor_bay'),
    ('jim', 'armory', 'jim_earpiece', 'Good Company', 'Craft a JIM Earpiece. Write "Jim call MK 3" into the chat', 'goal', 'jim_earpiece'),
    ('bot', 'gantry', 'workshop_bot', 'Dummy, Come Here', 'Build DUM-E, a robot that repairs your suits', 'goal', 'workshop_bot'),
    ('bot_repair', 'bot', 'iron_plate', 'Good as New', 'Let DUM-E repair the suit you are wearing', 'task', None),
    ('bot_spray', 'bot', 'sponge', 'I Was Barely on Fire', 'Have DUM-E put you out', 'goal', None),
    ('exotic', 'computer', 'exotic_core', 'Exotic Matter', 'Create a reactor core that never burns out', 'goal', 'exotic_core'),
    ('nanotech', 'exotic', 'mk_50_helmet', 'Liquid Metal', 'Assemble the nanotech MK 50', 'challenge', 'mk_50_chestplate'),
    ('mk_85', 'nanotech', 'mk_85_helmet', 'The Last Word', 'Assemble the MK 85', 'challenge', 'mk_85_chestplate'),
    ('mk_100', 'mk_85', 'mk_100_helmet', 'Second Skin', 'Assemble the MK 100, a suit of liquid metal', 'challenge', 'mk_100_chestplate'),
    ('space', 'mk_3', 'mk_3_chestplate', 'The Whole World', 'Fly so high that you can see the entire planet', 'challenge', None),
    ('starship', 'mk_3', 'starship', 'Wheels Up', 'Craft the Peregrine Starfighter', 'goal', 'starship'),
    ('moon', 'space', 'moon_dust', 'One Small Step', 'Fly to the Moon', 'challenge', None),
    ('fusion', 'moon', 'fusion_core', 'Worth the Trip', 'Build a fusion core with helium-3 from the caves of the Moon', 'challenge', 'fusion_core')]


def advancements(lang):
    for i, par, icon, title, text, frame, item in (*ADV, *multiverse.ADV):
        lang[f'advancements.{NS}.{i}.title'] = title; lang[f'advancements.{NS}.{i}.description'] = text
        w(f'{DT}/advancement/{i}.json', {**({'parent': S(par)} if par else {}), 'display': {'icon': {'id': ID(icon)}, 'title': {'translate': f'advancements.{NS}.{i}.title'}, 'description': {'translate': f'advancements.{NS}.{i}.description'}, 'frame': frame,
            **({} if par else {'background': S('textures/block/machine.png')})}, **({'rewards': {'experience': 100}} if i == 'mk_1' else {}), 'criteria': {'forged': {'trigger': 'minecraft:impossible'}} if i == 'mk_1' else {'done': {'trigger': 'minecraft:inventory_changed', 'conditions': {'items': [{'items': S(item)}]}} if item else {'trigger': 'minecraft:impossible'}}})


def language():
    L = {f'item.{NS}.{k}': v for k, v in ITEMS.items()}; B = lambda k, v: L.__setitem__(f'block.{NS}.{k}', v)
    for k, v in MACHINES.items(): B(k, v)
    for k, v in (*((k, v[0]) for k, v in ORES.items()), *MOON.items()): B(k, v)
    L[f'item.{NS}.starship'] = 'Peregrine Starfighter'; B('assembly_gantry', 'Assembly Gantry'); B('power_cable', 'Industrial Power Cable'); B('titanium_block', 'Block of Titanium')
    L[f'item.{NS}.workshop_bot'] = 'DUM-E'
    L[f'itemGroup.{NS}.main'] = 'Stark Solutions'; L[f'item.{NS}.suit_piece'] = '%s %s'; L[f'item.{NS}.mk_5_case'] = 'MK 5 Case'; B('mk_5_case', 'MK 5 Case')
    num = dict(mk_1='MK 1', mk_2='MK 2', mk_3='MK 3', mk_4='MK 4', mk_5='MK 5', mk_42='MK 42', mk_43='MK 43', mk_44='MK 44', mk_50='MK 50', mk_85='MK 85', mk_100='MK 100')
    role = dict(mk_1='Prototype', mk_2='Test Flight', mk_3='Combat', mk_4='Refined', mk_5='Portable', mk_42='Modular', mk_43='Advanced', mk_44='Mammoth', mk_50='Nanotech', mk_85='Flagship', mk_100='Living Metal')
    info = dict(mk_1='Hand-hammered iron and a flamethrower. Slow, heavy, unforgettable.', mk_2='Bare titanium with real thrusters. Fast, but it ices up at altitude.', mk_3='The first real fighter: corebeam and shoulder missiles.',
                mk_4='Lighter servos, faster reactor and a cutting laser.', mk_5='Folds into a case you can carry. Light armor, small reactor.', mk_42='Every section flies on its own. Recall it, or blast it off.',
                mk_43='Sentry shoulder guns and heavier plating.', mk_44='Enormous. Heavy fists, heavy pulsars, heavy energy bill.', mk_50='Nanites flow from the housing. Shield and self-repair.', mk_85='The flagship: energy blade and lightning absorption.', mk_100='Liquid metal. It flows, heals and reaches out on its own.')
    for s in SUITS: L[f'suit.{NS}.{s}'] = num[s]; L[f'suit.{NS}.{s}.role'] = role[s]; L[f'suit.{NS}.{s}.info'] = info[s]
    for k, v in zip(SLOTS, ('Helmet', 'Chestplate', 'Left Arm', 'Right Arm', 'Left Leg', 'Right Leg')): L[f'suit_slot.{NS}.{k}'] = v
    for k, v in dict(flight='Flight', hover='Hover', pulsars='Pulsars', corebeam='Corebeam', emergency_flight='Emergency Flight', targeting='Target Tracking', hud='Helmet HUD', recall='Suit Recall', nanotech='Nanotech', flamethrower='Flamethrower',
                     afterburner='Afterburner', missiles='Micro Missiles', wrist_laser='Wrist Laser', suitcase='Case Mode', dispatch='Section Dispatch', sentry='Sentry Guns', ground_slam='Ground Slam', nano_shield='Nano Shield', energy_blade='Energy Blade', strands='Strands', liquid_metal='Liquid Metal',
                     icing='Ices Above Y 230', lightning_absorption='Lightning Absorption', self_repair='Self-Repair').items(): L[f'ability.{NS}.{k}'] = v
    T = lambda k, v: L.__setitem__(f'tooltip.{NS}.{k}', v)
    T('armor', '+%s Armor'); T('energy', '%s / %s SE'); T('special', 'Special: %s'); T('broken', 'Broken - repair at an Assembly Table'); T('equip', 'Use to equip'); T('suitcase', 'Put it on the ground, then use it to suit up'); T('suitcase_air', 'Use it in the air to suit up from the hand'); T('uplink', 'Calls a Mammoth down from orbit'); T('uplink_2', 'Needs the MK 44 blueprint and open sky'); T('upgrade_hint', 'Install in a chestplate at an Assembly Table')
    T('hammer_1', 'Hit any anvil with it to light a forge'); T('hammer_2', 'Then beat scrap metal into the MK 1'); T('scrap', 'Goes onto a forge anvil'); T('forge', 'Load scrap metal, work the bellows, strike the glowing spot')
    T('life_support', 'Air to breathe within 12 blocks'); T('gantry', 'Needs 5 x 5 x 3 blocks of free space'); T('generator', 'Core output: %s SE/t'); T('stored', 'Stored: %s / %s SE')
    for k, a, b in (('reactor', 'Reactor Output', '+25%% capacity and recharge per level'), ('thrusters', 'Thruster Efficiency', '-12%% flight energy per level'), ('pulsars', 'Pulsar Focus', '+20%% weapon damage per level'), ('plating', 'Reinforced Plating', '+2 armor, +1 toughness per level')):
        T(f'upgrade.{k}', a + ' %s'); T(f'upgrade_item.{k}', b.replace('%%', '%'))
    M = lambda k, v: L.__setitem__(f'message.{NS}.{k}', v)
    L[f'item.{NS}.forging_hammer'] = 'Forging Hammer'; L[f'title.{NS}.scrap_1'] = 'Built from scrap!'; L[f'title.{NS}.scrap_2'] = 'Six parts, one hammer, no excuses.'
    M('forge_lit', 'The forge is lit. Use the hammer to load scrap metal'); M('forge_hammer', 'You need a forging hammer for this'); M('forge_missing', '%s more %s needed for the %s'); M('forge_bellows', 'Use the hammer to work the bellows until the metal glows')
    M('forge_strike', 'Strike while the iron is hot. Aim for the bright spot!'); M('forge_cold', 'Too cold. Work the bellows first'); M('forge_done', '%s forged: %s of %s')
    for k, v in dict(title='MK 1: %s', needs='SCRAP THE FIRE CAN USE', load='Use hammer: load', other='Sneak + use: other part', bellows='Use hammer: bellows', strike='Hit the bright spot', hotter='Sneak + use: more heat', heat='HEAT', shape='SHAPE').items(): L[f'forge.{NS}.{k}'] = v
    M('ship_room', 'The starfighter needs a clear, level space of 14 x 8 blocks'); M('ship_full', 'Every seat is taken'); M('ship_heavy', 'The Mammoth does not fit into the cockpit'); M('ship_busy', 'Not while a suit is being put on')
    T('starship_1', 'Use it on open ground to set it down, then use it to climb in'); T('starship_2', 'Seats five. The Moon in under a minute.'); T('starship_3', 'Hit it five times to pack it up again')
    for k, v in dict(landed='LANDED', hover='HOVER', cruise='CRUISE', boost='FULL THRUST', warp='TRANSLUNAR DRIVE', speed='%s M/S', altitude='ALT %s', keys_move='%s fly   %s climb   %s descend', keys_boost='%s full thrust   %s fire', keys_out='%s climb out', keys_eject='%s bail out', board='%s climb in', space='Climb to space: Y %s', guide='COURSE GUIDANCE', passenger='PASSENGER', descend='Land: %s').items(): L[f'ship.{NS}.{k}'] = v
    M('suitcase_empty', 'The case is empty'); M('no_air_here', 'You need air to rest here. Put a Life Support Unit nearby'); M('no_room', 'There is no room to stand next to the case'); M('stand_retracted', 'Let the nanites form the armor first'); M('stand_incomplete', 'A suit needs its chest and both legs to stand by itself'); M('stand_ground', 'Land first, then step out'); M('stand_room', 'There is no room behind you to step out'); M('not_your_suit', 'This suit does not answer to you'); M('already_suited', 'Take off your suit first'); M('gantry_space', 'The gantry needs 5 x 5 x 3 blocks of free space'); M('unlocked', 'Blueprint unlocked: %s'); M('station_empty', 'No suit to put on or store')
    N = lambda k, v: L.__setitem__(f'notice.{NS}.{k}', v)
    for k, v in dict(online='SYSTEMS ONLINE', offline='POWER FAILURE - SYSTEMS OFFLINE', low_power='LOW POWER', no_power='INSUFFICIENT POWER', emergency='EMERGENCY THRUSTERS', icing='WARNING: ICE BUILD-UP', frozen='SYSTEMS FROZEN', component_lost='COMPONENT FAILURE',
                     no_hover='HOVER NOT AVAILABLE ON THIS SUIT', no_pulsar='NO PULSAR IN THIS ARM', no_corebeam='COREBEAM NOT AVAILABLE', cooldown='SYSTEM RECHARGING', no_chest='CHESTPLATE REQUIRED', incomplete='COMPLETE MK 5 REQUIRED', sentry_on='SENTRY GUNS ACTIVE',
                     sentry_off='SENTRY GUNS STANDBY', supercharged='SUPERCHARGED: 150%', space='YOU ARE IN SPACE', reentry='RE-ENTERING THE ATMOSPHERE', back_in_orbit='BACK IN EARTH ORBIT', injection='COURSE LOCKED: HOLD FULL THRUST', outbound='LEAVING EARTH ORBIT', homeward='LEAVING LUNAR ORBIT', moon='LUNAR SURFACE AHEAD', course='OFF COURSE: GUIDANCE CORRECTING', drift='NO THRUST: DRIFTING TO THE NEAREST WORLD', vacuum='VACUUM: CLOSE YOUR SUIT', nothing_to_recall='NO SUIT IN RANGE', suit_ready='SUIT ONLINE', orbital_inbound='CRADLE: PACKAGE INBOUND', orbital_return='CRADLE: PACKAGE RETURNING TO ORBIT', orbital_landed='CRADLE: PACKAGE HAS LANDED', no_sky='NO LINE OF SIGHT TO ORBIT', strands_none='NOTHING IN REACH').items(): N(k, v)
    H = lambda k, v: L.__setitem__(f'hud.{NS}.{k}', v)
    for k, v in dict(energy='REACTOR', integrity='INTEGRITY', vitals='VITALS', speed='M/S', altitude='ALT', grounded='GROUNDED', flight='FLIGHT', hover='HOVER', boost='SUPERSONIC', emergency='EMERGENCY', offline='OFFLINE', armor='ARMOR', target='TARGET', locked='LOCKED', distance='%s m',
                     heavy='MAMMOTH', load='SERVO LOAD', impact='IMPACT FORCE', charge='CHARGE', corebeam='COREBEAM', left='L', right='R', ready='READY', special='SPECIAL', retracted='NANOTECH HOUSED', upper='UPPER ATMOSPHERE', space='SPACE', space_in='SPACE IN %s M', sealed='SUIT SEALED', leaking='AIR LEAKING', power='POWER', moon_course='MOON', moon_hint='AIM HERE, HOLD FULL THRUST', injection='TRANS-LUNAR BURN  T-%s S', voyage='TRANSFER ORBIT', to_earth='EARTH  %s KM', to_moon='MOON  %s KM', homeward='EARTH', lunar='LUNAR SURFACE', gravity='GRAVITY 0.17 G', leave='EARTH TRANSFER ABOVE %s M', breathable='AIR SUPPLY IN RANGE', site_0='LANDING SITE', site_1='RESEARCH STATION', site_2='FOUNDRY', site_3='CAVE').items(): H(k, v)
    for s, v in dict(calibration='Calibration', helmet='Helmet', chest='Chestplate and Reactor', arms='Arms', legs='Legs', finalizing='Final Checks').items(): L[f'gantry.{NS}.stage.{s}'] = v
    for s, v in dict(idle='STANDBY', running='ASSEMBLING', paused='PAUSED', no_power='WAITING FOR POWER', complete='COMPLETE').items(): L[f'gantry.{NS}.status.{s}'] = v
    for s, v in dict(unknown_suit='No blueprint data', locked='Blueprint locked. Research it at a Research Computer', materials='Materials missing', power='Not enough power stored', occupied='Gantry is occupied', forged='Forged by hand on an anvil. Bring all six parts').items(): L[f'gantry.{NS}.refusal.{s}'] = v
    Z = lambda k, v: L.__setitem__(f'screen.{NS}.{k}', v)
    Z('mount', 'MOUNT SUIT'); Z('by_hand', 'FORGED BY HAND'); Z('by_hand_1', 'No machine makes this one. Hit an anvil with a Forging Hammer and beat scrap metal into shape.'); Z('by_hand_2', 'Carry all six parts to mount the suit here.')
    L[f'tooltip.{NS}.core'] = 'Generator core: %s SE/t'
    Z('computer.idle', 'SYSTEMS NOMINAL')
    for k, v in dict(free='FREE', out='AWAY', call='COME TO ME', home='GO HOME', nobody='NO ROBOT', nobody_text='Put a DUM-E near this station and it will move in by itself.', about='Charges a workshop robot. It comes back by itself when its battery runs low, and repairs every damaged suit within 16 blocks.',
                     battery='Battery', state='Doing', place='Where', orders='Orders', here='here', far='far away', away='%s m away', follows='follows you', stays='stays here').items(): Z('dock.' + k, v)
    for k, v in dict(step_out='STEP OUT', suit_bay='Suit Bay', start='START', pause='PAUSE', resume='RESUME', cancel='CANCEL', collect='COLLECT', suit_up='SUIT UP', materials='REQUIRED COMPONENTS', storage='COMPONENT BAY', suits='SUIT SELECTION', stage='STAGE', power='POWER', draw='Draw: %s SE/t', time_left='%s left', job='%s SE, %s',
                     locked='LOCKED', blueprints='BLUEPRINTS', output='OUTPUT', select_blueprint='Select a blueprint', needs='%s SE, %s s', upgrade='INSTALL', repair='REPAIR', component='COMPONENT', module='MODULE', working='WORKING', insert_piece='Insert a component and an upgrade or plating', cannot='These do not fit together',
                     will_upgrade='Installs: %s', will_repair='Restores 25%% durability per plate', durability='Durability %s / %s', levels='Upgrades', research='RESEARCH', network='POWER NETWORK', generators='Generators', storages='Storage units', consumers='Consumers', production='Output', stored='Stored', gantry='Gantry',
                     researched='UNLOCKED', chips='%s data chips', begin='RESEARCH', researching='RESEARCHING', requires='Requires %s', core='REACTOR CORE', no_core='No core installed', output_rate='%s SE/t', lifetime='Core life', infinite='unlimited', full='Buffer full', charge_slot='CHARGE', network_hint='Connect with power cables',
                     speed='Top speed', armor='Armor', capacity='Reactor', recharge='Recharge', damage='Pulsar', energy='Energy', special='Special', no_suit='No suit components worn', bay_owner='Listens to %s', bay_empty='This bay is empty', bay_wear='SUIT UP', bay_store='STORE MY SUIT', bay_mending='REPAIRING AND CHARGING', bay_ready='READY', controls='Controls', settings='Settings', gameplay='RULES', hud='HUD', picture='PICTURE', events='WORLD', sky='SKY', done='Done', reset='Defaults', server_only='Gameplay values are set by the server').items(): Z(k, v)
    for k, v in {'title': 'CRADLE - ORBITAL DEPLOYMENT', 'pilot': 'PILOT LOCATED: %s', 'search': 'LOCATING PILOT...', 'site': 'LANDING SITE: %s  %s  %s', 'deploy': 'DEPLOY MAMMOTH', 'return': 'RETURN TO ORBIT', 'carrier': 'ORBITAL CARRIER CRADLE', 'energy': 'Energy', 'integrity': 'Integrity',
                 'confirmed': 'Request confirmed. Look up.', 'status.ready': 'In position. Click the map to choose another landing site.', 'status.empty': 'The bay is empty: the Mammoth is not in orbit.', 'status.locked': 'Research the MK 44 at a Research Computer first.', 'status.no_sky': 'No line of sight to orbit from here.',
                 'status.no_site': 'No level, open ground within 40 blocks.', 'status.inbound': 'Your package is already on its way.', 'status.servicing': 'The carrier is repairing and charging the suit.', 'status.worn': 'You are wearing it. Send it back to be repaired and charged.'}.items(): Z('orbital.' + k, v)
    H('package', 'CRADLE'); H('package_eta', 'ALT %s M   T-%s S'); H('package_opening', 'OPENING'); H('package_enter', 'STEP IN   %s M')
    C = lambda k, v: L.__setitem__(f'config.{NS}.{k}', v)
    for k, v in dict(flightSpeed='Flight speed', flightAcceleration='Flight acceleration', pulsarDamage='Weapon damage', energyConsumption='Energy consumption', reactorCapacity='Reactor capacity', reactorRecharge='Reactor recharge', abilityCooldown='Ability cooldowns', suitDurability='Suit durability',
                     assemblyTime='Gantry assembly time', weaponsBreakBlocks='Weapons break blocks', requireResearch='Require research', spaceAltitude='Space begins at Y', vacuum='Deadly vacuum', spaceView='Space and planet view', cinematicCamera='Suit-up camera', cameraShake='Camera shake', questTracker='Next quest on screen', hum='Engine and machine hum', jimVoice='JIM speaks aloud', horizon='Distant land', shaders='Light and water', shadows='Shadows', clouds='Volumetric clouds', bloom='Glow', exposure='Brightness', distantLand='Send distant land to players', level_0='Off', level_1='Low', level_2='High', level_3='Ultra', horizon_1='4 km', horizon_2='8 km', horizon_3='16 km', visible='Show HUD', targetBoxes='Target boxes', customCrosshair='Suit crosshair', helmetFrame='Helmet frame', metallicSheen='Metallic reflections', scale='HUD scale', opacity='HUD opacity',
                     preset='Graphics preset', preset_0='Low', preset_1='Medium', preset_2='High', preset_3='Ultra', preset_4='Own choice', quality_1='Medium', quality_2='High', quality_3='Ultra', lighting='Advanced lighting', cloudQuality='Cloud quality', cloudDistance='Cloud distance',
                     volumetric='Light shafts and haze', lightningEffects='Lightning effects', particles='Weather particles', tornadoQuality='Tornado quality', incursionEffects='Incursion effects', celestial='Planet quality', incursions='Incursions', probability='Chance per check (%)', interval='Minutes between checks', scars='Impact swaps some ground',
                     icing='Icing speed', tornadoChance='Tornado chance (%/min)', tornadoStrength='Tornado strength', tornadoDamage='Tornado damage', tornadoEntities='Tornadoes move creatures', lightningRate='Lightning frequency', offsetX='Horizontal inset', offsetY='Vertical inset', on='ON', off='OFF').items(): C(k, v)
    L[f'key.category.{NS}'] = 'Stark Solutions'
    for k, v in dict(pulsar_right='Right Pulsar (hold to charge)', pulsar_left='Left Pulsar (hold to charge)', corebeam='Corebeam (hold)', special='Suit Special', flight='Toggle Flight', hover='Hover', target='Lock Target', faceplate='Faceplate / Nanotech', recall='Recall Suit', step_out='Step Out / Leave Suit Standing', suit_bay='Suit Bay', quests='Quest Book').items(): L[f'key.{NS}.{k}'] = v
    for k, v in dict(locked='Blueprints reset', charged='Suit charged', reloaded='Stark Solutions config reloaded', quests_reset='Quest book emptied', quests_done='Quests completed', quests_unknown='Unknown quest: %s', unknown='Unknown suit: %s', done='%s applied to %s player(s)').items(): L[f'command.{NS}.{k}'] = v
    for k, a, b in (('pulsar', '%1$s was blasted by a pulsar', '%1$s was blasted by %2$s'), ('corebeam', '%1$s was vaporized', '%1$s was vaporized by %2$s\'s corebeam'), ('flamethrower', '%1$s was roasted', '%1$s was roasted by %2$s'), ('impact', '%1$s was flattened', '%1$s was flattened by %2$s'), ('vacuum', '%1$s ran out of air in space', '%1$s ran out of air in space while fighting %2$s')):
        for suffix, v in (('', a), ('.player', b), ('.item', b)): L[f'death.attack.{NS}.{k}{suffix}'] = v
    for k, v in dict(pulsar_charge='Pulsar charges', pulsar_fire='Pulsar fires', pulsar_impact='Pulsar hits', thruster_start='Thrusters ignite', thruster_loop='Thrusters roar', thruster_stop='Thrusters shut down', sonic_boom='Sonic boom', corebeam_charge='Corebeam charges', corebeam_loop='Corebeam fires',
                     suit_scratch='Armor is scratched', nano_shed='Nanites crumble', liquid_flow='Liquid metal flows over the body', liquid_retract='Liquid metal flows back', liquid_open='Hood flows open', liquid_close='Hood flows shut', liquid_hit='Liquid metal splashes', strands='Strands shoot out', strands_grab='Strands grab hold', bot_move='Robot drives', bot_chirp='Robot chirps', bot_proud='Robot is proud', bot_sad='Robot is sad', bot_weld='Robot welds', bot_spray='Extinguisher hisses', dock_plug='Robot docks', portal_open='Portal tears open', portal_close='Portal collapses', portal_hum='Portal hums', portal_pulse='Portal pulses', ground_lift='The ground comes loose', world_break='A world breaks apart', new_earth='A new world',
                     laser_loop='Laser cuts', flame_loop='Flamethrower burns', missile_launch='Missiles launch', faceplate='Faceplate moves', equip='Armor locks in place', nano_flow='Nanites flow over the body', nano_retract='Nanites flow back', nano_form='Nanites take shape', nano_spray='Nanites pour out', arm_swing='Robot arm swings', arm_reach='Robot arm reaches', ring_spin='Assembly rings turn', bolt_gun='Bolts are driven in', plate_shut='Armor plates close', frame_dock='Back frame locks on', floor_open='Floor hatches open', recall='Suit answers', power_up='Systems power up', power_down='Systems power down', alarm='Suit alarm', heavy_step='Mammoth stomps',
                     slam='Ground shakes', forge_load='Scrap clatters', forge_bellows='Bellows blow', forge_strike='Hammer strikes', forge_ring='Anvil rings', forge_dull='Cold iron clanks', forge_quench='Hot metal hisses', forge_triumph='Something heavy begins', shield='Shield hums', gantry_servo='Gantry arm moves', gantry_weld='Gantry welds', gantry_stage='Assembly stage completes', gantry_complete='Assembly completes', reactor_hum='Flux core hums',
                     rig_hydraulic='Hydraulics hiss', rig_ratchet='Ratchet clicks', rig_clamp='Clamp closes', rig_hammer='Hammer strikes armor', rig_wrench='Bolts are tightened', rig_steam='Steam escapes', rig_drill='Screws are driven', rig_latch='Latch snaps shut', rig_whir='Servos whir', rig_unfold='Armor unfolds', suit_boot_old='Reactor coughs to life', suit_boot='Suit comes online',
                     case_latch='Case unlatches', case_set='Case is moved', orbital_request='Uplink connects', orbital_entry='Something falls from the sky', retro_burn='Landing thrusters roar', pod_impact='Orbital package lands', pod_open='Armored shell opens', pod_launch='Shell lifts off', trans_lunar='Engines burn', moon_step='Dust crunches', jim_talk='JIM speaks', ship_engine='Ship engines hum', ship_ignite='Ship engines ignite', ship_boost='Ship accelerates', ship_warp='Ship leaps through space', ship_hatch='Canopy moves', ship_cannon='Ship cannon fires', quest_done='Quest completed', quest_claim='Reward collected', ship_land='Ship touches down').items(): L[f'subtitles.{NS}.{k}'] = v
    for k, v in dict(pulsar_bolt='Pulsar Blast', micro_missile='Micro Missile', suit_piece='Suit Section', orbital_pod='Mammoth Pod', starship='Peregrine Starfighter', standing_suit='Standing Suit', workshop_bot='DUM-E').items(): L[f'entity.{NS}.{k}'] = v
    L.update({f'entity.{NS}.standing_suit.state': 'Charge %s%%   Condition %s%%', f'entity.{NS}.standing_suit.use': '%s: step in', f'entity.{NS}.standing_suit.pack': '%s + %s: pack up', f'entity.{NS}.standing_suit.no_charge': 'Charges only in an Armor Bay'})
    for k, v in {'c.ores.titanium': 'Titanium Ores', 'c.ores.palladium': 'Palladium Ores', 'c.ingots.titanium': 'Titanium Ingots', 'c.ingots.palladium': 'Palladium Ingots', 'c.raw_materials.titanium': 'Raw Titanium', 'c.raw_materials.palladium': 'Raw Palladium', 'c.storage_blocks.titanium': 'Titanium Blocks'}.items(): L['tag.item.' + k] = v
    for k, v in dict(moon='The Moon', deep_space='Deep Space').items(): L[f'biome.{NS}.{k}'] = v; L[f'dimension.{NS}.{k}'] = v
    for k, v in SITES.items(): L[f'structure.{NS}.{k}'] = v[3]
    J = lambda k, v: L.__setitem__(f'jim.{NS}.{k}', v)
    for k, v in dict(a_suit='a suit', no_earpiece='JIM cannot hear you. Craft and carry a JIM Earpiece', greeting_0='Jim here. Go ahead.', greeting_1='Loud and clear. Which suit do you need?', greeting_2='Listening. Say "Jim help" and I will read you the list.',
                     help='Here is what I listen to:', help_call='Jim call MK 42  (or Mammoth, or a name from an anvil)', help_any='Jim call any suit', help_return='Jim send it back', help_stand='Jim open up  (you step out, the suit stays standing)', stand='Opening up. The suit stays here on guard. It will not charge until it is back in an Armor Bay.', stand_open='The %s is right here. It is opening for you.', stand_far='The %s stands at %s in %s. That is too far away for me to wake it up.', mammoth_waits='The Mammoth is standing %s m from here. It is waiting for you.', list_standing='%s   charge %s%%, condition %s%%, standing %s m away', help_list='Jim status',
                     busy='One moment. The current suit-up is not finished.', cannot_now='I cannot do that right now.', wearing='You are already wearing the %s. Tell me to send it back first.', unknown='There is no %s in the files.', not_stored='The %s is not in any of your bays.', all_empty='All your bays are empty.',
                     no_bays='You have no Armor Bay yet. Build one and store a suit in it.', low_power='Warning: the %s has almost no charge.', call_canopy='The %s is coming down in front of you. Step in when it opens.', call_no_room='No room to land here. I am sending the %s in parts. Hold out your arms.',
                     call_parts='Sending the %s in parts. Hold out your arms.', midair='I see you are falling. The %s will catch you.', called_off='Understood. The %s is going back.', mk_44='Cradle is dropping your Mammoth. Stand clear.', mammoth_uplink='I need your Orbital Uplink for that. Keep it with you.',
                     mammoth_empty='The Mammoth is not in orbit. Link an Orbital Uplink first.', mammoth_locked='The MK 44 has not been researched yet.', mammoth_no_sky='Cradle has no line of sight from here.', mammoth_no_site='There is no open, level ground here for Cradle.', mammoth_inbound='The drop is already on its way.',
                     mammoth_servicing='Cradle is still being repaired and charged.', mammoth_no_bay='The Mammoth does not fit in a bay. It goes back into orbit with the Orbital Uplink.', nothing_worn='You are not wearing a suit.', no_free_bay='There is no empty bay for it.', return_mixed='Those parts belong to different suits. I can only store a whole one.',
                     return_ground='Please land first.', return_orbit='Returning the Mammoth to orbit.', **{'return': 'Taking the %s back to its bay.'}, list='%s of %s bays hold a suit:', list_one='%s of %s bays holds a suit:', list_line='%s   charge %s%%, condition %s%%, %s m away', list_far='%s   charge %s%%, condition %s%%, %s', list_orbit='MK 44   in orbit').items(): J(k, v)
    J('in', 'on %s')
    for k, v in dict(bot_none='You have no robot yet. A fabricator can print one.', bot_lost='I cannot find DUM-E anywhere.', bot_far='DUM-E is far away. I am fetching it.', bot_comes='DUM-E is on its way.', bot_there='DUM-E is right behind you.', bot_no_room='There is no room for DUM-E here.',
                     bot_flat='DUM-E has an empty battery. Put it on its charging station or give it a power cell.', bot_home='Sending DUM-E back to its charging station.', bot_stays='DUM-E will wait here.', bot_nothing='Your suit looks fine to me, but DUM-E is coming anyway.',
                     help_bot='Jim call DUM-E, Jim repair my suit, Jim send DUM-E home').items(): J(k, v)
    T('workshop_bot_1', 'Follows you and repairs the suit you wear'); T('workshop_bot_2', 'Also looks after suits in bays and stands nearby'); T('workshop_bot_3', 'Lives on a Robot Charging Station'); T('workshop_bot_battery', 'Battery %s%%')
    M('bot_flat', '%s has an empty battery'); M('bot_done', '%s has repaired your suit'); M('bot_not_yours', '%s only listens to %s'); M('bot_follow', '%s follows you'); M('bot_home', '%s drives home'); M('bot_stay', '%s waits here'); M('bot_room', 'There is no room for the robot')
    for k, v in {'state': 'Battery %s%%   %s', 'stay': '%s: send it home', 'come': '%s: follow me', 'pack': '%s + %s: pack it up', 'job.idle': 'Waiting', 'job.drive': 'Driving', 'job.repair': 'Repairing', 'job.spray': 'Putting out a fire', 'job.docked': 'At its station', 'job.flat': 'Battery empty', 'job.charging': 'Charging', 'job.unknown': 'Out of sight'}.items(): L[f'entity.{NS}.workshop_bot.{k}'] = v
    for k, v in dict(overworld='Earth', the_nether='the Nether', the_end='the End', moon='the Moon', deep_space='Deep Space').items(): L[f'place.{NS}.{k}'] = v
    for k, v in dict(title='JIM', call='CALL', back='SEND IT BACK', orbit='CALL FROM ORBIT', none='No suits stored. Build an Armor Bay and use it while you wear a suit.', hint='or write in the chat:  Jim call MK 42', charge='CHARGE', condition='CONDITION', away='%s m away', standing='STANDING', here='In storage', parts='%s of 6 parts', wearing='You are wearing the %s').items(): Z('jim.' + k, v)
    T('earpiece_1', 'Carry it, then write in the chat:'); T('earpiece_2', '"Jim call MK 42"  "Jim send it back"  "Jim status"'); T('earpiece_3', 'Use it to see every stored suit')
    L[f'cinema.{NS}.hint'] = 'Hold %s to skip, hold %s to stop'; L[f'cinema.{NS}.hint_skip'] = 'Hold %s to skip'
    T('quest_book', 'Tells you what to do next, and how everything is made'); quests.language(L); multiverse.strings(L)
    return L


if __name__ == '__main__':
    for d in (f'{BASE}/data', f'{BASE}/{A}/models', f'{BASE}/{A}/blockstates', f'{BASE}/{A}/particles', f'{BASE}/{A}/lang'): shutil.rmtree(d, ignore_errors=True)
    models(); recipes(); world(); w(f'{DT}/quests.json', quests.load(OWN)); L = language(); advancements(L); w(f'{A}/lang/en_us.json', dict(sorted(L.items())))
    print(n_files, 'files,', len(L), 'strings,', len(CRAFT) + len(SHAPELESS) + 2 * len(SMELT), 'crafting/smelting,', len(FAB), 'fabricating,', len(GANTRY), 'gantry recipes')
