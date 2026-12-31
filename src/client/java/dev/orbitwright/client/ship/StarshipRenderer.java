package dev.orbitwright.client.ship;

import dev.orbitwright.cinema.Track;
import dev.orbitwright.client.fx.Fx;
import dev.orbitwright.client.gfx.Pipeline;
import dev.orbitwright.client.mesh.Mesh;
import dev.orbitwright.client.mesh.MeshPose;
import dev.orbitwright.client.mesh.MeshRenderer;
import dev.orbitwright.client.mesh.Meshes;
import dev.orbitwright.entity.StarshipEntity;
import dev.orbitwright.registry.ModEntities;
import dev.orbitwright.registry.ModParticles;
import dev.orbitwright.registry.ModSounds;
import dev.orbitwright.space.Space;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** The lunar shuttle: engines that tilt, gear that folds, a canopy that opens for whoever comes near, and the fire behind it. */
public final class StarshipRenderer extends EntityRenderer<StarshipEntity> {
	private static final Set<StarshipEntity> SHIPS = new LinkedHashSet<>();
	private record Pane(StarshipEntity ship, int light) { }

	/** Panes wait until everything behind them has been drawn. */
	private static final List<Pane> PANES = new ArrayList<>();

	private StarshipRenderer(EntityRendererFactory.Context ctx) {
		super(ctx);
	}

	public static void init() {
		EntityRendererRegistry.register(ModEntities.STARSHIP, StarshipRenderer::new);
		ClientEntityEvents.ENTITY_LOAD.register((e, w) -> {
			if (!(e instanceof StarshipEntity s)) return;
			SHIPS.add(s);
			MinecraftClient.getInstance().getSoundManager().play(new Engine(s));
		});
		ClientEntityEvents.ENTITY_UNLOAD.register((e, w) -> {
			if (e instanceof StarshipEntity s) SHIPS.remove(s);
		});
		WorldRenderEvents.AFTER_ENTITIES.register(StarshipRenderer::late);
		StarshipEntity.helm = ShipFlight::fly;
		ShipFlight.init();
	}

	@Override
	public Identifier getTexture(StarshipEntity e) {
		return net.minecraft.client.texture.SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE;
	}

	private static MeshPose pose(Mesh mesh, StarshipEntity s, float delta) {
		MeshPose p = mesh.pose();
		float tilt = Track.Ease.SMOOTH.at(MathHelper.lerp(delta, s.prevTilt, s.tilt)), gear = Track.Ease.SMOOTH.at(MathHelper.lerp(delta, s.prevGear, s.gear)), hatch = Track.Ease.SMOOTH.at(MathHelper.lerp(delta, s.prevHatch, s.hatch));
		float power = MathHelper.lerp(delta, s.prevThrust, s.thrust), time = s.age + delta;
		p.rotate("nacelle_left", -MathHelper.HALF_PI * tilt, 0, 0).rotate("nacelle_right", -MathHelper.HALF_PI * tilt, 0, 0);
		p.rotate("gear_front", -1.5f * (1 - gear), 0, 0).rotate("gear_left", 1.5f * (1 - gear), 0, 0).rotate("gear_right", 1.5f * (1 - gear), 0, 0);
		p.offset("gear_front", 0, 3 * (1 - gear), 0).offset("gear_left", 0, 3 * (1 - gear), 0).offset("gear_right", 0, 3 * (1 - gear), 0);
		for (String g : new String[]{"gear_front", "gear_left", "gear_right"}) p.show(g, gear > .02f);
		p.rotate("canopy", -.92f * hatch, 0, 0);
		float fold = 1.08f * Track.Ease.SMOOTH.at(MathHelper.lerp(delta, s.prevFold, s.fold)), sweep = StarshipEntity.SWEEP * Track.Ease.SMOOTH.at(MathHelper.lerp(delta, s.prevSweep, s.sweep));
		p.rotate("wing_left", 0, sweep, fold).rotate("wing_right", 0, -sweep, -fold);
		for (int i = 0; i < 2; i++) p.offset(i == 0 ? "gun_left" : "gun_right", 0, 0, -5.5f * MathHelper.lerp(delta, s.prevFlash[i], s.flash[i]));
		int hot = MeshRenderer.scale(0xA8DCFF, .10f + .9f * Math.min(1, power * 1.1f));
		p.tint("hot_left", hot).tint("hot_right", hot).tint("drive", MeshRenderer.scale(0xA8DCFF, .06f + .34f * MathHelper.lerp(delta, s.prevSpool, s.spool) + .60f * Math.min(1, power * (1 - tilt) * 1.3f)));
		p.tint("beacons", MeshRenderer.scale(0xFFFFFF, .25f + .75f * blink(time)));
		return p;
	}

	private static float blink(float time) {
		float t = time % 34;
		return t < 3 || t > 6 && t < 9 ? 1 : 0;
	}

	private static void lie(StarshipEntity s, MatrixStack matrices, float delta) {
		matrices.translate(0, StarshipEntity.PIVOT, 0);
		matrices.multiply(s.attitude(delta));
		matrices.translate(0, -StarshipEntity.PIVOT, 0);
	}

	@Override
	public void render(StarshipEntity s, float yaw, float delta, MatrixStack matrices, VertexConsumerProvider buffers, int light) {
		Mesh mesh = Meshes.get("starship");
		if (mesh == null) return;
		if (Space.zone(s) != Space.Zone.AIR) light = net.minecraft.client.render.LightmapTextureManager.pack(Math.max(4, light >> 4 & 15), 15);
		matrices.push();
		lie(s, matrices, delta);
		MeshPose p = pose(mesh, s, delta);
		MeshRenderer.solid(mesh, p, matrices, buffers, light, OverlayTexture.DEFAULT_UV, MeshRenderer.View.WORLD, .35f + .65f * MathHelper.lerp(delta, s.prevSpool, s.spool));
		if (!Pipeline.casting()) {
			fire(mesh, s, delta, matrices, buffers);
			PANES.add(new Pane(s, light));
		}
		matrices.pop();
	}

	private static void fire(Mesh mesh, StarshipEntity s, float delta, MatrixStack matrices, VertexConsumerProvider buffers) {
		float power = MathHelper.lerp(delta, s.prevThrust, s.thrust), tilt = MathHelper.lerp(delta, s.prevTilt, s.tilt), time = s.age + delta;
		boolean full = s.boosting();
		int blue = 0x6FC0FF;
		if (power > .03f) for (int i = 0; i < 2; i++) {
			Matrix4f m = MeshRenderer.boneMatrix(mesh, pose(mesh, s, delta), matrices.peek(), i == 0 ? "nacelle_left" : "nacelle_right");
			m.translate(0, 0, -14.6f).rotateX(-MathHelper.HALF_PI);
			float p = Math.min(1, .22f + power * .85f);
			p *= .45f + .55f * tilt;
			Fx.flame(buffers, m, 0, 0, 0, 4.7f, 34 + 62 * p, blue, p, time + i * 7);
			Fx.halo(buffers, m, 0, -1, 0, .75f, 0xBFE4FF, Math.min(1, p * 1.1f));
		}
		float drive = Math.max(power * (1 - tilt), .13f * MathHelper.lerp(delta, s.prevSpool, s.spool));
		if (drive > .05f) for (int i = 0; i < 2; i++) {
			Matrix4f m = MeshRenderer.boneMatrix(mesh, pose(mesh, s, delta), matrices.peek(), "frame").translate(i == 0 ? 27 : -27, 37, -88).rotateX(-MathHelper.HALF_PI);
			float len = full ? 150 : 26 + 58 * Math.min(1, drive * 2.4f), p = Math.min(1, .15f + drive);
			Fx.flame(buffers, m, 0, 0, 0, 7.2f, len, full ? 0x8FD0FF : blue, p, time + i * 5);
			if (full) Fx.flame(buffers, m, 0, 0, 0, 9, len * 1.5f, 0x5A8CFF, .6f * p, time * 1.3f + 9 + i * 5);
			Fx.halo(buffers, m, 0, -2, 0, full ? 2.3f : 1.25f, 0xCFEAFF, Math.min(1, drive * 1.2f));
		}
		Matrix4f hull = MeshRenderer.boneMatrix(mesh, pose(mesh, s, delta), matrices.peek(), "frame");
		float on = blink(time);
		if (on > 0) {
			Fx.halo(buffers, hull, 47, 73, -103, .6f, 0xFF4A3A, on);
			Fx.halo(buffers, hull, -47, 73, -103, .6f, 0x4AFF7A, on);
		}
		for (int i = 0; i < 2; i++) {
			float f = MathHelper.lerp(delta, s.prevFlash[i], s.flash[i]);
			if (f > .02f) {
				Fx.halo(buffers, hull, i == 0 ? 57.8f : -57.8f, 23, 78, 1.5f * f, 0xFF7E2E, f);
				Fx.halo(buffers, hull, i == 0 ? 57.8f : -57.8f, 23, 77, .6f * f, 0xFFF3D8, f);
			}
		}
		float gear = MathHelper.lerp(delta, s.prevGear, s.gear) * MathHelper.lerp(delta, s.prevSpool, s.spool);
		if (gear > .1f) Fx.halo(buffers, hull, 0, 14, 76, .8f, 0xFFF4DC, gear);
	}

	/** Panes, engine trails and the stars that rush past. */
	private static void late(WorldRenderContext ctx) {
		VertexConsumerProvider buffers = ctx.consumers();
		if (buffers == null) {
			PANES.clear();
			return;
		}
		float delta = ctx.tickCounter().getTickDelta(false);
		Vec3d cam = ctx.camera().getPos();
		MatrixStack matrices = new MatrixStack();
		for (StarshipEntity s : SHIPS) if (!s.isRemoved()) wake(s, delta, cam, buffers);
		StarshipEntity own = StarshipEntity.of(MinecraftClient.getInstance().player);
		if (own != null) rush(own, delta, cam, buffers);
		Mesh mesh = Meshes.get("starship");
		if (mesh != null) for (Pane g : PANES) {
			Vec3d at = g.ship.getLerpedPos(delta).subtract(cam);
			matrices.push();
			matrices.translate(at.x, at.y, at.z);
			lie(g.ship, matrices, delta);
			MeshRenderer.glass(mesh, pose(mesh, g.ship, delta), matrices, buffers, g.light, OverlayTexture.DEFAULT_UV, MeshRenderer.View.WORLD);
			matrices.pop();
		}
		PANES.clear();
	}

	private static void wake(StarshipEntity s, float delta, Vec3d cam, VertexConsumerProvider buffers) {
		float fast = Track.smooth(.7f, 2.2f, (float) s.speed()) * (1 - MathHelper.lerp(delta, s.prevTilt, s.tilt));
		if (fast < .03f || Space.zone(s) == Space.Zone.DEEP) return;
		float hard = Math.min(1, Math.abs(s.roll) / 26), dive = MathHelper.lerp(delta, s.prevSweep, s.sweep);
		for (int i = 0; i < 4; i++) {                                       // behind the engines always, off the wing tips in curves and dives
			float part = i < 2 ? 1 : Math.max(hard * hard, dive);
			if (part < .05f) continue;
			int n = 0;
			while (n < s.wake[i].length && s.wake[i][n] != null) n++;
			if (n < 4) continue;
			Vec3d[] q = new Vec3d[n];
			float[] w = new float[n], a = new float[n];
			for (int k = 0; k < n; k++) {
				q[k] = (k == 0 ? s.trailing(delta, i) : s.wake[i][k]).subtract(cam);
				w[k] = (i < 2 ? .22f : .05f) + k * (i < 2 ? .026f : .009f);
				a[k] = part * fast * (i < 2 ? .30f : .42f) * (1 - k / (n - 1f)) * Math.min(1, k * .5f);
			}
			Fx.trail(buffers, q, w, a, 0xBFE2FF);
		}
	}

	/** Light drawn out into lines around a ship that crosses the void. */
	private static void rush(StarshipEntity s, float delta, Vec3d cam, VertexConsumerProvider buffers) {
		if (Space.zone(s) != Space.Zone.DEEP) return;
		Vec3d v = new Vec3d(s.getX() - s.prevX, s.getY() - s.prevY, s.getZ() - s.prevZ);
		float speed = (float) v.length(), k = Track.smooth(2.5f, 9, speed);
		if (k < .02f) return;
		Vec3d d = v.normalize(), u = d.crossProduct(Math.abs(d.y) > .9 ? new Vec3d(1, 0, 0) : new Vec3d(0, 1, 0)).normalize(), w = d.crossProduct(u);
		Vec3d here = s.getLerpedPos(delta).add(0, 2, 0), off = here.subtract(cam);
		double gone = s.age + delta, span = 150;
		for (int i = 0; i < 110; i++) {
			double a = i * 2.39996, r = 7 + 34 * Math.sqrt((i * 37 % 110) / 110.0), at = span / 2 - ((gone * speed * .55 + i * 61.8) % span);
			Vec3d p = off.add(u.multiply(Math.cos(a) * r)).add(w.multiply(Math.sin(a) * r)).add(d.multiply(at));
			float len = 5 + 17 * k, fade = (float) Math.min(1, (span / 2 - Math.abs(at)) / 24) * k * (.30f + .40f * (i % 5) / 4f);
			Fx.trail(buffers, new Vec3d[]{p, p.subtract(d.multiply(len * .5)), p.subtract(d.multiply(len))}, new float[]{.05f, .10f, .05f}, new float[]{0, fade, 0}, i % 3 == 0 ? 0xA9C8FF : 0xE8F2FF);
		}
	}

	// ------------------------------------------------------------------ once per tick

	public static void tick(ClientWorld world) {
		SHIPS.removeIf(s -> s.isRemoved() || s.getWorld() != world);
		Random r = world.random;
		for (StarshipEntity s : SHIPS) {
			if (s.thrust < .2f || s.tilt < .3f || Space.zone(s) == Space.Zone.ORBIT) continue;
			double h = s.height(14);
			if (h > 13) continue;
			double k = s.thrust * (1 - h / 14);
			BlockState ground = world.getBlockState(net.minecraft.util.math.BlockPos.ofFloored(s.getX(), s.getY() - h - .2, s.getZ()));
			for (int i = 0; i < 12 * k; i++) {                              // what the engines blow away
				Vec3d e = s.point(1, i % 2 == 0 ? 2.75 : -2.75, 0, -1.4);
				double a = r.nextDouble() * MathHelper.TAU, x = Math.cos(a), z = Math.sin(a), v = .22 + .4 * r.nextDouble(), y = s.getY() - h + .12;
				if (i % 3 == 0 && !ground.isAir() && ground.getFluidState().isEmpty()) world.addParticle(new BlockStateParticleEffect(ParticleTypes.BLOCK, ground), true, e.x + x, y, e.z + z, x * v * 8, 1.5 + r.nextDouble() * 2, z * v * 8);
				else world.addParticle(Space.zone(s) == Space.Zone.MOON ? ModParticles.MOON_DUST : ModParticles.HAZE, true, e.x + x * .8, y, e.z + z * .8, x * v, .02 + r.nextDouble() * .05, z * v);
			}
		}
	}

	private static final class Engine extends MovingSoundInstance {
		private final StarshipEntity ship;
		/** loud while the pilot moves the throttle, in the background on a steady course */
		private float work = 1, thrust;

		Engine(StarshipEntity ship) {
			super(ModSounds.SHIP_ENGINE, SoundCategory.PLAYERS, SoundInstance.createRandom());
			this.ship = ship;
			repeat = true;
			repeatDelay = 0;
			volume = .001f;
			x = ship.getX();
			y = ship.getY();
			z = ship.getZ();
		}

		@Override
		public void tick() {
			if (ship.isRemoved()) {
				setDone();
				return;
			}
			boolean inside = StarshipEntity.of(MinecraftClient.getInstance().player) == ship;
			work = Math.max(Math.min(1, Math.abs(ship.thrust - thrust) * 14), work - .007f);
			thrust += (ship.thrust - thrust) * .2f;
			volume = Math.max(.001f, ship.spool * (inside ? .34f : .8f) * (.35f + .75f * ship.thrust) * (.36f + .64f * work) * (float) dev.orbitwright.config.OwConfig.get().hud.hum);
			pitch = MathHelper.clamp(.62f + .30f * ship.thrust + .10f * (float) Math.min(2, ship.speed() * .3), .5f, 1.6f);
			x = ship.getX();
			y = ship.getY() + 1.5;
			z = ship.getZ();
		}

		@Override
		public boolean shouldAlwaysPlay() {
			return true;
		}
	}
}
