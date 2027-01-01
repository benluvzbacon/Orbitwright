package dev.orbitwright.space;

import net.minecraft.util.math.MathHelper;
import org.joml.Vector3f;

/**
 * The scale of everything beyond the sky. The worlds are cubes, as they should be. One unit is one block at the ground; from the centre
 * of the Earth to each of its faces there are {@link #EARTH} of them, so its upper face shows 16384 by 16384 blocks of the real world,
 * and the Moon stands {@link #DISTANCE} away.
 */
public final class Cosmos {
	public static final float EARTH = 8192, MOON = 2400, DISTANCE = 85_000;
	/** Kilometres the instruments show for one unit. */
	public static final float KM = 6371 / EARTH;
	/** Blocks climbed above the edge of space count for this much at first; then for more and more, until the whole cube is in view. */
	public static final float CLIMB = .25f;
	private static final double QUICKER = .012, HIGHEST = 24_000;
	/** And of every block flown sideways this much is seen below. */
	public static final float DRIFT = .15f;

	/** Unit vector of a point on an octahedral map (0..1, 0..1); its middle is straight up. */
	public static Vector3f direction(float u, float v, Vector3f out) {
		float x = u * 2 - 1, z = v * 2 - 1, y = 1 - Math.abs(x) - Math.abs(z);
		if (y < 0) {
			float t = x;
			x = (1 - Math.abs(z)) * (t >= 0 ? 1 : -1);
			z = (1 - Math.abs(t)) * (z >= 0 ? 1 : -1);
		}
		return out.set(x, y, z).normalize();
	}

	/** The same point on a cube that reaches from -1 to 1. */
	public static Vector3f cube(Vector3f d) {
		return d.div(Math.max(Math.abs(d.x), Math.max(Math.abs(d.y), Math.abs(d.z))));
	}

	/** Height above the sea as it is seen from: true up to the edge of space; above, a thousand blocks are enough to see the Earth as a whole. */
	public static double altitude(double above, double edge) {
		double up = above - edge;
		return up <= 0 ? above : edge + HIGHEST * (1 - Math.exp(-up * (CLIMB + up * QUICKER) / HIGHEST));
	}

	/** Distance of a point from a cube around the origin, by half its edge. */
	public static double outside(org.joml.Vector3dc p, double half) {
		double x = Math.max(0, Math.abs(p.x()) - half), y = Math.max(0, Math.abs(p.y()) - half), z = Math.max(0, Math.abs(p.z()) - half);
		return Math.sqrt(x * x + y * y + z * z);
	}

	public static float smooth(float from, float to, float x) {
		float t = MathHelper.clamp((x - from) / (to - from), 0, 1);
		return t * t * (3 - 2 * t);
	}

	private Cosmos() {}
}
