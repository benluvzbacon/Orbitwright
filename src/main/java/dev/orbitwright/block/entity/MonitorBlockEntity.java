package dev.orbitwright.block.entity;

import dev.orbitwright.registry.ModBlockEntities;
import dev.orbitwright.screen.MachineScreenHandlers;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

/** Shows all Earths that are known, and what happens between them. The numbers come from the same state that runs the incursions. */
public class MonitorBlockEntity extends MachineBlockEntity {
	public static final int CAPACITY = 50_000, DRAW = 4;

	public MonitorBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.MULTIVERSE_MONITOR, pos, state, 0, CAPACITY);
	}

	public boolean powered() {
		return energy >= DRAW;
	}

	@Override
	protected void serverTick(ServerWorld world) {
		use(DRAW);
	}

	@Override
	public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) {
		return new MachineScreenHandlers.Panel(syncId, inv, this);
	}
}
