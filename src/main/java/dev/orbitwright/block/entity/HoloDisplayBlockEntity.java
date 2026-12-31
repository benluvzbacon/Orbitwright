package dev.orbitwright.block.entity;

import dev.orbitwright.registry.ModBlockEntities;
import dev.orbitwright.suit.SuitType;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import org.jetbrains.annotations.Nullable;

/** Projects a suit with its data. While a gantry nearby is working it mirrors the job live and reports progress to comparators. */
public class HoloDisplayBlockEntity extends MachineBlockEntity {
	private SuitType suit = SuitType.MK_3;
	private boolean powered;
	@Nullable private BlockPos gantry;
	private int signal;

	public HoloDisplayBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.HOLO_DISPLAY, pos, state, 0, 10_000);
	}

	public SuitType suit() {
		return suit;
	}

	public boolean powered() {
		return powered;
	}

	public int signal() {
		return signal;
	}

	/** The gantry job being mirrored, if any. */
	@Nullable
	public GantryBlockEntity source() {
		return gantry != null && world != null && world.getBlockEntity(gantry) instanceof GantryBlockEntity g && g.status() != GantryBlockEntity.Status.IDLE ? g : null;
	}

	public void show(SuitType type) {
		suit = type;
		changed();
	}

	@Override
	protected void serverTick(ServerWorld world) {
		boolean on = use(4);
		if (on != powered) {
			powered = on;
			changed();
		}
		if (age % 20 != 0) return;
		BlockPos found = null;
		double best = 24 * 24;
		for (SuitHolder h : SuitHolder.loaded(world)) {
			double d = h.holderPos().getSquaredDistance(pos);
			if (h instanceof GantryBlockEntity && d < best) {
				best = d;
				found = h.holderPos();
			}
		}
		if (!java.util.Objects.equals(found, gantry)) {
			gantry = found;
			changed();
		}
		GantryBlockEntity g = source();
		int s = !powered || g == null ? 0 : Math.max(1, (int) (g.totalProgress(0) * 15));
		if (s != signal) {
			signal = s;
			world.updateComparators(pos, getCachedState().getBlock());
		}
	}

	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		super.writeNbt(nbt, lookup);
		nbt.putString("suit", suit.key);
		nbt.putBoolean("powered", powered);
		if (gantry != null) nbt.putLong("gantry", gantry.asLong());
	}

	@Override
	protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		super.readNbt(nbt, lookup);
		SuitType t = SuitType.byKey(nbt.getString("suit"));
		if (t != null) suit = t;
		powered = nbt.getBoolean("powered");
		gantry = nbt.contains("gantry") ? BlockPos.fromLong(nbt.getLong("gantry")) : null;
	}

	@Override
	public boolean isValid(int slot, ItemStack stack) {
		return false;
	}

	@Nullable
	@Override
	public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) {
		return null;
	}
}
