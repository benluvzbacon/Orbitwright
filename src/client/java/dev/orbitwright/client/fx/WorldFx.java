package dev.orbitwright.client.fx;

import dev.orbitwright.multiverse.Homes;
import dev.orbitwright.config.OwConfig;
import dev.orbitwright.registry.ModParticles;
import dev.orbitwright.suit.*;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Beams that reach from a suit into the world. */
public final class WorldFx {
	public static void init() {
		WorldRenderEvents.AFTER_ENTITIES.register(WorldFx::render);
	}

	private static void render(WorldRenderContext ctx) {
		VertexConsumerProvider buffers = ctx.consumers();
		if (buffers == null) return;
		MinecraftClient mc = MinecraftClient.getInstance();
		Vec3d cam = ctx.camera().getPos();
		float delta = ctx.tickCounter().getTickDelta(true);
		for (PlayerEntity p : ctx.world().getPlayers()) {
			if (p != mc.cameraEntity || ctx.camera().isThirdPerson()) plasma(buffers, p, cam, delta);
			if (p instanceof net.minecraft.client.network.AbstractClientPlayerEntity a && !p.isInvisible() && (p != mc.cameraEntity || ctx.camera().isThirdPerson())) dev.orbitwright.client.suit.SuitAnim.of(a).drawWake(buffers, a, cam, delta);
			Strands.render(buffers, p, cam, delta, p == mc.cameraEntity && !ctx.camera().isThirdPerson());
			boolean corebeam = SuitFlag.COREBEAM_FIRE.on(p), laser = SuitFlag.SPECIAL.on(p);
			if (!corebeam && !laser) continue;
			SuitType chest = SuitLoadout.of(p).suit();
			if (chest == null) continue;
			boolean self = p == mc.cameraEntity && !ctx.camera().isThirdPerson();
			float time = p.age + delta;
			Vec3d shift = p.getLerpedPos(delta).subtract(p.getPos());
			if (corebeam) {
				Vec3d from = self ? cam.add(p.getRotationVec(delta).multiply(.9)).add(0, -.62, 0) : SuitAbilities.chest(p).add(shift);
				Fx.beam(buffers, from.subtract(cam), end(p, SuitAbilities.COREBEAM_RANGE, delta).subtract(cam), (chest == SuitType.MK_44 ? .34f : .2f) * (self ? .55f : 1), chest.thrusterColor, 1, time, !self);
			} else if (chest.has(Ability.WRIST_LASER)) {
				Vec3d from = SuitAbilities.palm(p, false).add(shift);
				Fx.beam(buffers, from.subtract(cam), end(p, SuitAbilities.LASER_RANGE, delta).subtract(cam), .03f, 0xFF3A30, 1, time, true);
			}
		}
	}

	private static Vec3d end(PlayerEntity p, double range, float delta) {
		Vec3d from = p.getCameraPosVec(delta), to = from.add(p.getRotationVec(delta).multiply(range));
		net.minecraft.util.hit.BlockHitResult hit = p.getWorld().raycast(new net.minecraft.world.RaycastContext(from, to, net.minecraft.world.RaycastContext.ShapeType.COLLIDER, net.minecraft.world.RaycastContext.FluidHandling.NONE, p));
		return hit.getType() == net.minecraft.util.hit.HitResult.Type.MISS ? to : hit.getPos();
	}

	/** How hot the air in front of a falling suit is: fast, in the thickening air between space and the clouds. */
	private static float heat(PlayerEntity p) {
		double edge = OwConfig.spaceAltitude(), y = p.getY(), fall = p.prevY - y;
		if (!Homes.is(p.getWorld()) || fall < 1 || fall > 20 || y > edge || y < 330 || SuitLoadout.of(p).isEmpty()) return 0;
		double way = (y - 330) / (edge - 330);
		return (float) (MathHelper.clamp((fall - 1) * 1.6, 0, 1) * MathHelper.clamp((1 - way) * 6, 0, 1) * MathHelper.clamp((way - .12) * 5, 0, 1));
	}

	/** Glowing plasma that wraps the suit and trails behind it. */
	private static void plasma(VertexConsumerProvider buffers, PlayerEntity p, Vec3d cam, float delta) {
		float heat = heat(p);
		if (heat < .03f) return;
		Vector3f back = new Vector3f((float) (p.prevX - p.getX()), (float) (p.prevY - p.getY()), (float) (p.prevZ - p.getZ())).normalize();
		Vec3d at = p.getLerpedPos(delta).add(0, .95, 0).subtract(cam);
		Matrix4f m = new Matrix4f().translate((float) at.x, (float) at.y, (float) at.z).rotate(new Quaternionf().rotationTo(new Vector3f(0, 1, 0), back));
		float time = p.age + delta;
		Fx.flame(buffers, m, 0, -1.7f, 0, .85f, 5.5f, 0xFF7A24, heat * .5f, time);
		Fx.flame(buffers, m, 0, -1.5f, 0, .5f, 3.4f, 0xFFB45A, heat * .32f, time + 40);
		Vec3d nose = at.subtract(back.x * 1.4, back.y * 1.4, back.z * 1.4);
		Fx.halo(buffers, (float) nose.x, (float) nose.y, (float) nose.z, 1.7f, 0xFF8A34, heat * .38f);
	}

	/** Falling out of space at speed: the air in front of the suit burns. */
	private static void reentry(World world, PlayerEntity p) {
		float heat = heat(p);
		if (heat < .1f) return;
		double fall = p.prevY - p.getY();
		Vec3d v = new Vec3d(p.getX() - p.prevX, -fall, p.getZ() - p.prevZ), dir = v.normalize(), front = p.getPos().add(0, .9, 0).add(dir.multiply(p == MinecraftClient.getInstance().cameraEntity && MinecraftClient.getInstance().options.getPerspective().isFirstPerson() ? 4 : 1.2)).add(v);
		for (int i = 0; i < 10 * heat; i++) {
			double a = world.random.nextDouble() * MathHelper.TAU, r = .25 + world.random.nextDouble() * .75;
			Vec3d side = dir.crossProduct(new Vec3d(Math.cos(a), 0, Math.sin(a))).normalize().multiply(r);
			world.addParticle(ModParticles.SPARK, front.x + side.x, front.y + side.y - r * .3, front.z + side.z, v.x * .8 + side.x * .12, v.y * .8 + side.y * .12, v.z * .8 + side.z * .12);
		}
	}

	public static void tick(World world) {
		for (PlayerEntity p : world.getPlayers()) {
			reentry(world, p);
			if (!SuitFlag.COREBEAM_FIRE.on(p)) continue;
			Vec3d end = SuitAbilities.beamEnd(p, SuitAbilities.COREBEAM_RANGE), look = p.getRotationVector();
			for (int i = 0; i < 4; i++) world.addParticle(i % 2 == 0 ? ModParticles.PLASMA : ModParticles.SPARK, end.x, end.y, end.z, -look.x * .2 + world.random.nextGaussian() * .15, -look.y * .2 + world.random.nextGaussian() * .15 + .05, -look.z * .2 + world.random.nextGaussian() * .15);
			if (p.age % 5 == 0) world.addParticle(ModParticles.SHOCKWAVE, end.x - look.x * .1, end.y - look.y * .1, end.z - look.z * .1, look.x, look.y, look.z);
			if (MathHelper.nextInt(world.random, 0, 3) == 0) {
				Vec3d c = SuitAbilities.chest(p);
				world.addParticle(ModParticles.ARC, c.x + look.x * .4, c.y, c.z + look.z * .4, 0, 0, 0);
			}
		}
	}
}
