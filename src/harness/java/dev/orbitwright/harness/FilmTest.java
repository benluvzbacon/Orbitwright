package dev.orbitwright.harness;

import dev.orbitwright.client.horizon.Horizon;
import dev.orbitwright.config.OwConfig;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;

import java.nio.file.Path;
import java.util.Locale;

/** The scenes of the trailer. Each one plays in the real game; only the camera is led. */
abstract class FilmTest extends Script {
	static final boolean DRAFT = "draft".equals(System.getenv("OW_FILM"));
	static final int W = 87, A = 65, S = 83, D = 68, SPACE = 32, SHIFT = 340, CTRL = 341;

	// ------------------------------------------------------------------ stage

	void stage(String name, boolean flat, GameMode mode, boolean structures, int far) {
		run(() -> {
			if (DRAFT) Film.prepare(640, 360, 2);
			else Film.prepare(1920, 1080, 2);
			OwConfig c = OwConfig.get();
			c.graphics.shaders = 3;
			c.graphics.horizon = 3;
			c.hud.questTracker = false;
			mc.options.getViewDistance().setValue(far);
			mc.options.getSimulationDistance().setValue(8);
			mc.options.getMaxFps().setValue(260);
			mc.options.getEnableVsync().setValue(false);
			mc.options.getGuiScale().setValue(DRAFT ? 3 : 9);
			mc.options.getBobView().setValue(false);
			mc.onResolutionChanged();
			skin();
		});
		create(name, flat, mode, structures);
		for (String r : new String[]{"doDaylightCycle false", "doWeatherCycle false", "doMobSpawning false", "sendCommandFeedback false", "announceAdvancements false", "doImmediateRespawn true", "fallDamage true", "mobGriefing false", "doMobLoot false"}) cmd("gamerule " + r);
		hud(false);
	}

	/** The pilot of the film, painted by tools/pilot.py. */
	private void skin() {
		try (var in = FilmTest.class.getResourceAsStream("/pilot.png")) {
			Identifier id = Identifier.of("harness", "pilot");
			mc.getTextureManager().registerTexture(id, new NativeImageBackedTexture(NativeImage.read(in)));
			TestSkin.active = new SkinTextures(id, null, null, null, SkinTextures.Model.WIDE, true);
		} catch (Exception e) {
			throw new RuntimeException(e);
		}
	}

	/** Until all land is there, near and far. */
	void settle(int max) {
		ticks(10);
		int[] n = {0, 0};
		for (int i = 0; i < max; i += 10) {                                     // the server sends more and more land; done when no more comes
			int now = call(() -> mc.world.getChunkManager().getLoadedChunkCount()), r = call(() -> mc.options.getViewDistance().getValue());
			n[1] = now == n[0] ? n[1] + 1 : 0;
			n[0] = now;
			if (n[1] >= 4 && now > 2 * r * r && call(() -> Horizon.complete() > .97f && mc.worldRenderer.isTerrainRenderComplete())) break;
			ticks(10);
		}
		System.out.println("SETTLED with " + n[0] + " chunks, " + call(Horizon::complete));
		ticks(30);
	}

	/** Levels a meadow around a place, so that nothing stands in the way of the camera. */
	void meadow(int cx, int y, int cz, int r) {
		world(w -> {
			var rnd = new java.util.Random(9);
			var grass = net.minecraft.block.Blocks.GRASS_BLOCK.getDefaultState();
			net.minecraft.block.Block[] flowers = {net.minecraft.block.Blocks.DANDELION, net.minecraft.block.Blocks.OXEYE_DAISY, net.minecraft.block.Blocks.CORNFLOWER, net.minecraft.block.Blocks.AZURE_BLUET};
			for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
				double d = Math.hypot(x, z);
				if (d > r) continue;
				int up = d > r - 5 ? (int) (r - d) * 2 + 1 : 16;
				for (int k = 0; k <= up; k++) w.setBlockState(new BlockPos(cx + x, y + k, cz + z), net.minecraft.block.Blocks.AIR.getDefaultState(), 2 | 16);
				w.setBlockState(new BlockPos(cx + x, y - 1, cz + z), grass, 2 | 16);
				for (int k = 2; k < 5 && !w.getBlockState(new BlockPos(cx + x, y - k, cz + z)).isOpaque(); k++) w.setBlockState(new BlockPos(cx + x, y - k, cz + z), net.minecraft.block.Blocks.DIRT.getDefaultState(), 2 | 16);
				if (d > 6 && rnd.nextInt(13) == 0) w.setBlockState(new BlockPos(cx + x, y, cz + z), flowers[rnd.nextInt(flowers.length)].getDefaultState(), 2 | 16);
			}
			for (var e : w.getEntitiesByClass(net.minecraft.entity.Entity.class, new net.minecraft.util.math.Box(new BlockPos(cx, y, cz)).expand(70), i -> !(i instanceof net.minecraft.entity.player.PlayerEntity))) e.discard();
			return null;
		});
		ticks(20);
	}

	void ready() {
		ticks(5);
		until(600, () -> mc.worldRenderer.isTerrainRenderComplete());
		ticks(10);
	}

	// ------------------------------------------------------------------ shots

	private String shot;

	void roll(String name, Film.Cam cam) {
		shot = name;
		run(() -> {
			try {
				Film.roll(Path.of(System.getenv("OW_REELS"), DRAFT ? "draft" : "final", name), cam);
			} catch (Exception e) {
				throw new RuntimeException(e);
			}
		});
	}

	/** Waits until that much of the shot has been filmed. */
	void at(double t) {
		long limit = System.currentTimeMillis() + 240_000;
		while (Film.rolling && Film.time() < t) {
			sleep(2);
			if (System.currentTimeMillis() > limit) throw new IllegalStateException("the film stopped at " + Film.time());
		}
	}

	void cut(double t) {
		at(t);
		double got = Film.time();
		run(() -> {
			try {
				Film.cut();
			} catch (Exception e) {
				throw new RuntimeException(e);
			}
		});
		check("filmed " + shot, got >= t, String.format(Locale.ROOT, "%.2f s", got));
	}

	void head(Film.Head h) {
		run(() -> Film.head = h);
	}

	// ------------------------------------------------------------------ camera moves

	static Vec3d v(double x, double y, double z) {
		return new Vec3d(x, y, z);
	}

	static double ease(double t) {
		t = MathHelper.clamp(t, 0, 1);
		return t * t * (3 - 2 * t);
	}

	static double lerp(double t, double a, double b) {
		return a + (b - a) * t;
	}

	/** Where a player is right now, between two ticks. */
	Vec3d me(float delta) {
		return mc.player.getLerpedPos(delta);
	}

	/** A curve through keys {time, x, y, z, lookx, looky, lookz, fov, roll}. */
	static Film.Cam keys(double[]... k) {
		return (t, delta, view) -> {
			double[] p = curve(k, t);
			view.pos = v(p[1], p[2], p[3]);
			view.look = v(p[4], p[5], p[6]);
			view.fov = (float) p[7];
			view.roll = p.length > 8 ? (float) p[8] : 0;
		};
	}

	static double[] curve(double[][] k, double t) {
		int n = k.length, i = 0;
		if (t <= k[0][0]) return k[0];
		if (t >= k[n - 1][0]) return k[n - 1];
		while (t > k[i + 1][0]) i++;
		double[] a = k[i], b = k[i + 1], r = new double[a.length];
		double h = b[0] - a[0], u = (t - a[0]) / h;
		for (int c = 1; c < a.length; c++) {
			double ma = i > 0 ? (b[c] - k[i - 1][c]) / (b[0] - k[i - 1][0]) : (b[c] - a[c]) / h, mb = i + 2 < n ? (k[i + 2][c] - a[c]) / (k[i + 2][0] - a[0]) : (b[c] - a[c]) / h;
			double u2 = u * u, u3 = u2 * u;
			r[c] = (2 * u3 - 3 * u2 + 1) * a[c] + (u3 - 2 * u2 + u) * h * ma + (-2 * u3 + 3 * u2) * b[c] + (u3 - u2) * h * mb;
		}
		return r;
	}

	/** Beside, above and behind something that flies in the direction of yaw. */
	static Vec3d beside(Vec3d at, double yaw, double right, double up, double ahead) {
		double a = Math.toRadians(yaw), fx = -Math.sin(a), fz = Math.cos(a);
		return at.add(fx * ahead - fz * right, up, fz * ahead + fx * right);
	}

	// ------------------------------------------------------------------ looking for good places

	static final class Scout extends FilmTest {
		@Override
		void play() {
			stage("film_scout", false, GameMode.SPECTATOR, true, 12);
			cmd("time set 1500");
			String[] what = {"cherry_grove", "meadow", "jagged_peaks", "snowy_slopes", "windswept_hills", "savanna_plateau", "badlands", "flower_forest", "stony_shore", "stony_peaks"};
			for (String b : what) {
				BlockPos p = world(w -> {
					var r = w.locateBiome(e -> e.matchesId(Identifier.of(b)), new BlockPos(0, 90, 0), 6400, 32, 64);
					return r == null ? null : r.getFirst();
				});
				if (p == null) continue;
				int y = world(w -> {
					w.getChunk(p.getX() >> 4, p.getZ() >> 4);
					return w.getTopY(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING, p.getX(), p.getZ());
				});
				System.out.println("PLACE " + b + " " + p.getX() + " " + y + " " + p.getZ());
				cmd("tp @s " + p.getX() + " " + (y + 25) + " " + p.getZ() + " 0 5");
				ticks(10);
				until(500, () -> Horizon.complete() > .9f && mc.worldRenderer.isTerrainRenderComplete());
				for (int yaw = 0; yaw < 360; yaw += 90) {
					look(yaw, 8);
					until(100, () -> mc.worldRenderer.isTerrainRenderComplete());
					ticks(4);
					shot(b + "_" + yaw);
				}
			}
		}
	}
}
