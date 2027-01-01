package dev.orbitwright.harness;

import dev.orbitwright.client.horizon.Horizon;
import dev.orbitwright.client.space.SpaceProbe;
import dev.orbitwright.entity.StarshipEntity;
import dev.orbitwright.moon.LunarScanner;
import dev.orbitwright.moon.LunarSite;
import dev.orbitwright.space.Voyage;
import dev.orbitwright.suit.SuitLoadout;
import dev.orbitwright.suit.SuitType;
import net.minecraft.client.option.Perspective;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import net.minecraft.world.Heightmap;

import java.nio.file.Path;
import java.util.Locale;
import java.util.function.Function;

/** Up, out and onto the Moon. */
final class FilmActThree extends FilmTest {
	private static final int Z = 90;
	private final String part;

	FilmActThree(String part) {
		this.part = part;
	}

	@Override
	void play() {
		switch (part) {
			case "rise" -> rise();
			case "ship" -> ship();
			case "guns" -> guns();
			case "orbit" -> orbit();
			case "thumb" -> thumb();
			default -> moon();
		}
	}

	private void wear(SuitType t) {
		cmd("orbitwright suit @s " + t.key);
		until(60, () -> SuitLoadout.of(me()).isComplete(t));
		cmd("orbitwright charge @s");
		ticks(50);
	}

	/** Hangs the pilot in the air at a place, flying, with everything there loaded. */
	private void hover(String to, float yaw, float pitch) {
		cmd("tp @s " + to + " " + yaw + " " + pitch);
		look(yaw, pitch);
		ticks(5);
		if (!pilot(dev.orbitwright.suit.SuitFlag.FLYING::on)) tap(Z);
		ticks(5);
		cmd("tp @s " + to + " " + yaw + " " + pitch);
	}

	private void full(boolean on) {
		key(W, on);
		key(CTRL, on);
	}

	// ------------------------------------------------------------------ up

	private void rise() {
		stage("film_rise", false, GameMode.CREATIVE, true, 16);
		cmd("time set 2300");
		cmd("tp @s 1354 200 1400 180 0");
		cmd("gamemode survival");
		cmd("effect give @s minecraft:resistance infinite 4 true");
		wear(SuitType.MK_85);
		view(Perspective.THIRD_PERSON_BACK);
		hover("1354 230 1400", 180, 0);
		settle(1000);
		until(600, () -> SpaceProbe.charted());
		cmd("tp @s 1354 215 1400 180 -80");
		head(t -> new float[]{180, -84});
		ticks(5);
		full(true);
		ticks(20);
		roll("rise", (t, d, v) -> {
			Vec3d p = me(d);
			double turn = lerp(ease(t / 13), -.5, 1.1), low = ease(t / 9);
			v.pos = p.add(Math.sin(turn) * 5.2, lerp(low, 3.8, 3.0), Math.cos(turn) * 5.2);
			v.look = p.add(-Math.sin(turn) * 4, lerp(low, -2.2, -.6), -Math.cos(turn) * 4);
			v.fov = 74;
		});
		cut(14);
		full(false);
	}

	private void orbit() {
		stage("film_orbit", false, GameMode.CREATIVE, true, 8);
		cmd("time set 3000");
		cmd("tp @s 1354 700 1400 180 0");
		cmd("gamemode survival");
		cmd("effect give @s minecraft:resistance infinite 4 true");
		wear(SuitType.MK_85);
		view(Perspective.THIRD_PERSON_BACK);
		hover("1354 700 1400", 180, 0);
		until(900, () -> SpaceProbe.charted() && SpaceProbe.ready() && Horizon.complete() > .97f);
		hover("1354 1300 1400", 180, 0);
		tap(72);
		ticks(100);
		head(t -> new float[]{(float) lerp(t / 6, 200, 160), 8});
		roll("orbit", (t, d, v) -> {
			Vec3d p = me(d);
			double turn = lerp(t / 6, .55, 1.25);
			v.pos = p.add(Math.sin(turn) * 3.9, 1.9, Math.cos(turn) * 3.9);
			v.look = p.add(-Math.sin(turn) * 3, .1, -Math.cos(turn) * 3);
			v.fov = 66;
		});
		cut(6);
		// a sunrise over the edge of the world, for the last picture
		cmd("gamemode spectator");
		cmd("tp @s 1354 1300 1400 -90 12");
		head(t -> new float[]{-90, 12});
		cmd("time set 21700");
		ticks(60);
		roll("sunrise", (t, d, v) -> {
			v.pos = me(d).add(0, 1.6, 0);
			v.yaw = (float) lerp(t / 12, -96, -86);
			v.pitch = (float) lerp(t / 12, 9, 6);
			v.fov = 62;
			mc.world.setTimeOfDay((long) lerp(t / 12, 21650, 22750));
		});
		cut(12);
	}

	// ------------------------------------------------------------------ pictures for a thumbnail

	/** {toCamera, turn, side, up, far, lookSide, lookUp, fov, shipSide, shipUp, shipBehind, shipTurn, shipPitch, shipRoll} */
	private static double[][] poses() throws java.io.IOException {
		return java.nio.file.Files.readAllLines(Path.of(System.getenv("OW_REELS"), "thumb.txt")).stream().map(String::strip).filter(l -> !l.isEmpty() && l.charAt(0) != '#')
			.map(l -> java.util.Arrays.stream(l.split("[ ,]+")).mapToDouble(Double::parseDouble).toArray()).toArray(double[][]::new);
	}

	private void thumb() {
		double[][] k;
		try {
			k = poses();
		} catch (java.io.IOException e) {
			throw new RuntimeException(e);
		}
		String[] suits = System.getenv().getOrDefault("OW_SUITS", "mk_2,mk_43").split(",");
		stage("film_thumb", false, GameMode.CREATIVE, true, 8);
		run(() -> Film.prepare(3840, 2160, 1));
		cmd("time set " + System.getenv().getOrDefault("OW_TIME", "3000"));
		cmd("tp @s 1354 700 1400 180 0");
		cmd("gamemode survival");
		cmd("effect give @s minecraft:resistance infinite 4 true");
		wear(SuitType.byKey(suits[0]));
		view(Perspective.THIRD_PERSON_BACK);
		hover("1354 700 1400", 180, 0);
		until(900, () -> SpaceProbe.charted() && SpaceProbe.ready() && Horizon.complete() > .97f);
		hover("1354 1300 1400", 180, 0);
		tap(72);
		park(1354, 1300, 1380, 0);
		ticks(60);
		for (String suit : suits) {
			cmd("clear @s");
			wear(SuitType.byKey(suit));
			hover("1354 1300 1400", 180, 0);
			ticks(40);
			Vec3d hero = call(() -> me().getPos());
			for (boolean there : new boolean[]{true, false}) {
				if (!there && !"1".equals(System.getenv("OW_MASK"))) break;
				if (!there) {
					cmd("tp @s 1354 1300 1480");
					ticks(20);
				}
				head(t -> new float[]{(float) (k[now(t, k)][0] + k[now(t, k)][1]), 0});
				roll("thumb_" + suit + (there ? "" : "_without"), (t, d, v) -> {
					double[] a = k[now(t, k)];
					v.pos = beside(hero, a[0], a[2], a[3], a[4]);
					v.look = beside(hero, a[0], a[5], a[6], 0);
					v.fov = (float) a[7];
					mc.player.hurtTime = 0;
					if (a[4] < 0) {                                                  // the sky alone
						v.look = null;
						v.pos = hero.add(0, 40, 0);
						v.yaw = (float) a[5];
						v.pitch = (float) a[6];
					}
					mc.player.bodyYaw = mc.player.prevBodyYaw = (float) (a[0] + a[1] * .6);
					for (var e : mc.world.getEntities()) if (e instanceof StarshipEntity s) pose(s, there ? beside(hero, a[0], a[8], a[9], -a[10]) : hero.add(0, -300, 0), a);
				});
				cut(k.length / 6.0);
			}
		}
	}

	private static int now(double t, double[][] k) {
		return Math.clamp((int) (t * 6), 0, k.length - 1);
	}

	/** Full speed, wings out, wheels in. */
	private static void pose(StarshipEntity s, Vec3d at, double[] a) {
		s.setPosition(at);
		s.prevX = s.lastRenderX = at.x;
		s.prevY = s.lastRenderY = at.y;
		s.prevZ = s.lastRenderZ = at.z;
		s.setYaw(s.prevYaw = (float) (a[0] + a[11]));
		s.setPitch(s.prevPitch = (float) a[12]);
		s.roll = s.prevRoll = (float) a[13];
		s.fold = s.prevFold = s.gear = s.prevGear = s.tilt = s.prevTilt = s.hatch = s.prevHatch = s.sweep = s.prevSweep = 0;
		s.spool = s.prevSpool = 1;
		s.thrust = s.prevThrust = 1.15f;
		Vec3d nose = Vec3d.fromPolar(s.getPitch(), s.getYaw());
		for (int i = 0; i < 4; i++) for (int n = 0; n < s.wake[i].length; n++) s.wake[i][n] = s.trailing(1, i).add(nose.multiply(-2.2 * n));
	}

	// ------------------------------------------------------------------ the ship

	private StarshipEntity mine() {
		return StarshipEntity.of(mc.player);
	}

	private boolean aboard() {
		return call(() -> mine() != null) && pilot(p -> StarshipEntity.of(p) != null);
	}

	private void park(double x, double y, double z, float yaw) {
		pilot(p -> {
			p.getServerWorld().spawnEntity(new StarshipEntity(p.getServerWorld(), new Vec3d(x, y, z), yaw, p));
			return null;
		});
		ticks(10);
	}

	private void board(float yaw) {
		pilot(p -> {
			for (var e : p.getServerWorld().iterateEntities()) if (e instanceof StarshipEntity s) {
				p.setYaw(yaw);
				p.startRiding(s, true);
				return null;
			}
			return null;
		});
		until(100, this::aboard);
		look(yaw, 0);
		ticks(2);
	}

	private void place(double x, double y, double z, float yaw) {
		pilot(p -> {
			StarshipEntity.of(p).travel(p.getServerWorld(), new Vec3d(x, y, z), Vec3d.ZERO, yaw, 0);
			return null;
		});
		ticks(10);
	}

	private Vec3d hull(float d) {
		StarshipEntity s = mine();
		return s == null ? me(d) : s.getLerpedPos(d);
	}

	/** A point on a circle round something: 0 is ahead of it, 90 to its right, 180 behind. */
	private static Vec3d around(Vec3d p, double yaw, double angle, double far, double up) {
		double a = Math.toRadians(angle);
		return beside(p, yaw, Math.sin(a) * far, up, Math.cos(a) * far);
	}

	private void ship() {
		stage("film_ship", false, GameMode.CREATIVE, true, 20);
		cmd("time set 11700");
		cmd("tp @s 1354.5 150 1446.5 0 0");
		cmd("gamemode spectator");
		settle(1200);
		int[] c = world(w -> {
			int[] best = null;
			double least = 1e9;
			for (int x = 1300; x <= 1390; x += 4) for (int z = 1380; z <= 1450; z += 4) {
				int lo = 999, hi = 0;
				for (int i = -7; i <= 7; i += 2) for (int k = -9; k <= 9; k += 2) {
					int y = w.getTopY(Heightmap.Type.MOTION_BLOCKING, x + i, z + k);
					lo = Math.min(lo, y);
					hi = Math.max(hi, y);
				}
				double s = hi - lo - (hi - 100) * .02;
				if (s < least) {
					least = s;
					best = new int[]{x, hi, z};
				}
			}
			return best;
		});
		System.out.println("PAD " + c[0] + " " + c[1] + " " + c[2]);
		int x = c[0], y = c[1], z = c[2];
		// a landing pad with lamps
		cmd(String.format("fill %d %d %d %d %d %d smooth_stone", x - 7, y - 3, z - 9, x + 7, y - 1, z + 9));
		cmd(String.format("fill %d %d %d %d %d %d gray_concrete", x - 6, y - 1, z - 8, x + 6, y - 1, z + 8));
		cmd(String.format("fill %d %d %d %d %d %d air", x - 9, y, z - 11, x + 9, y + 9, z + 11));
		for (int k = -8; k <= 8; k += 4) for (int i : new int[]{-7, 7}) cmd(String.format("setblock %d %d %d sea_lantern", x + i, y - 1, z + k));
		cmd(String.format("fill %d %d %d %d %d %d air replace short_grass", x - 16, y - 4, z - 12, x + 15, y + 8, z + 20));
		cmd(String.format("fill %d %d %d %d %d %d air replace tall_grass", x - 16, y - 4, z - 12, x + 15, y + 8, z + 20));
		cmd("kill @e[type=!player]");
		cmd("gamemode survival");
		cmd("effect give @s minecraft:resistance infinite 4 true");
		cmd("tp @s " + (x - 4.5) + " " + y + " " + (z + 13.5) + " 180 0");
		wear(SuitType.MK_43);
		park(x + .5, y, z + .5, 180);
		view(Perspective.THIRD_PERSON_BACK);
		settle(600);
		Vec3d pad = v(x + .5, y, z + .5);
		head(t -> new float[]{180, 0});
		roll("pad", (t, d, v) -> {
			double a = ease(t / 4);
			v.pos = pad.add(lerp(a, -10.5, -8.5), lerp(a, .7, 2.2), lerp(a, 12, 7.5));
			v.look = pad.add(lerp(a, 0, .5), 1.8, lerp(a, 2, -.5));
			v.fov = 60;
		});
		key(W, true);
		at(2.6);
		key(W, false);
		cut(4);
		board(180);
		ticks(50);
		head(t -> new float[]{180, 0});
		roll("liftoff", (t, d, v) -> {
			Vec3d s = hull(d);
			double a = ease(t / 4.5);
			v.pos = pad.add(lerp(a, 7.5, 9.5), lerp(a, .5, 1.4), lerp(a, -10.5, -12.5));
			v.look = s.add(0, 1.4, 0);
			v.fov = 62;
		});
		at(.5);
		key(SPACE, true);
		at(3);
		key(W, true);
		key(CTRL, true);
		cut(4.6);
		key(SPACE, false);
		full(false);
		// past the camera, down the valley
		place(1346, 190, 1480, 180);
		head(t -> new float[]{180, (float) lerp(ease(t / 3), 16, 4)});
		look(180, 14);
		full(true);
		ticks(14);
		Vec3d spot = v(1352, 160, 1372);
		roll("flyby", (t, d, v) -> {
			Vec3d s = hull(d);
			v.pos = spot;
			v.look = s.add(0, 1, 0);
			v.fov = 58;
		});
		cut(4);
		full(false);
		place(1352, 176, 1470, 180);
		head(t -> new float[]{(float) (180 + 22 * Math.sin(t * 1.1)), (float) lerp(ease(t / 4), 13, -3)});
		look(180, 13);
		full(true);
		ticks(20);
		roll("chase", (t, d, v) -> {
			Vec3d s = hull(d);
			double yaw = mine() == null ? 180 : mine().getYaw(d), a = ease(t / 5);
			v.pos = around(s, yaw, lerp(a, -55, -172), 13.5, lerp(a, 1.6, 4.4));
			v.look = beside(s, yaw, 0, 1.2, lerp(a, 0, 5));
			v.fov = 72;
			v.roll = (float) (7 * Math.cos(t * 1.1));
		});
		cut(6);
		full(false);
	}

	private void guns() {
		stage("film_guns", false, GameMode.CREATIVE, true, 16);
		cmd("time set 12900");
		cmd("tp @s 1216 180 -1056 0 0");
		cmd("gamemode survival");
		cmd("effect give @s minecraft:resistance infinite 4 true");
		wear(SuitType.MK_43);
		view(Perspective.THIRD_PERSON_BACK);
		cmd("tp @s 1240 170 -1090 0 0");
		park(1240, 170, -1090, 0);
		board(0);
		settle(900);
		int g = world(w -> w.getTopY(Heightmap.Type.MOTION_BLOCKING, 1240, -1032));
		java.util.Random r = new java.util.Random(4);
		for (int i = 0; i < 14; i++) {
			int x = 1240 + r.nextInt(30) - 15, z = -1040 + r.nextInt(46) - 18;
			cmd("summon zombie " + x + " " + world(w -> w.getTopY(Heightmap.Type.MOTION_BLOCKING, x, z)) + " " + z + " {PersistenceRequired:1b,ArmorItems:[{},{},{},{id:\"minecraft:iron_helmet\",count:1}]}");
		}
		place(1240, g + 40, -1120, 0);
		head(t -> new float[]{(float) (4 * Math.sin(t * 2.2)), (float) lerp(ease(t / 3.6), 27, 12)});
		look(0, 27);
		ticks(10);
		key(W, true);
		roll("guns", (t, d, v) -> {
			Vec3d s = hull(d);
			double a = ease(t / 4);
			// behind and above the ship, leaning with it
			double p = Math.toRadians(lerp(ease(t / 3.6), 27, 12)), back = lerp(a, 11.5, 14), up = lerp(a, 5.2, 5.6);
			v.pos = s.add(lerp(a, 4.5, -3.5), 1.5 + Math.sin(p) * back + Math.cos(p) * up, -Math.cos(p) * back + Math.sin(p) * up);
			v.look = s.add(0, 1.2 - Math.sin(p) * 14, Math.cos(p) * 14);
			v.fov = 66;
		});
		at(.5);
		mouse(0, true);
		at(3.6);
		mouse(0, false);
		cut(4.5);
		key(W, false);
		// away from the Earth
		cmd("time set 3200");
		place(1240, 700, -1000, 0);
		until(900, () -> SpaceProbe.charted() && SpaceProbe.ready() && Horizon.complete() > .95f);
		place(1240, 1330, -1000, 35);
		head(t -> new float[]{(float) lerp(t / 6, 35, 50), (float) lerp(t / 6, 2, -8)});
		look(35, 2);
		ticks(60);
		key(W, true);
		ticks(20);
		roll("space", (t, d, v) -> {
			Vec3d s = hull(d);
			double yaw = mine() == null ? 0 : mine().getYaw(d), a = ease(t / 6);
			v.pos = around(s, yaw, lerp(a, 42, 140), 13.5, lerp(a, 4.6, 3.4));
			v.look = beside(s, yaw, 0, .3, lerp(a, 0, 2));
			v.fov = 62;
			v.roll = (float) lerp(a, -4, 3);
		});
		at(3.6);
		key(CTRL, true);
		cut(6);
		full(false);
	}

	// ------------------------------------------------------------------ the Moon

	<T> T lunar(Function<ServerWorld, T> f) {
		return server(s -> f.apply(s.getWorld(Voyage.MOON)));
	}

	private void to(double x, double y, double z, double yaw, double pitch) {
		cmd(String.format(Locale.ROOT, "execute in orbitwright:moon run tp @s %.2f %.2f %.2f %.1f %.1f", x, y, z, yaw, pitch));
		look(yaw, pitch);
		ticks(8);
	}

	private void moon() {
		stage("film_moon", false, GameMode.CREATIVE, true, 14);
		cmd("time set 4000");
		cmd("gamemode survival");
		cmd("effect give @s minecraft:resistance infinite 4 true");
		wear(SuitType.MK_43);
		view(Perspective.THIRD_PERSON_BACK);
		int[] c = lunar(w -> {
			var terrain = LunarScanner.terrain(w);
			int[] best = {0, 0, 0};
			double most = -1e9;
			for (int x = -200; x <= 200; x += 20) for (int z = -200; z <= 200; z += 20) {
				double h = terrain.height(x, z), rough = 0;
				for (int i = -2; i < 9; i++) for (int k = -1; k <= 1; k++) rough += Math.abs(terrain.height(x - i * 2 + k * 3, z + i * 3 + k * 2) - h);
				double s = h * .12 - rough;
				if (s > most) {
					most = s;
					best = new int[]{x, (int) h, z};
				}
			}
			return best;
		});
		System.out.println("LUNAR " + c[0] + " " + c[1] + " " + c[2]);
		to(c[0] + .5, c[1] + 6, c[2] + .5, 32, 0);
		ticks(40);
		// a lane without boulders, so that nothing gets between the pilot and the camera
		lunar(w -> {
			var terrain = LunarScanner.terrain(w);
			for (int i = -8; i < 30; i++) for (int k = -9; k <= 9; k++) {
				Vec3d p = beside(v(c[0], 0, c[2]), 32, k * .8, 0, i * .8);
				int x = MathHelper.floor(p.x), z = MathHelper.floor(p.z), h = (int) terrain.height(x, z);
				for (int y = h + 1; y < h + 8; y++) if (!w.getBlockState(new BlockPos(x, y, z)).isAir()) w.setBlockState(new BlockPos(x, y, z), net.minecraft.block.Blocks.AIR.getDefaultState(), 2 | 16);
			}
			return null;
		});
		until(900, () -> Horizon.complete() > .97f && mc.worldRenderer.isTerrainRenderComplete());
		until(200, () -> me().isOnGround());
		ticks(60);
		// the Earth stands at yaw 32
		Vec3d from = call(() -> me().getPos());
		head(t -> new float[]{32, -4});
		roll("moonwalk", (t, d, v) -> {
			Vec3d p = me(d);
			double a = ease(t / 6);
			v.pos = beside(p, 32, lerp(a, -1.3, 1.2), lerp(a, .35, .7), lerp(a, -3.4, -5.2));
			v.look = beside(p, 32, lerp(a, .6, 0), lerp(a, 2.4, 3.0), 4);
			v.fov = 66;
		});
		key(W, true);
		at(1.4);
		key(SPACE, true);
		at(1.7);
		key(SPACE, false);
		at(4);
		key(SPACE, true);
		at(4.3);
		key(SPACE, false);
		cut(6.5);
		key(W, false);
		// a place where somebody has been
		BlockPos s = lunar(w -> LunarScanner.sites(w, LunarSite.FACILITY, 0, 0).getFirst());
		to(s.getX() + 34, s.getY() + 30, s.getZ() + 34, 135, 30);
		tap(Z);
		ticks(5);
		tap(72);
		until(700, () -> mc.worldRenderer.isTerrainRenderComplete());
		ticks(80);
		Vec3d site = v(s.getX() + .5, s.getY(), s.getZ() + .5);
		double w = LunarSite.FACILITY.width;
		roll("site", (t, d, v) -> {
			double turn = lerp(t / 5, .5, 1.25);
			v.pos = site.add(Math.sin(turn) * w * 1.05, w * .38, Math.cos(turn) * w * 1.05);
			v.look = site.add(0, 3, 0);
			v.fov = 58;
			v.third = true;
		});
		cut(5);
		// low over the craters
		cmd("clear @s");
		to(c[0] + .5, c[1] + 40, c[2] - 160.5, 20, 0);
		pilot(p -> {
			StarshipEntity e = new StarshipEntity(p.getServerWorld(), p.getPos(), 20, p);
			p.getServerWorld().spawnEntity(e);
			p.startRiding(e, true);
			return null;
		});
		until(100, this::aboard);
		until(700, () -> mc.worldRenderer.isTerrainRenderComplete() && Horizon.complete() > .97f);
		ticks(40);
		head(t -> new float[]{(float) (26 + 12 * Math.sin(t * .8)), (float) lerp(ease(t / 4), 8, -2)});
		look(26, 8);
		full(true);
		ticks(20);
		roll("lunar_flight", (t, d, v) -> {
			Vec3d p = hull(d);
			double yaw = mine() == null ? 26 : mine().getYaw(d), a = ease(t / 5);
			v.pos = around(p, yaw, lerp(a, 70, 168), 13.5, lerp(a, 1.6, 3.6));
			v.look = beside(p, yaw, 0, lerp(a, 1.4, 3), lerp(a, 0, 7));
			v.fov = 70;
			v.roll = (float) (-6 * Math.cos(t * .8));
		});
		cut(6);
		full(false);
	}
}
