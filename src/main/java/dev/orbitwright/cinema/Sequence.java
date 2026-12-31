package dev.orbitwright.cinema;

import dev.orbitwright.registry.ModSounds;
import dev.orbitwright.suit.Ability;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
import net.minecraft.sound.SoundEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The timetable of a suit-up, in ticks. The server equips each component at its {@code lock} and plays the cues; the client
 * moves machines, armour and player along the same times.
 */
public final class Sequence {
	/** How a suit's machinery behaves. */
	public enum Style { INDUSTRIAL, PRECISE, POWERED, SLEEK, CASE, HEAVY, HEAVY_OUT, CANOPY, PREHENSILE, RETURN, STEP_IN, STEP_OUT }

	/**
	 * @param arm    gantry arm that carries it, {@code second} helps with the chest (or -1)
	 * @param fetch  the arm starts for the hoist
	 * @param lift   claws closed, the component leaves the hoist
	 * @param arrive it is next to the body, the plates begin to change over
	 * @param lock   the last plate has snapped shut
	 */
	public record Step(SuitSlot slot, int arm, int second, int fetch, int lift, int arrive, int lock) { }

	/**
	 * One part that flies to its wearer by itself.
	 *
	 * @param half   0 the main piece of the slot, 1 mask, forearm or shin
	 * @param depart it comes into sight
	 */
	public record Flight(SuitSlot slot, int half, int depart, int arrive, int lock) { }

	/** @param slot where on the body it comes from, null for the whole place */
	public record Cue(int tick, SoundEvent sound, float volume, float pitch, @Nullable SuitSlot slot) { }

	public final Style style;
	/** the player stands in position */
	public final int ready;
	/** the reactor comes on */
	public final int finale;
	public final int end;
	public final List<Step> steps;
	public final List<Cue> cues = new ArrayList<>();
	/** only for suits that come in pieces */
	public List<Flight> flights = List.of();
	/** assembly line: the back frame is lowered from {@code frameFrom} on and sits at {@code frame}; -1 on machines without one */
	public int frameFrom = -1, frame = -1;
	private final Map<SuitSlot, Step> bySlot = new EnumMap<>(SuitSlot.class);

	private static final Map<Object, Sequence> ALL = new java.util.concurrent.ConcurrentHashMap<>();

	public static Sequence of(Deployment.Kind kind, SuitType suit) {
		Object key = kind == Deployment.Kind.GANTRY ? List.of(kind, suit) : kind;
		Sequence known = ALL.get(key);
		if (known != null) return known;
		Sequence made = switch (kind) {
			case CASE -> suitcase(0);
			case HAND_CASE -> suitcase(24);
			case FOLD -> fold();
			case HEAVY -> heavy();
			case HEAVY_OUT -> heavyOut();
			case CANOPY -> canopy();
			case PREHENSILE -> prehensile();
			case RETURN -> back();
			case STEP_IN -> stepIn();
			case STEP_OUT -> stepOut();
			case HEAVY_STAY -> heavyStay();
			case GANTRY -> gantry(suit);
		};
		ALL.put(key, made);
		return made;
	}

	/** Suits a gantry puts on with its arms. Nanotech needs no arms. */
	public static boolean mechanical(SuitType suit) {
		return !suit.has(Ability.NANOTECH);
	}

	private Sequence(Style style, int ready, int finale, int end, List<Step> steps) {
		this.style = style;
		this.ready = ready;
		this.finale = finale;
		this.end = end;
		this.steps = steps;
		for (Step s : steps) bySlot.put(s.slot, s);
	}

	public Step step(SuitSlot slot) {
		return bySlot.get(slot);
	}

	/** 0 before the plates begin to change over to the body, 1 when they are locked. */
	public float settle(SuitSlot slot, float t) {
		Step s = bySlot.get(slot);
		return Track.ramp(s.arrive, s.lock, t);
	}

	/** The same, but running on after the lock, so that the last plates can come to rest. */
	public float raw(SuitSlot slot, float t) {
		Step s = bySlot.get(slot);
		return Math.max(0, (t - s.arrive) / (s.lock - s.arrive));
	}

	private Sequence cue(int tick, SoundEvent sound, float volume, float pitch, @Nullable SuitSlot slot) {
		cues.add(new Cue(tick, sound, volume, pitch, slot));
		return this;
	}

	private Sequence sorted() {
		cues.sort(Comparator.comparingInt(Cue::tick));
		return this;
	}

	// ------------------------------------------------------------------ gantry

	private static Sequence gantry(SuitType suit) {
		Sequence s = switch (suit) {
			// one thing after the other, with pauses: a machine built from scrap
			case MK_1 -> new Sequence(Style.INDUSTRIAL, 30, 262, 298, List.of(
					new Step(SuitSlot.LEFT_LEG, 0, -1, 32, 42, 64, 80), new Step(SuitSlot.RIGHT_LEG, 1, -1, 56, 66, 88, 104), new Step(SuitSlot.CHEST, 2, 3, 98, 110, 138, 160),
					new Step(SuitSlot.LEFT_ARM, 0, -1, 150, 160, 180, 194), new Step(SuitSlot.RIGHT_ARM, 1, -1, 172, 182, 202, 216), new Step(SuitSlot.HELMET, 4, -1, 204, 216, 236, 248)));
			// The assembly line. Both halves of each leg wait on either side; cuffs strip the hoisted suit of its arms (fetch .. lift) and wind them onto those of the
			// wearer (arrive .. lock), a frame comes down on the back, breast and back plate close over it, the helmet waits above the head.
			case MK_2 -> new Sequence(Style.PRECISE, 28, 206, 238, List.of(
					new Step(SuitSlot.LEFT_LEG, 0, 5, 2, 6, 50, 66), new Step(SuitSlot.RIGHT_LEG, 1, 6, 2, 6, 58, 74), new Step(SuitSlot.LEFT_ARM, 2, -1, 28, 48, 76, 112),
					new Step(SuitSlot.RIGHT_ARM, 3, -1, 28, 48, 82, 118), new Step(SuitSlot.CHEST, 0, 1, 108, 114, 146, 166), new Step(SuitSlot.HELMET, 4, -1, 120, 126, 180, 192))).frame(90, 114);
			case MK_3 -> new Sequence(Style.POWERED, 26, 178, 210, List.of(
					new Step(SuitSlot.LEFT_LEG, 0, 5, 2, 6, 44, 58), new Step(SuitSlot.RIGHT_LEG, 1, 6, 2, 6, 48, 62), new Step(SuitSlot.LEFT_ARM, 2, -1, 26, 42, 64, 96),
					new Step(SuitSlot.RIGHT_ARM, 3, -1, 26, 42, 68, 100), new Step(SuitSlot.CHEST, 0, 1, 86, 92, 122, 140), new Step(SuitSlot.HELMET, 4, -1, 98, 104, 154, 165))).frame(70, 92);
			// everything overlaps
			default -> new Sequence(Style.SLEEK, 22, 132, 160, List.of(
					new Step(SuitSlot.LEFT_LEG, 0, 5, 2, 5, 34, 45), new Step(SuitSlot.RIGHT_LEG, 1, 6, 2, 5, 34, 45), new Step(SuitSlot.LEFT_ARM, 2, -1, 22, 33, 46, 70),
					new Step(SuitSlot.RIGHT_ARM, 3, -1, 22, 33, 46, 70), new Step(SuitSlot.CHEST, 0, 1, 60, 66, 90, 103), new Step(SuitSlot.HELMET, 4, -1, 70, 75, 113, 122))).frame(48, 66);
		};
		s.cue(1, ModSounds.POWER_UP, .7f, s.style == Style.INDUSTRIAL ? .6f : 1f, null).cue(4, ModSounds.RIG_HYDRAULIC, 1f, s.style == Style.INDUSTRIAL ? .8f : 1.05f, null);
		for (Step p : s.steps) {
			boolean big = p.slot == SuitSlot.CHEST || p.slot == SuitSlot.HELMET;
			float low = p.slot == SuitSlot.CHEST ? .85f : p.slot == SuitSlot.HELMET ? 1.12f : 1;
			switch (s.style) {
				case INDUSTRIAL -> {
					s.cue(p.fetch, ModSounds.RIG_HYDRAULIC, .8f, .85f * low, null).cue(p.lift - 2, ModSounds.RIG_CLAMP, .7f, 1.1f, null).cue(p.lift + 3, ModSounds.RIG_RATCHET, .9f, low, null)
							.cue(p.arrive, ModSounds.RIG_CLAMP, 1.1f, .72f * low, p.slot).cue(p.arrive + 5, ModSounds.RIG_HAMMER, 1f, low, p.slot).cue(p.arrive + 10, ModSounds.RIG_HAMMER, 1f, .94f * low, p.slot);
					if (p.slot == SuitSlot.CHEST) s.cue(p.arrive + 15, ModSounds.RIG_HAMMER, 1f, .9f, p.slot);
					s.cue(p.lock, ModSounds.RIG_WRENCH, .8f, low, p.slot);
					if (big) s.cue(p.lock + 4, ModSounds.RIG_STEAM, .9f, 1f, p.slot);
				}
				default -> line(s, p, low);
			}
		}
		if (s.frame >= 0) s.cue(s.frameFrom + 2, ModSounds.ARM_REACH, .7f, .85f, null).cue(s.frame - 1, ModSounds.FRAME_DOCK, 1.1f, s.style == Style.SLEEK ? 1.1f : 1, null).cue(s.frame + 7, ModSounds.RIG_LATCH, .5f, 1.2f, null);
		if (s.style == Style.INDUSTRIAL) {
			s.cue(s.finale - 9, ModSounds.FACEPLATE, 1f, .7f, SuitSlot.HELMET).cue(s.finale, ModSounds.SUIT_BOOT_OLD, 1.2f, 1f, SuitSlot.CHEST).cue(s.finale + 14, ModSounds.RIG_STEAM, 1f, .85f, SuitSlot.CHEST);
		} else {
			s.cue(s.finale - 7, ModSounds.FACEPLATE, 1f, s.style == Style.PRECISE ? .9f : 1f, SuitSlot.HELMET)
					.cue(s.finale, ModSounds.SUIT_BOOT, 1.1f, s.style == Style.PRECISE ? .92f : s.style == Style.POWERED ? 1f : 1.1f, SuitSlot.CHEST);
		}
		return s.sorted();
	}

	private Sequence frame(int from, int at) {
		frameFrom = from;
		frame = at;
		return this;
	}

	/** What the assembly line sounds like: few, different noises. Both sides work together, so only one of them is heard where they do the same. */
	private static void line(Sequence s, Step p, float low) {
		boolean left = p.slot == SuitSlot.LEFT_ARM || p.slot == SuitSlot.LEFT_LEG;
		float size = s.style == Style.PRECISE ? .95f : s.style == Style.SLEEK ? 1.12f : 1;
		switch (p.slot) {
			case LEFT_LEG, RIGHT_LEG -> {
				if (left) s.cue(p.fetch + 5, ModSounds.ARM_SWING, .8f, .95f * size, null).cue(p.arrive - 13, ModSounds.ARM_REACH, .7f, size, null);
				s.cue(p.arrive, ModSounds.PLATE_SHUT, left ? 1 : .8f, (left ? .92f : 1.02f) * size, p.slot);
				if (!left || s.style != Style.SLEEK) s.cue(p.arrive + 6, ModSounds.BOLT_GUN, .6f, (left ? .96f : 1.06f) * size, p.slot);
			}
			case LEFT_ARM, RIGHT_ARM -> {
				if (left) s.cue(p.fetch - 4, ModSounds.ARM_SWING, .6f, 1.1f * size, null).cue(p.lift + 6, ModSounds.ARM_REACH, .7f, 1.1f * size, null).cue(p.arrive - 3, ModSounds.RING_SPIN, 1, size, p.slot);
				s.cue(p.lock, ModSounds.RIG_LATCH, .9f, (left ? 1 : 1.12f) * size, p.slot);
			}
			case CHEST -> s.cue(p.lift, ModSounds.ARM_SWING, .7f, .9f * size, null).cue(p.arrive - 12, ModSounds.ARM_REACH, .6f, .9f * size, null).cue(p.arrive, ModSounds.PLATE_SHUT, 1.2f, .74f * size, p.slot)
					.cue(p.arrive + 7, ModSounds.BOLT_GUN, .8f, .9f * size, p.slot).cue(p.lock, ModSounds.RIG_CLAMP, .9f, .9f * size, p.slot);
			default -> s.cue(p.arrive - 12, ModSounds.ARM_REACH, .5f, 1.2f * size, null).cue(p.arrive, ModSounds.PLATE_SHUT, .8f, 1.25f * size, p.slot).cue(p.lock, ModSounds.RIG_LATCH, .7f, 1.2f * size, p.slot);
		}
	}

	// ------------------------------------------------------------------ MK 5

	/** Case at the ground: turn 0, bend 8, grab {@link #GRAB}, lift, latches, open {@link #OPEN}. With the case in hand it starts at the lift. */
	public static final int GRAB = 24, OPEN = 52;

	private static Sequence suitcase(int skip) {
		Sequence s = new Sequence(Style.CASE, Math.max(1, 8 - skip), 156 - skip, 184 - skip, List.of(
				step(SuitSlot.CHEST, 60, 86, skip), step(SuitSlot.LEFT_ARM, 78, 106, skip), step(SuitSlot.RIGHT_ARM, 80, 108, skip), step(SuitSlot.LEFT_LEG, 94, 122, skip), step(SuitSlot.RIGHT_LEG, 96, 124, skip),
				step(SuitSlot.HELMET, 126, 144, skip)));
		if (skip == 0) s.cue(GRAB - 1, ModSounds.CASE_LATCH, .7f, .7f, null);
		s.cue(26 - Math.min(25, skip), ModSounds.CASE_SET, .5f, 1.4f, null).cue(45 - skip, ModSounds.CASE_LATCH, 1f, 1f, SuitSlot.CHEST).cue(48 - skip, ModSounds.CASE_LATCH, 1f, 1.1f, SuitSlot.CHEST)
				.cue(OPEN - skip, ModSounds.RIG_HYDRAULIC, .7f, 1.5f, SuitSlot.CHEST).cue(60 - skip, ModSounds.RIG_UNFOLD, 1f, .85f, SuitSlot.CHEST).cue(86 - skip, ModSounds.RIG_CLAMP, .9f, 1.1f, SuitSlot.CHEST)
				.cue(78 - skip, ModSounds.RIG_UNFOLD, .9f, 1f, SuitSlot.LEFT_ARM).cue(107 - skip, ModSounds.RIG_LATCH, 1f, 1f, SuitSlot.RIGHT_ARM).cue(94 - skip, ModSounds.RIG_UNFOLD, .9f, .92f, SuitSlot.LEFT_LEG)
				.cue(123 - skip, ModSounds.RIG_CLAMP, .9f, 1.2f, SuitSlot.LEFT_LEG).cue(126 - skip, ModSounds.RIG_WHIR, .9f, 1f, SuitSlot.HELMET).cue(149 - skip, ModSounds.FACEPLATE, 1f, 1f, SuitSlot.HELMET)
				.cue(156 - skip, ModSounds.SUIT_BOOT, 1.1f, 1.05f, SuitSlot.CHEST);
		return s.sorted();
	}

	private static Step step(SuitSlot slot, int from, int to, int skip) {
		return new Step(slot, -1, -1, from - skip, from - skip, from - skip, to - skip);
	}

	/** The way back is the suit-up played in reverse, {@link #FOLD_RATE} times as fast. */
	public static final float FOLD_RATE = 1.7f;

	private static Sequence fold() {
		int end = Math.round(144 / FOLD_RATE);
		return new Sequence(Style.CASE, 1, end - 2, end, suitcase(24).steps).cue(1, ModSounds.POWER_DOWN, .7f, 1.4f, SuitSlot.CHEST).cue(4, ModSounds.FACEPLATE, .9f, 1.1f, SuitSlot.HELMET)
				.cue(10, ModSounds.RIG_UNFOLD, 1f, 1.1f, SuitSlot.CHEST).cue(28, ModSounds.RIG_UNFOLD, 1f, 1f, SuitSlot.CHEST).cue(46, ModSounds.RIG_UNFOLD, 1f, .9f, SuitSlot.CHEST)
				.cue(end - 14, ModSounds.CASE_LATCH, 1f, 1f, SuitSlot.CHEST).cue(end - 11, ModSounds.CASE_LATCH, 1f, .9f, SuitSlot.CHEST).sorted();
	}

	// ------------------------------------------------------------------ Mammoth

	/** Mammoth: {@link #TURN} the pilot turns their back to it, {@link #HOP} jumps up into the seat, {@link #SEATED} is in it; {@link #RISE} it stands up. */
	public static final int TURN = 20, HOP = 32, SEATED = 48, RISE = 126;

	private static Sequence heavy() {
		Sequence s = new Sequence(Style.HEAVY, 20, 122, 176, List.of(
				new Step(SuitSlot.LEFT_LEG, -1, -1, 46, 46, 50, 60), new Step(SuitSlot.RIGHT_LEG, -1, -1, 50, 50, 54, 64), new Step(SuitSlot.CHEST, -1, -1, 58, 58, 62, 84),
				new Step(SuitSlot.LEFT_ARM, -1, -1, 80, 80, 84, 94), new Step(SuitSlot.RIGHT_ARM, -1, -1, 86, 86, 90, 100), new Step(SuitSlot.HELMET, -1, -1, 96, 96, 100, 112)));
		return s.cue(2, ModSounds.RIG_HYDRAULIC, 1.2f, .55f, null).cue(8, ModSounds.POD_OPEN, .7f, 1.2f, null).cue(20, ModSounds.RIG_CLAMP, .9f, .5f, null).cue(HOP, ModSounds.RIG_STEAM, .7f, 1.2f, null).cue(SEATED, ModSounds.RIG_CLAMP, 1f, .8f, null)
				.cue(52, ModSounds.RIG_HYDRAULIC, 1f, .8f, SuitSlot.LEFT_LEG).cue(60, ModSounds.RIG_CLAMP, 1.3f, .6f, SuitSlot.LEFT_LEG).cue(64, ModSounds.RIG_CLAMP, 1.3f, .64f, SuitSlot.RIGHT_LEG)
				.cue(64, ModSounds.RIG_UNFOLD, 1.2f, .6f, SuitSlot.CHEST).cue(72, ModSounds.RIG_HYDRAULIC, 1.2f, .6f, SuitSlot.CHEST).cue(83, ModSounds.RIG_CLAMP, 1.6f, .48f, SuitSlot.CHEST).cue(84, ModSounds.RIG_UNFOLD, 1f, .7f, SuitSlot.LEFT_ARM).cue(94, ModSounds.RIG_CLAMP, 1.3f, .62f, SuitSlot.LEFT_ARM)
				.cue(100, ModSounds.RIG_CLAMP, 1.3f, .66f, SuitSlot.RIGHT_ARM).cue(101, ModSounds.RIG_WHIR, 1f, .6f, SuitSlot.HELMET).cue(111, ModSounds.RIG_CLAMP, 1.3f, .75f, SuitSlot.HELMET).cue(116, ModSounds.FACEPLATE, 1.3f, .65f, SuitSlot.HELMET).cue(122, ModSounds.SUIT_BOOT, 1.4f, .72f, SuitSlot.CHEST)
				.cue(RISE + 1, ModSounds.RIG_HYDRAULIC, 1.4f, .5f, null).cue(RISE + 18, ModSounds.HEAVY_STEP, 1.4f, .75f, null).cue(159, ModSounds.HEAVY_STEP, 1.3f, 1.15f, SuitSlot.CHEST).sorted();
	}

	/** The way out: it opens, the pilot jumps down in front of it, turns round and sees it leave. */
	public static final int OUT = 46, GONE = 106;

	private static Sequence heavyOut() {
		return new Sequence(Style.HEAVY_OUT, 1, OUT - 2, GONE, heavy().steps).cue(1, ModSounds.POWER_DOWN, 1f, .7f, null).cue(2, ModSounds.RIG_HYDRAULIC, 1.2f, .55f, null).cue(4, ModSounds.FACEPLATE, 1.2f, .7f, null).cue(8, ModSounds.POD_OPEN, .9f, 1.1f, null)
				.cue(22, ModSounds.RIG_STEAM, .8f, 1.1f, null).sorted();
	}

	/** The same, but the machine closes again and waits. */
	private static Sequence heavyStay() {
		return new Sequence(Style.HEAVY_OUT, 1, OUT - 2, OUT + 28, heavy().steps).cue(1, ModSounds.POWER_DOWN, 1f, .7f, null).cue(2, ModSounds.RIG_HYDRAULIC, 1.2f, .55f, null).cue(4, ModSounds.FACEPLATE, 1.2f, .7f, null).cue(8, ModSounds.POD_OPEN, .9f, 1.1f, null)
				.cue(22, ModSounds.RIG_STEAM, .8f, 1.1f, null).cue(OUT, ModSounds.RIG_HYDRAULIC, 1f, .7f, null).sorted();
	}

	// ------------------------------------------------------------------ a suit that is left standing

	/** Both ways follow the timetable of the canopy: forwards from the moment it stands, or backwards from the moment it is on. */
	private static final float IN_RATE = 1.25f, OUT_RATE = 1.2f, LEAD = 10, WORN = 136;

	/** Moment of the canopy timetable at tick {@code t} of stepping in. */
	public static float inTime(float t) {
		return Math.max(STAND, STAND - LEAD + t * IN_RATE);
	}

	public static float outTime(float t) {
		return Math.max(STAND, WORN - t * OUT_RATE);
	}

	/** ... and the other way round. */
	public static int inTick(float r) {
		return Math.round((r - STAND + LEAD) / IN_RATE);
	}

	public static int outTick(float r) {
		return Math.round((WORN - r) / OUT_RATE);
	}

	private static Sequence stepIn() {
		Sequence there = of(Deployment.Kind.CANOPY, SuitType.MK_3);
		Sequence s = new Sequence(Style.STEP_IN, inTick(INSIDE - 4), inTick(there.finale), inTick(there.end), there.steps.stream().map(p -> new Step(p.slot, -1, -1, inTick(p.arrive), inTick(p.arrive), inTick(p.arrive), inTick(p.lock))).toList());
		for (Cue c : there.cues) if (c.tick > STAND) s.cue(inTick(c.tick), c.sound, c.volume, c.pitch, c.slot);
		return s.sorted();
	}

	private static Sequence stepOut() {
		Sequence there = of(Deployment.Kind.CANOPY, SuitType.MK_3);
		return new Sequence(Style.STEP_OUT, 1, outTick(OPENED), outTick(STAND) + 8, there.steps).cue(1, ModSounds.POWER_DOWN, .6f, 1.2f, SuitSlot.CHEST).cue(outTick(131), ModSounds.FACEPLATE, 1f, 1.1f, SuitSlot.HELMET)
				.cue(outTick(120), ModSounds.RIG_UNFOLD, 1f, .95f, SuitSlot.CHEST).cue(outTick(112), ModSounds.RIG_HYDRAULIC, .7f, 1.35f, SuitSlot.CHEST).cue(outTick(79), ModSounds.RIG_UNFOLD, 1f, 1.1f, null).cue(outTick(69), ModSounds.FACEPLATE, .8f, .95f, null).cue(outTick(66), ModSounds.PLATE_SHUT, .9f, 1f, null).sorted();
	}

	// ------------------------------------------------------------------ called by voice

	/** Canopy: the suit touches down, stands up, is open; the wearer has walked in; it shuts. */
	public static final int TOUCH = 44, STAND = 62, OPENED = 80, INSIDE = 102;

	private static Sequence canopy() {
		return new Sequence(Style.CANOPY, INSIDE - 4, 134, 164, List.of(
				step(SuitSlot.LEFT_LEG, INSIDE, 112, 0), step(SuitSlot.RIGHT_LEG, INSIDE + 2, 114, 0), step(SuitSlot.CHEST, INSIDE + 4, 118, 0), step(SuitSlot.LEFT_ARM, INSIDE + 5, 120, 0), step(SuitSlot.RIGHT_ARM, INSIDE + 6, 121, 0),
				step(SuitSlot.HELMET, INSIDE + 10, 125, 0)))
				.cue(12, ModSounds.THRUSTER_START, 1.2f, .9f, null).cue(TOUCH - 14, ModSounds.THRUSTER_START, 1f, 1.2f, null).cue(TOUCH, ModSounds.HEAVY_STEP, 1.2f, 1.35f, null).cue(TOUCH + 8, ModSounds.RIG_WHIR, .7f, 1.1f, null)
				.cue(STAND + 2, ModSounds.RIG_LATCH, .9f, .9f, null).cue(STAND + 4, ModSounds.RIG_UNFOLD, 1f, .9f, null).cue(STAND + 9, ModSounds.RIG_HYDRAULIC, .8f, 1.3f, null)
				.cue(INSIDE, ModSounds.RIG_UNFOLD, 1f, 1.05f, SuitSlot.CHEST).cue(112, ModSounds.RIG_CLAMP, .9f, 1.2f, SuitSlot.LEFT_LEG).cue(117, ModSounds.RIG_CLAMP, 1f, 1f, SuitSlot.CHEST).cue(121, ModSounds.RIG_LATCH, .9f, 1.1f, SuitSlot.RIGHT_ARM).cue(125, ModSounds.RIG_LATCH, .9f, 1.2f, SuitSlot.HELMET)
				.cue(128, ModSounds.FACEPLATE, 1f, 1f, SuitSlot.HELMET).cue(134, ModSounds.SUIT_BOOT, 1.1f, 1.05f, SuitSlot.CHEST).sorted();
	}

	/** Going home is the arrival played backwards, faster, from this moment on. */
	public static final float BACK_FROM = 150, BACK_RATE = 1.7f;

	private static Sequence back() {
		Sequence there = of(Deployment.Kind.PREHENSILE, SuitType.MK_3), s = new Sequence(Style.RETURN, 1, 1, (int) (BACK_FROM / BACK_RATE) + 4, there.steps);
		s.cue(1, ModSounds.POWER_DOWN, .9f, 1f, null);
		for (Flight f : there.flights) s.cue(Math.max(2, (int) ((BACK_FROM - f.lock) / BACK_RATE)), ModSounds.RIG_LATCH, .9f, 1.1f, f.slot).cue(Math.max(3, (int) ((BACK_FROM - f.arrive) / BACK_RATE)), ModSounds.THRUSTER_START, .55f, 1.4f, f.slot);
		return s.sorted();
	}

	private static Sequence prehensile() {
		List<Flight> f = List.of(new Flight(SuitSlot.RIGHT_ARM, 1, 6, 30, 41), new Flight(SuitSlot.LEFT_ARM, 1, 14, 41, 52), new Flight(SuitSlot.RIGHT_LEG, 1, 24, 53, 63), new Flight(SuitSlot.RIGHT_LEG, 0, 30, 60, 70),
				new Flight(SuitSlot.CHEST, 0, 34, 71, 88), new Flight(SuitSlot.LEFT_ARM, 0, 46, 84, 94), new Flight(SuitSlot.RIGHT_ARM, 0, 50, 89, 99), new Flight(SuitSlot.LEFT_LEG, 1, 56, 98, 108), new Flight(SuitSlot.LEFT_LEG, 0, 60, 104, 114),
				new Flight(SuitSlot.HELMET, 0, 72, 117, 128), new Flight(SuitSlot.HELMET, 1, 84, 138, 146));
		List<Step> steps = new ArrayList<>();
		for (SuitSlot s : new SuitSlot[]{SuitSlot.RIGHT_LEG, SuitSlot.CHEST, SuitSlot.LEFT_ARM, SuitSlot.RIGHT_ARM, SuitSlot.LEFT_LEG, SuitSlot.HELMET}) {
			int from = 999, to = 0;
			for (Flight p : f) if (p.slot == s) {
				from = Math.min(from, p.arrive);
				to = Math.max(to, p.half == 1 && s == SuitSlot.HELMET ? 0 : p.lock);
			}
			steps.add(new Step(s, -1, -1, from, from, from, to));
		}
		Sequence s = new Sequence(Style.PREHENSILE, 12, 152, 184, steps);
		s.flights = f;
		for (Flight p : f) {
			boolean chest = p.slot == SuitSlot.CHEST, mask = p.slot == SuitSlot.HELMET && p.half == 1;
			s.cue(Math.max(1, p.arrive - 9), ModSounds.THRUSTER_START, .55f, chest ? 1.1f : 1.5f + p.half * .2f, p.slot).cue(p.arrive, chest ? ModSounds.RIG_CLAMP : ModSounds.EQUIP, chest ? 1.4f : 1f, chest ? .7f : 1.05f + p.half * .12f, p.slot);
			if (!mask) s.cue(p.arrive + 3, ModSounds.RIG_UNFOLD, .7f, chest ? .95f : 1.25f, p.slot).cue(p.lock, ModSounds.RIG_LATCH, 1f, chest ? .9f : 1.15f, p.slot);
		}
		return s.cue(145, ModSounds.FACEPLATE, 1.1f, 1f, SuitSlot.HELMET).cue(152, ModSounds.SUIT_BOOT, 1.1f, 1.05f, SuitSlot.CHEST).sorted();
	}
}
