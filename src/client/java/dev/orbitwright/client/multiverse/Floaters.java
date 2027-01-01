package dev.orbitwright.client.multiverse;

import dev.orbitwright.client.space.OtherEarths;
import dev.orbitwright.config.OwConfig;
import dev.orbitwright.multiverse.Earth;
import dev.orbitwright.multiverse.Incursion;
import dev.orbitwright.multiverse.Outcome;
import dev.orbitwright.registry.ModSounds;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.block.BlockEntityProvider;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Pieces of the ground that come loose and rise towards the other Earth when it is close. They are pictures of the blocks that are really there:
 * the blocks themselves stay where they are, so that nobody loses a house to it.
 */
public final class Floaters {
	private record Face(BakedQuad quad, float x, float y, float z, int colour) { }

	private static final class Clod {
		final Map<RenderLayer, List<Face>> faces = new HashMap<>();
		final BlockState top;
		final float radius, turn, lift, highest;
		final Vector3f axis;
		double x, y, z, px, py, pz, vx, vy, vz;
		float angle, last;
		int age, quads, light;
		boolean falls, gone;

		Clod(BlockState top, double x, double y, double z, float radius, Random r) {
			this.top = top;
			this.x = px = x;
			this.y = py = y;
			this.z = pz = z;
			this.radius = radius;
			turn = (r.nextFloat() - .5f) * 2.2f / (1 + radius * .5f);
			lift = (.055f + .15f * r.nextFloat()) / (1 + radius * .09f);
			highest = 70 + 90 * r.nextFloat();
			axis = new Vector3f(r.nextFloat() - .5f, (r.nextFloat() - .5f) * .8f, r.nextFloat() - .5f).normalize();
		}
	}

	private static final List<Clod> CLODS = new ArrayList<>();
	private static final int MOST_QUADS = 9000;
	private static int quads, sound;

	public static int count() {
		return CLODS.size();
	}

	/** Height of the highest one over its start, for the tests. */
	public static double highest(double ground) {
		double h = 0;
		for (Clod c : CLODS) h = Math.max(h, c.y - ground);
		return h;
	}

	public static void clear() {
		CLODS.clear();
		quads = 0;
	}

	/** How many there should be around the player. */
	private static int wanted(Incursion i) {
		float s = Other.step(i, 0), n = 0;
		if (i.running()) n = s < 3 ? 0 : s < 4 ? 8 + 44 * (s - 3) : 52 + 110 * Math.min(1, s - 4);
		else if (i.outcome() == Outcome.COLLAPSE) n = i.outcomeTicks() < Outcome.WHITE ? 200 : 0;
		return (int) (n * Other.vividness() * Math.min(1.4f, .25f + .75f * (float) OwConfig.get().graphics.particles) * (.6f + .4f * i.violence));
	}

	static void tick(ClientWorld w, ClientPlayerEntity p, Incursion i) {
		if (sound > 0) sound--;
		boolean pulls = i != null && Earth.of(w.getRegistryKey()) != null && (i.running() || i.outcome() == Outcome.COLLAPSE), over = i != null && i.outcome() == Outcome.COLLAPSE && i.outcomeTicks() > Outcome.WHITE;
		if (over) clear();
		if (pulls && !over && !OtherEarths.outside()) {
			int want = wanted(i);
			for (int n = 0; n < 4 && CLODS.size() < want && quads < MOST_QUADS; n++) {
				boolean big = w.random.nextInt(11) == 0;
				double far = big ? 26 + 84 * Math.sqrt(w.random.nextDouble()) : 7 + 50 * Math.sqrt(w.random.nextDouble()), yaw = w.random.nextInt(5) < 3 ? Math.toRadians(p.getYaw() + 90) + (w.random.nextDouble() - .5) * 2.2 : w.random.nextDouble() * Math.PI * 2;
				loosen(w, p, p.getX() + Math.cos(yaw) * far, p.getZ() + Math.sin(yaw) * far, big ? 2 + w.random.nextInt(3) : 0);
			}
		}
		Vector3f to = OtherEarths.now.dir;
		float pull = i != null && i.outcome() == Outcome.COLLAPSE ? 1 + 2.5f * Math.min(1, i.outcomeTicks() / (float) Outcome.WHITE) : 1;
		for (Clod c : CLODS) {
			c.px = c.x;
			c.py = c.y;
			c.pz = c.z;
			c.last = c.angle;
			c.age++;
			if (!pulls) c.falls = true;
			if (c.falls) {
				c.vy = Math.max(-2.2, c.vy - .05);
				c.vx *= .98;
				c.vz *= .98;
				double ground = w.getTopY(Heightmap.Type.WORLD_SURFACE, MathHelper.floor(c.x), MathHelper.floor(c.z));
				if (c.y < ground) {
					c.gone = true;
					crumbs(w, c, ground, 8 + (int) (c.radius * 10));
				}
			} else if (c.age > 26) {
				c.vy = Math.min(c.lift * pull, c.vy + .0021 * pull);
				double k = Math.min(1, (c.age - 26) / 400.0) * c.lift * .5 * pull;
				c.vx += (to.x * k - c.vx) * .02;
				c.vz += (to.z * k - c.vz) * .02;
			} else if (c.age % 6 == 1) crumbs(w, c, c.y + .6, 3);               // it tears itself out of the ground first
			c.x += c.vx;
			c.y += c.vy;
			c.z += c.vz;
			c.angle += c.turn * (float) Math.min(1, c.age / 120.0) * (c.falls ? 3 : 1);
			if (!c.falls && shrink(c, 0) <= 0 || Math.abs(c.x - p.getX()) + Math.abs(c.z - p.getZ()) > 260) c.gone = true;
			if (c.age % 20 == 0) c.light = light(w, c);
		}
		CLODS.removeIf(c -> {
			if (c.gone) quads -= c.quads;
			return c.gone;
		});
	}

	private static float shrink(Clod c, float delta) {
		return c.falls ? 1 : 1 - MathHelper.clamp((float) ((c.y + c.vy * delta - c.highest - MinecraftClient.getInstance().world.getSeaLevel() + 25) / 24), 0, 1);
	}

	private static int light(ClientWorld w, Clod c) {
		int l = WorldRenderer.getLightmapCoordinates(w, BlockPos.ofFloored(c.x, c.y + 1.2, c.z));
		return LightmapTextureManager.pack(LightmapTextureManager.getBlockLightCoordinates(l), Math.max(LightmapTextureManager.getSkyLightCoordinates(l), 12));
	}

	private static void crumbs(ClientWorld w, Clod c, double y, int n) {
		n = (int) (n * OwConfig.get().graphics.particles);
		for (int k = 0; k < n; k++) w.addParticle(new BlockStateParticleEffect(ParticleTypes.BLOCK, c.top), c.x + (w.random.nextDouble() - .5) * (1.3 + c.radius * 2), y, c.z + (w.random.nextDouble() - .5) * (1.3 + c.radius * 2), 0, .12, 0);
	}

	/** A whole patch of ground lets go at once. */
	static void burst(ClientWorld w, double x, double z, float power) {
		ClientPlayerEntity p = MinecraftClient.getInstance().player;
		if (p == null || OtherEarths.outside()) return;
		int n = (int) ((6 + 10 * power) * Math.min(1.3, .3 + .7 * OwConfig.get().graphics.particles) * Other.vividness());
		for (int k = 0; k < n && quads < MOST_QUADS; k++) loosen(w, p, x + w.random.nextGaussian() * 5, z + w.random.nextGaussian() * 5, k == 0 ? 2 : 0);
	}

	private static boolean solid(ClientWorld w, BlockPos p, BlockState s) {
		return s.getRenderType() == BlockRenderType.MODEL && !(s.getBlock() instanceof BlockEntityProvider) && s.getFluidState().isEmpty() && s.isFullCube(w, p);
	}

	/** Takes the picture of a piece of ground. @param big 0 for a handful of blocks, otherwise the radius of an island */
	private static void loosen(ClientWorld w, ClientPlayerEntity p, double x, double z, int big) {
		int bx = MathHelper.floor(x), bz = MathHelper.floor(z);
		if (!w.getChunkManager().isChunkLoaded(bx >> 4, bz >> 4)) return;
		BlockPos at = new BlockPos(bx, w.getTopY(Heightmap.Type.WORLD_SURFACE, bx, bz) - 1, bz);
		BlockState s = w.getBlockState(at);
		for (int k = 0; k < 3 && !solid(w, at, s); k++) s = w.getBlockState(at = at.down());
		if (!solid(w, at, s) || Math.abs(at.getY() - p.getY()) > 90 && p.getY() < 200) return;
		Random r = w.random;
		Map<BlockPos, BlockState> blocks = new HashMap<>();
		if (big > 0) {
			BlockPos.Mutable m = new BlockPos.Mutable();
			for (int dx = -big; dx <= big; dx++) for (int dz = -big; dz <= big; dz++) {
				double deep = (big + .4 - Math.sqrt(dx * dx + dz * dz)) * 1.35 + r.nextDouble() * 1.2;
				for (int dy = 3; dy >= -deep && deep > .4; dy--) {
					BlockState b = w.getBlockState(m.set(at, dx, dy, dz));
					if (solid(w, m, b)) blocks.put(m.toImmutable(), b);
				}
			}
		} else {
			int n = 1 + r.nextInt(3) + r.nextInt(3) * r.nextInt(2);
			ArrayDeque<BlockPos> edge = new ArrayDeque<>(List.of(at));
			while (!edge.isEmpty() && blocks.size() < n) {
				BlockPos q = edge.poll();
				BlockState b = w.getBlockState(q);
				if (blocks.containsKey(q) || !solid(w, q, b)) continue;
				blocks.put(q, b);
				for (int k = 0; k < 3; k++) edge.add(q.offset(r.nextInt(3) == 0 ? Direction.DOWN : Direction.Type.HORIZONTAL.random(r)));
			}
		}
		if (blocks.isEmpty()) return;
		for (BlockPos q : List.copyOf(blocks.keySet())) {                      // and what grows on it
			BlockState b = w.getBlockState(q.up());
			if (!b.isAir() && !blocks.containsKey(q.up()) && b.getRenderType() == BlockRenderType.MODEL && b.getFluidState().isEmpty() && !(b.getBlock() instanceof BlockEntityProvider) && !b.isSolidBlock(w, q.up())) blocks.put(q.up(), b);
		}
		Clod c = new Clod(s, bx + .5, at.getY() + .5, bz + .5, big, r);
		for (var e : blocks.entrySet()) {
			BlockPos q = e.getKey();
			BlockState b = e.getValue();
			BakedModel model = MinecraftClient.getInstance().getBlockRenderManager().getModel(b);
			Vec3d shift = b.getModelOffset(w, q);
			List<Face> out = c.faces.computeIfAbsent(RenderLayers.getEntityBlockLayer(b, false), k -> new ArrayList<>());
			Random same = Random.create();
			for (int k = 0; k <= 6; k++) {
				Direction d = k == 6 ? null : Direction.values()[k];
				if (d != null && blocks.containsKey(q.offset(d)) && blocks.get(q.offset(d)).isOpaqueFullCube(w, q.offset(d))) continue;
				same.setSeed(b.getRenderingSeed(q));
				for (BakedQuad f : model.getQuads(b, d, same)) {
					int colour = f.hasColor() ? MinecraftClient.getInstance().getBlockColors().getColor(b, w, q, f.getColorIndex()) : 0xFFFFFF;
					out.add(new Face(f, (float) (q.getX() - at.getX() - .5 + shift.x), (float) (q.getY() - at.getY() - .5 + shift.y), (float) (q.getZ() - at.getZ() - .5 + shift.z), colour));
					c.quads++;
				}
			}
		}
		if (c.quads == 0) return;
		c.light = light(w, c);
		quads += c.quads;
		CLODS.add(c);
		if (sound <= 0 || big > 0 && sound < 40) {
			sound = 70;
			w.playSound(c.x, c.y, c.z, ModSounds.GROUND_LIFT, SoundCategory.AMBIENT, big > 0 ? 3.2f : 1.6f, big > 0 ? .8f : 1 + .3f * r.nextFloat(), false);
		}
	}

	public static void render(WorldRenderContext ctx) {
		VertexConsumerProvider buffers = ctx.consumers();
		if (CLODS.isEmpty() || buffers == null || OtherEarths.outside()) return;
		Vec3d cam = ctx.camera().getPos();
		float delta = ctx.tickCounter().getTickDelta(false);
		MatrixStack ms = ctx.matrixStack() == null ? new MatrixStack() : ctx.matrixStack();
		for (Clod c : CLODS) {
			double x = MathHelper.lerp(delta, c.px, c.x), y = MathHelper.lerp(delta, c.py, c.y), z = MathHelper.lerp(delta, c.pz, c.z), r = c.radius * 1.6 + 2.5;
			float size = shrink(c, delta) * (c.age < 2 ? 0 : .99f + .01f * Math.min(1, c.age / 20f)), t = c.age + delta;
			if (size <= .01f || ctx.frustum() != null && !ctx.frustum().isVisible(new Box(x - r, y - r, z - r, x + r, y + r, z + r))) continue;
			float shake = c.age < 30 ? .03f * MathHelper.clamp(t / 20, 0, 1) : 0, rise = c.age < 30 ? .05f * t / 30 : .05f;
			ms.push();
			ms.translate(x - cam.x + shake * MathHelper.sin(t * 2.3f), y - cam.y + rise, z - cam.z + shake * MathHelper.cos(t * 2.9f));
			ms.multiply(RotationAxis.of(c.axis).rotationDegrees(MathHelper.lerp(delta, c.last, c.angle)));
			ms.scale(size, size, size);
			for (var e : c.faces.entrySet()) {
				VertexConsumer out = buffers.getBuffer(e.getKey());
				for (Face f : e.getValue()) {
					ms.push();
					ms.translate(f.x, f.y, f.z);
					out.quad(ms.peek(), f.quad, (f.colour >> 16 & 255) / 255f, (f.colour >> 8 & 255) / 255f, (f.colour & 255) / 255f, 1, c.light, OverlayTexture.DEFAULT_UV);
					ms.pop();
				}
			}
			ms.pop();
		}
	}

	private Floaters() {}
}
