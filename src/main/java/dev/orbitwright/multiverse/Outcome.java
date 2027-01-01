package dev.orbitwright.multiverse;

import net.minecraft.text.Text;

/** How an incursion ends, and how many ticks that takes to watch. */
public enum Outcome {
	/** Reality held: the other Earth slides past. */
	PREVENTED(520),
	/** A Reality Stabilizer has pushed it away. */
	STABILIZED(620),
	/** The Earthbreaker has destroyed the other Earth. */
	SEVERED(900),
	/** Both Earths meet. */
	COLLAPSE(1340);

	/** COLLAPSE: the picture is white from here to there, and whatever changes in the world changes then. */
	public static final int WHITE = 940, AWAKE = 1120;
	/** COLLAPSE as it is seen from space: our Earth begins to glow, the two touch and break. Whoever is out there finds a new Earth in the end. */
	public static final int GLOW = 520, TOUCH = 700;
	/** SEVERED: the beam leaves the ground, the other Earth breaks, it is gone. */
	public static final int STRIKE = 120, BREAK = 380, GONE = 700;

	public final int ticks;

	Outcome(int ticks) {
		this.ticks = ticks;
	}

	public String key() {
		return name().toLowerCase(java.util.Locale.ROOT);
	}

	public Text title() {
		return Text.translatable("incursion.orbitwright.outcome." + key());
	}
}
