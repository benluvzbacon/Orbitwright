package dev.orbitwright.client.mesh;

import java.util.Arrays;

/** Per-bone transforms and appearance for one draw call. */
public final class MeshPose {
	public final Mesh mesh;
	/** rotation (radians, applied Z Y X like vanilla model parts) and offset (model units) relative to the rest pose */
	public final float[] rx, ry, rz, ox, oy, oz, sx, sy, sz;
	public final boolean[] visible;
	/** 0 = not there, 1 = complete */
	public final float[] reveal;
	public final int[] tint;
	/** reveal as flowing nanites instead of plates flying in */
	public final boolean[] nano;
	/** Where a part is while it is still held by a machine: rest pose of the whole mesh to model units. Null: it is on the body. */
	public final org.joml.Matrix4f[] carry;
	/** 0 = still carried, 1 = every plate has changed over to the body */
	public final float[] settle;
	/** distance by which the shells of a carried part are opened, sideways and front to back */
	public final float[] spreadX, spreadZ;
	/** plates change over in the opposite order */
	public final boolean[] flip;
	/** where the back half of a carried part is, like {@link #carry}; null: with the front */
	public final org.joml.Matrix4f[] back;
	/** a cuff is running along this limb; null: none is */
	public final Coil[] coil;
	/** in which order plates take their turn, see {@link Mesh.Bone#turn} */
	public final int[] way;
	/** armour standing open like a cupboard: 0 closed, 1 wide open; {@link #face} 1: at the back, -1: at the front */
	public final float[] open;
	/** the back half of a carried part has a way of its own: where it is, seen from the front half, up/down and front/back; {@link #clamp}: it does so instead of swinging open */
	public final float[] splitY, splitZ;
	public final boolean[] clamp;
	public int face = 1;
	/** this bone is carried on its own, not along with its parent */
	public final boolean[] apart;
	/** still under construction, plate by plate; null: it is not */
	@org.jetbrains.annotations.Nullable public Plates plates;
	/** power spreading from the reactor through the suit: how far it has come, model units; negative: it is everywhere */
	/** nanites: 1 when they are at rest although only part of the armour is out; how far a light has run over armour that has just closed, or negative */
	public float still, pulse;
	public float wave;
	/** liquid armour: how far its hood has run back, 0..1; how much strands of it play around it when it is at rest, 0..1 */
	public float mask, playing;
	/** where the reactor is in the rest pose */
	public float coreY, coreZ;

	/** holes in armour made of nanites; null: it is whole */
	public final Wear[] wear;

	MeshPose(Mesh mesh) {
		this.mesh = mesh;
		int n = mesh.bones.length;
		rx = new float[n];
		ry = new float[n];
		rz = new float[n];
		ox = new float[n];
		oy = new float[n];
		oz = new float[n];
		sx = new float[n];
		sy = new float[n];
		sz = new float[n];
		visible = new boolean[n];
		reveal = new float[n];
		tint = new int[n];
		nano = new boolean[n];
		carry = new org.joml.Matrix4f[n];
		back = new org.joml.Matrix4f[n];
		coil = new Coil[n];
		settle = new float[n];
		spreadX = new float[n];
		spreadZ = new float[n];
		flip = new boolean[n];
		way = new int[n];
		open = new float[n];
		splitY = new float[n];
		splitZ = new float[n];
		clamp = new boolean[n];
		apart = new boolean[n];
		wear = new Wear[n];
	}

	MeshPose reset() {
		for (float[] a : new float[][]{rx, ry, rz, ox, oy, oz}) Arrays.fill(a, 0);
		for (float[] a : new float[][]{sx, sy, sz, reveal}) Arrays.fill(a, 1);
		Arrays.fill(visible, true);
		Arrays.fill(nano, false);
		Arrays.fill(carry, null);
		Arrays.fill(wear, null);
		Arrays.fill(back, null);
		Arrays.fill(coil, null);
		Arrays.fill(tint, 0xFFFFFF);
		Arrays.fill(way, 0);
		Arrays.fill(open, 0);
		Arrays.fill(splitY, 0);
		Arrays.fill(splitZ, 0);
		Arrays.fill(clamp, false);
		Arrays.fill(apart, false);
		face = 1;
		plates = null;
		wave = pulse = -1;
		still = mask = playing = 0;
		return this;
	}

	public MeshPose hideAll() {
		Arrays.fill(visible, false);
		return this;
	}

	public MeshPose only(String... names) {
		hideAll();
		for (String n : names) if (mesh.has(n)) visible[mesh.bone(n).index] = true;
		return this;
	}

	public MeshPose rotate(String bone, float x, float y, float z) {
		int i = mesh.bone(bone).index;
		rx[i] = x;
		ry[i] = y;
		rz[i] = z;
		return this;
	}

	public MeshPose offset(String bone, float x, float y, float z) {
		int i = mesh.bone(bone).index;
		ox[i] = x;
		oy[i] = y;
		oz[i] = z;
		return this;
	}

	public MeshPose scale(String bone, float x, float y, float z) {
		int i = mesh.bone(bone).index;
		sx[i] = x;
		sy[i] = y;
		sz[i] = z;
		return this;
	}

	public MeshPose tint(String bone, int rgb) {
		tint[mesh.bone(bone).index] = rgb;
		return this;
	}

	public MeshPose show(String bone, boolean value) {
		visible[mesh.bone(bone).index] = value;
		return this;
	}
}
