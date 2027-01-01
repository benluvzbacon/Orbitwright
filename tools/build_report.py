"""Writes TESTING.md from the result files of the in-game tests. Usage: build_report.py <cache dir>"""
import hashlib, json, pathlib, re, sys

CACHE = pathlib.Path(sys.argv[1]); ROOT = pathlib.Path(__file__).resolve().parent.parent
JAR = ROOT / 'build/libs/StarkSolutions-1.21.1.jar'
GROUPS = [('Scratches, soot and crumbling nanotech', ['wear_rules', 'wear_look', 'wear_nano']), ('DUM-E and his charging station', ['bot_rules', 'bot_jim', 'bot_look']), ('Away from a dying Earth, and the new one', ['esc_new', 'esc_life', 'esc_ship', 'esc_ground', 'esc_twice', 'esc_moon', 'esc_view']), ('The portal in the sky, and blocks that float up', ['inc_lift', 'inc_through', 'inc_phases', 'inc_ends']),
          ('When incursions happen', ['rule_clock']), ('/incursion', ['rule_cmds']), ('The course of an incursion', ['rule_course']), ('One incursion at its real length', ['rule_full']), ('Two players in the same incursion and storm', ['sync_host', 'sync_guest']),
          ('Omega Forge', ['mach_forge', 'mach_show', 'mach_look']), ('Scanner, gates and other Earths', ['mach_gate']), ('Reality Stabilizer and Spatial Anchor', ['mach_stab']), ('Earthbreaker', ['mach_breaker']),
          ('Weather, lightning and tornadoes', ['sky_rules', 'sky_tornado', 'sky_look', 'sky_plain']), ('Ice on the suits', ['ice_rules']), ('Graphics presets, and frames per second on this PC', ['lamp_presets', 'sky_fps']),
          ('Quest book', ['quest_start', 'quest_pages', 'quest_facts', 'quest_jim', 'quest_far', 'quest_earths']), ('A suit that stands by itself', ['stand_out', 'stand_rules', 'stand_heavy', 'stand_jim', 'stand_looks', 'wait_host', 'wait_guest']), ('Nanotech', ['nano_day', 'nano_night', 'nano_plain']), ('Sounds', ['sounds']), ('MK 1: forged by hand', ['forge_steps', 'forge_all']), ('The gantry at work', ['build_mk_3', 'build_mk_44', 'build_mk_50']), ('No armor through the arms while suiting up', ['clip_gantry', 'clip_sleek', 'clip_case', 'clip_canopy', 'clip_parts', 'clip_step_in', 'clip_step_out']), ('The Earth seen from the Moon stands still', ['earth_still']), ('Starfighter', ['ship_ground', 'ship_flight', 'ship_guns', 'ship_moon', 'ship_home', 'ship_rules', 'ship_far', 'ship_stall', 'ship_wide']), ('Armor Bay and Jim', ['armory', 'jim_canopy', 'jim_parts', 'jim_inside', 'jim_rules', 'jim_back']),
          ('Distant land and curvature', ['land_view', 'land_far', 'land_moon', 'land_speed']), ('Light, shadows and clouds', ['light_day', 'light_night', 'light_water', 'light_levels', 'light_else', 'light_worlds', 'light_speed']),
          ('Fit of the suits and suit-up', ['suits_a', 'suits_b'] + [f'fit_{c}' for c in 'abcde']), ('Space', ['space_climb', 'space_climb32', 'space_flight', 'space_return', 'space_rules', 'space_looks', 'space_cube', 'space_still']), ('The way to the Moon and back', ['moon_way', 'moon_trip', 'moon_land', 'moon_home', 'moon_reentry']), ('On the Moon', ['moon_ground', 'moon_places', 'moon_rules', 'moon_moves']), ('Suit-up at the gantry, MK 1 to MK 4', [f'{w}_mk_{i}' for i in range(1, 5) for w in ('dress', 'inside')]), ('MK 5 suitcase', ['case_ground', 'case_inside', 'case_rules']), ('Mammoth from orbit', ['heavy_fall', 'heavy_rules', 'heavy_wild', 'heavy_board', 'heavy_reload', 'heavy_back']), ('Gantry', ['gantry', 'gantry2', 'fleet']), ('Machines', ['machines', 'screens']), ('Recipes and survival', ['recipes']), ('Flight', ['flight', 'limits', 'speeds']),
          ('Weapons and abilities', ['weapons', 'specials_a', 'specials_b', 'extras']), ('Suit bay, settings and suit rules', ['bay', 'rules', 'quirks']),
          ('Damage, death, saving, nanotech', ['life']), ('Two players in one world', ['duo_host', 'duo_guest', 'pair_host', 'pair_guest', 'crew_host', 'crew_guest']), ('Leaving in the middle of fast travel', [f'leave_{c}' for c in 'abcd']), ('A world from 2.0.0', ['upgrade20']), ('A world from 3.0.0', ['upgrade30']), ('Installed copy', ['installed'])]
sha = hashlib.sha256(JAR.read_bytes()).hexdigest()
body, ok, bad = [], 0, 0
for title, names in GROUPS:
    rows = []
    for n in names:
        f = CACHE / 'shots' / f'{n}.json'
        if not f.exists(): print('no result for', n); continue
        r = json.load(open(f, encoding='utf-8'))
        if r['error']: rows.append(f"| **error** | {n} | {r['error'][:120]} |"); bad += 1
        for c in r['checks']:
            d = c['detail'].replace('|', '/')
            d = '' if '@' in d or d.startswith('[') and set(re.findall(r'\w+', d)) <= {'true'} else re.sub(r'(?<![\d.])(\d+\.\d)\d+(?![\d.])', r'\1', d).replace(' > ', ' → ')
            rows.append(f"| {'pass' if c['ok'] else '**FAIL**'} | {c['check'].replace('>', '→')} | {d} |"); ok += c['ok']; bad += not c['ok']
    if rows: body.append(f"### {title}\n\n| Result | Check | Measured |\n|---|---|---|\n" + '\n'.join(rows) + '\n')
xml = (CACHE / 'server-report.xml').read_text(encoding='utf-8')
srv = re.findall(r'<testcase[^>]*name="servertests\.([^"]+)"[^>]*?(/>|>)', xml)
names = dict(multiverseontheserver='All four alternate Earths exist and have ground, the forge knows its ten projects, an incursion is saved and loaded as it was, there is never a second one, and /incursion is there', suitstandsbyitself='A suit one has stepped out of keeps its charge without gaining any, is saved with six components, stays shut for a stranger; breaking the connection halfway through climbing in loses nothing', forgemakesmk1='Six components of the MK 1 are forged from scrap, half-done work is saved, the achievement is given; mineshaft chests hold scrap', storedsuitcomestoitsowner='A stored suit is saved with its bay, comes to its owner on a word and to nobody else', shuttleontheserver='The shuttle lands without a pilot, protects its crew and takes all of it from world to world', runswithoutclient='The server starts and holds no client code; every suit has its gantry recipe', gantrybuildssuit='A powered gantry builds an MK 1 from materials; progress survives saving; the arms put it on the player piece by piece', leavingwhilesuitinguplosesnothing='Leaving the server in the middle of a suit-up: the whole suit is there after coming back', dangerwhilesuitingup='Being hit closes the suit at once; dying in the middle of a suit-up loses no piece', moonontheserver='The Moon exists on the server: ground at the right height, weightless on the way, a sixth of the weight there, no air',
             breakinggantryleavesnothing='Breaking one gantry block removes all 48 and drops the contents', chargingstationkeepsandchargessuit='The charging station stores, charges and returns a suit',
             spaceisabovetheoverworld='Space above the Overworld: almost weightless, air runs out without a suit, a sealed suit keeps it, both players get the map of the planet', pulsarhitsandflightstarts='Pulsar hits and uses energy; flight switches on and off')
srows = '\n'.join(f"| {'pass' if end == '/>' else '**FAIL**'} | {names.get(n, n)} |" for n, end in srv); sbad = sum(end != '/>' for _, end in srv)
text = (ROOT / 'tools/testing_template.md').read_text(encoding='utf-8')
for k, v in dict(SHA=sha, SIZE=f'{JAR.stat().st_size / 1e6:.1f} MB', OK=str(ok), BAD=str(bad), SERVER_OK=str(len(srv) - sbad), SERVER_ALL=str(len(srv)), SERVER=srows, CLIENT='\n'.join(body)).items(): text = text.replace('{{' + k + '}}', v)
(ROOT / 'TESTING.md').write_text(text, encoding='utf-8', newline='\n')
print(ok, 'passed', bad, 'failed; server', len(srv) - sbad, 'of', len(srv))
