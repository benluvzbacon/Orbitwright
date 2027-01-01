package dev.orbitwright.block.entity;

import dev.orbitwright.entity.RiftEntity;
import dev.orbitwright.multiverse.Multiverse;
import dev.orbitwright.registry.ModBlockEntities;
import dev.orbitwright.registry.ModEntities;
import dev.orbitwright.registry.ModSounds;
import dev.orbitwright.screen.MachineScreenHandlers;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.world.World;

/** Nails its surroundings to this universe: no fracture opens near it, those that are there close, and the whole Earth wears down more slowly. */
public class AnchorBlockEntity extends MachineBlockEntity {
	public static final int CAPACITY = 200_000, DRAW = 40, RADIUS = Multiverse.ANCHOR_RADIUS, TOGGLE = 0;
	private boolean on = true, holding;
	private int closed;

	public AnchorBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.SPATIAL_ANCHOR, pos, state, 0, CAPACITY);
	}

	public boolean on() {
		return on;
	}

	/** Switched on and with power. */
	public boolean holding() {
		return holding;
	}

	/** Fractures it has closed since it stands here. */
	public int closed() {
		return closed;
	}

	@Override
	protected void serverTick(ServerWorld world) {
		boolean now = on && use(DRAW);
		if (now != holding) {
			holding = now;
			world.playSound(null, pos, now ? ModSounds.INCURSION_HELD : ModSounds.STABILIZER_FAIL, SoundCategory.BLOCKS, .5f, now ? 1.4f : 1.5f);
			Multiverse.get(world.getServer()).device(world, pos, Multiverse.Device.Kind.ANCHOR, now);
			changed();
		}
		if (age % 20 == 1) Multiverse.get(world.getServer()).device(world, pos, Multiverse.Device.Kind.ANCHOR, holding);
		if (!holding || age % 40 != 0) return;
		for (RiftEntity r : world.getEntitiesByType(ModEntities.RIFT, new Box(pos).expand(RADIUS), r -> r.kind() == RiftEntity.Kind.FRACTURE && r.closing() == 0 && r.squaredDistanceTo(pos.toCenterPos()) < RADIUS * RADIUS)) {
			r.close();
			closed++;
			changed();
			break;                                                            // one after the other
		}
	}

	@Override
	public boolean onButton(ServerPlayerEntity player, int id) {
		if (id != TOGGLE) return false;
		on = !on;
		changed();
		return true;
	}

	@Override
	public void dropExtras(World world, BlockPos pos) {
		if (world instanceof ServerWorld w) Multiverse.get(w.getServer()).forget(w, pos);
	}

	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		super.writeNbt(nbt, lookup);
		nbt.putBoolean("on", on);
		nbt.putBoolean("holding", holding);
		nbt.putInt("closed", closed);
	}

	@Override
	protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		super.readNbt(nbt, lookup);
		on = !nbt.contains("on") || nbt.getBoolean("on");
		holding = nbt.getBoolean("holding");
		closed = nbt.getInt("closed");
	}

	@Override
	public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) {
		return new MachineScreenHandlers.Panel(syncId, inv, this);
	}
}
