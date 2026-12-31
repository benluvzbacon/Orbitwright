package dev.orbitwright.screen;

import dev.orbitwright.block.entity.MachineBlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.screen.slot.Slot;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;

/** Machine slots first, then the player's inventory. The screen reads live values from the synced block entity. */
public abstract class MachineScreenHandler<T extends MachineBlockEntity> extends ScreenHandler {
	public final T machine;
	private int machineSlots;

	protected MachineScreenHandler(ScreenHandlerType<?> type, int syncId, T machine) {
		super(type, syncId);
		this.machine = machine;
	}

	@SuppressWarnings("unchecked")
	protected static <M extends MachineBlockEntity> M at(PlayerInventory inv, BlockPos pos) {
		if (inv.player.getWorld().getBlockEntity(pos) instanceof MachineBlockEntity m) return (M) m;
		throw new IllegalStateException("No machine at " + pos);
	}

	protected void slot(int index, int x, int y) {
		addSlot(new Slot(machine, index, x, y) {
			@Override
			public boolean canInsert(ItemStack stack) {
				return machine.isValid(index, stack);
			}
		});
		machineSlots++;
	}

	protected void playerSlots(PlayerInventory inv, int x, int y) {
		addPlayerSlots(this::addSlot, inv, x, y);
	}

	static void addPlayerSlots(java.util.function.Consumer<Slot> add, Inventory inv, int x, int y) {
		for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) add.accept(new Slot(inv, 9 + r * 9 + c, x + c * 18, y + r * 18));
		for (int c = 0; c < 9; c++) add.accept(new Slot(inv, c, x + c * 18, y + 58));
	}

	@Override
	public boolean onButtonClick(PlayerEntity player, int id) {
		return player instanceof ServerPlayerEntity sp && machine.canPlayerUse(player) && machine.onButton(sp, id);
	}

	@Override
	public ItemStack quickMove(PlayerEntity player, int index) {
		Slot slot = slots.get(index);
		if (!slot.hasStack()) return ItemStack.EMPTY;
		ItemStack stack = slot.getStack(), before = stack.copy();
		boolean moved = index < machineSlots ? insertItem(stack, machineSlots, slots.size(), true) : insertItem(stack, 0, machineSlots, false);
		if (!moved) return ItemStack.EMPTY;
		if (stack.isEmpty()) slot.setStack(ItemStack.EMPTY);
		else slot.markDirty();
		return before;
	}

	@Override
	public boolean canUse(PlayerEntity player) {
		return machine.canPlayerUse(player);
	}
}
