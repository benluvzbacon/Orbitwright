package dev.orbitwright.client.control;

import dev.orbitwright.config.OwConfig;
import dev.orbitwright.registry.ModSounds;
import dev.orbitwright.space.Space;
import dev.orbitwright.suit.*;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/** Flight model of the local pilot: thrust towards where the pilot looks, momentum, hover assist, soft landings. */
public final class SuitFlight {
	private static int ticks;
	private static boolean landing, lifts;

	/** Ticks since take-off, 0 on foot. */
	public static int ticks() {
		return ticks;
	}

	public static void idle(PlayerEntity player) {
		if (!SuitFlag.FLYING.on(player)) {
			ticks = 0;
			landing = false;
		}
	}

	public static boolean travel(PlayerEntity player) {
		if (!(player instanceof ClientPlayerEntity p) || !p.isMainPlayer()) return false;
		SuitType suit = SuitLoadout.of(p).type(SuitSlot.LEFT_LEG);
		if (suit == null) return false;
		MinecraftClient mc = MinecraftClient.getInstance();
		SuitType.Flight f = suit.flight;
		boolean playing = mc.currentScreen == null;
		boolean up = playing && mc.options.jumpKey.isPressed(), down = playing && mc.options.sneakKey.isPressed();
		boolean hover = SuitFlag.HOVER.on(p), boost = SuitFlag.BOOST.on(p) && !hover, emergency = SuitFlag.EMERGENCY.on(p), canHover = suit.has(Ability.HOVER);
		Space.Zone zone = Space.zone(p);
		boolean airless = zone != Space.Zone.AIR;
		double speedK = OwConfig.flightSpeed() * (zone == Space.Zone.DEEP ? 1.6 : 1) * (p.isTouchingWater() ? .45 : 1) * (1 + .06 * SuitManager.upgrades(p).thrusters()), accelK = OwConfig.flightAcceleration() * (1 + .08 * SuitManager.upgrades(p).thrusters());
		double max = (hover ? f.cruise() * .32 : boost ? f.boost() : f.cruise()) * speedK;
		ticks++;
		float ice = dev.orbitwright.suit.Icing.burden(p);                   // slower, and late to answer
		max *= 1 - .38 * ice;
		accelK *= 1 - .50 * ice;

		float fwd = Math.signum(p.input.movementForward), strafe = Math.signum(p.input.movementSideways);
		Vec3d look = p.getRotationVector();
		if (hover) look = new Vec3d(look.x, 0, look.z).normalize();       // hover holds altitude
		float yaw = p.getYaw() * MathHelper.RADIANS_PER_DEGREE;
		Vec3d left = new Vec3d(MathHelper.cos(yaw), 0, MathHelper.sin(yaw));
		Vec3d wish = look.multiply(fwd > 0 ? 1 : fwd < 0 ? -.55 : 0).add(left.multiply(strafe * .7));
		if (wish.lengthSquared() > 1) wish = wish.normalize();
		Vec3d goal = wish.multiply(max);
		double climb = f.climb() * (1 - .45 * ice) * speedK * (hover ? .5 : boost ? 1.4 : 1);
		if (up) goal = goal.add(0, climb, 0);
		if (ticks == 1) lifts = p.isOnGround();
		if (lifts && canHover && !up && !down && ticks <= 12) goal = goal.add(0, climb * .5, 0);       // off the ground by itself, and waiting there
		if (down) goal = goal.add(0, -climb * .85, 0);
		Vec3d v = p.getVelocity();
		double rate = 1 - f.drag();
		boolean braking = goal.lengthSquared() < 1e-4;
		if (braking && !hover && airless) rate *= zone == Space.Zone.MOON ? .12 : .2;      // nothing to slow the suit down out there
		if (emergency) {                                                    // brake the fall as hard as the thrusters can
			v = new Vec3d(v.x * .9, v.y * .62 + Math.max(0, goal.y) * .1, v.z * .9);
		} else if (canHover) {
			Vec3d dv = goal.subtract(v).multiply(Math.min(1, rate * accelK * (hover ? 2.6 : braking ? 1.5 : 1.25)));
			double cap = f.accel() * accelK * (boost ? 2.1 : 1) * (goal.lengthSquared() > v.lengthSquared() ? 1 : 1.6), len = dv.length();
			if (len > cap) dv = dv.multiply(cap / len);
			v = v.add(dv);
			if (zone == Space.Zone.MOON && !hover && !up) v = v.add(0, suit.has(Ability.GROUND_SLAM) ? -.011 : -.008, 0);      // no wing and no air: without thrust the Moon wins
			if (braking && !down) v = v.add(0, MathHelper.sin(p.age * .13f) * .0016, 0);        // tiny drift, thrusters are never perfectly still
		} else {                                                            // MK 1: raw rockets, only burning while Space is held
			if (up) {
				Vec3d dv = goal.subtract(v).multiply(rate * accelK * 1.6);
				double cap = f.accel() * accelK * 1.8, len = dv.length();
				if (len > cap) dv = dv.multiply(cap / len);
				v = v.add(dv);
			} else v = new Vec3d(v.x * .985 + wish.x * .008, v.y * .985 - (zone == Space.Zone.MOON ? .008 : zone == Space.Zone.AIR ? .045 : 0), v.z * .985 + wish.z * .008);
		}

		double floor = height(p, 6);
		if (floor < 6 && v.y < 0 && zone != Space.Zone.DEEP && !boost && wish.y > -.6) {                // ground effect: always slow enough for the legs
			double limit = .10 + floor * .13;
			if (v.y < -limit) v = new Vec3d(v.x, Math.max(-limit, v.y * .80 - limit * .1), v.z);
		}
		if (ice > .35f && !p.isOnGround()) {                               // the thrusters stutter
			double k = (ice - .35) * .05;
			v = v.add(p.getRandom().nextGaussian() * k, (p.getRandom().nextGaussian() - .35) * k, p.getRandom().nextGaussian() * k);
		}
		landing = down && floor < 4;
		double before = v.length();
		p.setVelocity(v);
		p.move(MovementType.SELF, v);
		p.limbAnimator.updateLimbs(0, .4f);
		if (p.isOnGround() && !up && ticks > 6 && v.y <= 0) land(p, before);
		return true;
	}

	public static boolean landing() {
		return landing;
	}

	private static double height(PlayerEntity p, double max) {
		BlockHitResult hit = p.getWorld().raycast(new RaycastContext(p.getPos(), p.getPos().add(0, -max, 0), RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, p));
		return hit.getType() == HitResult.Type.MISS ? max : p.getY() - hit.getPos().y;
	}

	private static void land(ClientPlayerEntity p, double speed) {
		Controls.send(SuitAction.FLIGHT_OFF, true, 0);
		ticks = -20;                                                       // wait for the server before asking again
		if (speed < .55) return;
		p.playSound(ModSounds.SLAM, .6f, 1.3f);
		BlockState ground = p.getWorld().getBlockState(p.getBlockPos().down());
		if (!ground.isAir()) for (int i = 0; i < 40; i++) {
			double a = i / 40.0 * Math.PI * 2;
			p.getWorld().addParticle(new BlockStateParticleEffect(ParticleTypes.BLOCK, ground), p.getX() + Math.cos(a) * .7, p.getY() + .1, p.getZ() + Math.sin(a) * .7, Math.cos(a) * .3, .12, Math.sin(a) * .3);
		}
	}
}
