package dev.orbitwright.client.mesh;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.util.Identifier;

import java.io.DataInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/** A model: bones made of groups (plates) made of quads. Written by tools/meshlib.py. */
public final class Mesh {
	/** an end lid of a shell: it reaches in to the middle of the limb, so it is only there while the shell is in its seat */
	public static final int CAP = 64;
	/** floats per quad: 4 * (x y z u v nx ny nz), gloss, flags, distance from the reactor */
	public static final int STRIDE = 35, GLOSS = 32, FLAGS = 33, NANO = 34;
	/** BASE marks the fitted under-layer of a suit; it covers a limb before the plates arrive */
	public static final int EMISSIVE = 1, GLASS = 2, BASE = 4;

	/**
	 * @param hy  half its height
	 * @param lid -1 or 1 for a plate that lies flat on top of or under something, 0 for all others
	 */
	public record Group(int first, int count, float cx, float cy, float cz, float order, boolean base, float hy, int lid) { }

	public static final class Bone {
		public final String name;
		public final int index, parent;
		public final float px, py, pz;
		public final Group[] groups;
		private final float[] data;
		/** middle and half size of the armour on this bone, relative to its pivot; range of heights of its plates */
		public final float mx, mz, hx, hz, top, bottom;
		/** the bone at the middle of the limb this one sits on: flaps and masks have none of their own */
		public Bone core = this;
		/** where the middle of the limb is, seen from this pivot */
		public float ax, az;
		/** -1 or 1 for a limb on one side of the body, 0 for head and torso */
		public final int side;

		Bone(String name, int index, int parent, float px, float py, float pz, Group[] groups, float[] data) {
			this.name = name;
			this.index = index;
			this.parent = parent;
			this.px = px;
			this.py = py;
			this.pz = pz;
			this.groups = groups;
			this.data = data;
			float x0 = 1e9f, x1 = -1e9f, z0 = 1e9f, z1 = -1e9f, y0 = 1e9f, y1 = -1e9f;
			boolean plates = false;
			for (Group g : groups) plates |= !g.base;
			for (Group g : groups) {
				if (plates && g.base) continue;
				for (int q = g.first * STRIDE; q < (g.first + g.count) * STRIDE; q += STRIDE) for (int v = 0; v < 32; v += 8) {
					x0 = Math.min(x0, data[q + v]);
					x1 = Math.max(x1, data[q + v]);
					z0 = Math.min(z0, data[q + v + 2]);
					z1 = Math.max(z1, data[q + v + 2]);
				}
				y0 = Math.min(y0, g.cy);
				y1 = Math.max(y1, g.cy);
			}
			mx = (x0 + x1) / 2;
			mz = (z0 + z1) / 2;
			hx = (x1 - x0) / 2;
			hz = (z1 - z0) / 2;
			top = y0;
			bottom = Math.max(y1, y0 + .1f);
			side = !name.contains("left_") && !name.contains("right_") ? 0 : px < 0 ? -1 : 1;
			ax = mx;
			az = mz;
			lids();
		}

		/** Shells are cut into quarters whose end lids all meet in the middle: that is how they are found. */
		private void lids() {
			Map<Long, java.util.Set<Group>> meet = new HashMap<>();
			for (int pass = 0; pass < 2; pass++) for (Group g : groups) if (!g.base) for (int q = g.first * STRIDE; q < (g.first + g.count) * STRIDE; q += STRIDE) {
				if (Math.abs(data[q + 6]) < .9f) continue;
				for (int v = 0; v < 32; v += 8) {
					float x = data[q + v], z = data[q + v + 2];
					if (Math.abs(x - mx) > 1.2f || Math.abs(z - mz) > 1.2f) continue;
					long at = (long) Math.round(x * 20) << 32 ^ Math.round(z * 20) & 0xFFFFFFFFL;
					if (pass == 0) meet.computeIfAbsent(at, k -> new java.util.HashSet<>()).add(g);
					else if (meet.get(at).size() > 2) data[q + FLAGS] = (int) data[q + FLAGS] | CAP;
				}
			}
		}

		/** Smallest and largest x y z of a plate, relative to the pivot. */
		public float[] box(Group g) {
			float[] b = {1e9f, 1e9f, 1e9f, -1e9f, -1e9f, -1e9f};
			for (int q = g.first * STRIDE; q < (g.first + g.count) * STRIDE; q += STRIDE) {
				if (((int) data[q + FLAGS] & CAP) != 0) continue;
				for (int v = 0; v < 32; v += 8) for (int k = 0; k < 3; k++) {
					b[k] = Math.min(b[k], data[q + v + k]);
					b[k + 3] = Math.max(b[k + 3], data[q + v + k]);
				}
			}
			return b[0] > b[3] ? new float[]{g.cx, g.cy, g.cz, g.cx, g.cy, g.cz} : b;
		}

		/** When a plate has its turn, 0..1. 0: from the inside outwards, 1: upwards, 2: downwards, 3: winding upwards around the limb. */
		public float turn(Group g, int way) {
			if (way == 0) return g.order;
			float up = (bottom - g.cy) / (bottom - top), t = way == 2 ? 1 - up : up;
			if (way == 3) t = .72f * t + .28f * ((float) Math.atan2(g.cz - mz, g.cx - mx) / net.minecraft.util.math.MathHelper.TAU + .5f);
			return .74f * t + .26f * g.order;
		}
	}

	public final Identifier texture;
	public final Bone[] bones;
	public final float[] data;
	public final int quads;
	public final float nanoMax;
	/** a plain glowing spot of the texture */
	public final float glowU, glowV;
	/** a spot of the bare under-layer */
	final float rawU, rawV;
	private final Map<String, Bone> byName = new HashMap<>();
	private final MeshPose scratch;
	/** It has faces that are mirrors: this is not made of plates but of a liquid, see {@link Liquid}. */
	public final boolean liquid;

	private Mesh(Identifier texture, Bone[] bones, float[] data) {
		this.texture = texture;
		this.bones = bones;
		this.data = data;
		this.quads = data.length / STRIDE;
		for (Bone b : bones) byName.put(b.name, b);
		float max = 0;
		for (int i = NANO; i < data.length; i += STRIDE) max = Math.max(max, data[i]);
		this.nanoMax = max;
		float u = 0, v = 0;
		for (int i = 0; i < data.length; i += STRIDE) if (((int) data[i + FLAGS] & EMISSIVE) != 0) {
			u = (data[i + 3] + data[i + 19]) / 2;
			v = (data[i + 4] + data[i + 20]) / 2;
			break;
		}
		this.glowU = u;
		this.glowV = v;
		u = v = 0;
		for (int i = 0; i < data.length; i += STRIDE) if (((int) data[i + FLAGS] & BASE) != 0) {
			u = (data[i + 3] + data[i + 19]) / 2;
			v = (data[i + 4] + data[i + 20]) / 2;
			break;
		}
		this.rawU = u;
		this.rawV = v;
		boolean mirrors = false;
		for (int i = GLOSS; i < data.length && !mirrors; i += STRIDE) mirrors = data[i] > .97f;
		this.liquid = mirrors;
		this.scratch = new MeshPose(this);
	}

	public static Mesh read(DataInputStream in, Identifier texture) throws IOException {
		if (in.readInt() != 0x534D5348) throw new IOException("not a mesh file");
		byte[] json = new byte[in.readInt()];
		in.readFully(json);
		JsonObject head = JsonParser.parseString(new String(json, StandardCharsets.UTF_8)).getAsJsonObject();
		float[] data = new float[in.readInt()];
		byte[] raw = new byte[data.length * 4];
		in.readFully(raw);
		java.nio.ByteBuffer.wrap(raw).asFloatBuffer().get(data);
		JsonArray list = head.getAsJsonArray("bones");
		Map<String, Integer> index = new HashMap<>();
		Bone[] bones = new Bone[list.size()];
		for (int i = 0; i < bones.length; i++) {
			JsonObject o = list.get(i).getAsJsonObject();
			String name = o.get("name").getAsString();
			index.put(name, i);
			JsonElement parent = o.get("parent");
			JsonArray p = o.getAsJsonArray("pivot"), g = o.getAsJsonArray("groups");
			Group[] groups = new Group[g.size()];
			for (int k = 0; k < groups.length; k++) {
				JsonObject q = g.get(k).getAsJsonObject();
				JsonArray c = q.getAsJsonArray("c");
				int first = q.get("first").getAsInt(), count = q.get("count").getAsInt();
				float low = 1e9f, high = -1e9f, left = 1e9f, right = -1e9f, near = 1e9f, far = -1e9f;
				for (int n = first * STRIDE; n < (first + count) * STRIDE; n += STRIDE) for (int v = 1; v < 32; v += 8) {
					low = Math.min(low, data[n + v]);
					high = Math.max(high, data[n + v]);
					left = Math.min(left, data[n + v - 1]);
					right = Math.max(right, data[n + v - 1]);
					near = Math.min(near, data[n + v + 1]);
					far = Math.max(far, data[n + v + 1]);
				}
				boolean flat = (high - low) * 1.6f < Math.min(right - left, far - near);
				groups[k] = new Group(first, count, c.get(0).getAsFloat(), c.get(1).getAsFloat(), c.get(2).getAsFloat(), q.get("order").getAsFloat(), ((int) data[first * STRIDE + FLAGS] & BASE) != 0, (high - low) / 2, flat ? c.get(1).getAsFloat() < 0 ? -1 : 1 : 0);
			}
			int par = parent.isJsonNull() ? -1 : index.getOrDefault(parent.getAsString(), i);
			if (par >= i) throw new IOException("bone " + name + " comes before " + parent + ", which it hangs on");
			Bone b = bones[i] = new Bone(name, i, par, p.get(0).getAsFloat(), p.get(1).getAsFloat(), p.get(2).getAsFloat(), groups, data);
			if (par >= 0 && (name.startsWith("flap") || name.startsWith("calf") || name.equals("faceplate"))) {
				b.core = bones[par];
				b.ax = b.core.px + b.core.mx - b.px;
				b.az = b.core.pz + b.core.mz - b.pz;
			}
		}
		return new Mesh(texture, bones, data);
	}

	public Bone bone(String name) {
		Bone b = byName.get(name);
		if (b == null) throw new IllegalArgumentException("no bone " + name + " in " + texture);
		return b;
	}

	/** How far nanites must have flowed until the under-layer of these bones is closed. */
	public float baseReach(String... names) {
		float max = 0;
		for (String n : names) if (has(n)) for (Group g : bone(n).groups) if (g.base) for (int q = g.first; q < g.first + g.count; q++) max = Math.max(max, data[q * STRIDE + NANO]);
		return max;
	}

	/** Where nanites come to first on these bones. */
	float nearest(String... names) {
		float min = nanoMax;
		for (String n : names) if (has(n)) for (Group g : bone(n).groups) for (int q = g.first; q < g.first + g.count; q++) min = Math.min(min, data[q * STRIDE + NANO]);
		return min;
	}

	public boolean has(String name) {
		return byName.containsKey(name);
	}

	/** A cleared pose for immediate use on the render thread. */
	public MeshPose pose() {
		return scratch.reset();
	}

	/** min xyz, max xyz of the given bones in the default pose, in model units */
	public float[] bounds(java.util.function.Predicate<String> which) {
		float[] b = {1e9f, 1e9f, 1e9f, -1e9f, -1e9f, -1e9f};
		for (Bone bone : bones) {
			if (!which.test(bone.name)) continue;
			for (Group g : bone.groups) for (int q = g.first * STRIDE; q < (g.first + g.count) * STRIDE; q += STRIDE) for (int v = 0; v < 32; v += 8) {
				float x = data[q + v] + bone.px, y = data[q + v + 1] + bone.py, z = data[q + v + 2] + bone.pz;
				b[0] = Math.min(b[0], x);
				b[1] = Math.min(b[1], y);
				b[2] = Math.min(b[2], z);
				b[3] = Math.max(b[3], x);
				b[4] = Math.max(b[4], y);
				b[5] = Math.max(b[5], z);
			}
		}
		return b;
	}
}
