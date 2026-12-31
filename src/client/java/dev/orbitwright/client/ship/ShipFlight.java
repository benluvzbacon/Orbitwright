package dev.orbitwright.client.ship;

import dev.orbitwright.client.cinema.Director;
import dev.orbitwright.client.control.OwKeys;
import dev.orbitwright.client.horizon.Horizon;
import dev.orbitwright.entity.StarshipEntity;
import dev.orbitwright.net.ShipPayload;
import dev.orbitwright.space.Space;
import dev.orbitwright.space.Voyage;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.MovementType;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/**
 * Flight model of the shuttle on the computer of its pilot. The nose follows the view, engines push where the nose points; near the
 * ground it stands on its thrusters. Between the worlds the computer keeps it on course.
 */
public final class ShipFlight {
	private static int told = -1, flown = -1;
	private static boolean boost, guided, trigger;
	private static Vec3d course;

	/** The pilot's hands are at the guns, not at the blocks around the ship. */
	public static void init() {
		net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback.EVENT.register((mc, p, clicks) -> {
			StarshipEntity s = StarshipEntity.of(p);
			return s != null && s.pilot() == p;
		});
	}

	/** Is the course computer steering? */
	public static boolean guided() {
		return guided;
	}

	/** Keys that work in every seat. */
	public static void keys(ClientPlayerEntity p) {
		while (OwKeys.FLIGHT.wasPressed()) if (StarshipEntity.of(p) != null) ClientPlayNetworking.send(new ShipPayload(ShipPayload.LEAVE));
	}

	static double cruise(Space.Zone zone, double y) {
		return switch (zone) {
			case AIR -> 1.6 * thin(y, 220, 640);
			case ORBIT -> 2.7;
			case DEEP -> 4;
			case MOON -> 1.6 * thin(y, 240, 560);
		};
	}

	static double full(Space.Zone zone, double y) {
		return switch (zone) {
			case AIR -> 3.2 * thin(y, 220, 640);
			case ORBIT -> 5.2;
			case DEEP -> 10;
			case MOON -> 2.8 * thin(y, 240, 560);
		};
	}

	private static double thin(double y, double from, double to) {
		return 1 + .85 * MathHelper.clamp((y - from) / (to - from), 0, 1);
	}

	public static void fly(StarshipEntity s) {
		MinecraftClient mc = MinecraftClient.getInstance();
		ClientPlayerEntity p = mc.player;
		if (p == null || s.pilot() != p) return;
		boolean playing = mc.currentScreen == null;
		float fwd = playing ? Math.signum(p.input.movementForward) : 0, side = playing ? Math.signum(p.input.movementSideways) : 0;
		boolean up = playing && mc.options.jumpKey.isPressed(), down = playing && mc.options.sneakKey.isPressed();
		boolean full = playing && fwd > 0 && mc.options.sprintKey.isPressed();
		if (full != boost || told != s.getId()) {
			if (full && !boost) Director.shake(.45f);
			boost = full;
			told = s.getId();
			ClientPlayNetworking.send(new ShipPayload(full ? ShipPayload.BOOST : ShipPayload.CRUISE));
		}
		boolean fire = playing && mc.options.attackKey.isPressed();
		if (fire != trigger) ClientPlayNetworking.send(new ShipPayload(fire ? ShipPayload.FIRE : ShipPayload.CEASE));
		trigger = fire;
		Space.Zone zone = Space.zone(s);
		boolean loose = zone == Space.Zone.ORBIT || zone == Space.Zone.DEEP, landed = !loose && s.landed(), wet = !loose && s.isSubmergedIn(net.minecraft.registry.tag.FluidTags.WATER);
		double y = s.getY(), low = loose ? 64 : s.height(20), drag = wet ? .3 : 1, max = (full ? full(zone, y) : cruise(zone, y)) * drag;
		Vec3d v = s.getVelocity();

		// between the worlds the view is carried along the curve, so that "ahead" stays ahead
		Vec3d way = null;
		guided = false;
		if (zone == Space.Zone.DEEP) {
			double at = Voyage.progress(s.getPos());
			Vec3d heading = Voyage.heading(at);
			double along = p.getRotationVector().dotProduct(heading);
			Vec3d on = heading.multiply(along < 0 ? -1 : 1);
			if (course != null && flown == s.getId() && course.dotProduct(on) > .8) {
				p.setYaw(p.getYaw() + MathHelper.wrapDegrees(yaw(on) - yaw(course)));
				p.setPitch(MathHelper.clamp(p.getPitch() + pitch(on) - pitch(course), -90, 90));
			}
			course = on;
			if (Math.abs(along) > .6) {
				Vec3d off = Voyage.point(at).subtract(s.getPos()).multiply(.012);
				way = on.add(off.length() > .5 ? off.multiply(.5 / off.length()) : off).normalize();
				guided = fwd > 0;
			}
		} else course = null;
		flown = s.getId();

		// where the nose goes
		boolean steering = !landed && (fwd != 0 || side != 0 || up && !loose);
		float want = steering ? MathHelper.clamp(MathHelper.wrapDegrees(p.getYaw() - s.getYaw()) * .15f, -6.5f, 6.5f) : 0;
		s.turnYaw += (want - s.turnYaw) * .24f;
		float nose = fwd > 0 ? MathHelper.clamp(p.getPitch(), -84, 84) : loose ? s.getPitch() : 0;
		if (!loose && low < 7 && nose > 4) nose = 4;                       // no digging
		if (landed) nose = 0;
		s.turnPitch += (MathHelper.clamp((nose - s.getPitch()) * .14f, -5, 5) - s.turnPitch) * .26f;
		s.setYaw(s.getYaw() + s.turnYaw);
		s.setPitch(MathHelper.clamp(s.getPitch() + s.turnPitch, -88, 88));

		// what the engines do
		Vec3d ahead = Vec3d.fromPolar(s.getPitch(), s.getYaw());
		if (way != null && guided) ahead = ahead.lerp(way, .85).normalize();
		float a = s.getYaw() * MathHelper.RADIANS_PER_DEGREE;
		double lift = cruise(zone, y) * .62 * drag;
		Vec3d goal = ahead.multiply(fwd > 0 ? max : fwd < 0 ? -max * .35 : 0).add(new Vec3d(MathHelper.cos(a), 0, MathHelper.sin(a)).multiply(side * cruise(zone, y) * .5));
		if (up) goal = goal.add(0, full ? lift * 1.5 : lift, 0);
		if (down) goal = goal.add(0, -lift, 0);
		if (fwd > 0 && !loose && low < 2.5) goal = new Vec3d(goal.x * .35, Math.max(goal.y, .28), goal.z * .35);      // off the ground first
		if (wet && !down) goal = goal.add(0, .16, 0);                         // it would rather swim
		boolean idle = goal.lengthSquared() < 1e-5;
		if (landed && !up && fwd <= 0) {
			v = new Vec3d(v.x * .6, s.isTouchingWater() ? 0 : -.04, v.z * .6);
		} else {
			double cap = switch (zone) {
				case DEEP -> full ? .26 : .16;
				case ORBIT -> full ? .17 : .10;
				default -> full ? .12 : .075;
			};
			Vec3d dv = goal.subtract(v).multiply(idle && loose ? .035 : .13);
			double l = dv.length();
			if (l > cap * (idle ? 1.4 : 1)) dv = dv.multiply(cap * (idle ? 1.4 : 1) / l);
			v = v.add(dv);
			if (idle && !loose) v = v.add(0, MathHelper.sin(s.age * .09f) * .0012, 0);
		}
		if (!loose && v.y < 0 && !landed) {                                  // the ground comes no faster than the engines can take
			double limit = .07 + low * .115;
			if (low < 20 && v.y < -limit) v = new Vec3d(v.x, v.y + (-limit - v.y) * .6, v.z);
		}
		if (!loose) v = room(s, v);
		if (zone == Space.Zone.DEEP) {
			if (!loaded(s, v)) v = Vec3d.ZERO;
		} else if (!loaded(s, v) || !loaded(s, v.multiply(8))) v = unseen(s, v);
		if (v.lengthSquared() < 1e-7) v = Vec3d.ZERO;
		s.setVelocity(v);
		s.move(MovementType.SELF, v);
	}

	/**
	 * The land ahead is still being made. The map of the distant land says how high it will be, so the ship passes over it at a safe
	 * height, and climbs first if it is lower than that. Without a map it has to wait.
	 */
	private static Vec3d unseen(StarshipEntity s, Vec3d v) {
		double safe = s.getWorld().getTopY();
		int known = Integer.MIN_VALUE;
		for (int i = 0; i <= 16 && known != Integer.MAX_VALUE; i += 4) known = Math.max(known, Horizon.top(s.getX() + v.x * i, s.getZ() + v.z * i));
		if (known != Integer.MAX_VALUE) safe = Math.min(safe, known + 44);      // trees and houses are not on the map
		else if (s.getY() < safe) return loaded(s, v) ? v.multiply(.9) : new Vec3d(0, v.y, 0);
		if (s.getY() >= safe) return new Vec3d(v.x, Math.max(v.y, safe - s.getY()), v.z);
		double k = loaded(s, v) ? .94 : 0;
		return new Vec3d(v.x * k, Math.max(v.y, Math.min(1.1, .25 + (safe - s.getY()) * .1)), v.z * k);
	}

	private static boolean loaded(StarshipEntity s, Vec3d by) {
		return s.getWorld().getChunkManager().isChunkLoaded(MathHelper.floor(s.getX() + by.x) >> 4, MathHelper.floor(s.getZ() + by.z) >> 4);
	}

	/** Hull and wings are longer than the box the game knows about: brakes before the nose touches anything. */
	private static Vec3d room(StarshipEntity s, Vec3d v) {
		double flat = Math.sqrt(v.x * v.x + v.z * v.z);
		if (flat < .02) return v;
		Vec3d dir = new Vec3d(v.x / flat, 0, v.z / flat), nose = Vec3d.fromPolar(0, s.getYaw()), across = new Vec3d(-dir.z, 0, dir.x);
		double k = dir.dotProduct(nose), reach = Math.sqrt(k * k * (k > 0 ? 7.6 * 7.6 : 6.4 * 6.4) + (1 - k * k) * 5.6 * 5.6), free = 99;
		for (int i = -1; i <= 1; i++) {
			Vec3d from = s.getPos().add(0, 1.5, 0).add(across.multiply(i * 1.8)), to = from.add(dir.multiply(reach + flat * 9)).add(0, v.y / flat * reach, 0);
			HitResult hit = s.getWorld().raycast(new RaycastContext(from, to, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, s));
			if (hit.getType() != HitResult.Type.MISS) free = Math.min(free, hit.getPos().distanceTo(from) - reach);
		}
		double limit = Math.max(0, free * .14);
		return flat <= limit ? v : new Vec3d(dir.x * limit, v.y, dir.z * limit);
	}

	private static float yaw(Vec3d d) {
		return (float) MathHelper.atan2(-d.x, d.z) * MathHelper.DEGREES_PER_RADIAN;
	}

	private static float pitch(Vec3d d) {
		return (float) -Math.asin(MathHelper.clamp(d.y, -1, 1)) * MathHelper.DEGREES_PER_RADIAN;
	}

	private ShipFlight() {}
}
