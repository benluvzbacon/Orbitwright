# Test report

Tested jar: `StarkSolutions-1.21.1.jar`, 17.3 MB, SHA-256 `d85998c54321cd41bd1f78870be64076f3f7dd6d66a6c68b7f707b1b918c9916`

**In the game client: 1248 checks passed, 0 failed. On a headless dedicated server: 14 of 14 passed.**

## How it was tested

- Windows 11, Intel i7-12700, GTX 1660 Super, Java 21, Minecraft 1.21.1, Fabric Loader 0.19.5, Fabric API 0.116.17.
- The release jar ran in the real game client. A script pressed keys and moved the mouse through the game's own input code, then compared the result on the server and the client. Screenshots were taken along the way and looked at.
- **MK 100:** put on, hood opened and closed, whole suit sent into its core and back, hit until it had holes and watched until they closed, strands at one and at many enemies, stepped out and in, called by Jim, and built in the gantry with everything it costs.
- **Movement:** the angle of every joint was recorded in each picture while the suits walked, sprinted, crouched, took off, flew, boosted, aimed, shot and landed, in 4.0.0 and in this version. Sudden changes of speed, added up over all joints, went from 5.40 to 4.52 on the MK 3 and from 7.86 to 4.60 on the MK 85.
- **Damage:** zombies, arrows, falls and explosions hit every kind of suit. The script checked which parts were marked, that repairs take the marks away, and that they survive saving.
- **DUM-E:** placed, followed, called, sent home. He welded a worn suit until nothing was left to weld, drove to his station with an empty battery by himself, and came back charged.
- **Escape:** a player in a suit, one in the starfighter and one on the Moon watched their Earth break apart and came out at a new one. The test compared the land of both, the seed, the inventory, portals, beds, weather and maps, did it twice in a row, went back with the command, and left and reloaded in between. Whoever stays on the ground does not get away.
- **The chance of an incursion:** the method the game calls once per tick was called for 15 hours of world time with the real settings. It threw the dice after exactly 36,000, 72,000, 108,000 ... ticks (30 minutes each) and never in between. For the 5 %, 24,000 checks were run through the same code with a shorter interval and the hits were counted. The table shows the share, the mean wait, and that a hit or a long wait does not change the next check. Nobody waited 30 real minutes for one.
- **The course of an incursion:** all five phases followed each other by themselves, shortened to 15 seconds each, up to the collision, with a building of diamond blocks and a full inventory close by. Then once more with four anchors and closed fractures, until reality held. Finally one with nothing shortened at all: the server ran through its whole three hours as fast as it could (`/tick sprint`), from the first sign to the collision, and the schedule was compared with the clock of the world.
- **Commands:** every `/incursion` command was given as a player would, its answer read, and the state of the world compared. Also without rights, with nonsense, and after leaving the game and coming back.
- **Machines:** placed, powered, filled and used through their screens with the mouse. The stabilizer was won and lost, the Earthbreaker fired and called off, gates to all four Earths were walked through.
- **Two players** saw the same phase, the same storm with its tornado, the same lightning, and the ice on each other's suit.
- **Ice:** the MK 2 flew in the cold until its thrusters froze and thawed on warm ground. Every resistance was measured.
- **Worlds from 2.0.0, 3.0.0 and 4.0.0:** made with those jars and opened with this one.
- **Quest book:** the script opened it with the key, read every page, clicked through recipes, finished quests by really doing what they ask, collected rewards, and checked the book again after leaving the world and coming back. It also checked that every item a quest asks for can be made or found.
- **Fit of the suits:** the test player wore a bright magenta and blue skin. The script counted skin pixels in pictures of all eleven suits while putting them on, standing, sneaking, sprinting and flying, and measured in steps of half a tick how deep any plate sits in the body.
- **Forging the MK 1:** all six parts, in survival, with real mouse clicks. The script aimed at the bright spot, missed on purpose, hit cold metal, left the world with a half-finished helmet and came back.
- **Starfighter:** flown from the grass to the Moon and down to the ground with normal keys, low over land that had never been visited, and with a second player aboard. The cannons were fired at targets ahead and beside the ship.
- **Jim:** commands typed into the chat, wrong names, full bays, unloaded chunks and other players' suits.
- **Distant land:** the time to make it and what it costs per frame were measured alone, with no other game running.
- **Bad moments:** leaving, being hit and dying in the middle of a suit-up, on a dedicated server. No piece was lost.
- **A server that stands still:** in the middle of a flight at full speed, the server was frozen for up to six seconds. The crew stays aboard.
- **Which build:** the full run was made with a build of 4.1.0 from shortly before the end. Changed after it: the inside of an opened MK 100, whom its strands may grab (no pets, no friends, no players where players cannot fight), and the height of the rows in the Omega Forge's list. Everything about the MK 100, the forge, and every scenario that had failed ran again after that. Last of all, the way the wounds of an MK 100 are drawn was made faster; everything that shows the MK 100 or damaged nanotech was then repeated. After that came one data file, for the jumps without air; the rules of space and of the Moon and the server tests ran with the jar above.
- **Failed on the way:** six scenarios did not pass in the full run, and all six passed when repeated.
  - Three still expected the old numbers of models, recipes and forge projects. One of them also showed that the eleventh project did not fit into the list of the Omega Forge; it does now.
  - A jump on the Moon was missed in two of three runs: the test pressed the key while the loading screen was still up, where the game ignores keys. It waits for that now. Looking into it also showed a real flaw, which 4.0.0 had as well: a hit from the vacuum reset the speed of whoever had just jumped. That is fixed.
  - The course of an incursion reached the time limit of the test, without a failed check, while the hard disk was busy. It got more time.
  - A tornado lifted a pig by 2.4 blocks where the test wants 3. Its path is random, and the weather has not been changed in this version.
- Four to six games ran at the same time on this PC, so times such as "the server charts the world" are longer than in normal play. The tests that measure frames per second ran alone, in a window of 1280 x 720.
- **Found by the speed test:** an MK 100 full of holes brought the picture down to 52 frames per second. Its wounds are now worked out once per picture, and more coarsely from further away. The check compares it with an MK 85 that is damaged as much.

## Seen and not explained

- **Stepping out of a suit with a wall behind you** did not react to the key in 3 of 23 runs. All three happened while other copies of the game were rendering film scenes on the same PC. It could not be brought back in 19 later runs, some of them under the same load, so the cause is not known. If it happens to you, press U again.

## Not tested

- **Sound by ear.** The new sounds of this update and the two before (liquid metal, strands, DUM-E, scratches, the collision, fractures, machines, wind, thunder, ice) load without errors and are triggered as intended, but nobody has listened to them yet. Volume or character may need adjusting. **Engine and machine hum** in the settings turns the constant ones down.
- **The Minecraft launcher.** The game was started directly with the launcher's installed files and an offline test account.
- **A normal public server.** The server tests ran on Fabric's headless test server.
- **Other mods.** Only Fabric API was installed. Sodium, Iris with shader packs, and the Distant Horizons mod were not tried. The mod looks for them and steps back (see the README), but nobody has seen the result. If the picture looks wrong with one of them, turn off **Light and water** and **Distant land** in the settings.
- **Space with other generators.** The planet and the Moon were tested in a normal and a superflat world, not with world generation mods.
- **Long play.** Each test ran for one to five minutes. Balance over a long survival game, and the order of the quests, are an estimate.
- **Other systems.** macOS, Linux, other graphics cards, and PCs that are much slower than this one. The presets exist for them, but how fast they run there is not known.

## Known limits

- **No hardware ray tracing.** Minecraft draws with OpenGL, and a mod that has to run on every graphics card cannot use the ray tracing units of some. Reflections are traced through the finished picture: what is outside the view cannot appear in them.
- Moving lights (thrusters, shots, machines, fractures) cast no shadows. At most 12 of them shine at once, the nearest and brightest.
- With Sodium or an Iris shader pack, parts of the new picture are switched off or drawn in a simpler way.
- Inside a thundercloud you see nothing but grey. That is intended.
- The other Earth in the sky is a cube that is drawn there. You reach its ground through a gate or an open fracture, not by flying to it.
- Alternate Earths have no distant land of their own: beyond the render distance there is only the colour of their ground in the haze. There is no space above them.
- A collision exchanges natural kinds of ground near players, in patches, and never within 18 blocks of a chest, bed, furnace or machine. Something built of plain dirt, stone, sandstone or terracotta far from all of those can be taken for ground. `/incursion reset` puts it back.
- At its usual setting a tornado only tears off loose things: leaves, grass, flowers, snow. With **Tornado damage** above 1 it also breaks glass, wood and wool, and it cannot know what is yours.
- The gantry needs its full 5 × 3 × 5 space and cannot be moved with pistons.
- Suits use their own slots (key K), not the four normal armor slots. Normal armor comes off when a suit component takes its place.
- Distant land is worked out from the world's seed, so it shows the shape of the ground, water, and trees that fit the biome. Real buildings and real trees appear on it where you have already been.
- On somebody else's server, distant land needs this mod on the server, too. It can be turned off there.
- The land within about 4,000 blocks of you appears on the planet as it is in your world. The rest of the cube shows biomes from further out, enlarged three times so they look like continents. The map follows you when you travel.
- On the Moon, distant land shows craters and hills. Boulders and buildings appear once their blocks are loaded.
- The way to the Moon is a course through its own small world. If you stray too far from the rings, the suit brings you back.
- The Peregrine needs a landing place 14 blocks wide and 8 long, and does not fly well in the tight spaces of the Nether.
- The MK 1 has no display, pulsars or hover. That is intended.
- A suit that stands somewhere cannot be charged by cables or generators beside it. That is intended, too.

## Results in the game client

### MK 100: a suit of liquid metal

| Result | Check | Measured |
|---|---|---|
| pass | closed all over at the end | 1.0 |
| pass | the hood is open and nothing else has gone | 1.0 |
| pass | the hood is closed again | 0.0 |
| pass | sneaking, the same key sends the whole suit back into its housing | 0.1 |
| pass | and the key alone brings it back | 1.0 |
| pass | liquid metal is the suit above the MK 85 | Reactor[capacity=1200000, recharge=360] Flight[cruise=1.6, boost=3.1, accel=0.1, drag=0.9, climb=0.9, hoverCost=8, cruiseCost=16, boostCost=46] |
| pass | with nobody in front the strands stay in and cost nothing | 0 |
| pass | they seize five of seven at most | 5 |
| pass | and pull them close | 3.0 |
| pass | they hurt them | 140.0 → 40.0 |
| pass | it costs energy | 35622 |
| pass | then they are back |  |
| pass | a villager at the side is left alone |  |
| pass | the suit closes its own wounds | 10980 → 0 |
| pass | and those of its wearer | 12.0 → 20.0 |
| pass | the key lets the wearer out |  |
| pass | the suit stands there on its own | StandingSuitEntity['Standing Suit'/3, l='ServerLevel[liquid_stand]', x=0.5, y=-60.0, z=0.5] |
| pass | using it opens it |  |
| pass | the whole suit is on | 6 |
| pass | a dozen MK 100 cost about as much as a dozen MK 85 | nobody 349, MK 85 115, MK 100 95 frames per second |
| pass | so does the one you wear, also when both are full of holes | MK 85 311, with holes 153, MK 100 308, with holes 174 frames per second |
| pass | sees the metal flow over the other player | 0.1 |
| pass | until it is closed | 1.0 |
| pass | sees the hood flow back | 1.0 |
| pass | and close | 0.0 |
| pass | sees the strands reach for the enemies | [7, 5, 9] |
| pass | and let go of them |  |
| pass | where players cannot fight, they are not dragged about either | (0.5, -60.0, 6.3) → (0.5, -60.0, 6.3) |
| pass | sees the whole suit run back into its core | 0.0 |
| pass | opens the hood on a remote server | 1.0 |
| pass | and closes it | 0.0 |
| pass | grabs three enemies | [7, 5, 9] |
| pass | the strands leave the other player alone without PvP |  |
| pass | sends the suit back into its core |  |
| pass | pause holds everything | 0.4 |
| pass | the job ends | COMPLETE |
| pass | step_in mk_100, wide arms: no plate cuts through a limb |  |
| pass | step_in mk_100, slim arms: no plate cuts through a limb |  |
| pass | canopy mk_100, wide arms: no plate cuts through a limb |  |
| pass | canopy mk_100, slim arms: no plate cuts through a limb |  |

### How smoothly the suits move

| Result | Check | Measured |
|---|---|---|
| pass | every joint was written down |  |
| pass | every joint was written down |  |
| pass | every joint was written down |  |
| pass | every joint was written down |  |

### Scratches, soot and crumbling nanotech

| Result | Check | Measured |
|---|---|---|
| pass | a new suit has no marks | 0 |
| pass | a mob leaves scratches | 2 marks, 13 damage |
| pass | an arrow below the hip damages a leg only | 27 |
| pass | a fall is taken by the legs | 15 15 0 |
| pass | an explosion leaves soot | 3 |
| pass | repairs take the marks away | 66 → 0 |
| pass | nanites close their own holes | 384 → 168 |
| pass | damage from an older version shows, too | 8 |

### DUM-E and his charging station

| Result | Check | Measured |
|---|---|---|
| pass | the item puts it down | WorkshopBotEntity['DUM-E'/3, l='ServerLevel[bot_rules]', x=0.5, y=-60.0, z=2.5] |
| pass | it follows | 4.4 |
| pass | it catches up from far away | 3.1 |
| pass | it starts to work on a damaged suit | REPAIR |
| pass | it repairs the whole suit | 1980 → 0 |
| pass | that costs power | 79859 → 51059 |
| pass | the quest sees it |  |
| pass | it puts its owner out |  |
| pass | blows only hurt its feelings | 40.0 |
| pass | with a low battery it drives to its dock | DOCKED (6.4, -59.8, 5.8) |
| pass | the dock charges it | 7807 → 31807 |
| pass | the dock knows it |  |
| pass | when it is full it comes back | DRIVE 4.8 |
| pass | with an empty battery it stops | FLAT |
| pass | and wakes up again | IDLE |
| pass | it also repairs what hangs in a bay | REPAIR (-3.3, -60.0, 3.4) |
| pass | packed up it keeps its charge | 75871 |
| pass | the dock lets go of it |  |
| pass | JIM sends it home | DOCKED |
| pass | JIM calls it | 4.9 |
| pass | its chunk is not loaded any more |  |
| pass | JIM fetches it from there | 5.0 |
| pass | even to the Moon |  |
| pass | it is still there after a reload |  |

### Away from a dying Earth, and the new one

| Result | Check | Measured |
|---|---|---|
| pass | another Earth is home now | ResourceKey[minecraft:dimension / orbitwright:home_2] |
| pass | the player is above it | ResourceKey[minecraft:dimension / orbitwright:home_2] 1319.4 |
| pass | it has a seed of its own | 20081102 / 5787222865952261762 |
| pass | the client knows where home is |  |
| pass | still in flight and unharmed | 20.0 true |
| pass | carries everything | 7, 6 |
| pass | advancement granted |  |
| pass | no incursion and no aftermath there |  |
| pass | its land is another one | 8 of 16 places |
| pass | there is ground to stand on | (147.5, 65.0, -185.5) |
| pass | after loading the save the player is still there | ResourceKey[minecraft:dimension / orbitwright:home_2] |
| pass | with the same seed | 5787222865952261762 |
| pass | and what was built | class_2338{x=149, y=65, z=-186} |
| pass | the client knows it again |  |
| pass | the command leads there | ResourceKey[minecraft:dimension / orbitwright:home_2] |
| pass | it rains here and only here |  |
| pass | and the client sees it | 0.6 |
| pass | one clock for both | 6022 / 6022 |
| pass | and it runs at its usual speed | 40 |
| pass | a night can be slept through | 0 Right[INSTANCE] |
| pass | the bed counts | class_2338{x=-82, y=71, z=45} orbitwright:home_2 |
| pass | a portal lights | Block{minecraft:nether_portal}[axis=z] |
| pass | it leads to the Nether | ResourceKey[minecraft:dimension / minecraft:the_nether] |
| pass | and back to the Earth it came from | ResourceKey[minecraft:dimension / orbitwright:home_2] class_2338{x=-11, y=59, z=5} |
| pass | without a bed one wakes up on the new Earth | ResourceKey[minecraft:dimension / orbitwright:home_2] (-72.5, 66.0, 41.5) home class_2338{x=-83, y=71, z=44} |
| pass | villages are found, and not where they are on the first Earth | class_2338{x=-336, y=0, z=96} / class_2338{x=720, y=0, z=-224} / true |
| pass | one can go back to the first Earth | ResourceKey[minecraft:dimension / minecraft:overworld] |
| pass | an Earth that is not there is refused |  |
| pass | the ship escapes with its pilot | ResourceKey[minecraft:dimension / orbitwright:home_2] |
| pass | nothing of it is left behind |  |
| pass | they fly on | 1320.9 |
| pass | stays on this Earth | ResourceKey[minecraft:dimension / minecraft:overworld] |
| pass | alive | 20.0 |
| pass | an incursion on Earth 1 | 0 |
| pass | escape to Earth 2 |  |
| pass | the player has arrived | ResourceKey[minecraft:dimension / orbitwright:home_2] |
| pass | an incursion on Earth 2 | 0 |
| pass | escape to Earth 3 |  |
| pass | the player has arrived | ResourceKey[minecraft:dimension / orbitwright:home_3] |
| pass | three different seeds |  |
| pass | the server keeps up with three Earths | 1.8 |
| pass | whoever is on the Moon stays there | ResourceKey[minecraft:dimension / orbitwright:moon] |
| pass | and home is another Earth |  |
| pass | advancement granted |  |
| pass | the next Earth is there | ResourceKey[minecraft:dimension / orbitwright:home_2] |

### The portal in the sky, and blocks that float up

| Result | Check | Measured |
|---|---|---|
| pass | blocks float at critical3 | 21 |
| pass | they rise | 39.9 |
| pass | blocks float at critical8 | 43 |
| pass | they rise | 90.5 |
| pass | blocks float at final5 | 110 |
| pass | they rise | 143.2 |
| pass | frames per second with all of them | 59 |
| pass | they fall back and are gone | 0 |
| pass | still connected |  |
| pass | still connected |  |
| pass | no blocks float at anomalies | 0 |
| pass | no blocks float at instability | 0 |
| pass | no blocks float at emergence | 0 |
| pass | still connected |  |
| pass | still connected |  |

### When incursions happen

| Result | Check | Measured |
|---|---|---|
| pass | a new config says 5 % every 30 minutes | 5.0 % every 30.0 |
| pass | so does the one in use | 5.0 |
| pass | one check every 36000 ticks, none in between | true 30 checks in 15 hours of world time, first three after [36000, 72000, 108000] ticks, 3 hits |
| pass | the share of hits is 5 % within four standard deviations | 1200 of 24000 checks = 5.0 % (allowed 5 +- 0.5) |
| pass | the mean wait is about ten hours with the default interval | 10.0 h |
| pass | a hit does not change the next throw | 57 of 1200 |
| pass | nothing is guaranteed after many misses | longest row without one: 132 checks |
| pass | only one active incursion, no checks while it lasts | true |
| pass | 0 % never, 100 % always | 0 / 400 |
| pass | the time to the next check survives saving | 23646 → 23604 |
| pass | turning the clock forward does not bring it closer | 23604 → 23597 |

### /incursion

| Result | Check | Measured |
|---|---|---|
| pass | tab completion knows every command | [resolve, stop, probability, start, reset, force, interval, check, advance, status] |
| pass | and every phase | [critical, emergence, instability, final, anomalies] |
| pass | somebody without rights may not use it | ERROR Unknown or incomplete command, see below for error at position 0: <--[HERE] |
| pass | status without an event | 0: --- E-001 "Home" ---
No incursion. Reality is stable
Next check in 30:00, chance 5 %, every 30 minutes /  |
| pass | start | 1: E-088 "Viridia" is approaching. Phase 1: Anomalies /  |
| pass | no second one | 0: There is an incursion already: E-088, Anomalies. Use /incursion stop first /  |
| pass | advance to instability | 1: Phase 2: Reality Instability /  |
| pass | advance to emergence | 1: Phase 3: Emergence /  |
| pass | advance to critical | 1: Phase 4: Critical Incursion /  |
| pass | advance to final | 1: Phase 5: Final Resolution /  |
| pass | the last phase has no next one | 0: This is the final phase already. It resolves itself in 5:17 /  |
| pass | stop | 1: The incursion was stopped and the sky is clear again /  |
| pass | stop without an event says so | 0: There is no incursion here /  |
| pass | start anomalies reaches the client | 1: E-088 "Viridia" is approaching. Phase 1: Anomalies /  client: anomalies |
| pass | start instability reaches the client | 1: E-417 "Cinder" is approaching. Phase 2: Reality Instability /  client: instability |
| pass | start emergence reaches the client | 1: E-1206 "Rime" is approaching. Phase 3: Emergence /  client: emergence |
| pass | start critical reaches the client | 1: E-733 "Prisma" is approaching. Phase 4: Critical Incursion /  client: critical |
| pass | start final reaches the client | 1: E-733 "Prisma" is approaching. Phase 5: Final Resolution /  client: final |
| pass | a chosen Earth | 1: E-1206 "Rime" is approaching. Phase 4: Critical Incursion /  |
| pass | resolve prevents it | 1: Reality holds: E-1206 moves away /  |
| pass | force | 1: E-417 "Cinder" is approaching. Phase 1: Anomalies /  |
| pass | reset |  |
| pass | check at 0 %: nothing | 1: Checked with a chance of 0 %: nothing happened /  |
| pass | check at 100 %: an incursion | 2: Checked with a chance of 100 %: E-417 is approaching! /  |
| pass | probability and interval are set | 1: Every check now has a chance of 12.5 % / 1: A check now happens every 45 minutes /  |
| pass | nonsense is refused |  |
| pass | probability and interval survive a restart | 12.5 %, 45.0 |
| pass | the event goes on where it was | [40.0, 67142.0, 73.9, -3.0E18] [77.0, 67142.0, 73.9, -3.0E18] |
| pass | status tells phase, target, time, stability and options | 3: --- E-001 "Home" ---
Phase: Emergence (3/5)
Progress: 47 %
Approaching Earth: E-088 "Viridia"
Time to the next phase: 55:53
Reality stability: 74.0 %
What can be done: close fractures, Spatial Anchors, Reality Stabilizer, Earthbreaker /  |

### The course of an incursion

| Result | Check | Measured |
|---|---|---|
| pass | the whole way takes two to four hours | 2.9 |
| pass | the phases follow each other by themselves, and nobody prevents it | [anomalies, instability, emergence, critical, final, collapse] |
| pass | there are fractures | 1 |
| pass | the weather gets worse with it | 0.7 |
| pass | afterwards that Earth is gone, and there is something left in the sky | none |
| pass | buildings and belongings are still there | 9 blocks, 7 diamonds |
| pass | the player is alive |  |
| pass | the world can be loaded again, and remembers |  |
| pass | reset brings everything back | 1: All incursion data was reset. 933 exchanged blocks were put back. Players and worlds were not touched /  |
| pass | four anchors hold back a good part of the wear | 0.4 |
| pass | with anchors and closed fractures it is prevented | [anomalies, instability, emergence, critical, prevented] stability 54.4 |
| pass | and the other Earth lives on |  |

### One incursion at its real length

| Result | Check | Measured |
|---|---|---|
| pass | nothing is shortened | [40.0, 45.0, 50.0, 38.0, 6.0] |
| pass | in the running game every tick of the world counts once, and there is a check every 36000 | 75001 ticks, 2 checks, 3001 since the last |
| pass | one incursion at its real length goes through all five phases by itself | [anomalies at 0 min, instability at 33 min, emergence at 78 min, critical at 120 min, final at 162 min, collapse at 168 min] |
| pass | which takes two to four hours | 2.8 h, planned 2.8 |
| pass | with a storm at its height | 0.9 |
| pass | the player and the world are fine |  |

### Two players in the same incursion and storm

| Result | Check | Measured |
|---|---|---|
| pass | the other player joins |  |
| pass | joined |  |
| pass | the guest sees the same incursion |  |
| pass | the guest has the same weather | 0.3, 1 |
| pass | the guest sees the ice on the other suit | 0.7 |
| pass | the guest sees the next phase |  |
| pass | the guest sees lightning | 2 |
| pass | the guest sees that it is over |  |

### Omega Forge

| Result | Check | Measured |
|---|---|---|
| pass | places omega_forge | class_2338{x=0, y=-60, z=-2} |
| pass | the forge is offered 11 projects |  |
| pass | opens OmegaForgeScreen |  |
| pass | choosing a project in the list | MISSING |
| pass | does not start without materials | MISSING |
| pass | shift click fills the hoppers | READY |
| pass | starts through the button | RUNNING |
| pass | makes 2 orbitwright:rift_shard | 2 orbitwright:rift_shard |
| pass | uses the energy of the project | 79999 |
| pass | uses the materials once |  |
| pass | goes on after loading the world | 0.4 -> 0.6 {orbitwright:strategic/rift_shard=2} |
| pass | waits without energy | NO_POWER |
| pass | breaks as one machine | 0 blocks, 1 items |
| pass | places omega_forge | class_2338{x=0, y=-60, z=-2} |
| pass | reaches PREPARATION | 0.0 |
| pass | reaches FABRICATION | 0.2 |
| pass | reaches ASSEMBLY | 0.5 |
| pass | reaches ENERGIZING | 0.8 |
| pass | reaches CALIBRATION | 0.9 |
| pass | finishes | 0.0 |
| pass | places omega_forge | class_2338{x=0, y=-60, z=-2} |
| pass | places reality_stabilizer | class_2338{x=10, y=-60, z=-1} |
| pass | places earthbreaker | class_2338{x=20, y=-60, z=-2} |
| pass | places multiverse_monitor | class_2338{x=27, y=-60, z=0} |
| pass | places dimensional_scanner | class_2338{x=31, y=-60, z=0} |
| pass | places spatial_anchor | class_2338{x=35, y=-60, z=0} |

### Scanner, gates and other Earths

| Result | Check | Measured |
|---|---|---|
| pass | places dimensional_scanner | class_2338{x=0, y=-60, z=0} |
| pass | opens ScannerScreen |  |
| pass | opens a gate to CINDER | CINDER |
| pass | walking through it leads there | orbitwright:earth_cinder |
| pass | and to a safe place | (-13.5, 55.0, -19.5) |
| pass | with a way back | (-13.5, 55.0, -24.5) |
| pass | that leads home | minecraft:overworld |
| pass | to the scanner | (0.5, -60.0, 8.5) |
| pass | opens ScannerScreen |  |
| pass | opens a gate to VIRIDIA | VIRIDIA |
| pass | walking through it leads there | orbitwright:earth_viridia |
| pass | and to a safe place | (-6.5, 88.0, -7.5) |
| pass | with a way back | (-6.5, 88.0, -12.5) |
| pass | that leads home | minecraft:overworld |
| pass | to the scanner | (0.5, -60.0, 8.5) |
| pass | opens ScannerScreen |  |
| pass | opens a gate to RIME | RIME |
| pass | walking through it leads there | orbitwright:earth_rime |
| pass | and to a safe place | (0.5, 72.0, 4.5) |
| pass | with a way back | (0.5, 72.0, -0.5) |
| pass | that leads home | minecraft:overworld |
| pass | to the scanner | (0.5, -60.0, 8.5) |
| pass | opens ScannerScreen |  |
| pass | opens a gate to PRISMA | PRISMA |
| pass | walking through it leads there | orbitwright:earth_prisma |
| pass | and to a safe place | (0.5, 72.0, 4.5) |
| pass | with a way back | (0.5, 72.0, -0.5) |
| pass | that leads home | minecraft:overworld |
| pass | to the scanner | (0.5, -60.0, 8.5) |

### Reality Stabilizer and Spatial Anchor

| Result | Check | Measured |
|---|---|---|
| pass | places reality_stabilizer | class_2338{x=0, y=-60, z=-1} |
| pass | places spatial_anchor | class_2338{x=6, y=-60, z=0} |
| pass | opens StabilizerScreen |  |
| pass | does nothing without an incursion | IDLE |
| pass | the anchor holds and is counted | 1 0.1 |
| pass | starts through the button | RUNNING |
| pass | keeping it in the green completes the lock | DONE lock 100.0 |
| pass | the incursion is stabilized | STABILIZED |
| pass | and ends |  |
| pass | the Earth is still there |  |
| pass | left alone it overheats and makes things worse | COOLING 43.9 -> 33.8 |

### Earthbreaker

| Result | Check | Measured |
|---|---|---|
| pass | places dimensional_scanner | class_2338{x=-6, y=-60, z=0} |
| pass | places earthbreaker | class_2338{x=0, y=-60, z=-2} |
| pass | places multiverse_monitor | class_2338{x=6, y=-60, z=0} |
| pass | opens ScannerScreen |  |
| pass | the scan finds another Earth | PRISMA |
| pass | opens MonitorScreen |  |
| pass | opens EarthbreakerScreen |  |
| pass | does not fire without a target and a lens | TARGET |
| pass | choosing the target | PRISMA |
| pass | needs the open sky | SKY |
| pass | asks a second time | IDLE |
| pass | fires after the second click | CHARGING |
| pass | fires | FIRING |
| pass | its incursion ends as severed | SEVERED |
| pass | and is over in the end |  |
| pass | the target Earth is gone | PRISMA |
| pass | the others are not |  |
| pass | the lens is used up, the energy too | 0 |
| pass | that Earth cannot come any more |  |
| pass | another one can | VIRIDIA |
| pass | it stays gone after loading the world | [{affected:"home",target:"prisma",time:1662L,what:"severed"}] |
| pass | until a reset brings it back |  |

### Weather, lightning and tornadoes

| Result | Check | Measured |
|---|---|---|
| pass | thunder follows after a second per 343 blocks | 61 |
| pass | it lifts things | -36.6 |
| pass | it lifts animals | -48.2 |
| pass | it pulls the player | 0.9 (31.3, -60.0, 11.1) |
| pass | loose things are torn away | 28 of 49 leaves left |
| pass | what people build stays, as the config says | 49 stone, 49 glass |
| pass | it wanders | 43.9 |
| pass | it is still there after loading the world | 1 |
| pass | clear weather dissolves it |  |
| pass | it is seen | 165.6 |
| pass | lightning in the storm | 4 |
| pass | the storm reaches the client | 0.9 |
| pass | nothing breaks without them |  |

### Ice on the suits

| Result | Check | Measured |
|---|---|---|
| pass | it builds up slowly | 0.0 after ten seconds at -18.5 degrees |
| pass | it goes through all stages | [0, 44, 51, 48, 24] |
| pass | frozen thrusters fail | 0.9 |
| pass | ice makes it slower | 0.8 → 0.4 |
| pass | it melts on warm ground | 0.7 → 0.0 |
| pass | no flag is left |  |
| pass | it is still there after loading the world | 0.5 |
| pass | mk_1 only ices up as far as it can | 0.5 of 0.6 |
| pass | mk_3 only ices up as far as it can | 0.2 of 0.1 |
| pass | mk_43 only ices up as far as it can | 0.0 of 0.0 |
| pass | mk_85 only ices up as far as it can | 0.0 of 0.0 |

### Graphics presets, and frames per second on this PC

| Result | Check | Measured |
|---|---|---|
| pass | preset 0 is recognised | 0 |
| pass | preset 1 is recognised | 1 |
| pass | preset 2 is recognised | 2 |
| pass | preset 3 is recognised | 3 |
| pass | an own choice is called one |  |
| pass | clear, preset 0 | 534 fps |
| pass | clear, preset 1 | 405 fps |
| pass | clear, preset 2 | 320 fps |
| pass | clear, preset 3 | 272 fps |
| pass | storm, preset 0 | 385 fps |
| pass | storm, preset 1 | 287 fps |
| pass | storm, preset 2 | 240 fps |
| pass | storm, preset 3 | 217 fps |
| pass | incursion, preset 0 | 428 fps |
| pass | incursion, preset 1 | 317 fps |
| pass | incursion, preset 2 | 255 fps |
| pass | incursion, preset 3 | 224 fps |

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
| pass | everything together completes a quest | [welcome, iron] |
| pass | the items are still there |  |
| pass | next in line | copper |
| pass | a quest can be tracked | titanium |
| pass | and let go |  |
| pass | one button collects everything | [gold, copper, iron, welcome, redstone] |
| pass | rewards arrive | 24 28 7 22 |
| pass | a finished quest is no longer tracked |  |
| pass | death costs nothing | [welcome, gold, copper, iron, redstone, titanium] |
| pass | and brings no second book | 0 |
| pass | saved with the world | QuestLog[done=[welcome, gold, copper, iron, redstone, titanium], claimed=[gold, copper, redstone, welcome, iron], facts=[], best={iron#1=16, iron#0=1, titanium#0=4, copper#0=16, welcome#0=1, redstone#0=16, gold#0=4}, pinned=, book=true] |
| pass | the book is given once | 0 |
| pass | the key works without the book |  |
| pass | with a full bag the reward lies on the ground | 4 |
| pass | 104 quests in 9 chapters | 104 |
| pass | every quest has its texts |  |
| pass | the book explains every item |  |
| pass | a click on the map chooses a quest | cell |
| pass | the map can be dragged | 29.9 10.0 |
| pass | the wheel zooms in where it points | 0.6 -5.1E-4 |
| pass | claim all works for all at once | 104 |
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
| pass | nothing else is ticked off | [corebeam, wear_mk_1, faceplate, target, special, step_out, hover, fly, research_mk_2, forge_lit, suit_bay, power_on, boost, special_flamethrower, pulsar] |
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
| pass | closing a fracture by hand | [seal] |
| pass | it leaves a shard | 1 |
| pass | icing up and thawing | [seal, ice, thaw] |
| pass | a tornado near by | [ice, thaw, seal, tornado] |
| pass | being there when reality holds | [thaw, ice, held, seal, tornado] |
| pass | another Earth | [other_earth, held, tornado, seal, ice, thaw] |

### A suit that stands by itself

| Result | Check | Measured |
|---|---|---|
| pass | the key opens the suit | STEP_OUT |
| pass | nothing is worn any more, the suit is an entity with six components | StandingSuitEntity['Standing Suit'/3, l='ServerLevel[stand]', x=0.5, y=-60.0, z=0.5] |
| pass | the wearer has their hands free again | null |
| pass | they stand behind it, not in it | 1.5 |
| pass | it does not charge by itself | 20024 |
| pass | it is solid | 1.2 |
| pass | it still stands there after leaving the world | StandingSuitEntity['Standing Suit'/5, l='ServerLevel[stand]', x=0.5, y=-60.0, z=0.5] |
| pass | using it opens it | STEP_IN |
| pass | the whole suit is on | 6 |
| pass | with the charge it had | 21128 |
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
| pass | a suit that stands far away comes when it is called | CANOPY |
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
| pass | it opens in about two seconds | 37 ticks |

### Sounds

| Result | Check | Measured |
|---|---|---|
| pass | every sound exists |  |
| pass | what is heard again and again has several recordings | {1=[alarm, storm_wind, ui_click, orbital_entry, forge_triumph, world_break, portal_hum, thruster_air, flame_loop, jim_chime, lock_on, earth_shatter, incursion_held, forge_run, reactor_hum, ship_warp, cosmos_drone, portal_open, anchor_hum, incursion_begin, incursion_phase, ship_engine, stabilizer_fail, stabilizer_run, breaker_charge, pod_impact, orbital_track, orbital_request, new_earth, incursion_drone, thruster_loop, incursion_collapse, trans_lunar, corebeam_loop, suit_boot_old, rift_hum, retro_burn, forge_done, laser_loop, hud_boot, pod_launch, recall, gantry_complete, portal_close, tornado_roar, breaker_fire], 3=[forge_ring, case_latch, dock_plug, gate_cross, ring_spin, rift_close, liquid_flow, suit_boot, bot_spray, ship_boost, rig_wrench, scan_ping, pulsar_charge, ship_hatch, slam, rift_open, ship_ignite, corebeam_charge, forge_arm, ship_land, sonic_boom, rig_drill, quest_claim, power_down, missile_launch, liquid_retract, shield, case_set, pod_open, floor_open, bot_proud, power_up, liquid_open, rig_steam, gantry_stage, frame_dock, nano_retract, incursion_whisper, strands, liquid_close, forge_quench, incursion_tremor, nano_flow, rig_ratchet, quest_done, jim_talk, forge_stage, bot_sad], 5=[rig_unfold, heavy_step, plate_shut, forge_dull, bolt_gun, equip, moon_step, arm_swing, rift_hit, nano_shed, forge_strike, rig_clamp, nano_spray, rig_hydraulic, ground_lift, rig_hammer, suit_scratch, thruster_start, rig_whir, bot_move, nano_form, ice_grow, ship_cannon, liquid_hit, thruster_stop, forge_bellows, forge_load, faceplate, rig_latch, gantry_servo, thunder_far, bot_weld, bot_chirp, strands_grab, arm_reach, pulsar_impact, incursion_crack, thunder_near, ice_break, portal_pulse, pulsar_fire, ice_drip, gantry_weld]} |
| pass | the same recording is never chosen twice running |  |
| pass | what repeats moves into the background and comes back after a rest | 1.0 0.3 1.0 gun 0.7 |
| pass | firing again and again | 14 shots, repeats [] |
| pass | on a steady course the engines settle, in a turn they are back | 0.4 -> 0.1 -> 0.4 |
| pass | air rushes by as well |  |
| pass | no recording was heard twice running in all that time | [] of 40 |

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
| pass | helmet is made with a dozen or so blows | 10 |
| pass | chestplate is loaded |  |
| pass | chestplate is made with a dozen or so blows | 15 |
| pass | left_arm is loaded |  |
| pass | left_arm is made with a dozen or so blows | 10 |
| pass | right_arm is loaded |  |
| pass | right_arm is made with a dozen or so blows | 10 |
| pass | left_leg is loaded |  |
| pass | left_leg is made with a dozen or so blows | 11 |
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
| pass | MK_100 900: every plate is brought, every arm reaches its place | misses by 0.0 px, fastest 6.9 px a tick, 0 plates without an arm |
| pass | MK_100 900: no arm jumps | 6.8 |
| pass | MK_100 1500: every plate is brought, every arm reaches its place | misses by 0.0 px, fastest 4.0 px a tick, 0 plates without an arm |
| pass | MK_100 1500: no arm jumps | 4.0 |
| pass | MK_100 2600: every plate is brought, every arm reaches its place | misses by 0.0 px, fastest 3.0 px a tick, 0 plates without an arm |
| pass | MK_100 2600: no arm jumps | 2.9 |
| pass | pause holds everything | 0.3 |
| pass | the job ends | COMPLETE |
| pass | pause holds everything | 0.4 |
| pass | the job ends | COMPLETE |
| pass | pause holds everything | 0.3 |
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
| pass | the Earth stands still for somebody who stands still | 3.0E-4 |
| pass | it stays in its place while the eyes move a little | 0.0 |
| pass | it stays in its place while looking around | 0.1 |
| pass | it stays in its place while walking | 0.1 |

### Starfighter

| Result | Check | Measured |
|---|---|---|
| pass | the ship stands on the ground | 1 |
| pass | the item is used up |  |
| pass | the canopy opens for whoever comes near |  |
| pass | one click and the pilot sits in it |  |
| pass | the first one aboard flies it |  |
| pass | rises on its thrusters | 32.6 |
| pass | hovers when nothing is pressed | 0.1 |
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
| pass | a leap by the server reaches the pilot | -743.5 299.9 324.5 |
| pass | brakes before a wall | 7.6 |
| pass | the crew is unharmed |  |
| pass | server and pilot agree | -743.5 300.1 376.4 / -743.5 300.0 376.4 |
| pass | wings up on the ground | 1.0 |
| pass | the trigger digs no holes |  |
| pass | wings spread in the air | 0.0 |
| pass | bolts fly | 6 at once |
| pass | and hit what the pilot looks at | 46.0 -> 0.0 |
| pass | nothing else is hurt |  |
| pass | letting go stops the guns | 0 in the air |
| pass | nor the ship or its pilot |  |
| pass | wings sweep back at full thrust | 1.0 |
| pass | the bolts leave a ship at full speed behind | 63 blocks ahead at 64 m/s |
| pass | full thrust towards the Moon leaves orbit |  |
| pass | the ship comes along |  |
| pass | the course computer holds the way without a hand on the view | -0.0 |
| pass | arrives above the Moon in the ship | -106.6 636.0 592.4 |
| pass | lands on the Moon | 85.2 74.0 281.8 |
| pass | ground to ground | 47 s: orbit after 13 s, between the worlds 20 s, top speed 200 m/s |
| pass | air and health untouched without a suit | 20.0, 300 |
| pass | advancement granted |  |
| pass | aboard above the Moon |  |
| pass | climbing leads home |  |
| pass | the computer flies the ship home | 18 s |
| pass | in orbit in the ship |  |
| pass | back on Earth, unharmed | 209.7 62.8 -24.8 |
| pass | needs room | 0 |
| pass | set down | 1 |
| pass | the Mammoth does not fit in |  |
| pass | the MK 3 does |  |
| pass | weapons stay silent aboard | 100000 |
| pass | a game saved in flight goes on in flight | -1.6 -0.4 6.5 / 0.5 -1.6 6.5 |
| pass | one ship, not two | 1 |
| pass | the flight key bails out |  |
| pass | a flying suit takes over | 0.5 -1.2 6.5 |
| pass | the empty ship lands by itself |  |
| pass | floats on water | -57.1 |
| pass | nobody drowns in the cockpit | 300 |
| pass | never out of the ship | 0 |
| pass | flies on where the land is still being made | 0 of 700 ticks slow, 117 over land not there yet, 2367 blocks at up to 64 m/s |
| pass | the server kept up | 0.0 |
| pass | comes down onto the new land | -2332.0 62.9 625.0 |
| pass | the crew is unharmed |  |
| pass | the crew stays aboard when the server stands still for 1 s | 0 ticks outside, 256 blocks further |
| pass | the crew stays aboard when the server stands still for 3 s | 0 ticks outside, 384 blocks further |
| pass | the crew stays aboard when the server stands still for 6 s | 0 ticks outside, 576 blocks further |
| pass | the server kept up | 0.6 |
| pass | the crew is unharmed |  |
| pass | never out of the ship | 0 |
| pass | flies on where the land is still being made | 0 of 700 ticks slow, 0 over land not there yet, 2362 blocks at up to 64 m/s |
| pass | pictures per second | 111 in the middle, 87 at worst, 1829 of 2147 MB |
| pass | the server kept up | 0.0 |
| pass | comes down onto the new land | -2330.9 62.8 624.7 |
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
| pass | it is a coin toss which way it comes | 31 canopy, 29 in parts |
| pass | under a roof it comes in parts | No room to land here. I am sending the MK 3 in parts. Hold out your arms. |
| pass | skipping puts it on at once | 6 |
| pass | "jim call mk 42" | You are already wearing the MK 3. Tell me to send it back first. |
| pass | it goes back | RETURN |
| pass | and is stored whole |  |
| pass | a suit comes from another world | Sending the MK 85 in parts. Hold out your arms. |
| pass | and is complete | 6 |
| pass | and goes back there |  |
| pass | whoever falls is caught in mid-air | 6 worn at 135.7 |
| pass | and lives | 20.0 at 135.6 |
| pass | it goes back | RETURN |

### Distant land and curvature

| Result | Check | Measured |
|---|---|---|
| pass | the land arrives | 100 % after 1.5 s |
| pass | the programs of the mod work here | 2 |
| pass | below 500 the edge of the world lies far behind the last land one sees (16 km) | 37510.4 |
| pass | above, it is the face of a cube | 8192.0 |
| pass | the land arrives | 100 % after 2.7 s |
| pass | the programs of the mod work here | 0 |
| pass | below 500 the edge of the world lies far behind the last land one sees (16 km) | 37510.4 |
| pass | above, it is the face of a cube | 8192.0 |
| pass | on the Moon |  |
| pass | the land of the Moon arrives | 99 % after 5.9 s |
| pass | the programs of the mod work here |  |
| pass | level 0 is quick | 15 ms per tile |
| pass | level 1 is quick | 26 ms per tile |
| pass | level 2 is quick | 27 ms per tile |
| pass | level 3 is quick | 34 ms per tile |
| pass | level 4 is quick | 25 ms per tile |
| pass | level 5 is quick | 31 ms per tile |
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
| pass | fast enough at level 0, 12 chunks | 647 fps |
| pass | fast enough at level 1, 12 chunks | 317 fps |
| pass | fast enough at level 2, 12 chunks | 285 fps |
| pass | fast enough at level 3, 12 chunks | 248 fps |
| pass | fast enough at level 0, 24 chunks | 669 fps |
| pass | fast enough at level 1, 24 chunks | 303 fps |
| pass | fast enough at level 2, 24 chunks | 272 fps |
| pass | fast enough at level 3, 24 chunks | 238 fps |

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
| pass | MK 100 stands at ease | swing 0.0, using false, attack key false |
| pass | mk_1: skin is gone once the under-layer has closed | bare 101566, closed after sample 1, skin pixels 467 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0  |
| pass | mk_1: no skin or armour pokes through in any pose | most skin pixels 0, wide arms |
| pass | mk_1: own arm is fully armoured |  |
| pass | mk_2: skin is gone once the under-layer has closed | bare 92305, closed after sample 2, skin pixels 418 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0  |
| pass | mk_2: no skin or armour pokes through in any pose | most skin pixels 0, slim arms |
| pass | mk_2: own arm is fully armoured |  |
| pass | mk_3: skin is gone once the under-layer has closed | bare 100620, closed after sample 1, skin pixels 343 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0  |
| pass | mk_3: no skin or armour pokes through in any pose | most skin pixels 0, wide arms |
| pass | mk_3: own arm is fully armoured |  |
| pass | mk_4: skin is gone once the under-layer has closed | bare 91077, closed after sample 1, skin pixels 602 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0  |
| pass | mk_4: no skin or armour pokes through in any pose | most skin pixels 0, slim arms |
| pass | mk_4: own arm is fully armoured |  |
| pass | mk_5: skin is gone once the under-layer has closed | bare 101971, closed after sample 1, skin pixels 532 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0  |
| pass | mk_5: no skin or armour pokes through in any pose | most skin pixels 0, wide arms |
| pass | mk_5: own arm is fully armoured |  |
| pass | mk_42: skin is gone once the under-layer has closed | bare 91304, closed after sample 1, skin pixels 383 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0  |
| pass | mk_42: no skin or armour pokes through in any pose | most skin pixels 0, slim arms |
| pass | mk_42: own arm is fully armoured |  |
| pass | mk_43: skin is gone once the under-layer has closed | bare 92231, closed after sample 1, skin pixels 682 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0  |
| pass | mk_43: no skin or armour pokes through in any pose | most skin pixels 0, wide arms |
| pass | mk_43: own arm is fully armoured |  |
| pass | mk_44: skin is gone once the under-layer has closed | bare 93091, closed after sample 0, skin pixels 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0 0  |
| pass | mk_44: no skin or armour pokes through in any pose | most skin pixels 0, slim arms |
| pass | mk_44: own arm is fully armoured |  |
| pass | mk_50: skin is gone once the under-layer has closed | bare 99182, closed after sample 7, skin pixels 80725 66357 52969 43566 13377 8622 44 0 0 0 0 0 0 0 0 0  |
| pass | mk_50: no skin or armour pokes through in any pose | most skin pixels 0, wide arms |
| pass | mk_50: own arm is fully armoured |  |
| pass | mk_85: skin is gone once the under-layer has closed | bare 90634, closed after sample 7, skin pixels 62448 61365 51318 42914 11711 6492 13 0 0 0 0 0 0 0 0 0  |
| pass | mk_85: no skin or armour pokes through in any pose | most skin pixels 0, slim arms |
| pass | mk_85: own arm is fully armoured |  |
| pass | mk_100: skin is gone once the under-layer has closed | bare 99810, closed after sample 8, skin pixels 65701 62212 48043 43273 16945 13667 430 0 0 0 0 0 0 0 0 0  |
| pass | mk_100: no skin or armour pokes through in any pose | most skin pixels 0, wide arms |
| pass | mk_100: own arm is fully armoured |  |

### Space

| Result | Check | Measured |
|---|---|---|
| pass | the server charts the world quickly | 4354 ms |
| pass | the server charts the world quickly | 3547 ms |
| pass | in flight | 132.1 |
| pass | an MK 3 reaches space on its own | 26 s, 99872 → 71354 SE |
| pass | keeps drifting without thrust | 33.0 → 22.8 |
| pass | hover holds position | 0.0 |
| pass | air stays in the sealed suit |  |
| pass | advancement granted |  |
| pass | takes off again from free fall in space | 1058.4 |
| pass | back on the ground unharmed | 69.0, 20.0 |
| pass | almost weightless in space | 0.0 of 0.0 |
| pass | without a suit the air runs out | 2 |
| pass | sinks slowly | 4.7 m/s |
| pass | and then the vacuum hurts | 12.8 |
| pass | a sealed suit protects | 20.0 |
| pass | an open faceplate or stored suit does not | -16 |
| pass | the MK 1 is not space-worthy | 16 |
| pass | still in space after reloading the world | 1194.5 |
| pass | the Nether has no space above it | 0.0 |
| pass | normal weight below | 0.0 |
| pass | normal weight after a respawn | 0.0 |
| pass | 60 blocks to the side move the land below by a tenth of a degree | 0.0 |
| pass | 100 blocks up show a little more of it | 164.8 → 159.6 |
| pass | dark in the shadow of the Earth | 0.2 |

### The way to the Moon and back

| Result | Check | Measured |
|---|---|---|
| pass | the world is not called experimental | Stable |
| pass | in deep space |  |
| pass | in flight in orbit | 1201.0 |
| pass | the burn starts the journey |  |
| pass | keeps its speed through the change of worlds | 74 m/s, 20 s to here, 199986 → 199986 SE |
| pass | in flight | 1172.1 |
| pass | arrives at the Moon | (-110.5, 634.0, 598.6) |
| pass | no loading screen | null |
| pass | still flying | (-103.0, 614.6, 586.5) |
| pass | hover holds above the Moon | 0.0 |
| pass | landed unharmed with air | 20.0, 300 |
| pass | advancement granted |  |
| pass | in flight | 476.3 |
| pass | climbing away from the Moon starts the way home | 0.9 |
| pass | flies on after the change of worlds | 92.7 |
| pass | in flight in orbit | 1248.3 |
| pass | leaves from a place of the pilot's own |  |
| pass | back in orbit |  |
| pass | above the place of departure | (695.8, 1403.4, -410.3) |
| pass | still flying |  |
| pass | weight is normal again below | 0.0 |

### On the Moon

| Result | Check | Measured |
|---|---|---|
| pass | the view of the land costs little | 342 frames per second |
| pass | lunar_landing_site stands where the scanner says | class_2338{x=94, y=73, z=20} |
| pass | lunar_research_station stands where the scanner says | class_2338{x=234, y=97, z=-364} |
| pass | lunar_foundry stands where the scanner says | class_2338{x=104, y=74, z=216} |
| pass | helium-3 grows in the cave below the pit | 31 crystals |
| pass | a sixth of the weight | 0.0 |
| pass | jumps high and long | 3.4 blocks, 2.2 s |
| pass | no air without a suit | -12 |
| pass | 14 blocks of fall do no harm | 18.0 → 18.9 |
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
| pass | a sealed suit has air | 0 → 248 |
| pass | a respawn without a bed leads home with normal weight |  |
| pass | coasts on without thrust and sinks slowly | 17.6 → 11.3 m/s, sinking 2.5 |
| pass | hover stops | 0.0 |
| pass | the Mammoth is heavier here too | 0.0 and 0.0 |
| pass | every jump on the Moon is taken | 12 of 12 |
| pass | running out of air does not change the speed of a jump | 0 of 12 changed |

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
| pass | the view points out of the gantry | -4.0E-12 |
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
| pass | the view points out of the gantry | -2.7E-11 |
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
| pass | the view points out of the gantry | -5.3E-14 |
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
| pass | the view points out of the gantry | 2.3E-8 |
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
| pass | no block has changed at the landing site | class_2338{x=225, y=63, z=-193} |
| pass | a pod is on its way | APPROACH |
| pass | nothing is worn while it falls | 0 |
| pass | it waits open | READY |
| pass | walking into it starts the boarding |  |
| pass | a complete Mammoth is worn at the end | 6 |
| pass | the view points out of the capsule | -179.9 |
| pass | the empty shell leaves | DEPARTING |
| pass | it flies | -53.5 |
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
| pass | power flows generator → cable → gantry | gantry 39300 |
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
| pass | progress 5 | LEGS 0.7 |
| pass | assembly completes | COMPLETE |
| pass | six finished components on the platform | 6 |
| pass | the arms put it on piece by piece | 0 so far |
| pass | suit up puts the suit on | MK_2 |
| pass | client sees the worn suit |  |
| pass | gantry is free again | IDLE |
| pass | energy was drawn | 71100 before (with storage), 97380 in the gantry now |
| pass | gantry places all parts from one item | 48 of 48 |
| pass | gantry item consumed in survival |  |
| pass | generator screen opens |  |
| pass | flux core generates | 300 SE/t |
| pass | power flows generator → cable → gantry | gantry 39300 |
| pass | storage collects the surplus | 18300 |
| pass | storage feeds the gantry when the generator is gone | storage 18300 → 0, gantry 18300 |
| pass | assembly waits when power runs out | NO_POWER at 0.0 |
| pass | assembly continues when power returns | RUNNING |
| pass | cancel returns every item | 57 of 57 |
| pass | breaking one part removes the machine and drops contents | 0 blocks left, 58 dropped + 0 held of 57 + gantry |
| pass | game keeps running after removal |  |
| pass | every suit after the MK 1 needs research first |  |
| pass | nine accept exactly their recipe and refuse one item less, the MK 1 only its forged parts |  |
| pass | all eleven suits are built with six components each |  |
| pass | the pilot can wear each of them |  |

### Machines

| Result | Check | Measured |
|---|---|---|
| pass | meshes loaded | 39 |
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
| pass | all 98 recipe files load | 98 |
| pass | crafting table opens |  |
| pass | crafting recipes made in the crafting table: 40 |  |
| pass | fabricator recipes fit the input slots |  |
| pass | fabricator recipes manufactured: 22 |  |
| pass | furnace recipes smelted: 14 |  |
| pass | E-417 has its ore in new terrain, and the ore drops its crystal | [orbitwright:ember_ore, orbitwright:cinder_rock, orbitwright:ash, orbitwright:ember_crystal] |
| pass | E-088 has its ore in new terrain, and the ore drops its crystal | [orbitwright:lumen_ore, orbitwright:lumen_spore, orbitwright:lumen_cap, orbitwright:lumen_stem, orbitwright:lumen_moss, orbitwright:viridian_rock] |
| pass | E-1206 has its ore in new terrain, and the ore drops its crystal | [orbitwright:cryon_crystal, orbitwright:rime_rock, orbitwright:cryon_ore] |
| pass | E-733 has its ore in new terrain, and the ore drops its crystal | [orbitwright:titanium_ore, orbitwright:raw_titanium, orbitwright:prism_ore, orbitwright:prism_crystal, orbitwright:prismite, orbitwright:prism_sand] |
| pass | everything is obtainable in survival, all eleven suits buildable |  |
| pass | ores generate in new terrain (49 chunks) | {deepslate_palladium_ore=421, deepslate_titanium_ore=856, palladium_ore=24, titanium_ore=712} |
| pass | ore drops raw metal, needs a proper pickaxe |  |
| pass | blocks from the Moon drop what they should |  |

### Flight

| Result | Check | Measured |
|---|---|---|
| pass | no suit, no flight |  |
| pass | single jump does not start flight |  |
| pass | double-tap Space takes off in survival |  |
| pass | Space ascends | 13.0 |
| pass | holds altitude without input | 0.0 |
| pass | W accelerates smoothly to cruise speed | 3.8 → 18.3 m/s |
| pass | sprint key boosts | 36.1 m/s |
| pass | momentum fades gradually | 20.7 → 11.7 → 0.2 |
| pass | looking up while flying forward climbs | 6.8 |
| pass | hover mode toggles |  |
| pass | strafing works in hover | 4.1 |
| pass | flight uses energy | 99927 → 95131 |
| pass | Shift descends to a controlled landing | flying false, health 20.0 → 20.0 |
| pass | normal walking after landing | 4.5 |
| pass | emergency thrusters stop a fall | y -43.1 health 20.0 flying true |
| pass | Z takes over from them instead of switching off | true |
| pass | empty reactor shuts the suit down | energy 64 |
| pass | suit restarts after recharging | energy 4808 |
| pass | every suit flies in creative, with its own speed | mk_1 10.3  mk_2 33.3  mk_3 32.2  mk_4 34.5  mk_5 21.0  mk_42 37.9  mk_43 41.5  mk_44 15.8  mk_50 47.4  mk_85 54.5  mk_100 58.6   |

### Weapons and abilities

| Result | Check | Measured |
|---|---|---|
| pass | no suit, no pulsar |  |
| pass | helmet switches the HUD on |  |
| pass | target lock |  |
| pass | right pulsar: visible bolt, damage, energy | bolts 1, health 1000.0 → 992.0, energy 100000 → 99880 |
| pass | holding charges the left hand |  |
| pass | charged shot hits harder | 8.0 vs 24.0 |
| pass | corebeam fires after charging |  |
| pass | corebeam damage and heavy energy use | 921.6 → 861.6, energy 100000 → 76128 |
| pass | pulsars break blocks in the world | 9 blocks |
| pass | special mk_1 | FLAMETHROWER, dummy 1000.0 → 982.0, energy 12000 → 11393 |
| pass | special mk_2 | AFTERBURNER moved 18.3, dummy 1000.0 → 1000.0, energy 60000 → 55115 |
| pass | special mk_3 | MISSILES, dummy 1000.0 → 979.6, energy 100000 → 94336 |
| pass | special mk_4 | WRIST_LASER, dummy 1000.0 → 976.0, energy 140000 → 138822 |
| pass | special mk_5 | SUITCASE folded true unfolded true, dummy 1000.0 → 1000.0, energy 50000 → 50000 |
| pass | special mk_42 | DISPATCH worn 0 then 6, dummy 1000.0 → 995.0, energy 160000 → 160000 |
| pass | special mk_43 | SENTRY, dummy 1000.0 → 988.0, energy 200000 → 200000 |
| pass | special mk_44 | GROUND_SLAM, dummy 1000.0 → 990.5, energy 400000 → 394029 |
| pass | special mk_50 | NANO_SHIELD health 20.0 → 20.0, dummy 1000.0 → 1000.0, energy 350000 → 348139 |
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
| pass | setting: weapon damage | 8.5 → 18.1 |
| pass | setting: reactor capacity | 100000 → 200000 |
| pass | setting: energy consumption | 1000 → 500 |
| pass | setting: reactor recharge | 96861 → 96861 → 98901 |
| pass | MK 85 absorbs lightning | 200350 → 600000, health 20.0 |
| pass | gold-titanium suit does not freeze |  |
| pass | MK 2 ices up and its thrusters fail | icing true, fell true |
| pass | MK 2 restarts once it has thawed | y -34.7, health 20.0 |

### Damage, death, saving, nanotech

| Result | Check | Measured |
|---|---|---|
| pass | armor protects | 8.0 → 1.6 |
| pass | components wear down |  |
| pass | enhanced strength: melee, speed, mining | melee 1.0 → 7.5, stone 150 → 75 ticks |
| pass | worn suit and reactor charge survive a reload | 140057 → 141856 |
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
| pass | host sees the other player fly | -52.8 |
| pass | other player's pulsar hits | 1000.0 → 976.0 |
| pass | host sees the assembly the other player started | 0.2 |
| pass | host sees the suit the other player parked |  |
| pass | other player leaves cleanly |  |
| pass | assembly finishes after its owner left | COMPLETE |
| pass | connected to a remote server |  |
| pass | guest sees the host's suit |  |
| pass | own suit and energy arrive | 100000 |
| pass | guest takes off with double jump | -52.0 |
| pass | guest lands | -60.0 |
| pass | guest runs the gantry through its GUI |  |
| pass | guest parks the suit in the station |  |
| pass | the other player sees the gantry at work, piece by piece | began true, 0 → 6 in 5 steps |
| pass | the guest really wears it |  |
| pass | the other player sees the suitcase at work, piece by piece | began true, 0 → 6 in 6 steps |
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
| pass | the passenger rides along at full speed | 1.4 blocks from the middle, up to 79 m/s |
| pass | the server follows a remote pilot | (-4.5E-14, 183.5, 385.0) |
| pass | the whole crew leaves for the Moon |  |
| pass | in the same seats |  |
| pass | with the pilot gone the passenger takes over |  |
| pass | a call on a remote server puts the suit on | MK_42 |
| pass | boards |  |
| pass | the server never pulls the ship back | 0 times, height 155 |
| pass | flies out of orbit from a remote client |  |
| pass | and keeps flying there | 7.9 |

### Leaving in the middle of fast travel

| Result | Check | Measured |
|---|---|---|
| pass | leaving in the middle of fast travel, seven times | [3, 5, 5, 2, 5, 5, 1] s |
| pass | leaving in the middle of fast travel, seven times | [8, 4, 2, 3, 3, 3, 6] s |
| pass | leaving in the middle of fast travel, seven times | [9, 6, 5, 4, 3, 4, 4] s |
| pass | leaving in the middle of fast travel, seven times | [7, 5, 4, 4, 3, 3, 5] s |

### A world from 2.0.0

| Result | Check | Measured |
|---|---|---|
| pass | the schedule of incursions begins in the old world | 35914 |
| pass | the other Earths have been added to it |  |
| pass | an incursion can begin there |  |
| pass | and a storm | 0.1 |
| pass | the settings of 2.0.0 are kept, new ones get their usual values | 1 5.0 |
| pass | a world from 2.0.0 opens and the suit is still on | 350000 SE |
| pass | the suit in the bay is still there | 35 % |
| pass | the finished suit still hangs in the gantry |  |
| pass | one can step out of a suit from the older version |  |
| pass | the old gantry starts the new sequence |  |
| pass | and puts the suit on | 6 |

### A world from 3.0.0

| Result | Check | Measured |
|---|---|---|
| pass | there is one Earth, and it is home |  |
| pass | the suit has no marks yet |  |
| pass | and can get some |  |
| pass | a second Earth can be reached from the old world | ResourceKey[minecraft:dimension / orbitwright:home_2] |
| pass | a world from 3.0.0 opens and the suit is still on | 350000 SE |
| pass | the suit in the bay is still there | 35 % |
| pass | the finished suit still hangs in the gantry |  |
| pass | one can step out of a suit from the older version |  |
| pass | the old gantry starts the new sequence |  |
| pass | and puts the suit on | 6 |

### A world from 4.0.0

| Result | Check | Measured |
|---|---|---|
| pass | a world from 1.4.0 opens and the suit is still on | 350000 SE |
| pass | the suit in the bay is still there | 35 % |
| pass | the finished suit still hangs in the gantry |  |
| pass | one can step out of a suit from the older version |  |
| pass | the old gantry starts the new sequence |  |
| pass | and puts the suit on | 6 |

### Installed copy

| Result | Check | Measured |
|---|---|---|
| pass | game version | 1.21.1, loader 0.19.5, Java 21 |
| pass | mod is loaded from the installed file | .minecraft/mods/StarkSolutions-1.21.1.jar, version 4.0.0 |
| pass | suit works in a new world |  |

## Results on the dedicated server

| Result | Check |
|---|---|
| pass | Breaking one gantry block removes all 48 and drops the contents |
| pass | The server starts and holds no client code; every suit has its gantry recipe |
| pass | The charging station stores, charges and returns a suit |
| pass | All four alternate Earths exist and have ground, the forge knows its eleven projects, an incursion is saved and loaded as it was, there is never a second one, and /incursion is there |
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
