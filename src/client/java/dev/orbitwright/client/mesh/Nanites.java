package dev.orbitwright.client.mesh;

import dev.orbitwright.Orbitwright;
import dev.orbitwright.client.gfx.Pipeline;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Armour made of machines too small to see. Where it is growing it breaks up into tiny blocks: first a dark, wet skin of them
 * runs over the body in fingers, then the plates rise out of it, lock with a flash of heat and take on their colour.
 */
public final class Nanites {
	static final Identifier NET = Orbitwright.id("textures/misc/nanites.png");
	private static final Identifier PLATING = Orbitwright.id("textures/misc/plating.png");
	/** Neighbours do not arrive together but up to this far apart; how far behind the front the skin and the plates have come to rest. */
	static final float RAGGED = 1.7f, SKIN = RAGGED + 1.9f, PLATE = RAGGED + 3.4f, FLIP = 2f;
	/** The seams go on shining for this long. */
	static final float SHINE = 12;
	/** Dark metal, not yet painted. */
	private static final int RAW = 0xFFE4ECF6, COLD = 0xA8E6FF, HOT = 0xFF8A34;
	private static final float[] P = new float[12];

	private Nanites() { }

	static float hash(int q, int i, int j) {
		int x = q * 73856093 ^ i * 19349663 ^ j * 83492791;
		x ^= x >>> 13;
		x *= 0x5bd1e995;
		x ^= x >>> 15;
		return (x & 0xFFFF) / 65535f;
	}

	static float smooth(float a, float b, float t) {
		float u = MathHelper.clamp((t - a) / (b - a), 0, 1);
		return u * u * (3 - 2 * u);
	}

	/**
	 * One cell of a mesh that is still forming.
	 *
	 * @param kind as in {@link MeshRenderer}: 0 lit, 1 its own light, 6 added light
	 * @param age  how far the front is past it, model units
	 */
	static void cell(VertexConsumer out, Mesh mesh, int q, Matrix4f m, Matrix3f n, int kind, boolean metal, boolean base, float age, int tint, float k, int light, int overlay) {
		float[] d = mesh.data;
		boolean own_light = ((int) d[q + Mesh.FLAGS] & Mesh.EMISSIVE) != 0;
		if (kind == 1 && (base || !own_light)) return;
		float nx = d[q + 5], ny = d[q + 6], nz = d[q + 7];
		int across = parts(d, q, 0, 8, base), along = parts(d, q, 0, 24, base);
		for (int i = 0; i < across; i++) for (int j = 0; j < along; j++) {
			float h = hash(q, i, j), own = age - h * RAGGED, other = hash(q + 7, j, i);
			if (own <= 0) continue;
			float up, size, shine = 0;
			int color, glow = COLD;
			boolean painted = !base && own > FLIP + other * .7f;
			if (base) {
				float e = Math.min(1, own / 1.9f);
				up = .95f * MathHelper.sin(MathHelper.PI * MathHelper.sqrt(e)) * (.35f + .65f * other);
				size = Math.min(1, .5f + own);
				if (other < .45f) shine = 1 - own / 1.2f;
			} else {
				float e = Math.min(1, own / 3.2f), rest = 1 - e;
				up = -.95f * rest * rest * rest + .42f * MathHelper.sin(MathHelper.PI * e);
				size = Math.min(1, .55f + .6f * e);
				float since = own - FLIP - other * .7f;                       // hot in the moment in which it locks
				if (since > -.5f) {
					shine = .95f * (since < 0 ? 1 + since * 2 : 1 - since / .8f);
					glow = HOT;
				}
			}
			if (kind == 6 && shine <= .04f || kind == 1 && !painted) continue;
			float s0 = i / (float) across, s1 = (i + 1f) / across, t0 = j / (float) along, t1 = (j + 1f) / along, cs = (s0 + s1) / 2, ct = (t0 + t1) / 2, hs = (s1 - s0) / 2 * size, ht = (t1 - t0) / 2 * size;
			float lift = up + (kind == 6 ? .03f : 0);
			corner(d, q, cs - hs, ct - ht, 0);
			corner(d, q, cs + hs, ct - ht, 3);
			corner(d, q, cs + hs, ct + ht, 6);
			corner(d, q, cs - hs, ct + ht, 9);
			if (kind == 6) {
				color = 0xFF000000 | MeshRenderer.scale(glow, shine * shine * .9f);
				for (int v = 0; v < 12; v += 3) put(out, m, n, P[v] + nx * lift, P[v + 1] + ny * lift, P[v + 2] + nz * lift, nx, ny, nz, color, .008f, .008f, OverlayTexture.DEFAULT_UV, MeshRenderer.FULL_BRIGHT);
				continue;
			}
			color = painted ? kind == 1 ? 0xFF000000 | MeshRenderer.scale(tint, k * waking(own)) : tint : RAW;
			if (metal && !Pipeline.casting()) color = color & 0xFFFFFF | (int) (255 * (painted ? d[q + Mesh.GLOSS] : .8f)) << 24;
			float u0 = mesh.rawU, v0 = mesh.rawV, u1 = u0, v1 = v0, u2 = u0, v2 = v0, u3 = u0, v3 = v0;
			if (painted) {
				u0 = at(d, q + 3, s0, t0);
				v0 = at(d, q + 4, s0, t0);
				u1 = at(d, q + 3, s1, t0);
				v1 = at(d, q + 4, s1, t0);
				u2 = at(d, q + 3, s1, t1);
				v2 = at(d, q + 4, s1, t1);
				u3 = at(d, q + 3, s0, t1);
				v3 = at(d, q + 4, s0, t1);
			}
			float X = nx * lift, Y = ny * lift, Z = nz * lift;
			put(out, m, n, P[0] + X, P[1] + Y, P[2] + Z, nx, ny, nz, color, u0, v0, overlay, light);
			put(out, m, n, P[3] + X, P[4] + Y, P[5] + Z, nx, ny, nz, color, u1, v1, overlay, light);
			put(out, m, n, P[6] + X, P[7] + Y, P[8] + Z, nx, ny, nz, color, u2, v2, overlay, light);
			put(out, m, n, P[9] + X, P[10] + Y, P[11] + Z, nx, ny, nz, color, u3, v3, overlay, light);
			float deep = base ? up : Math.min(1, own) * .7f;                    // the walls of the little block
			if (kind != 0 || deep < .07f || !base && size >= 1 && up < .05f) continue;
			for (int a = 0; a < 12; a += 3) {
				int b = (a + 3) % 12;
				float ex = P[b] - P[a], ey = P[b + 1] - P[a + 1], ez = P[b + 2] - P[a + 2], wx = ey * nz - ez * ny, wy = ez * nx - ex * nz, wz = ex * ny - ey * nx, x = X - nx * deep, y = Y - ny * deep, z = Z - nz * deep;
				put(out, m, n, P[a] + X, P[a + 1] + Y, P[a + 2] + Z, wx, wy, wz, color, u0, v0, overlay, light);
				put(out, m, n, P[a] + x, P[a + 1] + y, P[a + 2] + z, wx, wy, wz, color, u0, v0, overlay, light);
				put(out, m, n, P[b] + x, P[b + 1] + y, P[b + 2] + z, wx, wy, wz, color, u2, v2, overlay, light);
				put(out, m, n, P[b] + X, P[b + 1] + Y, P[b + 2] + Z, wx, wy, wz, color, u2, v2, overlay, light);
			}
		}
	}

	/** Eyes, palms and reactor flicker on when their cells have locked. */
	static float waking(float age) {
		float t = (age - FLIP) / 4.5f;
		return t >= 1 ? 1 : Math.max(.05f, t * t + .55f * MathHelper.sin(t * 19) * (1 - t) * t * 2);
	}

	/** The net of light between cells that have just locked: added on top, fading with the distance from the front. */
	static void net(VertexConsumer out, float[] d, int q, Matrix4f m, Matrix3f n, float strength, int rgb) {
		if (strength < .02f) return;
		int color = 0xFF000000 | MeshRenderer.scale(rgb, strength);
		float nx = d[q + 5], ny = d[q + 6], nz = d[q + 7], ax = Math.abs(nx), ay = Math.abs(ny), az = Math.abs(nz);
		for (int v = q; v < q + 32; v += 8) {
			float x = d[v], y = d[v + 1], z = d[v + 2];
			put(out, m, n, x + nx * .02f, y + ny * .02f, z + nz * .02f, nx, ny, nz, color, (ax > az && ax > ay ? z : x) / 8, (ay > ax && ay > az ? z : y) / 8, OverlayTexture.DEFAULT_UV, MeshRenderer.FULL_BRIGHT);
		}
	}

	/** One cell of a quad as a little block that stands out by {@code lift} and has walls {@code deep} long. {@code down} moves it towards the feet. */
	static void block(VertexConsumer out, Mesh mesh, int q, Matrix4f m, Matrix3f n, float s0, float s1, float t0, float t1, float size, float lift, float down, float deep, boolean light_only, int color, boolean raw, int light, int overlay, float nx, float ny, float nz) {
		float[] d = mesh.data;
		float cs = (s0 + s1) / 2, ct = (t0 + t1) / 2, hs = (s1 - s0) / 2 * size, ht = (t1 - t0) / 2 * size;
		corner(d, q, cs - hs, ct - ht, 0);
		corner(d, q, cs + hs, ct - ht, 3);
		corner(d, q, cs + hs, ct + ht, 6);
		corner(d, q, cs - hs, ct + ht, 9);
		float X = nx * lift, Y = ny * lift + down, Z = nz * lift;
		for (int v = 0; v < 12; v += 3) {
			float s = v == 0 || v == 9 ? s0 : s1, t = v < 6 ? t0 : t1;
			put(out, m, n, P[v] + X, P[v + 1] + Y, P[v + 2] + Z, nx, ny, nz, color, light_only ? .008f : raw ? mesh.rawU : at(d, q + 3, s, t), light_only ? .008f : raw ? mesh.rawV : at(d, q + 4, s, t), light_only ? OverlayTexture.DEFAULT_UV : overlay, light_only ? MeshRenderer.FULL_BRIGHT : light);
		}
		if (light_only || deep < .05f) return;
		float u = raw ? mesh.rawU : at(d, q + 3, cs, ct), w = raw ? mesh.rawV : at(d, q + 4, cs, ct);
		for (int a = 0; a < 12; a += 3) {
			int b = (a + 3) % 12;
			float ex = P[b] - P[a], ey = P[b + 1] - P[a + 1], ez = P[b + 2] - P[a + 2], wx = ey * nz - ez * ny, wy = ez * nx - ex * nz, wz = ex * ny - ey * nx, x = X - nx * deep, y = Y - ny * deep, z = Z - nz * deep;
			put(out, m, n, P[a] + X, P[a + 1] + Y, P[a + 2] + Z, wx, wy, wz, color, u, w, overlay, light);
			put(out, m, n, P[a] + x, P[a + 1] + y, P[a + 2] + z, wx, wy, wz, color, u, w, overlay, light);
			put(out, m, n, P[b] + x, P[b + 1] + y, P[b + 2] + z, wx, wy, wz, color, u, w, overlay, light);
			put(out, m, n, P[b] + X, P[b + 1] + Y, P[b + 2] + Z, wx, wy, wz, color, u, w, overlay, light);
		}
	}

	static int parts(float[] d, int q, int a, int b, boolean base) {
		float x = d[q + b] - d[q + a], y = d[q + b + 1] - d[q + a + 1], z = d[q + b + 2] - d[q + a + 2];
		return MathHelper.clamp(Math.round(MathHelper.sqrt(x * x + y * y + z * z) / (base ? .46f : .55f)), 1, 3);
	}

	private static float at(float[] d, int q, float s, float t) {
		return (d[q] * (1 - s) + d[q + 8] * s) * (1 - t) + (d[q + 24] * (1 - s) + d[q + 16] * s) * t;
	}

	private static void corner(float[] d, int q, float s, float t, int to) {
		P[to] = at(d, q, s, t);
		P[to + 1] = at(d, q + 1, s, t);
		P[to + 2] = at(d, q + 2, s, t);
	}

	private static void put(VertexConsumer out, Matrix4f m, Matrix3f n, float x, float y, float z, float nx, float ny, float nz, int color, float u, float v, int overlay, int light) {
		float X = n.m00 * nx + n.m10 * ny + n.m20 * nz, Y = n.m01 * nx + n.m11 * ny + n.m21 * nz, Z = n.m02 * nx + n.m12 * ny + n.m22 * nz, l = MathHelper.inverseSqrt(X * X + Y * Y + Z * Z);
		out.vertex(m.m00() * x + m.m10() * y + m.m20() * z + m.m30(), m.m01() * x + m.m11() * y + m.m21() * z + m.m31(), m.m02() * x + m.m12() * y + m.m22() * z + m.m32(), color, u, v, overlay, light, X * l, Y * l, Z * l);
	}

	// ------------------------------------------------------------------ tools that grow out of an arm

	private static VertexConsumer solid(VertexConsumerProvider buffers) {
		return buffers.getBuffer(Pipeline.metal() ? Metal.of(PLATING) : RenderLayer.getEntitySolid(PLATING));
	}

	private static int paint(int rgb, float gloss) {
		return Pipeline.metal() && !Pipeline.casting() ? rgb & 0xFFFFFF | (int) (gloss * 255) << 24 : 0xFF000000 | rgb;
	}

	/** A block with its middle at x y z, half as wide as hx hy hz. */
	private static void block(VertexConsumer out, Matrix4f m, Matrix3f n, float x, float y, float z, float hx, float hy, float hz, int color, int light) {
		for (int f = 0; f < 6; f++) {
			int axis = f >> 1, side = (f & 1) * 2 - 1;
			float nx = axis == 0 ? side : 0, ny = axis == 1 ? side : 0, nz = axis == 2 ? side : 0;
			// two directions in the face, turning so that it faces outwards
			float ax = axis == 1 ? 1 : 0, ay = axis == 2 ? 1 : 0, az = axis == 0 ? 1 : 0, bx = ny * az - nz * ay, by = nz * ax - nx * az, bz = nx * ay - ny * ax;
			for (int v = 0; v < 4; v++) {
				float a = v == 0 || v == 3 ? -1 : 1, b = v < 2 ? -1 : 1;
				put(out, m, n, x + (nx + ax * a + bx * b) * hx, y + (ny + ay * a + by * b) * hy, z + (nz + az * a + bz * b) * hz, nx, ny, nz, color, a * .5f + .5f, b * .5f + .5f, OverlayTexture.DEFAULT_UV, light);
			}
		}
	}

	private static final int ROWS = 9, COLUMNS = 6;
	private static final float TILE = 1.42f;

	/** Is there a tile of the shield here? A tall shape that comes to a point below. */
	private static boolean shield(int c, int r) {
		int w = Math.abs(c);
		return w <= COLUMNS && r >= -ROWS && r <= ROWS && w <= (r > 2 ? COLUMNS - (r - 2) * .82f : r < -6 ? COLUMNS - (-6 - r) * 1.5f : COLUMNS);
	}

	/**
	 * A shield that grows tile by tile out of the forearm: a frame and ribs of solid metal, and between them panes of energy that
	 * its bearer can see through. Bone space, facing +x.
	 */
	public static void shield(VertexConsumerProvider buffers, Matrix4f m, float x, float y, float z, float open, int light, int main, int trim, int energy, float time) {
		m = new Matrix4f(m).translate(x + 1.3f, y, z).rotateZ(.26f).translate(-x, -y, -z);     // turned towards whoever is in front of its bearer
		Matrix3f n = m.normal(new Matrix3f());
		float front = open * (ROWS + COLUMNS * .6f + 5);
		for (int pass = 0; pass < 2; pass++) {
			VertexConsumer out = pass == 0 ? solid(buffers) : Pipeline.casting() ? null : buffers.getBuffer(RenderLayer.getEyes(NET));
			if (out == null) return;
			for (int c = -COLUMNS; c <= COLUMNS; c++) for (int r = -ROWS; r <= ROWS; r++) {
				if (!shield(c, r)) continue;
				float own = front - MathHelper.sqrt(c * c * .5f + r * r) - hash(c * 31 + 5, r, 3) * 2.2f;
				if (own <= 0) continue;
				boolean rim = !(shield(c - 1, r) && shield(c + 1, r) && shield(c, r - 1) && shield(c, r + 1)), rib = c == 0 || r == 0 || Math.abs(c) + Math.abs(r) <= 2, pane = !rim && !rib;
				float e = Math.min(1, own / 2.6f), pop = 1 + .8f * MathHelper.sin(MathHelper.PI * e) * (1 - e), half = TILE / 2 * Math.min(1, .3f + e) * (pane ? 1 : .97f);
				float u = c / (float) COLUMNS, w = r / (float) ROWS, out_ = x + 2.3f * (1 - u * u * .8f - w * w * .5f) + (1 - e) * -1.6f, high = y + r * TILE, side = z + c * TILE;
				if (pass == 0) {
					if (pane && own > 3) continue;                              // the metal draws back to the ribs, the pane stays
					float thick = (pane ? .2f * (1 - Math.max(0, own - 2)) : rim ? .62f : .5f) * pop;
					int color = own < 1.6f ? 0x3A3F4A : rim ? trim : rib ? main : 0x3A3F4A;
					block(out, m, n, out_, high, side, thick, half, half, paint(color, .7f), light);
					continue;
				}
				float hot = own < 1.4f ? 0 : 1 - Math.abs(own - 2.2f) / .8f, cold = own < 1.2f ? 1 - own / 1.2f : 0, wave = MathHelper.sin(time * .16f - (r * r + c * c) * .09f);
				float glow = pane && own > 2 ? Math.min(1, (own - 2) / 2) * (.30f + .07f * wave) : 0;
				int color = glow > 0 ? MeshRenderer.scale(energy, glow) : cold > 0 ? MeshRenderer.scale(COLD, cold * .8f) : hot > 0 ? MeshRenderer.scale(HOT, hot * .8f) : 0;
				if (color == 0) continue;
				for (int s = -1; s <= 1; s += 2) for (int v = 0; v < 4; v++) {
					float a = (v == 0 || v == 3 ? -1 : 1) * s, b = v < 2 ? -1 : 1, g = glow > 0 ? 0 : (.66f * pop) * s;
					put(out, m, n, out_ + g, high + a * half, side + b * half, s, 0, 0, 0xFF000000 | color, glow > 0 ? (c + b * .5f) * TILE / 8 : .008f, glow > 0 ? (r + a * .5f * s) * TILE / 8 : .008f, OverlayTexture.DEFAULT_UV, MeshRenderer.FULL_BRIGHT);
				}
			}
		}
	}

	/** Socket and spine of the energy blade, built from the wrist to the tip. */
	public static void hilt(VertexConsumerProvider buffers, Matrix4f m, float x, float y, float length, float open, int light, int main, int trim) {
		Matrix3f n = m.normal(new Matrix3f());
		VertexConsumer out = solid(buffers);
		float front = open * (length + 7);
		for (int i = -4; i * 1.05f < length * .84f; i++) {
			float at = i * 1.05f, own = front - Math.abs(at) - hash(i + 40, 2, 9) * 1.4f;
			if (own <= 0) continue;
			float e = Math.min(1, own / 2.2f), pop = 1 + .7f * MathHelper.sin(MathHelper.PI * e) * (1 - e), thin = i < 0 ? 1 : 1 - .75f * at / length;
			int color = paint(own < 1.6f ? 0x3A3F4A : i == -1 || i == -4 ? trim : i < 0 ? main : 0x5A616E, .75f);
			if (i < 0) for (int s = -1; s <= 1; s += 2) block(out, m, n, x + .1f, y + at, s * 1.15f, .85f * pop * e, .5f, .5f * pop, color, light);
			block(out, m, n, x, y + at, 0, (i < 0 ? .75f : .24f) * pop * e, .5f, (i < 0 ? .7f : .62f * thin) * pop, color, light);
		}
	}
}
