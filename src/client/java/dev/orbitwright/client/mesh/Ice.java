package dev.orbitwright.client.mesh;

import dev.orbitwright.Orbitwright;
import dev.orbitwright.client.gfx.Pipeline;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderPhase;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.random.Random;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Ice that grows on a suit: first frost that creeps out of the joints, then sheets on everything that faces up, lumps on the plates and icicles below their edges.
 * Where each piece is and when its turn comes is worked out once for each model.
 */
public final class Ice extends RenderPhase {
	private static final Identifier FROST = Orbitwright.id("textures/fx/frost.png"), ICE = Orbitwright.id("textures/fx/ice.png");
	private static final RenderLayer FROST_LAYER = RenderLayer.of("ow_frost", VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, VertexFormat.DrawMode.QUADS, 1 << 16, true, false,
			RenderLayer.MultiPhaseParameters.builder().program(ENTITY_TRANSLUCENT_PROGRAM).texture(new Texture(FROST, false, false)).transparency(TRANSLUCENT_TRANSPARENCY).lightmap(ENABLE_LIGHTMAP).overlay(ENABLE_OVERLAY_COLOR).layering(POLYGON_OFFSET_LAYERING).writeMaskState(COLOR_MASK).build(true));
	private static final RenderLayer ICE_LAYER = RenderLayer.of("ow_ice", VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, VertexFormat.DrawMode.QUADS, 1 << 15, true, false,
			RenderLayer.MultiPhaseParameters.builder().program(ENTITY_TRANSLUCENT_PROGRAM).texture(new Texture(ICE, false, false)).transparency(TRANSLUCENT_TRANSPARENCY).lightmap(ENABLE_LIGHTMAP).overlay(ENABLE_OVERLAY_COLOR).build(true));

	/** A piece of ice: four corners it stands on, where it grows to, how pointed it is, and when its turn is. */
	private record Piece(int bone, float[] foot, float cx, float cy, float cz, float hx, float hy, float hz, float taper, float at, boolean thin, float u, float v, float[] normals) {}

	/** Frost on one quad of the model: when it gets to each of the corners. */
	private record Rime(int bone, int quad, float[] at, int axis) {}

	private record Shape(List<Piece> pieces, List<Rime> rime) {}

	private static final Map<Mesh, Shape> SHAPES = new WeakHashMap<>();

	private static float hash(int x, int y, int z) {
		int h = x * 374761393 + y * 668265263 + z * 1274126177;
		h = (h ^ h >>> 13) * 1103515245;
		return ((h ^ h >>> 16) & 0xFFFF) / 65535f;
	}

	/** 0..1, smooth. */
	private static float noise(float x, float y, float z) {
		int i = MathHelper.floor(x), j = MathHelper.floor(y), k = MathHelper.floor(z);
		float u = smooth(0, 1, x - i), v = smooth(0, 1, y - j), w = smooth(0, 1, z - k);
		return MathHelper.lerp(w, MathHelper.lerp(v, MathHelper.lerp(u, hash(i, j, k), hash(i + 1, j, k)), MathHelper.lerp(u, hash(i, j + 1, k), hash(i + 1, j + 1, k))),
				MathHelper.lerp(v, MathHelper.lerp(u, hash(i, j, k + 1), hash(i + 1, j, k + 1)), MathHelper.lerp(u, hash(i, j + 1, k + 1), hash(i + 1, j + 1, k + 1))));
	}

	private static float smooth(float a, float b, float x) {
		x = MathHelper.clamp((x - a) / (b - a), 0, 1);
		return x * x * (3 - 2 * x);
	}

	private static Shape make(Mesh mesh) {
		List<Piece> pieces = new ArrayList<>();
		List<Rime> rime = new ArrayList<>();
		float[] d = mesh.data;
		float owed = 0;
		for (Mesh.Bone b : mesh.bones) {
			if (b.name.equals("cockpit")) continue;
			boolean arm = b.name.endsWith("_arm"), head = b.name.equals("head") || b.name.equals("faceplate"), body = b.name.equals("body"), leg = b.name.contains("leg") || b.name.contains("shin") || b.name.contains("foot");
			for (Mesh.Group g : b.groups) {
				if (g.base()) continue;
				float low = -1e9f;
				for (int q = g.first() * Mesh.STRIDE; q < (g.first() + g.count()) * Mesh.STRIDE; q += Mesh.STRIDE) for (int v = 0; v < 32; v += 8) low = Math.max(low, d[q + v + 1]);
				for (int n = g.first(); n < g.first() + g.count(); n++) {
					int q = n * Mesh.STRIDE, flags = (int) d[q + Mesh.FLAGS];
					if ((flags & (Mesh.EMISSIVE | Mesh.GLASS | Mesh.CAP | Mesh.BASE)) != 0) continue;
					Vector3f p0 = at(d, q), p1 = at(d, q + 8), p2 = at(d, q + 16), p3 = at(d, q + 24), c = new Vector3f(p0).add(p1).add(p2).add(p3).div(4);
					Vector3f across = new Vector3f(p2).sub(p0).cross(new Vector3f(p3).sub(p1));
					float area = across.length() / 2;
					if (area < .02f) continue;
					Vector3f normal = new Vector3f(d[q + 5], d[q + 6], d[q + 7]).normalize();
					float up = Math.max(0, -normal.y);
					float[] when = new float[4];
					Vector3f[] ps = {p0, p1, p2, p3};
					for (int v = 0; v < 4; v++) {
						Vector3f p = ps[v];
						float ends = MathHelper.clamp(Math.min(Math.abs(p.y - b.top), Math.abs(p.y - b.bottom)) / (.30f * (b.bottom - b.top)), 0, 1);
						when[v] = -.19f + .36f * noise((p.x + b.px) * .55f, (p.y + b.py) * .55f, (p.z + b.pz) * .55f) + .10f * ends - .08f * up;
					}
					float ax = Math.abs(normal.x), ay = Math.abs(normal.y), az = Math.abs(normal.z);
					rime.add(new Rime(b.index, q, when, ax > ay && ax > az ? 0 : ay > az ? 1 : 2));
					Random r = Random.create(n * 31L + b.index * 7919L);
					r.nextInt();
					// a sheet over the whole plate
					if (area > .8f && Math.min(new Vector3f(p1).sub(p0).length(), new Vector3f(p2).sub(p1).length()) > .45f && r.nextFloat() < .22f + .65f * up) {
						float h = (.10f + .22f * r.nextFloat()) * (1 + 1.5f * up);
						float[] foot = new float[12];
						for (int v = 0; v < 4; v++) put(foot, v, new Vector3f(ps[v]).lerp(c, .06f + .18f * r.nextFloat()));
						pieces.add(piece(b.index, foot, new Vector3f(normal).mul(h), .78f, .27f + .50f * r.nextFloat() - .10f * up, false, r));
					}
					// lumps
					owed += area * (arm && up > .4f ? 3.2f : head && up > .4f ? 2.0f : body ? 1.3f : arm ? 1.2f : head ? .55f : leg ? .7f : 1);
					int most = 3;
					while (owed > 9 && most-- > 0) {
						owed -= 9;
						Vector3f s = new Vector3f(p0).lerp(p1, r.nextFloat()).lerp(new Vector3f(p3).lerp(p2, r.nextFloat()), r.nextFloat());
						float size = (.28f + .62f * r.nextFloat() * r.nextFloat() + .22f * up) * (arm && up > .4f ? 1.55f : head && up > .4f ? 1.25f : 1), turn = r.nextFloat() * 6.28f;
						Vector3f u = new Vector3f(Math.abs(normal.y) > .8f ? 1 : 0, Math.abs(normal.y) > .8f ? 0 : 1, 0).cross(normal).normalize(), w = new Vector3f(normal).cross(u).normalize();
						Vector3f a = new Vector3f(u).mul(MathHelper.cos(turn)).add(new Vector3f(w).mul(MathHelper.sin(turn))).mul(size), e = new Vector3f(normal).cross(new Vector3f(a)).mul(.6f + .5f * r.nextFloat());
						s.sub(new Vector3f(normal).mul(.10f));
						float[] foot = new float[12];
						put(foot, 0, new Vector3f(s).sub(a).sub(e));
						put(foot, 1, new Vector3f(s).add(a).sub(e));
						put(foot, 2, new Vector3f(s).add(a).add(e));
						put(foot, 3, new Vector3f(s).sub(a).add(e));
						Vector3f tip = new Vector3f(normal).add((r.nextFloat() - .5f) * .7f, (r.nextFloat() - .5f) * .7f, (r.nextFloat() - .5f) * .7f).normalize().mul(.10f + size * (.7f + .9f * r.nextFloat()) * (1 + .5f * up));
						pieces.add(piece(b.index, foot, tip, .35f + .4f * r.nextFloat(), .24f + .62f * r.nextFloat() - .08f * up, false, r));
					}
					// icicles along the lower edge
					if (Math.abs(normal.y) > .55f) continue;
					List<Vector3f> edge = new ArrayList<>();
					for (Vector3f p : ps) if (p.y > low - .08f) edge.add(p);
					if (edge.size() < 2) continue;
					Vector3f e0 = edge.get(0), e1 = edge.get(1);
					float len = e0.distance(e1), chance = arm && c.y < (b.top + b.bottom) / 2 ? .75f : head ? .30f : body ? .38f : leg ? .22f : .42f;
					for (float t = r.nextFloat() * .6f; t < len; t += .55f + .7f * r.nextFloat()) {
						if (r.nextFloat() > chance) continue;
						Vector3f s = new Vector3f(e0).lerp(e1, t / Math.max(len, .01f)).add(0, -.12f, 0);
						float wide = .11f + .13f * r.nextFloat(), tall = .5f + 2.1f * r.nextFloat() * r.nextFloat() + (arm ? .4f : 0);
						float[] foot = {s.x - wide, s.y, s.z - wide, s.x + wide, s.y, s.z - wide, s.x + wide, s.y, s.z + wide, s.x - wide, s.y, s.z + wide};
						pieces.add(piece(b.index, foot, new Vector3f(normal.x * .12f * tall, tall, normal.z * .12f * tall), .08f, .34f + .52f * r.nextFloat(), true, r));
					}
				}
			}
		}
		return new Shape(pieces, rime);
	}

	private static Vector3f at(float[] d, int i) {
		return new Vector3f(d[i], d[i + 1], d[i + 2]);
	}

	private static void put(float[] to, int i, Vector3f p) {
		to[i * 3] = p.x;
		to[i * 3 + 1] = p.y;
		to[i * 3 + 2] = p.z;
	}

	private static Piece piece(int bone, float[] f, Vector3f h, float taper, float at, boolean thin, Random r) {
		float cx = (f[0] + f[3] + f[6] + f[9]) / 4, cy = (f[1] + f[4] + f[7] + f[10]) / 4, cz = (f[2] + f[5] + f[8] + f[11]) / 4;
		float[] normals = new float[15];
		Vector3f top = new Vector3f(h).normalize();
		normals[12] = top.x;
		normals[13] = top.y;
		normals[14] = top.z;
		for (int i = 0; i < 4; i++) {
			int j = (i + 1) % 4;
			Vector3f n = new Vector3f(f[j * 3] - f[i * 3], f[j * 3 + 1] - f[i * 3 + 1], f[j * 3 + 2] - f[i * 3 + 2]).cross(h);
			Vector3f out = new Vector3f((f[i * 3] + f[j * 3]) / 2 - cx, (f[i * 3 + 1] + f[j * 3 + 1]) / 2 - cy, (f[i * 3 + 2] + f[j * 3 + 2]) / 2 - cz);
			if (n.dot(out) < 0) n.negate();
			if (n.lengthSquared() < 1e-8f) n.set(top);
			n.normalize().add(new Vector3f(top).mul((1 - taper) * .4f)).normalize();
			normals[i * 3] = n.x;
			normals[i * 3 + 1] = n.y;
			normals[i * 3 + 2] = n.z;
		}
		return new Piece(bone, f, cx, cy, cz, h.x, h.y, h.z, taper, Math.max(.22f, at), thin, r.nextFloat(), r.nextFloat(), normals);
	}

	/** Right after {@link MeshRenderer#draw} of the same model. @param level 0..1 @param melt 0..1: wet and clear, about to slide off */
	public static void draw(Mesh mesh, MeshPose pose, VertexConsumerProvider buffers, int light, float level, float melt) {
		if (level < .02f || Pipeline.casting()) return;
		Shape s = SHAPES.computeIfAbsent(mesh, Ice::make);
		VertexConsumer out = buffers.getBuffer(FROST_LAYER);
		float[] d = mesh.data;
		float strong = (1 - .30f * melt) * 255;
		for (Rime f : s.rime) {
			if (hidden(pose, f.bone)) continue;
			float a0 = smooth(f.at[0], f.at[0] + .21f, level), a1 = smooth(f.at[1], f.at[1] + .21f, level), a2 = smooth(f.at[2], f.at[2] + .21f, level), a3 = smooth(f.at[3], f.at[3] + .21f, level);
			if (a0 + a1 + a2 + a3 < .03f) continue;
			Matrix4f m = MeshRenderer.POS[f.bone];
			Matrix3f n = MeshRenderer.NOR[f.bone];
			float nx = d[f.quad + 5], ny = d[f.quad + 6], nz = d[f.quad + 7], wx = n.m00 * nx + n.m10 * ny + n.m20 * nz, wy = n.m01 * nx + n.m11 * ny + n.m21 * nz, wz = n.m02 * nx + n.m12 * ny + n.m22 * nz;
			for (int v = 0; v < 4; v++) {
				int i = f.quad + v * 8;
				float x = d[i] + nx * .03f, y = d[i + 1] + ny * .03f, z = d[i + 2] + nz * .03f, a = v == 0 ? a0 : v == 1 ? a1 : v == 2 ? a2 : a3;
				float u = (f.axis == 0 ? d[i + 2] : d[i]) / 7, w = (f.axis == 1 ? d[i + 2] : d[i + 1]) / 7;
				out.vertex(m.m00() * x + m.m10() * y + m.m20() * z + m.m30(), m.m01() * x + m.m11() * y + m.m21() * z + m.m31(), m.m02() * x + m.m12() * y + m.m22() * z + m.m32(), (int) (a * strong) << 24 | 0xF2F8FF, u, w, OverlayTexture.DEFAULT_UV, light, wx, wy, wz);
			}
		}
		if (level < .22f) return;
		out = buffers.getBuffer(ICE_LAYER);
		float[] foot = new float[12], tip = new float[12];
		for (Piece p : s.pieces) {
			if (p.at >= level || hidden(pose, p.bone)) continue;
			float g = smooth(p.at, p.at + .16f, level), wide = .30f + .70f * g;
			Matrix4f m = MeshRenderer.POS[p.bone];
			Matrix3f n = MeshRenderer.NOR[p.bone];
			for (int v = 0; v < 12; v += 3) {
				float x = p.cx + (p.foot[v] - p.cx) * wide, y = p.cy + (p.foot[v + 1] - p.cy) * wide, z = p.cz + (p.foot[v + 2] - p.cz) * wide;
				point(m, foot, v, x, y, z);
				point(m, tip, v, p.cx + (x - p.cx) * p.taper + p.hx * g, p.cy + (y - p.cy) * p.taper + p.hy * g, p.cz + (z - p.cz) * p.taper + p.hz * g);
			}
			int alpha = (int) ((p.thin ? 205 : 222) * (1 - .35f * melt)) << 24, side = alpha | 0xCFE6F8, top = alpha | 0xF6FBFF;
			float tall = MathHelper.sqrt(p.hx * p.hx + p.hy * p.hy + p.hz * p.hz) / 6;
			for (int i = 0; i < 4; i++) {
				int j = (i + 1) % 4;
				float nx = p.normals[i * 3], ny = p.normals[i * 3 + 1], nz = p.normals[i * 3 + 2], wx = n.m00 * nx + n.m10 * ny + n.m20 * nz, wy = n.m01 * nx + n.m11 * ny + n.m21 * nz, wz = n.m02 * nx + n.m12 * ny + n.m22 * nz;
				float u0 = p.u + i * .21f, u1 = u0 + .18f;
				vertex(out, foot, i, side, u0, p.v, light, wx, wy, wz);
				vertex(out, foot, j, side, u1, p.v, light, wx, wy, wz);
				vertex(out, tip, j, top, u1, p.v + tall, light, wx, wy, wz);
				vertex(out, tip, i, top, u0, p.v + tall, light, wx, wy, wz);
			}
			if (p.thin) continue;
			float nx = p.normals[12], ny = p.normals[13], nz = p.normals[14], wx = n.m00 * nx + n.m10 * ny + n.m20 * nz, wy = n.m01 * nx + n.m11 * ny + n.m21 * nz, wz = n.m02 * nx + n.m12 * ny + n.m22 * nz;
			for (int i = 0; i < 4; i++) vertex(out, tip, i, top, p.u + (i == 1 || i == 2 ? .2f : 0), p.v + (i > 1 ? .2f : 0), light, wx, wy, wz);
		}
	}

	private static boolean hidden(MeshPose pose, int i) {
		return !pose.visible[i] || pose.reveal[i] < 1 || pose.coil[i] != null || pose.carry[i] != null || pose.plates != null || pose.open[i] > .01f;
	}

	private static void point(Matrix4f m, float[] to, int i, float x, float y, float z) {
		to[i] = m.m00() * x + m.m10() * y + m.m20() * z + m.m30();
		to[i + 1] = m.m01() * x + m.m11() * y + m.m21() * z + m.m31();
		to[i + 2] = m.m02() * x + m.m12() * y + m.m22() * z + m.m32();
	}

	private static void vertex(VertexConsumer out, float[] p, int i, int c, float u, float v, int light, float nx, float ny, float nz) {
		out.vertex(p[i * 3], p[i * 3 + 1], p[i * 3 + 2], c, u, v, OverlayTexture.DEFAULT_UV, light, nx, ny, nz);
	}

	private Ice() {
		super("", () -> { }, () -> { });
	}
}
