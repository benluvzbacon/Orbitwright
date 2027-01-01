package dev.orbitwright.harness;

import dev.orbitwright.client.weather.Bolts;
import dev.orbitwright.client.weather.Weather;
import dev.orbitwright.config.OwConfig;
import dev.orbitwright.weather.Skies;
import dev.orbitwright.weather.Tornado;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;

/** Clear sky, grey sky, rain, storm, lightning and tornadoes. */
final class WeatherTest extends Script {
	private final String part;

	WeatherTest(String part) {
		this.part = part;
	}

	/** Runs the slow changes of the sky in a moment. */
	private void settle(String kind) {
		cmd("orbitwright weather " + kind);
		world(w -> {
			Skies s = Skies.get(w);
			for (int i = 0; i < 1600; i++) s.forward(w);
			return null;
		});
		ticks(160);
	}

	@Override
	void play() {
		create("weather_" + part, !part.equals("look") && !part.equals("fps"), part.equals("rules") ? GameMode.SURVIVAL : GameMode.CREATIVE);
		cmd("gamerule doDaylightCycle false");
		cmd("gamerule doMobSpawning false");
		cmd("gamerule doWeatherCycle false");
		ticks(10);
		switch (part) {
			case "look" -> looks();
			case "tornado" -> tornado();
			case "plain" -> plain();
			case "fps" -> speed();
			default -> rules();
		}
	}

	private void looks() {
		hud(false);
		cmd("gamemode spectator");
		cmd("tp @s 0 125 0");
		cmd("time set 4000");
		look(40, -8);
		ticks(100);
		for (String k : new String[]{"clear", "overcast", "rain", "storm"}) {
			settle(k);
			look(40, -8);
			ticks(20);
			shot(k);
		}
		check("the storm reaches the client", Weather.storm(1) > .4f, Weather.storm(1));
		cmd("tp @s 0 270 0");
		look(40, 4);
		ticks(60);
		shot("storm_inside");
		cmd("tp @s 0 760 0");
		look(40, 24);
		ticks(60);
		shot("storm_above");
		settle("clear");
		look(40, 18);
		shot("clear_above");
		cmd("tp @s 0 125 0");
		cmd("time set 12700");
		look(95, -6);
		ticks(60);
		shot("evening");
	}

	/** Without volumetric clouds, and without any shaders of the mod. */
	private void plain() {
		hud(false);
		cmd("gamemode spectator");
		cmd("tp @s 0 -54 0 0 -18");
		cmd("time set 4000");
		cmd("orbitwright weather storm");
		cmd("orbitwright tornado 70 1.1");
		ticks(220);
		face(-20);
		run(() -> OwConfig.get().graphics.clouds = false);
		ticks(60);
		face(-20);
		ticks(10);
		shot("no_clouds");
		run(() -> OwConfig.get().graphics.shaders = 0);
		ticks(60);
		face(-20);
		ticks(10);
		shot("no_shaders");
		cmd("incursion start critical");
		ticks(120);
		shot("no_shaders_incursion");
		check("nothing breaks without them", call(() -> mc.world != null), "");
	}

	/** Pictures per second of every preset, over real land. */
	private void speed() {
		run(() -> {
			mc.options.getMaxFps().setValue(260);
			mc.options.getEnableVsync().setValue(false);
			mc.options.getViewDistance().setValue(12);
		});
		cmd("gamemode spectator");
		cmd("tp @s 0 110 0");
		cmd("time set 4000");
		look(40, -4);
		ticks(300);
		for (String k : new String[]{"clear", "storm", "incursion"}) {
			if (!k.equals("incursion")) settle(k);
			else {
				settle("clear");
				cmd("incursion start critical");
			}
			if (k.equals("storm")) cmd("orbitwright tornado 110 1");
			ticks(80);
			for (int i = 0; i < 4; i++) {
				int level = i;
				run(() -> OwConfig.get().graphics.apply(level));
				ticks(40);
				float sum = 0;
				for (int j = 0; j < 3; j++) {
					ticks(20);
					sum += call(() -> mc.getCurrentFps());
				}
				check(k + ", preset " + level, sum / 3 > (level == 3 ? 30 : 45), Math.round(sum / 3) + " fps");
			}
		}
	}

	private void tornado() {
		hud(false);
		cmd("gamemode spectator");
		cmd("tp @s 0 -54 0 0 -18");
		cmd("time set 4000");
		cmd("orbitwright weather storm");
		cmd("orbitwright tornado 90 1.1");
		ticks(200);
		for (int i = 0; i < 4; i++) {
			face(-20);
			ticks(25);
			shot("t" + i);
		}
		double d = Weather.nearest(Vec3d.ZERO, 1).isEmpty() ? 999 : Weather.nearest(Vec3d.ZERO, 1).getFirst().at(1).horizontalLength();
		check("it is seen", d < 200, d);
		cmd("tp @s 0 -40 0");
		// next to it
		world(w -> {
			Tornado t = Skies.get(w).tornadoes().iterator().next();
			t.x = 25;
			t.z = 25;
			return null;
		});
		ticks(80);
		face(-30);
		ticks(10);
		shot("near");
		int was = Bolts.seen;
		for (int i = 0; i < 40 && Bolts.seen < was + 3; i++) ticks(10);
		check("lightning in the storm", Bolts.seen > was, Bolts.seen - was);
		// lightning seen from the side, at the moment it flares up
		for (int i = 0; i < 3; i++) {
			int k = i;
			look(180, -12);
			server(s -> {
				Skies.bolt(s.getOverworld(), new dev.orbitwright.net.BoltPayload(k == 2 ? dev.orbitwright.net.BoltPayload.Kind.CLOUD : dev.orbitwright.net.BoltPayload.Kind.GROUND, k * 30 - 40, -60, -160 - 120 * k, 4711 + k, 0xC9D8FF, 1.1f));
				return null;
			});
			ticks(3);
			shot("bolt" + i);
			ticks(30);
		}
		cmd("time set 18000");
		ticks(20);
		server(s -> {
			Skies.bolt(s.getOverworld(), new dev.orbitwright.net.BoltPayload(dev.orbitwright.net.BoltPayload.Kind.GROUND, 20, -60, -260, 99, 0xC9D8FF, 1.1f));
			return null;
		});
		ticks(3);
		shot("bolt_night");
	}

	private void face(double up) {
		run(() -> {
			var l = Weather.nearest(mc.gameRenderer.getCamera().getPos(), 1);
			if (l.isEmpty()) return;
			Vec3d to = l.getFirst().at(1).subtract(me().getEyePos());
			me().setYaw((float) Math.toDegrees(Math.atan2(-to.x, to.z)));
			me().setPitch((float) up);
		});
	}

	private void rules() {
		cmd("orbitwright weather storm");
		cmd("gamerule doTileDrops false");
		// thunder needs time: a bolt 343 blocks away is heard 20 ticks later
		cmd("tp @s 0 -60 0 0 0");
		ticks(5);
		world(w -> {
			for (int x = -3; x <= 3; x++) for (int z = 30; z <= 36; z++) {
				w.setBlockState(new BlockPos(x * 2, -60, z), Blocks.OAK_LEAVES.getDefaultState());
				w.setBlockState(new BlockPos(x * 2 + 1, -60, z), Blocks.STONE.getDefaultState());
				w.setBlockState(new BlockPos(x * 2, -60, z + 8), Blocks.GLASS.getDefaultState());
			}
			Skies.bolt(w, new dev.orbitwright.net.BoltPayload(dev.orbitwright.net.BoltPayload.Kind.GROUND, 0, -60, 1029, 5, 0xFFFFFF, 1));
			return null;
		});
		ticks(3);
		check("thunder follows after a second per 343 blocks", Bolts.lastDelay > 50 && Bolts.lastDelay < 66, Bolts.lastDelay);
		double[] was = world(w -> {
			Skies s = Skies.get(w);
			s.rise(.7f);
			Tornado t = s.spawn(w, 0, 34, 1, 8000).grown();
			ItemEntity e = new ItemEntity(w, 5, -59, 34, new ItemStack(Items.COBBLESTONE, 3));
			w.spawnEntity(e);
			var pig = EntityType.PIG.create(w);
			pig.refreshPositionAndAngles(-4, -60, 34, 0, 0);
			w.spawnEntity(pig);
			return new double[]{t.x, t.z};
		});
		cmd("tp @s 0 -60 20 0 0");
		cmd("effect give @s minecraft:resistance infinite 4 true");                // it may throw the player high into the air
		ticks(5);
		double[] moved = {-99, -99, 0};
		for (int i = 0; i < 60; i++) {
			ticks(3);
			double[] now = world(w -> {
				double item = -99, pig = -99;
				for (ItemEntity e : w.getEntitiesByType(EntityType.ITEM, e -> e.getStack().isOf(Items.COBBLESTONE))) item = Math.max(item, e.getY());
				for (var e : w.getEntitiesByType(EntityType.PIG, e -> true)) pig = Math.max(pig, e.getY());
				return new double[]{item, pig};
			});
			moved[0] = Math.max(moved[0], now[0]);
			moved[1] = Math.max(moved[1], now[1]);
			moved[2] = Math.max(moved[2], me().getVelocity().horizontalLength());
		}
		shot("pull");
		check("it lifts things", moved[0] > -56, moved[0]);
		check("it lifts animals", moved[1] > -57, moved[1]);
		check("it pulls the player", moved[2] > .05 || me().getPos().distanceTo(new Vec3d(0, -60, 20)) > 3, moved[2] + " " + me().getPos());
		int[] left = world(w -> {
			int leaves = 0, stone = 0, glass = 0;
			for (int x = -3; x <= 3; x++) for (int z = 30; z <= 36; z++) {
				if (w.getBlockState(new BlockPos(x * 2, -60, z)).isOf(Blocks.OAK_LEAVES)) leaves++;
				if (w.getBlockState(new BlockPos(x * 2 + 1, -60, z)).isOf(Blocks.STONE)) stone++;
				if (w.getBlockState(new BlockPos(x * 2, -60, z + 8)).isOf(Blocks.GLASS)) glass++;
			}
			return new int[]{leaves, stone, glass};
		});
		check("loose things are torn away", left[0] < 49, left[0] + " of 49 leaves left");
		check("what people build stays, as the config says", left[1] == 49 && left[2] == 49, left[1] + " stone, " + left[2] + " glass");
		double[] now = world(w -> {
			Tornado t = Skies.get(w).tornadoes().iterator().next();
			return new double[]{t.x, t.z};
		});
		check("it wanders", Math.hypot(now[0] - was[0], now[1] - was[1]) > 8, Math.hypot(now[0] - was[0], now[1] - was[1]));
		quitToTitle();
		load("weather_rules");
		ticks(20);
		check("it is still there after loading the world", world(w -> Skies.get(w).tornadoes().size()) == 1 && !Weather.funnels().isEmpty(), Weather.funnels().size());
		cmd("gamemode creative");
		cmd("orbitwright weather clear");
		check("clear weather dissolves it", until(2400, () -> world(w -> Skies.get(w).tornadoes().isEmpty())), "");
	}
}
