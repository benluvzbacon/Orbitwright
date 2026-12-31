package dev.orbitwright.harness;

import dev.orbitwright.client.fx.Mixer;
import dev.orbitwright.registry.ModSounds;
import dev.orbitwright.suit.SuitFlag;
import dev.orbitwright.suit.SuitType;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.Sound;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.sound.SoundInstanceListener;
import net.minecraft.registry.Registries;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import net.minecraft.world.GameMode;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

/** Nothing may be heard twice the same way running, and nothing may drone on. */
final class SoundTest extends Script {
	private record Heard(String event, String file, float volume) { }

	private final List<Heard> heard = java.util.Collections.synchronizedList(new ArrayList<>());

	private void listen() {
		run(() -> mc.getSoundManager().registerListener((sound, set, range) -> {
			if (sound.getId().getNamespace().equals("orbitwright")) heard.add(new Heard(sound.getId().getPath(), sound.getSound().getIdentifier().getPath(), sound.getVolume()));
		}));
	}

	/** Longest run of the same recording of one event, leaving out what has only one. */
	private String repeats() {
		Map<String, String> last = new TreeMap<>();
		TreeSet<String> bad = new TreeSet<>();
		for (Heard h : List.copyOf(heard)) if (h.file.equals(last.put(h.event, h.file)) && h.file.matches(".*\\d")) bad.add(h.event);
		return bad.toString();
	}

	@Override
	void play() {
		create("sounds", true, GameMode.CREATIVE);
		// every sound event of the mod has its files, and what is heard often has several
		Map<Integer, List<String>> takes = new TreeMap<>();
		List<String> missing = new ArrayList<>();
		run(() -> {
			for (Identifier id : Registries.SOUND_EVENT.getIds()) {
				if (!id.getNamespace().equals("orbitwright")) continue;
				var set = mc.getSoundManager().get(id);
				if (set == null) {
					missing.add(id.getPath());
					continue;
				}
				TreeSet<String> files = new TreeSet<>();
				for (int i = 0; i < 60; i++) files.add(set.getSound(SoundInstance.createRandom()).getIdentifier().getPath());
				for (String f : files) if (mc.getResourceManager().getResource(Identifier.of("orbitwright", "sounds/" + f + ".ogg")).isEmpty()) missing.add(f);
				takes.computeIfAbsent(files.size(), k -> new ArrayList<>()).add(id.getPath());
			}
		});
		check("every sound exists", missing.isEmpty(), missing);
		check("what is heard again and again has several recordings", takes.getOrDefault(5, List.of()).size() >= 20 && takes.getOrDefault(3, List.of()).size() >= 25, takes);
		// never the same twice running
		List<String> twice = new ArrayList<>();
		run(() -> {
			for (SoundEvent e : new SoundEvent[]{ModSounds.PULSAR_FIRE, ModSounds.HEAVY_STEP, ModSounds.NANO_FLOW, ModSounds.RIG_CLAMP, ModSounds.EQUIP}) {
				Sound last = null;
				for (int i = 0; i < 400; i++) {
					Sound s = mc.getSoundManager().get(e.getId()).getSound(SoundInstance.createRandom());
					if (s == last) twice.add(e.getId().getPath());
					last = s;
				}
			}
		});
		check("the same recording is never chosen twice running", twice.isEmpty(), twice);
		// quieter when repeated, back to full after a rest
		Identifier probe = Identifier.of("orbitwright", "probe"), gun = Identifier.of("orbitwright", "pulsar_fire");
		float first = Mixer.tired(probe, 1000), last = 1, shots = 1;
		for (int i = 1; i < 12; i++) last = Mixer.tired(probe, 1000 + i * .25);
		for (int i = 0; i < 40; i++) shots = Mixer.tired(gun, 1000 + i * .3);
		float rested = Mixer.tired(probe, 1060);
		check("what repeats moves into the background and comes back after a rest", first == 1 && last < .55f && last > .3f && rested > .95f && shots > .7f, first + " " + last + " " + rested + " gun " + shots);
		run(Mixer::clear);
		listen();
		// a gantry at work: many different sounds
		SuitType t = SuitType.MK_3;
		cmd("orbitwright suit @s " + t.key);
		until(60, () -> worn() == 6);
		for (int i = 0; i < 14; i++) {
			hold(GLFW.GLFW_KEY_R, 3);
			ticks(9);
		}
		long bangs = heard.stream().filter(h -> h.event.equals("pulsar_fire")).count();
		check("firing again and again", bangs >= 6 && repeats().equals("[]"), bangs + " shots, repeats " + repeats());
		// a long flight: the engines settle down
		cmd("tp @s 0 100 0 0 0");
		tap(GLFW.GLFW_KEY_Z);
		until(20, () -> SuitFlag.FLYING.on(me()));
		key(GLFW.GLFW_KEY_W, true);
		ticks(40);
		float loud = loop("thruster_loop");
		ticks(200);
		float calm = loop("thruster_loop");
		run(() -> me().setYaw(me().getYaw() + 90));
		ticks(14);
		float turn = loop("thruster_loop");
		key(GLFW.GLFW_KEY_W, false);
		check("on a steady course the engines settle, in a turn they are back", calm > 0 && calm < loud * .72f && turn > calm * 1.15f, loud + " -> " + calm + " -> " + turn);
		check("air rushes by as well", heard.stream().anyMatch(h -> h.event.equals("thruster_air")), "");
		check("no recording was heard twice running in all that time", repeats().equals("[]"), repeats() + " of " + heard.size());
	}

	/** Volume of a loop that is playing. */
	private float loop(String name) {
		return call(() -> {
			float v = 0;
			for (SoundInstance s : ((dev.orbitwright.harness.mixin.SoundsAccessor) ((dev.orbitwright.harness.mixin.SoundManagerAccessor) mc.getSoundManager()).harness$system()).harness$playing()) if (s.getId().getPath().equals(name)) v = Math.max(v, s.getVolume());
			return v;
		});
	}
}
