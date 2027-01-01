package dev.orbitwright.harness;

import dev.orbitwright.Orbitwright;
import dev.orbitwright.client.space.SpaceProbe;
import dev.orbitwright.entity.StarshipEntity;
import dev.orbitwright.multiverse.Earth;
import dev.orbitwright.multiverse.Escape;
import dev.orbitwright.multiverse.Homes;
import dev.orbitwright.multiverse.Incursion;
import dev.orbitwright.multiverse.Multiverse;
import dev.orbitwright.multiverse.Outcome;
import dev.orbitwright.space.Voyage;
import dev.orbitwright.suit.SuitFlag;
import net.minecraft.block.Blocks;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;

/** Leaving an Earth that breaks apart, and the one that comes after it. */
final class EscapeTest extends Script {
	private final String part;

	EscapeTest(String part) {
		this.part = part;
	}

	@Override
	void play() {
		switch (part) {
			case "view" -> view();
			case "new" -> fresh();
			case "life" -> life();
			case "ship" -> ship();
			case "ground" -> ground();
			case "twice" -> twice();
			default -> moon();
		}
	}

	private RegistryKey<World> where() {
		return pilot(p -> p.getWorld().getRegistryKey());
	}

	private int number() {
		return pilot(p -> Homes.number(p.getWorld().getRegistryKey()));
	}

	/** The last phase is over and nobody has prevented it. */
	private void collide() {
		cmd("incursion start final");
		ticks(20);
		server(s -> {
			Multiverse m = Multiverse.get(s);
			m.end(m.incursion(Earth.HOME), Outcome.COLLAPSE);
			return null;
		});
	}

	private int since() {
		return server(s -> Multiverse.get(s).incursion(Earth.HOME) instanceof Incursion i && i.outcome() == Outcome.COLLAPSE ? i.outcomeTicks() : -1);
	}

	/** Jumps to a tick of the collapse, so that a test need not wait for it. */
	private void skip(int to) {
		server(s -> {
			try {
				Multiverse m = Multiverse.get(s);
				var f = Incursion.class.getDeclaredField("outcomeTicks");
				f.setAccessible(true);
				f.setInt(m.incursion(Earth.HOME), to);
				var sync = Multiverse.class.getDeclaredField("sync");
				sync.setAccessible(true);
				sync.setInt(m, 0);
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
			return null;
		});
	}

	/** From the last second before they touch to the arrival. */
	private boolean escape() {
		int from = server(s -> Homes.get(s).now());
		skip(Outcome.TOUCH - 10);
		ticks(40);
		skip(Outcome.WHITE - 5);
		return until(900, () -> server(s -> Homes.get(s).now()) != from);
	}

	private void face(Vector3f d, double up) {
		look(Math.toDegrees(Math.atan2(-d.x, d.z)), -Math.toDegrees(Math.asin(d.y / d.length())) + up);
	}

	/** Looks between our Earth and the one that comes. */
	private void both() {
		Vector3f d = call(() -> SpaceProbe.earth().normalize().negate().add(new Vector3f(dev.orbitwright.client.space.OtherEarths.now.dir).mul(.8f)).normalize());
		face(d, 0);
	}

	private void view() {
		create("esc_view", false, GameMode.SPECTATOR);
		cmd("time set 4000");
		hud(false);
		cmd("tp @s 200 1700 100 200 60");
		until(900, () -> SpaceProbe.charted() && SpaceProbe.ready());
		ticks(40);
		cmd("incursion start instability");
		IncursionLook.at(this, .8f);
		both();
		ticks(10);
		shot("00_portal");
		int k = 1;
		for (Object[] x : new Object[][]{{"emergence", .5f}, {"critical", .5f}, {"final", .5f}}) {
			cmd("incursion advance");
			ticks(10);
			IncursionLook.at(this, (float) x[1]);
			both();
			ticks(20);
			shot("0" + k++ + "_" + x[0]);
		}
		server(s -> {
			Multiverse m = Multiverse.get(s);
			m.end(m.incursion(Earth.HOME), Outcome.COLLAPSE);
			return null;
		});
		for (int t : new int[]{200, 480, 600, 690, 706, 730, 780, 860, 1000, 1200, 1320}) {
			int now = since();
			if (t > now + 120) skip(t - 30);
			until(200, () -> since() >= t);
			both();
			ticks(3);
			shot("t" + String.format("%04d", t));
			if (t == 690 || t == 730 || t == 1000) {
				look(200, 0);
				ticks(3);
				shot("t" + String.format("%04d", t) + "_level");
			}
		}
		until(400, () -> server(s -> Homes.get(s).now()) == 2);
		for (int i = 0; i < 5; i++) {
			ticks(i == 0 ? 20 : 45);
			shot("u" + i);
		}
		check("the next Earth is there", number() == 2, where());
	}

	private void fresh() {
		create("esc_new", false, GameMode.SURVIVAL);
		cmd("time set 4000");
		cmd("orbitwright suit @s mk_85");
		cmd("give @s minecraft:diamond 7");
		cmd("tp @s ~ 1100 ~ 0 60");
		ticks(10);
		tap(GLFW.GLFW_KEY_SPACE);
		tap(GLFW.GLFW_KEY_SPACE);
		ticks(10);
		until(900, () -> SpaceProbe.charted() && SpaceProbe.ready());
		long first = server(s -> s.getOverworld().getSeed());
		collide();
		ticks(30);
		shot("warning");
		boolean out = escape();
		check("another Earth is home now", out && server(s -> Homes.get(s).now()) == 2, where());
		until(200, () -> number() == 2 && mc.world.getRegistryKey() == Homes.key(2));
		check("the player is above it", number() == 2 && pilot(p -> p.getY()) > 950, where() + " " + pilot(p -> p.getY()));
		long second = server(s -> Homes.world(s).getSeed());
		check("it has a seed of its own", first != second && second != 0, first + " / " + second);
		check("the client knows where home is", call(() -> Homes.key()) == Homes.key(2), "");
		check("still in flight and unharmed", pilot(p -> p.isAlive() && p.getHealth() == p.getMaxHealth() && SuitFlag.FLYING.on(p)), pilot(p -> p.getHealth() + " " + SuitFlag.FLYING.on(p)));
		check("carries everything", pilot(p -> p.getInventory().count(Items.DIAMOND)) == 7 && worn() >= 4, pilot(p -> p.getInventory().count(Items.DIAMOND)) + ", " + worn());
		check("advancement granted", pilot(p -> p.getAdvancementTracker().getProgress(p.server.getAdvancementLoader().get(Orbitwright.id("new_earth"))).isDone()), "");
		check("no incursion and no aftermath there", server(s -> Multiverse.get(s).incursion(Earth.HOME)) == null, "");
		until(600, () -> SpaceProbe.charted() && SpaceProbe.ready());
		ticks(60);
		shot("above");
		// the same land would mean the same seed
		int differ = server(s -> {
			int n = 0;
			for (int i = 0; i < 16; i++) {
				BlockPos p = new BlockPos(i * 160 - 1280, 0, i * 96 - 700);
				int a = s.getOverworld().getChunkManager().getChunkGenerator().getHeight(p.getX(), p.getZ(), Heightmap.Type.WORLD_SURFACE_WG, s.getOverworld(), s.getOverworld().getChunkManager().getNoiseConfig());
				ServerWorld w = Homes.world(s);
				if (a != w.getChunkManager().getChunkGenerator().getHeight(p.getX(), p.getZ(), Heightmap.Type.WORLD_SURFACE_WG, w, w.getChunkManager().getNoiseConfig())) n++;
			}
			return n;
		});
		check("its land is another one", differ > 4, differ + " of 16 places");
		BlockPos on = server(s -> Homes.spawn(Homes.world(s)));
		cmd(String.format(Locale.ROOT, "tp @s %d %d %d 30 10", on.getX(), on.getY() + 1, on.getZ()));
		ticks(160);
		shot("ground");
		check("there is ground to stand on", pilot(p -> p.getY()) > 40, pilot(p -> p.getPos()));
		cmd("setblock ~2 ~ ~ minecraft:gold_block");
		BlockPos gold = pilot(p -> p.getBlockPos().add(2, 0, 0));
		ticks(20);
		quitToTitle();
		load("esc_new");
		joined();
		ticks(60);
		check("after loading the save the player is still there", number() == 2 && mc.world.getRegistryKey() == Homes.key(2), where());
		check("with the same seed", server(s -> Homes.world(s).getSeed()) == second, server(s -> Homes.world(s).getSeed()));
		check("and what was built", server(s -> Homes.world(s).getBlockState(gold).isOf(Blocks.GOLD_BLOCK)), gold);
		check("the client knows it again", call(() -> Homes.key()) == Homes.key(2), "");
		ticks(40);
		shot("loaded");
	}

	/** Everything the game itself only knows of the Overworld. */
	private void life() {
		create("esc_life", false, GameMode.CREATIVE, true);
		cmd("gamerule doWeatherCycle false");
		server(s -> {
			Homes.settle(s, Homes.number(Homes.create(s).getRegistryKey()));
			return null;
		});
		cmd("orbitwright earth 2");
		until(200, () -> mc.world.getRegistryKey() == Homes.key(2));
		ticks(60);
		check("the command leads there", number() == 2, where());
		BlockPos home = server(s -> Homes.world(s).getSpawnPos());
		cmd("weather rain");
		ticks(40);
		check("it rains here and only here", server(s -> s.getWorld(Homes.key(2)).getLevelProperties().isRaining() && !s.getOverworld().getLevelProperties().isRaining()), "");
		until(200, () -> mc.world.getRainGradient(1) > .5f);
		check("and the client sees it", call(() -> mc.world.getRainGradient(1)) > .5f, call(() -> mc.world.getRainGradient(1)));
		cmd("weather clear");
		cmd("gamerule doDaylightCycle true");
		cmd("time set 6000");
		ticks(20);
		long a = server(s -> s.getOverworld().getTimeOfDay()), b = server(s -> s.getWorld(Homes.key(2)).getTimeOfDay());
		check("one clock for both", Math.abs(a - b) <= 1, a + " / " + b);
		ticks(40);
		long c = server(s -> s.getWorld(Homes.key(2)).getTimeOfDay());
		check("and it runs at its usual speed", c - b >= 38 && c - b <= 60, c - b);
		// a night slept through
		cmd("time set 14000");
		cmd("gamemode survival");
		cmd("effect give @s minecraft:resistance 1000 4");
		BlockPos bed = pilot(p -> p.getBlockPos());
		cmd("fill ~-3 ~-1 ~-3 ~3 ~4 ~3 minecraft:stone hollow");
		cmd("setblock ~1 ~ ~1 minecraft:red_bed[part=head,facing=south]");
		cmd("setblock ~1 ~ ~ minecraft:red_bed[part=foot,facing=south]");
		ticks(10);
		String tried = pilot(p -> String.valueOf(p.trySleep(p.getBlockPos().add(1, 0, 1))));
		until(300, () -> server(s -> s.getOverworld().getTimeOfDay() % 24000) < 2000);
		long t = server(s -> s.getWorld(Homes.key(2)).getTimeOfDay() % 24000);
		check("a night can be slept through", t < 2000, t + " " + tried);
		ticks(20);
		check("the bed counts", pilot(p -> p.getSpawnPointDimension()) == Homes.key(2), pilot(p -> p.getSpawnPointPosition() + " " + p.getSpawnPointDimension().getValue()));
		// a portal there and back
		cmd("gamemode creative");
		cmd("fill ~-3 ~-1 ~-3 ~3 ~5 ~3 minecraft:air");
		cmd("fill ~-3 ~-1 ~-3 ~3 ~-1 ~3 minecraft:stone");
		cmd("fill ~2 ~-1 ~-1 ~2 ~3 ~2 minecraft:obsidian");
		cmd("fill ~2 ~ ~ ~2 ~2 ~1 minecraft:air");
		BlockPos in = pilot(p -> p.getBlockPos().add(2, 0, 0));
		cmd("setblock ~2 ~ ~ minecraft:fire");
		ticks(10);
		check("a portal lights", server(s -> s.getWorld(Homes.key(2)).getBlockState(in).isOf(Blocks.NETHER_PORTAL)), server(s -> s.getWorld(Homes.key(2)).getBlockState(in)));
		cmd("gamerule playersNetherPortalCreativeDelay 0");
		cmd(String.format(Locale.ROOT, "tp @s %.1f %d %.1f", in.getX() + .5, in.getY(), in.getZ() + 1.0));
		until(600, () -> where() == World.NETHER);
		check("it leads to the Nether", where() == World.NETHER, where());
		ticks(20);
		cmd("tp @s ~8 ~6 ~8");
		ticks(330);
		BlockPos back = server(s -> {
			var p = s.getPlayerManager().getPlayerList().getFirst();
			return p.getServerWorld().getPortalForcer().getPortalPos(p.getBlockPos(), true, p.getServerWorld().getWorldBorder()).orElse(null);
		});
		if (back != null) cmd(String.format(Locale.ROOT, "tp @s %.1f %d %.1f", back.getX() + .5, back.getY(), back.getZ() + .5));
		until(600, () -> where() != World.NETHER);
		check("and back to the Earth it came from", number() == 2, where() + " " + back);
		// dying without a bed
		cmd("gamemode survival");
		pilot(p -> {
			p.setSpawnPoint(World.OVERWORLD, null, 0, false, false);
			p.clearStatusEffects();
			return null;
		});
		cmd("gamerule doImmediateRespawn true");
		ticks(10);
		cmd("kill @s");
		until(300, () -> pilot(p -> p.isAlive()) && mc.player != null && me().isAlive());
		ticks(40);
		check("without a bed one wakes up on the new Earth", number() == 2 && pilot(p -> p.squaredDistanceTo(home.toCenterPos())) < 120 * 120, where() + " " + pilot(p -> p.getPos()) + " home " + home);
		// what is where
		String there = server(s -> {
			var w = s.getWorld(Homes.key(2));
			var tag = net.minecraft.registry.tag.StructureTags.VILLAGE;
			BlockPos x = w.locateStructure(tag, new BlockPos(0, 64, 0), 60, false), y = s.getOverworld().locateStructure(tag, new BlockPos(0, 64, 0), 60, false);
			return x + " / " + y + " / " + (x != null && !x.equals(y));
		});
		check("villages are found, and not where they are on the first Earth", there.endsWith("true"), there);
		cmd("gamemode creative");
		cmd("orbitwright earth 1");
		until(200, () -> mc.world.getRegistryKey() == World.OVERWORLD);
		ticks(20);
		check("one can go back to the first Earth", number() == 1 && server(s -> Homes.get(s).now()) == 1 && call(() -> Homes.key()) == World.OVERWORLD, where());
		check("an Earth that is not there is refused", !pilot(p -> Escape.go(p, 9)), "");
	}

	private void ship() {
		create("esc_ship", false, GameMode.SURVIVAL);
		cmd("time set 4000");
		cmd("tp @s ~ 1300 ~ 0 40");
		pilot(p -> {
			StarshipEntity s = new StarshipEntity(p.getServerWorld(), p.getPos(), 0, p);
			p.getServerWorld().spawnEntity(s);
			p.startRiding(s, true);
			return null;
		});
		until(100, () -> call(() -> StarshipEntity.of(mc.player) != null));
		collide();
		ticks(20);
		shot("before");
		boolean out = escape();
		until(300, () -> number() == 2 && mc.world.getRegistryKey() == Homes.key(2) && call(() -> StarshipEntity.of(mc.player) != null));
		check("the ship escapes with its pilot", out && number() == 2 && pilot(p -> StarshipEntity.of(p) != null && StarshipEntity.of(p).getWorld() == p.getWorld()), where());
		check("nothing of it is left behind", server(s -> {
			for (var e : s.getOverworld().iterateEntities()) if (e instanceof StarshipEntity) return false;
			return true;
		}), "");
		ticks(120);
		check("they fly on", pilot(p -> StarshipEntity.of(p) != null && p.isAlive() && p.getY() > 600), pilot(p -> p.getY()));
		shot("after");
	}

	/** Who stays on the ground lives through it as before. */
	private void ground() {
		create("esc_ground", false, GameMode.SURVIVAL);
		cmd("effect give @s minecraft:resistance 1000 4");
		collide();
		ticks(20);
		shot("warning");
		skip(Outcome.WHITE - 5);
		until(900, () -> since() < 0);
		ticks(40);
		check("stays on this Earth", number() == 1 && server(s -> Homes.get(s).count()) == 1, where());
		check("alive", pilot(p -> p.isAlive() && p.getHealth() == p.getMaxHealth()), pilot(p -> p.getHealth()));
	}

	/** The second Earth is an Earth like the first: it can be hit too, and it can be left too. */
	private void twice() {
		create("esc_twice", false, GameMode.CREATIVE);
		cmd("tp @s ~ 1200 ~ 0 60");
		cmd("gamemode spectator");
		until(900, () -> SpaceProbe.charted() && SpaceProbe.ready());
		for (int n = 2; n <= 3; n++) {
			int want = n;
			collide();
			check("an incursion on Earth " + (n - 1), since() >= 0, since());
			check("escape to Earth " + n, escape(), "");
			until(300, () -> number() == want && mc.world.getRegistryKey() == Homes.key(want));
			check("the player has arrived", number() == n, where());
			ticks(130);
		}
		check("three different seeds", server(s -> Homes.get(s).numbers().stream().map(i -> s.getWorld(Homes.key(i)).getSeed()).distinct().count()) == 3, "");
		until(600, () -> SpaceProbe.charted() && SpaceProbe.ready());
		ticks(40);
		shot("third");
		for (int i = 0; i < 40; i++) ticks(5);
		float ms = server(s -> s.getAverageTickTime());
		check("the server keeps up with three Earths", ms < 45, ms);
	}

	private void moon() {
		create("esc_moon", false, GameMode.CREATIVE);
		cmd("gamemode spectator");
		cmd("execute in orbitwright:moon run tp @s 0 200 0 0 -30");
		ticks(60);
		collide();
		ticks(20);
		Vec3d was = pilot(p -> p.getPos());
		skip(Outcome.TOUCH - 30);
		ticks(20);
		shot("before");
		ticks(60);
		shot("breaking");
		skip(Outcome.WHITE - 5);
		until(900, () -> server(s -> Homes.get(s).now()) == 2);
		ticks(60);
		check("whoever is on the Moon stays there", where() == Voyage.MOON && pilot(p -> p.getPos()).distanceTo(was) < 30, where());
		check("and home is another Earth", server(s -> Homes.get(s).now()) == 2, "");
		shot("after");
		check("advancement granted", pilot(p -> p.getAdvancementTracker().getProgress(p.server.getAdvancementLoader().get(Orbitwright.id("new_earth"))).isDone()), "");
	}
}
