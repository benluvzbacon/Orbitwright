package dev.orbitwright.harness;

import dev.orbitwright.Orbitwright;
import dev.orbitwright.entity.StarshipEntity;
import dev.orbitwright.moon.LunarScanner;
import dev.orbitwright.registry.ModItems;
import dev.orbitwright.space.Journey;
import dev.orbitwright.space.Voyage;
import dev.orbitwright.suit.SuitFlag;
import net.minecraft.client.option.Perspective;
import net.minecraft.registry.RegistryKey;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import net.minecraft.world.World;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/** The lunar shuttle, flown with the keys a player has. */
final class ShipTest extends Script {
	private static final int W = GLFW.GLFW_KEY_W, UP = GLFW.GLFW_KEY_SPACE, DOWN = GLFW.GLFW_KEY_LEFT_SHIFT, FULL = GLFW.GLFW_KEY_LEFT_CONTROL;
	private final int part;

	ShipTest(int part) {
		this.part = part;
	}

	@Override
	void play() {
		switch (part) {
			case 0 -> ground();
			case 1 -> flight();
			case 2 -> moon();
			case 3 -> home();
			case 5, 6 -> far();
			case 7 -> guns();
			case 8 -> stall();
			default -> rules();
		}
	}

	// ------------------------------------------------------------------ helpers

	private StarshipEntity mine() {
		return StarshipEntity.of(mc.player);
	}

	private boolean aboard() {
		return call(() -> mine() != null) && pilot(p -> StarshipEntity.of(p) != null);
	}

	private <T> T ship(Function<StarshipEntity, T> f) {
		return call(() -> f.apply(mine()));
	}

	/** Ships of the world the pilot is in, as the server has them. */
	private int ships() {
		return pilot(p -> {
			int n = 0;
			for (var e : p.getServerWorld().iterateEntities()) if (e instanceof StarshipEntity) n++;
			return n;
		});
	}

	/** Height of the land in the middle of the world, which is made for it if need be. */
	private int top() {
		return world(w -> {
			w.getChunk(0, 0);
			return w.getTopY(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING, 0, 0);
		});
	}

	private boolean in(RegistryKey<World> key) {
		return call(() -> mc.world != null && mc.world.getRegistryKey() == key);
	}

	private static float[] angles(Vec3d d) {
		return new float[]{(float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) -Math.toDegrees(Math.asin(MathHelper.clamp(d.normalize().y, -1, 1)))};
	}

	private void thrust(boolean on) {
		key(W, on);
		key(FULL, on);
	}

	private static String pos(Vec3d v) {
		return String.format(Locale.ROOT, "%.1f %.1f %.1f", v.x, v.y, v.z);
	}

	/** Puts a ship there and the pilot into it. */
	private void start(double x, double y, double z, float yaw) {
		pilot(p -> {
			StarshipEntity s = new StarshipEntity(p.getServerWorld(), new Vec3d(x, y, z), yaw, p);
			p.getServerWorld().spawnEntity(s);
			p.setYaw(yaw);
			p.startRiding(s, true);
			return null;
		});
		until(100, this::aboard);
		look(yaw, 0);
		ticks(2);
	}

	// ------------------------------------------------------------------ scenes

	/** Set down, climb in, take off, land, climb out, pack up. */
	private void ground() {
		create("ship_ground", true, GameMode.SURVIVAL);
		cmd("time set 3200");
		cmd("tp @s 0.5 -60 0.5 0 25");
		cmd("give @s orbitwright:starship");
		ticks(5);
		shot("item");
		use();
		ticks(5);
		check("the ship stands on the ground", ships() == 1, ships());
		check("the item is used up", pilot(p -> p.getInventory().count(ModItems.STARSHIP)) == 0, "");
		look(0, 5);
		ticks(20);
		shot("parked");
		cmd("tp @s 5 -60 1 35 5");
		ticks(30);
		shot("front");
		cmd("tp @s -7.5 -60 3 -70 8");
		ticks(30);
		shot("rear");
		cmd("tp @s 4.5 -57 3 65 25");
		ticks(4);
		cmd("tp @s -2 -60 3.4 -20 -6");
		ticks(30);
		check("the canopy opens for whoever comes near", call(() -> {
			for (var e : mc.world.getEntities()) if (e instanceof StarshipEntity s) return s.hatch;
			return -1f;
		}) == 1, "");
		shot("hatch");
		lookAt(-2, -58.4, 6.5);
		use();
		check("one click and the pilot sits in it", aboard(), "");
		check("the first one aboard flies it", ship(s -> s.pilot() == mc.player), "");
		ticks(30);
		shot("seat");
		look(ship(s -> s.getYaw()) + 100, 15);
		ticks(3);
		shot("seat_side");
		look(ship(s -> s.getYaw()), 45);
		ticks(3);
		shot("seat_down");
		look(ship(s -> s.getYaw()), 5);
		view(Perspective.THIRD_PERSON_BACK);
		ticks(5);
		shot("third");
		double y0 = ship(s -> s.getY());
		key(UP, true);
		ticks(14);
		shot("liftoff");
		ticks(26);
		key(UP, false);
		check("rises on its thrusters", ship(s -> s.getY()) > y0 + 8, ship(s -> s.getY()) - y0);
		ticks(30);
		double y1 = ship(s -> s.getY());
		ticks(30);
		check("hovers when nothing is pressed", Math.abs(ship(s -> s.getY()) - y1) < .3, ship(s -> s.getY()) - y1);
		check("the gear is folded in the air", ship(s -> s.gear) < .1, ship(s -> s.gear));
		shot("hover");
		key(DOWN, true);
		ticks(10);
		check("sneaking in the air does not throw the pilot out", aboard(), "");
		until(400, () -> mine() == null || mine().landed());
		check("comes down on its gear", aboard() && ship(s -> s.landed() && s.gear > .9), ship(s -> pos(s.getPos())));
		ticks(15);
		check("landing with the key held keeps the pilot in", aboard(), "");
		shot("landed");
		key(DOWN, false);
		ticks(6);
		key(DOWN, true);
		ticks(4);
		key(DOWN, false);
		check("the next press climbs out", until(25, () -> !aboard() && mc.player.isOnGround()), call(() -> pos(me().getPos())));
		check("nobody was hurt", pilot(p -> p.getHealth() == p.getMaxHealth()), "");
		view(Perspective.FIRST_PERSON);
		Vec3d at = world(w -> {
			for (var e : w.iterateEntities()) if (e instanceof StarshipEntity s) return s.getPos();
			return Vec3d.ZERO;
		});
		lookAt(at.x, at.y + 1.4, at.z);
		ticks(10);
		shot("out");
		for (int i = 0; i < 5; i++) {
			mouse(0, true);
			ticks(2);
			mouse(0, false);
			ticks(6);
		}
		ticks(30);
		check("five hits pack it up", ships() == 0, ships());
		check("and give the item back", world(w -> {
			for (var e : w.iterateEntities()) if (e instanceof net.minecraft.entity.ItemEntity i && i.getStack().isOf(ModItems.STARSHIP)) return true;
			return false;
		}) || pilot(p -> p.getInventory().count(ModItems.STARSHIP)) == 1, "");
	}

	/** Speed, curves, walls. */
	private void flight() {
		create("ship_flight", false, GameMode.SURVIVAL);
		cmd("time set 2600");
		int top = top();
		cmd("tp @s 0 " + (top + 60) + " 0 0 0");
		start(0, top + 60, 0, 0);
		view(Perspective.THIRD_PERSON_BACK);
		until(600, () -> mc.worldRenderer.isTerrainRenderComplete());
		ticks(60);
		look(0, 6);
		key(W, true);
		ticks(50);
		double cruise = ship(StarshipEntity::speed) * 20;
		shot("cruise");
		look(75, 4);
		ticks(12);
		shot("bank");
		check("leans into a curve", Math.abs((float) this.<Float>ship(s -> s.roll)) > 14, ship(s -> s.roll));
		ticks(40);
		check("the nose follows the view", Math.abs(MathHelper.wrapDegrees(ship(s -> s.getYaw()) - 75)) < 6, ship(s -> s.getYaw()));
		view(Perspective.FIRST_PERSON);
		look(75, 2);
		ticks(10);
		shot("cockpit");
		look(-10, 4);
		ticks(12);
		shot("cockpit_bank");
		look(75, -4);
		key(FULL, true);
		ticks(60);
		int[] lost = {0, 0};
		double[] full = {0};
		for (int i = 0; i < 100; i++) {                                       // over land that nobody has seen before
			ticks(1);
			run(() -> {
				if (mine() == null) lost[0]++;
				else {
					full[0] = Math.max(full[0], mine().speed() * 20);
					if (mine().speed() < 1) lost[1]++;
				}
			});
		}
		check("the pilot keeps the ship over new land", lost[0] == 0, lost[0] + " ticks without it, " + lost[1] + " of 100 waiting for land");
		view(Perspective.THIRD_PERSON_BACK);
		ticks(20);
		shot("boost");
		look(75, -50);
		ticks(30);
		shot("climb");
		view(Perspective.THIRD_PERSON_FRONT);
		ticks(3);
		shot("climb_front");
		view(Perspective.FIRST_PERSON);
		thrust(false);
		ticks(60);
		check("cruises and boosts", cruise > 22 && full[0] > 50, String.format(Locale.ROOT, "%.0f and %.0f m/s", cruise, full[0]));
		check("stops by itself", ship(StarshipEntity::speed) < .1, ship(StarshipEntity::speed));
		// a wall of obsidian across the way
		Vec3d a = ship(s -> s.getPos());
		int x = MathHelper.floor(a.x), y = 300, z = MathHelper.floor(a.z);
		cmd(String.format("fill %d %d %d %d %d %d obsidian", x - 14, y - 12, z + 60, x + 14, y + 12, z + 61));
		pilot(p -> {
			StarshipEntity s = StarshipEntity.of(p);
			s.travel(p.getServerWorld(), new Vec3d(x + .5, y, z + .5), Vec3d.ZERO, 0, 0);
			return null;
		});
		ticks(20);
		check("a leap by the server reaches the pilot", aboard() && ship(s -> Math.abs(s.getY() - y) < 3), ship(s -> pos(s.getPos())));
		look(0, 0);
		ticks(5);
		thrust(true);
		ticks(100);
		thrust(false);
		double gap = z + 60 - ship(s -> s.getZ());
		check("brakes before a wall", gap > 5 && gap < 12, gap);
		check("the crew is unharmed", pilot(p -> p.getHealth() == p.getMaxHealth()), "");
		shot("wall");
		check("server and pilot agree", pilot(p -> StarshipEntity.of(p).getPos()).distanceTo(ship(s -> s.getPos())) < 1.5, pilot(p -> pos(StarshipEntity.of(p).getPos())) + " / " + ship(s -> pos(s.getPos())));
	}

	/** Low and fast over a long stretch of land that nobody has been to, then down onto it. */
	private void far() {
		boolean wide = part == 6;                                              // as far as the game lets one look, on its own, with the frames counted
		run(() -> {
			mc.options.getViewDistance().setValue(wide ? 32 : 16);
			if (wide) {
				mc.options.getMaxFps().setValue(260);
				mc.options.getEnableVsync().setValue(false);
			}
		});
		create(wide ? "ship_wide" : "ship_far", false, GameMode.SURVIVAL);
		cmd("time set 2600");
		int top = top();
		cmd("tp @s 0 " + (top + 1) + " 0 0 0");
		start(0, top + 30, 0, 75);
		until(600, () -> dev.orbitwright.client.horizon.Horizon.complete() > .9f);
		look(75, 0);
		Vec3d a = ship(s -> s.getPos());
		thrust(true);
		ticks(40);
		int[] n = {0, 0, 0, 0};
		double[] v = {0};
		int all = 700;
		List<Integer> fps = new ArrayList<>();
		long[] memory = {0};
		for (int i = 0; i < all; i++) {
			ticks(1);
			run(() -> {
				StarshipEntity s = mine();
				if (s == null) {
					n[0]++;
					return;
				}
				if (Math.hypot(s.getVelocity().x, s.getVelocity().z) < 1) n[1]++;
				if (!s.getWorld().getChunkManager().isChunkLoaded(s.getBlockX() >> 4, s.getBlockZ() >> 4)) n[2]++;
				v[0] = Math.max(v[0], s.speed() * 20);
				if (n[3]++ % 20 == 19) fps.add(mc.getCurrentFps());
				memory[0] = Math.max(memory[0], Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory());
			});
			if (i == 200) shot("low");
			if (i == 640) shot("later");
		}
		thrust(false);
		double way = call(() -> mine() == null ? 0 : mine().getPos().subtract(a).horizontalLength());
		check("never out of the ship", n[0] == 0, n[0]);
		check("flies on where the land is still being made", n[1] < 20, String.format(Locale.ROOT, "%d of %d ticks slow, %d over land not there yet, %.0f blocks at up to %.0f m/s", n[1], all, n[2], way, v[0]));
		java.util.Collections.sort(fps);
		if (wide) check("pictures per second", fps.get(1) > 40, fps.get(fps.size() / 2) + " in the middle, " + fps.get(1) + " at worst, " + memory[0] / 1_000_000 + " of " + Runtime.getRuntime().maxMemory() / 1_000_000 + " MB");
		until(300, () -> mine().speed() < .1);
		double gap = pilot(p -> StarshipEntity.of(p).getPos()).distanceTo(ship(s -> s.getPos()));
		check("the server kept up", gap < 2, gap);
		until(400, () -> mc.worldRenderer.isTerrainRenderComplete());
		key(DOWN, true);
		until(700, () -> mine() == null || mine().landed() || mine().isTouchingWater());
		key(DOWN, false);
		ticks(10);
		check("comes down onto the new land", aboard() && call(() -> mine().getWorld().isSpaceEmpty(mine())), ship(s -> pos(s.getPos())));
		view(Perspective.THIRD_PERSON_BACK);
		ticks(10);
		shot("down");
		check("the crew is unharmed", pilot(p -> p.getHealth() == p.getMaxHealth()), "");
	}

	/** The long guns, the wings, and the button that must not dig up the ground any more. */
	private void guns() {
		create("ship_guns", true, GameMode.SURVIVAL);
		cmd("time set 12300");
		cmd("gamerule doMobSpawning false");
		cmd("tp @s 0.5 -60 0.5 0 0");
		cmd("fill -4 -61 -4 4 -61 4 stone");
		cmd("summon iron_golem 0 -60 70 {NoAI:1b,Tags:[\"mark\"]}");
		cmd("summon cow 40 -60 45 {NoAI:1b,Tags:[\"side\"]}");
		start(.5, -60, .5, 0);
		ticks(20);
		check("wings up on the ground", ship(s -> s.fold) == 1, ship(s -> s.fold));
		view(Perspective.THIRD_PERSON_BACK);
		look(35, 12);
		ticks(6);
		shot("parked");
		look(0, 40);
		mouse(0, true);
		ticks(12);
		mouse(0, false);
		ticks(10);
		check("the trigger digs no holes", world(w -> {
			for (BlockPos b : BlockPos.iterate(-4, -61, -4, 4, -61, 4)) if (w.getBlockState(b).isAir()) return false;
			return true;
		}), "");
		look(0, 4);
		key(UP, true);
		ticks(16);
		key(UP, false);
		ticks(40);
		check("wings spread in the air", ship(s -> s.fold) == 0, ship(s -> s.fold));
		float health = world(w -> w.getEntitiesByType(net.minecraft.entity.EntityType.IRON_GOLEM, e -> true).getFirst().getHealth());
		int[] seen = {0};
		for (int k = 0; k < 2; k++) {
			view(k == 0 ? Perspective.THIRD_PERSON_BACK : Perspective.FIRST_PERSON);
			aimAt(0, -58.6, 70);
			ticks(12);
			aimAt(0, -58.6, 70);
			mouse(0, true);
			for (int i = 0; i < 14; i++) {
				ticks(1);
				run(() -> {
					int n = 0;
					for (var e : mc.world.getEntities()) if (e instanceof dev.orbitwright.entity.PulsarBoltEntity) n++;
					seen[0] = Math.max(seen[0], n);
				});
				if (i == 9 || i == 11) shot(k == 0 ? "fire" + i : "fire_cockpit" + i);
			}
			mouse(0, false);
			ticks(12);
		}
		check("bolts fly", seen[0] >= 2, seen[0] + " at once");
		float left = world(w -> w.getEntitiesByType(net.minecraft.entity.EntityType.IRON_GOLEM, e -> true).stream().findFirst().map(net.minecraft.entity.LivingEntity::getHealth).orElse(0f));
		check("and hit what the pilot looks at", left < health - 30, health + " -> " + left);
		check("nothing else is hurt", world(w -> w.getEntitiesByType(net.minecraft.entity.EntityType.COW, e -> e.getHealth() == e.getMaxHealth()).size()) == 1, "");
		boolean quiet = until(80, () -> bolts() == 0);                         // what is on its way may arrive
		for (int i = 0; i < 20 && quiet; i++) {
			ticks(1);
			quiet = bolts() == 0;
		}
		check("letting go stops the guns", quiet, bolts() + " in the air");
		check("nor the ship or its pilot", aboard() && pilot(p -> p.getHealth() == p.getMaxHealth()), "");
		view(Perspective.THIRD_PERSON_BACK);
		look(0, -30);
		thrust(true);
		ticks(34);
		check("wings sweep back at full thrust", ship(s -> s.sweep) == 1, ship(s -> s.sweep));
		look(20, -12);
		ticks(5);
		shot("dive");
		mouse(0, true);
		ticks(8);
		double[] ahead = {-1e9};
		until(30, () -> {
			Vec3d nose = Vec3d.fromPolar(mine().getPitch(), mine().getYaw());
			for (var e : mc.world.getEntities()) if (e instanceof dev.orbitwright.entity.PulsarBoltEntity b) ahead[0] = Math.max(ahead[0], b.getPos().subtract(mine().getPos()).dotProduct(nose));
			return ahead[0] > 60;
		});
		for (int i = 0; i < 4; i++) {
			shot("dive_fire" + i);
			ticks(1);
		}
		mouse(0, false);
		check("the bolts leave a ship at full speed behind", ahead[0] > 60, String.format(Locale.ROOT, "%.0f blocks ahead at %.0f m/s", ahead[0], ship(StarshipEntity::speed) * 20));
		view(Perspective.THIRD_PERSON_FRONT);
		ticks(4);
		shot("dive_front");
		thrust(false);
		view(Perspective.FIRST_PERSON);
	}

	private void aimAt(double x, double y, double z) {
		float[] a = angles(new Vec3d(x, y, z).subtract(call(() -> me().getEyePos())));
		look(a[0], a[1]);
	}

	/** From the grass to the Moon, against the clock. */
	private void moon() {
		create("ship_moon", false, GameMode.SURVIVAL, true);
		cmd("time set 4000");
		int top = top();
		cmd("tp @s 0 " + (top + 1) + " 0 0 0");
		start(0, top + 1.5, 0, 0);
		until(600, () -> mc.worldRenderer.isTerrainRenderComplete());
		ticks(40);
		long t0 = Harness.ticks;
		key(UP, true);
		ticks(20);
		key(UP, false);
		float[] m = call(() -> angles(new Vec3d(Journey.moon(me().getY()))));
		look(m[0], -80);
		thrust(true);
		until(1200, () -> mine() == null || mine().getY() > 320);
		view(Perspective.THIRD_PERSON_BACK);
		ticks(6);
		shot("sky");
		until(1200, () -> mine() == null || mine().getY() > 760);
		shot("edge");
		view(Perspective.FIRST_PERSON);
		until(1200, () -> mine() == null || mine().getY() > StarshipEntity.top() + 40);
		long orbit = Harness.ticks - t0;
		look(m[0], m[1]);
		ticks(14);
		shot("orbit");
		ticks(18);
		shot("warp");
		for (int i = 0; i < 200 && !in(Voyage.DEEP); i++) ticks(1);
		check("full thrust towards the Moon leaves orbit", in(Voyage.DEEP), "");
		for (int i = 0; i < 60 && !aboard(); i++) ticks(1);
		check("the ship comes along", aboard(), "");
		long deep = Harness.ticks;
		look2();
		ticks(20);
		shot("deep_first");
		view(Perspective.THIRD_PERSON_BACK);
		ticks(6);
		shot("deep_third");
		view(Perspective.FIRST_PERSON);
		double[] v = {0, 0};
		for (int i = 0; i < 1600 && in(Voyage.DEEP); i++) {
			ticks(1);
			v[0] = Math.max(v[0], call(() -> mine() == null ? 0 : mine().speed()));
			double s = call(() -> mine() == null ? 0 : Voyage.progress(mine().getPos()));
			if (v[1] == 0 && s > .55) {
				v[1] = 1;
				shot("halfway");
			} else if (v[1] == 1 && s > .88) {
				v[1] = 2;
				shot("approach");
			}
		}
		check("the course computer holds the way without a hand on the view", in(Voyage.MOON), call(() -> Voyage.progress(me().getPos())));
		long way = Harness.ticks - deep;
		for (int i = 0; i < 60 && !aboard(); i++) ticks(1);
		check("arrives above the Moon in the ship", aboard(), call(() -> pos(me().getPos())));
		ticks(16);
		shot("arrival");
		BlockPos goal = server(s -> LunarScanner.landing(s.getWorld(Voyage.MOON)));
		for (int i = 0; i < 700 && call(() -> mine() != null && mine().height(20) >= 20); i++) {
			Vec3d d = goal.toCenterPos().add(0, 14, 0).subtract(call(() -> me().getEyePos()));
			float[] a = angles(d);
			if (d.horizontalLength() < 60) {
				thrust(false);
				key(DOWN, true);
			} else look(a[0], a[1]);
			ticks(1);
		}
		thrust(false);
		key(DOWN, true);
		view(Perspective.THIRD_PERSON_BACK);
		look(call(() -> me().getYaw()) + 40, 12);
		until(500, () -> mine() == null || mine().height(20) < 5);
		shot("dust");
		until(300, () -> mine() == null || mine().landed());
		long all = Harness.ticks - t0;
		key(DOWN, false);
		ticks(20);
		check("lands on the Moon", aboard() && ship(s -> s.landed()), ship(s -> pos(s.getPos())));
		shot("landed");
		check("ground to ground", all < 90 * 20, String.format(Locale.ROOT, "%.0f s: orbit after %.0f s, between the worlds %.0f s, top speed %.0f m/s", all / 20.0, orbit / 20.0, way / 20.0, v[0] * 20));
		check("air and health untouched without a suit", pilot(p -> p.getHealth() == p.getMaxHealth() && p.getAir() == p.getMaxAir()), pilot(p -> p.getHealth() + ", " + p.getAir()));
		check("advancement granted", pilot(p -> p.getAdvancementTracker().getProgress(p.server.getAdvancementLoader().get(Orbitwright.id("moon"))).isDone()), "");
		view(Perspective.FIRST_PERSON);
		look(32, -14);
		ticks(5);
		shot("earth");
	}

	private void look2() {
		float[] a = call(() -> angles(Voyage.heading(Voyage.progress(me().getPos()))));
		look(a[0], a[1]);
	}

	/** Back again. */
	private void home() {
		create("ship_home", false, GameMode.SURVIVAL, true);
		cmd("time set 4000");
		cmd("execute in orbitwright:moon run tp @s 40 500 30 0 0");
		ticks(5);
		start(40, 500, 30, 0);
		check("aboard above the Moon", aboard(), "");
		until(300, () -> mc.worldRenderer.isTerrainRenderComplete());
		look(0, -80);
		thrust(true);
		for (int i = 0; i < 500 && !in(Voyage.DEEP); i++) ticks(1);
		for (int i = 0; i < 60 && !aboard(); i++) ticks(1);
		check("climbing leads home", in(Voyage.DEEP) && aboard(), "");
		float[] a = call(() -> angles(Voyage.heading(Voyage.progress(me().getPos())).multiply(-1)));
		look(a[0], a[1]);
		ticks(30);
		shot("away");
		long t = Harness.ticks;
		boolean[] near = {false};
		for (int i = 0; i < 1600 && in(Voyage.DEEP); i++) {
			ticks(1);
			if (!near[0] && call(() -> mine() != null && Voyage.progress(mine().getPos()) < .16)) {
				near[0] = true;
				shot("earth_near");
			}
		}
		check("the computer flies the ship home", in(World.OVERWORLD), String.format(Locale.ROOT, "%.0f s", (Harness.ticks - t) / 20.0));
		for (int i = 0; i < 60 && !aboard(); i++) ticks(1);
		check("in orbit in the ship", aboard(), "");
		look(0, 86);
		ticks(20);
		shot("orbit");
		until(1200, () -> mine() == null || mine().height(60) < 55 && mine().getY() < 300);
		thrust(false);
		key(DOWN, true);
		until(900, () -> mine() == null || mine().landed());
		key(DOWN, false);
		ticks(10);
		check("back on Earth, unharmed", aboard() && ship(s -> s.landed()) && pilot(p -> p.getHealth() == p.getMaxHealth()), ship(s -> pos(s.getPos())));
		view(Perspective.THIRD_PERSON_BACK);
		ticks(10);
		shot("landed");
	}

	private void rules() {
		create("ship_rules", true, GameMode.SURVIVAL);
		cmd("time set 6000");
		cmd("give @s orbitwright:starship");
		// no room
		cmd("fill -8 -60 5 8 -56 5 stone");
		cmd("tp @s 0.5 -60 0.5 0 25");
		use();
		check("needs room", ships() == 0 && pilot(p -> p.getInventory().count(ModItems.STARSHIP)) == 1, ships());
		cmd("fill -8 -60 5 8 -56 5 air");
		// too big for it
		cmd("orbitwright suit @s mk_44");
		cmd("tp @s 0.5 -60 0.5 0 40");
		use();
		ticks(5);
		check("set down", ships() == 1, ships());
		cmd("tp @s 0.5 -60 3 0 5");
		lookAt(.5, -58.6, 7);
		use();
		check("the Mammoth does not fit in", !aboard(), "");
		cmd("orbitwright suit @s mk_3");
		ticks(5);
		use();
		check("the MK 3 does", aboard(), "");
		ticks(10);
		view(Perspective.THIRD_PERSON_BACK);
		look(ship(s -> s.getYaw()) + 30, 10);
		ticks(5);
		shot("suited");
		view(Perspective.FIRST_PERSON);
		look(ship(s -> s.getYaw()), 5);
		ticks(5);
		shot("helmet");
		hold(UP, 60);
		ticks(20);
		// no weapons through the canopy
		int energy = pilot(dev.orbitwright.suit.SuitManager::energy);
		hold(GLFW.GLFW_KEY_V, 20);
		check("weapons stay silent aboard", pilot(dev.orbitwright.suit.SuitManager::energy) >= energy, energy);
		// saving in the air
		Vec3d was = ship(s -> s.getPos());
		quitToTitle();
		load("ship_rules");
		ticks(20);
		check("a game saved in flight goes on in flight", aboard() && ship(s -> s.getPos()).distanceTo(was) < 3, call(() -> pos(me().getPos())) + " / " + pos(was));
		check("one ship, not two", ships() == 1, ships());
		// out of a flying ship
		tap(GLFW.GLFW_KEY_Z);
		ticks(6);
		check("the flight key bails out", !aboard(), "");
		shot("bailed");
		check("a flying suit takes over", call(() -> SuitFlag.FLYING.on(me())) || call(() -> me().getY()) > -60, call(() -> pos(me().getPos())));
		int[] n = {0};
		until(900, () -> {
			for (var e : mc.world.getEntities()) if (e instanceof StarshipEntity s && s.landed()) return ++n[0] > 5;
			return false;
		});
		check("the empty ship lands by itself", n[0] > 5, "");
		ticks(20);
		// water
		cmd("fill -20 -61 20 20 -58 50 water");
		cmd("tp @s 0.5 -57 30 0 0");
		start(.5, -50, 34, 0);
		key(DOWN, true);
		ticks(160);
		key(DOWN, false);
		check("floats on water", aboard() && ship(s -> s.getY()) > -59.5, ship(s -> s.getY()));
		check("nobody drowns in the cockpit", pilot(p -> p.getAir() == p.getMaxAir()), pilot(p -> p.getAir()));
		shot("water");
	}

	/** At full speed the server stands still for some seconds, as it does when a PC is overloaded; then it catches up in one go. */
	private void stall() {
		run(() -> mc.options.getViewDistance().setValue(12));
		create("ship_stall", false, GameMode.SURVIVAL);
		cmd("time set 2600");
		int top = top();
		cmd("tp @s 0 " + (top + 1) + " 0 0 0");
		start(0, top + 60, 0, 75);
		ticks(60);
		look(75, 0);
		thrust(true);
		ticks(80);
		for (int seconds : new int[]{1, 3, 6}) {
			int[] out = {0};
			Vec3d from = ship(s -> s.getPos());
			mc.getServer().execute(() -> sleep(seconds * 1000L));
			for (int i = 0; i < seconds * 20 + 60; i++) {
				ticks(1);
				run(() -> {
					if (mine() == null) out[0]++;
				});
			}
			check("the crew stays aboard when the server stands still for " + seconds + " s", out[0] == 0, out[0] + " ticks outside, " + call(() -> mine() == null ? "gone" : Math.round(mine().getPos().distanceTo(from)) + " blocks further"));
			if (call(() -> mine() == null)) {
				ticks(60);
				check("and is back in it later", aboard(), pilot(p -> StarshipEntity.of(p) != null));
				return;
			}
		}
		thrust(false);
		until(300, () -> mine().speed() < .1);
		double gap = pilot(p -> StarshipEntity.of(p).getPos()).distanceTo(ship(s -> s.getPos()));
		check("the server kept up", gap < 2, gap);
		check("the crew is unharmed", pilot(p -> p.getHealth() == p.getMaxHealth()), "");
	}

	private int bolts() {
		return world(w -> w.getEntitiesByType(dev.orbitwright.registry.ModEntities.PULSAR_BOLT, e -> true).size());
	}
}
