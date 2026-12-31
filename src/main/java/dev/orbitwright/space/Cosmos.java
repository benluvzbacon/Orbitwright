package dev.orbitwright.space;

import net.minecraft.util.math.MathHelper;
import org.joml.Vector3f;

/**
 * The scale of everything beyond the sky. One unit is one block at the ground; the Earth has {@link #EARTH} of them from its centre
 * to the sea, so from orbit it fills half the view, and the Moon stands {@link #DISTANCE} away.
 */
public final class Cosmos {
	public static final float EARTH = 9770, MOON = 2664, DISTANCE = 85_000;
	/** Kilometres the instruments show for one unit. */
	public static final float KM = 6371 / EARTH;
	/** Blocks climbed above the edge of space count for this much: up there the suit flies far faster than it feels. */
	public static final float CLIMB = .25f;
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

	/** Height above the sea as it is seen from: true up to the edge of space, compressed above. */
	public static double altitude(double above, double edge) {
		return above <= edge ? above : edge + (above - edge) * CLIMB;
	}

	public static float smooth(float from, float to, float x) {
		float t = MathHelper.clamp((x - from) / (to - from), 0, 1);
		return t * t * (3 - 2 * t);
	}

	private Cosmos() {}
}
