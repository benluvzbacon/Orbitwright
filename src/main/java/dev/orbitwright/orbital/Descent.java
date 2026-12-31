package dev.orbitwright.orbital;

import dev.orbitwright.cinema.Track;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** The flight path of a delivery from orbit as a function of time, the same on server and client. Ticks and blocks. */
public final class Descent {
	/** from the first glint in the sky to the ground; the shell opens; the way back up */
	public static final int TIME = 360, OPENING = 46, LAUNCH = 170;
	/** heat shield glows between these, thrusters burn from {@link #RETRO} on */
	public static final int ENTRY = 60, ENTRY_END = 215, RETRO = 205;
	public static final double HEIGHT = 1150, LATERAL = 1900;

	/** Position above and beside the landing site. {@code yaw} is the direction it comes from. */
	public static Vec3d approach(float t, float yaw) {
		double u = MathHelper.clamp(1 - t / TIME, 0, 1), h = HEIGHT * Math.pow(u, 2.45), side = LATERAL * Math.pow(Math.max(0, u - .10) / .90, 3.6);
		float a = (yaw + 34 * (float) u) * MathHelper.RADIANS_PER_DEGREE;        // a long curve across the sky, straight down at the end
		return new Vec3d(-MathHelper.sin(a) * side, h, MathHelper.cos(a) * side);
	}

	public static double climb(float t) {
		return Math.pow(Math.max(0, t - 12), 2) * .021 + Math.min(1, Math.max(0, t) / 12) * .15;
	}

	/** 0..1 glow of the air in front of the shell */
	public static float heat(float t) {
		return Track.smooth(ENTRY, ENTRY + 45, t) * (1 - Track.smooth(ENTRY_END - 40, ENTRY_END, t));
	}

	/** 0..1.3 thrust of the landing engines, strongest just above the ground */
	public static float thrust(float t) {
		return t < TIME ? Track.smooth(RETRO, RETRO + 22, t) * (.8f + .5f * Track.smooth(TIME - 50, TIME - 14, t)) : 1.3f * (1 - Track.ramp(TIME, TIME + 7, t));
	}
}
