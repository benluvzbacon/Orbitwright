package dev.orbitwright.harness;

import dev.orbitwright.client.gfx.Pipeline;
import dev.orbitwright.client.gfx.Program;
import dev.orbitwright.client.gfx.ShadowMap;
import dev.orbitwright.client.horizon.Horizon;
import dev.orbitwright.config.OwConfig;
import net.minecraft.client.option.Perspective;
import net.minecraft.registry.RegistryKey;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameMode;
import net.minecraft.world.Heightmap;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeKeys;

import java.util.Locale;

/** Light, shadows, water and clouds. 0: a day in the forest, 1: night, caves and lamps, 2: water and rain, 3: other quality levels, 4: speed. */
final class LightTest extends Script {
	private final int part;

	LightTest(int part) {
		this.part = part;
	}

	private BlockPos spot = BlockPos.ORIGIN;

	/** Looks for a place in this biome and goes there. */
	private void go(RegistryKey<Biome> biome) {
		BlockPos p = world(w -> {
			var hit = w.locateBiome(b -> b.matchesKey(biome), new BlockPos(0, 64, 0), 4000, 32, 64);
			return hit == null ? new BlockPos(200, 64, 100) : hit.getFirst();
		});
		spot = world(w -> {
			BlockPos.Mutable q = new BlockPos.Mutable();
			for (int i = 0; i < 400; i++) {                                        // a clearing: open ground all around, going outwards in a spiral
				double r = 6 * Math.sqrt(i), a = i * 2.4;
				q.set(p.getX() + r * Math.cos(a), 0, p.getZ() + r * Math.sin(a));
				boolean open = true;
				int y = 0;
				for (int k = 0; k < 5 && open; k++) {
					BlockPos at = q.add(k == 1 ? 2 : k == 2 ? -2 : 0, 0, k == 3 ? 2 : k == 4 ? -2 : 0);
					w.getChunk(at);
					BlockPos top = w.getTopPosition(Heightmap.Type.MOTION_BLOCKING, at);
					var ground = w.getBlockState(top.down());
					open = top.getY() > 63 && (ground.isOf(net.minecraft.block.Blocks.GRASS_BLOCK) || ground.isOf(net.minecraft.block.Blocks.SAND));
					if (k == 0) y = top.getY();
				}
				if (open) return new BlockPos(q.getX(), y, q.getZ());
			}
			return p.withY(90);
		});
		cmd(String.format(Locale.ROOT, "tp @s %d.5 %d %d.5", spot.getX(), spot.getY(), spot.getZ()));
	}

	private void up(double y) {
		cmd(String.format(Locale.ROOT, "tp @s %d.5 %.1f %d.5", spot.getX(), spot.getY() + y, spot.getZ()));
		ticks(10);
	}

	private void face(double yaw, double pitch) {
		look(yaw, pitch);
		ticks(14);
	}

	@Override
	void play() {
		String name = "light_" + part;
		run(() -> {
			OwConfig.get().graphics.shaders = 2;
			mc.options.getViewDistance().setValue(12);
		});
		create(name, false, part == 0 || part == 1 ? GameMode.CREATIVE : GameMode.SPECTATOR);
		hud(false);
		cmd("time set 2500");
		if (part == 6) {
			worlds();
			return;
		}
		go(part == 2 ? BiomeKeys.BEACH : part == 3 ? BiomeKeys.PLAINS : BiomeKeys.FOREST);
		until(500, () -> Horizon.complete() > .9f);
		ticks(100);
		check("the light of the mod is on", call(Pipeline::active) && !call(Program::anyBroken), "");
		switch (part) {
			case 0 -> day();
			case 1 -> night();
			case 2 -> water();
			case 3 -> levels();
			case 5 -> weather();
			case 7 -> why();
			default -> speed();
		}
	}

	private void day() {
		check("there is a shadow map", call(ShadowMap::ready), "");
		cmd("orbitwright suit @s mk_3");
		cmd("summon cow ~3 ~ ~4 {NoAI:1b}");
		cmd("summon villager ~-2 ~ ~5 {NoAI:1b}");
		face(20, 8);
		shot("first");
		face(20, 45);
		shot("own_shadow");
		view(Perspective.THIRD_PERSON_BACK);
		face(20, 12);
		shot("third");
		view(Perspective.THIRD_PERSON_FRONT);
		face(200, 5);
		shot("front");
		view(Perspective.FIRST_PERSON);
		cmd("gamemode spectator");
		up(22);
		face(60, 12);
		shot("above");
		face(-90, -18);
		shot("clouds");
		up(90);
		face(-60, 15);
		shot("high");
		up(190);
		face(-60, 2);
		shot("in_clouds");
		up(330);
		face(-60, 25);
		shot("over_clouds");
		up(22);
		cmd("time set 12100");
		ticks(30);
		face(90, 2);
		shot("sunset");
		cmd("time set 23500");
		ticks(30);
		face(-90, 4);
		shot("sunrise");
	}

	private void night() {
		cmd("time set 18000");
		ticks(40);
		face(20, 5);
		shot("night");
		face(20, -40);
		shot("stars");
		cmd("setblock ~3 ~ ~3 lantern");
		cmd("setblock ~-3 ~ ~4 glowstone");
		cmd("setblock ~0 ~ ~6 campfire");
		cmd("fill ~-1 ~ ~8 ~1 ~ ~8 sea_lantern");
		ticks(20);
		face(0, 12);
		shot("lamps");
		cmd("tp @s ~ 20 ~");
		cmd("fill ~-6 ~-1 ~-6 ~6 ~5 ~10 stone hollow");
		cmd("fill ~-5 ~ ~-5 ~5 ~4 ~9 air");
		cmd("setblock ~4 ~ ~6 torch");
		cmd("setblock ~-4 ~ ~2 lava");
		cmd("orbitwright suit @s mk_3");
		cmd("summon zombie ~2 ~ ~5 {NoAI:1b}");
		ticks(40);
		face(0, 8);
		shot("cave");
		view(Perspective.THIRD_PERSON_FRONT);
		face(180, 5);
		shot("cave_suit");
	}

	private void water() {
		up(4);
		for (int i = 0; i < 4; i++) {
			face(45 + 90 * i, 10);
			shot("shore_" + i);
		}
		up(1);
		cmd("time set 11200");
		ticks(20);
		face(90, 6);
		shot("evening");
		cmd("time set 6000");
		cmd("weather rain");
		ticks(160);
		face(135, 10);
		shot("rain");
		cmd("weather thunder");
		ticks(120);
		face(45, 0);
		shot("thunder");
		cmd("weather clear");
	}

	/** Rain, storm, the other worlds, the pages of settings, and the earpiece from close by. */
	private void weather() {
		up(8);
		cmd("weather rain 6000");
		ticks(120);
		face(30, 4);
		shot("rain");
		cmd("time set 18000");
		cmd("weather thunder 6000");
		ticks(120);
		face(30, 2);
		shot("storm");
		cmd("weather clear");
		cmd("time set 2500");
		for (int i = 0; i < 3; i++) {
			run(() -> mc.setScreen(new dev.orbitwright.client.screen.ConfigScreen(null)));
			ticks(3);
			double x = call(() -> screen().width / 2.0 - 190 + 196 + 28), y = call(() -> Math.max(4, screen().height / 2.0 - 90) + 8);
			click(x + i * 60, y, 0);
			ticks(6);
			shot("settings_" + i);
			close();
		}
		check("settings still say what they said", call(() -> OwConfig.get().graphics.shaders) == 2 && call(() -> OwConfig.get().hud.visible), "");
		cmd("gamemode creative");
		up(0);
		pilot(p -> p.getInventory().insertStack(5, new net.minecraft.item.ItemStack(dev.orbitwright.registry.ModItems.EARPIECE)));
		ticks(20);
		run(() -> mc.options.getFov().setValue(30));
		view(Perspective.THIRD_PERSON_FRONT);
		look(40, 0);
		run(() -> me().bodyYaw = me().prevBodyYaw = 40);
		ticks(30);
		run(() -> {
			me().setHeadYaw(-5);
			me().prevHeadYaw = -5;
		});
		shot("earpiece");
		run(() -> mc.options.getFov().setValue(70));
		view(Perspective.FIRST_PERSON);
		cmd("gamemode spectator");
		check("no picture went wrong", !call(Program::anyBroken), "");
	}

	/** Nether and End: next to the game's own picture of the same place. */
	private void worlds() {
		cmd("execute in minecraft:the_nether run tp @s 8 60 8 30 10");
		until(300, () -> mc.world.getRegistryKey() == net.minecraft.world.World.NETHER);
		both("nether", 30, 10);
		cmd("execute in minecraft:the_end run tp @s 60 75 0 90 10");
		until(300, () -> mc.world.getRegistryKey() == net.minecraft.world.World.END);
		both("end", 90, 10);
		both("end_down", 90, 60);
		check("no picture went wrong", !call(Program::anyBroken), "");
	}

	private void both(String name, double yaw, double pitch) {
		ticks(40);
		until(400, () -> mc.worldRenderer.isTerrainRenderComplete());
		for (int l = 0; l <= 2; l += 2) {
			int level = l;
			run(() -> OwConfig.get().graphics.shaders = level);
			ticks(40);
			face(yaw, pitch);
			shot(name + "_" + l);
		}
	}

	private void levels() {
		up(12);
		face(30, 12);
		for (int l = 0; l < 4; l++) {
			int level = l;
			run(() -> OwConfig.get().graphics.shaders = level);
			ticks(50);
			check("level " + l, call(Pipeline::active) == l > 0 && !call(Program::anyBroken), "");
			shot("level_" + l);
		}
	}

	/** Not a test: which part of the picture costs how much, and what the render thread is busy with. The answer is in the log. */
	private void why() {
		run(() -> {
			mc.options.getMaxFps().setValue(260);
			mc.options.getEnableVsync().setValue(false);
			mc.options.getViewDistance().setValue(12);
		});
		up(8);
		face(30, 6);
		ticks(200);
		var g = OwConfig.get().graphics;
		var hud = OwConfig.get().hud;
		for (int round = 0; round < 2; round++) for (String what : new String[]{"all", "no land", "no tracker", "no clouds", "no gui", "nothing"}) {
			run(() -> {
				g.shaders = 0;
				g.horizon = what.equals("no land") || what.equals("nothing") ? 0 : 3;
				hud.questTracker = !what.equals("no tracker") && !what.equals("nothing");
				g.clouds = !what.equals("no clouds") && !what.equals("nothing");
				mc.options.hudHidden = what.equals("no gui") || what.equals("nothing");
			});
			ticks(what.equals("no clouds") ? 160 : 40);
			float sum = 0;
			for (int i = 0; i < 3; i++) {
				ticks(20);
				sum += call(() -> mc.getCurrentFps());
			}
			check("level 0, " + what, true, Math.round(sum / 3) + " fps");
		}
		run(() -> { g.horizon = 3; hud.questTracker = true; g.clouds = true; mc.options.hudHidden = false; });
		ticks(100);
		Thread t = call(Thread::currentThread);
		java.util.Map<String, Integer> top = new java.util.HashMap<>(), leaf = new java.util.HashMap<>();
		for (int i = 0; i < 3000; i++) {
			var st = t.getStackTrace();
			if (st.length > 0) leaf.merge(st[0].getClassName().replaceAll(".*[.]", "") + "." + st[0].getMethodName(), 1, Integer::sum);
			java.util.Set<String> seen = new java.util.HashSet<>();
			for (var e : st) if (seen.add(e.getClassName() + "." + e.getMethodName())) top.merge(e.getClassName().replaceAll(".*[.]", "") + "." + e.getMethodName(), 1, Integer::sum);
			sleep(1);
		}
		top.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(60).forEach(e -> System.out.println("[why] " + e));
		leaf.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(25).forEach(e -> System.out.println("[leaf] " + e));
	}

	private void speed() {
		run(() -> {
			mc.options.getMaxFps().setValue(260);
			mc.options.getEnableVsync().setValue(false);
		});
		up(8);
		face(30, 6);
		for (int distance : new int[]{12, 24}) {
			run(() -> mc.options.getViewDistance().setValue(distance));
			ticks(distance > 12 ? 500 : 60);
			for (int l = 0; l < 4; l++) {
				int level = l;
				run(() -> OwConfig.get().graphics.shaders = level);
				ticks(40);
				float sum = 0;
				for (int i = 0; i < 4; i++) {
					ticks(20);
					sum += call(() -> mc.getCurrentFps());
				}
				check("fast enough at level " + l + ", " + distance + " chunks", sum / 4 > (l < 2 ? 60 : 45), Math.round(sum / 4) + " fps");
			}
		}
	}
}
