package dev.orbitwright.client.cinema;

import dev.orbitwright.cinema.Sequence;
import dev.orbitwright.cinema.Track;
import dev.orbitwright.cinema.Track.Ease;
import dev.orbitwright.suit.SuitSlot;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * What the wearer's body does while a suit goes on, what an empty suit or machine does by itself, and where the camera looks from,
 * as keyframes. Every setter changes one part of the current posture; {@link #at} turns the posture into a key.
 */
final class Choreo {
	static final int HEAD = 0, LOOK = 3, LEAN = 4, TWIST = 5, SWAY = 6, RIGHT = 7, LEFT = 10, RIGHT_LEG = 13, LEFT_LEG = 16, DROP = 19, SHIFT = 20, ELBOW = 21, KNEE = 23, SQUAT = 25, SIZE = 26;
	/** camera: angle around the wearer (0 = from the front, positive = their left), pitch, distance, height of the target, target moved to the right of the picture */
	static final int ANGLE = 0, PITCH = 1, DISTANCE = 2, HEIGHT = 3, SIDE = 4, CAMERA = 5;

	/** @param machine the empty suit or the Mammoth; null when nothing moves by itself */
	record Script(Track body, Track camera, Track machine) { }

	private static final Map<Sequence, Script> SCRIPTS = new ConcurrentHashMap<>();

	static Script of(Sequence s) {
		Script known = SCRIPTS.get(s);
		if (known != null) return known;
		// not computeIfAbsent: some of these begin or end like another one and ask for it, which a map does not allow meanwhile
		SCRIPTS.put(s, known = write(s));
		return known;
	}

	private static Script write(Sequence k) {
		return switch (k.style) {
			case CASE -> suitcase();
			case HEAVY -> heavy(k);
			case HEAVY_OUT -> k.end < Sequence.GONE ? heavyStay(k) : heavyOut(k);
			case CANOPY -> canopy(k);
			case PREHENSILE -> prehensile(k);
			case RETURN -> back(k);
			case STEP_IN -> stepIn(k);
			case STEP_OUT -> stepOut(k);
			default -> k.frame >= 0 ? line(k) : gantry(k);
		};
	}

	/** as far as an arm in armour can be raised before its shoulder plate touches the cheek */
	private static final float SHOULDER = .84f;

	private final Track track = new Track();
	private final float[] v = new float[SIZE];
	private float time = -1;

	private Choreo head(float pitch, float yaw, float roll) {
		return set(HEAD, pitch, yaw, roll);
	}

	/** how much the head follows where the player really looks */
	private Choreo look(float k) {
		return set(LOOK, k);
	}

	/** forward around the hips, turn to the right, tilt to the right */
	private Choreo torso(float lean, float twist, float sway) {
		return set(LEAN, lean, twist, sway);
	}

	private Choreo right(float pitch, float yaw, float roll) {
		return set(RIGHT, pitch, yaw, roll);
	}

	private Choreo left(float pitch, float yaw, float roll) {
		return set(LEFT, pitch, -yaw, -roll);
	}

	/** both the same, roll moves them away from the body */
	private Choreo arms(float pitch, float yaw, float roll) {
		return right(pitch, yaw, roll).left(pitch, yaw, roll);
	}

	/** only seen where armour hides the limb of the player */
	private Choreo elbows(float right, float left) {
		return set(ELBOW, right, left);
	}

	private Choreo knees(float right, float left) {
		return set(KNEE, right, left);
	}

	private Choreo legs(float right, float left, float apart) {
		set(RIGHT_LEG, right, 0, apart);
		set(LEFT_LEG, left, 0, -apart);
		return set(DROP, 12 * (1 - (float) Math.cos(Math.max(Math.abs(right), Math.abs(left)))));
	}

	/** hips lower than the legs alone would have it */
	private Choreo drop(float d) {
		return set(DROP, d);
	}

	private Choreo squat(float d) {
		return set(SQUAT, d);
	}

	/** One knee and one fist on the ground. */
	private Choreo kneel() {
		return torso(.78f, .16f, 0).head(-.18f, 0, 0).right(-.12f, 0, .10f).left(.95f, .1f, .62f).elbows(.1f, .5f).legs(.06f, -1.42f, .10f).knees(1.46f, 1.42f).drop(5.7f);
	}

	private Choreo set(int at, float... values) {
		System.arraycopy(values, 0, v, at, values.length);
		return this;
	}

	private Choreo at(float t, Ease ease) {
		time = Math.max(t, time + .5f);
		track.key(time, ease, v);
		return this;
	}

	// ------------------------------------------------------------------ camera

	/** Shots with hard cuts between them; within each the camera keeps drifting. */
	private static final class Shots {
		final Track track = new Track();
		private float end = -1;

		/** @param v angle, pitch, distance, height, side at the start and again at the end */
		Shots shot(float to, Ease ease, float... v) {
			float from = Math.max(0, end + .02f);
			if (to < from + 3) return this;
			track.key(from, Ease.LINEAR, java.util.Arrays.copyOfRange(v, 0, CAMERA)).key(to, ease, java.util.Arrays.copyOfRange(v, CAMERA, 2 * CAMERA));
			end = to;
			return this;
		}

		/** goes on from the last picture instead of cutting */
		Shots move(float to, Ease ease, float... v) {
			track.key(Math.max(to, end + 1), ease, v);
			end = Math.max(to, end + 1);
			return this;
		}
	}

	// ------------------------------------------------------------------ gantry

	private static Script gantry(Sequence s) {
		boolean crude = s.style == Sequence.Style.INDUSTRIAL;
		Ease move = crude ? Ease.BACK : Ease.SMOOTH;
		Choreo c = new Choreo();
		c.look(1).arms(-.08f, 0, .16f).legs(0, 0, .03f).at(0, Ease.LINEAR);
		c.arms(-.10f, 0, .30f).torso(.02f, 0, 0).at(s.ready * .6f, Ease.SMOOTH);
		c.arms(-.22f, 0, .66f).torso(0, 0, 0).legs(0, 0, .12f).at(s.ready + 2, Ease.BACK);
		List<Sequence.Step> steps = new ArrayList<>(s.steps);
		steps.sort(Comparator.comparingInt(Sequence.Step::arrive));
		Shots cam = new Shots();
		int plated = steps.stream().filter(p -> p.slot().isArm()).mapToInt(Sequence.Step::arrive).min().orElse(0);
		cam.shot(steps.getFirst().arrive() - 5, Ease.SMOOTH, 46, 16, 5.6f, 1.5f, 0, 20, 3, 3.6f, 1.0f, 0);
		for (int i = 0; i < steps.size(); i++) {
			Sequence.Step p = steps.get(i);
			boolean pair = steps.stream().anyMatch(o -> o != p && o.slot().isLeg() == p.slot().isLeg() && o.slot().isArm() == p.slot().isArm() && (p.slot().isLeg() || p.slot().isArm()) && Math.abs(o.arrive() - p.arrive()) < 8);
			boolean second = i > 0 && pair && Math.abs(steps.get(i - 1).arrive() - p.arrive()) < 8;
			float side = p.slot() == SuitSlot.LEFT_ARM || p.slot() == SuitSlot.LEFT_LEG ? -1 : 1;
			if (second) continue;
			float turn = pair ? 0 : side, until = p.lock() + (pair ? 7 : 2);
			for (Sequence.Step n : steps) if (n.arrive() > p.arrive() + 8) {
				until = Math.min(until, n.arrive() - 4);                        // in time for the next one
				break;
			}
			// before it arrives the body makes room for it, when it arrives the body gives way, when it is on the body tries it
			if (p.slot().isLeg()) {
				c.head(.56f, turn * .24f, 0).torso(.07f, turn * .03f, 0).arms(-.30f, 0, .96f).look(.3f).at(p.arrive() - 7, move);
				c.torso(.02f, -turn * .05f, 0).legs(turn > 0 ? -.10f : 0, turn < 0 ? -.10f : 0, .13f).at(p.arrive() + 2, Ease.OUT);
				c.legs(0, 0, .13f).torso(.05f, 0, 0).at(p.lock() + 1, Ease.BACK);
			} else if (p.slot().isArm()) {
				c.head(.18f, turn * .42f, 0).torso(-.02f, turn * .10f, 0).arms(-.46f, 0, .98f).look(.3f).at(p.arrive() - 7, move);
				c.torso(.02f, -turn * .06f, 0).arms(-.36f, 0, SHOULDER).at(p.arrive() + 3, Ease.OUT);
				c.arms(-.52f, 0, SHOULDER).torso(0, turn * .06f, 0).at(p.lock() - 1, Ease.SMOOTH);
				float r = turn >= 0 ? 1 : 0, l = turn <= 0 ? 1 : 0;       // turns the armoured hand over and makes a fist
				c.right(-.95f * r - .3f * (1 - r), -.1f * r, .34f * r + .7f * (1 - r)).left(-.95f * l - .3f * (1 - l), -.1f * l, .34f * l + .7f * (1 - l)).elbows(.85f * r, .85f * l).head(.30f, turn * .34f, 0).at(p.lock() + 8, Ease.BACK);
			} else if (p.slot() == SuitSlot.CHEST) {
				c.head(-.06f, 0, 0).torso(-.09f, 0, 0).arms(-.30f, 0, plated < p.arrive() ? SHOULDER : 1.30f).elbows(0, 0).look(.35f).at(p.arrive() - 7, move);
				c.torso(.08f, 0, 0).head(.16f, 0, 0).at(p.arrive() + 3, Ease.OUT);
				c.torso(-.10f, 0, 0).head(-.10f, 0, 0).at(p.lock(), Ease.SMOOTH);
				c.torso(0, 0, 0).head(.10f, 0, 0).arms(-.26f, 0, plated < p.arrive() ? .74f : .92f).at(p.lock() + 7, Ease.BACK);
			} else {
				c.head(-.10f, 0, 0).torso(0, 0, 0).arms(-.12f, 0, .52f).elbows(.12f, .12f).look(.2f).at(p.arrive() - 7, move);
				c.head(.10f, 0, 0).at(p.arrive() + 3, Ease.OUT);
				c.head(0, 0, 0).at(p.lock(), Ease.BACK);
			}
			if (p.slot().isLeg()) cam.shot(until, Ease.SMOOTH, turn * 26 + (pair ? 24 : 0), 9, 2.35f, .42f, turn * -.15f, turn * 10 + (pair ? 6 : 0), 2, 1.9f, .60f, turn * -.1f);
			else if (p.slot().isArm()) cam.shot(until + 5, Ease.SMOOTH, turn * 30 + (pair ? -20 : 0), 12, 2.5f, 1.25f, turn * -.42f, turn * 14 + (pair ? 4 : 0), 4, 2.0f, 1.28f, turn * -.30f);
			else if (p.slot() == SuitSlot.CHEST) cam.shot(until + 3, Ease.SMOOTH, -26, 6, 2.8f, 1.15f, 0, -6, 0, 2.0f, 1.25f, 0);
			else cam.shot(until, Ease.SMOOTH, 36, 5, 1.9f, 1.62f, 0, 14, 0, 1.5f, 1.64f, 0);
		}
		finale(s, c, cam);
		return new Script(c.track, cam.track, null);
	}

	/** The mask closes, the reactor comes on, and each generation tries itself out in its own way. */
	private static void finale(Sequence s, Choreo c, Shots cam) {
		float f = s.finale;
		cam.shot(f + 4, Ease.SMOOTH, 9, 0, 1.55f, 1.64f, 0, 0, 0, 1.18f, 1.65f, 0);
		switch (s.style) {
			case INDUSTRIAL -> {                                 // the weight comes down on the shoulders, then the thing holds itself up
				c.torso(.34f, 0, 0).head(.42f, 0, 0).arms(.18f, 0, .28f).elbows(0, 0).legs(.12f, -.12f, .12f).look(0).at(f - 3, Ease.IN);
				c.torso(.30f, 0, .05f).at(f + 5, Ease.LINEAR);
				c.torso(-.05f, 0, 0).head(-.06f, 0, 0).arms(-.62f, 0, .42f).elbows(1.0f, 1.0f).legs(0, 0, .15f).at(f + 18, Ease.BACK);
			}
			case PRECISE -> {                                    // tries the right hand
				c.torso(.02f, 0, 0).head(.28f, .30f, 0).right(-.98f, -.16f, .10f).left(-.06f, 0, .22f).elbows(.95f, .1f).look(0).at(f + 6, Ease.SMOOTH);
				c.right(-1.12f, -.26f, .02f).elbows(.55f, .1f).at(f + 14, Ease.SMOOTH);
				c.right(-1.52f, -.06f, 0).elbows(0, .15f).head(0, .12f, 0).torso(-.05f, .10f, 0).at(f + 20, Ease.BACK);
			}
			case POWERED -> {
				c.torso(.13f, 0, 0).head(.36f, 0, 0).arms(-.72f, .34f, .16f).elbows(1.35f, 1.35f).look(0).at(f - 1, Ease.SMOOTH);
				c.torso(-.10f, 0, 0).head(-.10f, 0, 0).arms(.26f, 0, .52f).elbows(.45f, .45f).legs(0, 0, .16f).at(f + 9, Ease.BACK);
			}
			default -> {                                         // head down, reactor, head up, palms towards the floor
				c.torso(.09f, 0, 0).head(.50f, 0, 0).arms(-.1f, 0, .22f).elbows(.3f, .3f).look(0).at(f - 3, Ease.SMOOTH);
				c.torso(-.07f, 0, 0).head(-.06f, 0, 0).arms(-.02f, 0, .62f).elbows(.25f, .25f).at(f + 9, Ease.BACK);
			}
		}
		c.at(f + 22, Ease.LINEAR);
		c.torso(0, 0, 0).head(0, 0, 0).arms(-.02f, 0, .14f).elbows(0, 0).legs(0, 0, .05f).look(1).at(s.end - 2, Ease.SMOOTH);
		cam.shot(s.end, Ease.OUT, 20, -9, 2.7f, 1.05f, 0, -8, 1, 4.0f, 1.15f, 0);
	}

	/** arms stretched out to the sides, so that the machines can get at them */
	private static final float WIDE = 1.46f;

	/** The assembly line: boots, cuffs along both arms, the frame on the back, breast and back plate, the helmet from above. */
	private static Script line(Sequence s) {
		Sequence.Step left = s.step(SuitSlot.LEFT_LEG), right = s.step(SuitSlot.RIGHT_LEG), hand = s.step(SuitSlot.LEFT_ARM), other = s.step(SuitSlot.RIGHT_ARM), chest = s.step(SuitSlot.CHEST), helmet = s.step(SuitSlot.HELMET);
		float run = s.frame - hand.arrive(), done = other.lock();
		Choreo c = new Choreo();
		c.look(1).arms(-.08f, 0, .16f).legs(0, 0, .03f).at(0, Ease.LINEAR);
		c.look(.4f).head(-.22f, 0, 0).arms(-.10f, 0, .30f).at(s.ready * .65f, Ease.SMOOTH);                     // sees it go up
		c.look(.2f).head(.12f, 0, 0).torso(.02f, 0, 0).arms(-.12f, 0, .95f).legs(0, 0, .12f).at(s.ready + 1, Ease.SMOOTH);
		c.head(.52f, -.22f, 0).torso(.05f, -.03f, 0).arms(-.03f, 0, WIDE).at(left.arrive() - 3, Ease.SMOOTH);
		c.torso(-.02f, -.06f, 0).at(left.arrive() + 2, Ease.OUT);
		c.head(.52f, .22f, 0).torso(-.02f, .06f, 0).at(right.arrive() + 3, Ease.OUT);
		c.head(.10f, .72f, 0).torso(0, .03f, 0).at(hand.arrive() - 1, Ease.SMOOTH);                            // looks at one hand ...
		c.head(.12f, .80f, 0).at(hand.arrive() + run * .36f, Ease.LINEAR);
		c.head(.10f, -.74f, 0).torso(0, -.03f, 0).at(hand.arrive() + run * .60f, Ease.SMOOTH);                 // ... and at the other
		c.head(.06f, -.60f, 0).torso(-.02f, 0, 0).at(s.frame - 4, Ease.SMOOTH);
		c.head(.26f, 0, 0).torso(.13f, 0, 0).at(s.frame + 2, Ease.OUT);                                        // the frame pushes
		c.head(-.04f, 0, 0).torso(-.04f, 0, 0).at(s.frame + 9, Ease.BACK);
		c.head(.10f, .35f, 0).at(done + 8, Ease.SMOOTH);
		c.head(-.12f, 0, 0).torso(-.08f, 0, 0).arms(.05f, 0, WIDE - .05f).at(chest.arrive() - 6, Ease.SMOOTH);
		c.head(.16f, 0, 0).torso(.08f, 0, 0).at(chest.arrive() + 3, Ease.OUT);
		c.head(-.08f, 0, 0).torso(-.08f, 0, 0).at(chest.lock(), Ease.SMOOTH);
		c.head(.30f, 0, 0).torso(.02f, 0, 0).arms(-.62f, .12f, .52f).elbows(1.05f, 1.05f).at(chest.lock() + 9, Ease.BACK);      // closes both fists
		c.head(-.14f, 0, 0).torso(0, 0, 0).arms(-.10f, 0, .46f).elbows(.15f, .15f).look(0).at(helmet.arrive() - 5, Ease.SMOOTH);
		c.head(.10f, 0, 0).at(helmet.arrive() + 3, Ease.OUT);
		c.head(0, 0, 0).at(helmet.lock(), Ease.BACK);
		Shots cam = new Shots();
		cam.shot(left.arrive() - 5, Ease.SMOOTH, 40, 15, 5.4f, 1.6f, 0, 17, 4, 3.8f, 1.25f, 0);
		cam.shot(hand.arrive() - 4, Ease.SMOOTH, -30, 8, 2.2f, .42f, 0, -9, 2, 1.8f, .56f, 0);
		cam.shot(hand.arrive() + run * .46f, Ease.SMOOTH, -24, 9, 2.0f, 1.62f, -.80f, -46, 4, 1.7f, 1.62f, -.58f);
		cam.shot(s.frame + 8, Ease.SMOOTH, 164, 9, 3.0f, 1.62f, 0, 187, 3, 2.4f, 1.56f, 0);
		cam.shot(chest.lock() + 1, Ease.SMOOTH, 20, 2, 3.3f, 1.42f, 0, 4, -4, 2.3f, 1.50f, 0);
		cam.shot(helmet.lock() + 1, Ease.SMOOTH, -24, -5, 2.3f, 1.74f, 0, -8, 0, 1.6f, 1.68f, 0);
		finale(s, c, cam);
		return new Script(c.track, cam.track, null);
	}

	// ------------------------------------------------------------------ MK 5, always in the time of a case standing on the ground

	private static Script suitcase() {
		Choreo c = new Choreo();
		c.look(1).at(0, Ease.LINEAR);
		c.look(.2f).head(.45f, 0, 0).torso(.06f, 0, 0).arms(0, 0, .08f).at(8, Ease.SMOOTH);
		c.look(0).head(.40f, 0, 0).torso(.50f, -.10f, 0).legs(.72f, -.72f, .03f).left(.25f, 0, .35f).at(19, Ease.SMOOTH);
		c.torso(.53f, -.12f, 0).at(Sequence.GRAB + 1, Ease.SMOOTH);
		c.head(.42f, 0, 0).torso(0, 0, 0).legs(0, 0, .06f).left(-.1f, 0, .2f).at(34, Ease.SMOOTH);
		c.head(.38f, 0, 0).torso(.03f, 0, 0).at(44, Ease.SMOOTH);
		c.head(.44f, 0, 0).torso(.13f, 0, 0).at(Sequence.OPEN, Ease.SMOOTH);       // pulls it apart: a breath, then with the whole back
		c.head(-.12f, 0, 0).torso(-.19f, 0, 0).arms(-.32f, 0, 1.46f).legs(.10f, -.10f, .14f).at(62, Ease.BACK);
		c.head(.10f, 0, 0).torso(-.10f, 0, 0).at(72, Ease.SMOOTH);
		c.head(.26f, .20f, 0).torso(-.05f, .08f, 0).at(84, Ease.SMOOTH);
		c.head(.24f, -.42f, 0).torso(-.02f, -.10f, 0).arms(-.34f, 0, 1.38f).legs(0, 0, .13f).at(98, Ease.SMOOTH);
		c.head(.20f, .42f, 0).torso(-.02f, .10f, 0).arms(-.50f, 0, 1.20f).at(107, Ease.SMOOTH);
		c.head(.46f, 0, 0).torso(.05f, 0, 0).arms(-.55f, 0, .80f).elbows(.7f, .7f).at(118, Ease.SMOOTH);
		c.head(-.06f, 0, 0).torso(-.02f, 0, 0).arms(-.16f, 0, .44f).elbows(.25f, .25f).at(132, Ease.BACK);
		c.head(.24f, 0, 0).torso(.11f, 0, 0).arms(-.72f, .28f, .12f).elbows(1.3f, 1.3f).at(152, Ease.SMOOTH);
		c.head(-.10f, 0, 0).torso(-.09f, 0, 0).arms(.16f, 0, .48f).elbows(.4f, .4f).legs(0, 0, .15f).at(164, Ease.BACK);
		c.at(170, Ease.LINEAR);
		c.head(0, 0, 0).torso(0, 0, 0).arms(0, 0, .12f).elbows(0, 0).legs(0, 0, .04f).look(1).at(183, Ease.SMOOTH);
		Shots cam = new Shots();
		cam.shot(26, Ease.SMOOTH, 118, 16, 3.6f, 1.1f, 0, 78, 4, 2.6f, .62f, 0).shot(Sequence.OPEN - 4, Ease.SMOOTH, 40, -4, 2.5f, .95f, 0, 22, 4, 2.2f, 1.2f, 0).shot(76, Ease.OUT, 6, 3, 1.9f, 1.25f, 0, 0, 0, 3.1f, 1.2f, 0)
				.shot(96, Ease.SMOOTH, -58, 6, 2.7f, 1.2f, 0, -36, 3, 2.3f, 1.2f, 0).shot(111, Ease.SMOOTH, 58, 4, 2.6f, 1.2f, 0, 40, 1, 2.3f, 1.2f, 0).shot(127, Ease.SMOOTH, -20, -4, 2.3f, .5f, 0, -8, -2, 2.0f, .75f, 0)
				.shot(145, Ease.SMOOTH, 34, 3, 1.8f, 1.6f, 0, 12, 0, 1.45f, 1.64f, 0).shot(159, Ease.SMOOTH, 7, 0, 1.5f, 1.64f, 0, 0, 0, 1.2f, 1.65f, 0).shot(184, Ease.OUT, 18, -9, 2.7f, 1.05f, 0, -6, 2, 4.0f, 1.12f, 0);
		return new Script(c.track, cam.track, null);
	}

	// ------------------------------------------------------------------ Mammoth

	/** The posture in which the machine waits for its pilot. */
	private static Choreo machine() {
		return new Choreo().arms(-.04f, 0, .24f).elbows(.10f, .10f).legs(0, 0, .06f);
	}

	private static Script heavy(Sequence s) {
		int hop = Sequence.HOP, in = Sequence.SEATED, rise = Sequence.RISE;
		// the pilot, in their own size
		Choreo c = new Choreo();
		c.look(1).arms(0, 0, .1f).at(0, Ease.LINEAR);
		c.head(-.34f, 0, 0).look(.2f).at(16, Ease.SMOOTH);                        // looks up at it
		c.head(.12f, .5f, 0).torso(.04f, .12f, 0).arms(-.1f, 0, .22f).at(26, Ease.SMOOTH);
		c.head(.30f, 0, 0).torso(.34f, 0, 0).arms(.55f, 0, .30f).legs(-.42f, .20f, .05f).at(hop, Ease.SMOOTH);
		c.head(-.10f, 0, 0).torso(-.06f, 0, 0).arms(-.75f, 0, .95f).legs(-.62f, -.30f, .10f).drop(0).at(hop + 7, Ease.OUT);
		c.head(.20f, 0, 0).torso(.05f, 0, 0).arms(-.45f, 0, .34f).legs(0, 0, .03f).at(in, Ease.SMOOTH);
		c.head(.42f, -.2f, 0).torso(0, 0, 0).arms(-.60f, 0, .10f).at(in + 9, Ease.SMOOTH);
		c.head(.05f, 0, 0).arms(-.52f, 0, .06f).legs(0, 0, 0).at(74, Ease.SMOOTH);
		c.head(-.08f, 0, 0).at(100, Ease.SMOOTH);
		c.head(0, 0, 0).look(1).at(s.end, Ease.SMOOTH);
		// the machine
		Choreo m = machine();
		m.at(0, Ease.LINEAR);
		m.squat(4.1f).torso(.06f, 0, 0).arms(-.20f, 0, .62f).elbows(.55f, .55f).at(19, Ease.SMOOTH);
		m.squat(4.4f).at(22, Ease.OUT);
		m.squat(4.1f).at(hop + 6, Ease.SMOOTH);
		m.squat(4.75f).torso(.02f, 0, 0).at(in + 2, Ease.OUT);                    // takes the weight of the pilot
		m.squat(4.2f).torso(.05f, 0, 0).at(in + 9, Ease.BACK);
		m.torso(-.03f, 0, 0).arms(-.24f, 0, .74f).at(66, Ease.SMOOTH);
		m.torso(.10f, 0, 0).at(84, Ease.IN);
		m.torso(.02f, 0, 0).at(90, Ease.BACK);
		m.left(-1.25f, .10f, .30f).elbows(.55f, .95f).torso(.02f, -.10f, 0).at(97, Ease.SMOOTH);
		m.right(-1.25f, .10f, .30f).elbows(.95f, .95f).torso(.02f, .06f, 0).at(104, Ease.SMOOTH);
		m.torso(.13f, 0, 0).arms(-.55f, 0, .40f).elbows(.6f, .6f).head(.42f, 0, 0).at(120, Ease.SMOOTH);
		m.at(rise, Ease.LINEAR);
		m.squat(0).torso(-.06f, 0, 0).head(-.06f, 0, 0).arms(-.10f, 0, .46f).elbows(.45f, .45f).legs(0, 0, .09f).at(rise + 19, Ease.SMOOTH);
		m.squat(.7f).torso(-.12f, 0, 0).arms(-.62f, -.30f, .78f).elbows(1.25f, 1.25f).at(152, Ease.SMOOTH);       // both arms back
		m.squat(1.1f).torso(.10f, 0, 0).head(.10f, 0, 0).arms(-1.02f, .52f, .02f).elbows(1.15f, 1.15f).at(159, Ease.IN);   // and the fists together
		m.squat(.8f).arms(-.96f, .34f, .10f).at(163, Ease.OUT);
		m.squat(0).torso(0, 0, 0).head(0, 0, 0).look(1).arms(0, 0, .14f).elbows(0, 0).legs(0, 0, .05f).at(s.end - 1, Ease.SMOOTH);
		Shots cam = new Shots();
		cam.shot(hop - 2, Ease.SMOOTH, 52, 14, 7.2f, 1.6f, 0, 30, -3, 5.4f, 1.25f, 0).shot(in + 8, Ease.SMOOTH, 78, 3, 4.9f, 1.35f, 0, 46, 0, 4.2f, 1.6f, 0).shot(85, Ease.SMOOTH, 14, -3, 3.9f, 1.55f, 0, -4, 0, 2.9f, 1.95f, 0)
				.shot(104, Ease.SMOOTH, -66, 6, 4.8f, 1.7f, 0, -40, -2, 4.3f, 1.75f, 0).shot(124, Ease.SMOOTH, 24, 6, 3.2f, 2.0f, 0, 4, 0, 2.5f, 2.1f, 0).shot(148, Ease.SMOOTH, -24, -13, 4.6f, 1.2f, 0, -10, -10, 5.4f, 1.9f, 0).shot(s.end, Ease.OUT, 8, -6, 4.3f, 1.9f, 0, -2, 3, 6.6f, 1.8f, 0);
		return new Script(c.track, cam.track, m.track);
	}

	private static Script heavyOut(Sequence s) {
		Choreo c = new Choreo();
		c.look(.4f).arms(-.52f, 0, .06f).at(0, Ease.LINEAR);
		c.head(.1f, 0, 0).torso(.16f, 0, 0).arms(-.35f, 0, .5f).at(18, Ease.SMOOTH);
		c.head(.35f, 0, 0).torso(.10f, 0, 0).arms(-.55f, 0, 1.05f).legs(-.55f, .25f, .08f).drop(0).at(26, Ease.OUT);
		c.head(.25f, 0, 0).torso(.34f, 0, 0).arms(.25f, 0, .45f).legs(-.52f, .34f, .06f).at(35, Ease.IN);
		c.head(0, 0, 0).torso(0, 0, 0).arms(0, 0, .1f).legs(0, 0, .02f).at(Sequence.OUT, Ease.SMOOTH);
		c.head(-.1f, 0, 0).torso(0, 0, 0).arms(-.05f, 0, .12f).at(66, Ease.SMOOTH);
		c.torso(-.10f, 0, 0).head(-.2f, 0, 0).right(-1.05f, .25f, .3f).left(-.1f, 0, .4f).legs(.16f, -.12f, .05f).look(.5f).at(80, Ease.OUT);     // the blast: an arm in front of the face
		c.torso(-.12f, 0, 0).head(-.35f, 0, 0).arms(0, 0, .12f).legs(.06f, -.04f, .04f).at(96, Ease.SMOOTH);
		c.torso(0, 0, 0).head(0, 0, 0).legs(0, 0, .02f).look(1).at(s.end, Ease.SMOOTH);
		Shots cam = new Shots();
		cam.shot(37, Ease.SMOOTH, 40, 2, 5.6f, 1.5f, 0, 22, 4, 5.6f, 1.3f, 0).shot(72, Ease.SMOOTH, 16, 3, 6.4f, 1.55f, .9f, 9, -4, 5.6f, 1.7f, .8f).move(88, Ease.SMOOTH, 9, -30, 6.0f, 3.5f, .9f).move(s.end, Ease.SMOOTH, 7, -44, 5.8f, 4.5f, .9f);
		return new Script(c.track, cam.track, null);
	}

	private static Script heavyStay(Sequence s) {
		Choreo c = new Choreo();
		c.look(.4f).arms(-.52f, 0, .06f).at(0, Ease.LINEAR);
		c.head(.1f, 0, 0).torso(.16f, 0, 0).arms(-.35f, 0, .5f).at(18, Ease.SMOOTH);
		c.head(.35f, 0, 0).torso(.10f, 0, 0).arms(-.55f, 0, 1.05f).legs(-.55f, .25f, .08f).drop(0).at(26, Ease.OUT);
		c.head(.25f, 0, 0).torso(.34f, 0, 0).arms(.25f, 0, .45f).legs(-.52f, .34f, .06f).at(35, Ease.IN);
		c.head(0, 0, 0).torso(0, 0, 0).arms(0, 0, .1f).legs(0, 0, .02f).at(Sequence.OUT, Ease.SMOOTH);
		c.head(-.24f, 0, 0).at(58, Ease.SMOOTH);                                 // a look up at it
		c.head(0, 0, 0).look(1).at(s.end, Ease.SMOOTH);
		Shots cam = new Shots();
		cam.shot(37, Ease.SMOOTH, 40, 2, 5.6f, 1.5f, 0, 22, 4, 5.6f, 1.3f, 0).shot(s.end, Ease.SMOOTH, 24, -4, 5.2f, 1.6f, .7f, 14, -7, 6.2f, 1.9f, .6f);
		return new Script(c.track, cam.track, null);
	}

	/** Walks round behind it, steps in, tries it. */
	private static Script stepIn(Sequence s) {
		Sequence there = Sequence.of(dev.orbitwright.cinema.Deployment.Kind.CANOPY, dev.orbitwright.suit.SuitType.MK_3);
		int walk = Sequence.inTick(Sequence.OPENED - 4), in = Sequence.inTick(Sequence.INSIDE), f = s.finale;
		Choreo c = new Choreo();
		c.look(1).arms(0, 0, .1f).at(0, Ease.LINEAR);
		c.look(.5f).head(-.05f, 0, 0).torso(.03f, 0, 0).at(walk - 3, Ease.SMOOTH);
		c.head(.12f, 0, 0).torso(.04f, 0, 0).arms(-.16f, 0, .34f).look(.2f).at(in - 4, Ease.SMOOTH);
		c.arms(-.12f, 0, .42f).legs(0, 0, .10f).torso(0, 0, 0).at(in - 1, Ease.SMOOTH);
		c.torso(-.07f, 0, 0).head(-.05f, 0, 0).at(in + 5, Ease.OUT);
		c.torso(.03f, 0, 0).head(.16f, 0, 0).at(in + 13, Ease.SMOOTH);
		c.torso(.07f, 0, 0).head(.34f, 0, 0).arms(-.60f, .1f, .22f).elbows(1.1f, 1.1f).at(f - 2, Ease.SMOOTH);
		c.torso(-.09f, 0, 0).head(-.09f, 0, 0).arms(.20f, 0, .50f).elbows(.4f, .4f).legs(0, 0, .15f).at(f + 7, Ease.BACK);
		c.torso(0, 0, 0).head(0, 0, 0).arms(0, 0, .12f).elbows(0, 0).legs(0, 0, .04f).look(1).at(s.end - 1, Ease.SMOOTH);
		Shots cam = new Shots();
		cam.shot(walk + 3, Ease.SMOOTH, 150, 7, 4.0f, 1.25f, 0, 130, 3, 3.2f, 1.25f, 0).shot(in + 3, Ease.SMOOTH, 72, 4, 3.3f, 1.2f, 0, 50, 1, 2.8f, 1.2f, 0).shot(in + 17, Ease.SMOOTH, 160, 4, 2.7f, 1.05f, 0, 140, 2, 2.4f, 1.15f, 0)
				.shot(f + 4, Ease.SMOOTH, 14, 0, 1.7f, 1.62f, 0, 0, 0, 1.18f, 1.65f, 0).shot(s.end, Ease.OUT, 18, -9, 2.7f, 1.05f, 0, -8, 2, 4.2f, 1.15f, 0);
		return new Script(c.track, cam.track, of(there).machine());
	}

	/** Stands still while it opens, then backs out of it. */
	private static Script stepOut(Sequence s) {
		Sequence there = Sequence.of(dev.orbitwright.cinema.Deployment.Kind.CANOPY, dev.orbitwright.suit.SuitType.MK_3);
		int free = Sequence.outTick(Sequence.INSIDE + 6), go = Sequence.outTick(Sequence.INSIDE - 5), out = Sequence.outTick(Sequence.OPENED - 4);
		Choreo c = new Choreo();
		c.look(1).arms(0, 0, .12f).legs(0, 0, .04f).at(0, Ease.LINEAR);
		c.look(.2f).head(-.10f, 0, 0).torso(-.03f, 0, 0).arms(-.06f, 0, .30f).legs(0, 0, .10f).at(8, Ease.SMOOTH);
		c.head(.05f, 0, 0).torso(0, 0, 0).arms(-.12f, 0, .42f).at(free - 3, Ease.SMOOTH);
		c.at(go, Ease.LINEAR);
		c.torso(.12f, 0, 0).head(.10f, 0, 0).arms(-.30f, 0, .34f).at((go + out) / 2f, Ease.SMOOTH);
		c.torso(0, 0, 0).head(.05f, 0, 0).arms(-.05f, 0, .16f).legs(0, 0, .03f).at(out + 2, Ease.SMOOTH);
		c.torso(-.05f, 0, 0).head(-.12f, 0, 0).right(.05f, 0, .22f).left(.05f, 0, .22f).at(out + 9, Ease.SMOOTH);       // free of it: shoulders back
		c.torso(0, 0, 0).head(0, 0, 0).arms(0, 0, .08f).look(1).at(s.end - 1, Ease.SMOOTH);
		Shots cam = new Shots();
		cam.shot(free - 4, Ease.SMOOTH, 20, 0, 2.3f, 1.5f, 0, 8, 2, 2.7f, 1.35f, 0).shot(out + 1, Ease.SMOOTH, 146, 6, 3.7f, 1.2f, 0, 118, 3, 3.9f, 1.15f, 0).shot(s.end, Ease.SMOOTH, 40, -6, 3.4f, .95f, 0, 26, -4, 3.9f, 1.05f, 0);
		return new Script(c.track, cam.track, of(there).machine());
	}

	/** Arms out, watching the parts leave. */
	private static Script back(Sequence s) {
		Choreo c = new Choreo();
		c.look(1).arms(0, 0, .1f).at(0, Ease.LINEAR);
		c.look(.4f).head(.05f, 0, 0).torso(-.05f, 0, 0).arms(-.35f, 0, 1.05f).legs(.08f, -.08f, .14f).at(9, Ease.BACK);
		c.head(.15f, .5f, 0).torso(.04f, .06f, 0).at(26, Ease.SMOOTH);
		c.head(.10f, -.5f, 0).torso(.02f, -.06f, 0).at(44, Ease.SMOOTH);
		c.head(.10f, .5f, 0).arms(-.45f, 0, .85f).torso(0, .05f, 0).at(66, Ease.SMOOTH);
		c.head(-.1f, 0, 0).torso(0, 0, 0).arms(0, 0, .1f).legs(0, 0, .02f).look(1).at(s.end, Ease.SMOOTH);
		Shots cam = new Shots();
		cam.shot(s.end, Ease.SMOOTH, 38, 4, 3.4f, 1.2f, 0, -20, 6, 4.4f, 1.25f, 0);
		return new Script(c.track, cam.track, null);
	}

	/** The Mammoth while its pilot climbs out and it goes home alone. */
	static final Track LEAVING = leaving();
	/** ... and while it waits for them. */
	static final Track WAITING = new Track().key(0, Ease.LINEAR, machine().v);

	/** ... and when it stays where it is. */
	static final Track STAYING = staying();

	private static Track staying() {
		Choreo m = machine();
		m.arms(0, 0, .14f).elbows(0, 0).at(0, Ease.LINEAR);
		m.squat(4.1f).torso(.10f, 0, 0).arms(-.20f, 0, .62f).elbows(.55f, .55f).at(16, Ease.SMOOTH);
		m.squat(3.5f).torso(-.02f, 0, 0).at(26, Ease.OUT);
		m.squat(3.9f).at(38, Ease.SMOOTH);
		m.squat(0).torso(0, 0, 0).arms(-.04f, 0, .24f).elbows(.10f, .10f).legs(0, 0, .06f).at(62, Ease.SMOOTH);
		return m.track;
	}

	private static Track leaving() {
		Choreo m = machine();
		m.arms(0, 0, .14f).elbows(0, 0).at(0, Ease.LINEAR);
		m.squat(4.1f).torso(.10f, 0, 0).arms(-.20f, 0, .62f).elbows(.55f, .55f).at(16, Ease.SMOOTH);
		m.squat(3.5f).torso(-.02f, 0, 0).at(26, Ease.OUT);
		m.squat(3.9f).at(38, Ease.SMOOTH);
		m.squat(0).torso(0, 0, 0).arms(.10f, 0, .34f).elbows(.25f, .25f).at(64, Ease.SMOOTH);
		m.squat(2.6f).head(-.4f, 0, 0).torso(.10f, 0, 0).at(74, Ease.SMOOTH);
		m.squat(0).torso(0, 0, 0).head(-.6f, 0, 0).arms(.18f, 0, .22f).legs(0, 0, .03f).at(80, Ease.OUT);
		return m.track;
	}

	// ------------------------------------------------------------------ called by voice

	private static Script canopy(Sequence s) {
		int touch = Sequence.TOUCH, stand = Sequence.STAND, open = Sequence.OPENED, in = Sequence.INSIDE;
		Choreo c = new Choreo();                                               // the wearer
		c.look(1).arms(0, 0, .1f).at(0, Ease.LINEAR);
		c.head(-.42f, .1f, 0).torso(-.04f, 0, 0).look(.2f).at(16, Ease.SMOOTH);
		c.head(-.10f, 0, 0).at(touch - 4, Ease.SMOOTH);
		c.torso(-.14f, 0, 0).head(.10f, 0, 0).right(-1.0f, .2f, .3f).left(-.1f, 0, .5f).legs(.18f, -.10f, .06f).at(touch + 5, Ease.OUT);     // dust: an arm in front of the face
		c.torso(0, 0, 0).head(0, 0, 0).arms(0, 0, .12f).legs(0, 0, .04f).look(.8f).at(stand + 4, Ease.SMOOTH);
		c.at(open - 2, Ease.LINEAR);
		c.head(.12f, 0, 0).torso(.04f, 0, 0).arms(-.16f, 0, .34f).look(.2f).at(in - 5, Ease.SMOOTH);
		c.arms(-.12f, 0, .42f).legs(0, 0, .10f).torso(0, 0, 0).at(in - 1, Ease.SMOOTH);
		c.torso(-.07f, 0, 0).head(-.05f, 0, 0).at(in + 6, Ease.OUT);
		c.torso(.03f, 0, 0).head(.16f, 0, 0).at(in + 16, Ease.SMOOTH);
		c.torso(.07f, 0, 0).head(.34f, 0, 0).arms(-.60f, .1f, .22f).elbows(1.1f, 1.1f).at(s.finale - 3, Ease.SMOOTH);
		c.torso(-.09f, 0, 0).head(-.09f, 0, 0).arms(.20f, 0, .50f).elbows(.4f, .4f).legs(0, 0, .15f).at(s.finale + 9, Ease.BACK);
		c.at(s.finale + 15, Ease.LINEAR);
		c.torso(0, 0, 0).head(0, 0, 0).arms(0, 0, .12f).elbows(0, 0).legs(0, 0, .04f).look(1).at(s.end - 1, Ease.SMOOTH);
		Choreo m = new Choreo();                                               // the suit on its own
		m.arms(.16f, 0, .10f).legs(.04f, -.04f, .03f).at(0, Ease.LINEAR);
		m.at(touch - 17, Ease.LINEAR);
		m.arms(-.30f, 0, .72f).elbows(.3f, .3f).legs(-.30f, .12f, .05f).knees(.55f, .35f).torso(-.05f, 0, 0).drop(0).at(touch - 7, Ease.SMOOTH);
		m.kneel().at(touch + 2, Ease.IN);
		m.head(.25f, 0, 0).at(touch + 4, Ease.OUT);
		m.kneel().at(touch + 9, Ease.SMOOTH);
		m.torso(0, 0, 0).head(0, 0, 0).arms(-.02f, 0, .16f).elbows(0, 0).legs(0, 0, .10f).knees(0, 0).at(stand, Ease.SMOOTH);
		m.arms(-.12f, 0, .42f).at(open, Ease.SMOOTH);
		m.at(in, Ease.LINEAR);
		Shots cam = new Shots();
		cam.shot(touch - 3, Ease.SMOOTH, 168, 2, 5.6f, 1.7f, 0, 150, -4, 5.0f, 2.3f, 0).shot(stand, Ease.OUT, 34, -7, 2.9f, .55f, 0, 22, -3, 3.5f, .95f, 0).shot(open + 4, Ease.SMOOTH, 148, 6, 3.6f, 1.25f, 0, 128, 3, 3.1f, 1.25f, 0)
				.shot(in + 3, Ease.SMOOTH, 72, 4, 3.3f, 1.2f, 0, 50, 1, 2.8f, 1.2f, 0).shot(in + 22, Ease.SMOOTH, 160, 4, 2.7f, 1.05f, 0, 140, 2, 2.4f, 1.15f, 0).shot(s.finale + 4, Ease.SMOOTH, 14, 0, 1.7f, 1.62f, 0, 0, 0, 1.18f, 1.65f, 0)
				.shot(s.end, Ease.OUT, 18, -9, 2.7f, 1.05f, 0, -8, 2, 4.2f, 1.15f, 0);
		return new Script(c.track, cam.track, m.track);
	}

	private static Script prehensile(Sequence s) {
		Choreo c = new Choreo();
		c.look(1).arms(0, 0, .1f).at(0, Ease.LINEAR);
		c.look(.2f).head(-.05f, 0, 0).arms(-.4f, 0, 1.18f).legs(.10f, -.10f, .16f).at(12, Ease.BACK);
		for (Sequence.Flight f : s.flights) {
			boolean right = f.slot() == SuitSlot.RIGHT_ARM || f.slot() == SuitSlot.RIGHT_LEG;
			float side = right ? 1 : -1, t = f.arrive();
			if (f.slot().isArm() && f.half() == 1) {                            // stretches the hand towards it, is thrown back by it, looks at it
				c.head(.02f, side * .85f, 0).torso(0, side * .16f, 0);
				(right ? c.right(-1.30f, -.35f, .35f) : c.left(-1.30f, -.35f, .35f)).at(t - 5, Ease.SMOOTH);
				c.torso(-.10f, side * .42f, 0);
				(right ? c.right(-.95f, -.5f, .72f) : c.left(-.95f, -.5f, .72f)).at(t + 3, Ease.OUT);
				c.torso(.02f, side * .10f, 0).head(.22f, side * .55f, 0);
				(right ? c.right(-1.25f, .05f, .20f).elbows(.6f, 0) : c.left(-1.25f, .05f, .20f).elbows(.6f, .6f)).at(f.lock() + 1, Ease.BACK);
			} else if (f.slot().isLeg() && f.half() == 1) {                     // the leg is swept from under them and stamped down
				c.head(.50f, side * .3f, 0).torso(.06f, 0, side * -.05f).arms(-.35f, 0, .95f).elbows(.3f, .3f).at(t - 4, Ease.SMOOTH);
				c.torso(.14f, 0, side * -.16f).legs(right ? -.75f : .06f, right ? .06f : -.75f, .12f).knees(right ? .5f : 0, right ? 0 : .5f).drop(.6f).at(t + 3, Ease.OUT);
				c.torso(.04f, 0, 0).legs(right ? -.55f : 0, right ? 0 : -.55f, .12f).at(f.lock() - 2, Ease.SMOOTH);
				c.torso(.02f, 0, 0).legs(0, 0, .16f).knees(0, 0).at(f.lock() + 5, Ease.IN);
			} else if (f.slot() == SuitSlot.CHEST) {                            // full in the chest
				c.head(-.02f, 0, 0).torso(.04f, 0, 0).arms(-.45f, 0, 1.28f).at(t - 3, Ease.SMOOTH);
				c.head(.40f, 0, 0).torso(-.34f, 0, 0).arms(-.95f, 0, .85f).legs(.34f, -.22f, .12f).at(t + 4, Ease.OUT);
				c.head(.10f, 0, 0).torso(.10f, 0, 0).arms(-.40f, 0, 1.10f).legs(.10f, -.10f, .16f).at(t + 13, Ease.SMOOTH);
			} else if (f.slot().isArm()) {
				c.head(.10f, side * .7f, 0).torso(0, 0, side * .10f).at(t + 3, Ease.OUT);
				c.head(0, 0, 0).torso(0, 0, 0).arms(-.30f, 0, .85f).at(f.lock(), Ease.BACK);
			} else if (f.slot() == SuitSlot.HELMET && f.half() == 0) {
				c.head(-.16f, 0, 0).torso(-.03f, 0, 0).arms(-.12f, 0, .55f).elbows(.2f, .2f).at(t - 4, Ease.SMOOTH);
				c.head(.34f, 0, 0).torso(.10f, 0, 0).at(t + 3, Ease.OUT);
				c.head(-.04f, 0, 0).torso(0, 0, 0).at(t + 11, Ease.BACK);
			} else if (f.slot() == SuitSlot.HELMET) {                           // sees the mask, waits for it, takes it with a nod
				c.head(-.14f, 0, 0).torso(-.05f, 0, 0).at(t + 1, Ease.SMOOTH);
				c.head(.16f, 0, 0).torso(.05f, 0, 0).at(f.lock() - 1, Ease.IN);
				c.head(-.20f, 0, 0).torso(-.09f, 0, 0).at(f.lock() + 3, Ease.OUT);
			}
		}
		float f = s.finale;
		c.head(.46f, 0, 0).torso(.16f, 0, 0).arms(-.70f, .30f, .16f).elbows(1.35f, 1.35f).legs(.12f, -.12f, .14f).look(0).at(f + 1, Ease.SMOOTH);
		c.head(-.10f, 0, 0).torso(-.11f, 0, 0).arms(.24f, 0, .56f).elbows(.45f, .45f).legs(0, 0, .17f).at(f + 10, Ease.BACK);
		c.at(f + 18, Ease.LINEAR);
		c.torso(0, 0, 0).head(0, 0, 0).arms(0, 0, .12f).elbows(0, 0).legs(0, 0, .04f).look(1).at(s.end - 1, Ease.SMOOTH);
		Shots cam = new Shots();
		cam.shot(38, Ease.SMOOTH, -30, 6, 3.6f, 1.2f, 0, -46, 2, 2.9f, 1.25f, 0).shot(55, Ease.SMOOTH, 52, 3, 2.9f, 1.25f, 0, 38, 1, 2.5f, 1.25f, 0).shot(69, Ease.SMOOTH, -34, -5, 2.7f, .45f, 0, -20, -4, 2.3f, .6f, 0)
				.shot(96, Ease.SMOOTH, 24, 2, 3.5f, 1.2f, 0, 4, 0, 2.7f, 1.2f, 0).shot(113, Ease.SMOOTH, 58, -5, 3.0f, .7f, 0, 34, -3, 2.7f, .75f, 0).shot(134, Ease.SMOOTH, -34, 3, 2.3f, 1.55f, 0, -14, 0, 1.9f, 1.62f, 0)
				.shot(f + 5, Ease.SMOOTH, 58, 2, 2.4f, 1.6f, 0, 8, 0, 1.3f, 1.64f, 0).shot(s.end, Ease.OUT, 20, -9, 2.7f, 1.05f, 0, -8, 2, 4.3f, 1.15f, 0);
		return new Script(c.track, cam.track, null);
	}
}
