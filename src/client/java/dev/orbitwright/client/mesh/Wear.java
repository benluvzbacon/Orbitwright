package dev.orbitwright.client.mesh;

import dev.orbitwright.Orbitwright;
import dev.orbitwright.client.fx.Flake;
import dev.orbitwright.client.gfx.Pipeline;
import dev.orbitwright.client.suit.SuitRig;
import dev.orbitwright.item.SuitPieceItem;
import dev.orbitwright.registry.ModParticles;
import dev.orbitwright.registry.ModSounds;
import dev.orbitwright.suit.Ability;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
import dev.orbitwright.suit.SuitWear;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderPhase;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * What a component looks like after what it has been through. Plates get scratches, dents, soot and cracks that lie on their surface.
 * Nanites lose their hold instead: the armour has holes with ragged, glowing rims, through which the dark under-layer can be seen,
 * and goes on shedding loose cells.
 */
public final class Wear extends RenderPhase {
	private static final Identifier MARKS = Orbitwright.id("textures/fx/wear.png");
	private static final RenderLayer LAYER = RenderLayer.of("ow_wear", VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, VertexFormat.DrawMode.QUADS, 1 << 15, true, false,
			RenderLayer.MultiPhaseParameters.builder().program(ENTITY_TRANSLUCENT_PROGRAM).texture(new Texture(MARKS, false, false)).transparency(TRANSLUCENT_TRANSPARENCY).lightmap(ENABLE_LIGHTMAP).overlay(ENABLE_OVERLAY_COLOR).layering(POLYGON_OFFSET_LAYERING).writeMaskState(COLOR_MASK).build(true));
	/** From this much damage on the holes in nanotech go through to whoever is inside. */
	private static final float THROUGH = .5f, THROUGH_LIQUID = .18f;
	private static final int COLD = 0x8FDFFF, RAW = 0xFFC9D2DE;
	private static final long OPENS = 260, CLOSES = 1100;

	private static final class Mark {
		final int code;
		/** milliseconds; 0: long ago, or not yet */
		long born, gone;
		@Nullable Mesh.Bone bone;
		float x, y, z, size, nx, ny, nz;
		/** eight floats per corner, four corners per quad */
		float[] decal;
		/** where it was drawn last, in the world */
		double wx, wy, wz;
		long seen;
		/** liquid metal, for this picture: how wide it is in the armour and in the lining, whether it goes through that, and where its waves begin */
		float radius, lining, phase;
		boolean open;

		Mark(int code, long born) {
			this.code = code;
			this.born = born;
		}

		float grown(long now) {
			float k = born == 0 ? 1 : MathHelper.clamp((now - born) / (float) OPENS, 0, 1);
			if (gone != 0) k *= 1 - Nanites.smooth(0, 1, (now - gone - (SuitWear.seed(code) & 7) * 110) / (float) CLOSES);
			return k;
		}
	}

	private final SuitSlot slot;
	@Nullable private SuitType type;
	private List<Integer> from = List.of();
	private final List<Mark> marks = new ArrayList<>();
	private float level;
	/** liquid metal: the level as it is shown, which follows the real one slowly */
	private float shown = -1;
	private long shownAt;
	@Nullable private Mesh mesh;
	/** nanotech: holes near each quad of the model, null where there are none */
	private Mark[][] near;
	private int picture;
	private int[] known;
	private float[] middles;
	private boolean waiting;
	/** Is somebody inside, whose skin may be seen? */
	public boolean inhabited;

	public Wear(SuitSlot slot) {
		super("", () -> { }, () -> { });
		this.slot = slot;
	}

	private static final Map<Object, Wear[]> ALL = new WeakHashMap<>();

	/** Wear of whatever stands in a machine; kept as long as the machine is. */
	public static Wear[] of(Object owner) {
		return ALL.computeIfAbsent(owner, o -> new Wear[6]);
	}

	/** Takes over the state of a component. */
	public static void put(Wear[] all, SuitSlot slot, ItemStack s) {
		if (!(s.getItem() instanceof SuitPieceItem p)) all[slot.ordinal()] = null;
		else put(all, slot, p.suit, SuitWear.level(s), SuitWear.marks(s));
	}

	public static void put(Wear[] all, SuitSlot slot, @Nullable SuitType type, float level, List<Integer> marks) {
		int i = slot.ordinal();
		if (type == null || all[i] == null && marks.isEmpty()) {
			all[i] = null;
			return;
		}
		if (all[i] == null) {
			all[i] = new Wear(slot);
			all[i].set(type, level, level > .03f || marks.size() > 3 ? marks : List.of());          // the very first hit is shown as it happens
		}
		all[i].set(type, level, marks);
	}

	private void set(SuitType now, float level, List<Integer> list) {
		this.level = level;
		if (now != type) {
			type = now;
			marks.clear();
			mesh = null;
			from = List.copyOf(list);
			for (int c : list) marks.add(new Mark(c, 0));
			return;
		}
		if (list.equals(from)) return;
		from = List.copyOf(list);
		long time = clock();
		List<Integer> fresh = new ArrayList<>(list);
		for (Mark m : marks) if (m.gone == 0 && !fresh.remove((Integer) m.code)) m.gone = time;
		for (int c : fresh) marks.add(new Mark(c, time));
		mesh = null;
	}

	private static long clock() {
		return System.nanoTime() / 1_000_000;
	}

	public boolean nano() {
		return type != null && type.has(Ability.NANOTECH);
	}

	/** Made of liquid metal: it draws back from a wound with a thick rim and closes over it again. */
	public boolean liquid() {
		return type != null && type.has(Ability.LIQUID_METAL);
	}

	/** Can the one inside be seen through it? */
	public boolean through() {
		if (!nano() || (liquid() ? depth() <= 0 : level < THROUGH)) return false;
		for (Mark m : marks) if (deep(m)) return true;
		return false;
	}

	private boolean deep(Mark m) {
		return inhabited && (liquid() ? depth() > 0 : level >= THROUGH) && SuitWear.size(m.code) + (SuitWear.seed(m.code) & 1) > 1;
	}

	/** Liquid metal: how far holes in the lining have opened, 0..1. */
	private float depth() {
		return MathHelper.clamp(((shown < 0 ? level : shown) - THROUGH_LIQUID) / .25f, 0, 1);
	}

	public boolean holes() {
		return near != null && !marks.isEmpty();
	}

	/** The armour is still on its way: it closes first, then the weak places give way again. */
	public void waits() {
		waiting = true;
	}

	/** Has anything to be drawn in place of whole plates? Called once per frame, before the model is. */
	public boolean ready(Mesh now) {
		if (marks.isEmpty()) return false;
		long time = clock();
		shown = shown < 0 ? level : shown + (level - shown) * (1 - (float) Math.exp(-Math.min(500, time - shownAt) / 350f));
		shownAt = time;
		if (waiting) {
			waiting = false;
			for (Mark m : marks) m.born = time + (SuitWear.seed(m.code) & 15) * 30L;
		}
		boolean left = false;
		for (Iterator<Mark> i = marks.iterator(); i.hasNext(); ) {
			Mark m = i.next();
			if (m.gone != 0 && time - m.gone > CLOSES + 900) {
				i.remove();
				left = true;
			}
		}
		if (mesh != now || left) bake(now);
		if (liquid()) measure(time);
		return !marks.isEmpty();
	}

	// ------------------------------------------------------------------ where the marks are

	private void bake(Mesh now) {
		boolean other = mesh != null && mesh != now;
		mesh = now;
		List<Mesh.Bone> bones = new ArrayList<>();
		for (String n : SuitRig.bones(slot)) if (now.has(n) && !n.equals("cockpit") && !n.startsWith("flap") && !n.startsWith("calf")) bones.add(now.bone(n));
		for (Mark m : marks) {
			if (m.bone != null && !other) continue;
			place(m, now, bones);
			if (!nano() && m.bone != null) m.decal = decal(m, now.data);
		}
		near = null;
		if (!nano()) return;
		near = new Mark[now.quads][];
		known = new int[now.quads];
		middles = new float[now.quads];
		float[] d = now.data;
		List<Mark> here = new ArrayList<>();
		for (Mesh.Bone b : bones) for (Mesh.Group g : b.groups) for (int n = g.first(); n < g.first() + g.count(); n++) {
			int q = n * Mesh.STRIDE;
			float x = (d[q] + d[q + 16]) / 2, y = (d[q + 1] + d[q + 17]) / 2, z = (d[q + 2] + d[q + 18]) / 2, ex = d[q] - x, ey = d[q + 1] - y, ez = d[q + 2] - z, wide = MathHelper.sqrt(ex * ex + ey * ey + ez * ez);
			here.clear();
			for (Mark m : marks) if (m.bone == b && (!g.base() || deep(m) || liquid()) && MathHelper.sqrt((m.x - x) * (m.x - x) + (m.y - y) * (m.y - y) + (m.z - z) * (m.z - z)) < m.size * (liquid() ? 1.5f : 1.75f) + wide * (liquid() ? 1.2f : 1) + (liquid() ? 2 : 0)) here.add(m);
			if (!here.isEmpty()) near[n] = here.toArray(new Mark[0]);
		}
	}

	private void place(Mark m, Mesh mesh, List<Mesh.Bone> bones) {
		float[] d = mesh.data;
		Random r = Random.create(SuitWear.seed(m.code) * 2654435761L + 77);
		r.nextInt();
		SuitWear.Side side = SuitWear.side(m.code);
		float dx = side == SuitWear.Side.LEFT ? 1 : side == SuitWear.Side.RIGHT ? -1 : 0, dy = side == SuitWear.Side.TOP ? -1 : 0, dz = side == SuitWear.Side.FRONT ? -1 : side == SuitWear.Side.BACK ? 1 : 0;
		float all = 0;
		int chosen = -1;
		m.bone = null;
		for (Mesh.Bone b : bones) for (Mesh.Group g : b.groups) {
			if (g.base()) continue;
			for (int n = g.first(); n < g.first() + g.count(); n++) {
				int q = n * Mesh.STRIDE;
				if (((int) d[q + Mesh.FLAGS] & (Mesh.EMISSIVE | Mesh.GLASS | Mesh.CAP)) != 0) continue;
				float ax = d[q + 16] - d[q], ay = d[q + 17] - d[q + 1], az = d[q + 18] - d[q + 2], bx = d[q + 24] - d[q + 8], by = d[q + 25] - d[q + 9], bz = d[q + 26] - d[q + 10];
				float cx = ay * bz - az * by, cy = az * bx - ax * bz, cz = ax * by - ay * bx, area = MathHelper.sqrt(cx * cx + cy * cy + cz * cz) / 2;
				if (area < .15f) continue;
				float nx = d[q + 5], ny = d[q + 6], nz = d[q + 7], w = area;
				if (side != SuitWear.Side.ANY) w *= nx * dx + ny * dy + nz * dz > .5f ? 1 : .01f;
				if (b.side != 0 && nx * b.side < -.4f) w *= .08f;                    // the side towards the rest of the body
				if (ny > .6f) w *= .1f;
				all += w;
				if (r.nextFloat() * all < w) {
					chosen = q;
					m.bone = b;
				}
			}
		}
		if (m.bone == null) return;
		float s = .15f + .7f * r.nextFloat(), t = .15f + .7f * r.nextFloat();
		m.x = at(d, chosen, s, t);
		m.y = at(d, chosen + 1, s, t);
		m.z = at(d, chosen + 2, s, t);
		m.nx = d[chosen + 5];
		m.ny = d[chosen + 6];
		m.nz = d[chosen + 7];
		int big = SuitWear.size(m.code);
		float own = .85f + .35f * r.nextFloat();
		m.size = own * (nano() ? 1.05f + .50f * big : switch (SuitWear.kind(m.code)) {
			case CLAW -> 2.3f + .60f * big;
			case DENT -> 1.05f + .30f * big;
			case SCORCH -> 2.3f + .70f * big;
			case CRACK -> 1.9f + .55f * big;
		});
	}

	private static float at(float[] d, int q, float s, float t) {
		return (d[q] * (1 - s) + d[q + 8] * s) * (1 - t) + (d[q + 24] * (1 - s) + d[q + 16] * s) * t;
	}

	/** Lays the picture of a mark over all surfaces around it that face about the same way. */
	private float[] decal(Mark m, float[] d) {
		Random r = Random.create(SuitWear.seed(m.code) * 31L + 9);
		int start = -1;
		float best = 1e9f;
		for (Mesh.Group g : m.bone.groups) if (!g.base()) for (int q = g.first() * Mesh.STRIDE; q < (g.first() + g.count()) * Mesh.STRIDE; q += Mesh.STRIDE) {
			if (((int) d[q + Mesh.FLAGS] & (Mesh.EMISSIVE | Mesh.GLASS | Mesh.CAP)) != 0) continue;
			float x = at(d, q, .5f, .5f) - m.x, y = at(d, q + 1, .5f, .5f) - m.y, z = at(d, q + 2, .5f, .5f) - m.z, off = Math.abs(x * d[q + 5] + y * d[q + 6] + z * d[q + 7]) * 6 + x * x + y * y + z * z;
			if (off < best) {
				best = off;
				start = q;
			}
		}
		if (start < 0) return new float[0];
		Vector3f n = new Vector3f(d[start + 5], d[start + 6], d[start + 7]).normalize(), u = new Vector3f(Math.abs(n.y) > .8f ? 1 : 0, Math.abs(n.y) > .8f ? 0 : 1, 0).cross(n).normalize(), v = new Vector3f(n).cross(u).normalize();
		float turn = SuitWear.kind(m.code) == SuitWear.Kind.CLAW ? (r.nextBoolean() ? 1 : -1) * (.45f + .7f * r.nextFloat()) + (r.nextBoolean() ? MathHelper.PI : 0) : r.nextFloat() * MathHelper.TAU;
		Vector3f t = new Vector3f(u).mul(MathHelper.cos(turn)).add(new Vector3f(v).mul(MathHelper.sin(turn))), b = new Vector3f(n).cross(t);
		float cell = .25f, u0 = r.nextInt(4) * cell, v0 = SuitWear.kind(m.code).ordinal() * cell, deep = Math.max(1.2f, m.size * .7f);
		List<float[]> out = new ArrayList<>();
		for (Mesh.Group g : m.bone.groups) if (!g.base()) for (int q = g.first() * Mesh.STRIDE; q < (g.first() + g.count()) * Mesh.STRIDE; q += Mesh.STRIDE) {
			if (((int) d[q + Mesh.FLAGS] & (Mesh.EMISSIVE | Mesh.GLASS | Mesh.CAP)) != 0 || d[q + 5] * n.x + d[q + 6] * n.y + d[q + 7] * n.z < .3f) continue;
			List<float[]> poly = new ArrayList<>(4);
			float depth = 0;
			for (int c = 0; c < 32; c += 8) {
				float x = d[q + c] - m.x, y = d[q + c + 1] - m.y, z = d[q + c + 2] - m.z;
				poly.add(new float[]{d[q + c], d[q + c + 1], d[q + c + 2], (x * t.x + y * t.y + z * t.z) / m.size, (x * b.x + y * b.y + z * b.z) / m.size, d[q + c + 5], d[q + c + 6], d[q + c + 7]});
				depth += x * n.x + y * n.y + z * n.z;
			}
			if (Math.abs(depth / 4) > deep) continue;
			for (int side = 0; side < 4 && !poly.isEmpty(); side++) poly = clip(poly, 3 + (side >> 1), (side & 1) * 2 - 1);
			for (int i = 1; i + 1 < poly.size(); i += 2) for (int c : new int[]{0, i, i + 1, Math.min(i + 2, poly.size() - 1)}) out.add(poly.get(c));
		}
		float[] flat = new float[out.size() * 8];
		float lift = .022f + (SuitWear.seed(m.code) & 7) * .0022f;
		for (int i = 0; i < out.size(); i++) {
			float[] p = out.get(i);
			int o = i * 8;
			flat[o] = p[0] + p[5] * lift;
			flat[o + 1] = p[1] + p[6] * lift;
			flat[o + 2] = p[2] + p[7] * lift;
			flat[o + 3] = u0 + (p[3] * .49f + .5f) * cell;
			flat[o + 4] = v0 + (p[4] * .49f + .5f) * cell;
			flat[o + 5] = p[5];
			flat[o + 6] = p[6];
			flat[o + 7] = p[7];
		}
		return flat;
	}

	/** Cuts a polygon where coordinate {@code k} times {@code sign} gets larger than one. */
	private static List<float[]> clip(List<float[]> in, int k, int sign) {
		List<float[]> out = new ArrayList<>(in.size() + 1);
		for (int i = 0; i < in.size(); i++) {
			float[] a = in.get(i), b = in.get((i + 1) % in.size());
			float da = 1 - a[k] * sign, db = 1 - b[k] * sign;
			if (da >= 0) out.add(a);
			if (da >= 0 != db >= 0) {
				float w = da / (da - db);
				float[] p = new float[8];
				for (int c = 0; c < 8; c++) p[c] = a[c] + (b[c] - a[c]) * w;
				out.add(p);
			}
		}
		return out;
	}

	// ------------------------------------------------------------------ plates

	/** Right after {@link MeshRenderer#draw} of the same model. */
	public void draw(MeshPose pose, VertexConsumerProvider buffers, int light, boolean world) {
		if (Pipeline.casting() || mesh != pose.mesh) return;
		long now = clock();
		int stitches = 0;
		boolean liquid = liquid(), metal = liquid && world && Pipeline.metal();
		VertexConsumer out = liquid ? buffers.getBuffer(metal ? Metal.of(pose.mesh.texture) : RenderLayer.getEntitySolid(pose.mesh.texture)) : nano() ? null : buffers.getBuffer(LAYER);
		Vec3d cam = world ? MinecraftClient.getInstance().gameRenderer.getCamera().getPos() : null;
		for (Mark k : marks) {
			if (k.bone == null) continue;
			int i = k.bone.index;
			if (!pose.visible[i] || pose.reveal[i] < 1 || pose.coil[i] != null || pose.carry[i] != null || pose.plates != null || pose.open[i] > .01f) continue;
			Matrix4f m = MeshRenderer.POS[i];
			if (cam != null) {
				k.wx = cam.x + m.m00() * k.x + m.m10() * k.y + m.m20() * k.z + m.m30();
				k.wy = cam.y + m.m01() * k.x + m.m11() * k.y + m.m21() * k.z + m.m31();
				k.wz = cam.z + m.m02() * k.x + m.m12() * k.y + m.m22() * k.z + m.m32();
				k.seen = now;
			}
			if (liquid) {
				float open = k.grown(now);
				if (open > .04f && ++stitches <= 2) Liquid.of(pose.mesh).stitch(out, m, MeshRenderer.NOR[i], k.x, k.y, k.z, k.nx, k.ny, k.nz, k.size, open, SuitWear.seed(k.code), metal, light);
				continue;
			}
			if (out == null || k.decal == null) continue;
			Matrix3f n = MeshRenderer.NOR[i];
			int color = (int) (255 * k.grown(now)) << 24 | 0xFFFFFF;
			if (color >>> 24 < 4) continue;
			float[] d = k.decal;
			for (int o = 0; o < d.length; o += 8) {
				float x = d[o], y = d[o + 1], z = d[o + 2], a = d[o + 5], b = d[o + 6], c = d[o + 7];
				out.vertex(m.m00() * x + m.m10() * y + m.m20() * z + m.m30(), m.m01() * x + m.m11() * y + m.m21() * z + m.m31(), m.m02() * x + m.m12() * y + m.m22() * z + m.m32(), color, d[o + 3], d[o + 4], OverlayTexture.DEFAULT_UV, light,
						n.m00 * a + n.m10 * b + n.m20 * c, n.m01 * a + n.m11 * b + n.m21 * c, n.m02 * a + n.m12 * b + n.m22 * c);
			}
		}
	}

	// ------------------------------------------------------------------ nanotech

	/** Is this quad close to a hole, so that it has to be drawn cell by cell? */
	boolean torn(int q) {
		return near != null && near[q / Mesh.STRIDE] != null;
	}

	/** Liquid metal: do holes near this quad go through the lining as well? */
	boolean deep(int q) {
		Mark[] holes = near[q / Mesh.STRIDE];
		if (holes != null) for (Mark m : holes) if (m.open) return true;
		return false;
	}

	/** Everything about the wounds that is the same for a whole picture. */
	private void measure(long now) {
		picture++;
		float wide = .66f + .50f * Math.max(0, shown), lining = MathHelper.sqrt(depth());
		for (Mark m : marks) {
			float k = m.grown(now);
			m.radius = k < .02f ? 0 : m.size * wide * k;
			m.lining = m.radius * lining;
			m.open = deep(m);
			m.phase = SuitWear.seed(m.code) * .37f;
		}
	}

	/** The same as {@link #safe} for the middle of a quad, worked out once per picture however often the model is drawn. */
	float middle(int q, float time) {
		int n = q / Mesh.STRIDE;
		if (known[n] != picture) {
			known[n] = picture;
			float[] d = mesh.data;
			middles[n] = safe(q, (d[q] + d[q + 16]) / 2, (d[q + 1] + d[q + 17]) / 2, (d[q + 2] + d[q + 18]) / 2, time, 99, ((int) d[q + Mesh.FLAGS] & Mesh.BASE) != 0 && deep(q), null);
		}
		return middles[n];
	}

	/**
	 * Liquid metal: how far a place is from the rim of the nearest wound, negative inside. Rims are wavy and never quite still.
	 *
	 * @param most  farther away than this is all the same
	 * @param deep  only wounds that go through the lining
	 * @param slope if given: which way, and how fast, that grows
	 */
	float safe(int q, float x, float y, float z, float time, float most, boolean deep, @Nullable float[] slope) {
		Mark[] holes = near[q / Mesh.STRIDE];
		if (holes == null) return most;
		float least = most;
		for (Mark m : holes) {
			if (deep && !m.open) continue;
			float r = deep ? m.lining : m.radius;
			if (r <= 0) continue;
			float dx = x - m.x, dy = y - m.y, dz = z - m.z, far = MathHelper.sqrt(dx * dx + dy * dy + dz * dz);
			if (far - r * 1.35f >= least) continue;                              // no wave is high enough
			float s = m.phase, a = x * 1.5f + y * .9f + s, b = y * 1.9f - z * 1.6f + s * 1.7f, c = (x + z) * 2.6f - y * 2.1f + time * 1.5f + s;
			float here = far - r * (1 + .17f * MathHelper.sin(a) + .13f * MathHelper.sin(b) + .05f * MathHelper.sin(c));
			if (here >= least) continue;
			least = here;
			if (slope == null) continue;
			float l = 1 / Math.max(.05f, far), ca = .17f * r * MathHelper.cos(a), cb = .13f * r * MathHelper.cos(b), cc = .05f * r * MathHelper.cos(c);
			slope[0] = dx * l - ca * 1.5f - cc * 2.6f;
			slope[1] = dy * l - ca * .9f - cb * 1.9f + cc * 2.1f;
			slope[2] = dz * l + cb * 1.6f - cc * 2.6f;
		}
		return least;
	}

	/** How much light falls from the rims of the holes on the under-layer here. */
	float lit(float[] d, int q, Mesh.Bone bone) {
		if (near == null) return 0;
		long now = clock();
		float x = (d[q] + d[q + 16]) / 2, y = (d[q + 1] + d[q + 17]) / 2, z = (d[q + 2] + d[q + 18]) / 2, sum = 0;
		for (Mark m : marks) {
			if (m.bone != bone) continue;
			float far = MathHelper.sqrt((m.x - x) * (m.x - x) + (m.y - y) * (m.y - y) + (m.z - z) * (m.z - z)) / (m.size * 1.5f);
			if (far < 1) sum += (1 - far) * m.grown(now) * (.6f + .4f * MathHelper.sin(now * .004f + SuitWear.seed(m.code)));
		}
		return Math.min(1, sum);
	}

	/**
	 * What is left of a quad around a hole: little blocks, loose and bright at the rim.
	 *
	 * @param kind as in {@link MeshRenderer}: 0 lit, 1 its own light, 6 added light
	 */
	void cells(VertexConsumer out, int q, Matrix4f m, Matrix3f n, int kind, boolean metal, boolean base, int tint, float k, int light, int overlay) {
		float[] d = mesh.data;
		boolean own = ((int) d[q + Mesh.FLAGS] & Mesh.EMISSIVE) != 0;
		if (kind == 1 && (base || !own) || kind == 0 && own) return;
		Mark[] holes = near[q / Mesh.STRIDE];
		long now = clock();
		float time = now % 1_000_000 * .001f, nx = d[q + 5], ny = d[q + 6], nz = d[q + 7];
		float[] grown = new float[holes.length];
		for (int i = 0; i < holes.length; i++) grown[i] = holes[i].grown(now) * (base ? .62f : 1);
		int across = Nanites.parts(d, q, 0, 8, base), along = Nanites.parts(d, q, 0, 24, base);
		for (int i = 0; i < across; i++) for (int j = 0; j < along; j++) {
			float s0 = i / (float) across, s1 = (i + 1f) / across, t0 = j / (float) along, t1 = (j + 1f) / along, cs = (s0 + s1) / 2, ct = (t0 + t1) / 2;
			float x = at(d, q, cs, ct), y = at(d, q + 1, cs, ct), z = at(d, q + 2, cs, ct), h = Nanites.hash(q, i, j), other = Nanites.hash(q + 7, j, i), safe = 9;
			for (int c = 0; c < holes.length; c++) {
				Mark a = holes[c];
				float r = a.size * grown[c] * (.72f + .56f * h);
				if (r < .05f) continue;
				safe = Math.min(safe, MathHelper.sqrt((a.x - x) * (a.x - x) + (a.y - y) * (a.y - y) + (a.z - z) * (a.z - z)) - r);
			}
			if (safe <= 0) continue;
			float rim = safe > 1.1f ? 0 : 1 - safe / 1.1f, up = 0, drop = 0, size = 1;
			if (rim > 0 && !base) {
				up = rim * (.16f + .20f * MathHelper.sin(time * (2 + 3 * other) + h * 6.28f) * other);
				size = 1 - .30f * rim;
				if (other < .22f && rim > .25f) {                            // this one lets go again and again
					float t = MathHelper.fractionalPart(time * .42f + h * 7);
					if (t > .45f) {
						float f = (t - .45f) / .55f;
						up += f * 1.6f;
						drop = f * f * 4.5f;
						size *= 1 - f;
					}
				}
			}
			float shine = rim * rim * (.35f + .65f * Math.max(0, MathHelper.sin(time * 3.1f + other * 6.28f)));
			if (kind == 6 && (shine < .05f || base)) continue;
			boolean raw = !base && rim > .35f && h < .55f;
			if (kind == 1 && raw) continue;
			int color = kind == 1 ? 0xFF000000 | MeshRenderer.scale(tint, k * (1 - rim * .6f)) : raw ? RAW : tint;
			if (metal) color = color & 0xFFFFFF | (int) (255 * (base ? .25f : raw ? .8f : d[q + Mesh.GLOSS])) << 24;
			Nanites.block(out, mesh, q, m, n, s0, s1, t0, t1, size, up + (kind == 6 ? .03f : 0), drop, rim > .05f && !base ? .75f : 0, kind == 6, kind == 6 ? 0xFF000000 | MeshRenderer.scale(COLD, shine * .9f) : color, raw, light, overlay, nx, ny, nz);
		}
	}

	// ------------------------------------------------------------------ what comes off it

	/** Once per tick for armour that somebody wears. */
	public void shed(World w, Random r, boolean loud) {
		long now = clock();
		int shown = 0;
		for (Mark m : marks) {
			if (m.seen == 0 || now - m.seen > 400) continue;
			shown++;
			boolean fresh = m.born != 0 && m.gone == 0 && now - m.born < 50 && now >= m.born;
			if (!fresh) continue;
			if (nano()) {
				for (int i = 0; i < (liquid() ? 4 + 2 * SuitWear.size(m.code) : 9 + 5 * SuitWear.size(m.code)); i++) flake(w, r, m, .16);
				if (!liquid() && r.nextInt(3) == 0) w.addParticle(ModParticles.ARC, m.wx, m.wy, m.wz, 0, 0, 0);
				if (loud) w.playSound(m.wx, m.wy, m.wz, liquid() ? ModSounds.LIQUID_HIT : ModSounds.NANO_SHED, SoundCategory.PLAYERS, .8f, .9f + r.nextFloat() * .25f, false);
			} else {
				boolean soot = SuitWear.kind(m.code) == SuitWear.Kind.SCORCH;
				for (int i = 0; i < (soot ? 3 : 7); i++) w.addParticle(ModParticles.SPARK, m.wx, m.wy, m.wz, r.nextGaussian() * .09, .06 + r.nextFloat() * .12, r.nextGaussian() * .09);
				if (soot) for (int i = 0; i < 4; i++) w.addParticle(ParticleTypes.SMOKE, m.wx, m.wy, m.wz, r.nextGaussian() * .02, .03, r.nextGaussian() * .02);
				else for (int i = 0; i < 3; i++) flake(w, r, m, .12);
				if (loud) w.playSound(m.wx, m.wy, m.wz, ModSounds.SUIT_SCRATCH, SoundCategory.PLAYERS, .7f, .9f + r.nextFloat() * .25f, false);
			}
		}
		if (shown == 0) return;
		Mark m = marks.get(r.nextInt(marks.size()));
		if (m.seen == 0 || now - m.seen > 400) return;
		if (nano()) {
			if (r.nextFloat() < (liquid() ? .012f : .04f) + (liquid() ? .008f : .05f) * shown * m.grown(now)) flake(w, r, m, .03);
		} else if (level > .55f && r.nextInt(level > .97f ? 14 : 50) == 0) {
			w.addParticle(level > .8f && r.nextBoolean() ? ModParticles.ARC : ModParticles.SPARK, m.wx, m.wy, m.wz, r.nextGaussian() * .04, .05, r.nextGaussian() * .04);
			if (level > .8f) w.addParticle(ParticleTypes.SMOKE, m.wx, m.wy, m.wz, 0, .02, 0);
		}
	}

	private void flake(World w, Random r, Mark m, double fast) {
		double a = m.size / 16 * .8;
		Flake.add(w, m.wx + (r.nextFloat() - .5) * a * 2, m.wy + (r.nextFloat() - .5) * a * 2, m.wz + (r.nextFloat() - .5) * a * 2, r.nextGaussian() * fast, r.nextFloat() * fast, r.nextGaussian() * fast, color(r), liquid() ? Flake.DROP : nano() ? Flake.NANITE : Flake.CHIP);
	}

	/** One of the colours of its paint. */
	private int color(Random r) {
		return switch (type) {
			case MK_1 -> 0x6A6660;
			case MK_2 -> 0xB9C0C8;
			case MK_100 -> r.nextInt(4) == 0 ? 0xFFFFFF : 0xC9CFE2;
			case MK_5 -> r.nextInt(3) == 0 ? 0xB01C22 : 0xC4CAD0;
			case MK_42 -> r.nextInt(3) == 0 ? 0xA8141C : 0xD8A23E;
			default -> r.nextInt(3) == 0 ? 0xD8A23E : 0xA8141C;
		};
	}
}
