package dev.orbitwright.client.render;

import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix4f;

/** Flat projected graphics in the world: additive, double sided. */
public final class Holo {
	public static void rect(VertexConsumer out, Matrix4f m, float x0, float y0, float x1, float y1, float z, int c0, int c1) {
		float[][] v = {{x0, y0}, {x1, y0}, {x1, y1}, {x0, y0}, {x1, y1}, {x0, y1}};
		for (int side = 0; side < 2; side++) for (int i = 0; i < 6; i++) {
			float[] p = v[side == 0 ? i : 5 - i];
			out.vertex(m, p[0], p[1], z).color(p[1] == y0 ? c0 : c1);
		}
	}

	public static int argb(int rgb, float a) {
		return (int) (MathHelper.clamp(a, 0, 1) * 255) << 24 | rgb & 0xFFFFFF;
	}

	public static void panel(VertexConsumerProvider buffers, Matrix4f m, float x, float y, float w, float h, int rgb, float a) {
		VertexConsumer out = buffers.getBuffer(RenderLayer.getDragonRays());
		rect(out, m, x, y, x + w, y + h, .6f, argb(rgb, a * .55f), argb(rgb, a * .25f));
		for (float ly = y + 2; ly < y + h - 1; ly += 3) rect(out, m, x + 1, ly, x + w - 1, ly + .6f, .5f, argb(rgb, a * .18f), argb(rgb, a * .18f));
		int e = argb(rgb, a * 2.6f);
		rect(out, m, x, y, x + w, y + .8f, .4f, e, e);
		rect(out, m, x, y + h - .8f, x + w, y + h, .4f, e, e);
		for (int s = 0; s < 2; s++) {
			float cx = s == 0 ? x : x + w - 1.6f;
			rect(out, m, cx, y, cx + 1.6f, y + 10, .4f, e, e);
			rect(out, m, cx, y + h - 10, cx + 1.6f, y + h, .4f, e, e);
		}
	}

	/** Dark glass behind a read-out, so it stays readable in front of a bright sky. */
	public static void backing(VertexConsumerProvider buffers, Matrix4f m, float x, float y, float w, float h) {
		VertexConsumer out = buffers.getBuffer(RenderLayer.getTextBackground());
		for (float[] p : new float[][]{{x, y}, {x, y + h}, {x + w, y + h}, {x + w, y}}) out.vertex(m, p[0], p[1], -.6f).color(0xB0041220).light(0xF000F0);
		for (float[] p : new float[][]{{x + w, y}, {x + w, y + h}, {x, y + h}, {x, y}}) out.vertex(m, p[0], p[1], -.6f).color(0xB0041220).light(0xF000F0);
	}

	public static void bar(VertexConsumerProvider buffers, Matrix4f m, float x, float y, float w, float h, float value, int rgb) {
		VertexConsumer out = buffers.getBuffer(RenderLayer.getDragonRays());
		int segments = 20;
		for (int i = 0; i < segments; i++) {
			float x0 = x + w * i / segments, k = i < value * segments ? .9f : .15f;
			rect(out, m, x0, y, x0 + w / segments - .8f, y + h, .3f, argb(rgb, k), argb(rgb, k * .8f));
		}
	}
}
