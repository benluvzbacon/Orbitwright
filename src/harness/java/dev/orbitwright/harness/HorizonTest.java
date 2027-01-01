package dev.orbitwright.harness;

import dev.orbitwright.client.gfx.Frame;
import dev.orbitwright.client.gfx.Pipeline;
import dev.orbitwright.client.gfx.Program;
import dev.orbitwright.client.horizon.Horizon;
import dev.orbitwright.config.OwConfig;
import dev.orbitwright.horizon.HorizonServer;
import dev.orbitwright.horizon.LandTile;
import net.minecraft.world.GameMode;
import net.minecraft.world.Heightmap;

import java.util.Locale;

/** The land beyond the render distance. 0: how fast and how exact it is computed. */
final class HorizonTest extends Script {
	private final int part;

	HorizonTest(int part) {
		this.part = part;
	}

	@Override
	void play() {
		switch (part) {
			case 0 -> sampler();
			case 1 -> view("land_view", 2);
			case 2 -> view("land_far", 0);
			case 4 -> speed();
			default -> moon();
		}
	}

	private void at(double y, double yaw, double pitch) {
		cmd(String.format(Locale.ROOT, "tp @s 200.5 %.1f 100.5 %.1f %.1f", y, yaw, pitch));
		look(yaw, pitch);
		ticks(12);
	}

	/** The way up: flat until 500, round above. */
	private void view(String name, int shaders) {
		run(() -> {
			OwConfig.get().graphics.shaders = shaders;
			mc.options.getViewDistance().setValue(12);
		});
		create(name, false, GameMode.SPECTATOR);
		cmd("time set 3500");
		cmd("gamerule doDaylightCycle false");
		hud(false);
		at(110, 30, 8);
		long t0 = System.nanoTime();
		until(1600, () -> Horizon.complete() > .97f);
		float all = call(Horizon::complete);
		check("the land arrives", all > .97f, String.format(Locale.ROOT, "%.0f %% after %.1f s", all * 100, (System.nanoTime() - t0) / 1e9));
		check("the programs of the mod work here", !call(Program::anyBroken) && (shaders == 0 || call(Pipeline::active)), shaders);
		until(500, () -> mc.worldRenderer.isTerrainRenderComplete() && mc.world.getChunkManager().getLoadedChunkCount() > 600);
		ticks(20);
		shot("110");
		look(210, 5);
		ticks(10);
		shot("110_back");
		at(180, 30, 12);
		shot("180");
		for (int y : new int[]{300, 480, 540, 620, 750, 880, 950, 1000, 1100}) {
			at(y, 30, y < 700 ? 18 : 30);
			shot(String.format("%04d", y));
		}
		at(480, 30, 0);
		check("below 500 the edge of the world lies far behind the last land one sees (16 km)", call(() -> Frame.edgeHalf) > 30_000, call(() -> Frame.edgeHalf));
		at(700, 30, 0);
		check("above, it is the face of a cube", call(() -> Frame.edgeHalf) < 9000, call(() -> Frame.edgeHalf));
	}

	private void onMoon(double x, double y, double z, double yaw, double pitch) {
		cmd(String.format(Locale.ROOT, "execute in orbitwright:moon run tp @s %.2f %.2f %.2f %.1f %.1f", x, y, z, yaw, pitch));
		look(yaw, pitch);
		ticks(12);
	}

	/** The Moon: a small world, so its horizon is close and round, and mountains stand beyond the render distance. */
	private void moon() {
		run(() -> {
			OwConfig.get().graphics.shaders = 2;
			mc.options.getViewDistance().setValue(8);
		});
		create("land_moon", false, GameMode.SPECTATOR, true);
		cmd("time set 4000");
		cmd("gamerule doDaylightCycle false");
		hud(false);
		onMoon(0, 200, 0, 30, 15);
		check("on the Moon", call(() -> mc.world.getRegistryKey() == dev.orbitwright.space.Voyage.MOON), "");
		long t0 = System.nanoTime();
		until(1600, () -> Horizon.complete() > .97f);
		float all = call(Horizon::complete);
		check("the land of the Moon arrives", all > .97f, String.format(Locale.ROOT, "%.0f %% after %.1f s", all * 100, (System.nanoTime() - t0) / 1e9));
		check("the programs of the mod work here", !call(Program::anyBroken) && call(Pipeline::active), "");
		int y = server(s -> (int) dev.orbitwright.moon.LunarScanner.terrain(s.getWorld(dev.orbitwright.space.Voyage.MOON)).height(0, 0)) + 3;
		for (int yaw = 0; yaw < 360; yaw += 120) {
			onMoon(0, y, 0, yaw, 2);
			until(400, () -> mc.worldRenderer.isTerrainRenderComplete());
			ticks(30);
			shot("walk_" + yaw);
		}
		for (int h : new int[]{y + 40, y + 120, 300, 400, 520, 640}) {
			onMoon(0, h, 0, 30, h < 300 ? 12 : 28);
			ticks(20);
			shot(String.format("%04d", h));
		}
		onMoon(0, y + 30, 0, 32, -30);
		shot("earth");
	}

	/** How long the graphics card works on it. */
	private void speed() {
		run(() -> {
			OwConfig.get().graphics.shaders = 2;
			mc.options.getViewDistance().setValue(12);
			dev.orbitwright.client.horizon.Grid.timing = true;
		});
		create("land_fps", false, GameMode.SPECTATOR);
		cmd("time set 3500");
		cmd("gamerule doDaylightCycle false");
		hud(false);
		at(200, 30, 10);
		long t0 = System.nanoTime();
		until(1600, () -> Horizon.complete() > .97f);
		check("the land arrives", call(Horizon::complete) > .97f, String.format(Locale.ROOT, "after %.1f s", (System.nanoTime() - t0) / 1e9));
		for (double[] p : new double[][]{{110, 30, 5}, {110, 210, 5}, {200, 120, 12}, {480, 30, 25}, {480, 210, 25}}) {
			at(p[0], p[1], p[2]);
			until(400, () -> mc.worldRenderer.isTerrainRenderComplete());
			run(() -> dev.orbitwright.client.horizon.Grid.spent = 0);
			ticks(60);
			float ms = call(() -> dev.orbitwright.client.horizon.Grid.spent);
			int n = call(() -> Horizon.grid().patches);
			check(String.format(Locale.ROOT, "at %.0f, facing %.0f", p[0], p[1]), ms > 0 && ms < 8, String.format(Locale.ROOT, "%.2f ms for %d patches, %d fps", ms, n, call(() -> mc.getCurrentFps())));
		}
	}

	private void sampler() {
		create("land_speed", false, GameMode.SPECTATOR);
		for (int l = 0; l < LandTile.LEVELS; l++) {
			int level = l;
			world(w -> HorizonServer.now(w, level, 3, 3));
			long t0 = System.nanoTime();
			for (int i = 0; i < 6; i++) {
				int x = i;
				world(w -> HorizonServer.now(w, level, x - 3, 2));
			}
			double ms = (System.nanoTime() - t0) / 6e6;
			check("level " + level + " is quick", ms < 400, String.format(Locale.ROOT, "%.0f ms per tile", ms));
		}
		// against the real blocks
		LandTile t = world(w -> HorizonServer.now(w, 0, 0, 0));
		int[] off = new int[256];
		int n = 0, sum = 0;
		for (int k = 2; k < 60; k += 5) for (int i = 2; i < 60; i += 5) {
			int x = i * 2 + 1, z = k * 2 + 1, real = world(w -> w.getChunk(x >> 4, z >> 4).sampleHeightmap(Heightmap.Type.OCEAN_FLOOR_WG, x & 15, z & 15) + 1), at = k * 64 + i, mine = t.height[at] - (t.water[at] & 255);
			int d = Math.min(255, Math.abs(real - mine));
			off[d]++;
			sum += d;
			n++;
		}
		int close = off[0] + off[1] + off[2] + off[3];
		check("the ground is where the generator puts it", close > n * .85, close + " of " + n + " within 3 blocks, mean error " + sum / (float) n);
	}
}
