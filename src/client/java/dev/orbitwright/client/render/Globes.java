package dev.orbitwright.client.render;

import dev.orbitwright.multiverse.Earth;
import dev.orbitwright.space.Noise;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix4f;

/** Small globes of the Earths for displays: lit by themselves, with continents, sea and clouds in their own colours. */
public final class Globes {
	private static final int LAT = 26, LON = 48;
	private static final int[][] COLOURS = new int[Earth.ALL.length][];

	private static int[] colours(Earth e) {
		int[] c = COLOURS[e.ordinal()];
		if (c != null) return c;
		c = new int[LAT * LON];
		for (int i = 0; i < LAT; i++) for (int j = 0; j < LON; j++) {
			double la = Math.PI * ((i + .5) / LAT - .5), lo = Math.PI * 2 * (j + .5) / LON;
			float x = (float) (Math.cos(la) * Math.cos(lo)) * 1.6f + e.ordinal() * 9, y = (float) Math.sin(la) * 1.6f, z = (float) (Math.cos(la) * Math.sin(lo)) * 1.6f;
			float h = .6f * Noise.at(x, y, z, 5) + .4f * Noise.at(x * 2.3f, y * 2.3f, z * 2.3f, 8), v = Noise.at(x * 1.7f + 4, y * 3, z * 1.7f, 11);
			float sea = e.water * .8f - .40f;
			int k = h < sea ? e.sea : h > sea + .28f ? e.high : e.land;
			if (v > .55f - e.clouds * .6f) k = Mix.of(k, e.cloud, .65f);
			if (e == Earth.HOME && Math.abs(la) > 1.25) k = 0xF0F6FF;
			c[i * LON + j] = k;
		}
		return COLOURS[e.ordinal()] = c;
	}

	static final class Mix {
		static int of(int a, int b, float t) {
			return (int) MathHelper.lerp(t, a >> 16 & 255, b >> 16 & 255) << 16 | (int) MathHelper.lerp(t, a >> 8 & 255, b >> 8 & 255) << 8 | (int) MathHelper.lerp(t, a & 255, b & 255);
		}
	}

	/** @param shade direction dependent light: 0 flat, 1 with a dark side */
	public static void draw(VertexConsumerProvider buffers, Matrix4f m, float x, float y, float z, float r, Earth e, float turn, float alpha, float shade) {
		int[] c = colours(e);
		VertexConsumer v = buffers.getBuffer(RenderLayer.getDebugQuads());
		for (int i = 0; i < LAT; i++) {
			float a0 = MathHelper.PI * ((float) i / LAT - .5f), a1 = MathHelper.PI * ((float) (i + 1) / LAT - .5f), c0 = MathHelper.cos(a0) * r, c1 = MathHelper.cos(a1) * r, y0 = MathHelper.sin(a0) * r, y1 = MathHelper.sin(a1) * r;
			for (int j = 0; j < LON; j++) {
				float b0 = MathHelper.TAU * j / LON + turn, b1 = MathHelper.TAU * (j + 1) / LON + turn;
				float l = 1 - shade + shade * MathHelper.clamp(.35f + .8f * (MathHelper.cos(b0) * .55f + MathHelper.sin(a0) * .5f + .25f), .12f, 1.1f);
				int k = c[i * LON + j], col = (int) (alpha * 255) << 24 | (int) Math.min(255, (k >> 16 & 255) * l) << 16 | (int) Math.min(255, (k >> 8 & 255) * l) << 8 | (int) Math.min(255, (k & 255) * l);
				v.vertex(m, x + MathHelper.cos(b0) * c0, y + y0, z - MathHelper.sin(b0) * c0).color(col);
				v.vertex(m, x + MathHelper.cos(b1) * c0, y + y0, z - MathHelper.sin(b1) * c0).color(col);
				v.vertex(m, x + MathHelper.cos(b1) * c1, y + y1, z - MathHelper.sin(b1) * c1).color(col);
				v.vertex(m, x + MathHelper.cos(b0) * c1, y + y1, z - MathHelper.sin(b0) * c1).color(col);
			}
		}
	}

	private Globes() {}
}
