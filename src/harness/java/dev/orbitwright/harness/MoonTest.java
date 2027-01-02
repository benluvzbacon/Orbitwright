package dev.orbitwright.harness;

import com.mojang.serialization.Lifecycle;
import dev.orbitwright.Orbitwright;
import dev.orbitwright.client.space.SpaceProbe;
import dev.orbitwright.moon.LunarScanner;
import dev.orbitwright.moon.LunarSite;
import dev.orbitwright.registry.ModBlocks;
import dev.orbitwright.space.Journey;
import dev.orbitwright.space.Voyage;
import dev.orbitwright.suit.SuitFlag;
import dev.orbitwright.suit.SuitManager;
import net.minecraft.block.entity.LootableContainerBlockEntity;
import net.minecraft.client.option.Perspective;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import net.minecraft.world.World;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/** The Moon and the way there. */
final class MoonTest extends Script {
	private final int part;

	MoonTest(int part) {
		this.part = part;
	}

	@Override
	void play() {
		switch (part) {
			case 7 -> land();
			case 8 -> reentry();
			case 0 -> way();
			case 1 -> ground();
			case 2 -> places();
			case 3 -> trip();
			case 4 -> home();
			case 5 -> rules();
			case 9 -> jumps("moon_jump_a");
			case 10 -> jumps("moon_jump_b");
			case 11 -> jumps("moon_jump_c");
			case 12 -> jumps("moon_jump_d");
			default -> moves();
		}
	}

	<T> T moon(Function<ServerWorld, T> f) {
		return server(s -> f.apply(s.getWorld(Voyage.MOON)));
	}

	private void deep(double s, double yaw, double pitch) {
		Vec3d p = Voyage.point(s);
		cmd(String.format(Locale.ROOT, "execute in orbitwright:deep_space run tp @s %.2f %.2f %.2f %.1f %.1f", p.x, p.y, p.z, yaw, pitch));
		look(yaw, pitch);
		ticks(8);
	}

	private void at(double x, double y, double z, double yaw, double pitch) {
		cmd(String.format(Locale.ROOT, "execute in orbitwright:moon run tp @s %.2f %.2f %.2f %.1f %.1f", x, y, z, yaw, pitch));
		look(yaw, pitch);
		ticks(8);
	}

	private static float[] angles(Vec3d d) {
		return new float[]{(float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) -Math.toDegrees(Math.asin(d.normalize().y))};
	}

	/** Pictures from the whole way. */
	private void way() {
		create("moon_way", false, GameMode.SPECTATOR);
		cmd("time set 4000");
		hud(false);
		check("the world is not called experimental", server(s -> s.getSaveProperties().getLifecycle()) == Lifecycle.stable(), server(s -> s.getSaveProperties().getLifecycle()));
		cmd("tp @s 200 1000 100 0 40");
		until(600, () -> SpaceProbe.charted() && SpaceProbe.ready());
		ticks(60);
		float[] m = call(() -> angles(new Vec3d(dev.orbitwright.space.Journey.moon(me().getY()))));
		look(m[0], m[1]);
		ticks(3);
		shot("orbit_moon");
		deep(.004, 30, 45);
		ticks(40);
		check("in deep space", call(() -> mc.world.getRegistryKey() == Voyage.DEEP), "");
		shot("000_back");
		for (int i : new int[]{0, 15, 30, 45, 60, 72, 80, 86, 92, 97}) {
			double s = i / 100.0 + .004;
			float[] a = angles(Voyage.heading(s));
			deep(s, a[0], a[1]);
			if (i >= 60) until(200, SpaceProbe::land);
			shot(String.format("%03d", i));
		}
		float[] a = angles(Voyage.heading(.5));
		deep(.5, a[0] + 180, -a[1]);
		shot("050_back");
		deep(.985, 212, 10);
		shot("099_side");
	}

	private void ground() {
		create("moon_ground", false, GameMode.SPECTATOR, true);
		cmd("time set 4000");
		hud(false);
		at(0, 640, 0, 0, 50);
		until(400, SpaceProbe::land);
		ticks(60);
		shot("640");
		at(0, 400, 0, 0, 40);
		ticks(20);
		shot("400");
		at(0, 325, 0, 0, 35);
		until(900, () -> mc.worldRenderer.isTerrainRenderComplete());
		ticks(60);
		shot("325");
		int y = moon(w -> (int) LunarScanner.terrain(w).height(0, 0)) + 3;
		at(0, y + 40, 0, 0, 20);
		ticks(40);
		shot("040");
		for (int yaw = 0; yaw < 360; yaw += 90) {
			at(0, y, 0, yaw, 4);
			ticks(10);
			shot("walk_" + yaw);
		}
		at(0, y, 0, 32, -38);
		shot("earth");
		at(0, y + 6, 0, 0, 8);
		run(() -> mc.options.getMaxFps().setValue(260));
		ticks(70);
		check("the view of the land costs little", call(() -> mc.getCurrentFps()) > 60, call(() -> mc.getCurrentFps()) + " frames per second");
		at(0, y, 0, 150, -25);
		shot("sun");
		at(0, y, 0, -60, -40);
		shot("stars");
	}

	/** Every kind of site and a way into the caves. */
	private void places() {
		create("moon_places", false, GameMode.SPECTATOR, true);
		cmd("time set 4000");
		hud(false);
		for (LunarSite kind : LunarSite.values()) {
			BlockPos p = moon(w -> LunarScanner.sites(w, kind, 0, 0).getFirst());
			double r = kind.width * .95;
			at(p.getX() + r, p.getY() + r * .7, p.getZ() + r, 135, 32);
			until(600, () -> mc.worldRenderer.isTerrainRenderComplete());
			ticks(50);
			shot(kind.key);
			at(p.getX() - r, p.getY() + r * .45, p.getZ() - r * .8, -50, 20);
			ticks(30);
			shot(kind.key + "_2");
			at(p.getX(), p.getY() + 45, p.getZ() + .1, 180, 90);
			ticks(20);
			shot(kind.key + "_top");
			for (int i = 0; i < 4; i++) {
				double a = Math.PI / 2 * i;
				at(p.getX() + .5 + Math.cos(a) * 3, p.getY() + 1, p.getZ() + .5 + Math.sin(a) * 3, i * 90 + 90, 6);
				ticks(6);
				shot(kind.key + "_in" + i);
			}
			boolean built = moon(w -> w.getStructureAccessor().getStructureAt(p, w.getRegistryManager().get(net.minecraft.registry.RegistryKeys.STRUCTURE).get(dev.orbitwright.Orbitwright.id(kind.key))).hasChildren());
			check(kind.key + " stands where the scanner says", built, p);
		}
		BlockPos c = moon(w -> LunarScanner.caves(w, 0, 0).getFirst());
		at(c.getX() + 14, c.getY() + 12, c.getZ() + 14, 135, 40);
		until(600, () -> mc.worldRenderer.isTerrainRenderComplete());
		ticks(40);
		shot("pit");
		at(c.getX() + 10, c.getY() - 31, c.getZ() + 10, 135, -10);
		ticks(30);
		shot("hall");
		int[] crystals = moon(w -> {
			int n = 0;
			BlockPos seen = null;
			for (BlockPos b : BlockPos.iterate(c.add(-30, -60, -30), c.add(30, 0, 30))) if (w.getBlockState(b).isOf(ModBlocks.HELIUM_CRYSTAL)) {
				n++;
				seen = b.toImmutable();
			}
			return seen == null ? new int[]{0, 0, 0, 0} : new int[]{n, seen.getX(), seen.getY(), seen.getZ()};
		});
		check("helium-3 grows in the cave below the pit", crystals[0] >= 8, crystals[0] + " crystals");
		// from the open side of the crystal, as far back as the cave allows
		double[] eye = moon(w -> {
			BlockPos b = new BlockPos(crystals[1], crystals[2], crystals[3]);
			var d = w.getBlockState(b).get(net.minecraft.block.AmethystClusterBlock.FACING);
			int far = 1;
			while (far < 5 && w.getBlockState(b.offset(d, far + 1)).isAir()) far++;
			var e = b.toCenterPos().add(net.minecraft.util.math.Vec3d.of(d.getVector()).multiply(far - .4));
			return new double[]{e.x, e.y - 1.62, e.z};
		});
		cmd("effect give @s minecraft:night_vision 60 0 true");
		at(eye[0], eye[1], eye[2], 0, 0);
		run(() -> me().lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES, new BlockPos(crystals[1], crystals[2], crystals[3]).toCenterPos()));
		ticks(20);
		shot("crystals");
		at(c.getX(), c.getY() - 34, c.getZ(), 0, -80);
		ticks(20);
		shot("up_the_shaft");
	}

	private boolean in(RegistryKey<World> key) {
		return call(() -> mc.world != null && mc.world.getRegistryKey() == key);
	}

	private double speed() {
		return call(() -> new Vec3d(me().getX() - me().prevX, me().getY() - me().prevY, me().getZ() - me().prevZ).length() * 20);
	}

	private void thrust(boolean on) {
		key(GLFW.GLFW_KEY_W, on);
		key(GLFW.GLFW_KEY_LEFT_CONTROL, on);
	}

	/** Lifts off in orbit and burns towards the Moon; true once the pilot is on the way. */
	private boolean depart(String suit, double x, double z, boolean pictures) {
		cmd("time set 4000");
		cmd("orbitwright suit @s " + suit);
		for (int i = 0; i < 6; i++) {                                         // while the server is still making the land below, one falls
			cmd(String.format(Locale.ROOT, "tp @s %.1f 1250 %.1f 0 0", x, z));
			ticks(20);
			if (call(() -> me().getY()) > 1200) break;
		}
		tap(GLFW.GLFW_KEY_SPACE);
		tap(GLFW.GLFW_KEY_SPACE);
		ticks(4);
		check("in flight in orbit", pilot(SuitFlag.FLYING::on), me().getY());
		if (pictures) {
			look(100, 20);
			ticks(10);
			shot("orbit_away");
		}
		float[] m = call(() -> angles(new Vec3d(Journey.moon(me().getY()))));
		look(m[0], m[1]);
		ticks(5);
		if (pictures) shot("orbit_aimed");
		thrust(true);
		ticks(30);
		if (pictures) shot("injection");
		// the way must be free of loading screens
		for (int i = 0; i < 120 && !in(Voyage.DEEP); i++) ticks(1);
		if (pictures) shot("departure");
		return in(Voyage.DEEP);
	}

	/** Follows the course to a part of the way, looking where a pilot would. */
	private boolean follow(double from, double to, int limit) {
		boolean out = to > from;
		for (int i = 0; i < limit; i += 2) {
			if (!in(Voyage.DEEP)) return true;
			double s = call(() -> Voyage.progress(me().getPos()));
			if (out ? s >= to : s <= to) return true;
			Vec3d d = Voyage.point(s + (out ? .03 : -.03)).subtract(call(() -> me().getEyePos()));
			float[] a = angles(d);
			look(a[0], a[1]);
			ticks(2);
		}
		return false;
	}

	private void trip() {
		create("moon_trip", false, GameMode.SURVIVAL, true);
		check("the burn starts the journey", depart("mk_43", 200, 100, true), "");
		int energy = pilot(SuitManager::energy);
		long t0 = Harness.ticks;
		follow(0, .06, 200);
		shot("leaving");
		follow(0, .3, 900);
		view(Perspective.THIRD_PERSON_BACK);
		follow(0, .34, 200);
		shot("cruise_3rd");
		view(Perspective.FIRST_PERSON);
		double v = speed();
		follow(0, .5, 700);
		shot("halfway");
		check("keeps its speed through the change of worlds", v > 60 && pilot(SuitFlag.FLYING::on), String.format(Locale.ROOT, "%.0f m/s, %.0f s to here, %d > %d SE", v, (Harness.ticks - t0) / 20.0, energy, pilot(SuitManager::energy)));
	}

	private void launch() {
		tap(GLFW.GLFW_KEY_SPACE);
		tap(GLFW.GLFW_KEY_SPACE);
		ticks(4);
		check("in flight", pilot(SuitFlag.FLYING::on), me().getY());
	}

	private void land() {
		create("moon_land", false, GameMode.SURVIVAL, true);
		cmd("time set 4000");
		cmd("orbitwright suit @s mk_43");
		Vec3d way = Voyage.heading(.66);
		deep(.66, angles(way)[0], angles(way)[1]);
		launch();
		thrust(true);
		follow(0, .9, 1200);
		shot("approach");
		follow(0, 1.2, 600);
		for (int i = 0; i < 100 && !in(Voyage.MOON); i++) ticks(1);
		check("arrives at the Moon", in(Voyage.MOON), me().getPos());
		check("no loading screen", call(() -> mc.currentScreen == null || dev.orbitwright.client.space.Passage.seamless()), call(() -> String.valueOf(mc.currentScreen)));
		shot("arrival");
		check("still flying", pilot(SuitFlag.FLYING::on), pilot(p -> p.getPos()));
		BlockPos goal = moon(w -> LunarScanner.landing(w));
		for (int i = 0; i < 300 && call(() -> me().getY()) > 230; i++) {
			float[] a = angles(goal.toCenterPos().subtract(call(() -> me().getEyePos())));
			look(a[0], a[1]);
			ticks(2);
			if (i == 40) shot("descent");
		}
		shot("low");
		thrust(false);
		tap(GLFW.GLFW_KEY_H);
		ticks(40);
		check("hover holds above the Moon", speed() < 1, speed());
		look(150, 10);
		ticks(20);
		until(400, () -> mc.worldRenderer.isTerrainRenderComplete());
		shot("hover");
		key(GLFW.GLFW_KEY_LEFT_SHIFT, true);
		until(900, () -> me().isOnGround());
		key(GLFW.GLFW_KEY_LEFT_SHIFT, false);
		ticks(3);
		shot("touchdown");
		ticks(30);
		check("landed unharmed with air", pilot(p -> p.isOnGround() && p.getHealth() == p.getMaxHealth() && p.getAir() == p.getMaxAir()), pilot(p -> p.getHealth() + ", " + p.getAir()));
		check("advancement granted", pilot(p -> p.getAdvancementTracker().getProgress(p.server.getAdvancementLoader().get(Orbitwright.id("moon"))).isDone()), "");
		look(32, -10);
		view(Perspective.THIRD_PERSON_BACK);
		ticks(5);
		shot("standing");
		view(Perspective.FIRST_PERSON);
		look(32, -30);
		ticks(5);
		shot("earth");
	}

	private void home() {
		create("moon_home", false, GameMode.SURVIVAL, true);
		cmd("orbitwright suit @s mk_85");
		at(40, 560, 30, 0, -80);
		launch();
		look(0, -88);
		thrust(true);
		for (int i = 0; i < 300 && !in(Voyage.DEEP); i++) ticks(1);
		check("climbing away from the Moon starts the way home", in(Voyage.DEEP), call(() -> Voyage.progress(me().getPos())));
		follow(1, .97, 300);
		shot("away");
		follow(1, .75, 600);
		shot("homeward");
		check("flies on after the change of worlds", speed() > 40, speed());
	}

	private void reentry() {
		create("moon_reentry", false, GameMode.SURVIVAL, true);
		check("leaves from a place of the pilot's own", depart("mk_85", 640, -320, false), "");
		Vec3d way = Voyage.heading(.3).multiply(-1);
		deep(.3, angles(way)[0], angles(way)[1]);
		follow(1, .2, 400);
		shot("earth_near");
		follow(1, -.2, 900);
		for (int i = 0; i < 60 && !in(World.OVERWORLD); i++) ticks(1);
		check("back in orbit", in(World.OVERWORLD), "");
		shot("orbit");
		check("above the place of departure", pilot(p -> Math.hypot(p.getX() - 640, p.getZ() + 320) < 250 && p.getY() > 900), pilot(p -> p.getPos()));
		check("still flying", pilot(SuitFlag.FLYING::on), "");
		look(0, 88);
		until(400, () -> me().getY() < 500);
		thrust(false);
		ticks(20);
		check("weight is normal again below", pilot(p -> Math.abs(p.getAttributeValue(EntityAttributes.GENERIC_GRAVITY) - .08) < 1e-6), pilot(p -> p.getAttributeValue(EntityAttributes.GENERIC_GRAVITY)));
		shot("sky");
	}

	private float hp() {
		return pilot(p -> p.getHealth());
	}

	/** Many jumps, each right after arriving, with what the game was busy with when the key went down. */
	private static volatile boolean AIRLESS;
	private static volatile double SPEED;

	private void jumps(String name) {
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.START_SERVER_TICK.register(server -> {
			if (AIRLESS) for (var p : server.getPlayerManager().getPlayerList()) {      // the vacuum hurts in every tick: one of them meets the jump
				p.setAir(-19);
				p.timeUntilRegen = 0;
			}
		});
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (var p : server.getPlayerManager().getPlayerList()) {
				if (p.hurtTime == p.maxHurtTime && p.hurtTime > 0) System.out.println("[jump] hurt by " + (p.getRecentDamageSource() == null ? "?" : p.getRecentDamageSource().getName()) + " air " + p.getAir() + " fall " + p.fallDistance + " vy " + p.getVelocity().y + " tick " + server.getTicks());
				p.setHealth(20);
			}
		});
		create(name, true, GameMode.SURVIVAL, true);
		cmd("effect give @s minecraft:water_breathing infinite 0 true");
		BlockPos site = moon(w -> LunarScanner.sites(w, LunarSite.LANDING, 0, 0).getFirst());
		int x = site.getX() + 3, z = site.getZ() + 14, y = site.getY() + 1, good = 0, moved = 0;
		for (int n = 0; n < 12; n++) {
			if (n % 3 == 0) {
				cmd("execute in minecraft:overworld run tp @s 0 120 0");
				ticks(30);
			}
			at(x, y + 1, z, 0, 20);
			until(400, () -> mc.currentScreen == null && me().isOnGround());
			double from = call(() -> me().getY()), top = from;
			String busy = call(() -> mc.currentScreen + " world " + me().getWorld().getRegistryKey().getValue().getPath() + " y " + me().getY() + " fps " + mc.getCurrentFps());
			AIRLESS = n % 2 == 1;
			ticks(3);
			System.out.println("[jump] press");
			key(GLFW.GLFW_KEY_SPACE, true);
			String then = "";
			for (int i = 0; i < 2; i++) {
				ticks(1);
				then += call(() -> " key " + mc.options.jumpKey.isPressed() + " input " + me().input.jumping + " ground " + me().isOnGround() + " vy " + (SPEED = me().getVelocity().y));
			}
			AIRLESS = false;
			key(GLFW.GLFW_KEY_SPACE, false);
			for (int i = 0; i < 20; i++) {
				ticks(1);
				top = Math.max(top, call(() -> me().getY()));
			}
			boolean up = top - from > 1;
			if (Math.abs(call(() -> SPEED) - .297) > .002) moved++;
			if (up) good++;
			System.out.println("[jump] " + n + (n % 2 == 1 ? " airless" : "") + (up ? " ok " : " MISSED ") + busy + " |" + then + " | rose " + (top - from));
			until(200, () -> me().isOnGround());
		}
		check("every jump on the Moon is taken", good == 12, good + " of 12");
		check("running out of air does not change the speed of a jump", moved == 0, moved + " of 12 changed");
	}

	/** Weight, air, falls, saving, commands. */
	private void rules() {
		create("moon_rules", true, GameMode.SURVIVAL, true);
		BlockPos site = moon(w -> LunarScanner.sites(w, LunarSite.LANDING, 0, 0).getFirst());
		int x = site.getX() + 3, z = site.getZ() + 14, y = site.getY() + 1;
		at(x, y + 1, z, 0, 20);
		until(400, () -> mc.currentScreen == null && me().isOnGround());          // keys do nothing while the loading screen is up
		double g = pilot(p -> p.getAttributeValue(EntityAttributes.GENERIC_GRAVITY));
		check("a sixth of the weight", Math.abs(g / .08 - .1655) < .005, g);
		double[] top = {me().getY()};
		double from = top[0];
		key(GLFW.GLFW_KEY_SPACE, true);
		ticks(2);
		key(GLFW.GLFW_KEY_SPACE, false);
		long up = Harness.ticks;
		do {
			ticks(1);
			top[0] = Math.max(top[0], call(() -> me().getY()));
		} while (Harness.ticks - up < 200 && !call(() -> me().isOnGround()));
		long air = Harness.ticks - up;
		check("jumps high and long", top[0] - from > 2.4 && top[0] - from < 6 && air > 30, String.format(Locale.ROOT, "%.2f blocks, %.1f s", top[0] - from, air / 20.0));
		check("no air without a suit", pilot(p -> p.getAir() < p.getMaxAir()), pilot(p -> p.getAir()));
		cmd("effect give @s minecraft:instant_health 1 5");
		at(x, y + 14, z, 0, 20);
		pilot(p -> {
			p.setAir(p.getMaxAir());
			return null;
		});
		float h = hp();
		until(400, () -> me().isOnGround());
		ticks(2);
		check("14 blocks of fall do no harm", hp() >= h - 1, h + " > " + hp());
		at(x, y, z, 0, 20);
		cmd("setblock ~2 ~ ~ orbitwright:life_support_unit");
		cmd("effect give @s minecraft:instant_health 1 5");
		ticks(80);
		check("a life support unit gives air to breathe", pilot(p -> p.getAir() == p.getMaxAir()), pilot(p -> p.getAir()));
		shot("life_support");
		at(x, y, z, 0, 40);
		cmd("setblock ~ ~ ~2 minecraft:red_bed[facing=south,part=foot]");
		cmd("setblock ~ ~ ~3 minecraft:red_bed[facing=south,part=head]");
		ticks(5);
		lookAt(x + .5, y + .4, z + 2.5);
		use();
		ticks(10);
		check("a bed with air around it becomes the place to come back to", pilot(p -> p.getSpawnPointPosition() != null && p.getSpawnPointDimension() == Voyage.MOON), pilot(p -> p.getSpawnPointPosition()));
		cmd("kill @s");
		until(60, () -> screen() instanceof net.minecraft.client.gui.screen.DeathScreen);
		run(() -> me().requestRespawn());
		until(200, () -> me() != null && me().isAlive() && !(screen() instanceof net.minecraft.client.gui.screen.DeathScreen));
		ticks(30);
		check("back on the Moon after dying there", in(Voyage.MOON) && call(() -> me().getPos().distanceTo(new net.minecraft.util.math.Vec3d(x, y, z)) < 8), call(() -> me().getPos()));
		check("still a sixth of the weight", pilot(p -> Math.abs(p.getAttributeValue(EntityAttributes.GENERIC_GRAVITY) / .08 - .1655) < .005), pilot(p -> p.getAttributeValue(EntityAttributes.GENERIC_GRAVITY) / .08));
		at(x, y, z, 0, 20);
		quitToTitle();
		load("moon_rules");
		ticks(30);
		check("still on the Moon after reloading", in(Voyage.MOON) && pilot(p -> Math.abs(p.getAttributeValue(EntityAttributes.GENERIC_GRAVITY) / .08 - .1655) < .005), me().getPos());
		check("the unit still works", pilot(p -> p.getAir() == p.getMaxAir()), pilot(p -> p.getAir()));
		shot("reloaded");
		for (LunarSite kind : LunarSite.values()) {
			BlockPos found = moon(w -> {
				var reg = w.getRegistryManager().get(RegistryKeys.STRUCTURE);
				var pair = w.getChunkManager().getChunkGenerator().locateStructure(w, net.minecraft.registry.entry.RegistryEntryList.of(reg.getEntry(RegistryKey.of(RegistryKeys.STRUCTURE, Orbitwright.id(kind.key))).get()), new BlockPos(0, 80, 0), 60, false);
				return pair == null ? null : pair.getFirst();
			});
			BlockPos known = moon(w -> LunarScanner.sites(w, kind, 0, 0).getFirst());
			check("/locate finds a " + kind.key, found != null, found + ", scanner " + known);
		}
		BlockPos s2 = moon(w -> LunarScanner.sites(w, LunarSite.FACILITY, 0, 0).getFirst());
		at(s2.getX(), s2.getY() + 12, s2.getZ(), 0, 90);
		until(400, () -> mc.worldRenderer.isTerrainRenderComplete());
		int[] loot = moon(w -> {
			int chests = 0, tables = 0, units = 0;
			for (BlockPos b : BlockPos.iterate(s2.add(-24, -14, -24), s2.add(24, 16, 24))) {
				var be = w.getBlockEntity(b);
				if (be instanceof LootableContainerBlockEntity c) {
					chests++;
					if (c.getLootTable() != null) tables++;
				}
				if (w.getBlockState(b).isOf(ModBlocks.LIFE_SUPPORT)) units++;
			}
			return new int[]{chests, tables, units};
		});
		check("the facility has supplies and air", loot[0] > 0 && loot[1] > 0 && loot[2] > 0, loot[0] + " containers, " + loot[1] + " with loot, " + loot[2] + " units");
		int[] ores = moon(w -> {
			int titan = 0, ice = 0, rare = 0;
			var c = w.getChunk(s2);
			for (int cx = -2; cx <= 2; cx++) for (int cz = -2; cz <= 2; cz++) {
				var ch = w.getChunk((s2.getX() >> 4) + cx, (s2.getZ() >> 4) + cz);
				for (int i = 0; i < 16; i++) for (int k = 0; k < 16; k++) for (int j = -60; j < 90; j++) {
					var st = ch.getBlockState(new BlockPos(i, j, k));
					if (st.isOf(ModBlocks.LUNAR_TITANIUM_ORE)) titan++;
					else if (st.isOf(ModBlocks.LUNAR_ICE)) ice++;
					else if (st.isOf(net.minecraft.block.Blocks.DIAMOND_ORE) || st.isOf(net.minecraft.block.Blocks.DEEPSLATE_DIAMOND_ORE)) rare++;
				}
			}
			return new int[]{titan, ice, rare};
		});
		check("ores in the ground", ores[0] > 0 && ores[1] > 0, ores[0] + " titanium, " + ores[1] + " ice, " + ores[2] + " diamond in 25 chunks");
		at(s2.getX() + 60, s2.getY() + 12, s2.getZ() + 60, 0, 20);
		ticks(20);
		cmd("effect give @s minecraft:instant_health 1 5");
		int thin = pilot(p -> p.getAir());
		cmd("orbitwright suit @s mk_3");
		ticks(60);
		check("a sealed suit has air", pilot(p -> p.getAir()) > thin + 100, thin + " > " + pilot(p -> p.getAir()));
		shot("suit_far_out");
		pilot(p -> {
			p.setSpawnPoint(null, null, 0, false, false);                    // as if the bed on the Moon had been broken
			return null;
		});
		cmd("kill @s");
		ticks(30);
		run(() -> me().requestRespawn());
		ticks(40);
		check("a respawn without a bed leads home with normal weight", in(World.OVERWORLD) && pilot(p -> p.isAlive() && Math.abs(p.getAttributeValue(EntityAttributes.GENERIC_GRAVITY) - .08) < 1e-6), "");
	}

	/** Suits in low gravity: coasting, walking dust, the weight of the Mammoth. */
	private void moves() {
		create("moon_moves", true, GameMode.SURVIVAL, true);
		cmd("orbitwright suit @s mk_3");
		at(-60, 150, 60, 0, 0);
		ticks(20);
		tap(GLFW.GLFW_KEY_SPACE);
		tap(GLFW.GLFW_KEY_SPACE);
		ticks(4);
		look(200, -20);
		key(GLFW.GLFW_KEY_W, true);
		ticks(40);
		double v0 = speed();
		key(GLFW.GLFW_KEY_W, false);
		ticks(40);
		Vec3d v1 = call(() -> me().getVelocity());
		check("coasts on without thrust and sinks slowly", speed() > v0 * .45 && v1.y < 0, String.format(Locale.ROOT, "%.1f > %.1f m/s, sinking %.2f", v0, speed(), -v1.y * 20));
		tap(GLFW.GLFW_KEY_H);
		ticks(30);
		check("hover stops", speed() < 1, speed());
		view(Perspective.THIRD_PERSON_BACK);
		look(200, 15);
		key(GLFW.GLFW_KEY_LEFT_SHIFT, true);
		until(1200, () -> me().isOnGround() || me().getWorld().raycast(new net.minecraft.world.RaycastContext(me().getPos(), me().getPos().add(0, -3, 0), net.minecraft.world.RaycastContext.ShapeType.COLLIDER, net.minecraft.world.RaycastContext.FluidHandling.NONE, me())).getType() != net.minecraft.util.hit.HitResult.Type.MISS);
		ticks(4);
		shot("wash");
		until(200, () -> me().isOnGround());
		key(GLFW.GLFW_KEY_LEFT_SHIFT, false);
		ticks(4);
		shot("landing");
		ticks(30);
		key(GLFW.GLFW_KEY_W, true);
		ticks(20);
		key(GLFW.GLFW_KEY_SPACE, true);
		ticks(6);
		shot("run");
		ticks(14);
		key(GLFW.GLFW_KEY_SPACE, false);
		shot("leap");
		key(GLFW.GLFW_KEY_W, false);
		until(200, () -> me().isOnGround());
		ticks(2);
		shot("after_leap");
		double light = pilot(p -> p.getAttributeValue(EntityAttributes.GENERIC_GRAVITY));
		cmd("orbitwright suit @s mk_44");
		ticks(40);
		double heavy = pilot(p -> p.getAttributeValue(EntityAttributes.GENERIC_GRAVITY));
		check("the Mammoth is heavier here too", heavy > light * 1.2 && heavy < .05, light + " and " + heavy);
		shot("mk_44");
		look(20, 5);
		view(Perspective.THIRD_PERSON_FRONT);
		ticks(10);
		shot("mammoth_front");
		view(Perspective.FIRST_PERSON);
		look(32, -25);
		ticks(5);
		shot("hud");
	}
}
