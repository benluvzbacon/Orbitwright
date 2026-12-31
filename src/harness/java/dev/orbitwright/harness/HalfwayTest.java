package dev.orbitwright.harness;

import dev.orbitwright.Orbitwright;
import dev.orbitwright.block.GantryBlock;
import dev.orbitwright.block.entity.GantryBlockEntity;
import dev.orbitwright.block.entity.GantryBlockEntity.Status;
import dev.orbitwright.cinema.Deployments;
import dev.orbitwright.recipe.CountedIngredient;
import dev.orbitwright.recipe.GantryRecipe;
import dev.orbitwright.registry.ModBlocks;
import dev.orbitwright.registry.ModItems;
import dev.orbitwright.suit.*;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.GameMode;

/** First with the released 1.3.0 jar: leaves while the gantry is in the middle of an MK 1. Then with the new one, in which it no longer makes any. */
final class HalfwayTest extends Script {
	private static final BlockPos GANTRY = new BlockPos(0, -60, 6);
	private final boolean save;

	HalfwayTest(boolean save) {
		this.save = save;
	}

	private GantryBlockEntity gantry() {
		return world(w -> (GantryBlockEntity) w.getBlockEntity(GANTRY));
	}

	private boolean cave() {
		return pilot(p -> p.getAdvancementTracker().getProgress(p.server.getAdvancementLoader().get(Orbitwright.id("mk_1"))).isDone());
	}

	@Override
	void play() {
		if (save) save();
		else open();
	}

	private void save() {
		create("legacy", true, GameMode.SURVIVAL);
		cmd("time set 6000");
		cmd("setworldspawn 0 -60 0");
		cmd("tp @s 0.5 -60 1.5 0 0");
		world(w -> {
			for (int[] p : GantryBlock.parts()) w.setBlockState(GantryBlock.partPos(GANTRY, Direction.NORTH, p[0], p[1], p[2]), ModBlocks.GANTRY.getDefaultState().with(GantryBlock.FACING, Direction.NORTH).with(GantryBlock.X, p[0]).with(GantryBlock.Y, p[1]).with(GantryBlock.Z, p[2]), 2);
			GantryBlockEntity e = (GantryBlockEntity) w.getBlockEntity(GANTRY);
			e.insert(GantryBlockEntity.CAPACITY);
			int i = 0;
			for (CountedIngredient c : GantryRecipe.find(w, SuitType.MK_1).total()) for (int left = c.count(); left > 0; i++) {
				ItemStack s = c.display().copyWithCount(Math.min(left, c.display().getMaxCount()));
				left -= s.getCount();
				e.setStack(i, s);
			}
			return null;
		});
		pilot(p -> {
			p.getInventory().offerOrDrop(ModItems.charged(ModItems.piece(SuitType.MK_1, SuitSlot.CHEST)));
			((GantryBlockEntity) p.getWorld().getBlockEntity(GANTRY)).onButton(p, GantryBlockEntity.BUTTON_START);
			return null;
		});
		until(1200, () -> gantry().totalProgress(0) > .5);
		check("saved in the middle of the job", gantry().status() == Status.RUNNING && gantry().building() == SuitType.MK_1 && cave(), gantry().totalProgress(0));
		quitToTitle();
	}

	private void open() {
		load("legacy");
		ticks(10);
		float at = gantry().totalProgress(0);
		check("the gantry goes on with the MK 1 an older version has begun", gantry().status() == Status.RUNNING && gantry().building() == SuitType.MK_1 && at >= .5, gantry().status() + " at " + at);
		shot("halfway");
		check("and finishes it", until(1200, () -> gantry().status() == Status.COMPLETE), gantry().status());
		shot("finished");
		check("the new achievement can still be earned", !cave(), "");
		pilot(p -> ((GantryBlockEntity) p.getWorld().getBlockEntity(GANTRY)).onButton(p, GantryBlockEntity.BUTTON_SUIT_UP));
		ticks(20);
		until(900, () -> !Deployments.busy(me()));
		check("and it can be worn", call(() -> SuitLoadout.of(me()).suit()) == SuitType.MK_1 && worn() == 6, worn());
	}
}
