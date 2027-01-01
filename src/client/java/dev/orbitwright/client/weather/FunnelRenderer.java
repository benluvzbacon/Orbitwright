package dev.orbitwright.client.weather;

import dev.orbitwright.client.gfx.Clouds;
import dev.orbitwright.config.OwConfig;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import org.joml.Matrix4f;

/** What flies around in a tornado; and the tornado itself where the clouds are not drawn by the mod. */
public final class FunnelRenderer {
	private static final Identifier SKIN = dev.orbitwright.Orbitwright.id("textures/fx/funnel.png");
	private static final BlockState[] THINGS = {Blocks.DIRT.getDefaultState(), Blocks.OAK_LEAVES.getDefaultState(), Blocks.OAK_PLANKS.getDefaultState(), Blocks.COARSE_DIRT.getDefaultState(), Blocks.OAK_LOG.getDefaultState(), Blocks.SPRUCE_LEAVES.getDefaultState(), Blocks.GRAVEL.getDefaultState(), Blocks.HAY_BLOCK.getDefaultState()};

	public static void render(WorldRenderContext ctx) {
		VertexConsumerProvider buffers = ctx.consumers();
		int quality = OwConfig.get().graphics.tornado;
		if (buffers == null || quality <= 0) return;
		Vec3d cam = ctx.camera().getPos();
		float delta = ctx.tickCounter().getTickDelta(false);
		for (Weather.Seen s : Weather.nearest(cam, 2)) {
			Vec3d at = s.at(delta).subtract(cam);
			if (at.horizontalLengthSquared() > 900 * 900) continue;
			if (!Clouds.on()) mesh(s, at, delta, buffers, cam);
			if (at.horizontalLengthSquared() < 220 * 220) debris(s, at, delta, buffers, ctx.matrixStack() == null ? new MatrixStack() : ctx.matrixStack(), quality, ctx, cam);
		}
	}

	private static void debris(Weather.Seen s, Vec3d at, float delta, VertexConsumerProvider buffers, MatrixStack ms, int quality, WorldRenderContext ctx, Vec3d cam) {
		float strength = s.strength(delta), t = s.age + delta, r = s.radius(delta);
		int n = (int) (strength * (12 + 26 * quality) * Math.min(1.5, .4 + .6 * OwConfig.get().graphics.particles));
		BlockPos p = BlockPos.ofFloored(at.add(cam).add(0, 6, 0));
		int light = WorldRenderer.getLightmapCoordinates(ctx.world(), p);
		for (int i = 0; i < n; i++) {
			Random q = Random.create(s.seed + i * 7919L);
			q.nextInt();
			float rise = 90 + 170 * q.nextFloat(), u = (t / rise + q.nextFloat()) % 1, high = u * (14 + 42 * q.nextFloat()), far = r * (.9f + 1.9f * q.nextFloat()) * (1 + .7f * u) + 1;
			float a = q.nextFloat() * 6.28f + t * .30f * r / (far * .7f + r * .3f) * (.8f + .4f * q.nextFloat()), size = (.16f + .85f * q.nextFloat() * q.nextFloat()) * MathHelper.clamp(Math.min(u, 1 - u) * 8, 0, 1);
			if (size < .02f) continue;
			ms.push();
			ms.translate(at.x + MathHelper.cos(a) * far, at.y + high + .4, at.z + MathHelper.sin(a) * far);
			ms.multiply(RotationAxis.of(new org.joml.Vector3f(q.nextFloat() - .5f, q.nextFloat() - .5f, q.nextFloat() - .5f).normalize()).rotationDegrees(t * (7 + 16 * q.nextFloat())));
			ms.scale(size, size, size);
			ms.translate(-.5, -.5, -.5);
			MinecraftClient.getInstance().getBlockRenderManager().renderBlockAsEntity(THINGS[q.nextInt(THINGS.length)], ms, buffers, light, OverlayTexture.DEFAULT_UV);
			ms.pop();
		}
	}

	/** Three skins that turn at different speeds. */
	private static void mesh(Weather.Seen s, Vec3d at, float delta, VertexConsumerProvider buffers, Vec3d cam) {
		VertexConsumer out = buffers.getBuffer(RenderLayer.getEntityTranslucent(SKIN));
		float t = (s.age + delta) / 20, tall = (float) Math.max(40, 194 - (at.y + cam.y)), r = s.radius(delta), down = s.down(delta), cut = 1 - down * 1.18f;
		Matrix4f m = new Matrix4f().translate((float) at.x, (float) at.y, (float) at.z);
		float bright = MinecraftClient.getInstance().world.getSkyBrightness(delta);
		int rows = 18, cols = 20;
		for (int k = 0; k < 3; k++) for (int i = 0; i < rows; i++) {
			float u0 = (float) i / rows, u1 = (float) (i + 1) / rows;
			for (int j = 0; j < cols; j++) {
				float[][] q = {{u0, j}, {u0, j + 1}, {u1, j + 1}, {u1, j}};
				for (int side = 0; side < 2; side++) for (int v = 0; v < 4; v++) {
					float[] e = q[side == 0 ? v : 3 - v];
					float u = e[0], a = e[1] / cols * MathHelper.TAU, w = r * (.30f + .55f * u + 2.6f * (float) Math.pow(u, 5)) * (1 + .22f * k) * smooth(cut, cut + .34f, u), z = t * .9f + s.phase();
					float sx = r * 2.2f * u * (1 - u * .55f) * MathHelper.sin(u * 4.6f + z * .7f), sz = r * 2.2f * u * (1 - u * .55f) * MathHelper.cos(u * 3.7f + z * .55f);
					float shade = (.34f + .26f * u + .10f * MathHelper.sin(a + k)) * (.25f + .75f * bright);
					int c = (int) (255 * (.62f - .14f * k) * (w > .3f ? 1 : 0) * (1 - .6f * smooth(.85f, 1, u))) << 24 | (int) (shade * 255) << 16 | (int) (shade * 262) << 8 | (int) Math.min(255, shade * 275);
					out.vertex(m, sx + MathHelper.cos(a) * w, u * tall, sz + MathHelper.sin(a) * w).color(c).texture(e[1] / cols * 2 - t * (1.1f - .25f * k), u * 3 + t * .5f).overlay(OverlayTexture.DEFAULT_UV).light(0xF000F0).normal(0, 1, 0);
				}
			}
		}
	}

	private static float smooth(float a, float b, float x) {
		x = MathHelper.clamp((x - a) / (b - a), 0, 1);
		return x * x * (3 - 2 * x);
	}

	private FunnelRenderer() {}
}
