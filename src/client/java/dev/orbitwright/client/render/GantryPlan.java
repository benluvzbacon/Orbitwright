package dev.orbitwright.client.render;

import dev.orbitwright.block.entity.GantryBlockEntity;
import dev.orbitwright.block.entity.GantryBlockEntity.Stage;
import dev.orbitwright.cinema.Track;
import dev.orbitwright.client.mesh.Mesh;
import dev.orbitwright.client.mesh.Meshes;
import dev.orbitwright.client.mesh.Plates;
import dev.orbitwright.client.suit.SuitRig;
import dev.orbitwright.suit.Ability;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
import net.minecraft.util.math.MathHelper;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Who does what while the gantry builds one component. Four arms fetch the plates of the real model from the racks, set them in
 * their places and press them on; the fifth draws the under-layer and then welds one seam after the other with its laser.
 * All of it is a function of the progress of the machine and of nothing else: everybody sees the same, a pause freezes it, and
 * a job that was saved goes on in the middle of the movement it was in.
 */
public final class GantryPlan {
	/** Up to here (part of the time) the under-layer is drawn, up to {@code done} the last plate is on. */
	static final float DRAWN = .13f;
	private final float done;
	/** Where the arms wait between two components. Same units as {@link GantryRenderer}: model pixels of the machine. */
	static final float[][] HOME = {{19, 33, 12}, {-19, 33, 12}, {21, 50, 12}, {-21, 50, 12}, {0, 54, -4}};
	private static final Map<Long, GantryPlan> PLANS = new HashMap<>();

	/**
	 * A few plates that belong together, brought by one arm. Times in ticks of the component.
	 *
	 * @param seat where the tool ends up, {@code out} away from the body there
	 * @param mid  middle of the plates in the space of the suit
	 */
	record Task(int arm, float start, float grab, float lift, float touch, float end, Vector3f seat, Vector3f out, Vector3f mid, float wide, float tall) { }

	final SuitType suit;
	final SuitSlot slot;
	final float ticks;
	/** suit pixels -> machine pixels */
	final float k;
	final boolean nano;
	/** in the order in which they touch the body */
	final List<Task> tasks = new ArrayList<>();
	/** those the laser goes over */
	private final List<Task> seams = new ArrayList<>();
	private final List<List<Task>> byArm = new ArrayList<>();
	private final Map<Mesh.Bone, int[]> of = new HashMap<>();
	final Vector3f middle;
	final float wide, tall;

	static GantryPlan of(SuitType suit, SuitSlot slot, int ticks) {
		if (PLANS.size() > 200) PLANS.clear();
		return PLANS.computeIfAbsent((long) ticks << 16 | suit.ordinal() << 8 | slot.ordinal(), x -> new GantryPlan(suit, slot, ticks));
	}

	/** After the models were loaded again. */
	static void forget() {
		PLANS.clear();
	}

	/** Suit (y down, facing -z) to machine. */
	private Vector3f machine(Vector3f p) {
		return new Vector3f(k * p.x, 7.4f + k * (24.016f - p.y), -k * p.z);
	}

	private record Piece(Mesh.Bone bone, int group, Vector3f mid, Vector3f half, float key) { }

	private GantryPlan(SuitType suit, SuitSlot slot, int ticks) {
		this.suit = suit;
		this.slot = slot;
		this.ticks = ticks;
		done = Math.min(.90f, 1 - 24f / ticks);                                   // time to go home
		k = GantryRenderer.suitScale(suit);
		nano = suit.has(Ability.NANOTECH);
		for (int i = 0; i < 5; i++) byArm.add(new ArrayList<>());
		Mesh mesh = Meshes.get(suit);
		Matrix4f limb = SuitRig.stand(suit).limb(slot, new Matrix4f());
		List<Piece> all = new ArrayList<>();
		float x0 = 1e9f, x1 = -1e9f, y0 = 1e9f, y1 = -1e9f;
		for (String name : SuitRig.bones(slot)) {
			if (!mesh.has(name) || name.equals("cockpit")) continue;
			Mesh.Bone b = mesh.bone(name);
			int[] none = new int[b.groups.length];
			java.util.Arrays.fill(none, -1);
			of.put(b, none);
			for (int g = 0; g < b.groups.length; g++) {
				if (b.groups[g].base()) continue;
				float[] box = b.box(b.groups[g]);
				Vector3f mid = new Vector3f((box[0] + box[3]) / 2 + b.px, (box[1] + box[4]) / 2 + b.py, (box[2] + box[5]) / 2 + b.pz), half = new Vector3f(box[3] - box[0], box[4] - box[1], box[5] - box[2]).div(2);
				limb.transformPosition(mid);
				x0 = Math.min(x0, mid.x - half.x);
				x1 = Math.max(x1, mid.x + half.x);
				y0 = Math.min(y0, mid.y - half.y);
				y1 = Math.max(y1, mid.y + half.y);
				// from the inside outwards and from below upwards; arms hang, so they grow down to the hand; a mask goes last
				float up = slot.isArm() ? mid.y / 14 : 1 - mid.y / 24;
				all.add(new Piece(b, g, mid, half, name.equals("faceplate") ? 5 + b.groups[g].order() : .62f * b.groups[g].order() + .38f * up));
			}
		}
		Vector3f at = new Vector3f((x0 + x1) / 2, (y0 + y1) / 2, 0);
		middle = machine(at);
		wide = (x1 - x0) / 2 * k;
		tall = (y1 - y0) / 2 * k;
		if (nano || all.isEmpty()) return;
		// as many jobs as the arms can do without hurrying; plates that sit side by side are brought together
		List<List<Piece>> loads = new ArrayList<>();
		for (Piece p : all) loads.add(new ArrayList<>(List.of(p)));
		int most = Math.max(1, Math.round((done - DRAWN) * ticks / 6));
		while (true) {
			while (loads.size() > most) join(loads);
			if (schedule(loads, limb) || loads.size() == 1) break;
			most = loads.size() - 1;
		}
		for (Task t : tasks) {
			byArm.get(t.arm).add(t);
			if (t.out.z > -.3f && (seams.isEmpty() || t.touch - seams.getLast().touch > 13)) seams.add(t);
		}
	}

	private static float key(List<Piece> load) {
		float s = 0;
		for (Piece p : load) s += p.key;
		return s / load.size();
	}

	private static Vector3f mid(List<Piece> load) {
		Vector3f s = new Vector3f();
		for (Piece p : load) s.add(p.mid);
		return s.div(load.size());
	}

	private static void join(List<List<Piece>> loads) {
		int a = 0, b = 1;
		float best = 1e9f;
		for (int i = 0; i < loads.size(); i++) for (int j = i + 1; j < loads.size(); j++) {
			float d = mid(loads.get(i)).distance(mid(loads.get(j))) + 14 * Math.abs(key(loads.get(i)) - key(loads.get(j))) + 1.5f * (loads.get(i).size() + loads.get(j).size());
			if (d < best) {
				best = d;
				a = i;
				b = j;
			}
		}
		loads.get(a).addAll(loads.remove(b));
	}

	/** Gives every load to the arm that can reach its place and has been free for the longest time. False: they would have to hurry too much. */
	private boolean schedule(List<List<Piece>> loads, Matrix4f limb) {
		tasks.clear();
		loads.sort(Comparator.comparingDouble(GantryPlan::key));
		float from = DRAWN * ticks, every = (done - DRAWN) * ticks / loads.size();
		float[] free = new float[4];
		boolean calm = true;
		for (int i = 0; i < loads.size(); i++) {
			float touch = from + (i + 1) * every;
			Task t = job(loads.get(i), limb);
			int arm = -1;
			float less = 1e9f;
			for (int a = 0; a < 4; a++) {
				float miss = reach(a, t);
				if (miss > .2f) {                                                   // nobody else can: whoever comes closest
					if (arm < 0 && miss < less) less = miss;
					continue;
				}
				if (arm < 0 || free[a] < free[arm]) arm = a;
			}
			for (int a = 0; a < 4 && arm < 0; a++) if (reach(a, t) <= less) arm = a;
			boolean across = t.seat.x * (arm % 2 == 0 ? 1 : -1) < 0 || suit == SuitType.MK_44;     // the long way round takes longer
			float cycle = Math.min(across ? 62 : 46, (touch - free[arm] - .5f) / .80f);
			calm &= cycle > (across ? 38 : 27);
			for (Piece p : loads.get(i)) of.get(p.bone)[p.group] = i;
			tasks.add(new Task(arm, touch - .80f * cycle, touch - .50f * cycle, touch - .42f * cycle, touch, touch + .18f * cycle, t.seat, t.out, t.mid, t.wide, t.tall));
			free[arm] = touch + .18f * cycle;
		}
		return calm;
	}

	private static float reach(int arm, Task t) {
		float side = arm % 2 == 0 ? 1 : -1;
		if (t.out.x * side < -.3f || t.seat.x * side < -14) return 100 - t.out.x * side;       // not through the suit
		Vector3f base = new Vector3f(GantryRenderer.MOUNTS[arm]), dir = new Vector3f(t.out).negate();
		return Math.max(GantryRenderer.miss(t.seat, dir, arm, base), GantryRenderer.miss(new Vector3f(t.out).mul(7).add(t.seat), dir, arm, base));
	}

	private Task job(List<Piece> own, Matrix4f limb) {
		Vector3f mid = new Vector3f(), low = new Vector3f(1e9f), high = new Vector3f(-1e9f);
		for (Piece p : own) {
			low.min(new Vector3f(p.mid).sub(p.half));
			high.max(new Vector3f(p.mid).add(p.half));
		}
		mid.set(low).add(high).div(2);
		float heavy = suit == SuitType.MK_44 ? 1.7f : 1, side = Math.signum(mid.x);
		Vector3f heart = limb.transformPosition(new Vector3f(slot.isArm() ? side * 6 * heavy : slot.isLeg() ? side * 2 * heavy : 0, mid.y, 0));
		Vector3f out = new Vector3f(mid).sub(heart);
		out.y = 0;
		if (slot == SuitSlot.HELMET && out.length() < 1.5f) out.set(0, -1, 0);
		if (out.length() < .3f) out.set(0, 0, -1);
		out.normalize();
		// between the limb and the body there is no room: in from the front or from behind
		if ((slot.isArm() || slot.isLeg()) && out.x * side < .5f) out.set(0, 0, mid.z > .4f ? 1 : -1);
		float thick = Math.abs(out.x) * (high.x - low.x) / 2 + Math.abs(out.y) * (high.y - low.y) / 2 + Math.abs(out.z) * (high.z - low.z) / 2;
		Vector3f o = new Vector3f(out.x, -out.y, -out.z), seat = machine(mid).add(new Vector3f(o).mul(thick * k + .5f));
		float wide = (Math.abs(out.z) * (high.x - low.x) + Math.abs(out.x) * (high.z - low.z)) / 2 * k, tall = (high.y - low.y) / 2 * k;
		return new Task(0, 0, 0, 0, 0, 0, seat, o, mid, wide, tall);
	}

	/** Self-check: how far a tool ends up from where it is wanted, how far it jumps in one tick, and how many plates come from whom. */
	public static String inspect(SuitType suit, SuitSlot slot, int ticks, float[] worst) {
		GantryPlan p = new GantryPlan(suit, slot, ticks);
		StringBuilder s = new StringBuilder();
		int[] by = new int[5];
		for (Task t : p.tasks) by[t.arm]++;
		int plates = 0, missing = 0;
		for (int[] a : p.of.values()) for (int n : a) if (n >= 0) plates++;
		Mesh mesh = Meshes.get(suit);
		for (String name : SuitRig.bones(slot)) if (mesh.has(name) && !name.equals("cockpit")) for (Mesh.Group g : mesh.bone(name).groups) if (!g.base()) missing++;
		missing = p.nano ? 0 : missing - plates;
		Vector3f dir = new Vector3f();
		for (int arm = 0; arm < 5; arm++) {
			float far = 0, fast = 0, when = 0, rush = 0;
			Vector3f last = null;
			for (float t = 0; t <= ticks; t += .5f) {
				Vector3f at = p.tip(arm, t, dir);
				Vector3f base = new Vector3f(GantryRenderer.MOUNTS[arm]);
				if (arm == 4) base.x += MathHelper.clamp(at.x * .9f, -14, 14);
				float d = GantryRenderer.miss(at, arm == 4 ? new Vector3f(p.aim(t)).sub(at).normalize() : dir, arm, base);
				if (d > far) {
					far = d;
					when = t;
				}
				if (last != null && last.distance(at) * 2 > fast) {
					fast = last.distance(at) * 2;
					rush = t;
				}
				last = at;
			}
			worst[0] = Math.max(worst[0], far);
			worst[1] = Math.max(worst[1], fast);
			s.append(String.format(java.util.Locale.ROOT, " | arm %d: %d jobs, misses by %.1f at %.0f, fastest %.1f at %.0f", arm, by[arm], far, when, fast, rush));
		}
		worst[2] += missing;
		return suit + " " + slot + " " + ticks + " ticks, " + plates + " plates (" + missing + " missing) in " + p.tasks.size() + " jobs" + s;
	}

	// ------------------------------------------------------------------ arms

	/** Where the tool of an arm is, and into {@code dir} (if there is one) the direction it points to, zero: as usual. */
	Vector3f tip(int arm, float t, @Nullable Vector3f dir) {
		if (dir != null) dir.zero();
		if (nano) return spray(arm, t);
		if (arm == 4) return laser(t);
		Vector3f home = home(arm, t);
		List<Task> list = byArm.get(arm);
		for (int i = 0; i < list.size(); i++) {
			Task p = list.get(i);
			Vector3f rack = rack(arm, i);
			if (t < p.grab) {                                                  // to the rack
				float from = i == 0 ? Math.max(0, p.start - 8) : list.get(i - 1).end;
				Vector3f last = i == 0 ? home : pressed(list.get(i - 1), list.get(i - 1).end);
				if (dir != null && i > 0) dir.set(list.get(i - 1).out).negate().mul(1 - Track.ramp(from, from + (p.grab - from) * .3f, t));
				return path(last, i == 0 ? null : list.get(i - 1).out, rack, null, Track.ramp(from, p.grab, t), arm);
			}
			if (t < p.lift) return rack;
			if (t < p.touch) {
				float q = (t - p.lift) / (p.touch - p.lift);
				if (dir != null) dir.set(p.out).negate().mul(Track.smooth(.35f, .8f, q));
				return path(rack, null, p.seat, p.out, q, arm);
			}
			if (t < p.end) {
				if (dir != null) dir.set(p.out).negate();
				return pressed(p, t);
			}
		}
		if (list.isEmpty()) return home;
		Task last = list.getLast();
		float q = Track.ramp(last.end, Math.min(ticks, last.end + 26), t);
		if (dir != null) dir.set(last.out).negate().mul(1 - Track.smooth(0, .4f, q));
		return path(pressed(last, last.end), last.out, home, null, q, arm);
	}

	private Vector3f home(int arm, float t) {
		Vector3f home = new Vector3f(HOME[arm]);
		if (arm < 2 || arm > 3 || !slot.isLeg()) return home;
		return home.lerp(shoulder(arm), steady(t));                             // somebody has to hold it while it has no legs
	}

	private Vector3f shoulder(int arm) {
		return new Vector3f((arm % 2 == 0 ? 1 : -1) * (suit == SuitType.MK_44 ? 14.6f : 8.6f) * k, 7.4f + k * 22.5f, 0);
	}

	private float steady(float t) {
		return !slot.isLeg() ? 0 : slot == SuitSlot.LEFT_LEG ? Track.smooth(0, 14, t) : 1 - Track.smooth(ticks - 16, ticks - 2, t);
	}

	/** While it is held on, the tool goes along the edge of the plate. */
	private static Vector3f pressed(Task p, float t) {
		float q = MathHelper.clamp((t - p.touch) / (p.end - p.touch), 0, 1), a = q * MathHelper.TAU, on = MathHelper.sin(q * MathHelper.PI);
		Vector3f along = new Vector3f(-p.out.z, 0, p.out.x);
		return new Vector3f(p.seat).add(along.mul(MathHelper.sin(a) * p.wide * .6f * on)).add(0, (1 - MathHelper.cos(a)) * .5f * Math.min(4, p.tall) * .6f * on, 0).add(new Vector3f(p.out).mul(.5f * on));
	}

	/** From one place to another without going through the suit: off the first one, round the side, straight onto the second one. */
	private Vector3f path(Vector3f from, @Nullable Vector3f off, Vector3f to, @Nullable Vector3f on, float q, int arm) {
		float side = arm % 2 == 0 ? 1 : -1, e = Track.Ease.SMOOTH.at(on == null ? q : Math.min(1, q / .80f)), arc = MathHelper.sin(e * MathHelper.PI);
		Vector3f a = new Vector3f(from), b = new Vector3f(to);
		if (off != null) a.add(new Vector3f(off).mul(7 * Track.smooth(0, .3f, q)));
		if (on != null) b.add(new Vector3f(on).mul(7 * (1 - Track.Ease.IN.at(Track.ramp(.80f, 1, q)))));
		Vector3f p = a.lerp(b, e);
		p.x += side * 7 * arc;
		p.y += (arm < 2 ? 3 : 5) * arc;
		// never into the ribs of what is already there
		float near = (slot == SuitSlot.CHEST ? 8 : slot.isArm() ? 9.5f : 5) * (suit == SuitType.MK_44 ? 1.6f : 1) * k + 6, inside = 1 - Track.smooth(0, 1, Math.abs(p.z) / 15);
		if (arc > .25f && p.x * side < near && inside > 0) p.x = MathHelper.lerp(inside * Math.min(1, (arc - .25f) * 3), p.x, side * near);
		return p;
	}

	private static Vector3f rack(int arm, int n) {
		return new Vector3f(GantryRenderer.SUPPLY[arm]).add((n * 7 % 3 - 1) * 2.4f, 0, 0);
	}

	/** 0 open .. 1 closed around a plate. */
	float grip(int arm, float t) {
		for (Task p : byArm.get(arm)) if (t >= p.grab && t < p.end) return Track.smooth(p.grab, p.lift, t) * (1 - .5f * Track.smooth(p.touch, p.touch + 3, t));
		return arm > 1 && arm < 4 && byArm.get(arm).isEmpty() ? Track.smooth(.8f, 1, steady(t)) : 0;
	}

	/** How hard an arm is at work with its torch. */
	float torch(int arm, float t) {
		if (nano) return arm > 3 || arm > 1 && slot.isLeg() || t < .04f * ticks || t > .97f * ticks ? 0 : .5f;
		for (Task p : byArm.get(arm)) if (t >= p.touch && t < p.end) return Math.min(1, (t - p.touch) * .5f);
		return 0;
	}

	// ------------------------------------------------------------------ laser

	/** The seam the laser is on: -1 while it draws the under-layer. */
	private int seam(float t) {
		int n = -1;
		for (Task p : seams) if (t >= p.touch) n++;
		return n;
	}

	/** Point on the armour the laser meets, null while it is off. */
	@Nullable
	Vector3f spot(float t) {
		if (nano) return null;
		if (t < DRAWN * ticks) {
			float q = t / (DRAWN * ticks);
			if (q < .12f || q > .96f) return null;
			return new Vector3f(middle.x + MathHelper.sin(t * 1.9f) * wide * .85f, middle.y - tall + 2 * tall * q, middle.z + 2.4f * k);
		}
		int n = seam(t);
		if (n < 0) return null;
		Task p = seams.get(n);
		float next = n + 1 < seams.size() ? seams.get(n + 1).touch : p.touch + 14, q = (t - p.touch) / (Math.max(5, next - p.touch));
		return q < .18f || q > .9f || t > ticks - 14 ? null : along(p, (q - .18f) / .72f);
	}

	private static Vector3f along(Task p, float q) {
		float a = q * MathHelper.TAU, c = MathHelper.cos(a), s = MathHelper.sin(a), m = 1 / Math.max(Math.abs(c), Math.abs(s));     // round the rectangle
		return new Vector3f(-p.out.z, 0, p.out.x).mul(c * m * p.wide * .92f).add(0, s * m * p.tall * .92f, 0).add(p.seat).sub(new Vector3f(p.out).mul(.4f));
	}

	/** What the laser looks at. */
	Vector3f aim(float t) {
		if (seams.isEmpty() || t < seams.getFirst().touch) {
			float q = MathHelper.clamp(t / (DRAWN * ticks), 0, 1);
			Vector3f p = new Vector3f(middle).add(0, (2 * q - 1) * tall, 0);
			return seams.isEmpty() ? p : p.lerp(seams.getFirst().seat, Track.smooth(DRAWN * ticks, seams.getFirst().touch, t));
		}
		int n = seam(t);
		Vector3f here = new Vector3f(seams.get(n).seat);
		if (n + 1 < seams.size()) here.lerp(seams.get(n + 1).seat, Track.smooth(.55f, 1, (t - seams.get(n).touch) / Math.max(1, seams.get(n + 1).touch - seams.get(n).touch)));
		return here;
	}

	private Vector3f laser(float t) {
		Vector3f home = new Vector3f(HOME[4]);
		if (seams.isEmpty()) return home;
		Vector3f here = over(null).add(MathHelper.sin(t * 1.9f) * 1.2f * Track.bump(0, DRAWN * ticks, t), 0, 0);
		float first = seams.getFirst().touch;
		if (t < first) here.lerp(over(seams.getFirst()), Track.smooth(DRAWN * ticks, first, t));
		else {
			int n = seam(t);
			here.set(over(seams.get(n)));
			if (n + 1 < seams.size()) here.lerp(over(seams.get(n + 1)), Track.smooth(.55f, 1, (t - seams.get(n).touch) / Math.max(1, seams.get(n + 1).touch - seams.get(n).touch)));
		}
		return home.lerp(here, Track.smooth(0, Math.max(8, DRAWN * .5f * ticks), t) * (1 - Track.smooth(ticks - 16, ticks, t)));
	}

	/** The laser hangs above and before what it works on, never in the way of the head or of the arms. */
	private Vector3f over(@Nullable Task p) {
		boolean head = slot == SuitSlot.HELMET;
		float x = p == null ? middle.x : p.seat.x, y = head ? middle.y + tall + 9 : Math.max(27, middle.y + tall + 4);
		return new Vector3f(MathHelper.clamp(x * 1.25f, -13, 13), Math.min(56, y), head ? 7 : 15);
	}

	// ------------------------------------------------------------------ nanotechnology

	/** No plates: four nozzles circle the body and feed the swarm. */
	private Vector3f spray(int arm, float t) {
		Vector3f home = arm == 4 ? new Vector3f(HOME[arm]) : home(arm, t);
		if (arm == 4 || arm > 1 && slot.isLeg()) return home;
		float on = Track.smooth(0, .10f * ticks, t) * (1 - Track.smooth(.92f * ticks, ticks, t)), side = arm % 2 == 0 ? 1 : -1, a = (float) Math.sin(t * .045f + arm * 1.3f) * .95f, r = wide + 9;
		return home.lerp(new Vector3f(middle.x + side * MathHelper.cos(a) * r, middle.y + (arm < 2 ? -.5f : .5f) * tall + MathHelper.sin(t * .06f + arm * 2) * tall * .45f, middle.z + MathHelper.sin(a) * r * .9f), on);
	}

	/** Where a nozzle's stream meets the body. */
	Vector3f stream(int arm, float t) {
		Vector3f p = spray(arm, t);
		return new Vector3f(middle).lerp(p, wide * .6f / Math.max(1, p.distance(middle))).setComponent(1, p.y);
	}

	// ------------------------------------------------------------------ plates

	private int task(Mesh.Bone b, int group) {
		int[] n = of.get(b);
		return n == null ? -1 : n[group];
	}

	/** Under-layer, 0..1. */
	float drawn(float t) {
		return MathHelper.clamp(t / (DRAWN * ticks), 0, 1);
	}

	int placed(float t) {
		int n = 0;
		for (Task p : tasks) if (t >= p.touch) n++;
		return n;
	}

	/** The plates of one machine at one moment. */
	static Plates plates(GantryBlockEntity be, SuitType suit, float delta) {
		Stage stage = be.stage();
		SuitSlot focus = be.focus(delta);
		GantryPlan plan = focus == null ? null : of(suit, focus, be.ticksFor(focus));
		float t = focus == null ? 0 : be.built(focus, delta) * plan.ticks, scan = stage == Stage.CALIBRATION ? be.stageProgress(delta) : 1, apart = 1 - Track.Ease.SMOOTH.at(Track.ramp(.18f, .82f, scan));
		Map<Mesh.Bone, SuitSlot> slots = slots(suit);
		Matrix4f m = new Matrix4f(), drift = new Matrix4f();
		return new Plates() {
			@Override
			public Matrix4f at(Mesh.Bone b, int group) {
				if (slots.get(b) != focus || plan == null) return SEATED;
				int n = plan.task(b, group);
				if (n < 0) return SEATED;
				Task p = plan.tasks.get(n);
				if (t < p.grab) return null;
				if (t >= p.touch) return SEATED;
				float q = MathHelper.clamp((t - p.lift) / (p.touch - p.lift), 0, 1), size = .15f + .85f * Track.Ease.OUT.at(Track.ramp(p.grab, p.lift, t)), turn = (1 - Track.smooth(.15f, .72f, q)) * (p.arm % 2 == 0 ? 1 : -1);
				Vector3f d = plan.tip(p.arm, t, null).sub(p.seat).div(plan.k);
				return m.translation(d.x, -d.y, -d.z).translate(p.mid).rotateY(1.25f * turn).rotateX(.35f * turn).scale(size).translate(-p.mid.x, -p.mid.y, -p.mid.z);
			}

			@Override
			public float heat(Mesh.Bone b, int group) {
				if (slots.get(b) != focus || plan == null) return 0;
				int n = plan.task(b, group);
				if (n < 0) return 0;
				Task p = plan.tasks.get(n);
				if (t < p.touch) return MathHelper.lerp(MathHelper.clamp((t - p.grab) / (p.touch - p.grab), 0, 1), 1, .55f);
				float on = Track.smooth(p.touch, p.touch + 3, t), cool = Math.max(0, t - p.end);
				return MathHelper.lerp(on, .55f, .85f) * (float) Math.exp(-cool / 30);
			}

			@Override
			public float ghost(Mesh.Bone b, int group) {
				SuitSlot s = slots.get(b);
				if (s == null || be.built(s, delta) >= 1) return 0;
				if (s != focus || plan == null) return 1;
				int n = plan.task(b, group);
				if (n < 0) return 1.3f;
				Task p = plan.tasks.get(n);
				// the place a plate is on its way to blinks
				return t >= p.touch ? 0 : t < p.grab ? 1.4f : 2.1f + .9f * MathHelper.sin(t * .9f);
			}

			@Override
			public Matrix4f drift(Mesh.Bone b, int group) {
				if (apart <= .001f) return SEATED;                              // the plan of the suit comes together out of all its parts
				Mesh.Group g = b.groups[group];
				Vector3f d = new Vector3f(g.cx() + b.px, (g.cy() + b.py - 11) * .55f, g.cz() + b.pz);
				float late = MathHelper.clamp(apart * 1.5f - .5f * (1 - g.order()), 0, 1);
				return drift.translation(d.mul(1.5f * late * late * (3 - 2 * late)));
			}
		};
	}

	private static final Map<SuitType, Map<Mesh.Bone, SuitSlot>> SLOTS = new HashMap<>();

	private static Map<Mesh.Bone, SuitSlot> slots(SuitType suit) {
		Mesh mesh = Meshes.get(suit);
		Map<Mesh.Bone, SuitSlot> m = SLOTS.get(suit);
		if (m != null && m.containsKey(mesh.bones[0])) return m;
		Map<Mesh.Bone, SuitSlot> made = new java.util.IdentityHashMap<>();
		for (SuitSlot s : SuitSlot.VALUES) for (String name : SuitRig.bones(s)) if (mesh.has(name)) made.put(mesh.bone(name), s);
		SLOTS.put(suit, made);
		PLANS.clear();                                                          // these belonged to the old model
		return made;
	}
}
