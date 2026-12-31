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
	// ---- client
	public Hud hud = new Hud();
	public Graphics graphics = new Graphics();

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

	private void sanitize() {
		if (hud == null) hud = new Hud();
		if (graphics == null) graphics = new Graphics();
		graphics.horizon = MathHelper.clamp(graphics.horizon, 0, 3);
		graphics.shaders = MathHelper.clamp(graphics.shaders, 0, 3);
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
