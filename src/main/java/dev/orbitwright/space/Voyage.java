package dev.orbitwright.space;

import dev.orbitwright.Orbitwright;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * The way between Earth orbit and the Moon. In the empty dimension the pilot flies along a curve of {@link #LENGTH} blocks; every point
 * of it belongs to a place between the two bodies, spaced so that both change their size evenly. The view is turned along the way,
 * so that "down" is the Earth at one end and the Moon at the other, and the curve bends just as much: flying ahead is always right.
 */
public final class Voyage {
	public static final RegistryKey<World> DEEP = RegistryKey.of(RegistryKeys.WORLD, Orbitwright.id("deep_space")), MOON = RegistryKey.of(RegistryKeys.WORLD, Orbitwright.id("moon"));
	/** Blocks from end to end, and heights over the Earth and the Moon (in units of {@link Cosmos}) where it begins and ends. */
	public static final double LENGTH = 3000, START = 1150, ARRIVAL = 560;
	/** Direction of the Moon from the centre of the Earth, in the axes of the Overworld. */
	public static final Vector3f DIRECTION = new Vector3f(.42f, .60f, -.68f).normalize();
	/** Turn of the sky the Moon keeps for ever: a low sun, and a half-lit Earth opposite. */
	public static final float MOON_SKY = 45 * MathHelper.RADIANS_PER_DEGREE;
	private static final int N = 600, FINE = 60_000;
	private static final Vec3d BEGIN = new Vec3d(0, 300, 0);

	private static final Vec3d[] CURVE = new Vec3d[N + 1], HEADING = new Vec3d[N + 1];
	private static final Vector3d[] PLACE = new Vector3d[N + 1];
	private static final Vector3d CENTRE = new Vector3d(DIRECTION).mul(Cosmos.DISTANCE);
	private static final Quaternionf ARRIVED;

	static {
		Vector3d up = new Vector3d(0, 1, 0), home = new Vector3d(DIRECTION).negate();
		// arrive where the Earth stands 42 degrees above the horizon
		Vector3d zenith = new Vector3d(home).rotateAxis(Math.toRadians(48), axis(home, up).x, axis(home, up).y, axis(home, up).z);
		Vector3d from = new Vector3d(0, Cosmos.EARTH + START, 0), to = new Vector3d(CENTRE).fma(Cosmos.MOON + ARRIVAL, zenith);
		Vector3d along = new Vector3d(home).fma(-home.dot(zenith), zenith).normalize();
		Vector3d a = new Vector3d(DIRECTION).add(0, .15, 0).normalize(Cosmos.DISTANCE * .35).add(from), b = new Vector3d(zenith).mul(.8).fma(.6, along).normalize(Cosmos.DISTANCE * .16).add(to);
		double[] sum = new double[FINE + 1];
		Vector3d last = new Vector3d(from), p = new Vector3d(), q = new Vector3d();
		ARRIVED = new Quaternionf().rotationTo(new Vector3f((float) zenith.x, (float) zenith.y, (float) zenith.z), new Vector3f(0, 1, 0));
		for (int i = 1; i <= FINE; i++) {
			bezier(from, a, b, to, (double) i / FINE, p);
			double earth = Math.max(1, Cosmos.outside(p, Cosmos.EARTH)), moon = Math.max(1, moon(p, q));
			sum[i] = sum[i - 1] + p.distance(last) * (1 / earth + 1 / moon);
			last.set(p);
		}
		for (int i = 0, k = 0; i <= N; i++) {
			double want = sum[FINE] * i / N;
			while (k < FINE - 1 && sum[k + 1] < want) k++;
			PLACE[i] = bezier(from, a, b, to, (k + (want - sum[k]) / (sum[k + 1] - sum[k])) / FINE, new Vector3d());
		}
		CURVE[0] = BEGIN;
		for (int i = 0; i <= N; i++) {
			Vector3d d = new Vector3d(PLACE[Math.min(N, i + 1)]).sub(PLACE[Math.max(0, i - 1)]).normalize();
			Vector3f v = turn((double) i / N).transform(new Vector3f((float) d.x, (float) d.y, (float) d.z)).normalize();
			HEADING[i] = new Vec3d(v.x, v.y, v.z);
			if (i > 0) CURVE[i] = CURVE[i - 1].add(HEADING[i - 1].add(HEADING[i]).multiply(LENGTH / N / 2));
		}
	}

	/** Height over the Moon, whose faces lie as the blocks on it do. */
	private static double moon(Vector3d place, Vector3d out) {
		return Cosmos.outside(ARRIVED.transform(out.set(place).sub(CENTRE)), Cosmos.MOON);
	}

	private static Vector3d axis(Vector3d a, Vector3d b) {
		return new Vector3d(a).cross(b).normalize();
	}

	private static Vector3d bezier(Vector3d a, Vector3d b, Vector3d c, Vector3d d, double t, Vector3d out) {
		double s = 1 - t;
		return out.set(0).fma(s * s * s, a).fma(3 * s * s * t, b).fma(3 * s * t * t, c).fma(t * t * t, d);
	}

	/** How the sky is turned at this part of the way: axes of the Overworld -> axes there. */
	public static Quaternionf turn(double s) {
		return new Quaternionf().slerp(ARRIVED, Cosmos.smooth(.30f, .97f, (float) s));
	}

	public static Vec3d point(double s) {
		double x = MathHelper.clamp(s, 0, 1) * N;
		int i = Math.min(N - 1, (int) x);
		return CURVE[i].lerp(CURVE[i + 1], x - i).add(heading(s).multiply((s < 0 ? s : Math.max(0, s - 1)) * LENGTH));
	}

	public static Vec3d heading(double s) {
		double x = MathHelper.clamp(s, 0, 1) * N;
		int i = Math.min(N - 1, (int) x);
		return HEADING[i].lerp(HEADING[i + 1], x - i).normalize();
	}

	/** Part of the way that belongs to a position: 0 in Earth orbit, 1 above the Moon; a little less or more beyond the ends. */
	public static double progress(Vec3d p) {
		int best = 0;
		double near = Double.MAX_VALUE;
		for (int i = 0; i <= N; i++) {
			double d = CURVE[i].squaredDistanceTo(p);
			if (d < near) {
				near = d;
				best = i;
			}
		}
		double off = p.subtract(CURVE[best]).dotProduct(HEADING[best]) / (LENGTH / N);
		return (best + (best == 0 || best == N ? off : MathHelper.clamp(off, -1, 1))) / N;
	}

	/** Position in the axes of the Overworld, seen from the centre of the Earth. */
	public static Vector3d place(double s) {
		double x = MathHelper.clamp(s, 0, 1) * N;
		int i = Math.min(N - 1, (int) x);
		return new Vector3d(PLACE[i]).lerp(PLACE[i + 1], x - i);
	}

	public static Vector3d moonCentre() {
		return new Vector3d(CENTRE);
	}

	/** Kilometres to the ground of either body. */
	public static double toEarth(double s) {
		return Cosmos.outside(place(s), Cosmos.EARTH) * Cosmos.KM;
	}

	public static double toMoon(double s) {
		return moon(place(s), new Vector3d()) * Cosmos.KM;
	}

	private Voyage() {}
}
