package dev.orbitwright.space;

import net.minecraft.util.math.MathHelper;

/** Noise that depends on nothing but its arguments, so the server and every client get the same hills and the same clouds. */
public final class Noise {
	public static int hash(int x, int y, int z) {
		int h = x * 374761393 + y * 668265263 + z * 1442695041;
		h = (h ^ h >>> 13) * 1274126177;
		h = (h ^ h >>> 15) * 0x2C1B3C6D;
		return h ^ h >>> 16;
	}

	public static float unit(int x, int y, int z) {
		return (hash(x, y, z) >>> 8) / 16777216f;
	}

	private static float fade(float t) {
		return t * t * t * (t * (t * 6 - 15) + 10);
	}

	private static float grad(int h, float x, float y, float z) {
		return switch (h & 15) {
			case 0, 12 -> x + y;
			case 1, 14 -> -x + y;
			case 2 -> x - y;
			case 3 -> -x - y;
			case 4 -> x + z;
			case 5 -> -x + z;
			case 6 -> x - z;
			case 7 -> -x - z;
			case 8 -> y + z;
			case 9, 13 -> -y + z;
			case 10 -> y - z;
			default -> -y - z;
		};
	}

	/** Gradient noise, about -1..1. */
	public static float at(float x, float y, float z, int seed) {
		int ix = MathHelper.floor(x), iy = MathHelper.floor(y), iz = MathHelper.floor(z);
		float fx = x - ix, fy = y - iy, fz = z - iz, u = fade(fx), v = fade(fy), w = fade(fz);
		iz += seed * 7919;
		float a = MathHelper.lerp(u, grad(hash(ix, iy, iz), fx, fy, fz), grad(hash(ix + 1, iy, iz), fx - 1, fy, fz));
		float b = MathHelper.lerp(u, grad(hash(ix, iy + 1, iz), fx, fy - 1, fz), grad(hash(ix + 1, iy + 1, iz), fx - 1, fy - 1, fz));
		float c = MathHelper.lerp(u, grad(hash(ix, iy, iz + 1), fx, fy, fz - 1), grad(hash(ix + 1, iy, iz + 1), fx - 1, fy, fz - 1));
		float d = MathHelper.lerp(u, grad(hash(ix, iy + 1, iz + 1), fx, fy - 1, fz - 1), grad(hash(ix + 1, iy + 1, iz + 1), fx - 1, fy - 1, fz - 1));
		return MathHelper.lerp(w, MathHelper.lerp(v, a, b), MathHelper.lerp(v, c, d));
	}

	/** Several octaves, about -1..1. */
	public static float fbm(float x, float y, float z, int octaves, int seed) {
		float sum = 0, amp = 1, all = 0;
		for (int i = 0; i < octaves; i++) {
			sum += amp * at(x, y, z, seed + i);
			all += amp;
			amp *= .5f;
			x = x * 2.03f + 11.7f;
			y = y * 2.03f - 5.3f;
			z = z * 2.03f + 3.1f;
		}
		return sum / all * 1.5f;
	}

	private Noise() {}
}
