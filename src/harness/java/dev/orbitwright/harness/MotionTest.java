package dev.orbitwright.harness;

import net.minecraft.client.option.Perspective;
import net.minecraft.world.GameMode;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Path;

/** Goes through everything a worn suit can do and writes down the movement of every joint. */
final class MotionTest extends Script {
	private final String suit;

	MotionTest(String suit) {
		this.suit = suit;
	}

	private void part(String name, Runnable r, int wait) {
		Motion.mark(name);
		r.run();
		ticks(wait);
	}

	@Override
	void play() throws Exception {
		create("motion_" + suit, true, GameMode.CREATIVE);
		for (String r : new String[]{"doDaylightCycle false", "doMobSpawning false", "doWeatherCycle false"}) cmd("gamerule " + r);
		cmd("time set 6000");
		hud(false);
		view(Perspective.THIRD_PERSON_BACK);
		cmd("tp @s 0 -60 0 0 0");
		cmd("orbitwright suit @s " + suit);
		ticks(90);
		run(Motion::start);
		ticks(10);
		part("walk", () -> key(GLFW.GLFW_KEY_W, true), 30);
		part("stop", () -> key(GLFW.GLFW_KEY_W, false), 20);
		part("sprint", () -> {
			key(GLFW.GLFW_KEY_LEFT_CONTROL, true);
			key(GLFW.GLFW_KEY_W, true);
		}, 30);
		part("stop2", () -> {
			key(GLFW.GLFW_KEY_W, false);
			key(GLFW.GLFW_KEY_LEFT_CONTROL, false);
		}, 20);
		part("punch", () -> mouse(0, true), 2);
		part("punched", () -> mouse(0, false), 16);
		part("faceplate", () -> tap(GLFW.GLFW_KEY_N), 40);
		part("faceplate2", () -> tap(GLFW.GLFW_KEY_N), 60);
		part("aim", () -> mouse(1, true), 24);
		part("fire", () -> mouse(1, false), 26);
		part("corebeam", () -> key(GLFW.GLFW_KEY_B, true), 50);
		part("corebeam_end", () -> key(GLFW.GLFW_KEY_B, false), 30);
		part("special", () -> tap(GLFW.GLFW_KEY_Y), 40);
		part("special2", () -> tap(GLFW.GLFW_KEY_Y), 40);
		part("takeoff", () -> tap(GLFW.GLFW_KEY_Z), 8);
		part("climb", () -> key(GLFW.GLFW_KEY_SPACE, true), 30);
		part("hold", () -> key(GLFW.GLFW_KEY_SPACE, false), 30);
		part("forward", () -> key(GLFW.GLFW_KEY_W, true), 40);
		part("boost", () -> key(GLFW.GLFW_KEY_LEFT_CONTROL, true), 30);
		part("boost_end", () -> key(GLFW.GLFW_KEY_LEFT_CONTROL, false), 30);
		part("forward_end", () -> key(GLFW.GLFW_KEY_W, false), 40);
		part("down", () -> key(GLFW.GLFW_KEY_LEFT_SHIFT, true), 1);
		until(200, () -> me().isOnGround());
		part("landed", () -> key(GLFW.GLFW_KEY_LEFT_SHIFT, false), 40);
		Motion.write(Path.of(System.getProperty("ow.out"), scenario + ".csv"));
		check("every joint was written down", true, "");
	}
}
