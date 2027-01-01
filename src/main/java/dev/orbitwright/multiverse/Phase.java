package dev.orbitwright.multiverse;

import net.minecraft.text.Text;
import org.jetbrains.annotations.Nullable;

/** The way of an incursion. Each phase has the part of reality's stability it takes when nobody does anything. */
public enum Phase {
	ANOMALIES(8), INSTABILITY(18), EMERGENCE(30), CRITICAL(36), FINAL(8);

	public static final Phase[] ALL = values();
	public final float loss;

	Phase(float loss) {
		this.loss = loss;
	}

	public String key() {
		return name().toLowerCase(java.util.Locale.ROOT);
	}

	public int number() {
		return ordinal() + 1;
	}

	@Nullable
	public Phase next() {
		return this == FINAL ? null : ALL[ordinal() + 1];
	}

	public Text title() {
		return Text.translatable("incursion.orbitwright.phase." + key());
	}

	@Nullable
	public static Phase byKey(String key) {
		for (Phase p : ALL) if (p.key().equals(key)) return p;
		return null;
	}
}
