package dev.orbitwright.item;

import dev.orbitwright.config.OwConfig;
import dev.orbitwright.registry.ModComponents;
import dev.orbitwright.suit.*;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.Rarity;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

import java.util.List;

/** One component of a suit. Worn in the suit bay, not in the vanilla armour slots. */
public class SuitPieceItem extends Item {
	public final SuitType suit;
	public final SuitSlot slot;

	public SuitPieceItem(SuitType suit, SuitSlot slot) {
		super(new Item.Settings().maxDamage(suit.frame.durability()).fireproof()
				.rarity(suit.ordinal() < 2 ? Rarity.UNCOMMON : suit.ordinal() < 7 ? Rarity.RARE : Rarity.EPIC));
		this.suit = suit;
		this.slot = slot;
	}

	/** Wrecked pieces stay in place but stop working until they are repaired. */
	public static boolean isBroken(ItemStack stack) {
		return stack.isDamageable() && stack.getDamage() >= stack.getMaxDamage() - 1;
	}

	/** The chest carries the reactor. MK 42 sections each have a small cell of their own. */
	public static int capacity(ItemStack stack) {
		if (!(stack.getItem() instanceof SuitPieceItem p)) return 0;
		double base = p.slot == SuitSlot.CHEST ? p.suit.reactor.capacity() * (1 + .25 * upgrades(stack).reactor()) : p.suit == SuitType.MK_42 ? 8_000 : 0;
		return (int) (base * OwConfig.get().reactorCapacity);
	}

	public static int energy(ItemStack stack) {
		return Math.min(stack.getOrDefault(ModComponents.ENERGY, 0), Math.max(0, capacity(stack)));
	}

	/** Adds up to {@code amount}; returns what was accepted. */
	public static int charge(ItemStack stack, int amount) {
		int have = energy(stack), add = Math.min(Math.max(0, amount), capacity(stack) - have);
		if (add > 0) stack.set(ModComponents.ENERGY, have + add);
		return Math.max(0, add);
	}

	/** Takes up to {@code amount}; returns what was taken. */
	public static int drain(ItemStack stack, int amount) {
		int have = energy(stack), take = Math.min(Math.max(0, amount), have);
		if (take > 0) stack.set(ModComponents.ENERGY, have - take);
		return take;
	}

	public static SuitUpgrades upgrades(ItemStack stack) {
		return stack.getOrDefault(ModComponents.UPGRADES, SuitUpgrades.NONE);
	}

	@Override
	public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
		ItemStack stack = user.getStackInHand(hand);
		if (user instanceof ServerPlayerEntity player) {
			ItemStack old = SuitManager.equip(player, slot, stack.copy());
			user.setStackInHand(hand, old);
			return TypedActionResult.success(old, false);
		}
		return TypedActionResult.success(stack, world.isClient);
	}

	@Override
	public Text getName(ItemStack stack) {
		return Text.translatable("item.orbitwright.suit_piece", suit.title(), slot.title());
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable("tooltip.orbitwright.armor", suit.armor(slot)).formatted(Formatting.BLUE));
		int cap = capacity(stack);
		if (cap > 0) tooltip.add(Text.translatable("tooltip.orbitwright.energy", String.format("%,d", energy(stack)), String.format("%,d", cap)).formatted(Formatting.AQUA));
		if (slot == SuitSlot.CHEST) {
			SuitUpgrades up = upgrades(stack);
			for (SuitUpgrades.Kind k : SuitUpgrades.Kind.values()) if (up.get(k) > 0) tooltip.add(Text.translatable("tooltip.orbitwright.upgrade." + k.key(), up.get(k)).formatted(Formatting.GOLD));
			tooltip.add(Text.translatable("tooltip.orbitwright.special", Text.translatable(suit.special().key())).formatted(Formatting.GRAY));
		}
		if (isBroken(stack)) tooltip.add(Text.translatable("tooltip.orbitwright.broken").formatted(Formatting.RED));
		else tooltip.add(Text.translatable("tooltip.orbitwright.equip").formatted(Formatting.DARK_GRAY));
	}

	@Override
	public boolean isItemBarVisible(ItemStack stack) {
		return capacity(stack) > 0 && stack.contains(ModComponents.ENERGY) || super.isItemBarVisible(stack);
	}

	@Override
	public int getItemBarStep(ItemStack stack) {
		int cap = capacity(stack);
		return cap > 0 && !stack.isDamaged() ? Math.round(13f * energy(stack) / cap) : super.getItemBarStep(stack);
	}

	@Override
	public int getItemBarColor(ItemStack stack) {
		return capacity(stack) > 0 && !stack.isDamaged() ? 0x4FD8FF : super.getItemBarColor(stack);
	}
}
