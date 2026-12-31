package dev.orbitwright.harness;

import dev.orbitwright.block.ArmorBayBlock;
import dev.orbitwright.block.entity.ArmorBayBlockEntity;
import dev.orbitwright.block.entity.GantryBlockEntity;
import dev.orbitwright.cinema.Deployment;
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

	private void open() {
		load("legacy");
		ticks(20);
		check("a world from 1.4.0 opens and the suit is still on", call(() -> SuitLoadout.of(me()).suit()) == SuitType.MK_50 && worn() == 6, pilot(SuitManager::energy) + " SE");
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
