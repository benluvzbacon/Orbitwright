package dev.orbitwright.client.fx;

import dev.orbitwright.Orbitwright;
import net.minecraft.client.sound.Sound;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.sound.TickableSoundInstance;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.random.Random;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Keeps the sounds of the mod from getting on people's nerves: the same recording never plays twice running, each time it is a
 * little higher or lower, and what is heard over and over moves into the background until it has been quiet for a while.
 */
public final class Mixer {
	/** Signals and melodies: always the same, always as loud. */
	private static final Set<String> SIGNALS = Set.of("alarm", "lock_on", "ui_click", "hud_boot", "jim_chime", "jim_talk", "gantry_complete", "forge_triumph", "orbital_request", "orbital_track", "recall", "suit_boot", "suit_boot_old");
	/** Weapons keep their punch. */
	private static final Set<String> WEAPONS = Set.of("pulsar_fire", "pulsar_impact", "missile_launch", "corebeam_charge", "slam", "sonic_boom");
	/** seconds after which half of it is forgotten */
	private static final double FORGET = 5;

	private static final class Ear {
		float load;
		double last;
	}

	private static final Map<Identifier, Ear> HEARD = new HashMap<>();
	private static final Random RANDOM = Random.create();

	public static boolean ours(Identifier id) {
		return id != null && id.getNamespace().equals(Orbitwright.ID);
	}

	/** How loud a sound that begins now is to be. */
	public static float volume(SoundInstance s, float volume) {
		if (!ours(s.getId()) || s instanceof TickableSoundInstance || SIGNALS.contains(s.getId().getPath())) return volume;
		return volume * tired(s.getId(), System.nanoTime() / 1e9);
	}

	/** 1 for something new, less the more often it was heard lately. Counts as hearing it. */
	public static float tired(Identifier id, double now) {
		Ear e = HEARD.computeIfAbsent(id, k -> new Ear());
		e.load *= (float) Math.pow(.5, Math.max(0, now - e.last) / FORGET);
		e.last = now;
		float k = 1 / (1 + .22f * Math.max(0, e.load - 1.5f));
		e.load++;
		return Math.max(WEAPONS.contains(id.getPath()) ? .72f : .36f, k);
	}

	public static float pitch(SoundInstance s, float pitch) {
		if (!ours(s.getId()) || s instanceof TickableSoundInstance || SIGNALS.contains(s.getId().getPath())) return pitch;
		return MathHelper.clamp(pitch * (1 + (RANDOM.nextFloat() - .5f) * .07f), .5f, 2);
	}

	/** Another recording than last time, if there is one. */
	public static Sound other(Sound pick, Sound last, java.util.function.Supplier<Sound> again) {
		for (int i = 0; i < 12 && pick == last; i++) pick = again.get();
		return pick;
	}

	public static void clear() {
		HEARD.clear();
	}

	private Mixer() {}
}
