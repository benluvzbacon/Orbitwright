package dev.orbitwright.client.fx;

import dev.orbitwright.Orbitwright;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.*;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Additive light effects: flames, beams, halos and the shield. */
public final class Fx {
	private static final Identifier GLOW = Orbitwright.id("textures/misc/glow.png");
	private static final Identifier SHIELD = Orbitwright.id("textures/misc/shield.png");

	private static void tri(VertexConsumer out, Matrix4f m, float ax, float ay, float az, int ca, float bx, float by, float bz, int cb, float cx, float cy, float cz, int cc) {
		out.vertex(m, ax, ay, az).color(ca);
		out.vertex(m, bx, by, bz).color(cb);
		out.vertex(m, cx, cy, cz).color(cc);
		out.vertex(m, cx, cy, cz).color(cc);       // back side as well, so it never vanishes from inside
		out.vertex(m, bx, by, bz).color(cb);
		out.vertex(m, ax, ay, az).color(ca);
	}

	/** Tapered tube along +y from (x,y,z); colours are ARGB. */
	private static void tube(VertexConsumer out, Matrix4f m, float x, float y, float z, float r0, float r1, float len, int seg, int c0, int c1, float spin) {
		for (int i = 0; i < seg; i++) {
			float a = spin + i * MathHelper.TAU / seg, b = spin + (i + 1) * MathHelper.TAU / seg;
			float ax = MathHelper.cos(a), az = MathHelper.sin(a), bx = MathHelper.cos(b), bz = MathHelper.sin(b);
			tri(out, m, x + ax * r0, y, z + az * r0, c0, x + bx * r0, y, z + bz * r0, c0, x + bx * r1, y + len, z + bz * r1, c1);
			tri(out, m, x + ax * r0, y, z + az * r0, c0, x + bx * r1, y + len, z + bz * r1, c1, x + ax * r1, y + len, z + az * r1, c1);
		}
	}

	private static int argb(int rgb, float alpha) {
		return (int) (MathHelper.clamp(alpha, 0, 1) * 255) << 24 | rgb & 0xFFFFFF;
	}

	/** Thruster exhaust pointing along the matrix' +y axis. Sizes in model units. */
	public static void flame(VertexConsumerProvider buffers, Matrix4f m, float x, float y, float z, float radius, float length, int rgb, float power, float time) {
		if (power < .02f) return;
		VertexConsumer out = buffers.getBuffer(RenderLayer.getDragonRays());
		float flicker = .86f + .14f * MathHelper.sin(time * 2.9f) * MathHelper.cos(time * 1.7f + x);
		float len = length * power * flicker;
		tube(out, m, x, y, z, radius * .55f, 0, len * .55f, 8, argb(0xFFFFFF, .95f * power), argb(0xFFFFFF, 0), time * .3f);
		tube(out, m, x, y, z, radius * .8f, radius * .15f, len * .8f, 8, argb(rgb, .7f * power), argb(rgb, 0), -time * .2f);
		tube(out, m, x, y, z, radius, radius * 1.15f, len, 10, argb(rgb, .28f * power), argb(rgb, 0), time * .1f);
		for (int i = 0; i < 3; i++) {                 // shock diamonds drifting down the jet
			float t = (time * .09f + i / 3f) % 1;
			tube(out, m, x, y + len * t * .7f, z, radius * .1f, radius * .5f * (1 - t), len * .06f, 6, argb(0xFFFFFF, .5f * power * (1 - t)), argb(rgb, 0), 0);
		}
	}

	/** Square bar or chain between two points of a matrix, model units, already shaded colour. */
	public static void rod(VertexConsumerProvider buffers, Matrix4f m, float x0, float y0, float z0, float x1, float y1, float z1, float width, int rgb, boolean chain) {
		VertexConsumer out = buffers.getBuffer(RenderLayer.getDebugQuads());
		Vector3f d = new Vector3f(x1 - x0, y1 - y0, z1 - z0), u = Math.abs(d.y) > .7f * d.length() ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0), v = new Vector3f(d).cross(u).normalize();
		u.set(v).cross(d).normalize();
		int n = chain ? Math.max(1, Math.round(d.length() / (width * 3.2f))) : 1;
		for (int i = 0; i < n; i++) {
			float a = i / (float) n, b = (i + (chain ? 1.15f : 1)) / n;
			for (int k = 0; k < (chain ? 1 : 4); k++) {                          // links are flat and turned in turn, rods have four sides
				Vector3f p = k % 2 == 0 ? u : v, q = k % 2 == 0 ? v : u;
				if (chain && i % 2 == 1) p = v;
				float off = chain ? 0 : k < 2 ? width / 2 : -width / 2, w = width / 2;
				int c = 0xFF000000 | dev.orbitwright.client.mesh.MeshRenderer.scale(rgb, chain ? i % 2 == 0 ? 1 : .7f : k % 2 == 0 ? 1 : .75f);
				float[][] e = {{a, -w}, {a, w}, {b, w}, {b, -w}};
				for (float[] g : e) out.vertex(m, (x0 + d.x * g[0] + p.x * g[1] + q.x * off) / 16, (y0 + d.y * g[0] + p.y * g[1] + q.y * off) / 16, (z0 + d.z * g[0] + p.z * g[1] + q.z * off) / 16).color(c);
			}
		}
	}

	/** Flat arc in the x-z plane of a matrix, angles in radians; {@code a0} and {@code a1} are the opacity at the inner and outer edge. */
	public static void arc(VertexConsumerProvider buffers, Matrix4f m, float x, float y, float z, float r0, float r1, float from, float to, int rgb, float a0, float a1) {
		VertexConsumer out = buffers.getBuffer(RenderLayer.getDragonRays());
		int n = Math.max(1, (int) Math.ceil((to - from) * 7)), c0 = argb(rgb, a0), c1 = argb(rgb, a1);
		for (int i = 0; i < n; i++) {
			float a = from + (to - from) * i / n, b = from + (to - from) * (i + 1) / n;
			float ax = MathHelper.cos(a), az = MathHelper.sin(a), bx = MathHelper.cos(b), bz = MathHelper.sin(b);
			tri(out, m, x + ax * r0, y, z + az * r0, c0, x + bx * r0, y, z + bz * r0, c0, x + bx * r1, y, z + bz * r1, c1);
			tri(out, m, x + ax * r0, y, z + az * r0, c0, x + bx * r1, y, z + bz * r1, c1, x + ax * r1, y, z + az * r1, c1);
		}
	}

	/** Trail through camera-relative points: one soft-edged band that always faces the camera. */
	public static void trail(VertexConsumerProvider buffers, Vec3d[] p, float[] width, float[] alpha, int rgb) {
		VertexConsumer out = buffers.getBuffer(RenderLayer.getDragonRays());
		Matrix4f id = new Matrix4f();
		Vector3f[] side = new Vector3f[p.length];
		for (int i = 0; i < p.length; i++) {
			Vec3d d = p[Math.min(p.length - 1, i + 1)].subtract(p[Math.max(0, i - 1)]), s = d.crossProduct(p[i]);
			side[i] = s.lengthSquared() < 1e-9 ? new Vector3f(1, 0, 0) : s.normalize().toVector3f();
		}
		for (int i = 0; i + 1 < p.length; i++) {
			if (alpha[i] < .004f && alpha[i + 1] < .004f) continue;
			for (int k = -1; k <= 1; k += 2) {
				float ax = (float) p[i].x, ay = (float) p[i].y, az = (float) p[i].z, bx = (float) p[i + 1].x, by = (float) p[i + 1].y, bz = (float) p[i + 1].z, u = k * width[i], v = k * width[i + 1];
				int c = argb(rgb, alpha[i]), e = argb(rgb, alpha[i + 1]), z = rgb & 0xFFFFFF;
				tri(out, id, ax, ay, az, c, ax + side[i].x * u, ay + side[i].y * u, az + side[i].z * u, z, bx, by, bz, e);
				tri(out, id, bx, by, bz, e, ax + side[i].x * u, ay + side[i].y * u, az + side[i].z * u, z, bx + side[i + 1].x * v, by + side[i + 1].y * v, bz + side[i + 1].z * v, z);
			}
		}
	}

	/** Camera-facing glow at a camera-relative position. */
	public static void halo(VertexConsumerProvider buffers, float x, float y, float z, float size, int rgb, float strength) {
		if (strength < .02f) return;
		Camera cam = MinecraftClient.getInstance().gameRenderer.getCamera();
		Vector3f l = cam.getDiagonalPlane(), u = cam.getVerticalPlane();
		float d = MathHelper.sqrt(x * x + y * y + z * z), pull = d < .5f ? 1 : (d - Math.min(.22f + size * .25f, d * .4f)) / d;
		quad(buffers.getBuffer(RenderLayer.getEyes(GLOW)), new Matrix4f(), x * pull, y * pull, z * pull, l.x * size, l.y * size, l.z * size, u.x * size, u.y * size, u.z * size, scale(rgb, strength));
	}

	/** Glow attached to a model-space point of a bone matrix. */
	public static void halo(VertexConsumerProvider buffers, Matrix4f bone, float x, float y, float z, float size, int rgb, float strength) {
		Vector3f p = bone.transformPosition(x, y, z, new Vector3f());
		halo(buffers, p.x, p.y, p.z, size, rgb, strength);
	}

	/** Flat glow for screens. */
	public static void guiHalo(VertexConsumerProvider buffers, Matrix4f bone, float x, float y, float z, float size, int rgb, float strength) {
		Vector3f p = bone.transformPosition(x, y, z, new Vector3f());
		quad(buffers.getBuffer(RenderLayer.getEyes(GLOW)), new Matrix4f(), p.x, p.y, p.z + 6, -size, 0, 0, 0, -size, 0, scale(rgb, strength));
	}

	private static int scale(int rgb, float k) {
		return 0xFF000000 | dev.orbitwright.client.mesh.MeshRenderer.scale(rgb, Math.min(1, k));
	}

	private static void quad(VertexConsumer out, Matrix4f m, float x, float y, float z, float lx, float ly, float lz, float ux, float uy, float uz, int color) {
		float[][] c = {{1, -1, 0, 1}, {-1, -1, 1, 1}, {-1, 1, 1, 0}, {1, 1, 0, 0}};
		for (float[] k : c) {
			Vector3f p = m.transformPosition(x + lx * k[0] + ux * k[1], y + ly * k[0] + uy * k[1], z + lz * k[0] + uz * k[1], new Vector3f());
			out.vertex(p.x, p.y, p.z, color, k[2], k[3], OverlayTexture.DEFAULT_UV, 0xF000F0, 0, 1, 0);
		}
	}

	/** Beam between two camera-relative points: white core, coloured body, soft glow and energy rings. */
	public static void beam(VertexConsumerProvider buffers, Vec3d from, Vec3d to, float radius, int rgb, float strength, float time, boolean source) {
		Vec3d d = to.subtract(from);
		float len = (float) d.length();
		if (len < .05f || strength < .02f) return;
		Matrix4f m = new Matrix4f().translate((float) from.x, (float) from.y, (float) from.z);
		m.rotateTowards((float) (d.x / len), (float) (d.y / len), (float) (d.z / len), Math.abs(d.y / len) > .98 ? 1 : 0, Math.abs(d.y / len) > .98 ? 0 : 1, 0);
		m.rotateX(MathHelper.HALF_PI);                        // +y now runs along the beam
		VertexConsumer out = buffers.getBuffer(RenderLayer.getDragonRays());
		float pulse = 1 + .1f * MathHelper.sin(time * 2.4f);
		tube(out, m, 0, 0, 0, radius * .42f * pulse, radius * .42f * pulse, len, 8, argb(0xFFFFFF, strength), argb(0xFFFFFF, strength), time * .4f);
		tube(out, m, 0, 0, 0, radius * .75f * pulse, radius * .75f * pulse, len, 10, argb(rgb, .55f * strength), argb(rgb, .55f * strength), -time * .3f);
		tube(out, m, 0, 0, 0, radius * 1.35f, radius * 1.35f, len, 12, argb(rgb, .22f * strength), argb(rgb, .22f * strength), time * .2f);
		for (int i = 0; i < Math.min(14, 2 + len / 2.4f); i++) {
			float y = (time * .9f + i * 2.4f) % len;
			tube(out, m, 0, y, 0, radius * 1.35f, radius * 1.9f, .28f, 10, argb(0xFFFFFF, .45f * strength), argb(rgb, 0), time * .5f + i);
		}
		if (source) halo(buffers, (float) from.x, (float) from.y, (float) from.z, radius * 5, rgb, strength);
		halo(buffers, (float) to.x, (float) to.y, (float) to.z, radius * 7 * pulse, rgb, strength);
	}

	/** Curved hexagon shield in front of the left forearm; bone space, normal along +x. */
	public static void shield(VertexConsumerProvider buffers, Matrix4f m, float x, float y, float z, float radius, float open, int rgb, float time) {
		VertexConsumer out = buffers.getBuffer(RenderLayer.getEyes(SHIELD));
		int n = 8;
		float shimmer = .72f + .1f * MathHelper.sin(time * .35f);
		for (int i = -n; i < n; i++) for (int k = -n; k < n; k++) {
			float[] a = {i, k, i + 1, k, i + 1, k + 1, i, k + 1};
			boolean in = true;
			for (int v = 0; v < 8 && in; v += 2) in = hex(a[v] / n, a[v + 1] / n) <= open;
			if (!in) continue;
			for (int side = 0; side < 2; side++) for (int v = 0; v < 4; v++) {
				int j = (side == 0 ? v : 3 - v) * 2;
				float u = a[j] / n, w = a[j + 1] / n, r = hex(u, w), bulge = (1 - r * r) * radius * .22f;
				Vector3f p = m.transformPosition(x + bulge, y + w * radius * 1.25f, z + u * radius, new Vector3f());
				out.vertex(p.x, p.y, p.z, scale(rgb, shimmer * (r > open - .18f ? 1 : .55f)), u * 1.6f + .5f, w * 2f + .5f, OverlayTexture.DEFAULT_UV, 0xF000F0, 0, 1, 0);
			}
		}
	}

	private static float hex(float x, float y) {
		x = Math.abs(x);
		y = Math.abs(y);
		return Math.max(y, y * .5f + x * .866f);
	}
}
