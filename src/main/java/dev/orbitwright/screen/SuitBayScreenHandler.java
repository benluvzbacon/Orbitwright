package dev.orbitwright.screen;

import dev.orbitwright.item.SuitPieceItem;
import dev.orbitwright.registry.ModScreenHandlers;
import dev.orbitwright.suit.SuitLoadout;
import dev.orbitwright.suit.SuitManager;
import dev.orbitwright.suit.SuitSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.SimpleNamedScreenHandlerFactory;
import net.minecraft.screen.slot.Slot;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

/** Suit bay: the six component slots of the player. */
public class SuitBayScreenHandler extends ScreenHandler {
	/** Slot positions in {@link SuitSlot} order. */
	public static final int[][] SLOTS = {{20, 28}, {20, 54}, {110, 54}, {110, 28}, {110, 80}, {20, 80}};

	public SuitBayScreenHandler(int syncId, PlayerInventory inv) {
		this(syncId, inv, new SimpleInventory(6));
	}

	private SuitBayScreenHandler(int syncId, PlayerInventory inv, Inventory suit) {
		super(ModScreenHandlers.SUIT_BAY, syncId);
		for (SuitSlot s : SuitSlot.VALUES) addSlot(new Slot(suit, s.ordinal(), SLOTS[s.ordinal()][0], SLOTS[s.ordinal()][1]) {
			@Override
			public boolean canInsert(ItemStack stack) {
				return stack.getItem() instanceof SuitPieceItem p && p.slot == s;
			}

			@Override
			public int getMaxItemCount() {
				return 1;
			}
		});
		MachineScreenHandler.addPlayerSlots(this::addSlot, inv, 146, 138);
	}

	public static void open(ServerPlayerEntity player) {
		player.openHandledScreen(new SimpleNamedScreenHandlerFactory((id, inv, p) -> new SuitBayScreenHandler(id, inv, new Worn(player)), Text.translatable("screen.orbitwright.suit_bay")));
	}

	@Override
	public ItemStack quickMove(PlayerEntity player, int index) {
		Slot slot = slots.get(index);
		if (!slot.hasStack()) return ItemStack.EMPTY;
		ItemStack stack = slot.getStack().copy(), before = stack.copy();
		if (index < 6) {
			if (!insertItem(stack, 6, slots.size(), true)) return ItemStack.EMPTY;
			slot.setStack(ItemStack.EMPTY);
			return before;
		}
		if (!(stack.getItem() instanceof SuitPieceItem p) || slots.get(p.slot.ordinal()).hasStack()) return ItemStack.EMPTY;
		slots.get(p.slot.ordinal()).setStack(stack);
		slot.setStack(ItemStack.EMPTY);
		return before;
	}

	@Override
	public boolean canUse(PlayerEntity player) {
		return player.isAlive();
	}

	/** Writes straight through to the worn suit. */
	private record Worn(ServerPlayerEntity player) implements Inventory {
		@Override
		public int size() {
			return 6;
		}

		@Override
		public boolean isEmpty() {
			return SuitLoadout.of(player).isEmpty();
		}

		@Override
		public ItemStack getStack(int slot) {
			return SuitLoadout.of(player).pieces().get(slot);
		}

		@Override
		public ItemStack removeStack(int slot, int amount) {
			return amount <= 0 ? ItemStack.EMPTY : removeStack(slot);
		}

		@Override
		public ItemStack removeStack(int slot) {
			ItemStack s = getStack(slot);
			if (!s.isEmpty()) SuitManager.setLoadout(player, SuitLoadout.of(player).with(SuitSlot.VALUES[slot], ItemStack.EMPTY));
			return s;
		}

		@Override
		public void setStack(int slot, ItemStack stack) {
			if (stack.isEmpty()) SuitManager.setLoadout(player, SuitLoadout.of(player).with(SuitSlot.VALUES[slot], ItemStack.EMPTY));
			else SuitManager.equip(player, SuitSlot.VALUES[slot], stack);
		}

		@Override
		public void markDirty() { }

		@Override
		public boolean canPlayerUse(PlayerEntity player) {
			return true;
		}

		@Override
		public void clear() {
			SuitManager.setLoadout(player, SuitLoadout.EMPTY);
		}
	}
}
