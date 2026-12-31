package dev.orbitwright.client.render;

import dev.orbitwright.cinema.Track;
import dev.orbitwright.client.cinema.Cinema;
import dev.orbitwright.client.cinema.Director;
import dev.orbitwright.client.fx.Fx;
import dev.orbitwright.client.mesh.Mesh;
import dev.orbitwright.client.mesh.MeshPose;
import dev.orbitwright.client.mesh.MeshRenderer;
import dev.orbitwright.client.mesh.Meshes;
import dev.orbitwright.client.suit.Mech;
import dev.orbitwright.client.suit.SuitRig;
import dev.orbitwright.entity.OrbitalPodEntity;
import dev.orbitwright.orbital.Descent;
import dev.orbitwright.registry.ModParticles;
import dev.orbitwright.registry.ModSounds;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * The delivery from orbit: a glint, a fireball with a trail, engines, touchdown, two shells that swing open around the armour.
 * It is drawn where it really is; what lies beyond the drawing distance is brought closer and made smaller by the same factor,
 * which looks the same.
 */
public final class PodRenderer extends EntityRenderer<OrbitalPodEntity> {
	/** Everything of this kind the client knows about. */
	public static final Set<OrbitalPodEntity> PODS = new LinkedHashSet<>();
	private static final float[][] ENGINES = {{22.3f, 14, 0, 4.6f, 62}, {-22.3f, 14, 0, 4.6f, 62}, {9.9f, 17, 21, 2.7f, 36}, {-9.9f, 17, 21, 2.7f, 36}, {9.9f, 17, -21, 2.7f, 36}, {-9.9f, 17, -21, 2.7f, 36}, {0, 0, 0, 7, 84}};
	private final SuitRig rig = SuitRig.stand(SuitType.MK_44);

	public PodRenderer(EntityRendererFactory.Context ctx) {
		super(ctx);
	}

	public static void init() {
		ClientEntityEvents.ENTITY_LOAD.register((e, w) -> {
			if (e instanceof OrbitalPodEntity p) PODS.add(p);
		});
		ClientEntityEvents.ENTITY_UNLOAD.register((e, w) -> {
			if (e instanceof OrbitalPodEntity p) PODS.remove(p);
		});
	}

	@Override
	public Identifier getTexture(OrbitalPodEntity e) {
		return net.minecraft.client.texture.SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE;
	}

	/** A Mammoth that its pilot has left: lets them out, closes, stands up and flies home without any shell around it. */
	private void home(OrbitalPodEntity e, float t, float delta, MatrixStack matrices, VertexConsumerProvider buffers, int light) {
		float open = Track.smooth(2, 16, t) * (1 - Track.smooth(42, 60, t)), thrust = e.lift(t) > 0 || t > OrbitalPodEntity.TAKE_OFF - 6 ? 1.15f * Track.smooth(OrbitalPodEntity.TAKE_OFF - 6, OrbitalPodEntity.TAKE_OFF + 6, t) : 0;
		Vec3d cam = dispatcher.camera.getPos(), at = e.getLerpedPos(delta).add(0, e.lift(t), 0).subtract(cam), here = e.getLerpedPos(delta).subtract(cam);
		double d = at.length();
		float k = (float) Math.min(1, limit() / d);
		matrices.push();
		matrices.translate(at.x * k - here.x, at.y * k - here.y, at.z * k - here.z);
		matrices.scale(k, k, k);
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-e.getYaw()));
		armour(open, t, t, matrices, buffers, light);
		if (thrust > .02f) {
			matrices.push();
			matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180));
			matrices.scale(-Cinema.BODY * Mech.SIZE, -Cinema.BODY * Mech.SIZE, Cinema.BODY * Mech.SIZE);
			matrices.translate(0, -1.501f, 0);
			Cinema.jets(rig, matrices, buffers, SuitType.MK_44, thrust, e.age + delta);
			matrices.pop();
		}
		matrices.pop();
		float far = Track.smooth(60, 160, (float) d);
		if (far > 0) Fx.halo(buffers, (float) (at.x * k), (float) (at.y * k), (float) (at.z * k), (float) (d * k) * .022f, 0xCFE8FF, far * thrust * .8f);
	}

	/** 0 closed, 1 swung open. */
	private static float shells(OrbitalPodEntity.Phase phase, float t) {
		return switch (phase) {
			case APPROACH -> 0;
			case OPENING -> Track.Ease.SMOOTH.at(Track.ramp(10, Descent.OPENING - 6, t));
			case READY, OCCUPIED -> 1;
			case DEPARTING -> 1 - Track.Ease.SMOOTH.at(Track.ramp(0, 24, t));
			case LEAVING -> 0;
		};
	}

	private static float thrust(OrbitalPodEntity.Phase phase, float t) {
		return switch (phase) {
			case APPROACH -> Descent.thrust(t);
			case OPENING -> Descent.thrust(Descent.TIME + t);
			case DEPARTING -> 1.2f * Track.smooth(20, 34, t);
			default -> 0;
		};
	}

	private static double limit() {
		return MinecraftClient.getInstance().gameRenderer.getViewDistance() * .78;
	}

	private static Vec3d near(Vec3d p, double limit) {
		double d = p.length();
		return d > limit ? p.multiply(limit / d) : p;
	}

	@Override
	public void render(OrbitalPodEntity e, float yaw, float delta, MatrixStack matrices, VertexConsumerProvider buffers, int light) {
		Mesh mesh = Meshes.get("orbital_pod");
		if (mesh == null) return;
		OrbitalPodEntity.Phase phase = e.phase();
		float t = e.clock(delta), time = e.age + delta, thrust = thrust(phase, t);
		Vec3d cam = dispatcher.camera.getPos(), site = e.getLerpedPos(delta).subtract(cam), off = e.offset(delta), at = site.add(off);
		double limit = limit(), d = at.length();
		float k = (float) Math.min(1, limit / d);
		if (phase == OrbitalPodEntity.Phase.LEAVING) {
			home(e, t, delta, matrices, buffers, light);
			return;
		}
		boolean falling = phase == OrbitalPodEntity.Phase.APPROACH;
		if (falling || phase == OrbitalPodEntity.Phase.OPENING) contrail(e, falling ? t : Descent.TIME + t, site, limit, buffers);

		matrices.push();
		matrices.translate(-site.x, -site.y, -site.z);
		Matrix4f world = new Matrix4f(matrices.peek().getPositionMatrix());
		if (falling) marker(e, t, site, buffers);
		if (off.y > 6) light = net.minecraft.client.render.LightmapTextureManager.pack(thrust > .2f ? 9 : 2, 15);
		matrices.translate(at.x * k, at.y * k, at.z * k);
		matrices.scale(k, k, k);
		if (falling && t < Descent.RETRO + 60) {                               // base first along the path, upright once the engines have caught it
			Vec3d v = Descent.approach(t + 1, e.approachYaw()).subtract(Descent.approach(t, e.approachYaw()));
			Vector3f up = v.lengthSquared() < 1e-9 ? new Vector3f(0, 1, 0) : v.multiply(-1).normalize().toVector3f();
			matrices.multiply(new Quaternionf().slerp(new Quaternionf().rotationTo(new Vector3f(0, 1, 0), up), 1 - Track.smooth(Descent.RETRO - 5, Descent.RETRO + 55, t)));
		}
		float spin = falling ? (1 - Track.smooth(60, Descent.RETRO + 70, t)) * 200 : 0, rock = thrust * .5f * MathHelper.sin(time * 1.3f);
		matrices.push();
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-e.getYaw() + spin));
		matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(rock));
		if (d < 420 || k < 1 && d < 700) {
			float open = shells(phase, t);
			MeshPose p = mesh.pose();
			float hot = falling ? Descent.heat(t) : 0;
			p.rotate("shell_left", 0, 1.78f * open, 0).rotate("shell_right", 0, -1.78f * open, 0);
			p.tint("nozzle", MeshRenderer.scale(0xFFFFFF, .12f + .88f * Math.min(1, thrust + hot)));
			MeshRenderer.draw(mesh, p, matrices, buffers, light, OverlayTexture.DEFAULT_UV, MeshRenderer.View.WORLD);
			if ((phase == OrbitalPodEntity.Phase.OPENING && t > 8 || phase == OrbitalPodEntity.Phase.READY) && !e.worn(e.getWorld().getEntityById(e.ownerId()))) armour(phase == OrbitalPodEntity.Phase.READY ? 1 : Track.smooth(Descent.OPENING - 18, Descent.OPENING, t), t, -1, matrices, buffers, light);
		}
		// exhaust, cut off where it would go through the ground
		if (thrust > .02f) {
			MatrixStack.Entry m = matrices.peek();
			Matrix4f down = new Matrix4f(m.getPositionMatrix()).scale(1 / 16f, -1 / 16f, 1 / 16f);
			for (float[] n : ENGINES) {
				float room = (float) (off.y * 16 + n[1] + 6), len = Math.min(n[4] * Math.min(1.15f, thrust), room);
				Fx.flame(buffers, down, n[0], -n[1], n[2], n[3], len, 0x7FC4FF, Math.min(1, thrust), time + n[0]);
				Fx.flame(buffers, down, n[0], -n[1], n[2], n[3] * .7f, len * .6f, 0xFFD9A0, Math.min(1, thrust) * .8f, time * 1.3f + n[2]);
				Fx.halo(buffers, down, n[0], -n[1] + 3, n[2], n[3] / 16 * 2.6f * k, 0xBFE4FF, Math.min(1, thrust));
			}
		}
		float heat = falling ? Descent.heat(t) : 0;
		if (heat > .02f) {
			Matrix4f m = matrices.peek().getPositionMatrix();
			float f = (.9f + .1f * MathHelper.sin(time * 2.1f)) * (float) MathHelper.clamp(d / 170, 1, 5.5);   // the glowing air is far bigger than the shell
			Fx.flame(buffers, m, 0, -1.2f * f, 0, 2.7f * f, 34 * f, 0xFF6A1C, heat * .85f, time);
			Fx.flame(buffers, m, 0, -.9f * f, 0, 1.8f * f, 19 * f, 0xFFC070, heat * .8f, time * 1.4f + 30);
			Fx.halo(buffers, m, 0, -.8f, 0, 5.5f * f * k, 0xFF8A34, heat);
			Fx.halo(buffers, m, 0, -.6f, 0, 2.4f * k, 0xFFFFFF, heat * .9f);
		}
		matrices.pop();
		matrices.pop();

		// far away it is a point of light, never smaller than the eye can see
		if (falling) {
			Vec3d p = at.multiply(k);
			float r = (float) p.length(), tw = .72f + .28f * MathHelper.sin(time * .9f) * MathHelper.sin(time * .37f), cool = Track.smooth(0, 14, t) * (1 - Track.smooth(40, 90, t));
			Fx.halo(buffers, (float) p.x, (float) p.y, (float) p.z, r * (.034f + .022f * tw), 0xCFE8FF, cool * tw);
			Fx.halo(buffers, (float) p.x, (float) p.y, (float) p.z, r * .013f, 0xFFFFFF, cool);
			Fx.halo(buffers, (float) p.x, (float) p.y, (float) p.z, r * .10f, 0xFF7A28, heat * (.75f + .25f * tw));
			Fx.halo(buffers, (float) p.x, (float) p.y, (float) p.z, r * .035f, 0xFFF0D0, heat);
			Fx.halo(buffers, (float) p.x, (float) p.y, (float) p.z, r * (.05f + .02f * tw), 0xCFE8FF, Math.min(1, thrust) * Track.smooth(24, 90, (float) d) * .9f);
		}
		// light of the engines and the shock on the ground
		matrices.push();
		matrices.translate(0, .04f, 0);
		Matrix4f ground = matrices.peek().getPositionMatrix();
		float wash = thrust * (1 - Track.smooth(4, 34, (float) off.y));
		if (wash > .02f) {
			Fx.arc(buffers, ground, 0, 0, 0, 0, 3.2f, 0, MathHelper.TAU, 0xFFE0B8, wash * .55f, wash * .28f);
			Fx.arc(buffers, ground, 0, 0, 0, 3.2f, 8, 0, MathHelper.TAU, 0xFFC890, wash * .28f, 0);
		}
		if (phase == OrbitalPodEntity.Phase.OPENING && t < 22) {
			float u = t / 22, r = 2 + 13 * (1 - (1 - u) * (1 - u));
			Fx.arc(buffers, ground, 0, .1f, 0, r - 1.8f, r, 0, MathHelper.TAU, 0xFFF2DC, 0, .75f * (1 - u));
			Fx.arc(buffers, ground, 0, .1f, 0, r, r + .5f, 0, MathHelper.TAU, 0xFFF2DC, .75f * (1 - u), 0);
		}
		matrices.pop();
	}

	/** The armour waiting inside, folded away from the place of the pilot. */
	private void armour(float open, float t, float leaving, MatrixStack matrices, VertexConsumerProvider buffers, int light) {
		matrices.push();
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180));
		matrices.scale(-1, -1, 1);
		matrices.scale(Cinema.BODY * Mech.SIZE, Cinema.BODY * Mech.SIZE, Cinema.BODY * Mech.SIZE);
		matrices.translate(0, -1.501f, 0);
		Cinema.alone(rig, open, leaving);
		rig.power = leaving >= 0 ? .25f + .75f * Track.smooth(44, 70, leaving) : .3f + .12f * MathHelper.sin(t * .12f);
		rig.draw(matrices, buffers, light, OverlayTexture.DEFAULT_UV, MeshRenderer.View.WORLD);
		matrices.pop();
	}

	/** Where it will come down: a turning target on the ground. */
	private static void marker(OrbitalPodEntity e, float t, Vec3d site, VertexConsumerProvider buffers) {
		Matrix4f m = new Matrix4f().translate((float) site.x, (float) site.y + .06f, (float) site.z);
		float in = Track.smooth(4, 24, t) * (1 - Track.smooth(Descent.TIME - 24, Descent.TIME - 6, t)), left = 1 - t / Descent.TIME, spin = t * .05f, blink = t > Descent.RETRO ? .65f + .35f * MathHelper.sin(t * .8f) : 1;
		if (in < .02f) return;
		int c = t > Descent.RETRO ? 0xFF5A40 : 0x5FD8FF;
		for (int i = 0; i < 4; i++) Fx.arc(buffers, m, 0, 0, 0, 2.35f, 2.5f, spin + i * MathHelper.HALF_PI + .2f, spin + (i + 1) * MathHelper.HALF_PI - .2f, c, .85f * in * blink, .85f * in * blink);
		Fx.arc(buffers, m, 0, 0, 0, 1.5f, 1.58f, 0, MathHelper.TAU, c, .6f * in, .6f * in);
		Fx.arc(buffers, m, 0, 0, 0, 1.62f, 1.95f, -MathHelper.HALF_PI, -MathHelper.HALF_PI + MathHelper.TAU * left, c, .5f * in, .5f * in);
		float close = 2.5f + 5 * ((1 - t * .025f % 1));
		Fx.arc(buffers, m, 0, 0, 0, close, close + .12f, 0, MathHelper.TAU, c, .4f * in * (t * .025f % 1), .4f * in * (t * .025f % 1));
	}

	/** Smoke along the path it has come, widening and fading with age. */
	private static void contrail(OrbitalPodEntity e, float t, Vec3d site, double limit, VertexConsumerProvider buffers) {
		int from = Descent.ENTRY + 15, life = 170;
		float a = Math.max(from, t - life), b = Math.min(t, Descent.RETRO + 45);
		if (b - a < 2) return;
		int n = 44;
		Vec3d[] p = new Vec3d[n];
		float[] width = new float[n], alpha = new float[n];
		float day = .35f + .65f * MathHelper.clamp(e.getWorld().getSkyAngle(1) < .25f || e.getWorld().getSkyAngle(1) > .75f ? 1 : 0, 0, 1);
		for (int i = 0; i < n; i++) {
			float s = MathHelper.lerp(i / (n - 1f), a, b), age = t - s;
			Vec3d q = site.add(Descent.approach(s, e.approachYaw())).add(MathHelper.sin(s * .31f) * age * .012, MathHelper.sin(s * .23f + 2) * age * .01, MathHelper.cos(s * .27f) * age * .012);
			double d = q.length(), k = Math.min(1, limit / d);
			p[i] = q.multiply(k);
			width[i] = (float) (Math.max(1.2 + age * .055, d * (.0035 + .00004 * age)) * k);
			alpha[i] = .72f * day * (1 - age / life) * Track.smooth(from, from + 35, s) * (1 - .6f * Track.smooth(Descent.RETRO, Descent.RETRO + 45, s));
		}
		Fx.trail(buffers, p, width, alpha, 0xE8E4DE);
		float hot = t < Descent.TIME ? Descent.heat(t) : 0;
		if (hot < .02f) return;
		int m = 14;                                                          // still burning right behind it
		Vec3d[] q = new Vec3d[m];
		float[] w = new float[m], glow = new float[m];
		for (int i = 0; i < m; i++) {
			float s = Math.max(0, t - 26f * (m - 1 - i) / (m - 1));
			Vec3d v = site.add(Descent.approach(s, e.approachYaw()));
			double d = v.length(), k = Math.min(1, limit / d);
			q[i] = v.multiply(k);
			w[i] = (float) (Math.max(1.6, d * .009) * k) * (.35f + .65f * i / (m - 1));
			glow[i] = hot * i / (m - 1f);
		}
		Fx.trail(buffers, q, w, glow, 0xFF7A28);
	}

	// ------------------------------------------------------------------ once per tick: dust, sparks, shaking

	public static void tick(ClientWorld world) {
		MinecraftClient mc = MinecraftClient.getInstance();
		PODS.removeIf(e -> e.isRemoved() || e.getWorld() != world);
		for (OrbitalPodEntity e : PODS) {
			OrbitalPodEntity.Phase phase = e.phase();
			float t = e.clock(0), thrust = thrust(phase, t);
			double h = e.offset(0).y;
			Vec3d c = e.getPos();
			Random r = world.random;
			boolean mine = mc.player != null && mc.player.getId() == e.ownerId();
			if (phase == OrbitalPodEntity.Phase.APPROACH) {
				int every = t < Descent.ENTRY ? 24 : t < Descent.RETRO ? 14 : t < Descent.TIME - 40 ? 8 : 4;
				if (mine && t > 10 && (int) t % every == 0) mc.player.playSound(ModSounds.ORBITAL_TRACK, .5f, t < Descent.RETRO ? 1 : 1.2f);
				Director.shake(c, (float) (.10 * Descent.heat(t) + .75 * thrust * MathHelper.clamp(1 - h / 60, 0, 1)), 56);
			}
			if (thrust > .1f && h < 26) {
				double k = thrust * (1 - h / 26);
				BlockState ground = world.getBlockState(e.getBlockPos().down());
				for (int i = 0; i < 16 * k; i++) {
					double a = r.nextDouble() * MathHelper.TAU, x = Math.cos(a), z = Math.sin(a), at = 1.6 + r.nextDouble() * 2, v = .25 + .5 * r.nextDouble();
					if (i % 3 == 0 && !ground.isAir()) world.addParticle(new BlockStateParticleEffect(ParticleTypes.BLOCK, ground), true, c.x + x * at, c.y + .1, c.z + z * at, x * v * 9, 2 + r.nextDouble() * 3, z * v * 9);
					else world.addParticle(ModParticles.HAZE, true, c.x + x * at, c.y + .15, c.z + z * at, x * v, .02 + r.nextDouble() * .06, z * v);
				}
			}
			if (phase == OrbitalPodEntity.Phase.OPENING && e.effects < 1) {
				e.effects = 1;
				if (t < 12) {
					Director.shake(c, 1.35f, 70);
					BlockState ground = world.getBlockState(e.getBlockPos().down());
					for (int i = 0; i < 110; i++) {
						double a = r.nextDouble() * MathHelper.TAU, x = Math.cos(a), z = Math.sin(a), v = .2 + .7 * r.nextDouble();
						if (i % 2 == 0 && !ground.isAir()) world.addParticle(new BlockStateParticleEffect(ParticleTypes.BLOCK, ground), true, c.x + x * 1.8, c.y + .1, c.z + z * 1.8, x * v * 10, 3 + r.nextDouble() * 7, z * v * 10);
						else world.addParticle(i % 4 == 1 ? ParticleTypes.CAMPFIRE_COSY_SMOKE : ModParticles.HAZE, true, c.x + x * 2, c.y + .2, c.z + z * 2, x * v * (i % 4 == 1 ? .12 : .9), .03 + r.nextDouble() * .05, z * v * (i % 4 == 1 ? .12 : .9));
					}
					for (int i = 0; i < 24; i++) world.addParticle(ModParticles.SPARK, true, c.x + r.nextGaussian(), c.y + .3, c.z + r.nextGaussian(), r.nextGaussian() * .3, .2 + r.nextDouble() * .3, r.nextGaussian() * .3);
				}
			}
			if (phase == OrbitalPodEntity.Phase.OPENING && t > 6 && t < 20) {
				Vec3d f = Vec3d.fromPolar(0, e.getYaw());
				for (int i = 0; i < 6; i++) world.addParticle(ModParticles.STEAM, true, c.x + f.x * 1.4, c.y + .5 + r.nextDouble() * 4, c.z + f.z * 1.4, f.x * .12 + r.nextGaussian() * .06, .01, f.z * .12 + r.nextGaussian() * .06);
			}
			if (phase == OrbitalPodEntity.Phase.LEAVING) {
				float y = e.lift(t);
				if (t > OrbitalPodEntity.TAKE_OFF - 4 && y < 9) {
					Director.shake(c, .5f * (1 - y / 9), 24);
					BlockState ground = world.getBlockState(e.getBlockPos().down());
					for (int i = 0; i < 9; i++) {
						double a = r.nextDouble() * MathHelper.TAU, x = Math.cos(a), z = Math.sin(a), v = .2 + .4 * r.nextDouble();
						if (i % 3 == 0 && !ground.isAir()) world.addParticle(new BlockStateParticleEffect(ParticleTypes.BLOCK, ground), true, c.x + x, c.y + .1, c.z + z, x * v * 8, 2 + r.nextDouble() * 2, z * v * 8);
						else world.addParticle(ModParticles.HAZE, true, c.x + x * .8, c.y + .15, c.z + z * .8, x * v, .03, z * v);
					}
				}
			}
			if (phase == OrbitalPodEntity.Phase.DEPARTING && thrust > .1f) Director.shake(c, (float) (.6 * MathHelper.clamp(1 - h / 40, 0, 1)), 30);
		}
	}
}
