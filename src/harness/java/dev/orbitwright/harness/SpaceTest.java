package dev.orbitwright.harness;

import dev.orbitwright.Orbitwright;
import dev.orbitwright.space.Space;
import dev.orbitwright.suit.*;
import dev.orbitwright.client.space.SpaceProbe;
import net.minecraft.client.option.Perspective;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;

/** 0 and 1: pictures of the way up at two render distances, 2: a real flight there and back, 3: rules, 4: superflat and other times of day. */
final class SpaceTest extends Script {
	private final int part;

	SpaceTest(int part) {
		this.part = part;
	}

	@Override
	void play() {
		switch (part) {
			case 0 -> climb(12);
			case 1 -> climb(32);
			case 2 -> up();
			case 5 -> down();
			case 3 -> rules();
			case 6 -> still();
			case 7 -> cube();
			default -> looks();
		}
	}

	private void at(double y, double yaw, double pitch) {
		cmd(String.format(Locale.ROOT, "tp @s 200.5 %.1f 100.5 %.1f %.1f", y, yaw, pitch));
		look(yaw, pitch);
		ticks(6);
	}

	private void climb(int distance) {
		run(() -> mc.options.getViewDistance().setValue(distance));
		create("space" + distance, false, GameMode.SPECTATOR);
		cmd("time set 3500");
		hud(false);
		at(110, 30, 40);
		long t0 = System.nanoTime();
		at(180, 30, 40);
		until(400, dev.orbitwright.client.space.SpaceProbe::charted);
		check("the server charts the world quickly", dev.orbitwright.client.space.SpaceProbe.charted(), (System.nanoTime() - t0) / 1000000 + " ms");
		ticks(distance > 20 ? 320 : 100);
		int[] heights = {180, 250, 290, 330, 380, 430, 480, 540, 620, 720, 850, 1000};
		for (int y : heights) {
			at(y, 30, y < 700 ? 42 : 72);
			shot(String.format("%04d", y));
		}
		if (distance > 20) return;
		at(1000, 30, 90);
		shot("down");
		at(1600, 200, 80);
		shot("far");
		at(1000, -90, -20);
		shot("up");
	}

	/** The Earth from higher and higher up. */
	private void cube() {
		create("space_cube", false, GameMode.SPECTATOR);
		cmd("time set 3500");
		hud(false);
		at(1000, 30, 60);
		until(900, () -> SpaceProbe.charted() && SpaceProbe.ready());
		ticks(40);
		at(1000, 30, 12);
		shot("edge");
		for (int y : new int[]{1250, 1450, 1800, 2400}) {
			at(y, 200, 75);
			shot("cube" + y);
		}
		at(3200, 20, 60);
		shot("whole");
		cmd("tp @s ~6000 ~ ~9000 150 62");
		ticks(8);
		shot("whole_aside");
		cmd("time set 11200");
		ticks(12);
		shot("whole_evening");
		cmd("time set 17500");
		ticks(12);
		shot("whole_night");
	}

	private static Vector3f below() {
		return SpaceProbe.below();
	}

	/** The Earth from orbit: it must neither shrink nor slide away when the pilot moves about. */
	private void still() {
		create("space_still", false, GameMode.SPECTATOR);
		cmd("time set 4000");
		hud(false);
		at(700, 30, 60);
		until(600, () -> SpaceProbe.charted() && SpaceProbe.ready());
		ticks(60);
		at(1100, 30, 35);
		ticks(40);
		shot("day");
		float size = call(SpaceProbe::earthSize);
		Vector3f from = call(SpaceTest::below);
		cmd("tp @s ~60 ~ ~ 30 35");
		ticks(4);
		float slid = (float) Math.toDegrees(call(SpaceTest::below).angle(from));
		check("60 blocks to the side move the land below by a tenth of a degree", slid < .12f, slid);
		shot("60_aside");
		cmd("tp @s ~ ~100 ~ 30 35");
		ticks(4);
		float after = call(SpaceProbe::earthSize);
		check("100 blocks up show a little more of it", after < size && after > size * .9f, size + " > " + after);
		shot("100_up");
		at(1200, 90, 12);
		cmd("time set 12200");
		ticks(24);
		shot("sunset");
		cmd("time set 14250");
		ticks(24);
		shot("last_light");
		cmd("time set 18000");
		at(1200, 90, 40);
		ticks(24);
		shot("night");
		check("dark in the shadow of the Earth", call(() -> mc.world.getSkyBrightness(1)) < .3f, call(() -> mc.world.getSkyBrightness(1)));
		cmd("time set 21750");
		at(1200, -90, 12);
		ticks(24);
		shot("sunrise");
		cmd("time set 12500");
		at(1200, 90, -20);
		ticks(24);
		shot("sun");
		at(1200, 212, -35);
		ticks(4);
		shot("moon");
		at(1200, 40, -40);
		ticks(4);
		shot("stars");
		at(2000, 0, 90);
		shot("straight_down");
	}

	private double speed() {
		return call(() -> new Vec3d(me().getX() - me().prevX, me().getY() - me().prevY, me().getZ() - me().prevZ).length() * 20);
	}

	private void up() {
		create("space_flight", false, GameMode.SURVIVAL);
		cmd("time set 5000");
		cmd("orbitwright suit @s mk_3");
		cmd("tp @s ~ 150 ~ 0 0");
		tap(GLFW.GLFW_KEY_SPACE);
		tap(GLFW.GLFW_KEY_SPACE);
		ticks(4);
		check("in flight", pilot(SuitFlag.FLYING::on), me().getY());
		look(0, -89);
		key(GLFW.GLFW_KEY_W, true);
		key(GLFW.GLFW_KEY_LEFT_CONTROL, true);
		int start = pilot(SuitManager::energy);
		long from = Harness.ticks;
		boolean there = until(1500, () -> me().getY() > 1010);
		double seconds = (Harness.ticks - from) / 20.0;
		shot("arrival");
		key(GLFW.GLFW_KEY_LEFT_CONTROL, false);
		key(GLFW.GLFW_KEY_W, false);
		check("an MK 3 reaches space on its own", there && pilot(SuitFlag.FLYING::on), String.format(Locale.ROOT, "%.0f s, %d > %d SE", seconds, start, pilot(SuitManager::energy)));
		ticks(3);
		double drift = speed();
		ticks(20);
		check("keeps drifting without thrust", speed() > drift * .6 && drift > 5, drift + " > " + speed());
		tap(GLFW.GLFW_KEY_H);
		ticks(30);
		check("hover holds position", speed() < 1, speed());
		check("air stays in the sealed suit", pilot(p -> p.getAir() == p.getMaxAir() && p.getHealth() == p.getMaxHealth()), "");
		check("advancement granted", pilot(p -> p.getAdvancementTracker().getProgress(p.server.getAdvancementLoader().get(Orbitwright.id("space"))).isDone()), "");
		look(20, 80);
		ticks(3);
		shot("planet_1st");
		view(Perspective.THIRD_PERSON_BACK);
		hud(false);
		look(20, 62);
		ticks(3);
		shot("planet_3rd");
		view(Perspective.THIRD_PERSON_FRONT);
		look(20, 15);
		ticks(3);
		shot("stars_3rd");
	}

	private void down() {
		create("space_return", false, GameMode.SURVIVAL);
		cmd("time set 5000");
		cmd("orbitwright suit @s mk_43");
		cmd("tp @s ~ 1080 ~ 0 60");
		ticks(20);
		tap(GLFW.GLFW_KEY_SPACE);
		tap(GLFW.GLFW_KEY_SPACE);
		ticks(4);
		check("takes off again from free fall in space", pilot(SuitFlag.FLYING::on), me().getY());
		look(0, 89);
		key(GLFW.GLFW_KEY_W, true);
		key(GLFW.GLFW_KEY_LEFT_CONTROL, true);
		until(600, () -> me().getY() < 800);
		shot("reentry_1st");
		view(Perspective.THIRD_PERSON_BACK);
		look(0, 60);
		until(600, () -> me().getY() < 740);
		shot("reentry");
		look(0, 80);
		view(Perspective.THIRD_PERSON_FRONT);
		until(600, () -> me().getY() < 640);
		shot("reentry_front");
		view(Perspective.THIRD_PERSON_BACK);
		look(0, 89);
		until(600, () -> me().getY() < 330);
		key(GLFW.GLFW_KEY_LEFT_CONTROL, false);
		key(GLFW.GLFW_KEY_W, false);
		view(Perspective.FIRST_PERSON);
		look(0, 40);
		ticks(40);
		shot("back_in_the_sky");
		look(0, 89);
		key(GLFW.GLFW_KEY_W, true);
		until(500, () -> me().getY() < 120 || me().isOnGround());
		key(GLFW.GLFW_KEY_W, false);
		key(GLFW.GLFW_KEY_LEFT_SHIFT, true);
		until(500, () -> me().isOnGround() || me().isTouchingWater());
		key(GLFW.GLFW_KEY_LEFT_SHIFT, false);
		ticks(10);
		look(0, 10);
		shot("landed");
		check("back on the ground unharmed", pilot(p -> p.isAlive() && p.getHealth() == p.getMaxHealth() && p.getY() < 150), pilot(p -> p.getY() + ", " + p.getHealth()));
	}

	private float health() {
		return pilot(p -> p.getHealth());
	}

	private double gravity() {
		return pilot(p -> p.getAttributeValue(EntityAttributes.GENERIC_GRAVITY));
	}

	private void rules() {
		create("space_rules", true, GameMode.SURVIVAL);
		cmd("time set 6000");
		double g = gravity();
		cmd("tp @s 0 1200 0 0 60");
		ticks(5);
		check("almost weightless in space", Math.abs(gravity() / g - .07) < .01 && pilot(Space::contains), gravity() + " of " + g);
		ticks(40);
		check("without a suit the air runs out", pilot(p -> p.getAir() < 150), pilot(p -> p.getAir()));
		ticks(40);
		double y0 = me().getY();
		ticks(20);
		check("sinks slowly", y0 - me().getY() > .3 && y0 - me().getY() < 7, y0 - me().getY() + " m/s");
		check("and then the vacuum hurts", health() < 20 && health() > 0, health());
		shot("no_suit");
		cmd("effect give @s minecraft:instant_health 1 5");
		cmd("orbitwright suit @s mk_50");
		ticks(60);
		float h = health();
		ticks(60);
		check("a sealed suit protects", health() >= h && pilot(p -> p.getAir() == p.getMaxAir()), health());
		cmd("tp @s 0 1200 0 0 60");
		tap(GLFW.GLFW_KEY_N);
		ticks(50);
		check("an open faceplate or stored suit does not", pilot(p -> !Space.sealed(p) && p.getAir() < p.getMaxAir()), pilot(p -> p.getAir()));
		tap(GLFW.GLFW_KEY_N);
		ticks(50);
		cmd("orbitwright suit @s mk_1");
		ticks(30);
		check("the MK 1 is not space-worthy", pilot(p -> !Space.sealed(p) && p.getAir() < p.getMaxAir()), pilot(p -> p.getAir()));
		cmd("orbitwright suit @s mk_85");
		cmd("tp @s 0 1200 0 0 60");
		ticks(5);
		quitToTitle();
		load("space_rules");
		ticks(20);
		check("still in space after reloading the world", pilot(Space::contains) && Math.abs(gravity() / g - .07) < .01 && me().getY() > 1100, me().getY());
		shot("reloaded");
		cmd("gamemode creative");
		cmd("execute in minecraft:the_nether run tp @s 0 1200 0");
		ticks(40);
		check("the Nether has no space above it", pilot(p -> !Space.contains(p)) && Math.abs(gravity() - g) < 1e-6, gravity());
		shot("nether");
		cmd("execute in minecraft:overworld run tp @s 0 200 0");
		ticks(30);
		check("normal weight below", Math.abs(gravity() - g) < 1e-6, gravity());
		cmd("gamemode survival");
		cmd("orbitwright suit @s mk_85");
		cmd("tp @s 0 1200 0");
		ticks(5);
		cmd("kill @s");
		ticks(30);
		run(() -> me().requestRespawn());
		ticks(30);
		check("normal weight after a respawn", Math.abs(gravity() - g) < 1e-6 && pilot(p -> p.isAlive() && p.getY() < 100), gravity());
	}

	private void looks() {
		run(() -> mc.options.getGraphicsMode().setValue(net.minecraft.client.option.GraphicsMode.FABULOUS));
		create("space_flat", true, GameMode.CREATIVE);
		cmd("time set 6000");
		cmd("gamemode spectator");
		hud(false);
		for (int y : new int[]{20, 40, 52, 60, 70, 150, 420, 1000}) {
			at(y, 30, y < 900 ? 42 : 76);
			ticks(10);
			shot(String.format("flat%04d", y));
		}
		for (int t : new int[]{12500, 18000, 23500}) {
			cmd("time set " + t);
			ticks(30);
			at(1000, 60, 74);
			shot("time" + t);
		}
		at(1000, 90, -30);
		shot("moonless");
		cmd("time set 18000");
		ticks(30);
		at(1000, 90, -78);
		shot("moon");
		cmd("weather rain");
		cmd("time set 6000");
		at(330, 30, 42);
		ticks(100);
		shot("rain");
		run(() -> dev.orbitwright.config.OwConfig.get().hud.spaceView = false);
		at(1000, 60, 74);
		shot("switched_off");
	}
}
