package dev.orbitwright.harness;

import dev.orbitwright.block.entity.GantryBlockEntity;
import dev.orbitwright.cinema.Deployment;
import dev.orbitwright.block.GantryBlock;
import dev.orbitwright.client.quest.QuestScreen;
import dev.orbitwright.registry.ModBlocks;
import dev.orbitwright.registry.ModItems;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.option.Perspective;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import org.lwjgl.glfw.GLFW;

import java.util.Random;

/** From bare hands to the first good suit. */
final class FilmActOne extends FilmTest {
	private final String part;

	FilmActOne(String part) {
		this.part = part;
	}

	@Override
	void play() {
		switch (part) {
			case "dawn" -> dawn();
			case "book" -> book();
			case "cave" -> cave();
			case "hall" -> hall();
			default -> dress();
		}
	}

	// ------------------------------------------------------------------ a new day

	private void dawn() {
		stage("film_dawn", false, GameMode.CREATIVE, true, 20);
		cmd("gamemode spectator");
		cmd("time set 22800");
		cmd("tp @s 1320 175 1470 -75 5");
		settle(1200);
		Film.Cam a = keys(new double[]{0, 1262, 158, 1452, 1400, 146, 1484, 62}, new double[]{3, 1290, 153, 1462, 1430, 146, 1494, 60}, new double[]{6.5, 1326, 147, 1476, 1470, 148, 1498, 58});
		roll("dawn", (t, d, v) -> {
			a.at(t, d, v);
			mc.world.setTimeOfDay((long) (22700 + 800 * ease(t / 7)));
		});
		cut(6.5);
		// the pilot looks over the valley
		cmd("time set 500");
		int[] hill = world(w -> {
			int best = -1, bx = 0, bz = 0;
			for (int x = 1318; x < 1366; x += 2) for (int z = 1410; z < 1450; z += 2) {
				int y = w.getTopY(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);
				if (y > best && w.getBlockState(new BlockPos(x, y - 1, z)).isOf(Blocks.GRASS_BLOCK)) {
					best = y;
					bx = x;
					bz = z;
				}
			}
			return new int[]{bx, best, bz};
		});
		System.out.println("HILL " + hill[0] + " " + hill[1] + " " + hill[2]);
		double x = hill[0] + .5, y = hill[1], z = hill[2] + .5;
		cmd("gamemode survival");
		cmd("tp @s " + x + " " + y + " " + (z + 4) + " 180 0");
		view(Perspective.THIRD_PERSON_BACK);
		settle(600);
		cmd(String.format("fill %d %d %d %d %d %d air replace short_grass", hill[0] - 6, hill[1] - 2, hill[2] - 4, hill[0] + 6, hill[1] + 3, hill[2] + 12));
		cmd(String.format("fill %d %d %d %d %d %d air replace tall_grass", hill[0] - 6, hill[1] - 2, hill[2] - 4, hill[0] + 6, hill[1] + 3, hill[2] + 12));
		ticks(10);
		head(t -> new float[]{180, 4});
		roll("valley", (t, d, v) -> {
			Vec3d p = me(d);
			v.pos = p.add(lerp(ease(t / 4.5), 1.5, -1.1), lerp(ease(t / 4.5), .7, 2.6), lerp(ease(t / 4.5), 2.6, 4.2));
			v.look = p.add(-1, lerp(ease(t / 4.5), 1.9, .4), -14);
			v.fov = 62;
		});
		key(W, true);
		at(1.6);
		key(W, false);
		cut(4.5);
	}

	// ------------------------------------------------------------------ the book

	private void book() {
		stage("film_book", false, GameMode.CREATIVE, true, 12);
		cmd("time set 1000");
		cmd("tp @s 1344 158 1452 180 6");
		cmd("gamemode spectator");
		settle(600);
		for (String q : new String[]{"welcome", "iron", "copper", "redstone", "gold", "titanium", "plate", "servo", "circuit", "palladium", "flux", "cell", "hammer", "scrap", "forge", "part", "mk_1", "wear_1", "generator", "power_on", "cable", "fabricator", "gantry", "computer", "take_off", "bay", "orbit"}) cmd("orbitwright quests @s complete " + q);
		ticks(100);
		run(() -> {
			dev.orbitwright.client.quest.QuestHud.class.getName();
			mc.setScreen(new QuestScreen());
			((QuestScreen) mc.currentScreen).show("flux");
		});
		ticks(10);
		run(() -> ((QuestScreen) mc.currentScreen).show("iron"));
		roll("book", null);
		String[] pages = {"flux", "mk_1", "gantry", "mk_50", "ship"};
		for (int i = 0; i < pages.length; i++) {
			at(1 + i);
			String q = pages[i];
			run(() -> ((QuestScreen) mc.currentScreen).show(q));
		}
		at(6);
		run(() -> ((QuestScreen) mc.currentScreen).lookUp(ModItems.piece(SuitType.MK_3, SuitSlot.CHEST)));
		cut(7.5);
	}

	// ------------------------------------------------------------------ the cave

	private static double noise(double x, double y, double z) {
		return Math.sin(x * .9 + z * .4) * Math.cos(z * .8 - y * .5) + .5 * Math.sin(x * 2.1 - y * 1.3) * Math.cos(z * 1.9 + 1);
	}

	private void carve() {
		world(w -> {
			Random r = new Random(5);
			BlockState[] rock = {Blocks.STONE.getDefaultState(), Blocks.STONE.getDefaultState(), Blocks.ANDESITE.getDefaultState(), Blocks.COBBLESTONE.getDefaultState(), Blocks.TUFF.getDefaultState(), Blocks.DEEPSLATE.getDefaultState()};
			for (int x = -15; x <= 15; x++) for (int y = -61; y <= -49; y++) for (int z = -15; z <= 14; z++) {
				double d = Math.pow(x / 9.5, 2) + Math.pow((y + 60) / 7.2, 2) + Math.pow(z / 11.5, 2) + .17 * noise(x, y, z);
				BlockState s = rock[Math.floorMod((int) Math.floor(noise(x * .6, y * .7, z * .6) * 2.4 + r.nextFloat() * 1.6), rock.length)];
				w.setBlockState(new BlockPos(x, y, z), y >= -60 && d < 1 ? Blocks.AIR.getDefaultState() : y == -61 && r.nextInt(6) == 0 ? Blocks.GRAVEL.getDefaultState() : s, 2);
			}
			// lanterns on chains, and what a workshop in a cave has
			for (int[] l : new int[][]{{-3, 1}, {4, -2}, {-4, -6}, {3, 6}}) {
				int top = -50;
				while (w.getBlockState(new BlockPos(l[0], top, l[1])).isAir() == false && top > -58) top--;
				for (int y = top; y > -57; y--) w.setBlockState(new BlockPos(l[0], y, l[1]), Blocks.CHAIN.getDefaultState(), 2);
				w.setBlockState(new BlockPos(l[0], -57, l[1]), Blocks.LANTERN.getDefaultState().with(Properties.HANGING, true), 2);
			}
			Object[][] things = {{3, -60, 5, Blocks.BARREL}, {4, -60, 5, Blocks.BARREL}, {3, -59, 5, Blocks.BARREL}, {-3, -60, 5, Blocks.CRAFTING_TABLE}, {-4, -60, 4, Blocks.IRON_BLOCK}, {-5, -60, 4, Blocks.CHEST}, {5, -60, 1, Blocks.IRON_BARS}, {5, -59, 1, Blocks.IRON_BARS}, {5, -60, 0, Blocks.IRON_BARS},
					{-5, -60, 0, Blocks.RAW_IRON_BLOCK}, {-6, -60, -1, Blocks.RAW_IRON_BLOCK}, {-5, -60, -1, Blocks.COPPER_BLOCK}, {6, -60, -4, Blocks.RAW_IRON_BLOCK}, {-5, -60, -5, Blocks.CHIPPED_ANVIL}};
			for (Object[] t : things) w.setBlockState(new BlockPos((int) t[0], (int) t[1], (int) t[2]), Block.postProcessState(((Block) t[3]).getDefaultState(), w, new BlockPos((int) t[0], (int) t[1], (int) t[2])), 3);
			for (int[] f : new int[][]{{2, 6}, {-2, 6}}) w.setBlockState(new BlockPos(f[0], -60, f[1]), Blocks.BLAST_FURNACE.getDefaultState().with(Properties.HORIZONTAL_FACING, Direction.NORTH).with(Properties.LIT, true), 2);
			return null;
		});
	}

	private void aim() {
		Vec3d v = world(w -> {
			var f = (dev.orbitwright.block.entity.ForgeBlockEntity) w.getBlockEntity(FORGE);
			float[] s = f.spot();
			return f.at(s[0], f.top(), s[1]);
		});
		lookAt(v.x, v.y, v.z);
	}

	private void swing() {
		mouse(0, true);
		ticks(1);
		mouse(0, false);
	}

	private void bellows() {
		boolean hot = heat() >= dev.orbitwright.block.entity.ForgeBlockEntity.COLD;
		if (hot) key(SHIFT, true);
		if (hot) ticks(2);
		mouse(1, true);
		ticks(1);
		mouse(1, false);
		if (hot) key(SHIFT, false);
		ticks(10);
	}

	private float heat() {
		return world(w -> ((dev.orbitwright.block.entity.ForgeBlockEntity) w.getBlockEntity(FORGE)).heat());
	}

	private static final BlockPos FORGE = new BlockPos(0, -60, 3);

	/** Blows on the beat: two a second. */
	private void hammer(String name, double from, int blows, double length, Film.Cam c) {
		for (int i = 0; i < 12 && heat() < .9; i++) bellows();
		aim();
		ticks(8);
		roll(name, c);
		for (int i = 0; i < blows; i++) {
			at(from + i * .5);
			swing();
			ticks(3);
			aim();
		}
		cut(length);
	}

	private void cave() {
		stage("film_cave", true, GameMode.CREATIVE, false, 6);
		cmd("time set 18000");
		carve();
		cmd("gamemode survival");
		cmd("setblock 0 -60 3 minecraft:chipped_anvil");
		cmd("tp @s 0.5 -60 1.9 0 40");
		pilot(p -> {
			p.getInventory().setStack(0, new ItemStack(ModItems.FORGING_HAMMER));
			return null;
		});
		ticks(10);
		lookAt(.5, -59.4, 3.4);
		use();
		ticks(12);
		pilot(p -> {
			for (var c : dev.orbitwright.block.entity.ForgeBlockEntity.needs(p.getWorld(), SuitSlot.HELMET)) p.getInventory().offerOrDrop(c.display().copyWithCount(c.count()));
			return null;
		});
		ticks(5);
		use();
		ticks(10);
		view(Perspective.THIRD_PERSON_BACK);
		bellows();
		hammer("forge_wide", .25, 5, 3, keys(new double[]{0, 3.6, -58.7, 6.0, .3, -59.0, 2.4, 50}, new double[]{3, 2.3, -58.9, 5.6, .4, -58.95, 2.4, 47}));
		hammer("forge_close", .25, 3, 2, keys(new double[]{0, -.9, -58.75, 4.75, .55, -59.05, 3.35, 42}, new double[]{2, -.5, -58.65, 4.7, .5, -59.0, 3.35, 40}));
		hammer("forge_last", .25, 4, 4, keys(new double[]{0, 2.2, -58.3, 1.7, .5, -59.05, 3.4, 46}, new double[]{4, 1.7, -58.4, 1.5, .5, -59.05, 3.5, 40}));

		// out of the dark
		cmd("setblock 0 -60 3 air");
		cmd("clear @s");
		cmd("orbitwright suit @s mk_1");
		cmd("tp @s 0.5 -60 -6.5 0 0");
		ticks(40);
		head(t -> new float[]{(float) (t > 2.2 ? lerp(ease((t - 2.2) / .8), 0, 58) : 0), 2});
		roll("mk1", (t, d, v) -> {
			Vec3d p = me(d);
			v.pos = v(lerp(ease(t / 4), .9, -.6), lerp(ease(t / 3), -59.65, -59.1), Math.max(p.z + 3.4, .8));
			v.look = p.add(0, lerp(ease(t / 3), 1.25, 1.2), 0);
			v.fov = 52;
		});
		key(W, true);
		at(2.2);
		key(W, false);
		at(2.75);
		key(89, true);
		at(4.6);
		key(89, false);
		cut(5);
	}

	// ------------------------------------------------------------------ the workshop

	private static final BlockPos GANTRY = new BlockPos(0, -60, 0);

	/** A hall of dark concrete with light bands, machines on both sides and the gantry at its end. */
	static void hall(Script s) {
		s.world(w -> {
			BlockState wall = Blocks.GRAY_CONCRETE.getDefaultState(), dark = Blocks.BLACK_CONCRETE.getDefaultState(), floor = Blocks.POLISHED_DEEPSLATE.getDefaultState(), tile = Blocks.DEEPSLATE_TILES.getDefaultState(), lamp = Blocks.SEA_LANTERN.getDefaultState(), beam = Blocks.POLISHED_BLACKSTONE.getDefaultState();
			for (int x = -13; x <= 13; x++) for (int y = -61; y <= -49; y++) for (int z = -10; z <= 24; z++) {
				boolean side = Math.abs(x) == 13, end = z == -10 || z == 24, low = y == -61, high = y == -49;
				BlockState b = Blocks.AIR.getDefaultState();
				if (low) b = Math.abs(x) == 5 ? dark : (x + z & 3) == 0 ? tile : floor;
				else if (high) b = (Math.abs(x) == 3 || Math.abs(x) == 9) && z % 6 != 0 ? lamp : dark;
				else if (side) b = Math.floorMod(z, 6) == 0 ? beam : y == -56 ? lamp : y < -57 ? dark : wall;
				else if (end) b = Math.floorMod(x, 6) == 3 ? beam : y == -56 && Math.abs(x) > 3 ? lamp : y < -57 ? dark : wall;
				w.setBlockState(new BlockPos(x, y, z), b, 2);
			}
			for (int x = -10; x <= 10; x += 5) for (int z = 4; z <= 20; z += 4) w.setBlockState(new BlockPos(x, -57, z), Blocks.LIGHT.getDefaultState().with(Properties.LEVEL_15, 12), 2);
			for (int z = -6; z <= 20; z += 6) for (int x : new int[]{-12, 12}) for (int y = -60; y < -49; y++) w.setBlockState(new BlockPos(x, y, z), beam, 2);
			return null;
		});
	}

	private void machines() {
		String[][] m = {{"-7", "8", "flux_core_generator", "east"}, {"-7", "11", "energy_storage", "east"}, {"-7", "5", "component_fabricator", "east"}, {"7", "5", "research_computer", "west"}, {"7", "8", "assembly_table", "west"}, {"7", "11", "component_fabricator", "west"}, {"-7", "14", "flux_core_generator", "east"}, {"7", "14", "holo_display", "west"}};
		for (String[] a : m) cmd("setblock " + a[0] + " -60 " + a[1] + " orbitwright:" + a[2] + "[facing=" + a[3] + "]");
		for (int z = 5; z <= 14; z++) if ((z - 5) % 3 != 0) cmd("setblock -7 -60 " + z + " orbitwright:power_cable");
		world(w -> {
			for (int z : new int[]{8, 14}) ((dev.orbitwright.block.entity.GeneratorBlockEntity) w.getBlockEntity(new BlockPos(-7, -60, z))).setStack(0, new ItemStack(ModItems.EXOTIC_CORE));
			return null;
		});
	}

	/** Puts the gantry into the middle of a job. */
	private void job(SuitType suit, GantryBlockEntity.Stage stage, float at) {
		world(w -> {
			GantryBlockEntity g = (GantryBlockEntity) w.getBlockEntity(GANTRY);
			NbtCompound n = g.createNbt(w.getRegistryManager());
			n.putString("building", suit.key);
			n.putString("status", "RUNNING");
			n.putString("stage", stage.name());
			n.putInt("total", 1200);
			n.putInt("energy_per_tick", 1);
			n.putInt("progress", Math.round(at * 1200 * stage.share));
			NbtCompound p = new NbtCompound();
			var made = net.minecraft.util.collection.DefaultedList.ofSize(6, ItemStack.EMPTY);
			for (GantryBlockEntity.Stage s : GantryBlockEntity.Stage.values()) if (s.ordinal() < stage.ordinal()) for (SuitSlot b : s.builds) made.set(b.ordinal(), new ItemStack(ModItems.piece(suit, b)));
			net.minecraft.inventory.Inventories.writeNbt(p, made, true, w.getRegistryManager());
			n.put("pieces", p);
			g.read(n, w.getRegistryManager());
			g.insert(GantryBlockEntity.CAPACITY);
			g.markDirty();
			w.updateListeners(GANTRY, g.getCachedState(), g.getCachedState(), 3);
			return null;
		});
	}

	private void hall() {
		stage("film_hall", true, GameMode.CREATIVE, false, 6);
		cmd("time set 18000");
		hall(this);
		machines();
		DressTest.fill(this, GANTRY, SuitType.MK_3);
		job(SuitType.MK_3, GantryBlockEntity.Stage.CHEST, .1f);
		cmd("tp @s 3.6 -60 6.5 150 0");
		view(Perspective.THIRD_PERSON_BACK);
		ticks(60);
		job(SuitType.MK_3, GantryBlockEntity.Stage.CHEST, .12f);
		ticks(10);
		roll("hall", keys(new double[]{0, -4.6, -58.6, 17.5, .6, -58.3, 2, 60}, new double[]{3.5, -1.8, -58.2, 8.2, .6, -58.0, 0, 56}));
		cut(3.5);
		job(SuitType.MK_3, GantryBlockEntity.Stage.CHEST, .3f);
		ticks(10);
		roll("build_chest", keys(new double[]{0, 2.7, -58.7, 3.0, .5, -58.0, .4, 42}, new double[]{4, 1.0, -58.2, 3.3, .5, -58.0, .4, 38}));
		cut(4);
		job(SuitType.MK_3, GantryBlockEntity.Stage.HELMET, .1f);
		ticks(10);
		roll("build_helmet", keys(new double[]{0, -1.6, -57.9, 2.9, .5, -57.5, .4, 40}, new double[]{4, -.4, -57.5, 2.9, .5, -57.6, .4, 34}));
		cut(4);
	}

	// ------------------------------------------------------------------ suit up

	private void suitUp(String name, Film.Cam c, double length) {
		cmd("orbitwright suit @s none");
		cmd("clear @s");
		pilot(p -> {
			dev.orbitwright.suit.SuitManager.setLoadout(p, dev.orbitwright.suit.SuitLoadout.EMPTY);
			return null;
		});
		DressTest.complete(this, GANTRY, SuitType.MK_3);
		cmd("tp @s 0.5 -60 3.6 180 0");
		view(Perspective.FIRST_PERSON);
		ticks(20);
		var g = pilot(p -> (GantryBlockEntity) p.getWorld().getBlockEntity(GANTRY));
		pilot(p -> g.onButton(p, GantryBlockEntity.BUTTON_SUIT_UP));
		until(100, () -> Deployment.of(me()) != null);
		roll(name, c);
		cut(length);
		until(300, () -> Deployment.of(me()) == null);
		ticks(20);
	}

	private void dress() {
		stage("film_dress", true, GameMode.CREATIVE, false, 6);
		cmd("time set 18000");
		hall(this);
		machines();
		DressTest.fill(this, GANTRY, SuitType.MK_3);
		ticks(40);
		suitUp("dress_own", null, 13.5);
		suitUp("dress_low", keys(new double[]{0, 1.9, -59.6, 3.2, .5, -58.9, .5, 50}, new double[]{6, -1.7, -59.3, 3.0, .5, -58.4, .5, 46}, new double[]{13.5, 0.2, -58.0, 2.6, .5, -58.0, .5, 36}), 13.5);
		// steps out
		cmd("tp @s 0.5 -60 2.5 0 0");
		ticks(10);
		head(t -> new float[]{0, 0});
		roll("walk", (t, d, v) -> {
			Vec3d p = me(d);
			v.pos = p.add(lerp(ease(t / 3), .9, -.4), lerp(ease(t / 3), .35, 1.2), 3.1);
			v.look = p.add(0, lerp(ease(t / 3), 1.1, 1.35), 0);
			v.fov = 48;
		});
		key(W, true);
		cut(3);
		key(W, false);
	}
}
