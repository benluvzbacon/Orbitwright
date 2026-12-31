package dev.orbitwright.harness;

import dev.orbitwright.cinema.Deployment;
import dev.orbitwright.client.cinema.Cinema;
import dev.orbitwright.client.cinema.Director;
import dev.orbitwright.client.mesh.Mesh;
import dev.orbitwright.client.mesh.MeshRenderer;
import dev.orbitwright.client.mesh.Meshes;
import dev.orbitwright.client.suit.SuitAnim;
import dev.orbitwright.client.suit.SuitRig;
import dev.orbitwright.registry.ModAttachments;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Runs suit-ups in steps of half a tick and measures how deep any plate cuts into a limb: into skin that can be seen, or, once
 * the limb is armoured, how deep plates of another component cut into it.
 */
final class ClipTest extends Script {
	/** how far a plate may dip in before it can be seen; pixels of the player model */
	private static final float DEEP = .75f;
	/** ticks for which something may be deeper than that in passing: too short to be seen */
	private static final float BRIEF = 2.5f;
	private static final int N = 5;
	private final Deployment.Kind kind;
	private final SuitType[] suits;

	ClipTest(Deployment.Kind kind, SuitType... suits) {
		this.kind = kind;
		this.suits = suits;
	}

	/** Keeps the corners of solid plates, drops everything that only glows. */
	private static final class Sink implements VertexConsumerProvider, VertexConsumer {
		float[] at = new float[1 << 16];
		/** place in the texture, one per corner: tells which plate it is */
		int[] uv = new int[1 << 15];
		int n;
		boolean on;

		@Override
		public VertexConsumer getBuffer(net.minecraft.client.render.RenderLayer layer) {
			String s = layer.toString();
			on = !s.contains("eyes") && !s.contains("beacon") && !s.contains("translucent");
			return this;
		}

		@Override
		public VertexConsumer vertex(float x, float y, float z) {
			if (!on) return this;
			if (n + 3 > at.length) {
				at = java.util.Arrays.copyOf(at, at.length * 2);
				uv = java.util.Arrays.copyOf(uv, uv.length * 2);
			}
			at[n++] = x * 16;
			at[n++] = y * 16;
			at[n++] = z * 16;
			return this;
		}

		@Override
		public VertexConsumer color(int r, int g, int b, int a) { return this; }

		@Override
		public VertexConsumer texture(float u, float v) {
			if (on) uv[n / 3 - 1] = Math.round(u * 8192) << 16 | Math.round(v * 8192);
			return this;
		}

		@Override
		public VertexConsumer overlay(int u, int v) { return this; }

		@Override
		public VertexConsumer light(int u, int v) { return this; }

		@Override
		public VertexConsumer normal(float x, float y, float z) { return this; }
	}

	/** A box of the player model in rest pose: middle, half size. */
	private record Box(Matrix4f in, float x, float y, float z, float hx, float hy, float hz) {
		float depth(float px, float py, float pz) {
			float a = in.m00() * px + in.m10() * py + in.m20() * pz + in.m30(), b = in.m01() * px + in.m11() * py + in.m21() * pz + in.m31(), c = in.m02() * px + in.m12() * py + in.m22() * pz + in.m32();
			return Math.min(hx - Math.abs(a - x), Math.min(hy - Math.abs(b - y), hz - Math.abs(c - z)));
		}
	}

	private static Box[] boxes(SuitRig rig, SuitSlot s, SuitType suit, boolean covered, boolean slim) {
		Matrix4f in = rig.limb(s, new Matrix4f()).invert();
		return switch (s) {
			case HELMET -> new Box[]{new Box(in, 0, -4, 0, 4, 4, 4)};
			case CHEST -> new Box[]{new Box(in, 0, 6, 0, 4, 6, 2)};
			case LEFT_LEG, RIGHT_LEG -> new Box[]{new Box(in, s == SuitSlot.LEFT_LEG ? 1.9f : -1.9f, 18, 0, 2, 6, 2)};
			default -> {
				int side = s == SuitSlot.LEFT_ARM ? 1 : -1;
				float x = side * (slim ? 5.5f : 6), hx = slim ? 1.5f : 2;
				if (!covered) yield new Box[]{new Box(in, x, 6, 0, hx, 6, 2)};
				Mesh.Bone b = Meshes.get(suit).bone(side > 0 ? "left_forearm" : "right_forearm");      // armour may bend at the elbow
				Matrix4f low = rig.limb(s, new Matrix4f()).translate(b.px, b.py, b.pz).rotateX(-rig.elbow[side > 0 ? 1 : 0]).translate(-b.px, -b.py, -b.pz).invert();
				yield new Box[]{new Box(in, x, b.py / 2, 0, hx, b.py / 2, 2), new Box(low, x, (b.py + 12) / 2, 0, hx, (12 - b.py) / 2, 2)};
			}
		};
	}

	/** Where two parts of the body meet their armour always overlaps: shoulders, neck, waist. {@code x y} in the rest pose of {@code on}. */
	private static boolean joint(SuitSlot from, SuitSlot on, float x, float y) {
		if (on.isArm()) return (from == SuitSlot.CHEST || from == SuitSlot.HELMET) && y < 5.5f || from == SuitSlot.CHEST && Math.abs(x) < 5.3f;           // an arm that hangs down lies against the chest plate
		if (on.isLeg()) return from == SuitSlot.CHEST && y < 14.5f || from.isLeg() && from != on && Math.abs(x) < 1.2f;
		if (on == SuitSlot.HELMET) return from != SuitSlot.HELMET && y > -2.5f;
		return from.isArm() && y < 5 && Math.abs(x) > 1.4f || from == SuitSlot.HELMET && y < 2 || from.isLeg() && y > 9.5f;
	}

	/** Something that is completely inside, like the ball of an elbow, cannot be seen. */
	private static boolean crosses(float[] p, int q, Box[] boxes) {
		for (int v = q; v < q + 12; v += 3) {
			boolean out = true;
			for (Box b : boxes) out &= b.depth(p[v], p[v + 1], p[v + 2]) < .02f;
			if (out) return true;
		}
		return false;
	}

	/** End caps: they reach from the edge of a shell to the skin and into the limb, where nobody sees them. */
	private static final java.util.Set<Long> CAPS = new java.util.HashSet<>();

	private static long id(Sink sink, int q) {
		return (long) sink.uv[q / 3] << 32 ^ sink.uv[q / 3 + 2] & 0xFFFFFFFFL;
	}

	private static float middle(float[] p, int q) {
		return (p[q] + p[q + 3] + p[q + 6] + p[q + 9]) / 4;
	}

	private static float worst(Sink sink, Box[] boxes, SuitSlot from, SuitSlot on) {
		float most = 0;
		float[] p = sink.at;
		for (int q = 0; q + 12 <= sink.n; q += 12) if (crosses(p, q, boxes) && (from != on || !CAPS.contains(id(sink, q)))) for (int i = 0; i < N; i++) for (int j = 0; j < N; j++) {
			float u = (i + .5f) / N, v = (j + .5f) / N, a = (1 - u) * (1 - v), b = u * (1 - v), c = u * v, d = (1 - u) * v;
			float x = a * p[q] + b * p[q + 3] + c * p[q + 6] + d * p[q + 9], y = a * p[q + 1] + b * p[q + 4] + c * p[q + 7] + d * p[q + 10], z = a * p[q + 2] + b * p[q + 5] + c * p[q + 8] + d * p[q + 11];
			for (Box box : boxes) {
				float deep = box.depth(x, y, z);
				if (deep <= most) continue;
				Matrix4f in = box.in;
				if (!joint(from, on, in.m00() * x + in.m10() * y + in.m20() * z + in.m30(), in.m01() * x + in.m11() * y + in.m21() * z + in.m31())) {
					most = deep;
					where = String.format("(%.1f,%.1f,%.1f)", in.m00() * x + in.m10() * y + in.m20() * z + in.m30(), in.m01() * x + in.m11() * y + in.m21() * z + in.m31(), in.m02() * x + in.m12() * y + in.m22() * z + in.m32()) + piece(sink, q);
				}
			}
		}
		return most;
	}

	private static Mesh mesh;

	/** Name of a plate: bone, number of the group in it. */
	private static String piece(Sink sink, int q) {
		long id = id(sink, q);
		for (Mesh.Bone b : mesh.bones) for (int g = 0; g < b.groups.length; g++) for (int k = b.groups[g].first() * Mesh.STRIDE, e = k + b.groups[g].count() * Mesh.STRIDE; k < e; k += Mesh.STRIDE) {
			long a = Math.round(mesh.data[k + 3] * 8192) << 16 | Math.round(mesh.data[k + 4] * 8192), c = Math.round(mesh.data[k + 19] * 8192) << 16 | Math.round(mesh.data[k + 20] * 8192);
			if (((long) (int) a << 32 ^ c & 0xFFFFFFFFL) == id) return "[" + b.name + " " + g + "]";
		}
		return "[?]";
	}

	/** place of the deepest point, for the log */
	private static String where = "";

	private static final class Run {
		float most, at, from = -1, to, long_;
		final StringBuilder course = new StringBuilder();
	}

	@Override
	void play() throws Exception {
		create("clip", true, GameMode.CREATIVE);
		cmd("tp @s 0.5 -60 0.5 0 0");
		view(Perspective.THIRD_PERSON_FRONT);
		ticks(5);
		StringBuilder log = new StringBuilder(), series = new StringBuilder();
		for (SuitType suit : suits) for (int mode = 0; mode < 3; mode++) {
			boolean slim = mode == 1, inside = mode == 2;
			if (inside && kind.isShell()) continue;
			run(() -> TestSkin.use(mc, slim));
			ticks(3);
			Map<String, Run> runs = call(() -> sweep(suit, slim, inside));
			String name = kind.asString() + " " + suit.key + (slim ? ", slim arms" : ", wide arms") + (inside ? ", own eyes" : "");
			StringBuilder bad = new StringBuilder();
			float most = 0;
			for (var e : runs.entrySet()) {
				Run r = e.getValue();
				String line = String.format("%s %.2f px at %.1f (%.1f-%.1f), %.1f ticks too deep; ", e.getKey(), r.most, r.at, r.from, r.to, r.long_);
				log.append(name).append(": ").append(line).append('\n');
				series.append(name).append(": ").append(e.getKey()).append(r.course).append('\n');
				if (r.most <= DEEP || r.long_ <= BRIEF) continue;
				most = Math.max(most, r.most);
				bad.append(line);
			}
			check(name + ": no plate cuts through a limb", most <= DEEP, bad);
		}
		Files.writeString(out.resolve(scenario + "_depth.txt"), log.toString());
		Files.writeString(out.resolve(scenario + "_series.txt"), series.toString());
		run(() -> TestSkin.active = null);
	}

	private Map<String, Run> sweep(SuitType suit, boolean slim, boolean inside) {
		Map<String, Run> runs = new TreeMap<>();
		var p = me();
		Deployment d = new Deployment(kind, suit, p.getWorld().getTime(), 63, new BlockPos(0, -60, 0), new Vec3d(.5, -60, .5), 0, List.of());
		p.setAttached(ModAttachments.DEPLOYMENT, d);
		SuitAnim anim = SuitAnim.of(p);
		Cinema c = anim.cinema = Cinema.of(p);
		PlayerEntityRenderer r = (PlayerEntityRenderer) mc.getEntityRenderDispatcher().getRenderer(p);
		Sink sink = new Sink();
		try {
			Field time = Cinema.class.getDeclaredField("time");
			time.setAccessible(true);
			CAPS.clear();
			mesh = Meshes.get(suit);
			SuitRig rest = SuitRig.stand(suit);
			for (SuitSlot s : SuitSlot.VALUES) {
				for (SuitSlot k : SuitSlot.VALUES) rest.type[k.ordinal()] = k == s ? suit : null;
				sink.n = 0;
				rest.draw(new MatrixStack(), sink, 0xF000F0, OverlayTexture.DEFAULT_UV, MeshRenderer.View.WORLD);
				Box[] own = boxes(rest, s, suit, false, false);
				for (int q = 0; q + 12 <= sink.n; q += 12) for (Box b : own) if (b.depth(middle(sink.at, q), middle(sink.at, q + 1), middle(sink.at, q + 2)) > .3f) CAPS.add(id(sink, q));
			}
			// a suit one steps into lands some steps away; the wearer is there when it is open
			int open = dev.orbitwright.cinema.Sequence.OPENED;
			float from = kind == Deployment.Kind.CANOPY ? open : kind == Deployment.Kind.STEP_IN ? dev.orbitwright.cinema.Sequence.inTick(open) : kind == Deployment.Kind.GANTRY ? c.seq.ready - 6 : 1, until = kind == Deployment.Kind.STEP_OUT ? dev.orbitwright.cinema.Sequence.outTick(open) : c.seq.end - .5f;
			for (float t = from; t < until; t += .5f) {
				time.setInt(c, (int) t);
				p.bodyYaw = p.prevBodyYaw = 0;
				Director.headless = inside;
				r.render(p, 0, t - (int) t, new MatrixStack(), sink, 0xF000F0);
				SuitRig rig = c.rig;
				SuitType[] all = rig.type.clone();
				Box[][] boxes = new Box[6][];
				boolean[] covered = new boolean[6];
				for (SuitSlot s : SuitSlot.VALUES) {
					covered[s.ordinal()] = anim.covers(s);
					boxes[s.ordinal()] = boxes(rig, s, suit, covered[s.ordinal()], slim);
				}
				for (SuitSlot part : SuitSlot.VALUES) {
					int i = part.ordinal();
					if (all[i] == null || inside && part == SuitSlot.HELMET) continue;
					for (int k = 0; k < 6; k++) rig.type[k] = k == i ? all[k] : null;
					sink.n = 0;
					rig.draw(new MatrixStack(), sink, 0xF000F0, OverlayTexture.DEFAULT_UV, MeshRenderer.View.WORLD);
					for (SuitSlot on : SuitSlot.VALUES) {
						boolean hidden = covered[on.ordinal()];
						if (hidden && (part == on || !on.isArm()) || inside && on == SuitSlot.HELMET) continue;
						float deep = worst(sink, boxes[on.ordinal()], part, on);
						if (deep < .3f) continue;
						Run run = runs.computeIfAbsent(part.name() + (hidden ? " > armoured " : " > skin of ") + on.name(), x -> new Run());
						if (run.from < 0) run.from = t;
						// the inner plates of an arm are .9 thick and lie against the ribs, that much is always in them
						if (deep > (part.isArm() && on == SuitSlot.CHEST ? 1 : DEEP)) run.long_ += .5f;
						run.to = t;
						run.course.append(String.format(" %.1f:%.2f%s", t, deep, where));
						if (deep > run.most) {
							run.most = deep;
							run.at = t;
						}
					}
				}
				System.arraycopy(all, 0, rig.type, 0, 6);
			}
		} catch (ReflectiveOperationException e) {
			throw new RuntimeException(e);
		} finally {
			Director.headless = false;
			p.removeAttached(ModAttachments.DEPLOYMENT);
			anim.cinema = null;
		}
		return runs;
	}
}
