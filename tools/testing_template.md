# Test report

Tested jar: `Orbitwright-1.21.1.jar`, {{SIZE}}, SHA-256 `{{SHA}}`

**In the game client: {{OK}} checks passed, {{BAD}} failed. On a headless dedicated server: {{SERVER_OK}} of {{SERVER_ALL}} passed.**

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

{{CLIENT}}
## Results on the dedicated server

| Result | Check |
|---|---|
{{SERVER}}
