package dev.orbitwright.harness;

import dev.orbitwright.block.GantryBlock;
import dev.orbitwright.block.entity.*;
import dev.orbitwright.block.entity.GantryBlockEntity.Status;
import dev.orbitwright.client.screen.GantryScreen;
import dev.orbitwright.client.screen.GeneratorScreen;
import dev.orbitwright.config.OwConfig;
import dev.orbitwright.recipe.CountedIngredient;
import dev.orbitwright.recipe.GantryRecipe;
import dev.orbitwright.registry.ModBlocks;
import dev.orbitwright.suit.*;
import net.minecraft.client.option.Perspective;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.GameMode;

/** Survival: place, power, supply, build, interrupt by leaving the world, finish, wear. */
final class GantryTest extends Script {
	private final boolean second;

	GantryTest(boolean second) {
		this.second = second;
	}

	private static final BlockPos C = new BlockPos(0, -60, 5);
	private static final int W = 394, H = 228;

	private GantryBlockEntity gantry() {
		return world(w -> (GantryBlockEntity) w.getBlockEntity(C));
	}

	private void supply(SuitType t) {
		pilot(p -> {
			for (CountedIngredient c : GantryRecipe.find(p.getWorld(), t).total()) {
				int left = c.count();
				while (left > 0) {
					ItemStack s = c.display().copyWithCount(Math.min(left, c.display().getMaxCount()));
					left -= s.getCount();
					p.getInventory().offerOrDrop(s);
				}
			}
			return null;
		});
		ticks(5);
	}

	private void open() {
		cmd("tp @s 0.5 -60 0.5 0 12");
		lookAt(.5, -59.7, 4.05);
		use();
		until(20, () -> mc.currentScreen instanceof GantryScreen);
	}

	/** Shift-click everything from the player's inventory into the machine. */
	private void insertAll() {
		run(() -> {
			var h = me().currentScreenHandler;
			for (var s : h.slots) if (s.inventory == me().getInventory() && s.hasStack()) mc.interactionManager.clickSlot(h.syncId, s.id, 0, SlotActionType.QUICK_MOVE, me());
		});
		ticks(8);
	}

	@Override
	void play() {
		create("gantry", true, GameMode.SURVIVAL);
		OwConfig.get().assemblyTime = .25;
		cmd("time set 6000");
		cmd("give @s orbitwright:assembly_gantry");
		cmd("tp @s 0.5 -60 0.5 0 0");
		lookAt(.5, -60, 4.5);
		use();
		ticks(5);
		int parts = GantryBlock.parts().size(), found = world(w -> {
			int n = 0;
			for (int[] p : GantryBlock.parts()) if (w.getBlockState(GantryBlock.partPos(C, Direction.NORTH, p[0], p[1], p[2])).isOf(ModBlocks.GANTRY)) n++;
			return n;
		});
		check("gantry places all parts from one item", found == parts, found + " of " + parts);
		check("gantry item consumed in survival", pilot(p -> p.getInventory().isEmpty()), "");
		cmd("setblock 5 -60 5 orbitwright:flux_core_generator[facing=north]");
		cmd("setblock 4 -60 5 orbitwright:power_cable");
		cmd("setblock 3 -60 5 orbitwright:power_cable");
		cmd("setblock 3 -60 4 orbitwright:energy_storage[facing=north]");
		cmd("give @s orbitwright:flux_core");
		hud(false);
		ticks(20);
		shot("placed");
		hud(true);

		cmd("tp @s 5.5 -60 2.5 0 10");
		lookAt(5.5, -59.5, 5);
		use();
		check("generator screen opens", until(20, () -> mc.currentScreen instanceof GeneratorScreen), screen());
		insertAll();
		ticks(60);
		shot("generator_gui");
		int out = world(w -> ((GeneratorBlockEntity) w.getBlockEntity(new BlockPos(5, -60, 5))).currentOutput());
		check("flux core generates", out > 0, out + " SE/t");
		close();
		ticks(60);
		int g = gantry().stored();
		check("power flows generator > cable > gantry", g > 0, "gantry " + g);
		if (second) {
			second();
			return;
		}

		open();
		check("gantry screen opens on click", screen() instanceof GantryScreen, screen());
		ticks(10);
		shot("gui_idle");
		clickIn(W, H, 50, 40 + 19 * 2);
		ticks(6);
		check("suit row selects on the server", gantry().selected() == SuitType.MK_3, gantry().selected());
		shot("gui_locked");
		clickIn(W, H, 150, 211);
		ticks(4);
		check("locked suit does not start", gantry().status() == Status.IDLE, gantry().status());
		cmd("orbitwright unlock @s mk_2");
		clickIn(W, H, 50, 40 + 19);
		ticks(6);
		clickIn(W, H, 150, 211);
		ticks(4);
		check("no materials does not start", gantry().status() == Status.IDLE, gantry().refusal());
		close();
		supply(SuitType.MK_2);
		open();
		insertAll();
		ticks(20);
		shot("gui_ready");
		int before = gantry().stored() + world(w -> ((StorageBlockEntity) w.getBlockEntity(new BlockPos(3, -60, 4))).stored());
		clickIn(W, H, 150, 211);
		ticks(6);
		check("start button begins assembly", gantry().status() == Status.RUNNING, gantry().status() + " " + gantry().refusal());
		check("materials are consumed", world(w -> ((GantryBlockEntity) w.getBlockEntity(C)).isEmpty()), "");
		shot("gui_running");
		clickIn(W, H, 126, 211);
		ticks(6);
		float p0 = gantry().totalProgress(0);
		ticks(20);
		check("pause freezes progress", gantry().status() == Status.PAUSED && gantry().totalProgress(0) == p0, p0);
		clickIn(W, H, 126, 211);
		ticks(6);
		check("resume continues", gantry().status() == Status.RUNNING, gantry().status());
		close();
		hud(false);
		cmd("tp @s 1.5 -60 0.2 0 -8");
		lookAt(.5, -58.4, 5.5);
		float last = -1;
		for (int i = 0; i < 6 && gantry().active(); i++) {
			shot("build_" + i);
			float t = gantry().totalProgress(0);
			check("progress " + i, t > last, gantry().stage() + " " + t);
			last = t;
			ticks(28);
			if (i == 3) {
				var stage = gantry().stage();
				float saved = gantry().totalProgress(0);
				hud(true);
				quitToTitle();
				load("gantry");
				hud(false);
				lookAt(.5, -58.4, 5.5);
				check("progress survives leaving the world", gantry().active() && Math.abs(gantry().totalProgress(0) - saved) < .2 && gantry().totalProgress(0) >= saved - .001, stage + " " + saved + " > " + gantry().stage() + " " + gantry().totalProgress(0));
			}
		}
		check("assembly completes", until(400, () -> gantryClient().status() == Status.COMPLETE), gantry().status());
		ticks(20);
		shot("complete");
		int pieces = 0;
		for (SuitSlot s : SuitSlot.VALUES) if (!gantry().displayPiece(s).isEmpty()) pieces++;
		check("six finished components on the platform", pieces == 6, pieces);
		hud(true);
		open();
		shot("gui_complete");
		clickIn(W, H, 126, 211);
		ticks(10);
		close();
		check("the arms put it on piece by piece", worn() < 6 && pilot(dev.orbitwright.cinema.Deployments::busy), worn() + " so far");
		until(900, () -> SuitLoadout.of(me()).suit() == SuitType.MK_2 && !dev.orbitwright.cinema.Deployments.busy(me()));
		ticks(4);
		SuitLoadout l = pilot(SuitLoadout::of);
		check("suit up puts the suit on", l.suit() == SuitType.MK_2 && !l.get(SuitSlot.LEFT_LEG).isEmpty(), l.suit());
		check("client sees the worn suit", call(() -> SuitLoadout.of(me()).suit()) == SuitType.MK_2, "");
		check("gantry is free again", gantry().status() == Status.IDLE, gantry().status());
		int after = gantry().stored();
		check("energy was drawn", after < GantryBlockEntity.CAPACITY, before + " before (with storage), " + after + " in the gantry now");
		view(Perspective.THIRD_PERSON_FRONT);
		ticks(30);
		shot("worn");
		view(Perspective.FIRST_PERSON);

	}

	private StorageBlockEntity storage() {
		return world(w -> (StorageBlockEntity) w.getBlockEntity(new BlockPos(3, -60, 4)));
	}

	private void second() {
		// a full gantry leaves the surplus to the storage unit; without a generator the storage unit feeds the gantry
		world(w -> gantryAt(w).insert(GantryBlockEntity.CAPACITY));
		ticks(60);
		int s0 = storage().stored();
		check("storage collects the surplus", s0 > 5000, s0);
		cmd("setblock 5 -60 5 minecraft:air");
		world(w -> gantryAt(w).extract(GantryBlockEntity.CAPACITY));
		ticks(40);
		int s1 = storage().stored(), g1 = gantry().stored();
		check("storage feeds the gantry when the generator is gone", s1 < s0 && g1 > 0, "storage " + s0 + " > " + s1 + ", gantry " + g1);
		cmd("setblock 3 -60 4 minecraft:air");

		// power loss while building, then recovery
		cmd("clear @s");
		cmd("orbitwright unlock @s mk_2");
		supply(SuitType.MK_2);
		open();
		clickIn(W, H, 50, 40 + 19);
		insertAll();
		world(w -> gantryAt(w).insert(80_000));
		clickIn(W, H, 150, 211);
		ticks(6);
		boolean on = gantry().status() == Status.RUNNING;
		world(w -> gantryAt(w).extract(GantryBlockEntity.CAPACITY));
		ticks(10);
		float stuck = gantry().totalProgress(0);
		Status st = gantry().status();
		ticks(20);
		check("assembly waits when power runs out", on && st == Status.NO_POWER && gantry().totalProgress(0) == stuck, st + " at " + stuck);
		shot("gui_no_power");
		world(w -> gantryAt(w).insert(100_000));
		ticks(20);
		check("assembly continues when power returns", gantry().status() == Status.RUNNING && gantry().totalProgress(0) > stuck, gantry().status());
		clickIn(W, H, 188, 211);
		ticks(6);
		close();

		// cancel gives materials back, breaking the machine drops everything
		cmd("clear @s");
		supply(SuitType.MK_2);
		int items = count();
		open();
		insertAll();
		clickIn(W, H, 150, 211);
		ticks(6);
		boolean ran = gantry().status() == Status.RUNNING;
		clickIn(W, H, 188, 211);
		ticks(8);
		check("cancel returns every item", ran && gantry().status() == Status.IDLE && count() == items, count() + " of " + items);
		insertAll();
		clickIn(W, H, 150, 211);
		ticks(6);
		close();
		cmd("tp @s 0.5 -60 0.5");
		world(w -> w.breakBlock(GantryBlock.partPos(C, Direction.NORTH, 4, 2, 1), true));
		ticks(5);
		int gone = world(w -> {
			int n = 0;
			for (int[] p : GantryBlock.parts()) if (!w.getBlockState(GantryBlock.partPos(C, Direction.NORTH, p[0], p[1], p[2])).isAir()) n++;
			return n;
		});
		int dropped = world(w -> w.getEntitiesByType(net.minecraft.entity.EntityType.ITEM, e -> true).stream().mapToInt(e -> e.getStack().getCount()).sum());
		check("breaking one part removes the machine and drops contents", gone == 0 && dropped + count() >= items, gone + " blocks left, " + dropped + " dropped + " + count() + " held of " + items + " + gantry");
		ticks(20);
		check("game keeps running after removal", mc.world != null, "");
	}

	private static GantryBlockEntity gantryAt(net.minecraft.server.world.ServerWorld w) {
		return (GantryBlockEntity) w.getBlockEntity(C);
	}

	private int count() {
		return pilot(p -> {
			int n = 0;
			for (int i = 0; i < p.getInventory().size(); i++) n += p.getInventory().getStack(i).getCount();
			return n;
		});
	}

	private GantryBlockEntity gantryClient() {
		return (GantryBlockEntity) mc.world.getBlockEntity(C);
	}
}
