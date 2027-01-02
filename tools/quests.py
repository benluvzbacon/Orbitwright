"""The quest book: chapters, quests, texts. Written into the jar as quests.json (read by server and client) and into the language file.

In texts, {name} is the key a player has bound to that action and <words> are highlighted.
"""
NS = 'orbitwright'
CHAPTERS = [  # id, icon, colour, name, what it is about
    ('start', 'iron_pickaxe', 0x7FE08A, 'First Steps', 'From bare hands to your first flux core'),
    ('scrap', 'forging_hammer', 0xFF9A4A, 'Built From Scrap', 'Beat a pile of junk into the MK 1'),
    ('power', 'flux_core_generator', 0x5FD8FF, 'Power and Machines', 'Generators, cables and everything they feed'),
    ('workshop', 'assembly_gantry', 0xFFC860, 'The Workshop', 'Research a suit and let the gantry build it'),
    ('pilot', 'flight_thruster', 0x8FB4FF, 'Flight School', 'What a suit can do, one key at a time'),
    ('suits', 'mk_3_helmet', 0xFF7A5A, 'Every Suit', 'From the MK 4 to the MK 85'),
    ('gallery', 'armor_bay', 0xB89CFF, 'Suit Gallery and Jim', 'Store your suits and have them come when you call'),
    ('space', 'starship', 0xE6EEFF, 'Space and the Moon', 'Leave the planet. Come back richer'),
    ('earths', 'rift_shard', 0xC79BFF, 'Other Earths', 'Ours is not the only one, and sometimes two of them collide'),
]
Q = []


def q(chapter, id, title, icon, at, needs, tasks, rewards, xp, text, big=False):
    assert all(x['id'] != id for x in Q), id
    known = {x['id'] for x in Q}
    for n in needs.split(): assert n in known, (id, n)
    t = []
    for k in tasks:
        if isinstance(k, str): t.append({'fact': k} if k != 'read' else {'read': True})
        else: t.append(dict(item=k[0], count=k[1], **({'done': k[2]} if len(k) > 2 else {})))
    Q.append(dict(id=id, chapter=chapter, icon=icon, x=at[0], y=at[1], needs=needs.split(), tasks=t, rewards=[dict(item=i, count=c) for i, c in rewards.items()], xp=xp, big=big, title=title, text=text))


# ------------------------------------------------------------------ first steps
q('start', 'welcome', 'Welcome', 'quest_book', (0, 0), '', ['read'], dict(bread=8, torch=16), 10,
  'You start with bare hands. By the end you will own eleven suits, a starfighter and a power plant fed from the Moon. This book shows you the way.\n'
  'Drag the map to move it and scroll to zoom. Click a quest to read it. The lines show a good order, but nothing here is locked: <do what you like, when you like>.\n'
  'Click any item in this book to see <how it is made>. Finished quests hold a reward, so come back to collect it.\n'
  'Press {quests} at any time to open the book, even if you have lost it. Tick the box below to begin.', big=True)
q('start', 'iron', 'Iron Age', 'iron_ingot', (1.4, 0), 'welcome', [('iron_pickaxe', 1), ('iron_ingot', 16)], dict(iron_ingot=6, coal=8), 10,
  'Every machine and nearly every part begins with iron. Look for it in caves and mountains, and smelt it in a furnace.\n'
  'Make an <iron pickaxe> first. Titanium and palladium crumble to nothing under anything weaker.')
q('start', 'copper', 'Good Conductor', 'copper_ingot', (2.6, -1.1), 'iron', [('copper_ingot', 16)], dict(copper_ingot=8), 10,
  'Copper goes into motors, circuits and cables. There is plenty of it around <Y 48>, just below the surface. Take all you see.')
q('start', 'redstone', 'Spark of Life', 'redstone', (2.6, 0), 'iron', [('redstone', 16)], dict(redstone=12), 10,
  'Dig deep: redstone is found below <Y 15>, and most of it lies near the bottom of the world. You will use a lot of it.')
q('start', 'gold', 'Not for Jewellery', 'gold_ingot', (2.6, 1.1), 'iron', [('gold_ingot', 4)], dict(gold_ingot=3), 10,
  'Gold carries current without losing any, so every circuit board needs a little. Look between <Y -64 and 32>, or in a badlands biome.')
q('start', 'titanium', 'Better Than Iron', 'titanium_ingot', (3.8, 1.6), 'iron', [('titanium_ingot', 4, 'titanium')], dict(titanium_ingot=4), 20,
  'A pale grey ore with bright flecks. It is found between <Y -48 and 56>, most of it close to <Y 4>. Smelt the raw titanium into ingots.\n'
  'Every suit after the first one is made of it, so keep mining.')
q('start', 'palladium', 'The Rare One', 'palladium_ingot', (3.8, 2.7), 'iron', [('palladium_ingot', 1, 'root')], dict(palladium_ingot=2), 30,
  'Palladium hides between <Y -64 and 20>, in small veins, and most of it lies around <Y -22>. It is what makes a flux core work.\n'
  'You need four ingots early on: one for your first suit, two for the generator and one for the gantry.')
q('start', 'plate', 'Plating', 'iron_plate', (3.8, -1.6), 'copper', [('iron_plate', 8)], dict(iron_plate=6), 10,
  'Two iron ingots on top of each other make two <armor plates>. They are the skin of all your machines.')
q('start', 'servo', 'Moving Parts', 'servo_motor', (5, -1.6), 'plate copper redstone', [('servo_motor', 2)], dict(servo_motor=2), 15,
  'A servo motor is a plate, some copper and a pinch of redstone. Everything in a suit that bends has one inside.')
q('start', 'circuit', 'Think Small', 'precision_circuit', (5, -.4), 'copper redstone gold', [('precision_circuit', 4)], dict(precision_circuit=2, amethyst_shard=4), 15,
  'Circuit boards control all your machines. Copper in the corners, redstone between them, gold in the middle.\n'
  'Later a fabricator prints them <four at a time> from less material.')
q('start', 'flux', 'A Star in Your Hand', 'mini_flux_core', (6.4, .6), 'circuit palladium', [('mini_flux_core', 1, 'root')], dict(redstone=16, copper_ingot=16), 50,
  'Copper, redstone and one ingot of palladium: a <Miniature Flux Core>. It gives a little power, and it does so forever.\n'
  'From here two roads lead on. <Built From Scrap> gives you a suit within minutes. <Power and Machines> is the way to all the others.', big=True)
q('start', 'cell', 'Bottled Lightning', 'power_cell', (6.4, -1.3), 'circuit', [('power_cell', 2)], dict(redstone_block=1), 15,
  'Power cells store energy. They go into weapons, thrusters, storage units and the gantry.')

# ------------------------------------------------------------------ the first suit
q('scrap', 'hammer', 'The Right Tool', 'forging_hammer', (0, 0), 'iron', [('forging_hammer', 1, 'mk_1')], dict(iron_ingot=5), 10,
  'No machine builds the first suit. You do, with a <Forging Hammer>: five iron ingots and two sticks.', big=True)
q('scrap', 'scrap', 'One Man\'s Trash', 'scrap_metal', (1.4, -.8), 'hammer', [('scrap_metal', 24, 'mk_1')], dict(scrap_metal=12, leather=2), 10,
  'The whole suit takes <52 scrap metal>. One raw iron gives 3. An iron ingot with a cobblestone gives 3 as well, an old bucket 9 and a minecart 15.\n'
  'Chests in mineshafts, dungeons and at weaponsmiths hold some, too.')
q('scrap', 'forge', 'Light the Forge', 'forge_anvil', (1.4, .8), 'hammer', ['forge_lit'], dict(coal=16), 15,
  'Put an anvil down and <hit it with the hammer>: it turns into a forge with a coal fire beside it.\n'
  'Too poor for an anvil? A <Forge Anvil> can also be crafted from scrap metal, an iron block and a campfire.')
q('scrap', 'part', 'Strike While It Is Hot', 'mk_1_helmet', (2.9, 0), 'scrap forge flux', ['forge_part'], dict(scrap_metal=8, piston=1), 25,
  'Look at the forge: a label shows the next part and what it needs.\n'
  '1. {use} with the hammer loads the metal.\n2. {use} again works the bellows until it glows.\n3. {attack} strikes. Aim for the <bright spot>, a blow beside it counts less than half.\n'
  'Hold {sneak} and press {use} to heat it up again, or to choose another part. The chestplate needs a Miniature Flux Core.')
q('scrap', 'mk_1', 'Built From Scrap', 'mk_1_chestplate', (4.3, 0), 'part', [('mk_1_chestplate', 1, 'mk_1'), 'forge_all'], dict(cooked_beef=16, data_chip=2), 100,
  'All six parts, made by hand: helmet, chestplate, two arms, two legs. You also need leather, redstone, a flint and steel and two pistons.\n'
  'Unfinished work stays on the anvil when you leave.', big=True)
q('scrap', 'wear_1', 'Suit Up', 'mk_1_right_arm', (5.7, -.8), 'mk_1', ['wear_mk_1'], dict(iron_ingot=6), 20,
  'Hold a part and press {use} to put it on, or press {suit_bay} and put all six into their slots. An Assembly Gantry can also <mount> the suit on you, with all its arms.')
q('scrap', 'flame', 'Bring the Heat', 'flint_and_steel', (5.7, .8), 'mk_1', ['special_flamethrower'], dict(coal=16), 20,
  'Hold {special} to use the flamethrower. It is hungry: keep an eye on the energy bar. The reactor in your chest slowly fills it up again.')
q('scrap', 'hop', 'Leap of Faith', 'feather', (7.1, 0), 'wear_1', ['fly'], dict(golden_apple=1), 30,
  'Press {jump} twice, or {flight}, and the boots fire. {jump} climbs, {sneak} descends, and you fly where you look.\n'
  'The MK 1 is slow and drinks power like nothing else. Plan your landing before you take off!')

# ------------------------------------------------------------------ power and machines
q('power', 'generator', 'Clean Energy', 'flux_core_generator', (0, 0), 'flux', [('flux_core_generator', 1, 'power')], dict(power_cable=12), 25,
  'The <Flux Core Generator> turns a reactor core into power. Its own frame takes one Miniature Flux Core, and it needs <another one inside> to run.', big=True)
q('power', 'power_on', 'Switch It On', 'mini_flux_core', (1.4, 0), 'generator', ['power_on'], dict(redstone=16), 20,
  'Set the generator down, open it and put a core in. This is what the cores give, in SE per tick:\n'
  'Miniature Flux Core <30>, Palladium Reactor Core <120>, Flux Core <300>, Exotic Matter Core <800>, Helium-3 Fusion Core <2400>.\n'
  'Only the palladium core wears out. The generator pauses while its own buffer is full.')
q('power', 'cable', 'Wired', 'power_cable', (2.8, 0), 'power_on', [('power_cable', 12)], dict(copper_ingot=12), 10,
  'Cables carry power between machines. Lay them from block to block: they join by themselves. Machines that touch each other need none.')
q('power', 'storage', 'Rainy Day', 'energy_storage', (4.2, -1.6), 'cable', [('energy_storage', 1)], dict(power_cell=2), 20,
  'An <Energy Storage Unit> between generator and machines collects power while nothing is running. Big jobs then no longer have to wait.')
q('power', 'fabricator', 'Printing Parts', 'component_fabricator', (4.2, 0), 'cable servo circuit', [('component_fabricator', 1)], dict(titanium_ingot=6, amethyst_shard=6), 30,
  'The <Suit Component Fabricator> prints everything a crafting table cannot: visors, pulsar emitters, thrusters, flux cores and more.\n'
  'It also makes plates, servos and circuits <from less material>. Connect it to power.')
q('power', 'print', 'Hot Off the Press', 'precision_circuit', (5.6, 0), 'fabricator', ['print'], dict(gold_ingot=3), 20,
  'Open the fabricator, choose a blueprint on the left, put the materials in and start it.\nClick an item in this book to see what the fabricator wants for it.')
q('power', 'palladium_core', 'Four Times the Power', 'palladium_core', (2.8, 1.6), 'power_on', [('palladium_core', 1)], dict(titanium_plate=4), 30,
  'Titanium plates, palladium and a miniature core make a <Palladium Reactor Core>. It gives 120 SE per tick, but it burns out after about an hour.\n'
  'You also need one to build the MK 2 and to print a real Flux Core.')
q('power', 'flux_core', 'The Real Thing', 'flux_core', (7, 0), 'print palladium_core', [('flux_core', 1)], dict(amethyst_shard=8, blaze_powder=2), 50,
  'The fabricator turns a palladium core into a <Flux Core>. In a generator it gives 300 SE per tick and never burns out. Better suits need one in their chest.', big=True)
q('power', 'charging', 'Fill Her Up', 'charging_station', (4.2, 1.6), 'cable', [('charging_station', 1)], dict(copper_ingot=16), 20,
  'A suit slowly charges itself. A <Suit Charging Station> does it much faster: connect it to power and hang your suit in it.')
q('power', 'table', 'Tune-Up', 'assembly_table', (5.6, 1.6), 'cable', [('assembly_table', 1)], dict(iron_plate=8), 20,
  'The <Advanced Assembly Table> repairs damaged parts with plates, and it installs upgrades. Power it, put a part in on one side and a plate or an upgrade on the other.')
q('power', 'upgrade', 'More of Everything', 'reactor_upgrade', (7, 1.6), 'table flux_core', ['upgrade'], dict(experience_bottle=8), 60,
  'Print a <Reactor, Thruster, Pulsar or Plating upgrade> and install it in a chestplate at the assembly table. Upgrades add up, so one is not the end.')

# ------------------------------------------------------------------ research and the gantry
q('workshop', 'gantry', 'The Workshop', 'assembly_gantry', (0, 0), 'cable cell servo', [('assembly_gantry', 1, 'gantry')], dict(iron_plate=12), 40,
  'The <Assembly Gantry> builds suits with four robot arms. It wants level ground <5 blocks wide, 3 deep and 5 high>.', big=True)
q('workshop', 'gantry_power', 'Feed the Arms', 'power_cable', (1.4, -.9), 'gantry', ['gantry_power'], dict(redstone_block=1), 20,
  'Run a cable to the gantry. It needs power for every step: 150 000 SE for an MK 2, and a lot more for the later suits. A storage unit next to it helps.')
q('workshop', 'computer', 'Research and Development', 'research_computer', (1.4, .9), 'gantry', [('research_computer', 1, 'computer')], dict(paper=8, lapis_lazuli=8), 30,
  'Blueprints are unlocked at the <Research Computer>. Connect it to power as well.')
q('workshop', 'chips', 'Data Is Power', 'data_chip', (2.8, .9), 'computer', [('data_chip', 4)], dict(data_chip=2), 20,
  'Research costs <data chips>, made from a circuit, paper, lapis and redstone. The MK 2 takes 4 of them, the MK 3 takes 8, and it goes up from there.')
q('workshop', 'research_2', 'Second Draft', 'mk_2_helmet', (4.2, .9), 'chips', ['research_mk_2'], dict(titanium_ingot=8), 30,
  'Put 4 chips into the computer, choose the MK 2 and press <Research>. The chips are paid at once, the energy flows in over time.')
q('workshop', 'parts', 'High Tech', 'pulsar_emitter', (4.2, -.9), 'gantry_power print', [('hud_visor', 1, 'mk_2'), ('pulsar_emitter', 2, 'mk_2'), ('flight_thruster', 2, 'mk_2')], dict(blaze_powder=4, amethyst_shard=8), 40,
  'Three things only the fabricator makes: a <HUD Visor> for the helmet, a <Pulsar Emitter> for each hand and a <Flight Thruster> for each boot.\n'
  'The thrusters need blaze powder, so a trip to the Nether is due.')
q('workshop', 'mk_2', 'Thin Air', 'mk_2_chestplate', (5.8, 0), 'research_2 parts palladium_core', [('mk_2_chestplate', 1, 'mk_2')], dict(titanium_ingot=8, cooked_beef=16), 100,
  'Open the gantry, choose the MK 2, put the listed parts in and press <Start>. The arms build it piece by piece in front of you.\n'
  'When it is done, press <Suit Up>, stand still and enjoy. The MK 2 is fast, but it <ices up above Y 230>.', big=True)
q('workshop', 'alloy', 'The Golden Mix', 'gold_titanium_ingot', (7.2, -.9), 'mk_2', [('gold_titanium_ingot', 16)], dict(gold_titanium_ingot=8), 30,
  'Three titanium ingots and one of gold make four of <alloy>. It does not ice up. Everything from the MK 3 on is plated with it, so make a stack.')
q('workshop', 'research_3', 'Lesson Learned', 'mk_3_helmet', (7.2, .9), 'mk_2', ['research_mk_3'], dict(data_chip=3), 40,
  'Eight more data chips unlock the MK 3: thicker plates, a corebeam in the chest and missiles in the shoulders.')
q('workshop', 'mk_3', 'First in Line', 'mk_3_chestplate', (8.8, 0), 'alloy research_3 flux_core', [('mk_3_chestplate', 1, 'mk_3')], dict(diamond=3, data_chip=4), 200,
  'The first real fighter. It needs a <Flux Core>, 37 alloy plates, red dye and 2 TNT.\n'
  'With it you can go to <space>, and three new chapters open up: Flight School, Every Suit and Suit Gallery.', big=True)

# ------------------------------------------------------------------ flight school
q('pilot', 'take_off', 'Clear for Take-Off', 'feather', (0, 0), 'wear_1', ['fly'], dict(bread=8), 15,
  '{jump} twice, or {flight}: take off. {forward} flies where you look. {jump} climbs, {sneak} descends, and touching the ground while you descend lands you.\n'
  'If you fall without having taken off, the <emergency thrusters> of an MK 2 or better catch you.', big=True)
q('pilot', 'boost', 'Faster Than Sound', 'flight_thruster', (1.5, -1), 'take_off', ['boost'], dict(cooked_beef=8), 20,
  'Hold {sprint} while you fly. The cone of cloud behind you is the sound barrier. An MK 85 does more than 200 km/h; the MK 1 does not.')
q('pilot', 'hover', 'Stand Still, Up There', 'slime_ball', (1.5, 1), 'take_off', ['hover'], dict(arrow=16), 20,
  'Press {hover} in the air and the suit holds its place, so that your hands are free to aim. The MK 1 cannot do this.')
q('pilot', 'pulsar', 'Hello, Creeper', 'pulsar_emitter', (3, -1), 'boost', ['pulsar'], dict(gunpowder=8), 20,
  '{pulsar_right} and {pulsar_left} fire the pulsars in your palms. Tap for a quick shot, or <hold and let go> for a charged one with three times the punch.')
q('pilot', 'target', 'Eyes on It', 'spyglass', (3, 1), 'hover', ['target'], dict(ender_pearl=2), 20,
  'Look at a creature and press {target} to lock on to it. Your shots now bend towards it, and missiles hunt it down. Press again to let it go.')
q('pilot', 'corebeam', 'Straight From the Chest', 'flux_core', (4.5, -1), 'pulsar', ['corebeam'], dict(power_cell=4), 30,
  'Hold {corebeam}. The reactor charges for a moment and then fires a beam that burns through every creature in its way. MK 3 or better.')
q('pilot', 'special', 'Party Trick', 'tnt', (4.5, 1), 'target', ['special'], dict(tnt=4), 30,
  'Every suit has one ability of its own on {special}: flamethrower, afterburner, missiles, laser, sentry guns, shield, blade… The suit bay tells you which one is yours.')
q('pilot', 'faceplate', 'Fresh Air', 'hud_visor', (6, -1), 'corebeam', ['faceplate'], dict(cookie=16), 10,
  '{faceplate} opens the faceplate. On nanotech suits the whole armor flows back into its housing, and out again when you press the key once more.')
q('pilot', 'bay_key', 'Look in the Mirror', 'charging_station', (6, 1), 'special', ['suit_bay'], dict(experience_bottle=4), 10,
  '{suit_bay} opens the suit bay: put parts on, take them off and see how they are doing. The settings of the mod are there, too.')

# ------------------------------------------------------------------ all the others
q('suits', 'mk_4', 'Second Skin', 'mk_4_chestplate', (0, 0), 'mk_3', [('mk_4_chestplate', 1)], dict(diamond=2, data_chip=4), 100,
  '10 chips. Lighter servos, a faster reactor and a <wrist laser> that cuts through mobs and stone. A good suit for every day.', big=True)
q('suits', 'mk_5', 'Carry-on Luggage', 'mk_5_case', (1.5, -1.3), 'mk_4', [('mk_5_case', 1, 'mk_5')], dict(leather=8, data_chip=4), 100,
  '12 chips. Wear a complete MK 5 and press {special}: it folds into a <case>. Put the case on the ground and use it, or use it in the air, and the suit unfolds around you.')
q('suits', 'quantum', 'Two Places at Once', 'quantum_processor', (1.5, 1.3), 'mk_4', [('quantum_processor', 2)], dict(ender_pearl=4, amethyst_shard=8), 50,
  'The next suits think for themselves, and for that they need <Quantum Processors>: 3 circuits, a diamond, an ender pearl and 4 amethyst in the fabricator.')
q('suits', 'mk_42', 'Loose Parts', 'mk_42_chestplate', (3, 0), 'mk_4 quantum', [('mk_42_chestplate', 1, 'mk_42')], dict(diamond=4, data_chip=6), 150,
  '16 chips. Each of its parts flies <by itself>. Press {special} to blast them off your body.', big=True)
q('suits', 'recall', 'Come to Papa', 'mk_42_right_arm', (3, -1.5), 'mk_42', ['recall'], dict(ender_pearl=4), 40,
  'Leave an MK 42 or later in a charging station or a bay, walk away and press {recall}. The parts come flying and close around you, one after the other.')
q('suits', 'mk_43', 'Extra Eyes', 'mk_43_chestplate', (4.5, 0), 'mk_42', [('mk_43_chestplate', 1)], dict(diamond=4, data_chip=8), 150,
  '20 chips. Thicker plates and two <sentry guns> on the shoulders. {special} switches them on, and they shoot at monsters without your help.')
q('suits', 'mk_44', 'Walking Fortress', 'mk_44_chestplate', (6, -1.3), 'mk_43', [('mk_44_chestplate', 1, 'mk_44')], dict(netherite_scrap=2, data_chip=10), 300,
  '28 chips and a mountain of alloy: the <Mammoth>. Its fists shatter armor and {special} shakes the ground. It is slow, so let it fall from the sky instead: see Suit Gallery and Jim.', big=True)
q('suits', 'exotic', 'Exotic Matter', 'exotic_core', (4.5, 1.6), 'mk_43', [('exotic_core', 1, 'exotic')], dict(amethyst_shard=16), 200,
  'A Flux Core, a <Nether Star>, palladium, amethyst and two processors, and 200 000 SE. So go and beat the Wither first. An MK 43 makes that a lot easier.')
q('suits', 'nanites', 'Liquid Metal', 'nanites', (6, 1.6), 'exotic', [('nanites', 32, 'nanotech')], dict(nanites=16), 100,
  'Millions of tiny machines, sixteen handfuls at a time: alloy, a quantum processor, redstone and <netherite scrap> in the fabricator. An MK 50 takes 120.')
q('suits', 'mk_50', 'Flowing Armor', 'mk_50_chestplate', (7.5, .8), 'nanites', [('mk_50_chestplate', 1, 'nanotech')], dict(diamond=8, data_chip=16), 400,
  '32 chips. The suit lives in the housing on your chest and pours over your body. It <repairs itself>, and {special} forms a shield.', big=True)
q('suits', 'mk_85', 'The Last Word', 'mk_85_chestplate', (9.2, .8), 'mk_50', [('mk_85_chestplate', 1, 'mk_85')], dict(netherite_ingot=2, enchanted_golden_apple=1), 1000,
  '48 chips, 196 nanites and two Exotic Matter Cores. {special} grows an <energy blade> on your arm. And stay outside in a thunderstorm: lightning <supercharges> this suit.', big=True)
# ------------------------------------------------------------------ storage, Jim, the orbital drop
q('gallery', 'bay', 'Suit Gallery', 'armor_bay', (0, 0), 'charging titanium', [('armor_bay', 1, 'armory')], dict(titanium_plate=6), 40,
  'An <Armor Bay> is three blocks high and stores one suit behind glass. Put several next to each other and they join into one long wall.', big=True)
q('gallery', 'bay_store', 'Rest Now', 'mk_2_helmet', (1.5, 0), 'bay', ['bay_store'], dict(power_cell=4), 30,
  'Connect the bay to power, wear a suit and use the bay: <Store my suit>. In there it is repaired and charged by itself.')
q('gallery', 'earpiece', 'Good Company', 'jim_earpiece', (3, 0), 'bay_store', [('jim_earpiece', 1, 'jim')], dict(amethyst_shard=4), 40,
  'This is where <Jim> lives. Carry the earpiece with you, and he hears what you write in the chat. Use it to see a list of all your suits.')
q('gallery', 'jim_call', 'Jim, I Need a Suit', 'mk_3_right_arm', (4.5, -.9), 'earpiece', ['jim_call'], dict(golden_carrot=8), 60,
  'Write in the chat: <Jim call MK 2>, or whichever suit you have stored. <Jim call any suit> works as well.\n'
  'Either the whole suit lands and opens for you, or its parts come flying one by one. And if you are falling, it catches you!', big=True)
q('gallery', 'jim_return', 'Thanks, Jim', 'jim_earpiece', (4.5, .9), 'earpiece', ['jim_return'], dict(cookie=16), 20,
  'Land and write <Jim send it back>. The suit leaves you and flies home to a free bay.\n<Jim status> tells you where all your suits are, and <Jim help> what else he understands.')
q('gallery', 'step_out', 'Stay', 'mk_3_left_leg', (3, 1.6), 'bay_store', ['step_out'], dict(iron_ingot=8), 30,
  'Land and press {step_out}. The suit opens at the back, you step out, and it <stays standing> there on guard. Use it to climb back in. It does not charge out here: that takes an Armor Bay or a charging station.')
q('gallery', 'uplink', 'Long Way Down', 'orbital_uplink', (6, 0), 'jim_call mk_44', [('orbital_uplink', 1, 'orbital')], dict(experience_bottle=16), 200,
  'The Mammoth does not fit into any bay. The <Orbital Uplink> connects you to Cradle, a carrier in orbit with a Mammoth on board.\nIt is the most expensive thing the fabricator can print: 900 000 SE.')
q('gallery', 'drop', 'Special Delivery', 'mk_44_helmet', (7.5, 0), 'uplink', ['orbital_drop'], dict(golden_apple=4), 100,
  'Go outside, use the uplink, choose a landing site on the map and press <Deploy>. Or just tell Jim: <Jim call Mammoth>.\nThen look up and take a few steps back.', big=True)

q('gallery', 'scars', 'Battle Scars', 'mk_2_chestplate', (0, 3), 'bay', ['scarred'], dict(iron_plate=4), 20,
  'Claws leave <scratches>, arrows leave dents, explosions leave soot, and a hard landing cracks the legs. On nanotech suits whole pieces <crumble away>.\n'
  'A damaged part still protects you, until it breaks. Repair it in an <Armor Bay>, at the assembly table, or read on.')
q('gallery', 'bot', 'Dummy, Come Here', 'workshop_bot', (1.5, 3), 'scars', [('workshop_bot', 1, 'bot')], dict(power_cell=2), 60,
  'The fabricator makes <DUM-E>: an arm on wheels with a good heart. Put it down and it follows you. {use} sends it home or calls it back, {sneak} and {use} pack it up.\n'
  'It is a little clumsy, so be nice. Do not hit it.', big=True)
q('gallery', 'bot_repair', 'Good as New', 'iron_plate', (3, 3), 'bot', ['bot_repair'], dict(iron_plate=8), 40,
  'Stand still with a damaged suit on and <DUM-E> rolls up and welds it, part by part. It also looks after your suits in <bays>, in charging stations and wherever you left them standing.\n'
  'And if you are on fire, it has an extinguisher.')
q('gallery', 'dock', 'Robot Charging Station', 'robot_dock', (4.5, 3), 'bot', [('robot_dock', 1), 'bot_dock'], dict(redstone_block=2), 40,
  'DUM-E runs on a battery. Connect a <Robot Charging Station> to power and it moves in by itself. It drives there when the battery is low, and waits there when you send it home.\n'
  'Far from home, give it a <power cell>.')
q('gallery', 'bot_call', 'Jim, Where Is That Robot?', 'jim_earpiece', (6, 3), 'bot_repair earpiece', ['bot_call'], dict(cookie=16), 20,
  'Write <Jim call DUM-E> or <Jim repair my suit> and it comes, no matter how far away it is. <Jim send DUM-E home> does what it says.')

# ------------------------------------------------------------------ space
q('space', 'orbit', 'The Whole World', 'mk_3_helmet', (0, 0), 'mk_3', [('mk_3_chestplate', 1, 'mk_3'), 'space'], dict(experience_bottle=8), 150,
  'Fly straight up. The sky turns black, and from about <Y 500> you begin to see that the Earth is a cube. Space begins at <Y 1000>.\n'
  'You need a closed suit with power: the MK 1 is full of holes. Do not open the faceplate up there.', big=True)
q('space', 'ship', 'Wheels Up', 'starship', (1.6, -1.2), 'orbit', [('starship', 1, 'starship')], dict(golden_carrot=16), 100,
  'The <Peregrine Starfighter> seats five and has its own air, so you need no suit inside. Use it on level ground with <14 x 8 blocks> of space. Hit it five times to pack it up again.', big=True)
q('space', 'ship_fly', 'Stick and Rudder', 'phantom_membrane', (3.2, -2), 'ship', ['ship_fly'], dict(cooked_beef=16), 40,
  'Climb in with {use}. {jump} lifts off, {forward} flies where you look, {sneak} descends and lands. Hold {forward} and {sprint} for <full thrust>.\nOn the ground, {sneak} lets you out.')
q('space', 'ship_fire', 'Pew Pew', 'pulsar_upgrade', (4.8, -2), 'ship_fly', ['ship_fire'], dict(gunpowder=16), 40,
  'Hold {attack}: the two long cannons fire in turn, right at where you look. The wings fold when you land and sweep back at full thrust.')
q('space', 'moon', 'One Small Step', 'moon_dust', (3.2, 0), 'orbit', ['moon'], dict(diamond=4), 300,
  'Climb above <Y 1060> and look at the Moon: a marker shows the way. Hold {forward} and {sprint}, and stay on course.\n'
  'A suit takes a while. The starfighter does it in <under a minute>.', big=True)
q('space', 'helium', 'Blue Gold', 'helium_3', (4.8, 0), 'moon', [('helium_3', 12, 'fusion')], dict(titanium_ingot=16), 100,
  'Below the grey plains lie old lava tubes, and blue <Helium-3 Crystals> glow on their walls. Look for round, black holes in the ground. Bring an iron pickaxe or better.')
q('space', 'air', 'Breathe In', 'life_support_unit', (4.8, 1.5), 'moon', ['breathe'], dict(oak_sapling=4, bread=16), 60,
  'A <Life Support Unit> fills everything within 12 blocks with air, and it needs no power. Put one next to your bed, use the bed, and you wake up on the Moon.')
q('space', 'landing', 'Somebody Was Here', 'gold_foil', (3.2, 1.5), 'moon', ['site_landing'], dict(gold_ingot=8), 60,
  'Two astronauts left their lander, a flag and a crate behind. Such <landing sites> are easy to spot on the open plain.')
q('space', 'station', 'Nobody Answers', 'habitat_panel', (3.2, 2.9), 'landing', ['site_station'], dict(data_chip=8), 80,
  'The <research station> was given up long ago. The log of its last crew is still inside, and so are some of their supplies.')
q('space', 'foundry', 'Site 7', 'habitat_lamp', (4.8, 2.9), 'station', ['site_foundry'], dict(quantum_processor=2), 120,
  'Somewhere out there stands a <foundry> with a garden under glass, built by the people who came before you. It is large, and it is rare. Bring a starfighter.')
q('space', 'fusion', 'Worth the Trip', 'fusion_core', (6.6, 0), 'helium exotic', [('fusion_core', 1, 'fusion')], dict(nether_star=1), 500,
  'An Exotic Matter Core, 12 helium-3, two processors and six alloy plates: a <Helium-3 Fusion Core>. 2400 SE per tick, forever. That is all the power you will ever need.', big=True)

q('pilot', 'ice', 'Icing Problem', 'packed_ice', (7.5, -1), 'faceplate mk_2', ['ice', 'thaw'], dict(coal=32), 60,
  'High up it gets cold, and the <MK 2> has nothing against that. Frost creeps out of its joints, then ice grows on the shoulders, the helmet and the arms. It makes the suit heavy and slow, and in the end <the thrusters freeze>.\n'
  'The gauge below the name of the suit shows the temperature and the ice. Snowy land, rain and speed make it worse. Fly lower or stand near something warm and it <melts and breaks off>. Later suits hardly mind the cold.')
q('pilot', 'storm', 'Storm Chaser', 'lightning_rod', (7.5, 1), 'bay_key', ['tornado'], dict(golden_apple=1, ender_pearl=4), 60,
  'Clouds gather before it rains, and the strongest thunderstorms can bring a <tornado>. It grows out of the clouds, wanders, and pulls in whatever is not too heavy. That includes you.\n'
  'Get within <120 blocks> of one and live. Suits with strong thrusters can fight the wind. Count the seconds between lightning and thunder: three of them make a kilometre.')

# ------------------------------------------------------------------ other earths
q('earths', 'omens', 'Something in the Sky', 'ender_eye', (0, 0), '', ['read'], dict(spyglass=1), 20,
  'There are other Earths. Most of the time they pass each other unseen, but now and then two of them begin to occupy <the same space>. That is an incursion.\n'
  'The world is checked <every 30 minutes> and each time there is a chance of <5 in 100>. It can happen tonight or not for days. An incursion takes two to four hours: first strange lights, then a portal opens in the sky, then the other Earth comes through it. When it gets close, the ground trembles and blocks tear loose and float up.\n'
  'If nobody does anything, they collide. Your world survives that and nobody loses their things, but <the other Earth does not>, and the ground near you will carry scars. There is one other way out: <up>.', big=True)
q('earths', 'seal', 'Mind the Gap', 'pulsar_emitter', (1.5, -1.3), 'omens', ['seal'], dict(rift_shard=1, experience_bottle=8), 80,
  'During an incursion <fractures> open in the air. They hum, they glow, and things fall out of them. Shoot them with pulsars, arrows or anything else until they close.\n'
  'Every closed fracture gives reality some of its stability back and leaves a <Rift Shard>. If stability is still high enough at the end, the other Earth drifts away.')
q('earths', 'monitor', 'Situation Room', 'multiverse_monitor', (1.5, 1.3), 'omens', [('multiverse_monitor', 1)], dict(ender_eye=2), 40,
  'The <Multiverse Monitor> shows all known Earths, how far away they are, how stable reality is, how long the current phase lasts and what can still be done.\n'
  'Print one in a fabricator and give it a little power.')
q('earths', 'omega', 'Bigger Problems', 'omega_forge', (3.2, 0), 'seal monitor fusion', [('omega_forge', 1, 'omega_forge')], dict(netherite_ingot=1, gold_titanium_ingot=16), 200,
  'No gantry can build what comes next. The <Omega Forge> needs a lot of free space and a lot of power: put a fusion core into the generator that feeds it.\n'
  'Choose a project on its screen, load the materials and start it. It works through <five stages>, and you can watch all of them. Cables bring the energy, hoppers the materials.', big=True)
q('earths', 'scanner', 'Is Anybody There?', 'dimensional_scanner', (4.8, 0), 'omega', [('dimensional_scanner', 1, 'scanner')], dict(ender_pearl=8), 100,
  'The <Dimensional Scanner> is the first project worth building. Scan until it has found another Earth, choose that Earth, and open a <gate>. It needs a few blocks of room in front.')
q('earths', 'other', 'Another Earth', 'prism_crystal', (6.4, 0), 'scanner', ['other_earth'], dict(golden_apple=2, torch=32), 250,
  'Step through the gate. Four Earths are out there: <Cinder> burned down, <Viridia> is overgrown with glowing forests, <Rime> froze in an endless evening, and <Prisma> is made of crystal.\n'
  'Each has a sky, a ground and weather of its own. The gate back stays open where you arrived.', big=True)
q('earths', 'crystals', 'Souvenirs', 'cryon_crystal', (8, -1.2), 'other', [('ember_crystal', 4), ('lumen_spore', 4), ('cryon_crystal', 4), ('prism_crystal', 4)], dict(rift_shard=2, data_chip=8), 150,
  'Every Earth has one thing that exists nowhere else: <Ember Crystals> on Cinder, <Lumen Spores> on Viridia, <Cryon Crystals> on Rime and <Prism Crystals> on Prisma. Look for the glowing ore in their rock.')
q('earths', 'alloy_o', 'Not From Around Here', 'omega_alloy', (8, 1.2), 'other', [('omega_alloy', 8, 'omega_alloy')], dict(netherite_scrap=4), 120,
  'Gold-titanium, netherite and Ember Crystals become <Omega Alloy>. Everything big is made of it, so let the forge repeat this project for a while.')
q('earths', 'quantum_parts', 'Spare Parts for Reality', 'field_coil', (9.6, 1.2), 'alloy_o crystals', [('field_coil', 2), ('quantum_cell', 1), ('entangled_core', 1)], dict(omega_alloy=2), 150,
  '<Field Coils> bend space, <Quantum Energy Cells> hold more than a whole room of batteries, and an <Entangled Core> is in two places at once. Each of them needs something from another Earth.')
q('earths', 'anchor', 'Hold Still', 'spatial_anchor', (9.6, -.4), 'quantum_parts', [('spatial_anchor', 1)], dict(field_coil=1), 120,
  'A running <Spatial Anchor> keeps everything within 48 blocks in place. Nothing breaks there when the ground shakes, and fractures in its field close by themselves.\n'
  'Every anchor also <slows down the decay> of reality. Several of them can be enough to prevent a collision.')
q('earths', 'stabilizer', 'Pushing Back', 'reality_stabilizer', (11.2, .4), 'quantum_parts', [('reality_stabilizer', 1)], dict(quantum_cell=1, diamond=8), 300,
  'The <Reality Stabilizer> pushes an approaching Earth away, and both worlds live. It works from the phase of emergence on.\n'
  'Somebody has to keep it in resonance: hold the needle in the green field. If it drifts off, the machine gets hot, and when it overheats you have to wait.', big=True)
q('earths', 'hold', 'Hold the Line', 'beacon', (12.8, -.4), 'stabilizer', ['held'], dict(nether_star=1, experience_bottle=32), 500,
  'Live through an incursion and have reality hold, in whatever way: closed fractures, anchors or the stabilizer.', big=True)
q('earths', 'lens', 'Point of No Return', 'singularity_lens', (11.2, 2), 'quantum_parts', [('singularity_lens', 1)], dict(prism_crystal=8), 150,
  'A <Singularity Lens> focuses more energy than any matter can bear. There is only one machine that needs one, and it melts with every shot.')
# the last suit needs the other Earths, so it comes after them
q('suits', 'living_metal', 'It Listens', 'living_metal', (9.2, 2.2), 'mk_85 lens', [('living_metal', 8)], dict(rift_shard=2, nanites=24), 300,
  'Nanites, alloy and a crystal from each of the four other Earths, melted together in the <Omega Forge>. What comes out is a <liquid that remembers a shape>. An MK 100 takes 128 of it.')
q('suits', 'mk_100', 'Second Skin', 'mk_100_chestplate', (10.9, .8), 'living_metal', [('mk_100_chestplate', 1, 'mk_100')], dict(netherite_ingot=4, enchanted_golden_apple=2), 2000,
  '64 chips, 128 Living Metal and a dozen nether stars. The <MK 100> has no plates at all: it flows over you, closes its own wounds and yours, and {special} shoots out <strands> that grab whatever is in front of you. {faceplate} opens the hood; sneak with it and the whole suit flows away.', big=True)
q('earths', 'breaker', 'The Last Resort', 'earthbreaker', (12.8, 2), 'lens', [('earthbreaker', 1)], dict(quantum_cell=2), 500,
  'The <Earthbreaker> ends an Earth. It saves yours, and it costs theirs: the destroyed Earth is gone for a very long time, with everything that could be found there.\n'
  'It wants open sky, a lens, a full charge and a chosen target, and it asks twice. During the countdown it can still be stopped.', big=True)

q('earths', 'escape', 'Plan B', 'grass_block', (3.2, 2.4), 'monitor', ['new_earth'], dict(oak_sapling=4, bread=16, experience_bottle=16), 300,
  'When two Earths are about to collide and nothing helps any more, <leave>. Fly up in a suit or a starfighter until you are in space, and watch from there.\n'
  'Your Earth breaks apart below you, and another one takes its place: a <new world with a new seed>, untouched. What you carry stays with you, everything you built stays behind.', big=True)

FACTS = dict(  # what a task says that is not about an item
    forge_lit='Light a forge', forge_part='Forge any part', forge_all='Forge all six parts', wear_mk_1='Wear a complete MK 1', special_flamethrower='Use the flamethrower', fly='Take off in a suit', power_on='Run a generator',
    ice='Let the MK 2 ice up', thaw='Get rid of the ice', tornado='Get within 120 blocks of a tornado', seal='Close a fracture', other_earth='Set foot on another Earth', held='See an incursion prevented', new_earth='Escape from a dying Earth',
    print='Print something', upgrade='Own an upgraded chestplate', gantry_power='Give the gantry power', research_mk_2='Research the MK 2', research_mk_3='Research the MK 3', boost='Boost in flight', hover='Hover', pulsar='Fire a pulsar', target='Lock on to something',
    corebeam='Fire the corebeam', special='Use the special of a suit', faceplate='Open the faceplate or stow the nanites', suit_bay='Open the suit bay', recall='Recall a suit', bay_store='Store a suit in a bay', jim_call='Have Jim send a suit', jim_return='Have Jim take a suit back',
    scarred='Get a scratch on your suit', bot_repair='Have DUM-E repair your suit', bot_dock='See DUM-E drive to its station', bot_call='Call DUM-E with Jim',
    step_out='Step out of a suit', orbital_drop='Call the Mammoth down', space='Reach space', ship_fly='Fly the starfighter', ship_fire='Fire its cannons', moon='Set foot on the Moon', breathe='Stand in air on the Moon', site_landing='Find a landing site', site_station='Find the research station', site_foundry='Find the foundry')
GET = dict(  # where things come from that no recipe makes
    cinder_rock='Mine it on the Earth called Cinder.', viridian_rock='Mine it on the Earth called Viridia.', rime_rock='Mine it on the Earth called Rime.', prismite='Mine it on the Earth called Prisma.', ember_ore='Mine it on the Earth called Cinder.', lumen_ore='Mine it on the Earth called Viridia.', cryon_ore='Mine it on the Earth called Rime.', prism_ore='Mine it on the Earth called Prisma.',
    ember_crystal='Mine the glowing ore in the rock of the Earth called Cinder.', lumen_spore='Mine the glowing ore in the rock of the Earth called Viridia.', cryon_crystal='Mine the glowing ore in the rock of the Earth called Rime.', prism_crystal='Mine the glowing ore in the rock of the Earth called Prisma.',
    lumen_stem='Trunks of the giant mushrooms on Viridia.', lumen_cap='Caps of the giant mushrooms on Viridia.', ash='Covers the ground of Cinder.', prism_sand='Covers the ground of Prisma.', lumen_moss='Covers the ground of Viridia.',
    raw_titanium='Mine titanium ore with an iron pickaxe or better, between Y -48 and 56. Most of it is close to Y 4. The Moon has some, too.', raw_palladium='Mine palladium ore with an iron pickaxe or better, between Y -64 and 20. Most of it is around Y -22.',
    helium_3='Break the blue crystals in the lava tubes of the Moon. Each gives one or two.', moon_dust='Dig it up on the Moon.', lunar_rock='Mine it on the Moon.', lunar_basalt='Mine it on the Moon.', lunar_ice='Mine it on the Moon, deep underground.', lunar_titanium_ore='Mine it on the Moon with an iron pickaxe or better. It gives more than the ore on Earth.',
    helium_crystal='Grows on the walls of the lava tubes of the Moon.', titanium_ore='Underground between Y -48 and 56, most of it close to Y 4.', deepslate_titanium_ore='Underground between Y -48 and 8.', palladium_ore='Underground between Y -64 and 20, most of it around Y -22.', deepslate_palladium_ore='Underground between Y -64 and 8, most of it around Y -22.',
    mk_5_case='Wear a complete MK 5 and press the key for the suit special: it folds into this case.', **{'mk_1_' + s: 'Forged by hand: hit an anvil with a Forging Hammer, then load scrap metal, work the bellows and strike the bright spot.' for s in ('helmet', 'chestplate', 'left_arm', 'right_arm', 'left_leg', 'right_leg')})
SCREEN = dict(title='QUEST BOOK', progress='%s of %s done', claim='CLAIM REWARD', claim_all='CLAIM ALL (%s)', claimed='CLAIMED', read='I have read this', got_it='GOT IT', pin='TRACK', unpin='TRACKED', tasks='WHAT TO DO', rewards='REWARD', recipes='Item Guide', recipes_about='How everything is made. Click an item', back='BACK', later='Comes after: %s',
              xp='%s experience', crafting='CRAFTING TABLE', smelting='FURNACE', fabricating='COMPONENT FABRICATOR', strategic='OMEGA FORGE', gantry='ASSEMBLY GANTRY: %s', cost='%s SE   %s s', no_recipe='No recipe', found='WHERE TO GET IT', vanilla='An ordinary Minecraft item: look for it in the world.', page='%s / %s', select='Choose a quest on the map',
              all_done='Every quest is done. The rest is up to you.', open='%s: quest book', done='QUEST COMPLETE', done_many='%s QUESTS COMPLETE', reward_ready='Press %s to collect your reward', click='Click: how it is made', shapeless='ANY ORDER', once='done')


def load(own):
    """Everything the game reads; item names get their namespace here."""
    full = lambda i: i if ':' in i else (f'{NS}:{i}' if i in own else f'minecraft:{i}')
    chapters = [dict(id=i, icon=full(icon), color=c) for i, icon, c, *_ in CHAPTERS]
    names = {c[0] for c in CHAPTERS}
    out = []
    for x in Q:
        assert x['chapter'] in names
        for t in x['tasks']: assert 'fact' not in t or t['fact'] in FACTS, t
        out.append({k: v for k, v in dict(id=x['id'], chapter=x['chapter'], icon=full(x['icon']), x=x['x'], y=x['y'], big=x['big'], xp=x['xp'], needs=x['needs'], tasks=[{**t, **({'item': full(t['item'])} if 'item' in t else {})} for t in x['tasks']],
                                             rewards=[dict(item=full(r['item']), count=r['count']) for r in x['rewards']]).items()})
    return dict(chapters=chapters, quests=out)


def language(L):
    for i, _, _, name, about in CHAPTERS: L[f'quest.{NS}.chapter.{i}'] = name; L[f'quest.{NS}.chapter.{i}.about'] = about
    for x in Q: L[f'quest.{NS}.{x["id"]}'] = x['title']; L[f'quest.{NS}.{x["id"]}.text'] = x['text']
    for k, v in FACTS.items(): L[f'quest.{NS}.fact.{k}'] = v
    for k, v in GET.items(): L[f'quest.{NS}.get.{k}'] = v
    for k, v in SCREEN.items(): L[f'screen.{NS}.quests.{k}'] = v


if __name__ == '__main__': print(len(CHAPTERS), 'chapters,', len(Q), 'quests')
