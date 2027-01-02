package dev.orbitwright.client.suit;

import dev.orbitwright.client.mesh.Mesh;
import dev.orbitwright.client.mesh.MeshPose;
import dev.orbitwright.client.mesh.MeshRenderer;
import dev.orbitwright.client.mesh.Meshes;
import dev.orbitwright.suit.Ability;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix4f;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;

/** Which component is on which limb, how complete it is, and how the limbs are turned. Also used for stands, holograms and screens. */
public final class SuitRig {
	/** bones per slot, in {@link SuitSlot} order */
	private static final String[][] BONES = {{"head", "faceplate"}, {"body", "flap_left", "flap_right", "cockpit"}, {"left_arm", "left_forearm"}, {"right_arm", "right_forearm"}, {"left_leg", "left_shin", "calf_left", "left_foot"}, {"right_leg", "right_shin", "calf_right", "right_foot"}};
	private static final float[][] REST = {{0, 0, 0}, {0, 0, 0}, {5, 2, 0}, {-5, 2, 0}, {1.9f, 12, 0}, {-1.9f, 12, 0}};

	public final SuitType[] type = new SuitType[6];
	public final float[] reveal = new float[6];
	/** per slot: offset x y z from the default pivot, pitch, yaw, roll */
	public final float[][] part = new float[6][6];
	/** per slot, while a machine still has it: where it is relative to the rest pose, null when it is on the body */
	public final Matrix4f[] carry = new Matrix4f[6];
	/** per slot: 0 carried .. 1 on the body, and how far its shells are open */
	public final float[] settle = {1, 1, 1, 1, 1, 1}, spreadX = new float[6], spreadZ = new float[6];
	public final boolean[] flip = new boolean[6];
	/** Second half of a component - mask, forearm, shin - while it travels on its own; null: together with the first. */
	public final Matrix4f[] carry2 = new Matrix4f[6];
	public final float[] settle2 = {1, 1, 1, 1, 1, 1}, open2 = new float[6];
	/** not there yet: first and second half */
	public final boolean[] hide = new boolean[6], hide2 = new boolean[6];
	/** per slot: standing open, 0..1; {@link #face} 1 at the back, -1 at the front */
	public final float[] open = new float[6];
	/** the chest plate closes like a clamp, its back comes from behind: way of the back seen from the front, model units */
	public boolean clamp;
	public float splitY, splitZ;
	/** where the back half of a component is while it travels apart from the front; null: together with it */
	public final Matrix4f[] back = new Matrix4f[6];
	/** a cuff is winding this component round its limb, or off it */
	public final dev.orbitwright.client.mesh.Coil[] coil = new dev.orbitwright.client.mesh.Coil[6];
	/** a machine is still building it */
	@Nullable public dev.orbitwright.client.mesh.Plates plates;
	public int face = 1;
	/** per slot: order in which plates close, see Mesh.Bone.turn */
	public final int[] way = new int[6];
	/** Joints that only armour without a visible limb inside may bend: right and left, forwards for elbows, backwards for knees. */
	public final float[] elbow = new float[2], knee = new float[2], ankle = new float[2];
	/** power spreading from the reactor, model units; negative: everywhere */
	public float wave = -1;
	/** see {@link MeshPose#still} */
	public float still, pulse = -1;
	/** Where the armour stands if that is not simply on the wearer: its model space seen from that of the wearer. */
	@Nullable public Matrix4f base;
	public float flaps, calves, faceplate;
	/** liquid armour: how much strands of it play around its wearer */
	public float playing;
	/** brightness of glowing parts */
	public float power = 1;
	public int tint = 0xFFFFFF;
	/** ice on the plates, 0..1, and how much of it is melting */
	public float ice, melt;
	/** drawn right in front of the eye, in a space of its own */
	public boolean near;

	/** what its components have been through */
	public dev.orbitwright.client.mesh.Wear[] wear = new dev.orbitwright.client.mesh.Wear[6];

	public static String[] bones(SuitSlot slot) {
		return BONES[slot.ordinal()];
	}

	/** A complete suit standing at ease. */
	public static SuitRig stand(SuitType suit) {
		SuitRig r = new SuitRig();
		Arrays.fill(r.type, suit);
		Arrays.fill(r.reveal, 1);
		r.relax(suit);
		return r;
	}

	public void relax(@Nullable SuitType suit) {
		boolean heavy = suit == SuitType.MK_44;
		for (float[] p : part) Arrays.fill(p, 0);
		limb(SuitSlot.LEFT_ARM, .06f, 0, heavy ? -.10f : -.13f);
		limb(SuitSlot.RIGHT_ARM, .06f, 0, heavy ? .10f : .13f);
		limb(SuitSlot.LEFT_LEG, 0, -.05f, heavy ? -.05f : -.045f);
		limb(SuitSlot.RIGHT_LEG, 0, .05f, heavy ? .05f : .045f);
		flaps = calves = faceplate = 0;
	}

	public void limb(SuitSlot slot, float pitch, float yaw, float roll) {
		float[] p = part[slot.ordinal()];
		p[3] = pitch;
		p[4] = yaw;
		p[5] = roll;
	}

	/** Takes over the animation of the player model. */
	public void copy(BipedEntityModel<?> model) {
		ModelPart[] parts = {model.head, model.body, model.leftArm, model.rightArm, model.leftLeg, model.rightLeg};
		for (int i = 0; i < 6; i++) {
			ModelPart m = parts[i];
			float[] p = part[i], r = REST[i];
			p[0] = m.pivotX - r[0];
			p[1] = m.pivotY - r[1];
			p[2] = m.pivotZ - r[2];
			p[3] = m.pitch;
			p[4] = m.yaw;
			p[5] = m.roll;
		}
	}

	/** Moves a limb to a place in model units and turns it; {@code w} 0 leaves it alone. */
	public void put(SuitSlot slot, float x, float y, float z, float pitch, float yaw, float roll, float w) {
		float[] p = part[slot.ordinal()], r = REST[slot.ordinal()], to = {x - r[0], y - r[1], z - r[2], pitch, yaw, roll};
		for (int i = 0; i < 6; i++) p[i] += (to[i] - p[i]) * w;
	}

	/** To where the fist of this armour is, for things that are held in it. */
	public void hand(MatrixStack matrices, boolean left) {
		SuitSlot slot = left ? SuitSlot.LEFT_ARM : SuitSlot.RIGHT_ARM;
		SuitType t = type[slot.ordinal()];
		Mesh mesh = t == null ? null : Meshes.get(t);
		if (mesh == null) return;
		place(matrices);
		float[] p = part[slot.ordinal()], r = REST[slot.ordinal()];
		matrices.translate((p[0] + r[0]) / 16, (p[1] + r[1]) / 16, (p[2] + r[2]) / 16);
		matrices.multiply(new org.joml.Quaternionf().rotationZYX(p[5], p[4], p[3]));
		float bend = elbow[left ? 1 : 0];
		if (bend != 0) {
			Mesh.Bone a = mesh.bone(left ? "left_arm" : "right_arm"), b = mesh.bone(left ? "left_forearm" : "right_forearm");
			float x = (b.px - a.px) / 16, y = (b.py - a.py) / 16, z = (b.pz - a.pz) / 16;
			matrices.translate(x, y, z);
			matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_X.rotation(-bend));
			matrices.translate(-x, -y, -z);
		}
		if (t != SuitType.MK_44) return;
		matrices.translate((left ? 2.8f : -2.8f) / 16, 7f / 16, 0);
		float x = (left ? 1 : -1) / 16f, y = .625f, z = -.125f, s = .70f;                          // the thing itself does not grow with the machine
		matrices.translate(x, y, z);
		matrices.scale(s, s, s);
		matrices.translate(-x, -y, -z);
	}

	/** Everything is worn, nothing is held by a machine. */
	public void settled() {
		Arrays.fill(carry, null);
		Arrays.fill(back, null);
		Arrays.fill(coil, null);
		Arrays.fill(settle, 1);
		Arrays.fill(spreadX, 0);
		Arrays.fill(spreadZ, 0);
		Arrays.fill(flip, false);
		Arrays.fill(carry2, null);
		Arrays.fill(settle2, 1);
		Arrays.fill(open, 0);
		clamp = false;
		plates = null;
		splitY = splitZ = 0;
		Arrays.fill(open2, 0);
		Arrays.fill(hide, false);
		Arrays.fill(hide2, false);
		Arrays.fill(way, 0);
		Arrays.fill(elbow, 0);
		Arrays.fill(knee, 0);
		Arrays.fill(ankle, 0);
		face = 1;
		wave = -1;
		base = null;
	}

	/** Model space of something that stands at {@code x y z} (blocks), turned to {@code yaw} degrees, {@code size} times as big as a player. */
	public static Matrix4f stand(double x, double y, double z, float yaw, float size) {
		float k = .9375f * size;
		return new Matrix4f().translation((float) x, (float) y, (float) z).rotateY((180 - yaw) * MathHelper.RADIANS_PER_DEGREE).scale(-k, -k, k).translate(0, -1.501f, 0);
	}

	/** Lowers the hips by {@code drop} model units with both feet flat on the ground, shins leaning back, thighs forward. */
	public void squat(SuitType suit, float drop) {
		if (drop <= .01f) return;
		boolean heavy = suit == SuitType.MK_44;
		float up = heavy ? 5.6f : 6, low = heavy ? 4.8f : 6, d = Math.min(up + low - .02f, Math.max(4, up + low - drop));
		float a = (float) Math.acos(MathHelper.clamp((up * up + d * d - low * low) / (2 * up * d), -1, 1)), b = (float) Math.asin(MathHelper.clamp(up * MathHelper.sin(a) / low, -1, 1));
		for (int i = 0; i < 6; i++) part[i][1] += drop;
		for (int i = 4; i < 6; i++) part[i][3] -= a;
		for (int i = 0; i < 2; i++) {
			knee[i] += a + b;
			ankle[i] -= b;
		}
	}

	/** How this limb is turned at the moment, as a transform of the rest pose in model units. */
	public Matrix4f limb(SuitSlot slot, Matrix4f out) {
		float[] p = part[slot.ordinal()], r = REST[slot.ordinal()];
		return out.translation(p[0] + r[0], p[1] + r[1], p[2] + r[2]).rotateZYX(p[5], p[4], p[3]).translate(-r[0], -r[1], -r[2]);
	}

	private void place(MatrixStack matrices) {
		if (base == null) return;
		matrices.multiplyPositionMatrix(base);
		matrices.peek().getNormalMatrix().mul(new org.joml.Matrix3f(base).normal());
	}

	public boolean isEmpty() {
		for (int i = 0; i < 6; i++) if (type[i] != null && reveal[i] > 0) return false;
		return true;
	}

	/** Fills the pose of one suit's mesh with everything of it that is worn. */
	private MeshPose pose(Mesh mesh, SuitType suit) {
		MeshPose p = mesh.pose().hideAll();
		for (int s = 0; s < 6; s++) {
			if (type[s] != suit || reveal[s] <= 0) continue;
			float[] a = part[s];
			p.offset(BONES[s][0], a[0], a[1], a[2]).rotate(BONES[s][0], a[3], a[4], a[5]);
			for (int k = 0; k < BONES[s].length; k++) {
				String bone = BONES[s][k];
				if (!mesh.has(bone)) continue;                                // not every suit has air brakes
				int i = mesh.bone(bone).index;
				boolean second = carry2[s] != null && k > 0 && s != 1;
				p.visible[i] = !(second ? hide2[s] : hide[s]);
				p.reveal[i] = Math.min(1, reveal[s]);
				p.nano[i] = suit.has(Ability.NANOTECH);
				if (p.nano[i] && reveal[s] >= 1 && carry[s] == null && plates == null && wear[s] != null && wear[s].nano() && wear[s].holes()) p.wear[i] = wear[s];
				p.tint[i] = tint;
				p.carry[i] = carry[s];
				p.back[i] = back[s];
				p.coil[i] = coil[s];
				p.settle[i] = settle[s];
				p.spreadX[i] = spreadX[s];
				p.spreadZ[i] = spreadZ[s];
				p.flip[i] = flip[s];
				p.way[i] = way[s];
				if (mesh.liquid || !bone.equals("faceplate")) p.open[i] = open[s];
				if (back[s] != null) p.clamp[i] = true;
				if (s == 1 && clamp) {
					p.clamp[i] = true;
					p.splitY[i] = splitY;
					p.splitZ[i] = splitZ;
				}
				if (second) {
					p.open[i] = bone.equals("faceplate") ? 0 : open2[s];
					p.carry[i] = carry2[s];
					p.settle[i] = settle2[s];
					p.apart[i] = k == 1;
				}
			}
		}
		p.face = face;
		p.wave = wave;
		p.still = still;
		p.pulse = pulse;
		p.plates = plates;
		p.coreY = reactorY(suit);
		p.coreZ = reactorZ(suit);
		if (mesh.has("cockpit")) p.show("cockpit", type[1] == suit && open[1] > .01f);
		for (int i = 0; i < 2; i++) {
			String side = i == 0 ? "right_" : "left_";
			if (elbow[i] != 0) p.rotate(side + "forearm", -elbow[i], 0, 0);
			if (knee[i] != 0) p.rotate(side + "shin", knee[i], 0, 0);
			if (ankle[i] != 0 && mesh.has(side + "foot")) p.rotate(side + "foot", ankle[i], 0, 0);
		}
		turn(p, "flap_left", -.55f * flaps, .18f * flaps);
		turn(p, "flap_right", -.55f * flaps, -.18f * flaps);
		turn(p, "calf_left", .5f * calves, 0);
		turn(p, "calf_right", .5f * calves, 0);
		// the mask swings around the middle of the head and comes to rest flat on top of the helmet
		if (mesh.liquid) {                                       // it runs back into the band around the forehead
			p.mask = type[0] == suit ? MathHelper.clamp(faceplate, 0, 1) : 0;
			p.playing = playing;
			return p;
		}
		turn(p, "faceplate", -MathHelper.HALF_PI * faceplate, 0);
		if (mesh.has("faceplate")) p.offset("faceplate", 0, -.8f * faceplate - 1.1f * MathHelper.sin(faceplate * MathHelper.PI), -1.1f * MathHelper.sin(faceplate * MathHelper.PI));
		return p;
	}

	private static void turn(MeshPose p, String bone, float pitch, float roll) {
		if (p.mesh.has(bone)) p.rotate(bone, pitch, 0, roll);
	}

	private boolean first(int slot) {
		for (int i = 0; i < slot; i++) if (type[i] == type[slot] && reveal[i] > 0) return false;
		return type[slot] != null && reveal[slot] > 0;
	}

	/** Draws in biped model space (y down, 1 = 16 units). */
	public void draw(MatrixStack matrices, VertexConsumerProvider buffers, int light, int overlay, MeshRenderer.View view) {
		for (int s = 0; s < 6; s++) {
			if (!first(s)) continue;
			Mesh mesh = Meshes.get(type[s]);
			if (mesh == null) continue;
			matrices.push();
			place(matrices);
			for (int k = s; k < 6; k++) if (type[k] == type[s] && wear[k] != null) {
				if (reveal[k] < 1 || carry[k] != null || plates != null) wear[k].waits();
				else wear[k].ready(mesh);
			}
			MeshPose p = pose(mesh, type[s]);
			MeshRenderer.draw(mesh, p, matrices, buffers, light, overlay, view, power);
			if (plates == null) for (int k = s; k < 6; k++) if (type[k] == type[s] && wear[k] != null && reveal[k] >= 1) wear[k].draw(p, buffers, light, view == MeshRenderer.View.WORLD && !near);
			float frozen = Math.min(ice, 1 - dev.orbitwright.suit.Icing.proof(type[s]));
			if (frozen > .02f && plates == null && coil[s] == null) dev.orbitwright.client.mesh.Ice.draw(mesh, p, buffers, light, frozen, melt);
			matrices.pop();
		}
	}

	public void hologram(MatrixStack matrices, VertexConsumerProvider buffers, int rgb, float strength, MeshRenderer.View view) {
		for (int s = 0; s < 6; s++) {
			if (!first(s)) continue;
			Mesh mesh = Meshes.get(type[s]);
			if (mesh != null) MeshRenderer.hologram(mesh, pose(mesh, type[s]), matrices, buffers, rgb, strength, view);
		}
	}

	/** Bone matrix in model units, or null when that component is not worn. */
	@Nullable
	public Matrix4f bone(MatrixStack matrices, SuitSlot slot, String bone) {
		SuitType t = type[slot.ordinal()];
		Mesh mesh = t == null ? null : Meshes.get(t);
		if (mesh == null || reveal[slot.ordinal()] < .6f || settle[slot.ordinal()] < .9f) return null;
		matrices.push();
		place(matrices);
		Matrix4f m = MeshRenderer.boneMatrix(mesh, pose(mesh, t), matrices.peek(), bone);
		matrices.pop();
		return m;
	}

	/** Reveal value at which the first nanites get to this limb. */
	public static float begin(SuitType suit, SuitSlot slot) {
		Mesh mesh = Meshes.get(suit);
		return mesh == null ? 0 : MeshRenderer.begin(mesh, BONES[slot.ordinal()]);
	}

	/** Reveal value from which the player's own limb is completely enclosed. */
	public static float closedAt(SuitType suit, SuitSlot slot) {
		Mesh mesh = Meshes.get(suit);
		return mesh == null ? 2 : MeshRenderer.closedAt(mesh, suit.has(Ability.NANOTECH), BONES[slot.ordinal()]);
	}

	// ---- places where light comes out, relative to their bones
	public static float palmX(SuitType t, boolean left) {
		return t == SuitType.MK_44 ? left ? 2.8f : -2.8f : 0;
	}

	public static float palmY(SuitType t) {
		return t == SuitType.MK_44 ? 13f : 6.1f;
	}

	public static float bootX(SuitType t, boolean left) {
		return t == SuitType.MK_44 ? left ? 1.6f : -1.6f : 0;
	}

	public static float bootY(SuitType t) {
		return t == SuitType.MK_44 ? 6.95f : 6.5f;
	}

	/** reactor centre in body space: y, z */
	public static float reactorY(SuitType t) {
		return switch (t) {
			case MK_2, MK_3 -> 4.1f;
			case MK_5, MK_50, MK_85 -> 3.1f;
			case MK_100 -> 2.5f;
			case MK_44 -> 2.8f;
			default -> 3.6f;
		};
	}

	public static float reactorZ(SuitType t) {
		return t == SuitType.MK_44 ? -5.6f : -3.3f;
	}
}
