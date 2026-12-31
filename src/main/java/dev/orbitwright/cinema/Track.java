package dev.orbitwright.cinema;

import java.util.ArrayList;
import java.util.List;

/** Several values over time, given by keyframes. The easing of a key shapes the way towards it. */
public final class Track {
	public enum Ease {
		LINEAR, SMOOTH, IN, OUT, BACK, JERK;

		public float at(float t) {
			return switch (this) {
				case LINEAR -> t;
				case SMOOTH -> t * t * (3 - 2 * t);
				case IN -> t * t;
				case OUT -> 1 - (1 - t) * (1 - t);
				case BACK -> {                                               // a little too far, then back
					float u = t - 1;
					yield u * u * (2.4f * u + 1.4f) + 1;
				}
				case JERK -> {                                               // old machinery: starts and stops
					float s = t * 4, i = (float) Math.floor(s), f = Math.min(1, (s - i) * 1.6f);
					yield Math.min(1, (i + f * f * (3 - 2 * f)) / 4);
				}
			};
		}
	}

	private record Key(float t, Ease ease, float[] v) { }

	private final List<Key> keys = new ArrayList<>();

	/** Keys must be added in order of time. */
	public Track key(float t, Ease ease, float... v) {
		if (!keys.isEmpty() && keys.getLast().t >= t) throw new IllegalArgumentException("key at " + t + " after " + keys.getLast().t);
		keys.add(new Key(t, ease, v.clone()));
		return this;
	}

	public float[] last() {
		return keys.getLast().v.clone();
	}

	public float end() {
		return keys.getLast().t;
	}

	public void get(float t, float[] out) {
		Key a = keys.getFirst(), b = a;
		for (Key k : keys) {
			b = k;
			if (k.t >= t) break;
			a = k;
		}
		float f = a == b || t >= b.t ? 1 : t <= a.t ? 0 : b.ease.at((t - a.t) / (b.t - a.t));
		for (int i = 0; i < out.length; i++) out[i] = a.v[i] + (b.v[i] - a.v[i]) * f;
	}

	public float get(float t) {
		float[] v = new float[1];
		get(t, v);
		return v[0];
	}

	public static float clamp(float v) {
		return v < 0 ? 0 : v > 1 ? 1 : v;
	}

	/** 0 before {@code from}, 1 after {@code to}. */
	public static float ramp(float from, float to, float t) {
		return clamp((t - from) / (to - from));
	}

	/** 0 - 1 - 0 between {@code from} and {@code to}. */
	public static float bump(float from, float to, float t) {
		return (float) Math.sin(ramp(from, to, t) * Math.PI);
	}

	public static float smooth(float from, float to, float t) {
		return Ease.SMOOTH.at(ramp(from, to, t));
	}
}
