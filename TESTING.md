# Test report

Tested jar: `Orbitwright-1.21.1.jar`, 10.4 MB, SHA-256 `7a7609e1ddad7103b58d93fb353f1ac834acb73141cce8358bee2f0f2850405e`

**In the game client: 868 checks passed, 0 failed. On a headless dedicated server: 13 of 13 passed.**

## How it was tested

- Windows 11, Intel i7-12700, GTX 1660 Super, Java 21, Minecraft 1.21.1, Fabric Loader 0.19.5, Fabric API 0.116.17.
- The release jar ran in the real game client. A script pressed keys and moved the mouse through the game's own input code, then compared the result on the server and the client. Screenshots were taken along the way and looked at.
- **Quest book:** the script opened it with the key, read every page, clicked through recipes, finished quests by really doing what they ask, collected rewards, and checked the book again after leaving the world and coming back. It also checked that every item a quest asks for can be made or found.
- **Fit of the suits:** the test player wore a bright magenta and blue skin. The script counted skin pixels in pictures of all ten suits while putting them on, standing, sneaking, sprinting and flying, and measured in steps of half a tick how deep any plate sits in the body.
- **Forging the MK 1:** all six parts, in survival, with real mouse clicks. The script aimed at the bright spot, missed on purpose, hit cold metal, left the world with a half-finished helmet and came back.
- **Starfighter:** flown from the grass to the Moon and down to the ground with normal keys, low over land that had never been visited, and with a second player aboard. The cannons were fired at targets ahead and beside the ship.
- **Jim:** commands typed into the chat, wrong names, full bays, unloaded chunks and other players' suits.
- **Distant land:** the time to make it and what it costs per frame were measured alone, with no other game running.
- **Bad moments:** leaving, being hit and dying in the middle of a suit-up, on a dedicated server. No piece was lost.
- **A server that stands still:** in the middle of a flight at full speed, the server was frozen for up to six seconds. The crew stays aboard.
- The last change to the jar only touched how the server keeps the crew of the starfighter aboard. After it, all tests with the ship, with several players and on the server ran again. The others ran on the build before it.
- Five games ran at the same time on this PC, so times such as "the server charts the world" are longer than in normal play. The tests that measure frames per second ran alone, in a window of 1280 x 720.

## Seen and not explained

- **Stepping out of a suit with a wall behind you** did not react to the key in 3 of 23 runs. All three happened while other copies of the game were rendering film scenes on the same PC. It could not be brought back in 19 later runs, some of them under the same load, so the cause is not known. If it happens to you, press U again.

## Not tested

- **Sound by ear.** The sound files load without errors, are triggered and vary as intended, but nobody has listened to them all. Volume or character may need adjusting. **Engine and machine hum** in the settings turns the constant ones down.
- **The Minecraft launcher.** The game was started directly with the launcher's installed files and an offline test account.
- **A normal public server.** The server tests ran on Fabric's headless test server.
- **Other mods.** Only Fabric API was installed. Sodium, Iris with shader packs, and the Distant Horizons mod were not tried. If the picture looks wrong with one of them, turn off **Light and water** and **Distant land** in the settings.
- **Space with other generators.** The planet and the Moon were tested in a normal and a superflat world, not with world generation mods.
- **Long play.** Each test ran for one to two minutes. Balance over a long survival game, and the order of the quests, are an estimate.
- **Other systems.** macOS, Linux and other graphics cards.

## Known limits

- The gantry needs its full 5 × 3 × 5 space and cannot be moved with pistons.
- Suits use their own slots (key K), not the four normal armor slots. Normal armor comes off when a suit component takes its place.
- Distant land is worked out from the world's seed, so it shows the shape of the ground, water, and trees that fit the biome. Real buildings and real trees appear on it where you have already been.
- On somebody else's server, distant land needs this mod on the server, too. It can be turned off there.
- The land within about 4,000 blocks of you appears on the planet as it is in your world. The rest of the globe shows biomes from further out, enlarged three times so they look like continents. The map follows you when you travel.
- On the Moon, distant land shows craters and hills. Boulders and buildings appear once their blocks are loaded.
- The way to the Moon is a course through its own small world. If you stray too far from the rings, the suit brings you back.
- The Peregrine needs a landing place 14 blocks wide and 8 long, and does not fly well in the tight spaces of the Nether.
- The MK 1 has no display, pulsars or hover. That is intended.
- A suit that stands somewhere cannot be charged by cables or generators beside it. That is intended, too.

## Results in the game client

### Quest book

| Result | Check | Measured |
|---|---|---|
| pass | a new player has the book | 1 |
| pass | using the book opens it |  |
| pass | nothing is done yet |  |
| pass | the box can be ticked |  |
| pass | and that completes the first quest | [welcome] |
| pass | the reward can be claimed |  |
| pass | 8 bread, 16 torches and experience | 8 16 10 |
| pass | no reward twice, none for what is not done | [welcome] |
| pass | the key closes the book | null |
| pass | and opens it again |  |
| pass | the inventory key closes it, too | null |
| pass | items are counted | 9 |
| pass | what was carried once stays counted | {iron#1=9, welcome#0=1} |
| pass | everything together completes a quest | [iron, welcome] |
| pass | the items are still there |  |
| pass | next in line | copper |
| pass | a quest can be tracked | titanium |
| pass | and let go |  |
| pass | one button collects everything | [gold, copper, iron, welcome, redstone] |
| pass | rewards arrive | 24 28 7 22 |
| pass | a finished quest is no longer tracked |  |
| pass | death costs nothing | [iron, copper, gold, welcome, titanium, redstone] |
| pass | and brings no second book | 0 |
| pass | saved with the world | QuestLog[done=[iron, copper, gold, welcome, titanium, redstone], claimed=[welcome, redstone, copper, gold, iron], facts=[], best={iron#1=16, iron#0=1, titanium#0=4, copper#0=16, redstone#0=16, welcome#0=1, gold#0=4}, pinned=, book=true] |
| pass | the book is given once | 0 |
| pass | the key works without the book |  |
| pass | with a full bag the reward lies on the ground | 4 |
| pass | 80 quests in 8 chapters | 80 |
| pass | every quest has its texts |  |
| pass | the book explains every item |  |
| pass | a click on the map chooses a quest | cell |
| pass | the map can be dragged | 29.9 10.0 |
| pass | the wheel zooms in where it points | 0.6 -3.2E-4 |
| pass | claim all works for eighty at once | 80 |
| pass | nothing has happened yet |  |
| pass | notices: Run a generator |  |
| pass | a machine without power does not count | [power_on] |
| pass | notices: Light a forge |  |
| pass | notices: Research the MK 2 |  |
| pass | other blueprints stay locked |  |
| pass | notices: Wear a complete MK 1 |  |
| pass | notices: Use the flamethrower |  |
| pass | notices: Open the suit bay |  |
| pass | notices: Open the faceplate or stow the nanites |  |
| pass | notices: Fire a pulsar |  |
| pass | notices: Fire the corebeam |  |
| pass | notices: Lock on to something |  |
| pass | no flight without a flight |  |
| pass | notices: Take off in a suit |  |
| pass | notices: Hover |  |
| pass | notices: Boost in flight |  |
| pass | notices: Step out of a suit |  |
| pass | nothing else is ticked off | [corebeam, wear_mk_1, faceplate, target, special, step_out, hover, research_mk_2, fly, forge_lit, suit_bay, power_on, boost, special_flamethrower, pulsar] |
| pass | notices: Store a suit in a bay |  |
| pass | nobody has called yet |  |
| pass | notices: Have Jim send a suit |  |
| pass | notices: Have Jim take a suit back |  |
| pass | the ship has not flown |  |
| pass | sitting in it is not flying |  |
| pass | notices: Fly the starfighter |  |
| pass | notices: Fire its cannons |  |
| pass | notices: Own an upgraded chestplate |  |
| pass | notices: Reach space |  |
| pass | notices: Set foot on the Moon |  |
| pass | no air up here |  |
| pass | notices: Find a landing site |  |
| pass | notices: Stand in air on the Moon |  |
| pass | nothing else is ticked off | [moon, ship_fly, upgrade, ship_fire, site_landing, breathe, space] |

### A suit that stands by itself

| Result | Check | Measured |
|---|---|---|
| pass | the key opens the suit | STEP_OUT |
| pass | nothing is worn any more, the suit is an entity with six components | StandingSuitEntity['Standing Suit'/3, l='ServerLevel[stand]', x=0.5, y=-60.0, z=0.5] |
| pass | the wearer has their hands free again | null |
| pass | they stand behind it, not in it | 1.5 |
| pass | it does not charge by itself | 20048 |
| pass | it is solid | 1.2 |
| pass | it still stands there after leaving the world | StandingSuitEntity['Standing Suit'/5, l='ServerLevel[stand]', x=0.5, y=-60.0, z=0.5] |
| pass | using it opens it | STEP_IN |
| pass | the whole suit is on | 6 |
| pass | with the charge it had | 20984 |
| pass | not in the air | null |
| pass | with a wall behind it opens to another side | after 0 ticks |
| pass | and the wearer ends up in the open | (22.0, -60.0, 0.5) |
| pass | blows and explosions do nothing to it | false |
| pass | it falls when the ground goes, but not out of the world | -63.0 |
| pass | sneaking and using it packs it up | [1 orbitwright:mk_4_helmet, 1 orbitwright:mk_4_chestplate, 1 orbitwright:mk_4_left_arm, 1 orbitwright:mk_4_right_arm, 1 orbitwright:mk_4_left_leg, 1 orbitwright:mk_4_right_leg] |
| pass | and it is off the list |  |
| pass | a command that removes it leaves its components behind | 6 |
| pass | a helmet alone does not stand | 1 |
| pass | the suit of somebody else stays shut | null |
| pass | holding sneak early on calls it off: the suit stands there again | null StandingSuitEntity['Standing Suit'/36, l='ServerLevel[stand]', x=20.5, y=-60.0, z=6.5] |
| pass | the Mammoth lets its pilot out and stays | HEAVY_STAY |
| pass | out of it | 0 |
| pass | using it lets the pilot in | HEAVY |
| pass | and it is worn again | 6 |
| pass | JIM opens the suit | STEP_OUT |
| pass | it is on his list |  |
| pass | it flies to the empty bay | MK_43 |
| pass | and there it charges | 49 -> 85 |
| pass | a suit that stands far away comes when it is called | PREHENSILE |
| pass | and is put on | 6 |
| pass | sees the other player step out |  |
| pass | the empty suit stands there for everybody |  |
| pass | and its wearer is without armor |  |
| pass | a stranger cannot take it |  |
| pass | sees the owner climb in again |  |
| pass | afterwards the owner wears it and nothing stands there |  |
| pass | steps out on a remote server |  |
| pass | the suit stands in front of its wearer | 1.5 |
| pass | and lets its owner in again |  |
| pass | the whole suit is on again | MK_3 |

### Nanotech

| Result | Check | Measured |
|---|---|---|
| pass | closed all over at the end | 1.0 |
| pass | everything but the housing is gone | 0.1 |
| pass | it opens again | 1.0 |
| pass | it opens in about two seconds | 36 ticks |
| pass | closed all over at the end | 1.0 |
| pass | everything but the housing is gone | 0.1 |
| pass | it opens again | 1.0 |
| pass | it opens in about two seconds | 36 ticks |
| pass | closed all over at the end | 1.0 |
| pass | everything but the housing is gone | 0.1 |
| pass | it opens again | 1.0 |
| pass | it opens in about two seconds | 36 ticks |

### Sounds

| Result | Check | Measured |
|---|---|---|
| pass | every sound exists |  |
| pass | what is heard again and again has several recordings | {1=[alarm, ui_click, orbital_entry, forge_triumph, thruster_air, flame_loop, jim_chime, lock_on, reactor_hum, ship_warp, cosmos_drone, ship_engine, pod_impact, orbital_track, orbital_request, thruster_loop, trans_lunar, corebeam_loop, suit_boot_old, retro_burn, laser_loop, hud_boot, pod_launch, recall, gantry_complete], 3=[forge_ring, case_latch, ring_spin, suit_boot, ship_boost, rig_wrench, pulsar_charge, ship_hatch, slam, ship_ignite, corebeam_charge, ship_land, sonic_boom, rig_drill, quest_claim, power_down, missile_launch, shield, case_set, pod_open, floor_open, power_up, rig_steam, gantry_stage, frame_dock, nano_retract, forge_quench, nano_flow, rig_ratchet, quest_done, jim_talk], 5=[rig_unfold, heavy_step, plate_shut, forge_dull, bolt_gun, equip, moon_step, arm_swing, forge_strike, rig_clamp, nano_spray, rig_hydraulic, rig_hammer, thruster_start, rig_whir, nano_form, ship_cannon, thruster_stop, forge_bellows, forge_load, faceplate, rig_latch, gantry_servo, arm_reach, pulsar_impact, pulsar_fire, gantry_weld]} |
| pass | the same recording is never chosen twice running |  |
| pass | what repeats moves into the background and comes back after a rest | 1.0 0.3 1.0 gun 0.7 |
| pass | firing again and again | 13 shots, repeats [] |
| pass | on a steady course the engines settle, in a turn they are back | 0.4 -> 0.1 -> 0.4 |
| pass | air rushes by as well |  |
| pass | no recording was heard twice running in all that time | [] of 37 |

### MK 1: forged by hand

| Result | Check | Measured |
|---|---|---|
| pass | the hammer turns any anvil into a forge | Block{orbitwright:forge_anvil}[facing=north] |
| pass | without scrap nothing starts |  |
| pass | the scrap goes onto the anvil | 3 scraps left over |
| pass | cold iron does not give way | 0.0 |
| pass | the hammer never breaks the anvil |  |
| pass | the bellows make it glow | 0.9 |
| pass | a blow right on the spot counts in full | 0.1 |
| pass | a blow beside it counts less | 0.0 |
| pass | the hammer wears off a little | 2 |
| pass | the metal cools down | 0.9 → 0.7 |
| pass | half a helmet survives leaving the world | 0.1 |
| pass | and is shown again |  |
| pass | the helmet is finished |  |
| pass | one of six |  |
| pass | the chest is next | CHEST |
| pass | sneaking picks another component | LEFT_ARM |
| pass | metal that was not worked yet comes back | 11 of 11 |
| pass | a broken forge drops itself and the scrap | 17 of 17 |
| pass | the hammer turns any anvil into a forge | Block{orbitwright:forge_anvil}[facing=north] |
| pass | helmet is loaded |  |
| pass | helmet is made with a dozen or so blows | 9 |
| pass | chestplate is loaded |  |
| pass | chestplate is made with a dozen or so blows | 16 |
| pass | left_arm is loaded |  |
| pass | left_arm is made with a dozen or so blows | 10 |
| pass | right_arm is loaded |  |
| pass | right_arm is made with a dozen or so blows | 10 |
| pass | left_leg is loaded |  |
| pass | left_leg is made with a dozen or so blows | 10 |
| pass | right_leg is loaded |  |
| pass | right_leg is made with a dozen or so blows | 9 |
| pass | the achievement is earned |  |
| pass | the next suit starts from the beginning |  |
| pass | the gantry does not make an MK 1 | NONE |
| pass | six forged parts can be mounted there | COMPLETE |
| pass | and the arms put them on | 6 |

### The gantry at work

| Result | Check | Measured |
|---|---|---|
| pass | MK_1 900: every plate is brought, every arm reaches its place | misses by 0.1 px, fastest 8.7 px a tick, 0 plates without an arm |
| pass | MK_1 900: no arm jumps | 8.7 |
| pass | MK_1 1500: every plate is brought, every arm reaches its place | misses by 0.5 px, fastest 10.1 px a tick, 0 plates without an arm |
| pass | MK_1 1500: no arm jumps | 10.0 |
| pass | MK_1 2600: every plate is brought, every arm reaches its place | misses by 0.1 px, fastest 7.3 px a tick, 0 plates without an arm |
| pass | MK_1 2600: no arm jumps | 7.3 |
| pass | MK_2 900: every plate is brought, every arm reaches its place | misses by 0.0 px, fastest 8.8 px a tick, 0 plates without an arm |
| pass | MK_2 900: no arm jumps | 8.8 |
| pass | MK_2 1500: every plate is brought, every arm reaches its place | misses by 0.3 px, fastest 10.1 px a tick, 0 plates without an arm |
| pass | MK_2 1500: no arm jumps | 10.0 |
| pass | MK_2 2600: every plate is brought, every arm reaches its place | misses by 0.3 px, fastest 9.0 px a tick, 0 plates without an arm |
| pass | MK_2 2600: no arm jumps | 9.0 |
| pass | MK_3 900: every plate is brought, every arm reaches its place | misses by 0.0 px, fastest 8.8 px a tick, 0 plates without an arm |
| pass | MK_3 900: no arm jumps | 8.8 |
| pass | MK_3 1500: every plate is brought, every arm reaches its place | misses by 0.3 px, fastest 10.1 px a tick, 0 plates without an arm |
| pass | MK_3 1500: no arm jumps | 10.0 |
| pass | MK_3 2600: every plate is brought, every arm reaches its place | misses by 0.3 px, fastest 9.0 px a tick, 0 plates without an arm |
| pass | MK_3 2600: no arm jumps | 9.0 |
| pass | MK_4 900: every plate is brought, every arm reaches its place | misses by 0.0 px, fastest 8.8 px a tick, 0 plates without an arm |
| pass | MK_4 900: no arm jumps | 8.8 |
| pass | MK_4 1500: every plate is brought, every arm reaches its place | misses by 0.3 px, fastest 8.6 px a tick, 0 plates without an arm |
| pass | MK_4 1500: no arm jumps | 8.6 |
| pass | MK_4 2600: every plate is brought, every arm reaches its place | misses by 0.3 px, fastest 8.1 px a tick, 0 plates without an arm |
| pass | MK_4 2600: no arm jumps | 8.1 |
| pass | MK_5 900: every plate is brought, every arm reaches its place | misses by 0.0 px, fastest 7.5 px a tick, 0 plates without an arm |
| pass | MK_5 900: no arm jumps | 7.4 |
| pass | MK_5 1500: every plate is brought, every arm reaches its place | misses by 0.2 px, fastest 9.2 px a tick, 0 plates without an arm |
| pass | MK_5 1500: no arm jumps | 9.1 |
| pass | MK_5 2600: every plate is brought, every arm reaches its place | misses by 0.2 px, fastest 9.7 px a tick, 0 plates without an arm |
| pass | MK_5 2600: no arm jumps | 9.7 |
| pass | MK_42 900: every plate is brought, every arm reaches its place | misses by 0.0 px, fastest 8.9 px a tick, 0 plates without an arm |
| pass | MK_42 900: no arm jumps | 8.8 |
| pass | MK_42 1500: every plate is brought, every arm reaches its place | misses by 0.4 px, fastest 10.6 px a tick, 0 plates without an arm |
| pass | MK_42 1500: no arm jumps | 10.5 |
| pass | MK_42 2600: every plate is brought, every arm reaches its place | misses by 0.2 px, fastest 9.5 px a tick, 0 plates without an arm |
| pass | MK_42 2600: no arm jumps | 9.5 |
| pass | MK_43 900: every plate is brought, every arm reaches its place | misses by 0.2 px, fastest 9.5 px a tick, 0 plates without an arm |
| pass | MK_43 900: no arm jumps | 9.5 |
| pass | MK_43 1500: every plate is brought, every arm reaches its place | misses by 0.3 px, fastest 10.6 px a tick, 0 plates without an arm |
| pass | MK_43 1500: no arm jumps | 10.5 |
| pass | MK_43 2600: every plate is brought, every arm reaches its place | misses by 0.3 px, fastest 9.0 px a tick, 0 plates without an arm |
| pass | MK_43 2600: no arm jumps | 9.0 |
| pass | MK_44 900: every plate is brought, every arm reaches its place | misses by 2.1 px, fastest 8.4 px a tick, 0 plates without an arm |
| pass | MK_44 900: no arm jumps | 8.3 |
| pass | MK_44 1500: every plate is brought, every arm reaches its place | misses by 1.5 px, fastest 10.3 px a tick, 0 plates without an arm |
| pass | MK_44 1500: no arm jumps | 10.2 |
| pass | MK_44 2600: every plate is brought, every arm reaches its place | misses by 1.4 px, fastest 8.0 px a tick, 0 plates without an arm |
| pass | MK_44 2600: no arm jumps | 8.0 |
| pass | MK_50 900: every plate is brought, every arm reaches its place | misses by 0.0 px, fastest 6.9 px a tick, 0 plates without an arm |
| pass | MK_50 900: no arm jumps | 6.8 |
| pass | MK_50 1500: every plate is brought, every arm reaches its place | misses by 0.0 px, fastest 4.1 px a tick, 0 plates without an arm |
| pass | MK_50 1500: no arm jumps | 4.0 |
| pass | MK_50 2600: every plate is brought, every arm reaches its place | misses by 0.0 px, fastest 3.0 px a tick, 0 plates without an arm |
| pass | MK_50 2600: no arm jumps | 2.9 |
| pass | MK_85 900: every plate is brought, every arm reaches its place | misses by 0.0 px, fastest 6.9 px a tick, 0 plates without an arm |
| pass | MK_85 900: no arm jumps | 6.8 |
| pass | MK_85 1500: every plate is brought, every arm reaches its place | misses by 0.0 px, fastest 4.0 px a tick, 0 plates without an arm |
| pass | MK_85 1500: no arm jumps | 4.0 |
| pass | MK_85 2600: every plate is brought, every arm reaches its place | misses by 0.0 px, fastest 3.0 px a tick, 0 plates without an arm |
| pass | MK_85 2600: no arm jumps | 2.9 |
| pass | pause holds everything | 0.4 |
| pass | the job ends | COMPLETE |
| pass | pause holds everything | 0.4 |
| pass | the job ends | COMPLETE |
| pass | pause holds everything | 0.4 |
| pass | the job ends | COMPLETE |

### No armor through the arms while suiting up

| Result | Check | Measured |
|---|---|---|
| pass | gantry mk_1, wide arms: no plate cuts through a limb |  |
| pass | gantry mk_1, slim arms: no plate cuts through a limb |  |
| pass | gantry mk_1, wide arms, own eyes: no plate cuts through a limb |  |
| pass | gantry mk_2, wide arms: no plate cuts through a limb |  |
| pass | gantry mk_2, slim arms: no plate cuts through a limb |  |
| pass | gantry mk_2, wide arms, own eyes: no plate cuts through a limb |  |
| pass | gantry mk_3, wide arms: no plate cuts through a limb |  |
| pass | gantry mk_3, slim arms: no plate cuts through a limb |  |
| pass | gantry mk_3, wide arms, own eyes: no plate cuts through a limb |  |
| pass | gantry mk_4, wide arms: no plate cuts through a limb |  |
| pass | gantry mk_4, slim arms: no plate cuts through a limb |  |
| pass | gantry mk_4, wide arms, own eyes: no plate cuts through a limb |  |
| pass | gantry mk_42, wide arms: no plate cuts through a limb |  |
| pass | gantry mk_42, slim arms: no plate cuts through a limb |  |
| pass | gantry mk_42, wide arms, own eyes: no plate cuts through a limb |  |
| pass | gantry mk_43, wide arms: no plate cuts through a limb |  |
| pass | gantry mk_43, slim arms: no plate cuts through a limb |  |
| pass | gantry mk_43, wide arms, own eyes: no plate cuts through a limb |  |
| pass | case mk_5, wide arms: no plate cuts through a limb |  |
| pass | case mk_5, slim arms: no plate cuts through a limb |  |
| pass | case mk_5, wide arms, own eyes: no plate cuts through a limb |  |
| pass | canopy mk_3, wide arms: no plate cuts through a limb |  |
| pass | canopy mk_3, slim arms: no plate cuts through a limb |  |
| pass | canopy mk_42, wide arms: no plate cuts through a limb |  |
| pass | canopy mk_42, slim arms: no plate cuts through a limb |  |
| pass | prehensile mk_3, wide arms: no plate cuts through a limb |  |
| pass | prehensile mk_3, slim arms: no plate cuts through a limb |  |
| pass | prehensile mk_3, wide arms, own eyes: no plate cuts through a limb |  |
| pass | prehensile mk_42, wide arms: no plate cuts through a limb |  |
| pass | prehensile mk_42, slim arms: no plate cuts through a limb |  |
| pass | prehensile mk_42, wide arms, own eyes: no plate cuts through a limb |  |
| pass | step_in mk_3, wide arms: no plate cuts through a limb |  |
| pass | step_in mk_3, slim arms: no plate cuts through a limb |  |
| pass | step_in mk_42, wide arms: no plate cuts through a limb |  |
| pass | step_in mk_42, slim arms: no plate cuts through a limb |  |
| pass | step_out mk_3, wide arms: no plate cuts through a limb |  |
| pass | step_out mk_3, slim arms: no plate cuts through a limb |  |
| pass | step_out mk_42, wide arms: no plate cuts through a limb |  |
| pass | step_out mk_42, slim arms: no plate cuts through a limb |  |

### The Earth seen from the Moon stands still

| Result | Check | Measured |
|---|---|---|
| pass | the Earth stands still for somebody who stands still | 0.0 |
| pass | it stays in its place while the eyes move a little | 0.0 |
| pass | it stays in its place while looking around | 0.0 |
| pass | it stays in its place while walking | 0.0 |

### Starfighter

| Result | Check | Measured |
|---|---|---|
| pass | the ship stands on the ground | 1 |
| pass | the item is used up |  |
| pass | the canopy opens for whoever comes near |  |
| pass | one click and the pilot sits in it |  |
| pass | the first one aboard flies it |  |
| pass | rises on its thrusters | 32.6 |
| pass | hovers when nothing is pressed | 0.2 |
| pass | the gear is folded in the air | 0.0 |
| pass | sneaking in the air does not throw the pilot out |  |
| pass | comes down on its gear | 0.5 -60.0 6.5 |
| pass | landing with the key held keeps the pilot in |  |
| pass | the next press climbs out | -3.8 -60.0 8.8 |
| pass | nobody was hurt |  |
| pass | five hits pack it up | 0 |
| pass | and give the item back |  |
| pass | leans into a curve | 28.1 |
| pass | the nose follows the view | 74.9 |
| pass | the pilot keeps the ship over new land | 0 ticks without it, 0 of 100 waiting for land |
| pass | cruises and boosts | 32 and 64 m/s |
| pass | stops by itself | 0.0 |
| pass | a leap by the server reaches the pilot | -738.5 300.1 323.5 |
| pass | brakes before a wall | 7.6 |
| pass | the crew is unharmed |  |
| pass | server and pilot agree | -738.5 300.2 375.4 / -738.5 300.2 375.4 |
| pass | wings up on the ground | 1.0 |
| pass | the trigger digs no holes |  |
| pass | wings spread in the air | 0.0 |
| pass | bolts fly | 6 at once |
| pass | and hit what the pilot looks at | 46.0 -> 0.0 |
| pass | nothing else is hurt |  |
| pass | letting go stops the guns | 0 in the air |
| pass | nor the ship or its pilot |  |
| pass | wings sweep back at full thrust | 1.0 |
| pass | the bolts leave a ship at full speed behind | 62 blocks ahead at 64 m/s |
| pass | full thrust towards the Moon leaves orbit |  |
| pass | the ship comes along |  |
| pass | the course computer holds the way without a hand on the view | -0.0 |
| pass | arrives above the Moon in the ship | -109.0 641.2 596.2 |
| pass | lands on the Moon | 85.1 74.0 281.9 |
| pass | ground to ground | 44 s: orbit after 13 s, between the worlds 17 s, top speed 200 m/s |
| pass | air and health untouched without a suit | 20.0, 300 |
| pass | advancement granted |  |
| pass | aboard above the Moon |  |
| pass | climbing leads home |  |
| pass | the computer flies the ship home | 21 s |
| pass | in orbit in the ship |  |
| pass | back on Earth, unharmed | 208.6 62.8 -23.1 |
| pass | needs room | 0 |
| pass | set down | 1 |
| pass | the Mammoth does not fit in |  |
| pass | the MK 3 does |  |
| pass | weapons stay silent aboard | 100000 |
| pass | a game saved in flight goes on in flight | -1.6 -0.3 6.5 / 0.5 -1.5 6.5 |
| pass | one ship, not two | 1 |
| pass | the flight key bails out |  |
| pass | a flying suit takes over | 0.5 -3.1 6.5 |
| pass | the empty ship lands by itself |  |
| pass | floats on water | -57.1 |
| pass | nobody drowns in the cockpit | 300 |
| pass | never out of the ship | 0 |
| pass | flies on where the land is still being made | 9 of 700 ticks slow, 0 over land not there yet, 2313 blocks at up to 64 m/s |
| pass | the server kept up | 0.0 |
| pass | comes down onto the new land | -2280.3 62.8 611.2 |
| pass | the crew is unharmed |  |
| pass | the crew stays aboard when the server stands still for 1 s | 0 ticks outside, 256 blocks further |
| pass | the crew stays aboard when the server stands still for 3 s | 0 ticks outside, 384 blocks further |
| pass | the crew stays aboard when the server stands still for 6 s | 0 ticks outside, 576 blocks further |
| pass | the server kept up | 0.5 |
| pass | the crew is unharmed |  |
| pass | never out of the ship | 0 |
| pass | flies on where the land is still being made | 0 of 700 ticks slow, 0 over land not there yet, 2346 blocks at up to 64 m/s |
| pass | pictures per second | 196 in the middle, 150 at worst, 1819 of 2147 MB |
| pass | the server kept up | 0.0 |
| pass | comes down onto the new land | -2315.4 62.8 620.6 |
| pass | the crew is unharmed |  |

### Armor Bay and Jim

| Result | Check | Measured |
|---|---|---|
| pass | a bay is placed three blocks tall | Block{orbitwright:armor_bay}[facing=south,part=0] |
| pass | it belongs to whoever built it | TestPilot |
| pass | using it with a suit on puts the suit away | MK_3 |
| pass | the parts fly off the body | RETURN |
| pass | it charges and repairs | 57% 100% |
| pass | sneaking opens the inside view |  |
| pass | using it without a suit puts the suit on | PREHENSILE |
| pass | complete after that | 6 |
| pass | the list of bays knows it is empty |  |
| pass | breaking one part takes it down and drops one bay and its contents | [1 orbitwright:armor_bay, 1 orbitwright:mk_2_helmet] |
| pass | and is taken off the list |  |
| pass | the suit is on its way | CANOPY |
| pass | the way that was drawn | CANOPY |
| pass | JIM answers | The MK 3 is coming down in front of you. Step in when it opens. |
| pass | the bay is open and empty |  |
| pass | nothing is worn at once | 0 |
| pass | the sequence ends | 999.0 |
| pass | complete suit | 6 |
| pass | the suit is on its way | PREHENSILE |
| pass | the way that was drawn | PREHENSILE |
| pass | JIM answers | Sending the MK 42 in parts. Hold out your arms. |
| pass | the bay is open and empty |  |
| pass | nothing is worn at once | 0 |
| pass | the sequence ends | 999.0 |
| pass | complete suit | 6 |
| pass | on its way 0 | CANOPY |
| pass | complete 0 | 6 |
| pass | sent back 0 | RETURN |
| pass | it is home 0 | 63 |
| pass | on its way 1 | PREHENSILE |
| pass | complete 1 | 6 |
| pass | sent back 1 | RETURN |
| pass | it is home 1 | 63 |
| pass | this computer has a voice for JIM | true |
| pass | JIM understands what is said |  |
| pass | without an earpiece nobody listens |  |
| pass | "jim call mk 3" | You have no Armor Bay yet. Build one and store a suit in it. |
| pass | "jim call mk 3" | All your bays are empty. |
| pass | "jim call mk 85" | The MK 85 is not in any of your bays. |
| pass | "jim call mk 9" | There is no MK 9 in the files. |
| pass | "jim call mk 44" | The MK 44 has not been researched yet. |
| pass | "jim status" | 1 of 2 bays holds a suit: |
| pass | using the earpiece shows the stored suits |  |
| pass | its button calls a suit | PREHENSILE |
| pass | a suit that is called off goes back to its bay | Understood. The MK 2 is going back. |
| pass | it is a coin toss which way it comes | 26 canopy, 34 in parts |
| pass | under a roof it comes in parts | No room to land here. I am sending the MK 3 in parts. Hold out your arms. |
| pass | skipping puts it on at once | 6 |
| pass | "jim call mk 42" | You are already wearing the MK 3. Tell me to send it back first. |
| pass | it goes back | RETURN |
| pass | and is stored whole |  |
| pass | a suit comes from another world | No room to land here. I am sending the MK 85 in parts. Hold out your arms. |
| pass | and is complete | 6 |
| pass | and goes back there |  |
| pass | whoever falls is caught in mid-air | 6 worn at 131.8 |
| pass | and lives | 20.0 at 129.0 |
| pass | it goes back | RETURN |

### Distant land and curvature

| Result | Check | Measured |
|---|---|---|
| pass | the land arrives | 100 % after 4.7 s |
| pass | the programs of the mod work here | 2 |
| pass | no curvature below 500 | 0.0 |
| pass | above, the ground bends | 4.3E-5 |
| pass | the land arrives | 100 % after 2.3 s |
| pass | the programs of the mod work here | 0 |
| pass | no curvature below 500 | 0.0 |
| pass | above, the ground bends | 4.3E-5 |
| pass | on the Moon |  |
| pass | the land of the Moon arrives | 98 % after 9.4 s |
| pass | the programs of the mod work here |  |
| pass | level 0 is quick | 22 ms per tile |
| pass | level 1 is quick | 41 ms per tile |
| pass | level 2 is quick | 28 ms per tile |
| pass | level 3 is quick | 33 ms per tile |
| pass | level 4 is quick | 32 ms per tile |
| pass | level 5 is quick | 30 ms per tile |
| pass | the ground is where the generator puts it | 126 of 144 within 3 blocks, mean error 2.4 |

### Light, shadows and clouds

| Result | Check | Measured |
|---|---|---|
| pass | the light of the mod is on |  |
| pass | there is a shadow map |  |
| pass | the light of the mod is on |  |
| pass | the light of the mod is on |  |
| pass | the light of the mod is on |  |
| pass | level 0 |  |
| pass | level 1 |  |
| pass | level 2 |  |
| pass | level 3 |  |
| pass | the light of the mod is on |  |
| pass | settings still say what they said |  |
| pass | no picture went wrong |  |
| pass | no picture went wrong |  |
| pass | the light of the mod is on |  |
| pass | fast enough at level 0, 12 chunks | 590 fps |
| pass | fast enough at level 1, 12 chunks | 393 fps |
| pass | fast enough at level 2, 12 chunks | 309 fps |
| pass | fast enough at level 3, 12 chunks | 235 fps |
| pass | fast enough at level 0, 24 chunks | 741 fps |
| pass | fast enough at level 1, 24 chunks | 372 fps |
| pass | fast enough at level 2, 24 chunks | 294 fps |
| pass | fast enough at level 3, 24 chunks | 223 fps |

### Fit of the suits and suit-up

| Result | Check | Measured |
|---|---|---|
| pass | MK 1 stands at ease | swing 0.0, using false, attack key false |
| pass | MK 2 stands at ease | swing 0.0, using false, attack key false |
| pass | MK 3 stands at ease | swing 0.0, using false, attack key false |
| pass | MK 4 stands at ease | swing 0.0, using false, attack key false |
| pass | MK 5 stands at ease | swing 0.0, using false, attack key false |
| pass | MK 42 stands at ease | swing 0.0, using false, attack key false |
| pass | MK 43 stands at ease | swing 0.0, using false, attack key false |
| pass | MK 44 stands at ease | swing 0.0, using false, attack key false |
| pass | MK 50 stands at ease | swing 0.0, using false, attack key false |
| pass | MK 85 stands at ease | swing 0.0, using false, attack key false |
| pass | mk_1: skin is gone once the under-layer has closed | bare 98839, closed after sample 1, skin pixels 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0  |
| pass | mk_1: no skin or armour pokes through in any pose | most skin pixels 0, wide arms |
| pass | mk_1: own arm is fully armoured |  |
| pass | mk_2: skin is gone once the under-layer has closed | bare 90751, closed after sample 1, skin pixels 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0  |
| pass | mk_2: no skin or armour pokes through in any pose | most skin pixels 0, slim arms |
| pass | mk_2: own arm is fully armoured |  |
| pass | mk_3: skin is gone once the under-layer has closed | bare 100589, closed after sample 1, skin pixels 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0  |
| pass | mk_3: no skin or armour pokes through in any pose | most skin pixels 0, wide arms |
| pass | mk_3: own arm is fully armoured |  |
| pass | mk_4: skin is gone once the under-layer has closed | bare 93534, closed after sample 1, skin pixels 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0  |
| pass | mk_4: no skin or armour pokes through in any pose | most skin pixels 0, slim arms |
| pass | mk_4: own arm is fully armoured |  |
| pass | mk_5: skin is gone once the under-layer has closed | bare 101954, closed after sample 1, skin pixels 27121 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0  |
| pass | mk_5: no skin or armour pokes through in any pose | most skin pixels 0, wide arms |
| pass | mk_5: own arm is fully armoured |  |
| pass | mk_42: skin is gone once the under-layer has closed | bare 91715, closed after sample 1, skin pixels 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0  |
| pass | mk_42: no skin or armour pokes through in any pose | most skin pixels 0, slim arms |
| pass | mk_42: own arm is fully armoured |  |
| pass | mk_43: skin is gone once the under-layer has closed | bare 101596, closed after sample 1, skin pixels 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0  |
| pass | mk_43: no skin or armour pokes through in any pose | most skin pixels 0, wide arms |
| pass | mk_43: own arm is fully armoured |  |
| pass | mk_44: skin is gone once the under-layer has closed | bare 91609, closed after sample 0, skin pixels 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0  |
| pass | mk_44: no skin or armour pokes through in any pose | most skin pixels 0, slim arms |
| pass | mk_44: own arm is fully armoured |  |
| pass | mk_50: skin is gone once the under-layer has closed | bare 101246, closed after sample 5, skin pixels 63892 58868 15931 8070 0 0 0 0 0 0 0 0 0 0 0 0  |
| pass | mk_50: no skin or armour pokes through in any pose | most skin pixels 0, wide arms |
| pass | mk_50: own arm is fully armoured |  |
| pass | mk_85: skin is gone once the under-layer has closed | bare 93208, closed after sample 5, skin pixels 60928 59045 33871 26586 0 0 0 0 0 0 0 0 0 0 0 0  |
| pass | mk_85: no skin or armour pokes through in any pose | most skin pixels 0, slim arms |
| pass | mk_85: own arm is fully armoured |  |

### Space

| Result | Check | Measured |
|---|---|---|
| pass | the server charts the world quickly | 3153 ms |
| pass | the server charts the world quickly | 4163 ms |
| pass | in flight | 142.3 |
| pass | an MK 3 reaches space on its own | 24 s, 99809 → 73133 SE |
| pass | keeps drifting without thrust | 32.4 → 22.3 |
| pass | hover holds position | 0.0 |
| pass | air stays in the sealed suit |  |
| pass | advancement granted |  |
| pass | takes off again from free fall in space | 1067.5 |
| pass | back on the ground unharmed | 69.0, 20.0 |
| pass | almost weightless in space | 0.0 of 0.0 |
| pass | without a suit the air runs out | -16 |
| pass | sinks slowly | 4.9 m/s |
| pass | and then the vacuum hurts | 12.8 |
| pass | a sealed suit protects | 20.0 |
| pass | an open faceplate or stored suit does not | -16 |
| pass | the MK 1 is not space-worthy | 16 |
| pass | still in space after reloading the world | 1194.5 |
| pass | the Nether has no space above it | 0.0 |
| pass | normal weight below | 0.0 |
| pass | normal weight after a respawn | 0.0 |
| pass | 60 blocks to the side move the land below by a tenth of a degree | 0.0 |
| pass | 100 blocks up leave its size almost alone | 131.0 → 130.4 |
| pass | dark in the shadow of the Earth | 0.2 |

### The way to the Moon and back

| Result | Check | Measured |
|---|---|---|
| pass | the world is not called experimental | Stable |
| pass | in deep space |  |
| pass | in flight in orbit | 1205.2 |
| pass | the burn starts the journey |  |
| pass | keeps its speed through the change of worlds | 74 m/s, 20 s to here, 199986 → 199986 SE |
| pass | in flight | 1133.8 |
| pass | arrives at the Moon | (-110.3, 633.4, 598.0) |
| pass | no loading screen | null |
| pass | still flying | (-105.7, 618.4, 583.7) |
| pass | hover holds above the Moon | 0.0 |
| pass | landed unharmed with air | 20.0, 300 |
| pass | advancement granted |  |
| pass | in flight | 503.1 |
| pass | climbing away from the Moon starts the way home | 0.9 |
| pass | flies on after the change of worlds | 92.7 |
| pass | in flight in orbit | 1248.4 |
| pass | leaves from a place of the pilot's own |  |
| pass | back in orbit |  |
| pass | above the place of departure | (693.5, 1396.3, -406.6) |
| pass | still flying |  |
| pass | weight is normal again below | 0.0 |

### On the Moon

| Result | Check | Measured |
|---|---|---|
| pass | the view of the land costs little | 183 frames per second |
| pass | lunar_landing_site stands where the scanner says | class_2338{x=94, y=73, z=20} |
| pass | lunar_research_station stands where the scanner says | class_2338{x=234, y=97, z=-364} |
| pass | lunar_foundry stands where the scanner says | class_2338{x=104, y=74, z=216} |
| pass | helium-3 grows in the cave below the pit | 31 crystals |
| pass | a sixth of the weight | 0.0 |
| pass | jumps high and long | 3.5 blocks, 2.3 s |
| pass | no air without a suit | 0 |
| pass | 14 blocks of fall do no harm | 18.0 → 19.0 |
| pass | a life support unit gives air to breathe | 300 |
| pass | a bed with air around it becomes the place to come back to | class_2338{x=97, y=74, z=36} |
| pass | back on the Moon after dying there | (96.5, 74.0, 34.5) |
| pass | still a sixth of the weight | 0.1 |
| pass | still on the Moon after reloading | (97.0, 74.0, 34.0) |
| pass | the unit still works | 300 |
| pass | /locate finds a lunar_landing_site | class_2338{x=96, y=0, z=32}, scanner class_2338{x=94, y=73, z=20} |
| pass | /locate finds a lunar_research_station | class_2338{x=-160, y=0, z=448}, scanner class_2338{x=234, y=97, z=-364} |
| pass | /locate finds a lunar_foundry | class_2338{x=96, y=0, z=208}, scanner class_2338{x=104, y=74, z=216} |
| pass | the facility has supplies and air | 8 containers, 2 with loot, 1 units |
| pass | ores in the ground | 1576 titanium, 4459 ice, 138 diamond in 25 chunks |
| pass | a sealed suit has air | 48 → 296 |
| pass | a respawn without a bed leads home with normal weight |  |
| pass | coasts on without thrust and sinks slowly | 17.1 → 10.9 m/s, sinking 2.3 |
| pass | hover stops | 0.0 |
| pass | the Mammoth is heavier here too | 0.0 and 0.0 |

### Suit-up at the gantry, MK 1 to MK 4

| Result | Check | Measured |
|---|---|---|
| pass | gantry is ready | COMPLETE |
| pass | the sequence starts |  |
| pass | nothing is worn at once | 0 |
| pass | components go on one by one |  |
| pass | the sequence ends | 999 |
| pass | complete suit | 6 |
| pass | gantry is free again | IDLE |
| pass | the view points out of the gantry | -4.2E-18 |
| pass | the pilot can move again |  |
| pass | gantry is ready | COMPLETE |
| pass | the sequence starts |  |
| pass | nothing is worn at once | 0 |
| pass | components go on one by one |  |
| pass | the sequence ends | 999 |
| pass | complete suit | 6 |
| pass | gantry is free again | IDLE |
| pass | the view points out of the gantry | 0.0 |
| pass | the pilot can move again |  |
| pass | gantry is ready | COMPLETE |
| pass | the sequence starts |  |
| pass | nothing is worn at once | 0 |
| pass | components go on one by one |  |
| pass | the sequence ends | 999 |
| pass | complete suit | 6 |
| pass | gantry is free again | IDLE |
| pass | the view points out of the gantry | -1.0E-14 |
| pass | the pilot can move again |  |
| pass | gantry is ready | COMPLETE |
| pass | the sequence starts |  |
| pass | nothing is worn at once | 0 |
| pass | components go on one by one |  |
| pass | the sequence ends | 999 |
| pass | complete suit | 6 |
| pass | gantry is free again | IDLE |
| pass | the view points out of the gantry | 0.0 |
| pass | the pilot can move again |  |
| pass | gantry is ready | COMPLETE |
| pass | the sequence starts |  |
| pass | nothing is worn at once | 0 |
| pass | components go on one by one |  |
| pass | the sequence ends | 999 |
| pass | complete suit | 6 |
| pass | gantry is free again | IDLE |
| pass | the view points out of the gantry | -4.0E-13 |
| pass | the pilot can move again |  |
| pass | gantry is ready | COMPLETE |
| pass | the sequence starts |  |
| pass | nothing is worn at once | 0 |
| pass | components go on one by one |  |
| pass | the sequence ends | 999 |
| pass | complete suit | 6 |
| pass | gantry is free again | IDLE |
| pass | the view points out of the gantry | 0.0 |
| pass | the pilot can move again |  |
| pass | gantry is ready | COMPLETE |
| pass | the sequence starts |  |
| pass | nothing is worn at once | 0 |
| pass | components go on one by one |  |
| pass | the sequence ends | 999 |
| pass | complete suit | 6 |
| pass | gantry is free again | IDLE |
| pass | the view points out of the gantry | -2.9E-10 |
| pass | the pilot can move again |  |
| pass | gantry is ready | COMPLETE |
| pass | the sequence starts |  |
| pass | nothing is worn at once | 0 |
| pass | components go on one by one |  |
| pass | the sequence ends | 999 |
| pass | complete suit | 6 |
| pass | gantry is free again | IDLE |
| pass | the view points out of the gantry | 0.0 |
| pass | the pilot can move again |  |

### MK 5 suitcase

| Result | Check | Measured |
|---|---|---|
| pass | the case can be put on the ground |  |
| pass | using it starts the sequence |  |
| pass | the case is gone from the ground |  |
| pass | sequence ends with a complete MK 5 | 6 |
| pass | folding starts |  |
| pass | folding gives exactly one packed case back | 1 cases, 0 worn |
| pass | it also opens straight out of the hand |  |
| pass | complete again | 6 worn, 0 cases |
| pass | the case can be put on the ground |  |
| pass | using it starts the sequence |  |
| pass | the case is gone from the ground |  |
| pass | sequence ends with a complete MK 5 | 6 |
| pass | folding starts |  |
| pass | folding gives exactly one packed case back | 1 cases, 0 worn |
| pass | it also opens straight out of the hand |  |
| pass | complete again | 6 worn, 0 cases |
| pass | sneak and use picks it up packed | 1 |
| pass | breaking it drops the packed case | 1 |
| pass | a standing case survives leaving the world |  |
| pass | stopping before the grab leaves the case where it is | 0 |
| pass | components in the air are not worn yet | 0 |
| pass | leaving in the middle loses nothing | 6 |
| pass | an attack puts the whole suit on at once | 6 |
| pass | holding jump skips to the finished suit | 6 |
| pass | dying in the middle drops the components | 6 |

### Mammoth from orbit

| Result | Check | Measured |
|---|---|---|
| pass | the uplink opens its interface |  |
| pass | without the blueprint there is no delivery | LOCKED |
| pass | the first use registers a Mammoth in orbit | READY |
| pass | a pod is on its way | APPROACH |
| pass | it comes down where the map was clicked | class_2338{x=9, y=-60, z=12} |
| pass | nothing is worn while it falls | 0 |
| pass | the height falls steadily | 0.0 |
| pass | it lands | OPENING |
| pass | it waits open | READY |
| pass | no block has changed at the landing site | class_2338{x=9, y=-60, z=12} |
| pass | under a roof the site is on the roof, never inside | class_2338{x=0, y=-39, z=0} |
| pass | no site on water | NO_SITE |
| pass | it keeps clear of houses | class_2338{x=2, y=-60, z=-3} |
| pass | one at a time | INBOUND |
| pass | no delivery to the Nether | INBOUND |
| pass | a pod is on its way | APPROACH |
| pass | nothing is worn while it falls | 0 |
| pass | the height falls steadily | 0.0 |
| pass | it lands | OPENING |
| pass | it waits open | READY |
| pass | no block has changed at the landing site | class_2338{x=230, y=64, z=-177} |
| pass | a pod is on its way | APPROACH |
| pass | nothing is worn while it falls | 0 |
| pass | it waits open | READY |
| pass | walking into it starts the boarding |  |
| pass | a complete Mammoth is worn at the end | 6 |
| pass | the view points out of the capsule | -179.7 |
| pass | the empty shell leaves | DEPARTING |
| pass | it flies | -53.9 |
| pass | a delivery goes on after leaving the world | APPROACH |
| pass | and still lands | READY |
| pass | a pod that is removed returns its suit to orbit |  |
| pass | leaving while boarding still ends in the suit | 6 |
| pass | it can be sent back | 0 |
| pass | it is charged up there |  |

### Gantry

| Result | Check | Measured |
|---|---|---|
| pass | gantry places all parts from one item | 48 of 48 |
| pass | gantry item consumed in survival |  |
| pass | generator screen opens |  |
| pass | flux core generates | 300 SE/t |
| pass | power flows generator → cable → gantry | gantry 39600 |
| pass | gantry screen opens on click |  |
| pass | suit row selects on the server | MK_3 |
| pass | locked suit does not start | IDLE |
| pass | no materials does not start | NONE |
| pass | start button begins assembly | RUNNING NONE |
| pass | materials are consumed |  |
| pass | pause freezes progress | 0.0 |
| pass | resume continues | RUNNING |
| pass | progress 0 | HELMET 0.1 |
| pass | progress 1 | HELMET 0.2 |
| pass | progress 2 | CHEST 0.3 |
| pass | progress 3 | CHEST 0.4 |
| pass | progress survives leaving the world | ARMS 0.5 → ARMS 0.6 |
| pass | progress 4 | ARMS 0.6 |
| pass | progress 5 | LEGS 0.8 |
| pass | assembly completes | COMPLETE |
| pass | six finished components on the platform | 6 |
| pass | the arms put it on piece by piece | 0 so far |
| pass | suit up puts the suit on | MK_2 |
| pass | client sees the worn suit |  |
| pass | gantry is free again | IDLE |
| pass | energy was drawn | 72000 before (with storage), 99480 in the gantry now |
| pass | gantry places all parts from one item | 48 of 48 |
| pass | gantry item consumed in survival |  |
| pass | generator screen opens |  |
| pass | flux core generates | 300 SE/t |
| pass | power flows generator → cable → gantry | gantry 39600 |
| pass | storage collects the surplus | 18300 |
| pass | storage feeds the gantry when the generator is gone | storage 18300 → 0, gantry 18300 |
| pass | assembly waits when power runs out | NO_POWER at 0.0 |
| pass | assembly continues when power returns | RUNNING |
| pass | cancel returns every item | 57 of 57 |
| pass | breaking one part removes the machine and drops contents | 0 blocks left, 58 dropped + 0 held of 57 + gantry |
| pass | game keeps running after removal |  |
| pass | every suit after the MK 1 needs research first |  |
| pass | nine accept exactly their recipe and refuse one item less, the MK 1 only its forged parts |  |
| pass | all ten suits are built with six components each |  |
| pass | the pilot can wear each of them |  |

### Machines

| Result | Check | Measured |
|---|---|---|
| pass | meshes loaded | 29 |
| pass | generator accepts a core |  |
| pass | storage screen |  |
| pass | fabricator screen |  |
| pass | clicking a blueprint selects it | orbitwright:fabricating/iron_plate |
| pass | fabricator makes parts | 3 orbitwright:iron_plate |
| pass | assembly table screen |  |
| pass | table installs an upgrade | SuitUpgrades[reactor=1, thrusters=0, pulsars=0, plating=0] |
| pass | table repairs a component | 600 → 325 |
| pass | computer screen |  |
| pass | research unlocks the next suit | started true |
| pass | computer sees the network | 1 1 4 |
| pass | hologram switches suit | MK_3 → MK_4 powered true |

### Recipes and survival

| Result | Check | Measured |
|---|---|---|
| pass | all 82 recipe files load | 82 |
| pass | crafting table opens |  |
| pass | crafting recipes made in the crafting table: 39 |  |
| pass | fabricator recipes fit the input slots |  |
| pass | fabricator recipes manufactured: 19 |  |
| pass | furnace recipes smelted: 14 |  |
| pass | everything is obtainable in survival, all ten suits buildable |  |
| pass | ores generate in new terrain (49 chunks) | {deepslate_palladium_ore=421, deepslate_titanium_ore=856, palladium_ore=24, titanium_ore=713} |
| pass | ore drops raw metal, needs a proper pickaxe |  |
| pass | blocks from the Moon drop what they should |  |

### Flight

| Result | Check | Measured |
|---|---|---|
| pass | no suit, no flight |  |
| pass | single jump does not start flight |  |
| pass | double-tap Space takes off in survival |  |
| pass | Space ascends | 12.9 |
| pass | holds altitude without input | 0.0 |
| pass | W accelerates smoothly to cruise speed | 3.8 → 18.3 m/s |
| pass | sprint key boosts | 35.3 m/s |
| pass | momentum fades gradually | 19.6 → 11.1 → 0.2 |
| pass | looking up while flying forward climbs | 6.8 |
| pass | hover mode toggles |  |
| pass | strafing works in hover | 4.1 |
| pass | flight uses energy | 99920 → 95015 |
| pass | Shift descends to a controlled landing | flying false, health 20.0 → 20.0 |
| pass | normal walking after landing | 4.5 |
| pass | emergency thrusters stop a fall | y -43.1 health 20.0 flying true |
| pass | Z takes over from them instead of switching off | true |
| pass | empty reactor shuts the suit down | energy 59 |
| pass | suit restarts after recharging | energy 4785 |
| pass | every suit flies in creative, with its own speed | mk_1 10.3  mk_2 33.3  mk_3 32.2  mk_4 34.7  mk_5 21.0  mk_42 37.9  mk_43 41.5  mk_44 15.8  mk_50 47.4  mk_85 54.5   |

### Weapons and abilities

| Result | Check | Measured |
|---|---|---|
| pass | no suit, no pulsar |  |
| pass | helmet switches the HUD on |  |
| pass | target lock |  |
| pass | right pulsar: visible bolt, damage, energy | bolts 1, health 1000.0 → 991.4, energy 100000 → 99852 |
| pass | holding charges the left hand |  |
| pass | charged shot hits harder | 8.5 vs 24.0 |
| pass | corebeam fires after charging |  |
| pass | corebeam damage and heavy energy use | 920.5 → 865.5, energy 96659 → 75751 |
| pass | pulsars break blocks in the world | 9 blocks |
| pass | special mk_1 | FLAMETHROWER, dummy 1000.0 → 982.0, energy 12000 → 11321 |
| pass | special mk_2 | AFTERBURNER moved 17.3, dummy 1000.0 → 1000.0, energy 60000 → 55125 |
| pass | special mk_3 | MISSILES, dummy 1000.0 → 979.6, energy 100000 → 94353 |
| pass | special mk_4 | WRIST_LASER, dummy 1000.0 → 976.0, energy 140000 → 138595 |
| pass | special mk_5 | SUITCASE folded true unfolded true, dummy 1000.0 → 1000.0, energy 50000 → 50000 |
| pass | special mk_42 | DISPATCH worn 0 then 6, dummy 1000.0 → 995.0, energy 160000 → 160000 |
| pass | special mk_43 | SENTRY, dummy 1000.0 → 982.1, energy 200000 → 199894 |
| pass | special mk_44 | GROUND_SLAM, dummy 1000.0 → 990.5, energy 400000 → 394054 |
| pass | special mk_50 | NANO_SHIELD health 20.0 → 20.0, dummy 1000.0 → 1000.0, energy 350000 → 348164 |
| pass | special mk_85 | ENERGY_BLADE melee 11.0 → 20.0, dummy 1000.0 → 1000.0, energy 600000 → 600000 |
| pass | open faceplate hides the HUD |  |
| pass | recall brings the suit from the station | 0 worn while parked, 6 after recall |
| pass | Mammoth is larger and hits hard | scale 1.5, punch 17.0 |
| pass | removing the suit restores the player | scale 1.0, worn 0 |

### Suit bay, settings and suit rules

| Result | Check | Measured |
|---|---|---|
| pass | suit bay opens with K |  |
| pass | suit bay equips six separate components | 6 |
| pass | one component can be removed alone |  |
| pass | settings button |  |
| pass | sliders and switches change values | 1.0 → 2.6 |
| pass | defaults button | 1.0 |
| pass | done closes and saves | null |
| pass | settings survive on disk | 2.6 / 2.6 |
| pass | setting: flight speed | 18.6 → 9.3 |
| pass | setting: weapon damage | 9.0 → 18.1 |
| pass | setting: reactor capacity | 100000 → 200000 |
| pass | setting: energy consumption | 1000 → 500 |
| pass | setting: reactor recharge | 96789 → 96789 → 98829 |
| pass | MK 85 absorbs lightning | 200350 → 600000, health 20.0 |
| pass | gold-titanium suit does not freeze |  |
| pass | MK 2 ices up and its thrusters fail | icing true, fell true |
| pass | MK 2 restarts once it has thawed | y -33.2, health 20.0 |

### Damage, death, saving, nanotech

| Result | Check | Measured |
|---|---|---|
| pass | armor protects | 8.0 → 1.6 |
| pass | components wear down |  |
| pass | enhanced strength: melee, speed, mining | melee 1.0 → 7.5, stone 150 → 75 ticks |
| pass | worn suit and reactor charge survive a reload | 140077 → 141636 |
| pass | client knows the suit after a reload |  |
| pass | nanotech retracts into the housing and returns | armor 30.0 → 0.0 |
| pass | dispatched sections come back on recall | worn 0, then player item item item item / inventory 2, then worn 6 |
| pass | broken arm stays on but cannot fire |  |
| pass | death drops the suit and clears its systems | 6 dropped, 0 worn |

### Two players in one world

| Result | Check | Measured |
|---|---|---|
| pass | second player joins |  |
| pass | host sees the other player's suit |  |
| pass | host sees the other player fly | -54.3 |
| pass | other player's pulsar hits | 1000.0 → 976.0 |
| pass | host sees the assembly the other player started | 0.2 |
| pass | host sees the suit the other player parked |  |
| pass | other player leaves cleanly |  |
| pass | assembly finishes after its owner left | COMPLETE |
| pass | connected to a remote server |  |
| pass | guest sees the host's suit |  |
| pass | own suit and energy arrive | 100000 |
| pass | guest takes off with double jump | -53.8 |
| pass | guest lands | -60.0 |
| pass | guest runs the gantry through its GUI |  |
| pass | guest parks the suit in the station |  |
| pass | the other player sees the gantry at work, piece by piece | began true, 0 → 6 in 6 steps |
| pass | the guest really wears it |  |
| pass | the other player sees the suitcase at work, piece by piece | began true, 0 → 6 in 5 steps |
| pass | the other player's Mammoth comes down here too | true |
| pass | it stands open | READY |
| pass | the other player sees the mk_44 at work, piece by piece | began true, 0 → 6 in 6 steps |
| pass | both stand on the Moon |  |
| pass | own suit after the gantry | MK_3 |
| pass | opens the suitcase from the hand on a remote server | true |
| pass | sees the own Mammoth |  |
| pass | steps into it | true |
| pass | the Moon arrives on a remote client |  |
| pass | sees the other player's suit arrive | true |
| pass | the second seat |  |
| pass | the passenger rides along at full speed | 1.4 blocks from the middle, up to 299 m/s |
| pass | the server follows a remote pilot | (-4.5E-14, 181.7, 383.2) |
| pass | the whole crew leaves for the Moon |  |
| pass | in the same seats |  |
| pass | with the pilot gone the passenger takes over |  |
| pass | a call on a remote server puts the suit on | MK_42 |
| pass | boards |  |
| pass | the server never pulls the ship back | 0 times, height 154 |
| pass | flies out of orbit from a remote client |  |
| pass | and keeps flying there | 9.3 |

### Leaving in the middle of fast travel

| Result | Check | Measured |
|---|---|---|
| pass | leaving in the middle of fast travel, seven times | [3, 4, 5, 3, 4, 6, 3] s |
| pass | leaving in the middle of fast travel, seven times | [10, 7, 5, 5, 7, 4, 5] s |
| pass | leaving in the middle of fast travel, seven times | [8, 6, 5, 6, 4, 7, 4] s |
| pass | leaving in the middle of fast travel, seven times | [9, 5, 5, 8, 5, 4, 5] s |

### Installed copy

| Result | Check | Measured |
|---|---|---|
| pass | game version | 1.21.1, loader 0.19.5, Java 21 |
| pass | mod is loaded from the installed file | .minecraft/mods/Orbitwright-1.21.1.jar, version 2.0.0 |
| pass | suit works in a new world |  |

## Results on the dedicated server

| Result | Check |
|---|---|
| pass | Breaking one gantry block removes all 48 and drops the contents |
| pass | The server starts and holds no client code; every suit has its gantry recipe |
| pass | The charging station stores, charges and returns a suit |
| pass | The Moon exists on the server: ground at the right height, weightless on the way, a sixth of the weight there, no air |
| pass | Space above the Overworld: almost weightless, air runs out without a suit, a sealed suit keeps it, both players get the map of the planet |
| pass | Pulsar hits and uses energy; flight switches on and off |
| pass | Leaving the server in the middle of a suit-up: the whole suit is there after coming back |
| pass | The shuttle lands without a pilot, protects its crew and takes all of it from world to world |
| pass | Being hit closes the suit at once; dying in the middle of a suit-up loses no piece |
| pass | A stored suit is saved with its bay, comes to its owner on a word and to nobody else |
| pass | A suit one has stepped out of keeps its charge without gaining any, is saved with six components, stays shut for a stranger; breaking the connection halfway through climbing in loses nothing |
| pass | A powered gantry builds an MK 1 from materials; progress survives saving; the arms put it on the player piece by piece |
| pass | Six components of the MK 1 are forged from scrap, half-done work is saved, the achievement is given; mineshaft chests hold scrap |
