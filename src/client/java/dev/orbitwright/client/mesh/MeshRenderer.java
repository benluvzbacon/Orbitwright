package dev.orbitwright.client.mesh;

import dev.orbitwright.Orbitwright;
import dev.orbitwright.client.gfx.Pipeline;
import dev.orbitwright.config.OwConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Draws meshes. Each kind of surface is a separate pass over all bones so the shared vertex buffers are never interleaved:
 * lit plates, glowing parts, a reflective clear coat, and glass.
 */
public final class MeshRenderer {
	public static final int FULL_BRIGHT = 0xF000F0;
	private static final Identifier SHEEN = Orbitwright.id("textures/misc/sheen.png");
	private static final Identifier HOLOGRAM = Orbitwright.id("textures/misc/hologram.png");
	/** Part of a mechanical suit-up in which only the fitted under-layer closes around the limb. */
	public static final float BASE_PHASE = .26f;
	/** Nanotech: the under-layer runs ahead of the plates by this much; the front has to travel this much further than the farthest cell. */
	private static final float NANO_LEAD = 4, NANO_TAIL = NANO_LEAD + Nanites.PLATE + 2;
	private static final int BASE_EDGE = 0x8FE8FF, NET = 0x9FE4FF;
	private static final int MAX_BONES = 32;
	static final Matrix4f[] POS = new Matrix4f[MAX_BONES];
	static final Matrix3f[] NOR = new Matrix3f[MAX_BONES];
	private static final Matrix4f[] FROM = new Matrix4f[MAX_BONES];
	private static final Matrix3f[] FROM_NOR = new Matrix3f[MAX_BONES];
	/** the same for back halves that have a way of their own */
	private static final Matrix4f[] REAR = new Matrix4f[MAX_BONES];
	private static final Matrix3f[] REAR_NOR = new Matrix3f[MAX_BONES];
	/** From this point of the change-over the under-layer is closed around the limb. */
	public static final float SETTLED_BASE = .3f;

	static {
		for (int i = 0; i < MAX_BONES; i++) {
			POS[i] = new Matrix4f();
			NOR[i] = new Matrix3f();
			FROM[i] = new Matrix4f();
			FROM_NOR[i] = new Matrix3f();
			REAR[i] = new Matrix4f();
			REAR_NOR[i] = new Matrix3f();
		}
	}

	/** WORLD: camera-relative, world-aligned matrices. GUI: orthographic, y pointing down. */
	public enum View { WORLD, GUI }

	private static final Matrix4f ROOT = new Matrix4f(), UNROOT = new Matrix4f();

	/** A movement in the space of the whole model, applied to a bone that is already in its place. */
	private static void moved(Matrix4f move, Matrix4f m, Matrix3f n) {
		SHIFT.set(ROOT).mul(move).mul(UNROOT);
		AT.set(SHIFT).mul(m);
		AT_NOR.set(SHIFT).mul(n);
	}

	private static void prepare(Mesh mesh, MeshPose pose, MatrixStack.Entry root) {
		if (pose.plates != null) ROOT.set(root.getPositionMatrix()).scale(1 / 16f).invert(UNROOT);
		for (Mesh.Bone b : mesh.bones) {
			int i = b.index;
			Matrix4f m = POS[i];
			Matrix3f n = NOR[i];
			float x = b.px + pose.ox[i], y = b.py + pose.oy[i], z = b.pz + pose.oz[i];
			if (b.parent >= 0) {
				Mesh.Bone p = mesh.bones[b.parent];
				m.set(POS[b.parent]);
				n.set(NOR[b.parent]);
				x -= p.px;
				y -= p.py;
				z -= p.pz;
				m.translate(x, y, z);
			} else {
				m.set(root.getPositionMatrix()).scale(1 / 16f).translate(x, y, z);
				n.set(root.getNormalMatrix());
			}
			if (pose.rx[i] != 0 || pose.ry[i] != 0 || pose.rz[i] != 0) {
				m.rotateZYX(pose.rz[i], pose.ry[i], pose.rx[i]);
				n.rotateZYX(pose.rz[i], pose.ry[i], pose.rx[i]);
			}
			if (pose.sx[i] != 1 || pose.sy[i] != 1 || pose.sz[i] != 1) m.scale(pose.sx[i], pose.sy[i], pose.sz[i]);
			if (pose.carry[i] != null) carried(b, pose, root, pose.carry, FROM, FROM_NOR);
			if (pose.back[i] != null) carried(b, pose, root, pose.back, REAR, REAR_NOR);
		}
	}

	private static void carried(Mesh.Bone b, MeshPose pose, MatrixStack.Entry root, Matrix4f[] carry, Matrix4f[] from, Matrix3f[] normals) {
		int i = b.index;
		Matrix4f m = from[i];
		Matrix3f n = normals[i];
		if (b.parent >= 0 && carry[b.parent] != null && !pose.apart[i]) {
			Mesh.Bone p = pose.mesh.bones[b.parent];
			m.set(from[b.parent]).translate(b.px + pose.ox[i] - p.px, b.py + pose.oy[i] - p.py, b.pz + pose.oz[i] - p.pz);
			n.set(normals[b.parent]);
			m.rotateZYX(pose.rz[i], pose.ry[i], pose.rx[i]);
			n.rotateZYX(pose.rz[i], pose.ry[i], pose.rx[i]);
		} else {
			m.set(root.getPositionMatrix()).scale(1 / 16f).mul(carry[i]).translate(b.px, b.py, b.pz);
			n.set(root.getNormalMatrix()).mul(new Matrix3f(carry[i]));
		}
		if (pose.clamp[i]) root.getPositionMatrix().transformDirection(SPLIT[i].set(0, pose.splitY[i] / 16, pose.splitZ[i] / 16));
	}

	/** Matrix of a bone after the last draw or prepare call, for attaching effects. Model units. */
	public static Matrix4f boneMatrix(Mesh mesh, MeshPose pose, MatrixStack.Entry root, String bone) {
		prepare(mesh, pose, root);
		return new Matrix4f(POS[mesh.bone(bone).index]);
	}

	public static void draw(Mesh mesh, MeshPose pose, MatrixStack matrices, VertexConsumerProvider buffers, int light, int overlay, View view) {
		draw(mesh, pose, matrices, buffers, light, overlay, view, 1f);
	}

	/** @param glow brightness of emissive parts, 0 when the reactor is dead */
	public static void draw(Mesh mesh, MeshPose pose, MatrixStack matrices, VertexConsumerProvider buffers, int light, int overlay, View view, float glow) {
		solid(mesh, pose, matrices, buffers, light, overlay, view, glow);
		glass(mesh, pose, matrices, buffers, light, overlay, view);
	}

	/** Everything but the panes. */
	public static void solid(Mesh mesh, MeshPose pose, MatrixStack matrices, VertexConsumerProvider buffers, int light, int overlay, View view, float glow) {
		prepare(mesh, pose, matrices.peek());
		boolean metal = view == View.WORLD && Pipeline.metal();
		pass(mesh, pose, buffers.getBuffer(metal ? Metal.of(mesh.texture) : RenderLayer.getEntitySolid(mesh.texture)), metal ? 4 : 0, light, overlay, view, glow);
		if (mesh.liquid && !Pipeline.casting()) Liquid.of(mesh).strands(buffers.getBuffer(metal ? Metal.of(mesh.texture) : RenderLayer.getEntitySolid(mesh.texture)), pose, metal, light, overlay);
		if (glow > .02f || pose.wave >= 0) pass(mesh, pose, buffers.getBuffer(RenderLayer.getBeaconBeam(mesh.texture, false)), 1, FULL_BRIGHT, overlay, view, glow);
		if (OwConfig.get().hud.metallicSheen && !metal && near(view)) pass(mesh, pose, buffers.getBuffer(RenderLayer.getEyes(SHEEN)), 3, light, overlay, view, shade(light, view));
		if (!Pipeline.casting() && busy(mesh, pose)) pass(mesh, pose, buffers.getBuffer(RenderLayer.getEyes(mesh.texture)), 5, FULL_BRIGHT, OverlayTexture.DEFAULT_UV, view, 1);
		if (!Pipeline.casting() && forming(mesh, pose)) pass(mesh, pose, buffers.getBuffer(RenderLayer.getEyes(Nanites.NET)), 6, FULL_BRIGHT, OverlayTexture.DEFAULT_UV, view, 1);
	}

	/** Are nanites at work here, or has their armour closed this very moment? */
	private static boolean forming(Mesh mesh, MeshPose pose) {
		if (mesh.liquid) return false;
		for (int i = 0; i < mesh.bones.length; i++) if (pose.visible[i] && pose.nano[i] && pose.reveal[i] > 0 && (pose.wear[i] != null || pose.reveal[i] < 1 && pose.still < .99f || pose.pulse >= 0)) return true;
		return false;
	}

	/** Panes only: they go last, so that whatever is behind them can be seen. */
	public static void glass(Mesh mesh, MeshPose pose, MatrixStack matrices, VertexConsumerProvider buffers, int light, int overlay, View view) {
		if (Pipeline.casting()) return;
		prepare(mesh, pose, matrices.peek());
		boolean glass = false;
		for (int i = Mesh.FLAGS; i < mesh.data.length && !glass; i += Mesh.STRIDE) glass = ((int) mesh.data[i] & Mesh.GLASS) != 0;
		if (glass) pass(mesh, pose, buffers.getBuffer(RenderLayer.getEntityTranslucent(mesh.texture)), 2, light, overlay, view, 1);
	}

	/** See-through projection with scan lines. */
	public static void hologram(Mesh mesh, MeshPose pose, MatrixStack matrices, VertexConsumerProvider buffers, int rgb, float strength, View view) {
		prepare(mesh, pose, matrices.peek());
		int c = scale(rgb, strength);
		VertexConsumer out = buffers.getBuffer(RenderLayer.getEyes(HOLOGRAM));
		float scroll = (System.nanoTime() / 1_000_000 % 4000) / 4000f * 2;
		for (Mesh.Bone b : mesh.bones) {
			int i = b.index;
			if (!pose.visible[i] || pose.reveal[i] <= 0) continue;
			Matrix4f m = POS[i];
			Matrix3f n = NOR[i];
			for (int group = 0; group < b.groups.length; group++) {
				Mesh.Group g = b.groups[group];
				if (g.base() || pose.reveal[i] < 1 && g.order() > pose.reveal[i]) continue;
				m = POS[i];
				n = NOR[i];
				int tone = c;
				if (pose.plates != null) {
					float bright = pose.plates.ghost(b, group);
					if (bright <= .02f) continue;
					tone = scale(rgb, strength * bright);
					Matrix4f move = pose.plates.drift(b, group);
					if (move != Plates.SEATED) {
						moved(move, m, n);
						m = AT;
						n = AT_NOR;
					}
				}
				for (int q = g.first() * Mesh.STRIDE, e = q + g.count() * Mesh.STRIDE; q < e; q += Mesh.STRIDE) {
					float[] d = mesh.data;
					float nx = d[q + 5], ny = d[q + 6], nz = d[q + 7], wx = n.m00 * nx + n.m10 * ny + n.m20 * nz, wy = n.m01 * nx + n.m11 * ny + n.m21 * nz, wz = n.m02 * nx + n.m12 * ny + n.m22 * nz;
					boolean lit = ((int) d[q + Mesh.FLAGS] & Mesh.EMISSIVE) != 0;
					for (int v = 0; v < 32; v += 8) {
						float x = d[q + v], y = d[q + v + 1], z = d[q + v + 2];
						float X = m.m00() * x + m.m10() * y + m.m20() * z + m.m30(), Y = m.m01() * x + m.m11() * y + m.m21() * z + m.m31(), Z = m.m02() * x + m.m12() * y + m.m22() * z + m.m32();
						float face = view == View.GUI ? Math.abs(wz) : Math.abs((wx * X + wy * Y + wz * Z) * MathHelper.inverseSqrt(X * X + Y * Y + Z * Z));
						float rim = .16f + .84f * (1 - face) * (1 - face);
						out.vertex(X, Y, Z, scale(tone, lit ? 1f : rim) | 0xFF000000, .5f, Y * (view == View.GUI ? .06f : 1.6f) + scroll, OverlayTexture.DEFAULT_UV, FULL_BRIGHT, 0, 1, 0);
					}
				}
			}
		}
	}

	/** Steel out of the furnace: dark red, orange, nearly white. */
	private static int glow(float heat) {
		float h = MathHelper.clamp(heat, 0, 1);
		return (int) (255 * Math.min(1, h * 1.7f)) << 16 | (int) (255 * MathHelper.clamp(h * 1.25f - .22f, 0, 1)) << 8 | (int) (255 * MathHelper.clamp(h * 1.6f - 1, 0, 1));
	}

	private static boolean near(View view) {
		return view == View.GUI || (POS[0].m30() * POS[0].m30() + POS[0].m31() * POS[0].m31() + POS[0].m32() * POS[0].m32()) < 40 * 40;
	}

	private static float shade(int light, View view) {
		if (view == View.GUI) return 1;
		MinecraftClient mc = MinecraftClient.getInstance();
		float day = mc.world == null ? 1 : MathHelper.clamp(1 - mc.world.getAmbientDarkness() / 14f, 0, 1);
		return Math.max((light >> 4 & 15) / 15f, (light >> 20 & 15) / 15f * day) * .95f + .05f;
	}

	public static int scale(int rgb, float k) {
		int r = MathHelper.clamp((int) ((rgb >> 16 & 255) * k), 0, 255), g = MathHelper.clamp((int) ((rgb >> 8 & 255) * k), 0, 255), b = MathHelper.clamp((int) ((rgb & 255) * k), 0, 255);
		return r << 16 | g << 8 | b;
	}

	/** Reveal value from which nothing of the player shows through these bones any more. */
	public static float closedAt(Mesh mesh, boolean nano, String... bones) {
		return mesh.liquid ? Liquid.closedAt(mesh, bones) : nano ? Math.min(.98f, (mesh.baseReach(bones) + Nanites.RAGGED) / (mesh.nanoMax + NANO_TAIL) + .005f) : BASE_PHASE + .01f;
	}

	/** Reveal value at which the first nanites get to these bones. */
	public static float begin(Mesh mesh, String... bones) {
		return mesh.liquid ? Liquid.begin(mesh, bones) : Math.max(0, mesh.nearest(bones) / (mesh.nanoMax + NANO_TAIL) - .01f);
	}

	/** How far a light that runs over the finished armour has to go. */
	public static float reach(Mesh mesh) {
		return mesh.nanoMax + 6;
	}

	/** Is anything on its way, so that plates may light up? */
	private static boolean busy(Mesh mesh, MeshPose pose) {
		if (pose.wave >= 0 || pose.plates != null) return true;
		for (int i = 0; i < mesh.bones.length; i++) if (pose.visible[i] && !pose.nano[i] && (pose.coil[i] != null || pose.carry[i] != null && pose.settle[i] > 0 && pose.settle[i] < TAIL || pose.reveal[i] > BASE_PHASE && pose.reveal[i] < 1)) return true;
		return false;
	}

	/** The change-over of a component goes on this much longer than 1, until the last plate has stopped glowing. */
	public static final float TAIL = 1.2f;
	private static final Matrix4f AT = new Matrix4f(), PLATE = new Matrix4f(), SHIFT = new Matrix4f();
	private static final Matrix3f AT_NOR = new Matrix3f(), PLATE_NOR = new Matrix3f();
	private static final org.joml.Vector3f[] SPLIT = java.util.stream.Stream.generate(org.joml.Vector3f::new).limit(64).toArray(org.joml.Vector3f[]::new);

	private static float rightX, rightZ;

	/** Reflects the view ray and looks it up in the picture of a studio, which is then added on top. */
	static void mirror(VertexConsumer out, float X, float Y, float Z, float NX, float NY, float NZ, int c, View view) {
		float u, w;
		if (view == View.GUI) {
			float dn = -NZ * 2;
			u = .5f - dn * NX * .49f;
			w = .5f - dn * NY * .49f;
		} else {
			float il = MathHelper.inverseSqrt(X * X + Y * Y + Z * Z), vx = X * il, vy = Y * il, vz = Z * il, dn = 2 * (vx * NX + vy * NY + vz * NZ);
			float rx = vx - dn * NX, ry = vy - dn * NY, rz = vz - dn * NZ;
			u = .5f + (rx * rightX + rz * rightZ) * .49f;
			w = .5f - ry * .49f;
		}
		c = MathHelper.clamp(c, 0, 255);
		out.vertex(X, Y, Z, 0xFF000000 | c << 16 | c << 8 | c, u, w, OverlayTexture.DEFAULT_UV, FULL_BRIGHT, NX, NY, NZ);
	}

	/** A little too far, then back into its seat. */
	private static float snap(float t) {
		float u = t - 1;
		return u * u * (2.9f * u + 1.9f) + 1;
	}

	/** Unfolds a plate over one of its edges: 0 folded away, 1 in place. {@code way} 1: out of the closed armour below it, -1: outwards like a hatch, clear of the limb inside. */
	/** Is this plate in the half of the armour that opens? */
	private static boolean swings(Mesh.Bone b, Mesh.Group g, int face) {
		return (g.cz() - b.az) * face >= .12f * b.core.hz;
	}

	private static void fold(Mesh.Bone b, Mesh.Group g, float k, float far, float size, int way) {
		boolean torso = b.core.side == 0 && b.core.parent < 0 && b.core.py > -.5f && b.core.bottom > 6;
		if (way < 0 && g.lid() != 0) {                            // lies flat on the shoulder, the crown or the sole: tipping it would push half of it into the body
			if (!torso) PLATE.translate(0, (g.cy() < (b.top + b.bottom) / 2 ? -.35f : 1) * far, 0);   // a shoulder has the cheek above it
			return;
		}
		float dx = g.cx() - b.ax, dz = g.cz() - b.az;
		float room = 1;
		if (way < 0 && (torso ? Math.abs(dz) > .3f : dx * b.core.side < 0)) {        // never towards the rest of the body: the arms are beside the chest, the chest beside the arms
			dx = 0;
			if (!torso) room = .15f;
		}
		far *= room;
		float len = MathHelper.sqrt(dx * dx + dz * dz);
		if (len < .3f) {
			dx = 0;
			dz = -1;
			len = 1;
		}
		dx /= len;
		dz /= len;
		boolean low = (g.first() / 3 & 1) == 0;
		float edge = g.cy() + (low ? g.hy() : -g.hy()), turn = (1 - k) * (low ? 2.2f : -2.2f) * way * (way < 0 ? Math.min(1, 2.4f / g.hy()) * room : 1);
		PLATE.translate(dx * far + g.cx(), edge, dz * far + g.cz()).rotate(turn, dz, 0, -dx).scale(size).translate(-g.cx(), -edge, -g.cz());
		PLATE_NOR.rotate(turn, dz, 0, -dx);
	}

	/** Swings a plate out of the way with the half of the armour it belongs to. False: it is in the half that stays. */
	private static boolean door(Mesh.Bone b, Mesh.Group g, float open, int face) {
		Mesh.Bone c = b.core;
		if (!swings(b, g, face)) return false;
		float side = c.side != 0 ? c.side : g.cx() - b.ax < -.05f ? -1 : 1, o = MathHelper.clamp(open * 1.35f - .35f * (1 - g.order()), 0, 1), e = o * o * (3 - 2 * o), turn = side * face * 1.95f * e, x = b.ax + side * c.hx * .97f;
		// somebody is inside: the halves slide off backwards before they swing, so they pass behind the arms and not through them
		float off = face > 0 ? 3.4f * MathHelper.sqrt(e) : 0;
		PLATE.translate(x, 0, b.az + off).rotateY(turn).translate(-x, 0, -b.az);
		PLATE_NOR.rotateY(turn);
		return true;
	}

	/**
	 * kind 0 lit, 1 emissive, 2 glass, 3 reflection, 4 lit with gloss, 5 plates that have just snapped shut, 6 light between nanites.
	 * Every plate can be on a way of its own: in the grip of a machine, unfolding, or part of an open door.
	 */
	private static void pass(Mesh mesh, MeshPose pose, VertexConsumer out, int kind, int light, int overlay, View view, float k) {
		boolean metal = kind == 4, solid = Pipeline.casting();
		if (metal) kind = 0;
		float[] d = mesh.data;
		rightX = 1;
		rightZ = 0;
		if (kind == 3 && view == View.WORLD) {
			float yaw = MinecraftClient.getInstance().gameRenderer.getCamera().getYaw() * MathHelper.RADIANS_PER_DEGREE;
			rightX = -MathHelper.cos(yaw);
			rightZ = -MathHelper.sin(yaw);
		}
		boolean wave = pose.wave >= 0;
		for (Mesh.Bone b : mesh.bones) {
			int i = b.index;
			float reveal = pose.reveal[i];
			if (!pose.visible[i] || reveal <= 0) continue;
			int tint = 0xFF000000 | (kind == 1 && !wave ? scale(pose.tint[i], k) : pose.tint[i]);
			Liquid liquid = mesh.liquid && pose.nano[i] ? Liquid.of(mesh) : null;
			if (liquid != null && (!liquid.start(pose, i, solid) || kind == 2)) liquid = null;
			boolean nano = pose.nano[i] && reveal < 1 && !mesh.liquid, pulse = pose.nano[i] && pose.pulse >= 0 && !nano && !mesh.liquid, mech = !pose.nano[i] && reveal < 1;
			float front = reveal * (mesh.nanoMax + NANO_TAIL), plates = front - Math.min(NANO_LEAD, front * .35f), landing = (reveal - BASE_PHASE) / (1 - BASE_PHASE);
			Coil coil = pose.coil[i];
			boolean moving = coil == null && pose.carry[i] != null && pose.settle[i] < TAIL;
			float settle = pose.settle[i], wide = pose.spreadX[i], deep = pose.spreadZ[i], open = mesh.liquid ? 0 : pose.open[i];
			if (kind == 5 && !wave && !moving && !mech && coil == null || kind == 6 && !nano && !pulse && pose.wear[i] == null) continue;
			Wear torn = solid || nano || mesh.liquid ? null : pose.wear[i];
			for (int group = 0; group < b.groups.length; group++) {
				Mesh.Group g = b.groups[group];
				boolean base = g.base(), fly = mech && !base;
				if (base && kind > 1 && (kind != 6 || pulse && torn == null)) continue;
				Matrix4f m = POS[i];
				Matrix3f n = NOR[i];
				boolean loose = pose.open[i] > .01f;              // its inside can be seen
				float glint = 0, heat = 0;
				if (pose.plates != null && !base && !pose.nano[i]) {  // a machine sets one plate after the other in its place
					Matrix4f move = pose.plates.at(b, group);
					if (move == null) continue;
					if (move != Plates.SEATED) {
						moved(move, m, n);
						m = AT;
						n = AT_NOR;
						loose = true;
					}
					glint = heat = pose.plates.heat(b, group);
				} else if (coil != null) {                             // a cuff winds it round the limb
					if (coil.off) {
						m = FROM[i];
						n = FROM_NOR[i];
					}
					if (!base) {
						float on = coil.on(g.cy() + b.py);
						if (on <= 0) continue;
						if (on < 1) {
							coil.place(b, g, on, PLATE.identity(), PLATE_NOR.identity());
							m = AT.set(m).mul(PLATE);
							n = AT_NOR.set(n).mul(PLATE_NOR);
							loose = true;
						}
						glint = coil.off || on <= .8f ? 0 : on < 1 ? (on - .8f) / .2f : 1 - (on - 1) / .7f;
					}
				} else if (moving) {                                   // from the machine's grip over to the limb, one plate after another
					float order = b.turn(g, pose.way[i]), raw = ((settle - .10f) / .90f * 1.42f - (pose.flip[i] ? 1 - order : order)) / .40f, p = base ? settle > 0 ? 1 : 0 : MathHelper.clamp(raw, 0, 1);
					if (base && p == 0 && (wide != 0 || deep != 0 || open > .3f)) continue;
					if (p < 1) {
						float e = p * p * (3 - 2 * p), dx = Math.signum(g.cx() - b.mx) * wide * (1 - e), dz = Math.signum(g.cz() - b.mz) * deep * (1 - e);
						boolean rear = pose.back[i] != null && swings(b, g, 1);
						AT.set(rear ? REAR[i] : FROM[i]).translate(dx, 0, dz).lerp(m, e);
						AT_NOR.set(rear ? REAR_NOR[i] : FROM_NOR[i]).lerp(n, e);
						if (pose.clamp[i] && pose.back[i] == null && swings(b, g, 1)) AT.m30(AT.m30() + SPLIT[i].x * (1 - e)).m31(AT.m31() + SPLIT[i].y * (1 - e)).m32(AT.m32() + SPLIT[i].z * (1 - e));
						if (p > 0) {
							PLATE.identity();
							PLATE_NOR.identity();
							// turned away in the middle of the flight, straight again and pushed home at the end
							float bend = MathHelper.sin(p * MathHelper.PI), late = MathHelper.clamp((p - .55f) / .45f, 0, 1);
							fold(b, g, 1 - .62f * bend * (p < .55f ? 1 : 1 - .15f * late), 3.4f * bend + 1.1f * late * (1 - late) * 4 * .5f, 1, -1);
							AT.mul(PLATE);
							AT_NOR.mul(PLATE_NOR);
						}
						m = AT;
						n = AT_NOR;
						loose = true;
					}
					glint = raw <= .8f ? 0 : raw < 1 ? (raw - .8f) / .2f : 1 - (raw - 1) / .45f;
				} else if (fly) {                               // plates unfold out of the closed under-layer, each over the edge of its neighbour
					float raw = (landing * 1.5f - b.turn(g, pose.way[i])) / .36f, p = MathHelper.clamp(raw, 0, 1);
					if (p <= 0) continue;
					if (p < 1) {
						PLATE.identity();
						PLATE_NOR.identity();
						fold(b, g, snap(p), (1 - p) * (1 - p) * 3.2f + .8f * MathHelper.sin(p * MathHelper.PI), Math.min(1, .3f + p * 1.6f), 1);
						m = AT.set(m).mul(PLATE);
						n = AT_NOR.set(n).mul(PLATE_NOR);
						loose = true;
					}
					glint = raw <= .8f ? 0 : raw < 1 ? (raw - .8f) / .2f : 1 - (raw - 1) / .45f;
				}
				if (open > .01f && (!pose.clamp[i] || base)) {
					PLATE.identity();
					PLATE_NOR.identity();
					if (door(b, g, open, pose.face)) {
						if (base) {                                // the lining closes with the doors
							if (open > .22f) continue;
						} else {
							m = AT.set(m).mul(PLATE);
							n = AT_NOR.set(n).mul(PLATE_NOR);
						}
					}
				}
				if (kind == 5 && glint <= .02f && !wave) continue;
				float m00 = m.m00(), m01 = m.m01(), m02 = m.m02(), m10 = m.m10(), m11 = m.m11(), m12 = m.m12(), m20 = m.m20(), m21 = m.m21(), m22 = m.m22(), m30 = m.m30(), m31 = m.m31(), m32 = m.m32();
				float n00 = n.m00, n01 = n.m01, n02 = n.m02, n10 = n.m10, n11 = n.m11, n12 = n.m12, n20 = n.m20, n21 = n.m21, n22 = n.m22;
				for (int q = g.first() * Mesh.STRIDE, end = q + g.count() * Mesh.STRIDE; q < end; q += Mesh.STRIDE) {
					int flags = (int) d[q + Mesh.FLAGS];
					if (loose && (flags & Mesh.CAP) != 0) continue;
					float edge = 0, alive = 1;
					if (liquid != null && kind < 4) {
						int state = liquid.look(q / Mesh.STRIDE, base, kind);
						if (state < 0) continue;
						if (state == 0) {
							if (kind != 3 || ((flags & Mesh.EMISSIVE) == 0)) liquid.quad(out, q / Mesh.STRIDE, m, n, kind, metal, base, pose.tint[i], k, light, overlay, view, k);
							continue;
						}
					}
					if (torn != null) {
						if (torn.torn(q)) {
							if (kind < 2 || kind == 6) torn.cells(out, q, m, n, kind, metal, base, tint, k, light, overlay);
							if (kind != 6 || !base) continue;
						}
						if (kind == 6 && base) {
							float fall = torn.lit(d, q, b);
							if (fall > .03f) Nanites.net(out, d, q, m, n, fall * .55f, NET);
							continue;
						}
						if (kind == 6 && !pulse) continue;
					}
					if (nano || kind == 6) {
						float dist = d[q + Mesh.NANO], age = (base ? front : plates) - dist;
						if (kind == 6) {
							if (nano && age <= 0) continue;
							if (nano && pose.still < 1) {
								if (age < (base ? Nanites.SKIN : Nanites.PLATE)) Nanites.cell(out, mesh, q, m, n, 6, metal, base, age, tint, k, light, overlay);
								else if (!base || dist > plates - 2) {        // the net, and sparks that hurry to the front
									float left = 1 - age / Nanites.SHINE, run = MathHelper.fractionalPart((dist - front * 1.9f) / 13), spark = run > .82f ? (run - .82f) / .18f : 0;
									Nanites.net(out, d, q, m, n, Math.min(1, (1 - reveal) * 9) * (1 - pose.still) * (.62f * Math.max(0, left) * Math.max(0, left) + .34f * spark * spark), NET);
								}
							}
							if (pulse) {
								float off = pose.pulse - dist;
								Nanites.net(out, d, q, m, n, off < 0 ? .5f * (1 + off / 1.5f) : .5f * (1 - off / 7), NET);
							}
							continue;
						}
						if (age <= 0) continue;
						if (solid ? age < 1 : age < (base ? Nanites.SKIN : Nanites.PLATE) && pose.still < .99f) {
							if (kind < 2 && !solid) Nanites.cell(out, mesh, q, m, n, kind, metal, base, age, tint, k, light, overlay);
							continue;
						}
						alive = pose.still > .99f ? 1 : Nanites.waking(age);
					}
					// the lining is one piece: what is left of it while the doors are open is the half that stays
					if (base && open > .22f && ((d[q + 2] + d[q + 10] + d[q + 18] + d[q + 26]) / 4 - b.mz) * pose.face >= .12f * b.hz) continue;
					if (base) {                                    // spreads along the limb just outside the skin, with a bright rim
						if (nano) edge = 0;
						else if (coil != null) {
							float done = coil.lining((d[q + 1] + d[q + 9] + d[q + 17] + d[q + 25]) / 4 + b.py);
							if (done < 0) continue;
							edge = MathHelper.clamp(1 - done / 1.4f, 0, 1);
						} else if (moving && settle > 0) {
							float done = settle / SETTLED_BASE * 1.2f - d[q + Mesh.NANO];
							if (done < 0) continue;
							edge = MathHelper.clamp(1 - done / .2f, 0, 1);
						} else if (reveal < BASE_PHASE) {
							float done = reveal / BASE_PHASE * 1.2f - d[q + Mesh.NANO];
							if (done < 0) continue;
							edge = MathHelper.clamp(1 - done / .2f, 0, 1);
						}
						if (edge < .3f == (kind == 1)) continue;
					}
					boolean emissive = (flags & Mesh.EMISSIVE) != 0, glass = (flags & Mesh.GLASS) != 0;
					if (kind == 0 && (emissive || glass) || kind == 2 && !glass || kind == 3 && emissive || kind == 5 && (emissive || glass) || kind == 1 && !base && !emissive) continue;
					float gloss = d[q + Mesh.GLOSS], lit = k, shine = glint;
					if (kind == 3 && gloss * k < .05f) continue;
					if (wave && (kind == 1 || kind == 5)) {          // how far the power has come: dark, a bright rim, then alive
						float x = d[q] + b.px, y = d[q + 1] + b.py - pose.coreY, z = d[q + 2] + b.pz - pose.coreZ, dist = MathHelper.sqrt(x * x + y * y + z * z) - pose.wave, rim = Math.max(0, 1 - Math.abs(dist + .8f) / 2.6f);
						lit = (dist < 0 ? k : .03f) + 1.6f * rim;
						shine = Math.max(shine, rim * rim * .5f);
					}
					if (kind == 5 && shine < .03f) continue;
					int color = kind == 5 ? 0xFF000000 | (heat > 0 ? glow(heat) : scale(0xFFF1DC, shine * .85f)) : kind == 1 && base ? 0xFF000000 | scale(BASE_EDGE, edge) : kind == 1 && wave ? 0xFF000000 | scale(pose.tint[i], lit) : kind == 1 && alive < 1 ? 0xFF000000 | scale(pose.tint[i], k * alive) : tint;
					if (metal && !solid) color = color & 0xFFFFFF | MathHelper.clamp((int) ((base ? .25f : gloss) * 255), 0, 255) << 24;
					float lift = kind == 5 ? .02f : 0;
					for (int v = 0; v < 32; v += 8) {
						float x = d[q + v], y = d[q + v + 1], z = d[q + v + 2], nx = d[q + v + 5], ny = d[q + v + 6], nz = d[q + v + 7];
						x += nx * lift;
						y += ny * lift;
						z += nz * lift;
						float X = m00 * x + m10 * y + m20 * z + m30, Y = m01 * x + m11 * y + m21 * z + m31, Z = m02 * x + m12 * y + m22 * z + m32;
						float NX = n00 * nx + n10 * ny + n20 * nz, NY = n01 * nx + n11 * ny + n21 * nz, NZ = n02 * nx + n12 * ny + n22 * nz;
						float l = MathHelper.inverseSqrt(NX * NX + NY * NY + NZ * NZ);
						NX *= l;
						NY *= l;
						NZ *= l;
						if (kind != 3) {
							out.vertex(X, Y, Z, color, base && kind == 1 ? mesh.glowU : d[q + v + 3], base && kind == 1 ? mesh.glowV : d[q + v + 4], overlay, light, NX, NY, NZ);
							continue;
						}
						mirror(out, X, Y, Z, NX, NY, NZ, (int) (gloss * k * 150), view);
					}
					if (kind == 0 && loose && !solid) {              // the dark inside of the plate
						int dark = metal ? 0x20_34363C : 0xFF34363C;
						for (int v = 24; v >= 0; v -= 8) {
							float nx = d[q + v + 5], ny = d[q + v + 6], nz = d[q + v + 7], x = d[q + v] - nx * .22f, y = d[q + v + 1] - ny * .22f, z = d[q + v + 2] - nz * .22f;
							float NX = -(n00 * nx + n10 * ny + n20 * nz), NY = -(n01 * nx + n11 * ny + n21 * nz), NZ = -(n02 * nx + n12 * ny + n22 * nz), l = MathHelper.inverseSqrt(NX * NX + NY * NY + NZ * NZ);
							out.vertex(m00 * x + m10 * y + m20 * z + m30, m01 * x + m11 * y + m21 * z + m31, m02 * x + m12 * y + m22 * z + m32, dark, d[q + v + 3], d[q + v + 4], overlay, light, NX * l, NY * l, NZ * l);
						}
					}
				}
			}
		}
	}
}
