package dev.orbitwright.client.space;

import dev.orbitwright.multiverse.Homes;
import dev.orbitwright.client.gfx.Frame;
import dev.orbitwright.client.gfx.Pipeline;
import dev.orbitwright.client.horizon.Horizon;
import dev.orbitwright.config.OwConfig;
import dev.orbitwright.space.Cosmos;
import dev.orbitwright.space.Voyage;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

import static dev.orbitwright.space.Cosmos.smooth;

/**
 * Where the camera is in the cosmos. Bodies have places and sizes of their own, in units of half their edge: the Earth and the Moon are cubes.
 * Nothing in the sky depends on the render distance, and a step to the side moves the Earth by as much as a step to the side should.
 */
public final class SpaceView {
	/** 0..1: fog opened and planet shown, terrain replaced by the map, sky black, haze left, light and colours of space. */
	static float open, melt, dark, haze, space;
	/** 0..1: how far the planet itself has faded in since its map arrived. */
	static float shown;
	/** Height above the sea the planet is seen from, true height, render distance in blocks. */
	static float height, above, reach;

	/** Camera relative to the centre of each body, in halves of its edge, along the axes of the world. */
	static final Vector3f earth = new Vector3f(0, 1.1f, 0), moon = new Vector3f(0, 60, 0), sun = new Vector3f(0, 1, 0);
	/** Axes of the world -> axes of the Earth, of the Moon, of the stars. */
	static final Matrix4f spin = new Matrix4f(), moonSpin = new Matrix4f(), heaven = new Matrix4f();
	/** Axes of the Earth's own world -> axes of the world the camera is in. */
	static final Quaternionf turning = new Quaternionf();
	/** How far the clouds have drifted, light on the ground, weight of the chart of the land below. */
	static float drift, light;
	/** Place in the world (x, z) the middle of the upper face lies on, and how far that is from the middle of the chart (now and before). */
	private static double midX, midZ;
	static final org.joml.Vector4f shift = new org.joml.Vector4f();

	/** Over the Earth, on the way to the Moon, on the Moon, or none of them. */
	enum Mode { NONE, ORBIT, DEEP, MOON }

	static Mode mode = Mode.NONE;
	/** Real terrain is not drawn: the pilot is so high that the modelled land looks better. */
	static boolean hide;
	/** The land of the Moon: axes of the Moon -> axes of this world, camera over a column, that column, middle of the face relative to it, half its size, how much is there. */
	static final Matrix4f landing = new Matrix4f();
	static final Vector3f landEye = new Vector3f();
	static double landX, landZ;
	static float landMidX, landMidZ, landHalf, landShown;
	/** Part of the way to the Moon. */
	static double progress;

	/** Where the pilot left the Earth from: beside the middle of the face, and how much higher than the way to the Moon begins. */
	private static double stayX, stayZ, stayHigh;
	/** The edges of the Moon are seen from above only; this is the middle between them. */
	private static double lunarX = Double.NaN, lunarZ;

	private static float ground = Float.NaN;
	private static long asked;
	/** Blocks flown in space that the planet below has not moved along with. */
	private static double lagX, lagZ;
	private static Vec3d last = Vec3d.ZERO;

	/** 0..1: the distant land covers the real blocks. */
	static float over;

	/** Height from which the ground is a part of the cube: up to there it has no end. */
	public static float bends(ClientWorld world) {
		float sea = sea(world), edge = (float) OwConfig.spaceAltitude();
		return Math.min(500, sea + (edge - sea) * .5f);
	}

	private static float sea(ClientWorld world) {
		return (float) Math.max(world.getLevelProperties().getSkyDarknessHeight(world), world.getBottomY() + 3) - 1;
	}

	/** Angle by which the path of the sun leans to the south, so that at noon there are shadows, too. */
	public static float tilt() {
		return Pipeline.active() && Frame.place == Frame.Place.EARTH ? .38f : 0;
	}

	/** 0..1: how much of the Earth is seen as a globe from outside. */
	public static float globe() {
		return mode == Mode.ORBIT ? open : mode == Mode.NONE ? 0 : 1;
	}

	public static Vector3f sun() {
		return sun;
	}

	/** How black the sky is, 0 near the ground. */
	public static float dark() {
		return dark;
	}

	/** Sunlight on somebody up there: none in the shadow of the Earth. */
	public static float sunlight() {
		// how close to the cube the light comes past it on its way here
		float open = 1;
		org.joml.Vector3d p = new org.joml.Vector3d(), e = new org.joml.Vector3d(spin.transformDirection(new Vector3f(earth))), s = new org.joml.Vector3d(spin.transformDirection(new Vector3f(sun)));
		double away = Cosmos.outside(e, 1);
		for (double t = Math.max(.02, away * .3); t < 12; t *= 1.18) {
			if (Math.abs(p.set(e).fma(t, s).x) < 1 && Math.abs(p.y) < 1 && Math.abs(p.z) < 1) {
				open = 0;
				break;
			}
			open = (float) Math.min(open, Cosmos.outside(p, 1) / t * 9);
		}
		return .22f + .78f * smooth(0, 1, open);
	}

	static void off() {
		open = melt = dark = shown = space = landShown = over = 0;
		Frame.edge(0, 0, Float.MAX_VALUE);
		hide = false;
		mode = Mode.NONE;
		ground = Float.NaN;
	}

	static void update(Camera camera, float delta) {
		MinecraftClient mc = MinecraftClient.getInstance();
		ClientWorld world = mc.world;
		if (world == null || !beyond(world) && (!Homes.is(world) || !OwConfig.get().hud.spaceView) || !SpaceShaders.ready() || camera.getSubmersionType() != CameraSubmersionType.NONE
				|| camera.getFocusedEntity() instanceof LivingEntity e && (e.hasStatusEffect(StatusEffects.BLINDNESS) || e.hasStatusEffect(StatusEffects.DARKNESS))) {
			off();
			return;
		}
		SkyTextures.prepare();
		Planet.on(Homes.number(world.getRegistryKey()));
		over = 0;
		Frame.edge(0, 0, Float.MAX_VALUE);
		if (world.getRegistryKey() != Voyage.MOON) lunarX = Double.NaN;
		reach = mc.gameRenderer.getViewDistance();
		if (world.getRegistryKey() == Voyage.DEEP) deep(world, camera, delta);
		else if (world.getRegistryKey() == Voyage.MOON) lunar(world, camera, delta);
		else orbit(mc, world, camera, delta);
	}

	private static boolean beyond(ClientWorld world) {
		return world.getRegistryKey() == Voyage.DEEP || world.getRegistryKey() == Voyage.MOON;
	}

	private static void arrive(double x, double z) {
		long now = System.currentTimeMillis();
		if (Planet.now != null || open <= 0) asked = now;
		if (now - asked > 10_000) Planet.invent(x, z);                         // this server cannot tell
		shown = Planet.now == null || !SkyTextures.ready() ? 0 : Planet.before != null ? 1 : MathHelper.clamp((now - Planet.since) / 1200f, 0, 1);
		if (Planet.now == null) return;
		// a new chart has another middle; the edges, far away in the haze, move there while it fades in
		Planet old = Planet.before == null ? Planet.now : Planet.before;
		float k = fresh();
		midX = MathHelper.lerp(k, old.x, Planet.now.x);
		midZ = MathHelper.lerp(k, old.z, Planet.now.z);
		shift.set((float) (midX - Planet.now.x), (float) (midZ - Planet.now.z), (float) (midX - old.x), (float) (midZ - old.z));
	}

	/** The new chart over the one before. */
	static float fresh() {
		return Planet.before == null ? 1 : smooth(0, 1, (System.currentTimeMillis() - Planet.since) / 1600f);
	}

	/** From high above one looks at a corner of the cube and not straight down on one face: axes of the world -> axes of the Earth. */
	private static Quaternionf lean(double height) {
		float a = .72f * smooth(1500, 11_000, (float) height), s = MathHelper.sin(a) * MathHelper.SQUARE_ROOT_OF_TWO / 2;
		return new Quaternionf().rotationTo(new Vector3f(0, 1, 0), new Vector3f(s * 1.15f, MathHelper.cos(a), s * .82f).normalize());
	}

	/** Nobody gets over the edge: close to it, a step to the side counts for less and less. */
	private static double within(double d, double half) {
		double free = half * .4, rest = half * .46, a = Math.abs(d);
		return a <= free ? d : Math.copySign(free + rest * Math.tanh((a - free) / rest), d);
	}

	/** Sky of the Overworld at this moment, although this world has no time of its own. */
	private static float angle(ClientWorld world, float delta) {
		double d = MathHelper.fractionalPart((world.getTimeOfDay() + delta) / 24000.0 - .25), e = .5 - Math.cos(d * Math.PI) / 2;
		return (float) (d * 2 + e) / 3 * MathHelper.TAU;
	}

	/** Between the worlds: everything follows from the place the position belongs to. */
	private static void deep(ClientWorld world, Camera camera, float delta) {
		mode = Mode.DEEP;
		hide = false;
		Vec3d cam = camera.getPos();
		double s = Voyage.progress(cam);
		progress = s;
		Quaternionf turn = Voyage.turn(s), back = turn.conjugate(new Quaternionf());
		Vector3d place = Voyage.place(s);
		Vec3d off = cam.subtract(Voyage.point(s));
		double scale = MathHelper.lerp(smooth(.8f, 1, (float) s), Cosmos.CLIMB, 1);
		if (s < 0) off = off.add(Voyage.heading(0).multiply(s * Voyage.LENGTH));
		if (s > 1) off = off.add(Voyage.heading(1).multiply((s - 1) * Voyage.LENGTH));
		place.add(back.transform(new Vector3d(off.x * scale, off.y * scale, off.z * scale)));
		if (s > .5) {                                                        // coming home one enters orbit at another height
			double edge = OwConfig.spaceAltitude() - 62;
			stayHigh = Cosmos.altitude(edge + 420, edge) - Voyage.START;
		}
		bodies(world, delta, place, turn, back, s);
		landing(place, smooth(.80f, .90f, (float) s));
	}

	private static void bodies(ClientWorld world, float delta, Vector3d place, Quaternionf turn, Quaternionf back, double s) {
		turning.set(turn);
		open = 1;
		arrive(midX, midZ);
		open = shown;
		melt = dark = space = 1;
		haze = 0;
		double left = 1 - smooth(0, .25f, (float) s);
		Vector3d v = turn.transform(new Vector3d(place).add(stayX * left, stayHigh * left, stayZ * left)).div(Cosmos.EARTH);
		earth.set((float) v.x, (float) v.y, (float) v.z);
		turn.transform(new Vector3d(place).add(0, stayHigh * left, 0).sub(Voyage.moonCentre()), v).div(Cosmos.MOON);
		moon.set((float) v.x, (float) v.y, (float) v.z);
		height = above = (float) Cosmos.outside(place, Cosmos.EARTH);
		double time = world.getTime() + delta;
		Matrix4f axes = new Matrix4f().rotation(back);
		spin.rotation(new Quaternionf().slerp(lean(stayHigh + Voyage.START), (float) left)).mul(axes);
		face().mul(axes, moonSpin);
		drift = (float) (time % 1_200_000 * .0000016);
		float from = angle(world, delta), gap = MathHelper.wrapDegrees((Voyage.MOON_SKY - from) * MathHelper.DEGREES_PER_RADIAN) * MathHelper.RADIANS_PER_DEGREE;
		sky(from + gap * smooth(.45f, .92f, (float) s));
		turn.transform(sun);
		heaven.mul(axes);
		light = 1;
	}

	/** Where the land around the landing place is, seen from a point in space. */
	private static void landing(Vector3d place, float amount) {
		Quaternionf there = Voyage.turn(1);
		Vector3d v = there.transform(new Vector3d(place).sub(Voyage.moonCentre()));
		landEye.set((float) v.x, (float) (v.y - Cosmos.MOON + LunarLand.DATUM), (float) v.z);
		landing.rotation(new Quaternionf(Voyage.turn(progress)).mul(there.conjugate(new Quaternionf())));
		landX = Luna.goal.getX() + .5;
		landZ = Luna.goal.getZ() + .5;
		landMidX = landMidZ = 0;
		landHalf = Cosmos.MOON;
		landShown = LunarLand.ready() ? amount : 0;
		if (amount > 0 || progress > .5) LunarLand.follow(landX, landZ, progress > .75);
	}

	/** On the Moon: the sun never moves, and neither does the Earth. */
	private static void lunar(ClientWorld world, Camera camera, float delta) {
		mode = Mode.MOON;
		progress = 1;
		Vec3d cam = camera.getPos();
		Quaternionf turn = Voyage.turn(1), back = turn.conjugate(new Quaternionf());
		Vector3d up = back.transform(new Vector3d(0, Cosmos.MOON + Math.max(1, cam.y - LunarLand.DATUM), 0));
		bodies(world, delta, up.add(Voyage.moonCentre()), turn, back, 1);
		float high = (float) cam.y;
		boolean own = Horizon.grid().settled();
		hide = high > 335 && (own || LunarLand.ready());
		landing.identity();
		landX = cam.x;
		landZ = cam.z;
		landEye.set(0, high, 0);
		// From the ground the land has no end. Going up, its edges come in from far away, around the place one started from.
		if (Double.isNaN(lunarX) || high < 180) {
			boolean course = Double.isNaN(lunarX) && high > 180 && Math.abs(Luna.goal.getX() - cam.x) < 700 && Math.abs(Luna.goal.getZ() - cam.z) < 700;
			lunarX = course ? Luna.goal.getX() + .5 : cam.x;
			lunarZ = course ? Luna.goal.getZ() + .5 : cam.z;
		}
		landMidX = (float) -within(cam.x - lunarX, Cosmos.MOON);
		landMidZ = (float) -within(cam.z - lunarZ, Cosmos.MOON);
		landHalf = Cosmos.MOON + 16_000 * MathHelper.square(1 - smooth(180, 420, high));
		landShown = own ? 0 : 1;
		LunarLand.follow(cam.x, cam.z, high > 220);
		Frame.edge(landMidX, landMidZ, landHalf);
	}

	/** The Moon lies in the sky as the blocks on it do, with the face pilots land on turned up. */
	private static Matrix4f face() {
		return new Matrix4f().rotation(Voyage.turn(1));
	}

	/** Over the Overworld, from the ground to the edge of space and beyond, as a function of the height alone. */
	private static void orbit(MinecraftClient mc, ClientWorld world, Camera camera, float delta) {
		boolean home = mode == Mode.DEEP;                           // what the pilot has missed stays missed on the way to the Moon and back
		mode = Mode.ORBIT;
		turning.identity();
		hide = false;
		landShown = 0;
		Vec3d cam = camera.getPos();
		float y = (float) cam.y, sea = sea(world), edge = (float) OwConfig.spaceAltitude(), from = bends(world);
		float below = Math.max(sea, world.getTopY(Heightmap.Type.WORLD_SURFACE, camera.getBlockPos().getX(), camera.getBlockPos().getZ()));
		ground = Float.isNaN(ground) ? below : ground + (below - ground) * .02f;
		above = Math.max(1, y - sea);
		height = (float) Cosmos.altitude(above, edge - sea);
		float flee = OtherEarths.flee(delta) * smooth(.9f, 1.05f, (y - from) / (edge - from));
		if (flee > 0) height = MathHelper.lerp(flee, height, Math.max(height, 21_000));             // thrown outwards, until there is room for what comes
		float way = (y - from) / (edge - from), land = Horizon.grid().presence();
		// with distant land the cube is not needed before one can see it from outside; without it, it has to come sooner
		open = land > 0 ? smooth(.62f, 1.0f, way) : smooth(from, from + 80, y);
		arrive(cam.x, cam.z);
		open *= shown;
		if (land > 0) {
			// the game stops drawing terrain that is further below than the render distance; before that the distant land lies over it
			over = land * Math.max(smooth(from, from + 50, y), smooth(.72f * reach, .92f * reach, y - ground));
			melt = over >= 1 ? 1 : 0;
		} else melt = Math.max(smooth(.02f, .30f, way), open * smooth(.74f * reach, .94f * reach, above));
		dark = smooth(.05f, .90f, way);
		haze = 1 - smooth(-.05f, .62f, way);
		space = smooth(.14f, .74f, way);

		// Sideways the planet follows ever less of the way; what it has missed is caught up on the way down, behind the glow of the air.
		float loose = smooth(.45f, 1, way);
		double dx = cam.x - last.x, dz = cam.z - last.z;
		last = cam;
		if (loose <= 0 || dx * dx + dz * dz > 100 * 100 && !home) lagX = lagZ = 0;
		else if (dx * dx + dz * dz <= 100 * 100) {
			lagX += dx * (1 - Cosmos.DRIFT) * loose;
			lagZ += dz * (1 - Cosmos.DRIFT) * loose;
		}
		double time = world.getTime() + delta;
		stayX = within(cam.x - lagX * loose - midX, Cosmos.EARTH);
		stayZ = within(cam.z - lagZ * loose - midZ, Cosmos.EARTH);
		stayHigh = height - Voyage.START;
		spin.rotation(lean(height));
		earth.set((float) (stayX / Cosmos.EARTH), 1 + height / Cosmos.EARTH, (float) (stayZ / Cosmos.EARTH));
		if (way > -.05f) Frame.edge((float) -stayX, (float) -stayZ, Cosmos.EARTH + 30_000 * MathHelper.square(1 - smooth(-.05f, .16f, way)));
		moon.set(Voyage.DIRECTION).mul(-Cosmos.DISTANCE / Cosmos.MOON).add(0, (Cosmos.EARTH + height) / Cosmos.MOON, 0);
		moonSpin.set(face());
		drift = (float) (time % 1_200_000 * .0000016);
		sky(world.getSkyAngle(delta) * MathHelper.TAU);
		light = .22f + .78f * MathHelper.clamp(sun.y * 2 + .5f, 0, 1);
	}

	/** Sun and stars turn together around the axis of the sky. */
	private static void sky(float angle) {
		float tilt = tilt();
		sun.set(-MathHelper.sin(angle), MathHelper.cos(angle) * MathHelper.cos(tilt), MathHelper.cos(angle) * MathHelper.sin(tilt));
		heaven.rotationX(tilt).rotateY(-MathHelper.HALF_PI).rotateX(angle).transpose();
	}
}
