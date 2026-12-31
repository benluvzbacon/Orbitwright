package dev.orbitwright.moon;

import dev.orbitwright.space.Cosmos;
import dev.orbitwright.space.Noise;
import dev.orbitwright.space.Voyage;
import net.minecraft.util.math.MathHelper;
import org.joml.Vector3f;

import java.util.concurrent.ConcurrentHashMap;

/**
 * The shape of the Moon as a pure function of the place. The generator builds blocks from it; the client draws the land beyond the
 * render distance from it and lays the long shadows of a low sun over both.
 */
public final class LunarTerrain {
	public static final int BASE = 74, FLOOR = -64, CEILING = 320;
	/** Cell size, smallest and largest radius, how many cells have one. */
	private static final float[][] CRATERS = {{36, 3, 8, .38f}, {116, 9, 31, .62f}, {400, 36, 98, .64f}, {1560, 160, 380, .72f}};
	/** Direction to the sun, from the ground. */
	public static final Vector3f SUN = Voyage.turn(1).transform(new Vector3f(-MathHelper.sin(Voyage.MOON_SKY), MathHelper.cos(Voyage.MOON_SKY), 0)).normalize();

	/** Shafts that lead from the plain into a hall below. */
	public record Pit(int x, int z, int top, int shaft, int hall, int tall) {
		public int middle() {
			return top - 22 - tall;
		}
	}

	private static final int PIT_CELL = 416;
	private final int seed;

	public LunarTerrain(long seed) {
		this.seed = (int) (seed ^ seed >>> 32) & 0xFFFFF;
	}

	/** 1 on the dark plains, 0 in the bright highlands. */
	public float mare(float x, float z) {
		return Cosmos.smooth(-.10f, .10f, Noise.fbm(x / 1250, 3.7f, z / 1250, 4, seed + 11));
	}

	public float height(float x, float z) {
		return height(x, z, 0);
	}

	/** @param coarse craters of so many of the smaller sizes are left out, for land that is far away */
	public float height(float x, float z, int coarse) {
		float mare = mare(x, z), high = 1 - mare;
		float h = BASE + 20 * high + (3 + 13 * high) * Noise.fbm(x / 230, 1.3f, z / 230, 3, seed + 21) + .9f * Noise.at(x / 21, .4f, z / 21, seed + 31);
		float range = high * Cosmos.smooth(.08f, .42f, Noise.fbm(x / 1500, 8.1f, z / 1500, 2, seed + 41));
		if (range > 0) {
			float ridge = 1 - Math.abs(Noise.fbm(x / 340, 5.5f, z / 340, 4, seed + 51)) * 1.6f;
			h += range * 104 * Math.max(0, ridge) * Math.max(0, ridge);
		}
		if (mare > 0) {                                                    // wrinkles where the lava froze
			float w = 1 - Math.abs(Noise.at(x / 420, 2.2f, z / 420, seed + 61)) * 9;
			if (w > 0) h += mare * 7 * w * w;
		}
		for (int s = coarse; s < CRATERS.length; s++) h += craters(s, x, z);
		return MathHelper.clamp(h, -20, 285);
	}

	private float craters(int scale, float x, float z) {
		float[] c = CRATERS[scale];
		int gx = MathHelper.floor(x / c[0]), gz = MathHelper.floor(z / c[0]), salt = seed * 31 + scale * 977;
		float sum = 0;
		for (int i = -1; i <= 1; i++) for (int k = -1; k <= 1; k++) {
			int h = Noise.hash(gx + i, salt, gz + k);
			if ((h & 1023) / 1024f > c[3]) continue;
			float size = (h >>> 10 & 1023) / 1024f, r = c[1] + (c[2] - c[1]) * size * size;
			float cx = (gx + i + .15f + .7f * ((h >>> 20 & 63) / 63f)) * c[0], cz = (gz + k + .15f + .7f * ((h >>> 26 & 63) / 63f)) * c[0], dx = x - cx, dz = z - cz, d2 = dx * dx + dz * dz;
			if (d2 > r * r * 6) continue;
			float d = MathHelper.sqrt(d2), t = d / r;
			if (r > 12 && d > .01f) t *= 1 + .10f * Noise.fbm(dx / d * 1.7f + cx, 0, dz / d * 1.7f + cz, 2, seed + 71) + (r > 40 ? .05f * Noise.at(x / 26, 6.6f, z / 26, seed + 72) : 0);
			float deep = 1.25f * (float) Math.pow(r, .66), rim = deep * .30f, flat = MathHelper.clamp((r - 16) / 70, 0, .55f);
			if (t < 1) {
				float b = Math.max(0, (t - flat) / (1 - flat));
				sum += -deep + (deep + rim) * b * b;
				if (r > 56) sum += deep * .55f * (float) Math.exp(-t * t * 46);
			} else if (t < 2.4f) {
				float o = (2.4f - t) / 1.4f;
				sum += rim * o * o * o;
			}
		}
		return sum;
	}

	/** The way down into a hall near this place, or null. One in every second cell. */
	public Pit pit(int cellX, int cellZ) {
		int h = Noise.hash(cellX, seed + 4242, cellZ);
		if ((h & 1) == 0) return null;
		int x = cellX * PIT_CELL + 60 + (h >>> 1 & 1023) * (PIT_CELL - 120) / 1024, z = cellZ * PIT_CELL + 60 + (h >>> 11 & 1023) * (PIT_CELL - 120) / 1024;
		return new Pit(x, z, MathHelper.floor(height(x, z)), 6 + (h >>> 21 & 3), 21 + (h >>> 23 & 7), 9 + (h >>> 26 & 3));
	}

	public Pit pitNear(int x, int z) {
		return pit(Math.floorDiv(x, PIT_CELL), Math.floorDiv(z, PIT_CELL));
	}

	// ------------------------------------------------------------------ light

	private static final int TILE = 32, GAP = 2;
	private final ConcurrentHashMap<Long, float[]> shades = new ConcurrentHashMap<>();

	/** Sunlight on the ground, 0 in shadow, about .7 on level ground, 1 on a slope that faces the sun. */
	public float light(int x, int z) {
		int tx = Math.floorDiv(x, TILE), tz = Math.floorDiv(z, TILE), n = TILE / GAP + 1;
		if (shades.size() > 6000) shades.clear();
		float[] tile = shades.computeIfAbsent((long) tx << 32 | tz & 0xFFFFFFFFL, k -> {
			float[] out = new float[n * n];
			for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) out[i * n + j] = shade(tx * TILE + i * GAP, tz * TILE + j * GAP, 3);
			return out;
		});
		float u = (x - tx * TILE) / (float) GAP, v = (z - tz * TILE) / (float) GAP;
		int i = (int) u, j = (int) v;
		return MathHelper.lerp(u - i, MathHelper.lerp(v - j, tile[i * n + j], tile[i * n + j + 1]), MathHelper.lerp(v - j, tile[(i + 1) * n + j], tile[(i + 1) * n + j + 1]));
	}

	/** @param step how coarsely the ground is felt for its slope */
	public float shade(float x, float z, float step) {
		return shade(x, z, step, 0);
	}

	public float shade(float x, float z, float step, int coarse) {
		float h = height(x, z, coarse), sx = (height(x + step, z, coarse) - height(x - step, z, coarse)) / (2 * step), sz = (height(x, z + step, coarse) - height(x, z - step, coarse)) / (2 * step);
		float l = (SUN.y - sx * SUN.x - sz * SUN.z) / MathHelper.sqrt(1 + sx * sx + sz * sz);
		if (l <= 0) return 0;
		float flat = MathHelper.sqrt(SUN.x * SUN.x + SUN.z * SUN.z), dx = SUN.x / flat, dz = SUN.z / flat, rise = SUN.y / flat, open = 1;
		for (float d = 6; d < 200 && open > 0; d *= 1.32f) {
			float over = height(x + dx * d, z + dz * d, Math.max(coarse, d > 60 ? 1 : 0)) - h - .5f - rise * d;
			if (over > 0) open = Math.min(open, 1 - over / (1 + d * .06f));
		}
		return Math.min(1, l / .80f) * Math.max(0, open);
	}
}
