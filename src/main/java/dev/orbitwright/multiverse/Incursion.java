package dev.orbitwright.multiverse;

import dev.orbitwright.config.OwConfig;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.random.Random;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/** One Earth that has come too close to another. Everything about it is saved; server and client compute the same picture from it. */
public final class Incursion {
	public static final int MINUTE = 1200;
	/** Half the angle the other Earth fills in the sky, at the start of each phase and at the very end (radians). */
	private static final float[] SIZE = {.0035f, .012f, .045f, .19f, .46f, 1.16f};

	public final Earth affected, target;
	/** Number everything random about it is made from, and how hard this one hits (0..1): not every incursion is the worst one. */
	public final long seed;
	public final float violence;
	private final int[] length = new int[Phase.ALL.length];
	private Phase phase = Phase.ANOMALIES;
	private int ticks;
	private float stability = 100;
	@Nullable private Outcome outcome;
	private int outcomeTicks;
	/** Fractures the players have closed, and attempts of a stabilizer. */
	int sealed, attempts;
	/** It has changed the weather of the world and has to give it back. */
	private boolean weather;
	/** Ticks until the next fracture, anomaly and tremor. */
	int untilRift = 600, untilAnomaly = 400, untilTremor = 2000;

	Incursion(Earth affected, Earth target, long seed) {
		this.affected = affected;
		this.target = target;
		this.seed = seed;
		Random r = Random.create(seed);
		violence = .35f + .65f * r.nextFloat();
		OwConfig.Incursions c = OwConfig.get().incursions;
		for (int i = 0; i < length.length; i++) length[i] = Math.max(100, (int) (c.phaseMinutes[i] * MINUTE * (1 + c.variation * (r.nextFloat() * 2 - 1))));
	}

	// ------------------------------------------------------------------ course

	public Phase phase() {
		return phase;
	}

	/** Ticks since this phase began, its length, and what is left of it. */
	public int ticks() {
		return ticks;
	}

	public int length() {
		return length[phase.ordinal()];
	}

	public int left() {
		return Math.max(0, length() - ticks);
	}

	public int total() {
		int n = 0;
		for (int l : length) n += l;
		return n;
	}

	public float phaseProgress() {
		return MathHelper.clamp(ticks / (float) length(), 0, 1);
	}

	/** 0..1 of the whole way, by time. */
	public float progress() {
		int n = Math.min(ticks, length());
		for (int i = 0; i < phase.ordinal(); i++) n += length[i];
		return n / (float) total();
	}

	/** 0..5: number of the phase and how much of it has passed. */
	public float step() {
		return phase.ordinal() + phaseProgress();
	}

	public float stability() {
		return stability;
	}

	void stability(float v) {
		stability = MathHelper.clamp(v, 0, 100);
	}

	@Nullable
	public Outcome outcome() {
		return outcome;
	}

	public int outcomeTicks() {
		return outcomeTicks;
	}

	public boolean running() {
		return outcome == null;
	}

	void begin(Phase p) {
		phase = p;
		ticks = 0;
		// whoever starts later finds reality as worn as if it had gone the whole way
		float worn = 100;
		for (int i = 0; i < p.ordinal(); i++) worn -= Phase.ALL[i].loss;
		stability = Math.min(stability, worn);
		untilRift = p.ordinal() > 0 ? 60 : 600;
		untilAnomaly = p.ordinal() > 0 ? 80 : 400;
		untilTremor = p.ordinal() > 2 ? 200 : 2000;
	}

	/** Goes on to the next phase without touching the stability. */
	void next() {
		Phase n = phase.next();
		if (n == null) return;
		phase = n;
		ticks = 0;
	}

	/** It has changed the weather and gives it back in the end. */
	public void markWeather() {
		weather = true;
	}

	public boolean ownWeather() {
		return weather;
	}

	void end(Outcome how) {
		if (outcome != null) return;
		outcome = how;
		outcomeTicks = 0;
	}

	/** One tick. @param hold 0..1, how much of the wear is held back */
	public void advance(float hold) {
		if (outcome != null) {
			outcomeTicks++;
			return;
		}
		ticks++;
		stability(stability - phase.loss / length() * (1 - hold));
	}

	/** What can be done about it now: names of texts and of pictures on the monitor. */
	public java.util.List<String> options() {
		if (!running()) return java.util.List.of();
		return phase.ordinal() < Phase.EMERGENCE.ordinal() ? java.util.List.of("seal", "anchor") : java.util.List.of("seal", "anchor", "stabilizer", "earthbreaker");
	}

	// ------------------------------------------------------------------ what it looks like

	/** Half the angle the other Earth fills, for a step between 0 and 5. */
	public static float size(float step) {
		int i = MathHelper.clamp((int) step, 0, SIZE.length - 2);
		float f = MathHelper.clamp(step - i, 0, 1);
		return (float) Math.exp(MathHelper.lerp(f, Math.log(SIZE[i]), Math.log(SIZE[i + 1])));
	}

	/** Kilometres between the centres of the two Earths. */
	public double distance() {
		float s = size(step());
		if (outcome == Outcome.PREVENTED || outcome == Outcome.STABILIZED) s = size(step()) / (1 + outcomeTicks * .02f);
		return Earth.RADIUS / Math.sin(Math.min(1.55f, s));
	}

	/** Direction to the other Earth in the sky: it climbs slowly and wanders a little, always the same way. */
	public static Vector3f direction(long seed, float step) {
		float turn = ((seed >>> 8 & 0xFFFF) / 65535f) * MathHelper.TAU, way = (seed >>> 24 & 1) == 0 ? 1 : -1;
		float a = turn + way * step * .11f, e = (24 + 38 * MathHelper.clamp(step / 4, 0, 1) + 20 * MathHelper.clamp(step - 4, 0, 1)) * MathHelper.RADIANS_PER_DEGREE;
		return new Vector3f(MathHelper.cos(a) * MathHelper.cos(e), MathHelper.sin(e), MathHelper.sin(a) * MathHelper.cos(e));
	}

	/** 0..1: how much storm it brings at the moment. */
	public float storm() {
		if (outcome == Outcome.COLLAPSE) return outcomeTicks < Outcome.WHITE ? 1 : .35f;
		if (outcome != null) return Math.max(0, .5f - outcomeTicks / 400f);
		float s = step();
		return MathHelper.clamp(s < 1 ? .05f * s : s < 2 ? .05f + .25f * (s - 1) : s < 3 ? .30f + .20f * (s - 2) : .50f + .28f * (s - 3), 0, 1) * (.45f + .55f * violence);
	}

	// ------------------------------------------------------------------ saving

	NbtCompound write() {
		NbtCompound n = new NbtCompound();
		n.putString("affected", affected.key);
		n.putString("target", target.key);
		n.putLong("seed", seed);
		n.putIntArray("length", length);
		n.putString("phase", phase.key());
		n.putInt("ticks", ticks);
		n.putFloat("stability", stability);
		if (outcome != null) n.putString("outcome", outcome.key());
		n.putInt("outcome_ticks", outcomeTicks);
		n.putInt("sealed", sealed);
		n.putInt("attempts", attempts);
		n.putBoolean("weather", weather);
		n.putIntArray("until", new int[]{untilRift, untilAnomaly, untilTremor});
		return n;
	}

	@Nullable
	public static Incursion read(NbtCompound n) {
		Earth a = Earth.byKey(n.getString("affected")), t = Earth.byKey(n.getString("target"));
		Phase p = Phase.byKey(n.getString("phase"));
		if (a == null || t == null || a == t || p == null) return null;
		Incursion i = new Incursion(a, t, n.getLong("seed"));
		int[] l = n.getIntArray("length"), u = n.getIntArray("until");
		if (l.length == i.length.length) for (int k = 0; k < l.length; k++) i.length[k] = Math.max(1, l[k]);
		if (u.length == 3) {
			i.untilRift = u[0];
			i.untilAnomaly = u[1];
			i.untilTremor = u[2];
		}
		i.phase = p;
		i.ticks = Math.max(0, n.getInt("ticks"));
		i.stability(n.getFloat("stability"));
		for (Outcome o : Outcome.values()) if (o.key().equals(n.getString("outcome"))) i.outcome = o;
		i.outcomeTicks = n.getInt("outcome_ticks");
		i.sealed = n.getInt("sealed");
		i.attempts = n.getInt("attempts");
		i.weather = n.getBoolean("weather");
		return i;
	}
}
