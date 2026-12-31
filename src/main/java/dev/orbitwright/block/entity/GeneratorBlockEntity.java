package dev.orbitwright.block.entity;

import dev.orbitwright.energy.EnergyNetwork;
import dev.orbitwright.registry.ModBlockEntities;
import dev.orbitwright.registry.ModItems;
import dev.orbitwright.registry.ModSounds;
import dev.orbitwright.screen.MachineScreenHandlers;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.BlockPos;

/** Turns reactor cores into energy. Palladium burns out, the new element does not. */
public class GeneratorBlockEntity extends MachineBlockEntity {
	private int output;

	public GeneratorBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.GENERATOR, pos, state, 1, 100_000);
	}

	/** SE per tick of a core, 0 when the item is no core. */
	public static int output(ItemStack core) {
		return core.isOf(ModItems.PALLADIUM_CORE) ? 120 : core.isOf(ModItems.FUSION_CORE) ? 2400 : core.isOf(ModItems.EXOTIC_CORE) ? 800 : core.isOf(ModItems.FLUX_CORE) ? 300 : core.isOf(ModItems.MINI_FLUX_CORE) ? 30 : 0;
	}

	public int currentOutput() {
		return output;
	}

	@Override
	public Role role() {
		return Role.GENERATOR;
	}

	@Override
	public int insert(int max) {
		return 0;
	}

	@Override
	protected void serverTick(ServerWorld world) {
		ItemStack core = items.getFirst();
		int out = energy < capacity() ? output(core) : 0;
		if (out > 0) {
			energy = Math.min(capacity(), energy + out);
			markDirty();
			if (core.isDamageable() && age % 20 == 0) {
				core.damage(1, world, null, i -> { });
				if (core.isEmpty()) changed();
			}
		}
		if (out != output) {
			output = out;
			changed();
		}
		EnergyNetwork.push(world, pos, this, links, EnergyNetwork.CABLE_RATE);
	}

	@Override
	public boolean isValid(int slot, ItemStack stack) {
		return output(stack) > 0;
	}

	@Override
	public int getMaxCountPerStack() {
		return 1;
	}

	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		super.writeNbt(nbt, lookup);
		nbt.putInt("output", output);
	}

	@Override
	protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		super.readNbt(nbt, lookup);
		output = nbt.getInt("output");
	}

	@Override
	public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) {
		return new MachineScreenHandlers.Generator(syncId, inv, this);
	}
}
