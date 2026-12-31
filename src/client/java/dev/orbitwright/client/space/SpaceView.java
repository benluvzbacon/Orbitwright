package dev.orbitwright.client.space;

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
 * Where the camera is in the cosmos. Bodies have places and sizes of their own, in units of their radius, so nothing in the sky
 * depends on the render distance, and a step to the side moves the Earth by as much as a step to the side should.
 */
public final class SpaceView {
	/** 0..1: fog opened and planet shown, terrain replaced by the map, sky black, haze left, light and colours of space. */
	static float open, melt, dark, haze, space;
	/** 0..1: how far the planet itself has faded in since its map arrived. */
	static float shown;
	/** Height above the sea the planet is seen from, true height, render distance in blocks. */
	static float height, above, reach;

	/** Camera relative to the centre of each body, in its radii, along the axes of the world. */
	static final Vector3f earth = new Vector3f(0, 1.1f, 0), moon = new Vector3f(0, 60, 0), sun = new Vector3f(0, 1, 0);
	/** Axes of the world -> axes of the chart of the Earth (now and before), of the Moon, of the stars. */
	static final Matrix4f spin = new Matrix4f(), spinOld = new Matrix4f(), moonSpin = new Matrix4f(), heaven = new Matrix4f();
	/** How far the clouds have drifted, light on the ground, weight of the chart of the land below. */
	static float drift, light, chart;

	/** Over the Earth, on the way to the Moon, on the Moon, or none of them. */
	enum Mode { NONE, ORBIT, DEEP, MOON }

	static Mode mode = Mode.NONE;
	/** Real terrain is not drawn: the pilot is so high that the modelled land looks better. */
	static boolean hide;
	/** The land of the Moon: axes of the Moon -> axes of this world, camera over the column it is bent around, that column, flat part, how much is there. */
	static final Matrix4f landing = new Matrix4f();
	static final Vector3f landEye = new Vector3f();
	static double landX, landZ;
	static float landFlat, landShown;
	/** Part of the way to the Moon. */
	static double progress;

	/** Place on the chart the pilot left the Earth from. */
	private static double stayX, stayZ;

	private static float ground = Float.NaN;
	private static long asked;
	/** Blocks flown in space that the planet below has not moved along with. */
	private static double lagX, lagZ;
	private static Vec3d last = Vec3d.ZERO;

	/** 0..1: the distant land covers the real blocks. */
	static float over;

	/** Height from which the ground bends: up to there the Earth is as flat as it looks. */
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
		float dip = (float) Math.acos(1 / Math.max(1.0001f, earth.length())), rise = (float) Math.asin(MathHelper.clamp(new Vector3f(earth).normalize().dot(sun), -1, 1));
		return .22f + .78f * smooth(-dip - .03f, -dip + .06f, rise);
	}

	static void off() {
		open = melt = dark = shown = space = landShown = over = 0;
		Frame.bend = Frame.flat = 0;
		hide = false;
		mode = Mode.NONE;
		ground = Float.NaN;
	}

	static void update(Camera camera, float delta) {
		MinecraftClient mc = MinecraftClient.getInstance();
		ClientWorld world = mc.world;
		if (world == null || !beyond(world) && (world.getRegistryKey() != World.OVERWORLD || !OwConfig.get().hud.spaceView) || !SpaceShaders.ready() || camera.getSubmersionType() != CameraSubmersionType.NONE
				|| camera.getFocusedEntity() instanceof LivingEntity e && (e.hasStatusEffect(StatusEffects.BLINDNESS) || e.hasStatusEffect(StatusEffects.DARKNESS))) {
			off();
			return;
		}
		SkyTextures.prepare();
		over = 0;
		Frame.bend = Frame.flat = 0;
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
		bodies(world, delta, place, turn, back, s);
		landing(place, smooth(.80f, .90f, (float) s));
	}

	private static void bodies(ClientWorld world, float delta, Vector3d place, Quaternionf turn, Quaternionf back, double s) {
		open = 1;
		arrive(stayX, stayZ);
		open = shown;
		melt = dark = space = 1;
		haze = 0;
		Vector3d v = turn.transform(new Vector3d(place)).div(Cosmos.EARTH);
		earth.set((float) v.x, (float) v.y, (float) v.z);
		turn.transform(new Vector3d(place).sub(Voyage.moonCentre()), v).div(Cosmos.MOON);
		moon.set((float) v.x, (float) v.y, (float) v.z);
		height = above = (float) (place.length() - Cosmos.EARTH);
		chart = 1 - smooth(.04f, .35f, (float) s);
		double time = world.getTime() + delta;
		float swing = MathHelper.lerp(smooth(.05f, .6f, (float) s), 1, 6);
		double around = Math.sin(time * Math.PI * 2 / 18000) * 700 * swing;    // seen from far away more of the turning Earth goes by
		Matrix4f axes = new Matrix4f().rotation(back);
		if (Planet.now != null) turned(stayX - around - Planet.now.x, stayZ - around * .22 - Planet.now.z).mul(axes, spin);
		if (Planet.before != null) turned(stayX - around - Planet.before.x, stayZ - around * .22 - Planet.before.z).mul(axes, spinOld);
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
		landFlat = 0;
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
		landFlat = reach * .9f * (1 - smooth(335, 600, high));
		landShown = own ? 0 : 1;
		LunarLand.follow(cam.x, cam.z, high > 220);
		Frame.flat = landFlat;
		Frame.bend = (.4f + .6f * smooth(335, 600, high)) / Cosmos.MOON;
	}

	/** The side of the Moon that always looks at the Earth. */
	private static Matrix4f face() {
		return new Matrix4f().rotation(new Quaternionf().rotationTo(new Vector3f(Voyage.DIRECTION).negate(), new Vector3f(0, 1, 0)));
	}

	/** Over the Overworld, from the ground to the edge of space and beyond, as a function of the height alone. */
	private static void orbit(MinecraftClient mc, ClientWorld world, Camera camera, float delta) {
		mode = Mode.ORBIT;
		hide = false;
		landShown = 0;
		Vec3d cam = camera.getPos();
		float y = (float) cam.y, sea = sea(world), edge = (float) OwConfig.spaceAltitude(), from = bends(world);
		float below = Math.max(sea, world.getTopY(Heightmap.Type.WORLD_SURFACE, camera.getBlockPos().getX(), camera.getBlockPos().getZ()));
		ground = Float.isNaN(ground) ? below : ground + (below - ground) * .02f;
		above = Math.max(1, y - sea);
		height = (float) Cosmos.altitude(above, edge - sea);
		float way = (y - from) / (edge - from), land = Horizon.grid().presence();
		// with distant land the globe is not needed before one can see it from outside; without it, it has to come when the ground bends
		open = land > 0 ? smooth(.62f, 1.0f, way) : smooth(from, from + 80, y);
		arrive(cam.x, cam.z);
		open *= shown;
		if (land > 0) {
			// the game stops drawing terrain that is further below than the render distance; before that the distant land lies over it
			over = land * Math.max(smooth(from, from + 50, y), smooth(.72f * reach, .92f * reach, y - ground));
			melt = over >= 1 ? 1 : 0;
			Frame.flat = reach * (1 - smooth(.10f, .45f, way));
			Frame.bend = smooth(0, .9f, way) / Cosmos.EARTH;
		} else melt = Math.max(smooth(.02f, .30f, way), open * smooth(.74f * reach, .94f * reach, above));
		dark = smooth(.05f, .90f, way);
		haze = 1 - smooth(-.05f, .62f, way);
		space = smooth(.14f, .74f, way);
		chart = 1;

		// Sideways the planet follows ever less of the way; what it has missed is caught up on the way down, behind the glow of the air.
		float loose = smooth(.45f, 1, way);
		double dx = cam.x - last.x, dz = cam.z - last.z;
		last = cam;
		if (loose <= 0 || dx * dx + dz * dz > 100 * 100) lagX = lagZ = 0;
		else {
			lagX += dx * (1 - Cosmos.DRIFT) * loose;
			lagZ += dz * (1 - Cosmos.DRIFT) * loose;
		}
		double time = world.getTime() + delta, turn = Math.sin(time * Math.PI * 2 / 18000) * 700;          // the Earth turns below
		double sx = cam.x - (lagX + turn) * loose, sz = cam.z - (lagZ + turn * .22) * loose;
		stayX = cam.x - lagX * loose;
		stayZ = cam.z - lagZ * loose;
		if (Planet.now != null) spin.set(turned(sx - Planet.now.x, sz - Planet.now.z));
		if (Planet.before != null) spinOld.set(turned(sx - Planet.before.x, sz - Planet.before.z));
		earth.set(0, 1 + height / Cosmos.EARTH, 0);
		moon.set(Voyage.DIRECTION).mul(-Cosmos.DISTANCE / Cosmos.MOON).add(0, (Cosmos.EARTH + height) / Cosmos.MOON, 0);
		moonSpin.set(face());
		drift = (float) (time % 1_200_000 * .0000016);
		sky(world.getSkyAngle(delta) * MathHelper.TAU);
		light = .22f + .78f * MathHelper.clamp(sun.y * 2 + .5f, 0, 1);
	}

	/** The chart rolled so that this place (relative to its centre) is on top. */
	private static Matrix4f turned(double x, double z) {
		double d = Math.sqrt(x * x + z * z);
		return d < 1e-3 ? new Matrix4f() : new Matrix4f().rotation(new Quaternionf().rotationAxis((float) (d / Cosmos.EARTH), (float) (z / d), 0, (float) (-x / d)));
	}

	/** Sun and stars turn together around the axis of the sky. */
	private static void sky(float angle) {
		float tilt = tilt();
		sun.set(-MathHelper.sin(angle), MathHelper.cos(angle) * MathHelper.cos(tilt), MathHelper.cos(angle) * MathHelper.sin(tilt));
		heaven.rotationX(tilt).rotateY(-MathHelper.HALF_PI).rotateX(angle).transpose();
	}
}
