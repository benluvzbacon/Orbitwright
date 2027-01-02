# Test report

Tested jar: `StarkSolutions-1.21.1.jar`, {{SIZE}}, SHA-256 `{{SHA}}`

**In the game client: {{OK}} checks passed, {{BAD}} failed. On a headless dedicated server: {{SERVER_OK}} of {{SERVER_ALL}} passed.**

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

{{CLIENT}}
## Results on the dedicated server

| Result | Check |
|---|---|
{{SERVER}}
