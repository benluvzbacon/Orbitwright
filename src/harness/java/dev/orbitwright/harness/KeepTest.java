package dev.orbitwright.harness;

import dev.orbitwright.block.ArmorBayBlock;
import dev.orbitwright.block.entity.ArmorBayBlockEntity;
import dev.orbitwright.block.entity.GantryBlockEntity;
import dev.orbitwright.cinema.Deployment;
import dev.orbitwright.multiverse.Earth;
import dev.orbitwright.multiverse.Multiverse;
import dev.orbitwright.registry.ModBlocks;
import dev.orbitwright.registry.ModItems;
import dev.orbitwright.suit.SuitLoadout;
import dev.orbitwright.suit.SuitManager;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.GameMode;
import org.lwjgl.glfw.GLFW;

/** First with the released 1.4.0 jar: a suit is worn, one hangs finished in the gantry, one is in its bay. Then with the new one. */
final class KeepTest extends Script {
	private static final BlockPos GANTRY = new BlockPos(0, -60, 0), BAY = new BlockPos(8, -60, 0);
	private final boolean save;

	KeepTest(boolean save) {
		this.save = save;
	}

	private ArmorBayBlockEntity bay() {
		return world(w -> (ArmorBayBlockEntity) w.getBlockEntity(BAY));
	}

	@Override
	void play() {
		if (save) save();
		else open();
	}

	private void save() {
		create("legacy", true, GameMode.SURVIVAL);
		cmd("time set 5000");
		cmd("gamerule doMobSpawning false");
		cmd("tp @s 0.5 -60 8.5 180 5");
		DressTest.fill(this, GANTRY, SuitType.MK_3);
		pilot(p -> {
			for (int i = 0; i < 3; i++) p.getWorld().setBlockState(BAY.up(i), ModBlocks.ARMOR_BAY.getDefaultState().with(ArmorBayBlock.FACING, Direction.SOUTH).with(ArmorBayBlock.PART, i), 2);
			ArmorBayBlockEntity b = (ArmorBayBlockEntity) p.getWorld().getBlockEntity(BAY);
			b.claim(p);
			b.insert(50_000);
			for (SuitSlot s : SuitSlot.VALUES) b.putPiece(s, new ItemStack(ModItems.piece(SuitType.MK_4, s)));
			return null;
		});
		cmd("orbitwright suit @s mk_50");
		ticks(40);
		check("saved", worn() == 6 && bay().suit() == SuitType.MK_4 && call(() -> SuitLoadout.of(me()).suit()) == SuitType.MK_50, worn());
		quitToTitle();
	}

	/** What is new in 3.0.0 has to work in a world that knows nothing about it. */
	private void news() {
		int left = server(s -> Multiverse.get(s).untilCheck(Earth.HOME));
		check("the schedule of incursions begins in the old world", left > 30000 && left < 36000, left);
		check("the other Earths have been added to it", server(s -> java.util.Arrays.stream(Earth.ALL).allMatch(e -> s.getWorld(e.world()) != null)), "");
		cmd("incursion start emergence");
		check("an incursion can begin there", until(100, () -> dev.orbitwright.client.multiverse.Other.here() != null), "");
		cmd("incursion stop");
		cmd("orbitwright weather storm");
		check("and a storm", until(900, () -> dev.orbitwright.client.weather.Weather.storm(1) > .15f), call(() -> dev.orbitwright.client.weather.Weather.storm(1)));
		cmd("orbitwright weather clear");
		// the settings file of 2.0.0
		call(() -> {
			try {
				java.nio.file.Path f = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("orbitwright.json");
				java.nio.file.Files.writeString(f, "{\"flightSpeed\": 1.5, \"giveQuestBook\": true, \"hud\": {\"scale\": 0.8}, \"graphics\": {\"preset\": 2, \"horizon\": 1, \"shaders\": 1, \"shadows\": false}}");
				dev.orbitwright.config.OwConfig.load();
			} catch (java.io.IOException e) {
				throw new RuntimeException(e);
			}
			return null;
		});
		var c = dev.orbitwright.config.OwConfig.get();
		check("the settings of 2.0.0 are kept, new ones get their usual values", c.graphics.horizon == 1 && c.graphics.shaders == 1 && !c.graphics.shadows && c.graphics.cloudQuality == 2 && c.incursions.probability == 5 && c.incursions.intervalMinutes == 30 && c.weather.icing == 1, c.graphics.horizon + " " + c.incursions.probability);
	}

	/** And what is new in 4.0.0. */
	private void later() {
		check("there is one Earth, and it is home", server(s -> dev.orbitwright.multiverse.Homes.get(s).count() == 1 && dev.orbitwright.multiverse.Homes.key() == net.minecraft.world.World.OVERWORLD), "");
		check("the suit has no marks yet", call(() -> dev.orbitwright.suit.SuitWear.marks(SuitLoadout.of(me()).get(dev.orbitwright.suit.SuitSlot.CHEST)).isEmpty()), "");
		cmd("orbitwright wear @s 60");
		ticks(20);
		shot("worn");
		check("and can get some", call(() -> !dev.orbitwright.suit.SuitWear.marks(SuitLoadout.of(me()).get(dev.orbitwright.suit.SuitSlot.CHEST)).isEmpty()), "");
		server(s -> {
			dev.orbitwright.multiverse.Homes.create(s);
			return null;
		});
		cmd("orbitwright earth 2");
		check("a second Earth can be reached from the old world", until(300, () -> mc.world.getRegistryKey() == dev.orbitwright.multiverse.Homes.key(2)), call(() -> mc.world.getRegistryKey()));
		ticks(40);
		cmd("orbitwright earth 1");
		until(300, () -> mc.world.getRegistryKey() == net.minecraft.world.World.OVERWORLD);
		cmd("tp @s 0.5 -60 8.5 180 5");
		cmd("orbitwright charge @s");
		ticks(20);
	}

	private void open() {
		load("legacy");
		ticks(20);
		if (scenario.equals("upgrade20")) news();
		if (scenario.equals("upgrade30")) later();
		check("a world from " + (scenario.equals("upgrade30") ? "3.0.0" : scenario.equals("upgrade20") ? "2.0.0" : "1.4.0") + " opens and the suit is still on", call(() -> SuitLoadout.of(me()).suit()) == SuitType.MK_50 && worn() == 6, pilot(SuitManager::energy) + " SE");
		check("the suit in the bay is still there", bay().suit() == SuitType.MK_4 && bay().mask() == 63, bay().charge() + " %");
		check("the finished suit still hangs in the gantry", world(w -> ((GantryBlockEntity) w.getBlockEntity(GANTRY)).status()) == GantryBlockEntity.Status.COMPLETE, "");
		tap(GLFW.GLFW_KEY_U);
		check("one can step out of a suit from the older version", until(60, () -> Deployment.of(me()) != null && Deployment.of(me()).kind() == Deployment.Kind.STEP_OUT), "");
		until(400, () -> Deployment.of(me()) == null);
		ticks(10);
		shot("stands");
		cmd("tp @s 0.5 -60 3.6 180 0");
		ticks(5);
		pilot(p -> ((GantryBlockEntity) p.getWorld().getBlockEntity(GANTRY)).onButton(p, GantryBlockEntity.BUTTON_SUIT_UP));
		check("the old gantry starts the new sequence", until(60, () -> Deployment.of(me()) != null && Deployment.of(me()).kind() == Deployment.Kind.GANTRY), "");
		ticks(75);
		shot("gantry");
		until(900, () -> Deployment.of(me()) == null);
		check("and puts the suit on", worn() == 6 && call(() -> SuitLoadout.of(me()).suit()) == SuitType.MK_3, worn());
	}
}
