package dev.orbitwright.harness;

import dev.orbitwright.client.suit.SuitAnim;
import dev.orbitwright.config.OwConfig;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
import net.minecraft.client.option.Perspective;
import net.minecraft.world.GameMode;
import org.lwjgl.glfw.GLFW;

/** Nanites pouring over the body, back into their housing, and growing a shield and a blade. */
final class NanoTest extends Script {
	private final int part;

	NanoTest(int part) {
		this.part = part;
	}

	private float reveal(SuitSlot s) {
		return call(() -> SuitAnim.of(me()).reveal(s, 0));
	}

	private void film(String name, int frames, int every) {
		for (int i = 0; i < frames; i++) {
			shot(name + "_" + String.format("%02d", i));
			ticks(every - 1);
		}
	}

	@Override
	void play() {
		create("nano", true, GameMode.CREATIVE);
		cmd("time set " + (part == 1 ? 18000 : 6000));
		if (part == 2) run(() -> OwConfig.get().graphics.shaders = 0);
		cmd("tp @s 0 -60 0 20 8");
		hud(false);
		run(() -> mc.options.getFov().setValue(38));
		view(Perspective.THIRD_PERSON_FRONT);
		ticks(10);
		SuitType t = part == 1 ? SuitType.MK_85 : SuitType.MK_50;
		cmd("orbitwright suit @s " + t.key);
		until(20, () -> SuitAnim.of(me()).reveal(SuitSlot.CHEST, 0) > 0);
		film("form", 16, 3);
		check("closed all over at the end", until(20, () -> SuitAnim.of(me()).reveal(SuitSlot.HELMET, 0) == 1 && SuitAnim.of(me()).reveal(SuitSlot.CHEST, 0) == 1), reveal(SuitSlot.HELMET));
		ticks(20);
		tap(GLFW.GLFW_KEY_N);
		film("house", 12, 3);
		ticks(20);
		shot("housed");
		check("everything but the housing is gone", reveal(SuitSlot.LEFT_ARM) == 0 && reveal(SuitSlot.CHEST) > .1f && reveal(SuitSlot.CHEST) < .2f, reveal(SuitSlot.CHEST));
		tap(GLFW.GLFW_KEY_N);
		film("open", 13, 3);
		check("it opens again", until(30, () -> SuitAnim.of(me()).reveal(SuitSlot.CHEST, 0) == 1 && SuitAnim.of(me()).reveal(SuitSlot.HELMET, 0) == 1), reveal(SuitSlot.HELMET));
		// and once more without pictures, which take time themselves
		ticks(20);
		tap(GLFW.GLFW_KEY_N);
		until(120, () -> SuitAnim.of(me()).reveal(SuitSlot.LEFT_ARM, 0) == 0);
		ticks(20);
		int from = me().age;
		tap(GLFW.GLFW_KEY_N);
		boolean open = until(120, () -> SuitAnim.of(me()).reveal(SuitSlot.CHEST, 0) == 1 && SuitAnim.of(me()).reveal(SuitSlot.HELMET, 0) == 1);
		int took = me().age - from;
		check("it opens in about two seconds", open && took >= 20 && took < 60, took + " ticks");
		// only one component, on a suit that is already on
		pilot(p -> {
			dev.orbitwright.suit.SuitManager.setLoadout(p, dev.orbitwright.suit.SuitLoadout.EMPTY);
			return null;
		});
		ticks(50);
		ticks(5);
		run(() -> mc.options.getFov().setValue(34));
		cmd("tp @s 0 -60 0 20 " + (part == 1 ? 14 : 8));
		cmd("orbitwright suit @s " + t.key);
		ticks(60);
		key(GLFW.GLFW_KEY_Y, true);
		film("tool", 7, 2);
		ticks(10);
		shot("tool_done");
		view(Perspective.THIRD_PERSON_BACK);
		shot("tool_back");
		view(Perspective.FIRST_PERSON);
		hud(true);
		run(() -> mc.options.getFov().setValue(70));
		ticks(10);
		shot("tool_own");
		key(GLFW.GLFW_KEY_Y, false);
		tap(GLFW.GLFW_KEY_N);
		ticks(50);
		tap(GLFW.GLFW_KEY_N);
		film("own", 8, 4);
	}
}
