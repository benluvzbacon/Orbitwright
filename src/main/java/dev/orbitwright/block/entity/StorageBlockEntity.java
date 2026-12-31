package dev.orbitwright.block.entity;

import dev.orbitwright.energy.EnergyNetwork;
import dev.orbitwright.item.SuitPieceItem;
import dev.orbitwright.registry.ModBlockEntities;
import dev.orbitwright.screen.MachineScreenHandlers;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

/** Large buffer. Takes surplus from generators, feeds every consumer, and charges a chestplate in its slot. */
public class StorageBlockEntity extends MachineBlockEntity {
	public StorageBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.STORAGE, pos, state, 1, 5_000_000);
	}

	@Override
	public Role role() {
		return Role.STORAGE;
	}

	@Override
	protected void serverTick(ServerWorld world) {
		ItemStack s = items.getFirst();
		if (!s.isEmpty() && energy > 0) {
			int given = SuitPieceItem.charge(s, Math.min(2_000, energy));
			if (given > 0) {
				energy -= given;
				changed();
			}
		}
		EnergyNetwork.push(world, pos, this, links, EnergyNetwork.CABLE_RATE);
	}

	@Override
	public boolean isValid(int slot, ItemStack stack) {
		return SuitPieceItem.capacity(stack) > 0;
	}

	@Override
	public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) {
		return new MachineScreenHandlers.Storage(syncId, inv, this);
	}
}
