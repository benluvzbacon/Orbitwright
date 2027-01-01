package dev.orbitwright.harness;

import dev.orbitwright.config.OwConfig;
import net.minecraft.client.option.Perspective;
import net.minecraft.world.GameMode;
import org.lwjgl.glfw.GLFW;

/** Moving lights, mirrors and the graphics presets. */
final class LampTest extends Script {
	private final String part;

	LampTest(String part) {
		this.part = part;
	}

	@Override
	void play() {
		create("lamp_" + part, true, GameMode.CREATIVE);
		cmd("gamerule doDaylightCycle false");
		cmd("gamerule doMobSpawning false");
		cmd("gamerule doWeatherCycle false");
		cmd("orbitwright weather clear");
		cmd("time set " + (part.equals("presets") ? 3000 : 18000));
		// a hall of polished things
		cmd("fill -12 -61 -4 12 -61 24 polished_andesite");
		cmd("fill -12 -60 16 12 -52 16 iron_block");
		cmd("fill -12 -60 10 -12 -54 16 gold_block");
		cmd("fill 12 -60 8 12 -54 16 glass");
		cmd("fill -3 -61 4 3 -61 9 water");
		cmd("fill 6 -60 12 7 -58 13 polished_blackstone");
		cmd("setblock -8 -60 12 glowstone");
		cmd("fill -5 -60 14 -5 -57 14 red_wool");
		cmd("orbitwright suit @s mk_43");
		cmd("orbitwright charge @s");
		ticks(20);
		if (part.equals("night")) night();
		else presets();
	}

	private void night() {
		hud(false);
		cmd("tp @s 0 -60 1 0 8");
		ticks(40);
		shot("hall");
		said("hall");
		view(Perspective.THIRD_PERSON_BACK);
		cmd("tp @s 0 -60 11 0 6");
		ticks(30);
		shot("reactor");
		tap(GLFW.GLFW_KEY_Z);
		key(GLFW.GLFW_KEY_SPACE, true);
		ticks(12);
		key(GLFW.GLFW_KEY_SPACE, false);
		ticks(10);
		shot("thrusters");
		said("thrusters");
		view(Perspective.FIRST_PERSON);
		cmd("tp @s 0 -59 2 0 4");
		ticks(10);
		key(GLFW.GLFW_KEY_R, true);
		ticks(24);
		shot("charge");
		said("charge");
		key(GLFW.GLFW_KEY_R, false);
		ticks(2);
		shot("bolt");
		said("bolt");
		ticks(20);
		// the same without moving lights
		run(() -> OwConfig.get().graphics.lighting = 0);
		ticks(20);
		key(GLFW.GLFW_KEY_R, true);
		ticks(24);
		shot("charge_plain");
		key(GLFW.GLFW_KEY_R, false);
		run(() -> OwConfig.get().graphics.lighting = 2);
		cmd("time set 4000");
		cmd("tp @s 2 -60 3 10 8");
		ticks(40);
		shot("day");
		cmd("orbitwright weather storm");
		ticks(260);
		shot("wet");
	}

	private void said(String what) {
		System.out.println("[harness] lamps at " + what + ": " + call(() -> dev.orbitwright.client.gfx.Lamps.now()) + " flags " + call(() -> java.util.Arrays.stream(dev.orbitwright.suit.SuitFlag.values()).filter(f -> f.on(mc.player)).toList()) + " at " + call(() -> mc.player.getPos()) + " mode " + call(() -> mc.interactionManager.getCurrentGameMode()) + " energy " + call(() -> dev.orbitwright.suit.SuitLoadout.of(mc.player).suit()));
	}

	private void presets() {
		hud(false);
		cmd("tp @s 0 -60 -2 10 2");
		ticks(60);
		for (int i = 0; i < 4; i++) {
			int level = i;
			run(() -> OwConfig.get().graphics.apply(level));
			ticks(60);
			check("preset " + i + " is recognised", call(() -> OwConfig.get().graphics.preset()) == i, call(() -> OwConfig.get().graphics.preset()));
			shot("preset_" + i);
		}
		run(() -> OwConfig.get().graphics.bloom = false);
		check("an own choice is called one", call(() -> OwConfig.get().graphics.preset()) == 4, "");
		run(() -> OwConfig.get().graphics.apply(2));
	}
}
