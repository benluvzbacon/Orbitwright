package dev.orbitwright.suit;

import com.mojang.serialization.Codec;
import dev.orbitwright.item.SuitPieceItem;
import dev.orbitwright.registry.ModAttachments;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** The six worn components. Immutable list, so replacing it is what triggers saving and syncing. */
public record SuitLoadout(List<ItemStack> pieces) {
	public static final SuitLoadout EMPTY = new SuitLoadout(Collections.nCopies(6, ItemStack.EMPTY));
	public static final Codec<SuitLoadout> CODEC = ItemStack.OPTIONAL_CODEC.listOf().xmap(SuitLoadout::fix, SuitLoadout::pieces);
	public static final PacketCodec<RegistryByteBuf, SuitLoadout> PACKET_CODEC = ItemStack.OPTIONAL_LIST_PACKET_CODEC.xmap(SuitLoadout::fix, SuitLoadout::pieces);

	private static SuitLoadout fix(List<ItemStack> list) {
		List<ItemStack> l = new ArrayList<>(6);
		for (int i = 0; i < 6; i++) l.add(i < list.size() ? list.get(i) : ItemStack.EMPTY);
		return new SuitLoadout(Collections.unmodifiableList(l));
	}

	public static SuitLoadout of(PlayerEntity player) {
		return player.getAttachedOrElse(ModAttachments.LOADOUT, EMPTY);
	}

	public ItemStack get(SuitSlot slot) {
		return pieces.get(slot.ordinal());
	}

	@Nullable
	public SuitType type(SuitSlot slot) {
		return get(slot).getItem() instanceof SuitPieceItem p ? p.suit : null;
	}

	/** True when a component is worn and not wrecked. */
	public boolean works(SuitSlot slot) {
		ItemStack s = get(slot);
		return s.getItem() instanceof SuitPieceItem && !SuitPieceItem.isBroken(s);
	}

	public SuitLoadout with(SuitSlot slot, ItemStack stack) {
		List<ItemStack> l = new ArrayList<>(pieces);
		l.set(slot.ordinal(), stack);
		return new SuitLoadout(Collections.unmodifiableList(l));
	}

	/** Same stacks, new instance: forces a sync after stacks were changed in place. */
	public SuitLoadout copy() {
		List<ItemStack> l = new ArrayList<>(6);
		for (ItemStack s : pieces) l.add(s.copy());
		return new SuitLoadout(Collections.unmodifiableList(l));
	}

	public boolean isEmpty() {
		for (ItemStack s : pieces) if (!s.isEmpty()) return false;
		return true;
	}

	/** The suit that provides the systems: the chest decides, otherwise the most common one. */
	@Nullable
	public SuitType suit() {
		SuitType chest = type(SuitSlot.CHEST);
		if (chest != null) return chest;
		SuitType best = null;
		int n = 0;
		for (SuitSlot s : SuitSlot.VALUES) {
			SuitType t = type(s);
			if (t == null) continue;
			int c = 0;
			for (SuitSlot o : SuitSlot.VALUES) if (type(o) == t) c++;
			if (c > n) {
				n = c;
				best = t;
			}
		}
		return best;
	}

	public boolean isComplete(SuitType type) {
		for (SuitSlot s : SuitSlot.VALUES) if (type(s) != type) return false;
		return true;
	}

	/** Can this combination of parts fly: both boots, plus the ability itself. */
	public boolean canFly() {
		SuitType l = type(SuitSlot.LEFT_LEG), r = type(SuitSlot.RIGHT_LEG);
		return l != null && r != null && works(SuitSlot.LEFT_LEG) && works(SuitSlot.RIGHT_LEG) && l.has(Ability.FLIGHT) && r.has(Ability.FLIGHT);
	}

	public boolean canFire(boolean left) {
		SuitSlot s = left ? SuitSlot.LEFT_ARM : SuitSlot.RIGHT_ARM;
		SuitType t = type(s);
		return t != null && works(s) && t.has(Ability.PULSARS);
	}
}
