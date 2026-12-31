package dev.orbitwright.block.entity;

import dev.orbitwright.energy.EnergyNetwork;
import dev.orbitwright.energy.EnergyNode;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.Inventories;
import net.minecraft.inventory.SidedInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BlockEntityUpdateS2CPacket;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.collection.DefaultedList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;

import java.util.stream.IntStream;

/** Shared behaviour of all machines: energy buffer, inventory, saving and client sync. */
public abstract class MachineBlockEntity extends BlockEntity implements EnergyNode, SidedInventory, ExtendedScreenHandlerFactory<BlockPos> {
	protected final DefaultedList<ItemStack> items;
	protected final EnergyNetwork.Links links = new EnergyNetwork.Links();
	private final int capacity;
	private final int[] slots;
	protected int energy;
	private int syncedEnergy = -1;
	private boolean syncRequested;
	/** Client only: animation clock and renderer scratch data. */
	public int age;
	public Object clientState;

	protected MachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int slots, int capacity) {
		super(type, pos, state);
		this.items = DefaultedList.ofSize(slots, ItemStack.EMPTY);
		this.slots = IntStream.range(0, slots).toArray();
		this.capacity = capacity;
	}

	protected abstract void serverTick(ServerWorld world);

	/** Set by the client: what a running machine sounds like. */
	@org.jetbrains.annotations.Nullable public static java.util.function.Consumer<MachineBlockEntity> hum;

	protected void clientTick(World world) { }

	public static <T extends BlockEntity> void tick(World world, BlockPos pos, BlockState state, T be) {
		if (!(be instanceof MachineBlockEntity m)) return;
		m.age++;
		if (world instanceof ServerWorld sw) {
			m.serverTick(sw);
			if (m.syncRequested || m.energy != m.syncedEnergy && m.age % 10 == 0) {
				m.syncRequested = false;
				m.syncedEnergy = m.energy;
				world.updateListeners(pos, m.getCachedState(), m.getCachedState(), 2);
			}
		} else {
			if (hum != null) hum.accept(m);
			m.clientTick(world);
		}
	}

	/** Saves the machine and sends its state to nearby clients at the end of the tick. */
	protected void changed() {
		markDirty();
		syncRequested = true;
	}

	// ---- energy
	@Override
	public Role role() {
		return Role.CONSUMER;
	}

	@Override
	public int stored() {
		return energy;
	}

	@Override
	public int capacity() {
		return capacity;
	}

	@Override
	public int insert(int max) {
		int add = Math.max(0, Math.min(max, capacity - energy));
		if (add > 0) {
			energy += add;
			markDirty();
		}
		return add;
	}

	@Override
	public int extract(int max) {
		int take = Math.max(0, Math.min(max, energy));
		if (take > 0) {
			energy -= take;
			markDirty();
		}
		return take;
	}

	protected boolean use(int amount) {
		if (energy < amount) return false;
		if (amount > 0) {
			energy -= amount;
			markDirty();
		}
		return true;
	}

	// ---- persistence and sync
	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		super.writeNbt(nbt, lookup);
		nbt.putInt("energy", energy);
		Inventories.writeNbt(nbt, items, true, lookup);
	}

	@Override
	protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		super.readNbt(nbt, lookup);
		energy = Math.max(0, Math.min(capacity, nbt.getInt("energy")));
		items.clear();
		Inventories.readNbt(nbt, items, lookup);
	}

	@Override
	public Packet<ClientPlayPacketListener> toUpdatePacket() {
		return BlockEntityUpdateS2CPacket.create(this);
	}

	@Override
	public NbtCompound toInitialChunkDataNbt(RegistryWrapper.WrapperLookup lookup) {
		return createNbt(lookup);
	}

	// ---- inventory
	@Override
	public int size() {
		return items.size();
	}

	@Override
	public boolean isEmpty() {
		return items.stream().allMatch(ItemStack::isEmpty);
	}

	@Override
	public ItemStack getStack(int slot) {
		return items.get(slot);
	}

	@Override
	public ItemStack removeStack(int slot, int amount) {
		ItemStack s = Inventories.splitStack(items, slot, amount);
		if (!s.isEmpty()) changed();
		return s;
	}

	@Override
	public ItemStack removeStack(int slot) {
		ItemStack s = Inventories.removeStack(items, slot);
		if (!s.isEmpty()) changed();
		return s;
	}

	@Override
	public void setStack(int slot, ItemStack stack) {
		items.set(slot, stack);
		stack.capCount(getMaxCount(stack));
		changed();
	}

	@Override
	public boolean canPlayerUse(PlayerEntity player) {
		return !isRemoved() && world != null && player.squaredDistanceTo(pos.toCenterPos()) < 100;
	}

	@Override
	public void clear() {
		items.clear();
		changed();
	}

	@Override
	public int[] getAvailableSlots(Direction side) {
		return slots;
	}

	@Override
	public boolean canInsert(int slot, ItemStack stack, Direction dir) {
		return isValid(slot, stack);
	}

	@Override
	public boolean canExtract(int slot, ItemStack stack, Direction dir) {
		return true;
	}

	// ---- screens
	@Override
	public Text getDisplayName() {
		return Text.translatable(getCachedState().getBlock().getTranslationKey());
	}

	@Override
	public BlockPos getScreenOpeningData(ServerPlayerEntity player) {
		return pos;
	}

	/** A button of this machine's screen was clicked. */
	public boolean onButton(ServerPlayerEntity player, int id) {
		return false;
	}

	/** Extra things to drop when the machine is destroyed, besides the inventory. */
	public void dropExtras(World world, BlockPos pos) { }
}
