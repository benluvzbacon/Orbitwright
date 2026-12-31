package dev.orbitwright.harness;

import dev.orbitwright.block.GantryBlock;
import dev.orbitwright.block.entity.GantryBlockEntity;
import dev.orbitwright.block.entity.StorageBlockEntity;
import dev.orbitwright.cinema.Deployment;
import dev.orbitwright.item.SuitcaseItem;
import dev.orbitwright.orbital.Orbital;
import dev.orbitwright.orbital.OrbitalState;
import dev.orbitwright.registry.ModBlocks;
import dev.orbitwright.registry.ModItems;
import dev.orbitwright.space.Voyage;
import dev.orbitwright.suit.*;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.GameMode;

import java.util.Arrays;

/** First with the released 1.2.0 jar: saves a world on the Moon. Then with the new one: opens it. */
final class LegacyTest extends Script {
	private static final BlockPos GANTRY = new BlockPos(0, -60, 6), STORE = new BlockPos(8, -60, 6);
	private final boolean save;

	LegacyTest(boolean save) {
		this.save = save;
	}

	@Override
	void play() {
		if (save) save();
		else open();
	}

	private void save() {
		create("legacy", true, GameMode.SURVIVAL);
		cmd("time set 6000");
		cmd("orbitwright unlock @s all");
		world(w -> {
			for (int[] p : GantryBlock.parts()) w.setBlockState(GantryBlock.partPos(GANTRY, Direction.NORTH, p[0], p[1], p[2]), ModBlocks.GANTRY.getDefaultState().with(GantryBlock.FACING, Direction.NORTH).with(GantryBlock.X, p[0]).with(GantryBlock.Y, p[1]).with(GantryBlock.Z, p[2]), 2);
			return null;
		});
		cmd("setblock 8 -60 6 orbitwright:energy_storage");
		pilot(p -> {
			p.getInventory().setStack(0, new ItemStack(ModItems.UPLINK));
			Orbital.link(p, p.getInventory().getStack(0));
			p.getInventory().setStack(1, SuitcaseItem.pack(Arrays.stream(SuitSlot.VALUES).map(s -> ModItems.charged(ModItems.piece(SuitType.MK_5, s))).toList()));
			p.getInventory().setStack(2, new ItemStack(ModItems.HELIUM_3, 7));
			return null;
		});
		cmd("orbitwright suit @s mk_85");
		cmd("setworldspawn 0 -60 0");
		ticks(20);
		cmd("execute in orbitwright:moon run tp @s 0.5 100 0.5 0 10");
		until(400, () -> mc.world.getRegistryKey() == Voyage.MOON && me().isOnGround());
		ticks(40);
		check("saved", pilot(p -> OrbitalState.get(p.server).peek(p.getUuid()) != null), "");
		quitToTitle();
	}

	private void open() {
		load("legacy");
		ticks(40);
		check("a world from 1.2.0 opens on the Moon", call(() -> mc.world.getRegistryKey() == Voyage.MOON), call(() -> me().getPos()));
		check("the suit is still on", call(() -> SuitLoadout.of(me()).suit()) == SuitType.MK_85, pilot(SuitManager::energy) + " SE");
		check("the Mammoth is still in orbit", pilot(p -> OrbitalState.get(p.server).peek(p.getUuid()) != null), "");
		check("inventory", pilot(p -> p.getInventory().getStack(1).isOf(ModItems.SUITCASE) && p.getInventory().getStack(2).getCount() == 7), "");
		check("research", pilot(p -> dev.orbitwright.research.ResearchState.get(p.server).isUnlocked(p.getUuid(), SuitType.MK_44)), "");
		until(300, () -> mc.worldRenderer.isTerrainRenderComplete());
		shot("moon");
		cmd("execute in minecraft:overworld run tp @s 0.5 -60 1.5 0 5");
		until(300, () -> mc.world.getRegistryKey() == net.minecraft.world.World.OVERWORLD && me().isOnGround());
		ticks(20);
		check("the machines are still there", world(w -> w.getBlockEntity(STORE) instanceof StorageBlockEntity && w.getBlockEntity(GANTRY) instanceof GantryBlockEntity), "");
		shot("home");
		// what is new works in the old world
		build();
		cmd("give @s orbitwright:jim_earpiece");
		ticks(5);
		pilot(p -> {
			SuitManager.setLoadout(p, SuitLoadout.EMPTY);
			return null;
		});
		until(40, () -> me().hasAttached(dev.orbitwright.registry.ModAttachments.EARPIECE));
		dev.orbitwright.jim.Jim.next = Deployment.Kind.PREHENSILE;
		run(() -> me().networkHandler.sendChatMessage("Jim call MK 3"));
		boolean began = until(600, () -> Deployment.of(me()) != null);
		until(900, () -> Deployment.of(me()) == null);
		check("JIM calls a suit", began && call(() -> SuitLoadout.of(me()).suit()) == SuitType.MK_3, began);
		pilot(p -> {
			p.setStackInHand(Hand.MAIN_HAND, new ItemStack(ModItems.STARSHIP));
			return null;
		});
		cmd("tp @s 0.5 -60 -20 180 25");
		ticks(5);
		use();
		ticks(10);
		check("the shuttle can be set down", world(w -> {
			for (var e : w.iterateEntities()) if (e instanceof dev.orbitwright.entity.StarshipEntity) return true;
			return false;
		}), "");
		shot("new");
	}

	private void build() {
		BlockPos at = new BlockPos(-8, -60, 20);
		pilot(p -> {
			for (int i = 0; i < 3; i++) p.getWorld().setBlockState(at.up(i), ModBlocks.ARMOR_BAY.getDefaultState().with(dev.orbitwright.block.ArmorBayBlock.FACING, Direction.NORTH).with(dev.orbitwright.block.ArmorBayBlock.PART, i), 2);
			var b = (dev.orbitwright.block.entity.ArmorBayBlockEntity) p.getWorld().getBlockEntity(at);
			b.claim(p);
			b.insert(dev.orbitwright.block.entity.ArmorBayBlockEntity.CAPACITY);
			for (SuitSlot s : SuitSlot.VALUES) b.putPiece(s, ModItems.charged(ModItems.piece(SuitType.MK_3, s)));
			return null;
		});
		ticks(8);
	}
}
