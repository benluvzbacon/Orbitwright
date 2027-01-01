package dev.orbitwright.client.space;

import dev.orbitwright.net.PlanetPayload;
import dev.orbitwright.space.Cosmos;
import dev.orbitwright.space.Noise;
import dev.orbitwright.space.PlanetMap;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.biome.Biome;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Paints the charts the server sent: the land below the pilot and all six faces. Alpha tells water, plains and mountains apart. */
public final class Planet {
	private static final int NEAR = PlanetMap.NEAR, GLOBE = PlanetMap.GLOBE, PLAIN = 140;
	@Nullable static Planet now, before;
	/** Number of the Earth it shows. */
	private static int home = 1;
	/** When the current map replaced the previous one. */
	static long since;

	final int x, z;
	/** Charted by the server, not made up. */
	final boolean real;
	final Tex land, globe;

	private Planet(int x, int z, NativeImage land, NativeImage globe, boolean real) {
		this.real = real;
		this.x = x;
		this.z = z;
		this.land = new Tex(land, false);
		this.globe = new Tex(globe, false);
	}

	private void close() {
		land.close();
		globe.close();
	}

	public static void accept(PlanetPayload map) {
		MinecraftClient mc = MinecraftClient.getInstance();
		ClientWorld world = mc.world;
		if (world == null) return;
		if (map.home() != home) forget();
		home = map.home();
		Registry<Biome> biomes = world.getRegistryManager().get(RegistryKeys.BIOME);
		CompletableFuture.supplyAsync(() -> paint(map, biomes), Util.getMainWorkerExecutor()).thenAcceptAsync(img -> {
			if (home == map.home() && mc.getNetworkHandler() != null && mc.getNetworkHandler().getRegistryManager().get(RegistryKeys.BIOME) == biomes) show(new Planet(map.x(), map.z(), img[0], img[1], true));
			else for (NativeImage i : img) i.close();                         // left that world meanwhile
		}, mc);
	}

	/** The chart of another Earth is of no use here. */
	static void on(int number) {
		if (number <= 0 || number == home) return;
		home = number;
		forget();
	}

	private static void show(Planet p) {
		if (before != null) before.close();
		before = now;
		now = p;
		since = System.currentTimeMillis();
	}

	public static void forget() {
		if (before != null) before.close();
		if (now != null) now.close();
		now = before = null;
	}

	/** A plausible planet for servers that do not send a map. */
	static void invent(double x, double z) {
		if (now != null) return;
		int cx = MathHelper.floor(x / 512) * 512, cz = MathHelper.floor(z / 512) * 512;
		int[] near = new int[NEAR * NEAR], far = new int[GLOBE * GLOBE];
		Vector3f d = new Vector3f();
		for (int i = 0; i < near.length; i++) {
			near[i] = invented(d.set(((i % NEAR + .5f) / NEAR - .5f) * PlanetMap.SPAN / Cosmos.EARTH, 1, ((i / NEAR + .5f) / NEAR - .5f) * PlanetMap.SPAN / Cosmos.EARTH), 0);
		}
		for (int i = 0; i < far.length; i++) far[i] = invented(Cosmos.cube(Cosmos.direction((i % GLOBE + .5f) / GLOBE, (i / GLOBE + .5f) / GLOBE, d)), 0);
		show(new Planet(cx, cz, SkyTextures.image(near, NEAR), SkyTextures.image(far, GLOBE), false));
	}

	/** Continents out of noise, for a point of the cube; {@code land} > 0 is the colour of its upper face and keeps the edges around it dry. */
	private static int invented(Vector3f d, int land) {
		float h = Noise.fbm(d.x * 1.5f + 2.3f, d.y * 1.5f, d.z * 1.5f, 7, 600), lat = Math.abs(d.z) / d.length(), wet = Noise.fbm(d.x * 2.4f, d.y * 2.4f + 5, d.z * 2.4f, 5, 620);
		if (land != 0) h += 1.1f * (1 - Cosmos.smooth(.05f, .9f, 1 - d.y));
		int c;
		float rough = 0;
		if (h < .03f) c = Planet.mix(0x2E6FB8, 0x123A78, Cosmos.smooth(.03f, -.12f, h));
		else if (land != 0 && 1 - d.y < .1f + .25f * wet) c = land;
		else {
			float hot = 1 - lat + wet * .1f;
			c = hot > .62f ? wet > .02f ? 0x3E7A2C : Planet.mix(0xD9C48A, 0x9A9A50, Cosmos.smooth(-.25f, .02f, wet)) : hot > .36f ? wet > -.1f ? 0x5C8A3C : 0x9AA55A : 0x5A6E4A;
			rough = Cosmos.smooth(.22f, .5f, h);
			c = mix(c, 0x8C8478, rough * .7f);
		}
		return ice(d, h < .03f ? c & 0xFFFFFF : alpha(c, rough));
	}

	private static int alpha(int rgb, float rough) {
		return PLAIN + Math.round((255 - PLAIN) * MathHelper.clamp(rough, 0, 1)) << 24 | rgb & 0xFFFFFF;
	}

	/** Both poles, in the middle of the northern and the southern face, are frozen. */
	private static int ice(Vector3f d, int c) {
		float lat = Math.abs(d.z) / d.length() + .07f * Noise.fbm(d.x * 5, d.y * 5, d.z * 5, 5, 640) - (c >>> 24 == 0 ? .035f : 0), k = Cosmos.smooth(.885f, .925f, lat);
		return k <= 0 ? c : alpha(mix(c, 0xF2F7FA, k), .1f);
	}

	// ------------------------------------------------------------------ colours

	private static NativeImage[] paint(PlanetPayload map, Registry<Biome> biomes) {
		byte[] cells = map.cells();
		List<Identifier> palette = map.palette();
		int n = palette.size();
		int[] base = new int[n];
		boolean[] water = new boolean[n];
		float[] rough = new float[n];
		for (int i = 0; i < n; i++) {
			Identifier id = palette.get(i);
			RegistryEntry<Biome> b = biomes.getEntry(RegistryKey.of(RegistryKeys.BIOME, id)).orElse(null);
			if (b == null) {
				base[i] = 0x79A44C;
				continue;
			}
			water[i] = b.isIn(BiomeTags.IS_OCEAN) || b.isIn(BiomeTags.IS_RIVER);
			rough[i] = b.isIn(BiomeTags.IS_MOUNTAIN) ? 1 : b.isIn(BiomeTags.IS_HILL) ? .8f : b.isIn(BiomeTags.IS_BADLANDS) ? .7f : b.isIn(BiomeTags.IS_FOREST) || b.isIn(BiomeTags.IS_TAIGA) || b.isIn(BiomeTags.IS_JUNGLE) ? .34f : .12f;
			base[i] = color(b, id.getPath());
		}
		int[] near = colors(cells, 0, NEAR, base, water, rough), far = colors(cells, NEAR * NEAR, GLOBE, base, water, rough);
		boolean single = map.flat() && n == 1;                                // a superflat world has no seas of its own
		Vector3f d = new Vector3f();
		for (int i = 0; i < far.length; i++) {
			Cosmos.cube(Cosmos.direction((i % GLOBE + .5f) / GLOBE, (i / GLOBE + .5f) / GLOBE, d));
			far[i] = single ? invented(d, near[0]) : ice(d, far[i]);
		}
		return new NativeImage[]{SkyTextures.image(near, NEAR), SkyTextures.image(far, GLOBE)};
	}

	private static int[] colors(byte[] cells, int from, int size, int[] base, boolean[] water, float[] rough) {
		int[] out = new int[size * size];
		int last = base.length - 1;
		for (int v = 0; v < size; v++) for (int u = 0; u < size; u++) {
			int c = Math.min(cells[from + v * size + u] & 255, last);
			float r = 0, g = 0, b = 0, h = 0, all = 0;
			int coast = 9;
			for (int dv = -2; dv <= 2; dv++) for (int du = -2; du <= 2; du++) {   // borders of biomes are soft, coasts are not
				int nu = u + du, nv = v + dv;
				if (nu < 0 || nv < 0 || nu >= size || nv >= size) continue;
				int o = Math.min(cells[from + nv * size + nu] & 255, last);
				if (water[o] != water[c]) {
					coast = Math.min(coast, Math.max(Math.abs(du), Math.abs(dv)));
					continue;
				}
				float w = 1f / (1 + du * du + dv * dv);
				r += w * (base[o] >> 16 & 255);
				g += w * (base[o] >> 8 & 255);
				b += w * (base[o] & 255);
				h += w * rough[o];
				all += w;
			}
			int rgb = (int) (r / all) << 16 | (int) (g / all) << 8 | (int) (b / all);
			if (water[c]) out[v * size + u] = coast <= 2 ? mix(rgb, 0x4FA3C4, coast == 1 ? .40f : .18f) : rgb;      // shallows
			else out[v * size + u] = alpha(rgb, h / all);
		}
		return out;
	}

	private static int color(RegistryEntry<Biome> b, String path) {
		Biome biome = b.value();
		boolean cold = biome.getTemperature() < .15f;
		if (b.isIn(BiomeTags.IS_OCEAN) || b.isIn(BiomeTags.IS_RIVER)) {
			int c = mix(biome.getWaterColor(), 0x10306E, b.isIn(BiomeTags.IS_DEEP_OCEAN) ? .72f : b.isIn(BiomeTags.IS_OCEAN) ? .5f : .15f);
			return path.contains("frozen") ? mix(c, 0xDCEBF5, .62f) : c;
		}
		if (path.contains("badlands")) return path.contains("wooded") ? 0xA0703A : 0xC0672F;
		if (path.contains("desert")) return 0xE2CF8F;
		if (path.contains("beach")) return cold ? 0xE6E9E4 : 0xE4D6A0;
		if (path.contains("ice_spikes")) return 0xC9E2F6;
		if (path.contains("stony") || path.contains("gravelly")) return 0x8E9092;
		if (path.contains("mushroom")) return 0x8C7A8A;
		if (path.contains("cherry")) return 0xE3A8C6;
		if (path.contains("dark_forest")) return 0x37601F;
		int c = biome.getGrassColorAt(0, 0);
		if (b.isIn(BiomeTags.IS_FOREST) || b.isIn(BiomeTags.IS_TAIGA) || b.isIn(BiomeTags.IS_JUNGLE) || path.contains("swamp")) c = mix(biome.getFoliageColor(), 0x16330C, .36f);
		else if (b.isIn(BiomeTags.IS_SAVANNA)) c = 0xB3A653;
		else c = mix(c, 0x4C7A2C, .25f);
		return cold ? mix(c, 0xF3F8FB, path.contains("taiga") || path.contains("grove") ? .68f : .92f) : c;
	}

	static int mix(int a, int b, float t) {
		int r = (int) MathHelper.lerp(t, a >> 16 & 255, b >> 16 & 255), g = (int) MathHelper.lerp(t, a >> 8 & 255, b >> 8 & 255), l = (int) MathHelper.lerp(t, a & 255, b & 255);
		return r << 16 | g << 8 | l;
	}
}
