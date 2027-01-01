package dev.orbitwright.client.render;

import dev.orbitwright.Orbitwright;
import dev.orbitwright.client.fx.Fx;
import dev.orbitwright.entity.RiftEntity;
import dev.orbitwright.multiverse.Earth;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.random.Random;
import org.joml.Matrix4f;

/** A tear in the air: behind its jagged edge lies the land of another Earth, and splinters of light run along it. */
public final class RiftRenderer extends EntityRenderer<RiftEntity> {
	public RiftRenderer(EntityRendererFactory.Context context) {
		super(context);
	}

	@Override
	public Identifier getTexture(RiftEntity e) {
		return Orbitwright.id("textures/misc/glow.png");
	}

	@Override
	public boolean shouldRender(RiftEntity e, net.minecraft.client.render.Frustum frustum, double x, double y, double z) {
		return e.shouldRender(x, y, z) && frustum.isVisible(e.getBoundingBox().expand(3));
	}

	private static int shade(int c, float k) {
		return (int) Math.min(255, (c >> 16 & 255) * k) << 16 | (int) Math.min(255, (c >> 8 & 255) * k) << 8 | (int) Math.min(255, (c & 255) * k);
	}

	private static int mix(int a, int b, float t) {
		return (int) MathHelper.lerp(t, a >> 16 & 255, b >> 16 & 255) << 16 | (int) MathHelper.lerp(t, a >> 8 & 255, b >> 8 & 255) << 8 | (int) MathHelper.lerp(t, a & 255, b & 255);
	}

	private static void tri(VertexConsumer v, Matrix4f m, float x0, float y0, float z0, int c0, float x1, float y1, float z1, int c1, float x2, float y2, float z2, int c2) {
		v.vertex(m, x0, y0, z0).color(c0);
		v.vertex(m, x1, y1, z1).color(c1);
		v.vertex(m, x2, y2, z2).color(c2);
		v.vertex(m, x2, y2, z2).color(c2);
	}

	@Override
	public void render(RiftEntity e, float yaw, float delta, MatrixStack ms, VertexConsumerProvider buffers, int light) {
		Earth b = e.behind();
		float age = e.age + delta, open = MathHelper.clamp(age / 26, 0, 1);
		open = 1 - (1 - open) * (1 - open);
		if (e.closing() > 0) open *= Math.max(0, 1 - (e.closing() + delta) / 20f);
		if (open <= .01f) return;
		boolean gate = e.kind() != RiftEntity.Kind.FRACTURE;
		float tall = gate ? 1.75f : 1.45f, wide = gate ? 1.05f : .34f + .30f * e.hold();
		Random r = Random.create(e.getId() * 7919L);
		ms.push();
		ms.translate(0, 1.6, 0);
		// it turns slowly, so that everybody sees it from the side now and then; gates always face the one who looks
		float face = gate ? 180 - dispatcher.camera.getYaw() : e.getYaw() + 14 * MathHelper.sin(age * .012f) + (180 - dispatcher.camera.getYaw() - e.getYaw()) * .55f;
		ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(face));
		Matrix4f m = ms.peek().getPositionMatrix();
		int n = gate ? 26 : 18;
		float[] px = new float[n], py = new float[n];
		for (int i = 0; i < n; i++) {
			float a = MathHelper.TAU * i / n, jag = gate ? 1 + .05f * MathHelper.sin(age * .11f + i * 2.1f) : .55f + .75f * r.nextFloat() + .08f * MathHelper.sin(age * .23f + i * 1.7f);
			float pinch = gate ? 1 : (float) Math.pow(Math.abs(MathHelper.sin(a * .5f + (i % 2) * .05f)), .2);
			px[i] = MathHelper.cos(a) * wide * jag * open * pinch;
			py[i] = MathHelper.sin(a) * tall * (gate ? jag : .75f + .25f * jag) * Math.min(1, open * 1.4f);
		}
		// the view through: sky above, land below, both in the light of the other Earth
		int top = shade(b.air, .55f), mid = mix(b.air, b.cloud, .4f), low = shade(b.land, .75f);
		VertexConsumer v = buffers.getBuffer(RenderLayer.getDebugQuads());
		for (int side = -1; side <= 1; side += 2) for (int i = 0; i < n; i++) {
			int k = (i + 1) % n;
			float z = side * .012f;
			int ci = 0xFF000000 | (py[i] > 0 ? mix(mid, top, py[i] / tall) : mix(mid, low, Math.min(1, -py[i] / tall * 1.8f))), ck = 0xFF000000 | (py[k] > 0 ? mix(mid, top, py[k] / tall) : mix(mid, low, Math.min(1, -py[k] / tall * 1.8f)));
			if (side > 0) tri(v, m, 0, 0, z, 0xFF000000 | mid, px[i], py[i], z, ci, px[k], py[k], z, ck);
			else tri(v, m, 0, 0, z, 0xFF000000 | mid, px[k], py[k], z, ck, px[i], py[i], z, ci);
		}
		// hills that move a little against the edge, as if they were far behind it
		float turn = (dispatcher.camera.getYaw() + (float) (dispatcher.camera.getPos().x - e.getX()) * 3) * .05f;
		for (int h = 0; h < 2; h++) for (int i = 0; i < 10; i++) {
			float x0 = -wide + i * wide / 5, x1 = x0 + wide / 5;
			float h0 = -.18f - .28f * h + .22f * dev.orbitwright.space.Noise.at(x0 * 1.9f + turn + h * 9, h, 0, e.getId()), h1 = -.18f - .28f * h + .22f * dev.orbitwright.space.Noise.at(x1 * 1.9f + turn + h * 9, h, 0, e.getId());
			float cut0 = inside(px, py, x0), cut1 = inside(px, py, x1);
			if (cut0 <= 0 || cut1 <= 0) continue;
			int c = 0xFF000000 | shade(h == 0 ? mix(b.high, b.air, .45f) : b.land, h == 0 ? .8f : .95f);
			for (int side = -1; side <= 1; side += 2) {
				float z = side * (.016f + .004f * h);
				float a0 = MathHelper.clamp(h0 * open, -cut0, cut0), a1 = MathHelper.clamp(h1 * open, -cut1, cut1);
				if (side > 0) quad(v, m, x0 * open, -cut0, x1 * open, -cut1, x1 * open, a1, x0 * open, a0, z, c);
				else quad(v, m, x1 * open, -cut1, x0 * open, -cut0, x0 * open, a0, x1 * open, a1, z, c);
			}
		}
		// the edge
		VertexConsumer g = buffers.getBuffer(RenderLayer.getLightning());
		int rim = b.rift;
		float beat = .75f + .25f * MathHelper.sin(age * .31f);
		for (int i = 0; i < n; i++) {
			int k = (i + 1) % n;
			for (int layer = 0; layer < 3; layer++) {
				float out = 1 + (layer == 0 ? .05f : layer == 1 ? .18f : .48f) * (gate ? .8f : 1.3f), in = layer == 0 ? .955f : .99f;
				int c0 = (int) (255 * (layer == 0 ? 1 : layer == 1 ? .55f : .16f) * beat * open) << 24 | (layer == 0 ? mix(rim, 0xFFFFFF, .65f) : rim);
				for (int side = -1; side <= 1; side += 2) {
					float z = side * .02f;
					g.vertex(m, px[i] * in, py[i] * in, z).color(c0);
					g.vertex(m, px[k] * in, py[k] * in, z).color(c0);
					g.vertex(m, px[k] * out, py[k] * out, z).color(layer == 0 ? c0 : rim);
					g.vertex(m, px[i] * out, py[i] * out, z).color(layer == 0 ? c0 : rim);
				}
			}
		}
		// splinters that hang around it
		for (int i = 0; i < (gate ? 10 : 14); i++) {
			float a = r.nextFloat() * MathHelper.TAU + age * (.004f + .01f * r.nextFloat()) * (i % 2 == 0 ? 1 : -1), far = 1.15f + .9f * r.nextFloat(), y = MathHelper.sin(a) * tall * far, x = MathHelper.cos(a) * (wide + .35f) * far, z = (r.nextFloat() - .5f) * 1.1f, s = (.03f + .07f * r.nextFloat()) * open;
			int c = (int) (200 * open) << 24 | mix(rim, 0xFFFFFF, r.nextFloat() * .6f);
			float q = age * .05f + i;
			g.vertex(m, x, y + s * 2.2f, z).color(c);
			g.vertex(m, x - s * MathHelper.cos(q), y, z - s * MathHelper.sin(q)).color(c);
			g.vertex(m, x, y - s * 2.2f, z).color(c);
			g.vertex(m, x + s * MathHelper.cos(q), y, z + s * MathHelper.sin(q)).color(c);
		}
		ms.pop();
		net.minecraft.util.math.Vec3d at = e.getLerpedPos(delta).subtract(dispatcher.camera.getPos());
		Fx.halo(buffers, (float) at.x, (float) at.y + 1.6f, (float) at.z, (gate ? 3.4f : 2.6f) * open, rim, .55f * beat * open);
		super.render(e, yaw, delta, ms, buffers, light);
	}

	/** Half the height of the opening at a place from left to right. */
	private static float inside(float[] px, float[] py, float x) {
		float best = 0;
		for (int i = 0; i < px.length; i++) {
			int k = (i + 1) % px.length;
			float a = px[i], b = px[k];
			if (a <= x && b > x || b <= x && a > x) {
				float y = Math.abs(MathHelper.lerp((x - a) / (b - a), py[i], py[k]));
				best = best == 0 ? y : Math.min(best, y);
			}
		}
		return best * .97f;
	}

	private static void quad(VertexConsumer v, Matrix4f m, float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3, float z, int c) {
		v.vertex(m, x0, y0, z).color(c);
		v.vertex(m, x1, y1, z).color(c);
		v.vertex(m, x2, y2, z).color(c);
		v.vertex(m, x3, y3, z).color(c);
	}
}
