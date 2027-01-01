package dev.orbitwright.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.orbitwright.Orbitwright;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.util.math.MathHelper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Stored in config/orbitwright.json. Gameplay values are decided by the server; the HUD section is per client. */
public class OwConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static OwConfig instance = new OwConfig();
	/** Flight values sent by the server we are connected to (client side only); null when offline. */
	private static volatile FlightSync remote;

	// ---- gameplay (server)
	public double flightSpeed = 1.0;
	public double flightAcceleration = 1.0;
	public double pulsarDamage = 1.0;
	public double energyConsumption = 1.0;
	public double reactorCapacity = 1.0;
	public double reactorRecharge = 1.0;
	public double abilityCooldown = 1.0;
	public double suitDurability = 1.0;
	public double assemblyTime = 1.0;
	public boolean weaponsBreakBlocks = true;
	public boolean requireResearch = true;
	/** Height at which space begins, and whether it is deadly without a sealed suit. */
	public double spaceAltitude = 1000;
	public boolean vacuum = true;
	/** Whether this server computes the land beyond the render distance for its players. */
	public boolean distantLand = true;
	/** Whether players who are new to the mod start with the quest book. */
	public boolean giveQuestBook = true;
	public Incursions incursions = new Incursions();
	public Weather weather = new Weather();
	// ---- client
	public Hud hud = new Hud();
	public Graphics graphics = new Graphics();

	/** When other Earths come close, and what that does. */
	public static class Incursions {
		public boolean enabled = true;
		/** Chance of every single check in percent: 5 is one in twenty. */
		public double probability = 5;
		/** Minutes of active world time between two checks. */
		public double intervalMinutes = 30;
		/** Length of anomalies, instability, emergence, critical phase and the final one. All together about three hours. */
		public double[] phaseMinutes = {40, 45, 50, 38, 6};
		/** Every incursion takes this much more or less time. */
		public double variation = .2;
		/** Reality that is still this stable (percent) when the critical phase ends holds by itself. */
		public double holdsAt = 50;
		/** Stability that closing one fracture gives back. */
		public double sealGain = 2.5;
		/** Minutes the sky stays torn after two Earths have met. */
		public double aftermathMinutes = 30;
		/** Whether two Earths that meet exchange patches of bare ground; /incursion reset puts them back. */
		public boolean scars = true;
		/** Days until another Earth takes the place of one that is gone; 0 for never. */
		public double returnDays = 30;
	}

	/** Storms, tornadoes and lightning. */
	public static class Weather {
		/** Chance in percent that a full storm makes a tornado, every minute. */
		public double tornadoChance = 9;
		/** Force of the wind around it; 0 makes tornadoes harmless to watch. */
		public double tornadoStrength = 1;
		/** 0 nothing breaks, up to 1 only leaves, plants and snow, above that also glass, wood and cloth; also how much flying debris hurts. */
		public double tornadoDamage = 1;
		public boolean tornadoEntities = true;
		/** How fast suits ice up in the cold and thaw again; 0: never. */
		public double icing = 1;
		/** How often lightning strikes, 1 is normal. */
		public double lightning = 1;
	}

	/** How the world is drawn on this client. */
	public static class Graphics {
		/** Land beyond the render distance: 0 none, 1 up to 4 km, 2 up to 8 km, 3 up to 16 km. */
		public int horizon = 3;
		/** Light, shadows, water and air: 0 as the game does it, 1 low, 2 high, 3 ultra. */
		public int shaders = 2;
		public boolean shadows = true;
		public boolean clouds = true;
		public boolean bloom = true;
		public double exposure = 1.0;
		/** Steps through the clouds, and how far they reach: 0 low to 3 ultra. */
		public int cloudQuality = 2, cloudDistance = 2;
		/** Light shafts and haze: 0 none to 3 ultra. */
		public int volumetric = 2;
		/** 0 only the flash, 1 simple bolts, 2 branches, 3 with everything. */
		public int lightning = 2;
		/** Dust, debris, rain on the ground: 1 is normal. */
		public double particles = 1.0;
		public int tornado = 2;
		/** How strong the picture of an incursion gets, 0 to 1. */
		public double incursion = 1.0;
		public int celestial = 2;
		/** Lamps, thrusters and lightning light up what is near them; reflections on metal, glass and polished stone. 0 none to 3 ultra. */
		public int lighting = 2;

		/** All of it at once. @param level 0 low, 1 medium, 2 high, 3 ultra */
		public void apply(int level) {
			shaders = level == 0 ? 1 : Math.max(1, level);
			shadows = level > 0;
			clouds = true;
			bloom = level > 0;
			horizon = Math.min(3, level + 1);
			cloudQuality = cloudDistance = volumetric = celestial = lighting = level;
			lightning = Math.max(1, level);
			tornado = Math.max(1, level);
			particles = new double[]{.4, .7, 1, 1.5}[level];
			incursion = new double[]{.6, .8, 1, 1}[level];
		}

		/** Which of them it is at the moment, 4: none, somebody has made their own choice. */
		public int preset() {
			Graphics g = new Graphics();
			for (int i = 0; i < 4; i++) {
				g.apply(i);
				if (g.shaders == shaders && g.shadows == shadows && g.clouds == clouds && g.bloom == bloom && g.horizon == horizon && g.cloudQuality == cloudQuality && g.cloudDistance == cloudDistance && g.volumetric == volumetric
						&& g.celestial == celestial && g.lighting == lighting && g.lightning == lightning && g.tornado == tornado && Math.abs(g.particles - particles) < .01 && Math.abs(g.incursion - incursion) < .01) return i;
			}
			return 4;
		}
	}

	public static class Hud {
		public boolean visible = true;
		public boolean targetBoxes = true;
		public boolean customCrosshair = true;
		public boolean helmetFrame = true;
		public boolean metallicSheen = true;
		public boolean spaceView = true;
		/** The camera moves around the wearer while a suit goes on. */
		public boolean cinematicCamera = true;
		public boolean cameraShake = true;
		/** The next step of the quest book in the corner of the screen. */
		public boolean questTracker = true;
		/** JIM answers aloud, with the voice of the computer. */
		public boolean jimVoice = true;
		/** Loudness of what runs all the time: engines, reactors, the hum of space. */
		public double hum = 1.0;
		public double scale = 1.0;
		public double opacity = 0.9;
		public int offsetX = 0;
		public int offsetY = 0;
	}

	public record FlightSync(double speed, double acceleration, double space) { }

	public static OwConfig get() {
		return instance;
	}

	public static double flightSpeed() {
		FlightSync r = remote;
		return r != null ? r.speed() : instance.flightSpeed;
	}

	public static double flightAcceleration() {
		FlightSync r = remote;
		return r != null ? r.acceleration() : instance.flightAcceleration;
	}

	public static double spaceAltitude() {
		FlightSync r = remote;
		return r != null ? r.space() : instance.spaceAltitude;
	}

	public static void setRemote(FlightSync sync) {
		remote = sync;
	}

	private static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve("orbitwright.json");
	}

	public static void load() {
		Path file = path();
		if (Files.exists(file)) {
			try {
				OwConfig read = GSON.fromJson(Files.readString(file), OwConfig.class);
				if (read != null) instance = read;
			} catch (IOException | RuntimeException e) {
				Orbitwright.LOGGER.warn("Could not read {}, using defaults: {}", file, e.toString());
				instance = new OwConfig();
			}
		}
		instance.sanitize();
		save();
	}

	public static void save() {
		instance.sanitize();
		try {
			Files.createDirectories(path().getParent());
			Files.writeString(path(), GSON.toJson(instance));
		} catch (IOException e) {
			Orbitwright.LOGGER.warn("Could not save the config: {}", e.toString());
		}
	}

	private static double finite(double v, double min, double max, double usual) {
		return Double.isFinite(v) ? MathHelper.clamp(v, min, max) : usual;
	}

	private void sanitize() {
		if (hud == null) hud = new Hud();
		if (graphics == null) graphics = new Graphics();
		if (incursions == null) incursions = new Incursions();
		if (weather == null) weather = new Weather();
		Incursions i = incursions;
		i.probability = finite(i.probability, 0, 100, 5);
		i.intervalMinutes = finite(i.intervalMinutes, .05, 10080, 30);
		i.variation = finite(i.variation, 0, .9, .2);
		i.holdsAt = finite(i.holdsAt, 1, 100, 50);
		i.sealGain = finite(i.sealGain, 0, 100, 2.5);
		i.aftermathMinutes = finite(i.aftermathMinutes, 0, 1440, 30);
		i.returnDays = finite(i.returnDays, 0, 100000, 30);
		double[] usual = new Incursions().phaseMinutes;
		if (i.phaseMinutes == null || i.phaseMinutes.length != usual.length) i.phaseMinutes = usual;
		for (int k = 0; k < usual.length; k++) i.phaseMinutes[k] = finite(i.phaseMinutes[k], .1, 1440, usual[k]);
		weather.tornadoChance = finite(weather.tornadoChance, 0, 100, 9);
		weather.tornadoStrength = finite(weather.tornadoStrength, 0, 3, 1);
		weather.tornadoDamage = finite(weather.tornadoDamage, 0, 3, 1);
		weather.lightning = finite(weather.lightning, 0, 5, 1);
		weather.icing = finite(weather.icing, 0, 20, 1);
		graphics.horizon = MathHelper.clamp(graphics.horizon, 0, 3);
		graphics.shaders = MathHelper.clamp(graphics.shaders, 0, 3);
		graphics.cloudQuality = MathHelper.clamp(graphics.cloudQuality, 0, 3);
		graphics.cloudDistance = MathHelper.clamp(graphics.cloudDistance, 0, 3);
		graphics.volumetric = MathHelper.clamp(graphics.volumetric, 0, 3);
		graphics.lightning = MathHelper.clamp(graphics.lightning, 0, 3);
		graphics.tornado = MathHelper.clamp(graphics.tornado, 0, 3);
		graphics.celestial = MathHelper.clamp(graphics.celestial, 0, 3);
		graphics.lighting = MathHelper.clamp(graphics.lighting, 0, 3);
		graphics.particles = finite(graphics.particles, 0, 2, 1);
		graphics.incursion = finite(graphics.incursion, 0, 1, 1);
		graphics.exposure = MathHelper.clamp(graphics.exposure, 0.5, 2.0);
		flightSpeed = MathHelper.clamp(flightSpeed, 0.1, 3.0);
		flightAcceleration = MathHelper.clamp(flightAcceleration, 0.1, 5.0);
		pulsarDamage = MathHelper.clamp(pulsarDamage, 0.0, 10.0);
		energyConsumption = MathHelper.clamp(energyConsumption, 0.0, 10.0);
		reactorCapacity = MathHelper.clamp(reactorCapacity, 0.1, 10.0);
		reactorRecharge = MathHelper.clamp(reactorRecharge, 0.0, 10.0);
		abilityCooldown = MathHelper.clamp(abilityCooldown, 0.0, 10.0);
		suitDurability = MathHelper.clamp(suitDurability, 0.1, 10.0);
		assemblyTime = MathHelper.clamp(assemblyTime, 0.02, 10.0);
		spaceAltitude = MathHelper.clamp(spaceAltitude, 500, 5000);
		hud.hum = MathHelper.clamp(hud.hum, 0.0, 1.0);
		hud.scale = MathHelper.clamp(hud.scale, 0.5, 1.5);
		hud.opacity = MathHelper.clamp(hud.opacity, 0.1, 1.0);
		hud.offsetX = MathHelper.clamp(hud.offsetX, -200, 200);
		hud.offsetY = MathHelper.clamp(hud.offsetY, -200, 200);
	}
}
