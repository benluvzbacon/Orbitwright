# Orbitwright

**Build a powered suit from scrap. End up on the Moon.**

A free Fabric mod for Minecraft: Java Edition 1.21.1. You start with bare hands and a quest book. You hammer your first suit together from scrap metal, build a workshop whose machine arms make nine better ones, and fly them: over land that reaches to the horizon, up into orbit, and on to the Moon.

![Orbitwright](docs/banner.jpg)

**[Download the latest version](../../releases/latest)** · [Install](#install) · [Controls](#controls) · [Survival guide](#survival-guide)

## What is in it

- **Ten suits**, MK 1 to MK 85. Each has its own speed, reactor and special: flamethrower, missiles, laser, sentry guns, nano shield, energy blade and more.
- **A quest book** with 80 quests in 8 chapters. It tells you what to do next, shows every recipe and hands out rewards. Press O.
- **Machines that you can watch at work.** The gantry builds a suit piece by piece and then puts it on you.
- **Jim**, an assistant you talk to in the chat. Write `Jim call mk 42` and the suit comes flying, even while you fall.
- **The Mammoth**, a giant suit that is dropped from orbit.
- **The Peregrine**, a starfighter with four cannons and room for five.
- **Space without a loading screen**: climb until the Earth is round, then fly on to a Moon with low gravity, caves, old landing sites and helium-3.
- **Land up to 16 km away**, soft shadows and volumetric clouds, all built in. No shader pack needed.
- Works in single-player and on servers.

| | |
|---|---|
| ![The quest book](docs/book.jpg) | ![The gantry puts a suit on](docs/workshop.jpg) |
| ![Flying over distant land](docs/flight.jpg) | ![The Peregrine](docs/starfighter.jpg) |
| ![Its cannons at dusk](docs/guns.jpg) | ![Low over the Moon](docs/moon.jpg) |

## Install

| Needs | Version |
|---|---|
| Minecraft: Java Edition | 1.21.1 exactly |
| [Fabric Loader](https://fabricmc.net/use/installer/) | 0.15.11 or newer (tested with 0.19.5) |
| [Fabric API](https://modrinth.com/mod/fabric-api/versions?g=1.21.1) | 0.116.17+1.21.1 or newer for 1.21.1 |
| Java | 21 (the Minecraft launcher brings its own) |

1. Run the Fabric installer and pick Minecraft version **1.21.1**.
2. Download `Orbitwright-1.21.1.jar` from the [latest release](../../releases/latest) and Fabric API for 1.21.1.
3. Put both files into the `mods` folder. On Windows, press Win+R and enter `%APPDATA%\.minecraft\mods`. If the folder is missing, create it.
4. Start the `fabric-loader-…-1.21.1` profile in the launcher.
5. In your world, press **O** for the quest book.

On a server, both jars go into the server's `mods` folder, and every player needs them too.

## Controls

All keys can be changed under Options > Controls > Orbitwright.

| Key | Action |
|---|---|
| Space twice, or Z | Take off (Z also switches flight off) |
| Space / Shift | Climb / descend; touching the ground while descending lands |
| W A S D + mouse | Fly where you look |
| Ctrl (sprint) | Boost |
| H | Hover |
| R / V | Right / left pulsar; hold to charge |
| B (hold) | Corebeam |
| Y | The suit's special |
| G | Lock or release a target |
| N | Open the faceplate; on nanotech suits, store the suit in its housing |
| U | Step out and leave the suit standing |
| J | Recall your suit (MK 42 and later) |
| K | Suit bay: put components on or take them off, open settings |
| O | Quest book |

## The quest book

Every player gets the book on the first visit to a world. Press **O** to open it at any time, even if you have lost the item.

- The map shows the quests of a chapter and a good order to do them in. Nothing is locked, so you can go your own way. Drag to move the map, scroll to zoom.
- Click a quest to read what to do. Click an item in it to see how it is made, and click its ingredients to go on from there.
- Quests notice by themselves when you have done something. Come back to the book to collect the reward.
- **Track** keeps a quest on the screen while you play. You can switch that and the messages off in the settings.
- On a server, everyone has their own progress.

| Chapter | About |
|---|---|
| First Steps | From bare hands to your first flux core |
| Built From Scrap | Hammer the MK 1 together |
| Power and Machines | Generators, cables and everything they feed |
| The Workshop | Research a suit and let the gantry build it |
| Flight School | What a suit can do, one key at a time |
| Every Suit | From the MK 4 to the MK 85 |
| Suit Gallery and Jim | Store your suits and have them come when you call |
| Space and the Moon | Leave the planet |

## Survival guide

1. **Ores.** Titanium generates between Y -48 and 56, palladium between Y -64 and 20. Both need an iron pickaxe.
2. **First reactor.** Copper, redstone and one palladium ingot make a Miniature Flux Core.
3. **First machines.** Craft the Flux Core Generator (a reactor goes inside), Power Cables, and the Assembly Gantry. The Energy Storage Unit is optional but keeps the gantry supplied.
4. **MK 1.** Forged by hand from 52 scrap metal (18 iron) and a second Miniature Flux Core. It needs no gantry, no power and no research, so you can also make it before step 3.
5. **Better suits.** Craft Research Data Chips and research the next suit at the Research Computer. The Suit Component Fabricator prints the high-tech parts: circuits, pulsar emitters, thrusters, flux cores, quantum processors, nanites.
6. **Upkeep.** The Suit Charging Station holds and recharges a suit. The Advanced Assembly Table repairs components and installs upgrades.

### Forging the MK 1

1. Craft a **Forging Hammer** (5 iron ingots, 2 sticks) and hit any anvil with it. The anvil becomes a forge.
2. Get **Scrap Metal**: raw iron gives 3, an iron ingot with a cobblestone 3, a bucket 9, a minecart 15. Chests in mineshafts, dungeons and weaponsmiths have some, too.
3. Look at the anvil. A label shows the next part and what it needs. Sneak and use the hammer to pick another part.
4. Use the hammer (right click) to load the metal, then again to work the bellows until it glows.
5. Strike with a left click, and aim for the bright spot. A blow right on it counts in full, one beside it less than half. The metal cools while you work; sneak and use the hammer to heat it up again.

| Part | Scrap metal | Also |
|---|---|---|
| Helmet | 6 | 1 leather |
| Chestplate | 12 | 1 Miniature Flux Core, 2 leather |
| Each arm | 8 | 2 redstone; the left one also a flint and steel |
| Each leg | 9 | 1 piston |

A part takes about ten good blows, the chestplate fifteen. Half-finished work stays on the anvil when you leave. Carry all six parts to a gantry and press **Mount suit** to have its arms put the suit on, or put the parts on yourself.

### Calling a suit

1. Craft an **Armor Bay**. It needs a space three blocks high and power from a cable, a generator or an Energy Storage Unit. Wear a suit and use the bay to put it away; the bay charges and repairs it. Bays next to each other join into one wall.
2. Craft a **JIM Earpiece** and carry it.
3. Write into the chat: `Jim call mk 3`

| Write | What happens |
|---|---|
| `Jim call mk 42` | The suit comes. `mark 42`, `42`, `Mammoth` or a name from an anvil work, too |
| `Jim call any suit` | Sends the best one that is ready |
| `Jim send it back` | The suit you wear, or one that stands near you, flies back to its bay |
| `Jim open up` | You step out and the suit stays standing |
| `Jim status` | Lists your suits with charge, condition and distance |

Half of the time the whole suit lands in front of you and opens, and you step in. The other half its parts fly at you one at a time. If there is no room to land, the parts come. If you are falling, the suit catches you.

Only you can call your suits, from any world. Your message to Jim is not shown to other players. Using the earpiece opens a list of your suits. The Mammoth does not fit into a bay; Jim calls it from orbit if you carry the Orbital Uplink.

### Leaving a suit standing

Land and press **U**, use **Step out** in the suit bay (K), or write `Jim open up`. You need room behind you and a suit with at least its chest and both legs.

- Use the suit to climb back in. Sneak and use it to pack it up into your bag.
- It keeps the charge it had and gains none. To charge it, put it into an Armor Bay or a charging station.
- Only you can open it. Blows, explosions and fire do nothing to it, and it is saved with the world.
- Jim lists it, sends it to a free bay, and brings it when you call it from further away.
- The Mammoth can be left standing, too.

### Using the gantry

Place it on a flat area 5 blocks wide, 3 deep and 5 high, connect power, and right-click it. Pick a suit, put in the listed parts and press Start. The arms build the helmet, then the chest with its reactor, the arms and the legs. The real component appears on the platform after each stage. You can pause or cancel; cancelling returns the parts of unfinished stages and hands over finished components. The job is saved with the world and continues after a reload. When it is done, press Suit Up to wear it or Collect to take the pieces.

### Suiting up

Press Suit Up and your character steps onto the platform. The arms fetch each piece, bring it to the right place and lock it on. Every piece protects you from the moment it is attached.

- The **MK 1** is bolted on with sparks and steam. From the **MK 2** on, robot arms and spinning rings put the suit on while you stretch out your arms. Each newer suit is faster.
- Hold Space to skip the rest, hold Shift to stop. After stopping, the missing pieces stay in the gantry.
- If something hits you, the rest of the suit closes at once. If you leave the game halfway, the suit is on when you come back.
- The camera moves around you during the sequence. To stay in first person, switch off **Suit-up camera** in the settings.

**MK 5.** Wear it and press Y: it folds into a suitcase. Put the case on the ground and use it, and you bend down, lift it to your chest and it unfolds around you. Sneak and use it to pick it up again. In the air you can open it straight from your hand.

**MK 44, the Mammoth.** Research it, then make an Orbital Uplink in the Suit Component Fabricator. Use it under open sky, pick a landing site on the map and press Deploy. The pod lands on level ground within 40 blocks, does not damage any blocks, and opens. Walk up and use it to get in. When you are wearing it, use the uplink again to send it back up, where it is repaired and charged. You can still build one at the gantry.

| Generator core | Output |
|---|---|
| Miniature Flux Core | 30 SE/t |
| Palladium Reactor Core | 120 SE/t, worn out after an hour of generating |
| Flux Core | 300 SE/t |
| Exotic Matter Core | 800 SE/t |
| Helium-3 Fusion Core | 2,400 SE/t |

## The suits

Speeds were measured in the game after 1.3 seconds of boost from a standstill, without upgrades. Top speed is a little higher.

| Suit | Reactor | Measured speed | Special (Y) |
|---|---|---|---|
| MK 1 | 12k SE | 17 m/s | Flamethrower. No pulsars, no HUD, only a power gauge |
| MK 2 | 60k | 33 m/s | Afterburner. Ices up at great height |
| MK 3 | 100k | 32 m/s | Micro missiles |
| MK 4 | 140k | 35 m/s | Wrist laser |
| MK 5 | 50k | 21 m/s | Folds into a suitcase you can carry and put down |
| MK 42 | 120k | 38 m/s | Sends its sections away; they come back on J |
| MK 43 | 200k | 42 m/s | Sentry guns |
| MK 44 Mammoth | 400k | 5 to 8 m/s, builds up slowly | Ground slam. A machine three blocks tall around you, far stronger punches |
| MK 50 | 350k | 47 m/s | Nano shield. Nanotech, repairs itself |
| MK 85 | 600k | 55 m/s | Energy blade. Nanotech, repairs itself, absorbs lightning |

Each suit has six separate components. You can wear them one at a time and mix them. A worn-out component stays on but stops working until it is repaired.

## Going to space

Space is the top of the Overworld. There is no portal and no loading screen: take off and keep climbing.

Up to Y 500 the world looks flat, with your real land all the way to the horizon. Above that the Earth starts to curve.

| Height | What happens |
|---|---|
| Up to Y 500 | Flat land to the horizon. It shows the real hills, seas and biomes around you, including places you have not visited yet |
| Y 500 to 900 | The horizon starts to bend, the sky goes dark and stars appear |
| Y 1000 | Orbit. The Earth fills the view below you, with the Sun, the Moon and the Milky Way around it |

- **Energy.** A MK 3 gets there in about half a minute of boost and uses roughly a third of its energy. The MK 2 ices up long before.
- **Air.** You need a complete, closed and powered suit. With the faceplate open, a missing component, no power, the MK 1 or no suit at all, your air runs out and the vacuum hurts you. Creative mode is safe.
- **Weight.** Without thrusters you float and sink very slowly. A suit in flight keeps drifting when you let go of the keys; hover (H) stops it.
- **Day and night.** The Sun lights the Earth from the side where it really is at that time of day. At night you fly over the dark side.
- **Coming back.** Fly down. At high speed the air around the suit glows. The planet becomes land again where you left it.

In a superflat world the land below is one plain, and the rest of the planet is made up. The Nether and the End have no space.

## The Peregrine Starfighter

Craft it from gold-titanium plates, glass, two flight thrusters, a flux core, two heavy servos and a Research Computer. Use the item on open, level ground (14 blocks wide, 8 long) to set it down. Walk up and use it to climb in; the first one aboard flies, four more can ride along.

| Key | Action |
|---|---|
| Space / Shift | Climb / descend |
| W A S D + mouse | Fly where you look |
| Ctrl (sprint) | Full thrust |
| Left mouse button | Fire the four wing cannons |
| Shift on the ground | Climb out |
| Z | Bail out in flight |
| F5 | See the ship from outside |

**To the Moon.** Look up and hold W and Ctrl until you are above Y 1060. Aim at the marked Moon for two seconds and the ship leaves orbit. The computer keeps it on course, so just keep holding the keys. In the test the whole trip, from the grass to standing on the Moon, took 46 seconds.

- You need no suit aboard. There is air, and falls, walls and monsters cannot hurt the crew.
- The wings fold up for landing and open into a cross in flight.
- The ship needs no fuel. It brakes before it hits a wall and lands by itself when nobody flies it.
- Hit it five times to pack it up again.
- The Mammoth does not fit into the cockpit.

With Sodium, Iris or Distant Horizons installed, some of the picture may look different; they were not tested. With an Iris shader pack switched on, the mod leaves the light to that pack, and with Distant Horizons it leaves the land on the Earth to that mod.

## The Moon

**Getting there.** The fastest way is [the Peregrine](#the-peregrine-starfighter). A suit can do it too: climb to Y 1060 or higher in a sealed suit. Your display marks the Moon. Aim at it and hold W and Ctrl for three seconds, until the burn is complete. Then follow the rings. The trip takes about 40 seconds with a MK 43. The Earth shrinks behind you and the Moon grows until you are over its surface.

**Getting back.** Climb above Y 700 on the Moon, turn towards the Earth and fly on. You come out in orbit above the place where you left.

**On the ground**

- Gravity is about a sixth. You jump more than three blocks high and can fall 14 blocks without harm. The Mammoth is heavier.
- There is no air to hold a suit up. Without thrust you coast on and slowly sink. Hover (H) still holds you.
- There is no air to breathe either. A **Life Support Unit** gives air within 12 blocks, so you can take the suit off and build a base. A bed inside that range sets your respawn point; you cannot sleep there, because the Sun never sets.
- The suit's display shows the way to the nearest sites and caves.

| What to look for | What you find |
|---|---|
| Landing sites | Old landers with a rover and a chest |
| Abandoned research stations | Broken modules, supplies |
| Orbitwright facilities | A hangar with machines, a greenhouse, air to breathe |
| Pits | Wide shafts that lead into big caves with helium-3 crystals |
| In the rock | Titanium, iron, gold, ice and a few diamonds |

Helium-3 goes into the **Helium-3 Fusion Core**, the strongest generator core (2,400 SE/t).

## Settings

Press K and choose Settings, or edit `config/orbitwright.json`.

- **Gameplay** (decided by the server): flight speed and acceleration, pulsar damage, energy consumption, reactor capacity and recharge, ability cooldowns, suit durability, assembly time, whether weapons break blocks, whether research is required, the height where space begins, whether the vacuum is deadly.
- **HUD** (each player): quest messages and the tracked quest, visible or not, target boxes, crosshair, helmet frame, scale, opacity, position, the suit-up camera, camera shake, Jim's voice and the loudness of engines and machines.
- **Picture** (each player): distant land (off, 4, 8 or 16 km), light and water (off, low, high, ultra), shadows, volumetric clouds, glow, brightness, and whether to show space and the planet. If the game runs too slowly, lower **Light and water** first.

To try a suit at once in a creative world, type `/orbitwright suit @s mk_85`.

Commands for operators: `/orbitwright suit <player> <suit>`, `/orbitwright unlock <player> <suit|all>`, `/orbitwright lock <player>`, `/orbitwright charge <player>`, `/orbitwright quests <player> reset`, `/orbitwright quests <player> complete <quest|all>`, `/orbitwright config reload`.

## Building from source

```powershell
.\gradlew.bat clean build
```

The jar appears at `build/libs/Orbitwright-1.21.1.jar`. You need a Java 21 JDK and about 2 GB of free disk space for Gradle's downloads. To put those downloads on another drive, set `GRADLE_USER_HOME` first, for example `$env:GRADLE_USER_HOME = "D:\gradle"`.

If Gradle stops with `PKIX path building failed`, something on the PC (often antivirus software) is inspecting HTTPS traffic. Make Java use the Windows certificate store, then run the build again:

```powershell
$env:JAVA_TOOL_OPTIONS = "-Djavax.net.ssl.trustStoreType=Windows-ROOT"
```

| Folder | Contents |
|---|---|
| `src/main` | Suits, energy, flight, machines, recipes, networking |
| `src/client` | Rendering, HUD, screens, input |
| `src/harness` | Scripted tests that play the real game client. Not in the release jar |
| `src/gametest` | Dedicated-server tests (`gradlew runGametest`). Not in the release jar |
| `tools` | Python scripts that generate models, textures, sounds and data files |

Test results and known limits are in [TESTING.md](TESTING.md).

## License and credits

The code is under the [MIT license](LICENSE). All models, textures, sounds and the trailer's music are made by the scripts in `tools/`. Nothing was taken from other mods or games.

NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.
