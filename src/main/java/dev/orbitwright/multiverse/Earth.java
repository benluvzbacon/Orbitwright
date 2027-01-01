package dev.orbitwright.multiverse;

import dev.orbitwright.Orbitwright;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.text.Text;
import net.minecraft.util.StringIdentifiable;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/**
 * The Earths the mod knows: the one the players started on and its neighbours. Every neighbour is a world of its own with its own land,
 * air, weather and light; the colours here are what it looks like from outside, in the sky of another Earth.
 */
public enum Earth implements StringIdentifiable {
	HOME("home", "E-001", 0, 0x4C7A3C, 0xB9A56C, 0x1B4A86, 0xF2F6FA, 0x78B4FF, 0xFFC27A, .62f, .50f, 0),
	/** Oceans of lava under a sky of ash. */
	CINDER("cinder", "E-417", 46.2, 0x2C2321, 0x6A3A26, 0xFF5A14, 0x6E5A50, 0xFF7A30, 0xFF6A1E, .55f, .42f, 1),
	/** Islands that float over a warm sea, grown over with things that glow. */
	VIRIDIA("viridia", "E-088", 71.8, 0x1F7A5A, 0x7FC24A, 0x0E6E78, 0xDFFBEF, 0x4CF0B4, 0x7CFFD0, .50f, .56f, .8f),
	/** Frozen down to the sea floor, in a twilight that never ends. */
	RIME("rime", "E-1206", 58.4, 0xCFE2F2, 0x8FB0D4, 0x3A5E98, 0xF6FAFF, 0xA8C8FF, 0x9AB4FF, .70f, .38f, .1f),
	/** A desert of coloured glass whose mountains have come loose. */
	PRISMA("prisma", "E-733", 93.5, 0xC98AB8, 0x6E4A9C, 0x4A2A78, 0xFFE4FA, 0xE08CFF, 0xFF8CF0, .58f, .30f, .5f);

	public static final Earth[] ALL = values();
	/** Radius of any Earth in kilometres. */
	public static final double RADIUS = 6371;

	public final String key, designation;
	/** How far away it usually is, in million kilometres. */
	public final double distance;
	/** Lowland, highland, sea, clouds, the glow of its air; the colour of its lightning and of the cracks it opens. */
	public final int land, high, sea, cloud, air, rift;
	/** Part of the globe that is sea, part under clouds, light the sea gives off by itself. */
	public final float water, clouds, glow;
	private final RegistryKey<World> world;

	Earth(String key, String designation, double distance, int land, int high, int sea, int cloud, int air, int rift, float water, float clouds, float glow) {
		this.key = key;
		this.designation = designation;
		this.distance = distance;
		this.land = land;
		this.high = high;
		this.sea = sea;
		this.cloud = cloud;
		this.air = air;
		this.rift = rift;
		this.water = water;
		this.clouds = clouds;
		this.glow = glow;
		world = key.equals("home") ? null : RegistryKey.of(RegistryKeys.WORLD, Orbitwright.id("earth_" + key));
	}

	public RegistryKey<World> world() {
		return this == HOME ? Homes.key() : world;
	}

	/** Million kilometres are the unit it drifts in; the same on server and client. */
	public double distanceAt(long time) {
		return distance * 1e6 * (1 + .04 * Math.sin(time / 9000.0 + ordinal() * 1.7));
	}

	public boolean alternate() {
		return this != HOME;
	}

	public Text title() {
		return Text.translatable("earth.orbitwright." + key);
	}

	/** Which Earth is this world? Null for the Nether, the End, the Moon and everything else. */
	@Nullable
	public static Earth of(RegistryKey<World> world) {
		for (Earth e : ALL) if (e.world() == world) return e;
		return null;
	}

	@Nullable
	public static Earth byKey(String key) {
		for (Earth e : ALL) if (e.key.equals(key)) return e;
		return null;
	}

	@Override
	public String asString() {
		return key;
	}
}
