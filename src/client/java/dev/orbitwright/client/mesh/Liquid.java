package dev.orbitwright.client.mesh;

import dev.orbitwright.client.gfx.Pipeline;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.util.math.MathHelper;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Armour that is a liquid. It runs over the body as a film with a thick, round edge, sends strands ahead of it, and where it has come
 * to rest the shape of the armour swells out of it while the gaps in between turn black. Wounds close in the same way, and the hood
 * runs back into a band around the forehead.
 *
 * Every corner of the model knows how far the metal has to run to get there. What matters for its look is its age: how far the front
 * has gone beyond it.
 */
public final class Liquid {
	/** From this age on everything is at rest; the front has to go this much further than the farthest corner. */
	static final float REST = 11, TAIL = REST + .6f;
	/** How far the lining lies outside the skin, and how far the film has to be past a place to hide it. */
	private static final float SKIN = .3f, CLOSED = 2.6f;
	private static final int MOST = 5, NODES = (MOST + 1) * (MOST + 1);

	private static final Map<Mesh, Liquid> ALL = new WeakHashMap<>();

	private final Mesh mesh;
	/** four per quad: way from the chest; way back into what remains of the hood, for the hood only */
	private final float[] dist, hood, gap;
	/** twelve per quad: the place on the lining below each corner */
	private final float[] low;
	private final float hoodMax;
	/** a spot of bare metal in the texture */
	public final float u, v;
	private final Anchor[] anchors, resting;

	/** Where a strand can grow from. */
	private record Anchor(int bone, int quad, float x, float y, float z, float nx, float ny, float nz, float tx, float ty, float tz, float seed) { }

	public static Liquid of(Mesh m) {
		return ALL.computeIfAbsent(m, Liquid::new);
	}

	private Liquid(Mesh mesh) {
		this.mesh = mesh;
		float[] d = mesh.data;
		dist = new float[mesh.quads * 4];
		hood = new float[mesh.quads * 4];
		gap = new float[mesh.quads * 4];
		low = new float[mesh.quads * 12];
		float u = mesh.rawU, v = mesh.rawV, most = 0, best = 0;
		for (int q = 0; q < mesh.quads; q++) {
			int o = q * Mesh.STRIDE;
			float ax = d[o + 16] - d[o], ay = d[o + 17] - d[o + 1], az = d[o + 18] - d[o + 2], size = ax * ax + ay * ay + az * az;
			if (d[o + Mesh.GLOSS] > .97f && size > best) {
				best = size;
				u = (d[o + 3] + d[o + 19]) / 2;
				v = (d[o + 4] + d[o + 20]) / 2;
			}
		}
		this.u = u;
		this.v = v;
		for (Mesh.Bone b : mesh.bones) {
			float[] box = lining(b);
			boolean mask = b.name.equals("faceplate");
			for (Mesh.Group g : b.groups) for (int q = g.first(); q < g.first() + g.count(); q++) for (int c = 0; c < 4; c++) {
				int o = q * Mesh.STRIDE + c * 8;
				float x = d[o], y = d[o + 1], z = d[o + 2], X = x + b.px, Y = 24 - y - b.py, Z = -z - b.pz;
				dist[q * 4 + c] = way(b.name, X, Y, Z) - (Z > 1.5f && b.name.equals("body") ? 5.5f * s(5, 2.2f, MathHelper.sqrt(X * X * .6f + sq(Y - 21.5f) * 1.5f)) : 0);      // the reactor is there first
				gap[q * 4 + c] = round(b.name, X, Y, Z);
				if (mask) most = Math.max(most, hood[q * 4 + c] = back(X, Y, Z));
				for (int k = 0; k < 3; k++) low[q * 12 + c * 3 + k] = MathHelper.clamp(d[o + k], box[k], box[k + 3]);
			}
		}
		hoodMax = most;
		List<Anchor> all = new ArrayList<>(), rest = new ArrayList<>();
		for (Mesh.Bone b : mesh.bones) for (Mesh.Group g : b.groups) for (int q = g.first(); q < g.first() + g.count(); q++) {
			float h = Nanites.hash(q, 11, 5);
			int o = q * Mesh.STRIDE;
			if (((int) d[o + Mesh.FLAGS] & (Mesh.EMISSIVE | Mesh.GLASS)) != 0) continue;
			float wide = MathHelper.sqrt(sq(d[o + 16] - d[o]) + sq(d[o + 17] - d[o + 1]) + sq(d[o + 18] - d[o + 2]));
			if (g.base() && wide > 1.2f && h < (b.name.equals("faceplate") ? .16f : .11f)) all.add(anchor(b, q, h * 60));
			// at rest a few play around the neck and the shoulder blades
			if (!g.base() && b.name.equals("body") && d[o + 7] > .6f && d[o + 1] > .8f && d[o + 1] < 6 && wide > .9f && Nanites.hash(q, 3, 8) < .22f && rest.size() < 7) rest.add(anchor(b, q, h * 60));
		}
		anchors = all.toArray(new Anchor[0]);
		resting = rest.toArray(new Anchor[0]);
	}

	private static float sq(float x) {
		return x * x;
	}

	private Anchor anchor(Mesh.Bone b, int q, float seed) {
		float[] d = mesh.data, f = b.name.equals("faceplate") ? hood : dist;
		int o = q * Mesh.STRIDE, k = q * 4;
		float ex = d[o + 8] - d[o], ey = d[o + 9] - d[o + 1], ez = d[o + 10] - d[o + 2], gx = d[o + 24] - d[o], gy = d[o + 25] - d[o + 1], gz = d[o + 26] - d[o + 2];
		float e = ex * ex + ey * ey + ez * ez + 1e-5f, g = gx * gx + gy * gy + gz * gz + 1e-5f, s = (f[k + 1] - f[k]) / e, t = (f[k + 3] - f[k]) / g;
		float tx = ex * s + gx * t, ty = ey * s + gy * t, tz = ez * s + gz * t, l = MathHelper.sqrt(tx * tx + ty * ty + tz * tz);
		if (l < 1e-3f) {
			tx = 0;
			ty = l = 1;
			tz = 0;
		}
		float nx = d[o + 5] + d[o + 21], ny = d[o + 6] + d[o + 22], nz = d[o + 7] + d[o + 23], n = MathHelper.sqrt(nx * nx + ny * ny + nz * nz);
		return new Anchor(b.index, q, (d[o] + d[o + 16]) / 2, (d[o + 1] + d[o + 17]) / 2, (d[o + 2] + d[o + 18]) / 2, nx / n, ny / n, nz / n, tx / l, ty / l, tz / l, seed);
	}

	/** Smallest and largest corner of the lining that belongs to a bone, in its own space. */
	private float[] lining(Mesh.Bone b) {
		Mesh.Bone from = b;
		if (!based(b)) from = b.name.equals("head") && mesh.has("faceplate") ? mesh.bone("faceplate") : b.core != b ? b.core : b.parent >= 0 ? mesh.bones[b.parent] : b;
		float[] r = {1e9f, 1e9f, 1e9f, -1e9f, -1e9f, -1e9f};
		for (Mesh.Group g : from.groups) if (g.base()) for (int q = g.first() * Mesh.STRIDE; q < (g.first() + g.count()) * Mesh.STRIDE; q += Mesh.STRIDE) for (int c = 0; c < 32; c += 8) for (int k = 0; k < 3; k++) {
			float at = mesh.data[q + c + k] + (k == 0 ? from.px - b.px : k == 1 ? from.py - b.py : from.pz - b.pz);
			r[k] = Math.min(r[k], at);
			r[k + 3] = Math.max(r[k + 3], at);
		}
		return r[0] > r[3] ? new float[]{-1e9f, -1e9f, -1e9f, 1e9f, 1e9f, 1e9f} : r;
	}

	private static boolean based(Mesh.Bone b) {
		for (Mesh.Group g : b.groups) if (g.base()) return true;
		return false;
	}

	private static float s(float a, float b, float t) {
		float u = MathHelper.clamp((t - a) / (b - a), 0, 1);
		return u * u * (3 - 2 * u);
	}

	/** The same as {@code flow} in tools/meshlib.py: x to the left of the wearer, y up from the ground, z forwards. */
	private static float way(String bone, float x, float y, float z) {
		float way, turn, seed, reach, left = x > 0 ? 1 : -1;
		if (bone.equals("head") || bone.equals("faceplate")) {
			way = 15.2f + .55f * Math.max(0, y - 24) + 2.6f * s(-3, 4.5f, z) * s(25, 29, y);
			turn = (float) Math.atan2(x, z);
			seed = 1.7f;
			reach = 2.4f;
		} else if (bone.contains("arm") || bone.contains("hand")) {
			way = 6.4f + .92f * Math.max(0, 24.4f - y) + .8f * s(2, -2, z);
			turn = (float) Math.atan2(z, Math.abs(x) - 6);
			seed = 3.1f + left;
			reach = 4.4f;
		} else if (bone.contains("leg") || bone.contains("shin") || bone.contains("foot") || bone.contains("calf")) {
			way = 9.2f + .92f * Math.max(0, 12.4f - y) + .8f * s(2, -2, z);
			turn = (float) Math.atan2(z, Math.abs(x) - 2);
			seed = 5.9f + left;
			reach = 4.4f;
		} else {
			float r = MathHelper.sqrt(x * x + (y - 20.5f) * (y - 20.5f));
			way = r + 1.1f * Math.max(0, 2.2f - z);
			turn = (float) Math.atan2(y - 20.5f, x) + (z < 0 ? .9f : 0);
			seed = .4f;
			reach = 3.6f * s(3, 8, r + Math.max(0, 2.2f - z));
		}
		turn += .38f * MathHelper.sin(way * .55f + seed);
		float ridge = .5f * MathHelper.sin(3 * turn + 2.3f * seed) + .32f * MathHelper.sin(5 * turn + 4.1f * seed + .2f * way) + .28f * MathHelper.sin(8 * turn - 1.7f * seed);
		return Math.max(0, way - reach * .5f * ridge);
	}

	/** How far round the limb a place is: 0 in the middle of the front, 1 at the back. */
	private static float round(String bone, float x, float y, float z) {
		float side = x > 0 ? 1 : -1, mid = bone.contains("arm") || bone.contains("hand") ? 6 * side : bone.contains("leg") || bone.contains("shin") || bone.contains("foot") || bone.contains("calf") ? 2 * side : 0;
		return Math.abs((float) MathHelper.atan2(x - mid, z)) / MathHelper.PI + .035f * MathHelper.sin(y * .9f + mid) + .02f * MathHelper.sin(y * 2.3f - mid * 3);
	}

	/** How far a place on the hood is from the band, the ears, the chin and the neck, into which it runs back. */
	private static float back(float x, float y, float z) {
		float wide = Math.max(Math.abs(x), Math.abs(z)), band = y > 32.3f ? 2.6f + 4.6f - Math.min(4.6f, wide) : Math.abs(y - 29.9f) - .5f;
		float ear = Math.abs(x) > 4.2f ? MathHelper.sqrt(sq(y - 28.2f) + sq(z)) - 1.6f : 99, chin = z > 4.2f ? MathHelper.sqrt(x * x * .7f + sq(y - 24)) - 1.4f : 99, neck = z < -4.2f ? Math.abs(y - 25.2f) - 1 : 99;
		float d = Math.max(0, Math.min(Math.min(band, ear), Math.min(chin, neck))), turn = (float) Math.atan2(x, z);
		return Math.max(0, d + .55f * MathHelper.sin(turn * 7 + y * .9f) + .4f * MathHelper.sin(turn * 13 - y * 1.7f) + .35f);
	}

	static float closedAt(Mesh mesh, String... bones) {
		return Math.min(.98f, (mesh.baseReach(bones) + CLOSED) / (mesh.nanoMax + TAIL) + .005f);
	}

	static float begin(Mesh mesh, String... bones) {
		return Math.max(0, (mesh.nearest(bones) - 1) / (mesh.nanoMax + TAIL) - .01f);
	}

	// ------------------------------------------------------------------ one frame

	/** state of the bone that is being drawn */
	private float front, mask, gape, time;
	private boolean hooded, resting_, rear, casting;
	@Nullable private Wear torn;

	/** @return whether anything of this bone is still, or again, in motion */
	boolean start(MeshPose pose, int bone, boolean casting) {
		this.casting = casting;
		front = pose.reveal[bone] * (mesh.nanoMax + TAIL);
		hooded = mesh.bones[bone].name.equals("faceplate") && pose.mask > 0;
		mask = (1 - pose.mask) * (hoodMax + TAIL);
		// nobody is in it yet, or any more: it draws back from the spine, or from the breastbone, to let somebody through
		rear = pose.face > 0;
		gape = pose.open[mesh.bones[bone].name.equals("faceplate") ? mesh.bone("head").index : bone];
		torn = pose.wear[bone];
		time = System.nanoTime() / 1_000_000 % 1_000_000 * .001f;
		resting_ = pose.reveal[bone] >= 1 && !hooded && gape < .004f && torn == null;
		return !resting_;
	}

	private float age(int q, int c) {
		float a = Math.min(front * 2.2f, front - dist[q * 4 + c]);
		if (gape >= .004f) a = Math.min(a, REST + 3 + 34 * (rear ? 1 - gap[q * 4 + c] : gap[q * 4 + c]) - gape * (REST + 3 + 34 * .58f));
		return hooded ? Math.min(a, mask - hood[q * 4 + c]) : a;
	}

	/** -1: nothing of this quad is there yet, 1: it is at rest and can be drawn as it is, 0: {@link #quad} has to */
	int look(int q, boolean base, int kind) {
		if (kind == 1 && ((int) mesh.data[q * Mesh.STRIDE + Mesh.FLAGS] & Mesh.EMISSIVE) == 0) return -1;
		if (resting_) return 1;
		float least = 1e9f, most = -1e9f;
		for (int c = 0; c < 4; c++) {
			float a = age(q, c);
			least = Math.min(least, a);
			most = Math.max(most, a);
		}
		if (most <= (base ? 0 : 2.5f)) return -1;
		if (least < REST || base && gape > .01f) return 0;                     // an open suit shows its inside, too
		int o = q * Mesh.STRIDE;
		if (torn == null || !torn.torn(o)) return 1;
		float[] d = mesh.data;
		float x = (d[o] - d[o + 16]) / 2, y = (d[o + 1] - d[o + 17]) / 2, z = (d[o + 2] - d[o + 18]) / 2, wide = MathHelper.sqrt(x * x + y * y + z * z), safe = torn.middle(o, time);
		if (safe - wide * 1.15f > (base ? 2 : 1.5f)) return 1;
		if (casting) return safe > 0 || base && !torn.deep(o) ? 1 : -1;       // nobody looks that closely at a shadow
		return safe + wide * 1.4f < 0 && (!base || torn.deep(o)) ? -1 : 0;
	}

	/** The rim of a wound: thick and smooth, and flat again within two pixels. */
	private static float rim(float safe) {
		float x = MathHelper.clamp(safe / 1.9f, 0, 1), rise = MathHelper.sqrt(MathHelper.clamp(safe / .4f, 0, 1));
		return -SKIN * (1 - rise) + 1.45f * MathHelper.sqrt(x) * (1 - x) * (1 - x);
	}

	/** Height of the film above the lining: a round edge that lies on the skin, a swelling behind it, ripples, and then it is flat. */
	private static float film(float a, float time) {
		float rise = MathHelper.sqrt(MathHelper.clamp(a / 1.15f, 0, 1)), old = Math.max(0, a - 1.15f);
		float k = old > 14 ? 0 : (float) Math.exp(-old / 2.7f);
		return -SKIN * (1 - rise) + (.58f * k + .06f * MathHelper.sin(a * 2.4f - time * 5) * Math.min(1, a * .5f) * (float) Math.sqrt(k)) * rise;
	}

	/** How far the shape of the armour has swollen out of the film. */
	private static float swell(float a) {
		float t = MathHelper.clamp((a - 2.5f) / 5.8f, 0, 1), e = t * t * (3 - 2 * t);
		return e + .11f * MathHelper.sin(MathHelper.PI * t) * t;
	}

	private static final float[] AGE = new float[NODES], PX = new float[NODES], PY = new float[NODES], PZ = new float[NODES], NX = new float[NODES], NY = new float[NODES], NZ = new float[NODES], U = new float[NODES], V = new float[NODES], FORM = new float[NODES], GROWN = new float[NODES], WAKE = new float[NODES];
	private static final int[] TINT = new int[NODES];
	private static final float[][] CUT = new float[8][9];
	private static final float[] F = new float[24];

	private static float mix(float a, float b, float c, float d, float s, float t) {
		return (a * (1 - s) + b * s) * (1 - t) + (d * (1 - s) + c * s) * t;
	}

	/** kind: 0 lit, 1 its own light, 3 reflection on top */
	void quad(VertexConsumer out, int q, Matrix4f m, Matrix3f n, int kind, boolean metal, boolean base, int tint, float glow, int light, int overlay, MeshRenderer.View view, float shade) {
		float[] d = mesh.data;
		int o = q * Mesh.STRIDE, k = q * 4, l = q * 12;
		boolean own = ((int) d[o + Mesh.FLAGS] & Mesh.EMISSIVE) != 0;
		if (kind == 1 && !own) return;
		float ex = d[o + 8] - d[o], ey = d[o + 9] - d[o + 1], ez = d[o + 10] - d[o + 2], gx = d[o + 24] - d[o], gy = d[o + 25] - d[o + 1], gz = d[o + 26] - d[o + 2];
		float e2 = ex * ex + ey * ey + ez * ez + 1e-6f, g2 = gx * gx + gy * gy + gz * gz + 1e-6f;
		float a0 = age(q, 0), a1 = age(q, 1), a2 = age(q, 2), a3 = age(q, 3);
		float least = Math.min(Math.min(a0, a1), Math.min(a2, a3));
		// fine where it runs, a little coarser around a wound that only ripples, and no finer than can be seen from here
		float cell = least < REST ? .52f : .78f;
		if (view == MeshRenderer.View.WORLD) cell *= MathHelper.clamp(MathHelper.sqrt(m.m30() * m.m30() + m.m31() * m.m31() + m.m32() * m.m32()) / 5, 1, 4);
		int across = MathHelper.clamp(MathHelper.ceil(MathHelper.sqrt(e2) / cell), 1, MOST), along = MathHelper.clamp(MathHelper.ceil(MathHelper.sqrt(g2) / cell), 1, MOST), w = across + 1;
		boolean holes = torn != null && torn.torn(o), through = holes && base && torn.deep(o), any = false;
		if (holes && base && least >= REST && !through && torn.middle(o, time) + MathHelper.sqrt(e2 + g2) * .6f < -.25f) {      // in the middle of a wound the lining is flat
			across = along = 1;
			w = 2;
		}
		float gloss = d[o + Mesh.GLOSS];
		for (int j = 0; j <= along; j++) for (int i = 0; i <= across; i++) {
			int c = j * w + i;
			float s = i / (float) across, t = j / (float) along;
			float x = mix(d[o], d[o + 8], d[o + 16], d[o + 24], s, t), y = mix(d[o + 1], d[o + 9], d[o + 17], d[o + 25], s, t), z = mix(d[o + 2], d[o + 10], d[o + 18], d[o + 26], s, t);
			float nx = mix(d[o + 5], d[o + 13], d[o + 21], d[o + 29], s, t), ny = mix(d[o + 6], d[o + 14], d[o + 22], d[o + 30], s, t), nz = mix(d[o + 7], d[o + 15], d[o + 23], d[o + 31], s, t);
			float form = mix(a0, a1, a2, a3, s, t), safe = holes ? torn.safe(o, x, y, z, time, 3.5f, through, base ? F : null) : 99, real = mix(d[o + 3], d[o + 11], d[o + 19], d[o + 27], s, t);
			if (base) {
				boolean rim = holes && form >= REST;                                // at rest it only moves around wounds
				float a = through ? Math.min(form, safe * 1.1f) : form, up, e = .12f, steep;
				AGE[c] = a;
				up = rim ? through ? rim(safe) : 0 : film(a, time);
				steep = rim ? through ? (rim(safe + e) - rim(safe - e)) / (2 * e) : 0 : (film(a + e, time) - film(a - e, time)) / (2 * e);
				float black = s(7, 10.5f, form);
				if (safe < 9) {
					if (!through && safe < 3) {                                  // the metal has drawn back, but the lining held
						float f = Math.max(0, rim(safe));
						if (f > up) {
							up = f;
							steep = (Math.max(0, rim(safe + e)) - Math.max(0, rim(safe - e))) / (2 * e);
						}
					}
					black = Math.min(black, safe < 0 && !through ? 1 : s(1.3f, 2, safe));
				}
				// which way it gets older along the surface, for the slope of the film
				float ds = ((a1 - a0) * (1 - t) + (a2 - a3) * t) / e2, dt = ((a3 - a0) * (1 - s) + (a2 - a1) * s) / g2;
				if (safe < 3 && holes) {
					float[] r = F;
					nx -= steep * r[0];
					ny -= steep * r[1];
					nz -= steep * r[2];
				} else {
					nx -= steep * (ex * ds + gx * dt);
					ny -= steep * (ey * ds + gy * dt);
					nz -= steep * (ez * ds + gz * dt);
				}
				PX[c] = x + d[o + 5] * up;
				PY[c] = y + d[o + 6] * up;
				PZ[c] = z + d[o + 7] * up;
				U[c] = u;
				V[c] = v;
				TINT[c] = paint(tint, 1 - .915f * black, black > .5f ? .6f : .99f, metal);
				GROWN[c] = 1;
				WAKE[c] = (1 - black) * .99f + black * .4f;
			} else {
				float p = swell(form) * s(.5f, 1.5f, safe), up = .015f + Math.max(0, film(form, time)) * (1 - Math.min(1, p));
				float lx = mix(low[l], low[l + 3], low[l + 6], low[l + 9], s, t), ly = mix(low[l + 1], low[l + 4], low[l + 7], low[l + 10], s, t), lz = mix(low[l + 2], low[l + 5], low[l + 8], low[l + 11], s, t);
				PX[c] = lx + (x - lx) * p + nx * up;
				PY[c] = ly + (y - ly) * p + ny * up;
				PZ[c] = lz + (z - lz) * p + nz * up;
				float wave = (1 - Math.min(1, p)) * .55f + .10f * (1 - s(6, REST, Math.min(form, safe * 6)));
				nx += wave * MathHelper.sin(x * 2.1f + y * 1.3f + time * 4);
				ny += wave * MathHelper.sin(y * 1.9f - z * 1.7f - time * 3.4f);
				nz += wave * MathHelper.sin(z * 2.3f + x * 1.1f + time * 3.1f);
				GROWN[c] = p;
				AGE[c] = p > .035f ? 1 : -1;
				FORM[c] = own && kind != 1 ? 0 : kind == 1 ? 99 : form;
				U[c] = real;
				V[c] = mix(d[o + 4], d[o + 12], d[o + 20], d[o + 28], s, t);
				WAKE[c] = own ? s(7.4f, 9.6f, form) * s(.8f, 2, safe) : gloss;
				TINT[c] = kind == 1 ? 0xFF000000 | MeshRenderer.scale(tint, glow * (.30f + .70f * WAKE[c])) : paint(tint, 1, own ? .99f : gloss, metal);
			}
			float r = MathHelper.inverseSqrt(nx * nx + ny * ny + nz * nz);
			NX[c] = nx * r;
			NY[c] = ny * r;
			NZ[c] = nz * r;
			any |= AGE[c] > 0;
		}
		if (!any) return;
		for (int j = 0; j < along; j++) for (int i = 0; i < across; i++) {
			int a = j * w + i, b = a + 1, c = b + w, e = a + w;
			if (own) {                                                       // a light opens where the metal has thinned enough
				boolean awake = WAKE[a] + WAKE[b] + WAKE[c] + WAKE[e] > .5f;
				if (awake != (kind == 1)) continue;
			}
			if (base && (AGE[a] <= 0 || AGE[b] <= 0 || AGE[c] <= 0 || AGE[e] <= 0)) {
				if (AGE[a] > 0 || AGE[b] > 0 || AGE[c] > 0 || AGE[e] > 0) edge(out, m, n, kind, light, overlay, view, shade, a, b, c, e);
				continue;
			}
			if (!base && GROWN[a] + GROWN[b] + GROWN[c] + GROWN[e] < .14f) continue;
			boolean bare = !base && FORM[a] + FORM[b] + FORM[c] + FORM[e] < 26;       // plain metal first, its own colours when it is solid; never half and half
			if (base && gape > .01f && kind == 0) for (int p = 3; p >= 0; p--) {      // its inside
				int at = p == 0 ? a : p == 1 ? b : p == 2 ? c : e;
				put(out, m, n, kind, PX[at] - NX[at] * .3f, PY[at] - NY[at] * .3f, PZ[at] - NZ[at] * .3f, -NX[at], -NY[at], -NZ[at], paint(0xFFFFFF, .34f, .5f, metal), u, v, light, overlay, view, 1);
			}
			for (int p = 0; p < 4; p++) {
				int at = p == 0 ? a : p == 1 ? b : p == 2 ? c : e;
				put(out, m, n, kind, PX[at], PY[at], PZ[at], NX[at], NY[at], NZ[at], TINT[at], bare ? u : U[at], bare ? v : V[at], light, overlay, view, shade * WAKE[at]);
			}
		}
	}

	/** A cell across which the edge of the film runs. */
	private static void edge(VertexConsumer out, Matrix4f m, Matrix3f n, int kind, int light, int overlay, MeshRenderer.View view, float shade, int... at) {
		int count = 0, tint = TINT[at[0]];
		for (int i = 0; i < 4; i++) {
			int a = at[i], b = at[(i + 1) % 4];
			if (AGE[a] > 0) node(CUT[count++], a, a, 0);
			if (AGE[a] > 0 != AGE[b] > 0) node(CUT[count++], a, b, AGE[a] / (AGE[a] - AGE[b]));
		}
		for (int i = 1; i + 1 < count; i += 2) for (int p = 0; p < 4; p++) {
			float[] c = CUT[p == 0 ? 0 : Math.min(count - 1, i + p - 1)];
			put(out, m, n, kind, c[0], c[1], c[2], c[3], c[4], c[5], tint, c[6], c[7], light, overlay, view, shade * c[8]);
		}
	}

	private static void node(float[] to, int a, int b, float k) {
		to[0] = PX[a] + (PX[b] - PX[a]) * k;
		to[1] = PY[a] + (PY[b] - PY[a]) * k;
		to[2] = PZ[a] + (PZ[b] - PZ[a]) * k;
		to[3] = NX[a] + (NX[b] - NX[a]) * k;
		to[4] = NY[a] + (NY[b] - NY[a]) * k;
		to[5] = NZ[a] + (NZ[b] - NZ[a]) * k;
		to[6] = U[a];
		to[7] = V[a];
		to[8] = WAKE[a];
	}

	private static int paint(int tint, float k, float gloss, boolean metal) {
		int c = k >= 1 ? tint & 0xFFFFFF : MeshRenderer.scale(tint, k);
		return metal && !Pipeline.casting() ? c | (int) (gloss * 255) << 24 : 0xFF000000 | c;
	}

	private static void put(VertexConsumer out, Matrix4f m, Matrix3f n, int kind, float x, float y, float z, float nx, float ny, float nz, int color, float u, float v, int light, int overlay, MeshRenderer.View view, float shade) {
		float X = m.m00() * x + m.m10() * y + m.m20() * z + m.m30(), Y = m.m01() * x + m.m11() * y + m.m21() * z + m.m31(), Z = m.m02() * x + m.m12() * y + m.m22() * z + m.m32();
		float A = n.m00 * nx + n.m10 * ny + n.m20 * nz, B = n.m01 * nx + n.m11 * ny + n.m21 * nz, C = n.m02 * nx + n.m12 * ny + n.m22 * nz, l = MathHelper.inverseSqrt(A * A + B * B + C * C);
		if (kind == 3) MeshRenderer.mirror(out, X, Y, Z, A * l, B * l, C * l, (int) (shade * 150), view);
		else out.vertex(X, Y, Z, color, u, v, overlay, light, A * l, B * l, C * l);
	}

	// ------------------------------------------------------------------ strands

	/** Everything that moves about outside the surface. Called once per picture, with the matrices of the model still in place. */
	void strands(VertexConsumer out, MeshPose pose, boolean metal, int light, int overlay) {
		float busy = 1 - pose.still, now = System.nanoTime() / 1_000_000 % 1_000_000 * .001f;
		int bone = -1;
		boolean moving = false;
		if (busy > .02f || pose.mask > 0 && pose.mask < 1) for (Anchor a : anchors) {
			if (!pose.visible[a.bone] || pose.reveal[a.bone] <= 0) continue;
			if (a.bone != bone) {
				bone = a.bone;
				moving = start(pose, bone, false) && (pose.reveal[bone] < 1 || hooded);
			}
			if (!moving) continue;
			float old = age(a.quad, 0), k = hooded && pose.mask < 1 && pose.reveal[bone] >= 1 ? 1 : busy;
			if (old < .4f || old > 8) continue;
			float len = 6.2f * MathHelper.sin(MathHelper.PI * MathHelper.sqrt((old - .4f) / 7.6f)) * k * (.55f + .45f * MathHelper.fractionalPart(a.seed * 3.7f));
			if (len > .5f) strand(out, a, len, a.seed * 7 % 1 < .55f, now, metal, light, overlay);
		}
		if (pose.playing > 0) for (Anchor a : resting) {
			if (!pose.visible[a.bone] || pose.reveal[a.bone] < 1) continue;
			float turn = MathHelper.fractionalPart(now / 6.5f + a.seed * .37f);
			if (turn < .42f) strand(out, a, 4.4f * pose.playing * MathHelper.sin(MathHelper.PI * turn / .42f), false, now, metal, light, overlay);
		}
	}

	private static final int JOINTS = 9, AROUND = 5;
	private static final float[] WAY = new float[JOINTS * 3];

	private void strand(VertexConsumer out, Anchor a, float len, boolean creeps, float now, boolean metal, int light, int overlay) {
		// across: n x t
		float bx = a.ny * a.tz - a.nz * a.ty, by = a.nz * a.tx - a.nx * a.tz, bz = a.nx * a.ty - a.ny * a.tx;
		for (int i = 0; i < JOINTS; i++) {
			float s = i / (JOINTS - 1f), t, h, b;
			if (creeps) {                                                   // ahead of the front, in an arch, with its tip on the skin
				t = len * s;
				h = -.15f + .34f * len * MathHelper.sin(MathHelper.PI * s) * (.8f + .2f * MathHelper.sin(now * 5 + a.seed));
				b = .13f * len * MathHelper.sin(s * 5 + now * 6 + a.seed) * s;
			} else {                                                        // out into the air, swaying
				t = len * .55f * s * s + .16f * len * MathHelper.sin(s * 4.2f - now * 4.1f + a.seed) * s;
				h = -.2f + len * (.95f * s - .38f * s * s);
				b = .30f * len * MathHelper.sin(s * 3.1f - now * 3.3f + a.seed * 1.7f) * s;
			}
			WAY[i * 3] = a.x + a.tx * t + a.nx * h + bx * b;
			WAY[i * 3 + 1] = a.y + a.ty * t + a.ny * h + by * b;
			WAY[i * 3 + 2] = a.z + a.tz * t + a.nz * h + bz * b;
		}
		tube(out, MeshRenderer.POS[a.bone], MeshRenderer.NOR[a.bone], WAY, JOINTS, .27f, .05f, a.nx, a.ny, a.nz, paint(0xFFFFFF, 1, .99f, metal), u, v, light, overlay);
	}

	private static final float[] RING = new float[AROUND * 6], NEXT = new float[AROUND * 6];

	/** What everything made of this metal is drawn with. */
	public static VertexConsumer layer(VertexConsumerProvider buffers, Mesh mesh, boolean metal) {
		return buffers.getBuffer(metal ? Metal.of(mesh.texture) : RenderLayer.getEntitySolid(mesh.texture));
	}

	/** The colour of bare metal. */
	public static int mirror(boolean metal) {
		return paint(0xFFFFFF, 1, .99f, metal);
	}

	/** A wire of liquid metal through the given points. */
	public static void tube(VertexConsumer out, Matrix4f m, Matrix3f n, float[] p, int count, float thick, float thin, float ux, float uy, float uz, int color, float u, float v, int light, int overlay) {
		for (int i = 0; i < count; i++) {
			int a = Math.max(0, i - 1) * 3, b = Math.min(count - 1, i + 1) * 3, c = i * 3;
			float tx = p[b] - p[a], ty = p[b + 1] - p[a + 1], tz = p[b + 2] - p[a + 2], l = MathHelper.inverseSqrt(tx * tx + ty * ty + tz * tz + 1e-7f);
			tx *= l;
			ty *= l;
			tz *= l;
			float sx = uy * tz - uz * ty, sy = uz * tx - ux * tz, sz = ux * ty - uy * tx, k = sx * sx + sy * sy + sz * sz;
			if (k < .01f) {
				sx = ty;
				sy = -tx;
				sz = .1f;
				k = sx * sx + sy * sy + sz * sz;
			}
			k = MathHelper.inverseSqrt(k);
			sx *= k;
			sy *= k;
			sz *= k;
			ux = ty * sz - tz * sy;                                         // carried on from joint to joint, so that it does not twist
			uy = tz * sx - tx * sz;
			uz = tx * sy - ty * sx;
			float s = i / (count - 1f), r = MathHelper.lerp(s, thick, thin) * (1 + .22f * MathHelper.sin(s * 15 + p[0] * 3)) * (i == count - 1 ? .4f : 1);
			for (int j = 0; j < AROUND; j++) {
				float w = j * MathHelper.TAU / AROUND, cos = MathHelper.cos(w), sin = MathHelper.sin(w), nx = sx * cos + ux * sin, ny = sy * cos + uy * sin, nz = sz * cos + uz * sin;
				NEXT[j * 6] = p[c] + nx * r;
				NEXT[j * 6 + 1] = p[c + 1] + ny * r;
				NEXT[j * 6 + 2] = p[c + 2] + nz * r;
				NEXT[j * 6 + 3] = nx;
				NEXT[j * 6 + 4] = ny;
				NEXT[j * 6 + 5] = nz;
			}
			if (i > 0) for (int j = 0; j < AROUND; j++) {
				int e = j * 6, f = (j + 1) % AROUND * 6;
				ring(out, m, n, RING, e, color, u, v, light, overlay);
				ring(out, m, n, RING, f, color, u, v, light, overlay);
				ring(out, m, n, NEXT, f, color, u, v, light, overlay);
				ring(out, m, n, NEXT, e, color, u, v, light, overlay);
			}
			System.arraycopy(NEXT, 0, RING, 0, NEXT.length);
		}
	}

	private static void ring(VertexConsumer out, Matrix4f m, Matrix3f n, float[] r, int o, int color, float u, float v, int light, int overlay) {
		put(out, m, n, 0, r[o], r[o + 1], r[o + 2], r[o + 3], r[o + 4], r[o + 5], color, u, v, light, overlay, MeshRenderer.View.WORLD, 0);
	}

	/** Strands across a wound: from rim to rim, drawn by {@link Wear}. */
	void stitch(VertexConsumer out, Matrix4f m, Matrix3f n, float x, float y, float z, float nx, float ny, float nz, float size, float open, int seed, boolean metal, int light) {
		float now = System.nanoTime() / 1_000_000 % 1_000_000 * .001f, ux = Math.abs(ny) > .8f ? 1 : 0, uy = ux == 1 ? 0 : 1;
		float ax = uy * nz, ay = -ux * nz, az = ux * ny - uy * nx, l = MathHelper.inverseSqrt(ax * ax + ay * ay + az * az + 1e-6f);
		ax *= l;
		ay *= l;
		az *= l;
		float bx = ny * az - nz * ay, by = nz * ax - nx * az, bz = nx * ay - ny * ax;
		int many = size > 1.5f || (seed & 3) == 0 ? 2 : 1;
		for (int k = 0; k < many; k++) {
			float h = Nanites.hash(seed, k, 4), turn = k * 2.1f + h * 2, to = turn + 2.5f + h * 1.2f, r = size * (1.05f + .25f * h), free = k == 1 && (seed & 3) == 0 ? 1 : 0;
			for (int i = 0; i < JOINTS; i++) {
				float s = i / (JOINTS - 1f), w = MathHelper.lerp(s, turn, to), in = free > 0 ? r : r * MathHelper.sqrt(1 - .82f * MathHelper.sin(MathHelper.PI * s));
				float lift = free > 0 ? s * size * 1.3f * open : .22f + (.35f + .4f * h) * size * MathHelper.sin(MathHelper.PI * s) * (.7f + .3f * MathHelper.sin(now * 3 + h * 9 + k));
				if (free > 0) w = turn + .5f * MathHelper.sin(s * 4 - now * 4 + h * 7) * s;
				float p = MathHelper.cos(w) * in * open, q = MathHelper.sin(w) * in * open;
				WAY[i * 3] = x + ax * p + bx * q + nx * lift;
				WAY[i * 3 + 1] = y + ay * p + by * q + ny * lift;
				WAY[i * 3 + 2] = z + az * p + bz * q + nz * lift;
			}
			tube(out, m, n, WAY, JOINTS, .14f * Math.min(1, open * 2), free > 0 ? .03f : .11f * Math.min(1, open * 2), nx, ny, nz, paint(0xFFFFFF, 1, .99f, metal), u, v, light, OverlayTexture.DEFAULT_UV);
		}
	}
}
