package dev.orbitwright.multiverse;

import dev.orbitwright.space.Noise;
import net.minecraft.util.math.MathHelper;

/** Shape of the land of an alternate Earth, computed from a seed alone: the chunk generator, the charts and the distant land all ask here. */
public final class AlienLand {
	public static final int FLOOR = -64, CEILING = 320;

	public final Earth earth;
	private final int seed;
	private final float ox, oz;

	public AlienLand(Earth earth, long seed) {
		this.earth = earth;
		this.seed = (int) (seed & 0xFFFFF) + earth.ordinal() * 1009;
		ox = (seed >>> 20 & 0xFFFF) * .37f;
		oz = (seed >>> 36 & 0xFFFF) * .37f;
	}

	/** Surface of its sea: lava, water, ice; PRISMA has none. */
	public static int sea(Earth e) {
		return switch (e) {
			case CINDER -> 54;
			case PRISMA -> FLOOR;
			default -> 62;
		};
	}

	private float fbm(float x, float z, float scale, int octaves, int n) {
		return Noise.fbm((x + ox) / scale, .37f + n, (z + oz) / scale, octaves, seed + n * 31);
	}

	private float at(float x, float z, float scale, int n) {
		return Noise.at((x + ox) / scale, .61f + n, (z + oz) / scale, seed + n * 31);
	}

	/** The thing that stands in a cell of a grid: x, z, size 0..1, another random number; null when the cell is empty. */
	private float[] cell(float x, float z, int size, int n, int of) {
		float[] best = null;
		float near = Float.MAX_VALUE;
		int cx = MathHelper.floor(x / size), cz = MathHelper.floor(z / size);
		for (int i = -1; i <= 1; i++) for (int k = -1; k <= 1; k++) {
			int h = Noise.hash(cx + i, seed + n * 97, cz + k);
			if ((h & 255) >= of) continue;
			float px = (cx + i + .2f + .6f * (h >>> 8 & 255) / 255f) * size, pz = (cz + k + .2f + .6f * (h >>> 16 & 255) / 255f) * size, d = MathHelper.sqrt((px - x) * (px - x) + (pz - z) * (pz - z));
			if (d < near) {
				near = d;
				best = new float[]{d, (h >>> 24) / 255f, px, pz};
			}
		}
		return best;
	}

	private static float smooth(float a, float b, float x) {
		float t = MathHelper.clamp((x - a) / (b - a), 0, 1);
		return t * t * (3 - 2 * t);
	}

	public float height(float x, float z) {
		float large = fbm(x, z, 620, 4, 1);
		switch (earth) {
			case CINDER -> {
				float ridge = 1 - Math.abs(fbm(x, z, 210, 4, 2)) * 1.7f, rough = fbm(x, z, 46, 3, 3);
				float h = 60 + 24 * large + 5 * rough + 62 * smooth(.35f, 1, ridge) * smooth(-.15f, .5f, large);
				if (h < 66) {                                                // columns of basalt stand in the lava near the shore
					float c = Noise.unit(MathHelper.floor(x / 3f + Noise.at(z / 9, 0, x / 9, 5)), seed, MathHelper.floor(z / 3f));
					h += 7 * c * smooth(44, 62, h);
				}
				float[] v = cell(x, z, 430, 4, 150);
				if (v != null) {
					float r = 90 + 90 * v[1], t = v[0] / r, tall = 62 + 60 * v[1];
					if (t < 1) {
						float cone = tall * (float) Math.pow(1 - t, 1.35) + 3 * rough, rim = .13f;
						h = Math.max(h, 58 + (t < rim ? tall * (float) Math.pow(1 - rim, 1.35) - 26 * smooth(rim, 0, t) : cone));
					}
				}
				float river = Math.abs(at(x, z, 240, 6) + .35f * at(x, z, 70, 7));
				if (river < .05f && h < 100) h = MathHelper.lerp(smooth(.022f, .05f, river), Math.min(h, 51), h);
				return h;
			}
			case VIRIDIA -> {
				float h = 60 + 27 * large + 6 * fbm(x, z, 80, 3, 2);
				float step = 7, t = h / step, f = t - MathHelper.floor(t);                     // wide terraces
				return h < 66 ? h : MathHelper.lerp(.65f, h, (MathHelper.floor(t) + smooth(.55f, 1, f)) * step);
			}
			case RIME -> {
				float h = 68 + 30 * large + 3 * fbm(x, z, 60, 3, 2), crack = Math.abs(at(x, z, 120, 3) + .2f * at(x, z, 31, 4));
				if (h > 64) h += 26 * smooth(.1f, .7f, fbm(x, z, 260, 3, 5));
				if (crack < .05f && h > 62) h -= 34 * (1 - smooth(.012f, .05f, crack));
				float[] s = cell(x, z, 52, 6, 120);
				if (s != null) {
					float r = 3.5f + 6 * s[1];
					if (s[0] < r) h += (14 + 46 * s[1] * s[1]) * (float) Math.pow(1 - s[0] / r, 1.1);
				}
				return h;
			}
			case PRISMA -> {
				float dune = Math.abs(MathHelper.sin((x * .8f + z * .5f) / 21 + 2.4f * at(x, z, 90, 2)));
				float h = 66 + 16 * large + 7 * (1 - dune) * smooth(.45f, -.1f, large), mesa = fbm(x, z, 190, 3, 3) + .5f * large;
				h += 30 * smooth(.28f, .36f, mesa) + 24 * smooth(.52f, .58f, mesa) + 16 * smooth(.72f, .77f, mesa);
				float[] s = cell(x, z, 64, 5, 70);
				if (s != null) {                                             // blades of glass
					float r = 2.5f + 3.5f * s[1], d = Math.max(Math.abs(x - s[2]), Math.abs(z - s[3]) * .86f + Math.abs(x - s[2]) * .5f);
					if (d < r) h += 12 + 34 * s[1] - d * 3.2f;
				}
				return h;
			}
			default -> {
				return 64;
			}
		}
	}

	/** Is this a blade of glass or a spire of ice and not plain ground? */
	public boolean spire(float x, float z) {
		if (earth != Earth.RIME && earth != Earth.PRISMA) return false;
		float[] s = cell(x, z, earth == Earth.RIME ? 52 : 64, earth == Earth.RIME ? 6 : 5, earth == Earth.RIME ? 120 : 70);
		return s != null && s[0] < (earth == Earth.RIME ? 3.5f + 6 * s[1] : 3.6f + 3.5f * s[1]);
	}

	/** Above the ground: more than 0 where a piece of floating land is. */
	public float island(float x, float y, float z) {
		if (earth != Earth.VIRIDIA && earth != Earth.PRISMA || y < 92) return -1;
		boolean soft = earth == Earth.VIRIDIA;
		float region = at(x, z, soft ? 260 : 330, 11), mid = (soft ? 138 : 150) + 34 * at(x, z, 170, 12);
		float n = Noise.fbm((x + ox) / (soft ? 58 : 44), y / (soft ? 46 : 40), (z + oz) / (soft ? 58 : 44), 3, seed + 400);
		if (!soft) n = .9f - 2.1f * Math.abs(n);                                 // angular pieces instead of round ones
		float up = y - mid, flat = up > 0 ? up / 13 : -up / (soft ? 34 : 30);
		return (soft ? n * 1.5f + region * .9f - .50f : n * .75f + region * .8f - .78f) - flat * flat * .55f;
	}

	/** Below the ground: more than 0 where a cave is. */
	public float cave(float x, float y, float z) {
		float a = Noise.at((x + ox) / 62, y / 36, (z + oz) / 62, seed + 501), b = Noise.at((x + ox) / 62, y / 36, (z + oz) / 62, seed + 502), hall = Noise.at((x + ox) / 96, y / 52, (z + oz) / 96, seed + 503);
		return Math.max(.0085f - a * a - b * b, (hall - .56f) * .12f);
	}

	/** Colour of the land seen from far away. */
	public int colour(float x, float z, float h) {
		float n = .9f + .12f * Noise.at(x / 13, 2, z / 13, 41);
		int c = h < sea(earth) ? earth == Earth.RIME ? 0xB8D4EE : earth.sea : mix(earth.land, earth.high, smooth(68, 130, h));
		return (int) Math.min(255, (c >> 16 & 255) * n) << 16 | (int) Math.min(255, (c >> 8 & 255) * n) << 8 | (int) Math.min(255, (c & 255) * n);
	}

	private static int mix(int a, int b, float t) {
		int r = (int) MathHelper.lerp(t, a >> 16 & 255, b >> 16 & 255), g = (int) MathHelper.lerp(t, a >> 8 & 255, b >> 8 & 255), v = (int) MathHelper.lerp(t, a & 255, b & 255);
		return r << 16 | g << 8 | v;
	}
}
