package dev.orbitwright.item;

import dev.orbitwright.cinema.Deployments;
import dev.orbitwright.registry.ModBlocks;
import dev.orbitwright.registry.ModComponents;
import dev.orbitwright.registry.ModItems;
import dev.orbitwright.suit.SuitLoadout;
import dev.orbitwright.suit.SuitSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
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

/** The MK 5 folded into a briefcase. Put it on the ground, or use it in the air to suit up straight out of the hand. */
public class SuitcaseItem extends BlockItem {
	public SuitcaseItem() {
		super(ModBlocks.SUITCASE, new Item.Settings().maxCount(1).fireproof().rarity(Rarity.RARE));
	}

	public static ItemStack pack(SuitLoadout loadout) {
		return pack(loadout.pieces());
	}

	public static ItemStack pack(List<ItemStack> pieces) {
		ItemStack stack = new ItemStack(ModItems.SUITCASE);
		stack.set(ModComponents.PACKED, pieces.stream().map(ItemStack::copy).toList());
		return stack;
	}

	@Override
	public String getTranslationKey() {
		return getOrCreateTranslationKey();
	}

	@Override
	public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
		ItemStack stack = user.getStackInHand(hand);
		List<ItemStack> packed = stack.get(ModComponents.PACKED);
		if (!(user instanceof ServerPlayerEntity player)) return TypedActionResult.success(stack, false);
		if (packed == null || packed.size() != 6) {
			player.sendMessage(Text.translatable("message.orbitwright.suitcase_empty"), true);
			return TypedActionResult.fail(stack);
		}
		if (!SuitLoadout.of(player).isEmpty()) {
			player.sendMessage(Text.translatable("message.orbitwright.already_suited"), true);
			return TypedActionResult.fail(stack);
		}
		if (!Deployments.canStart(player)) return TypedActionResult.fail(stack);
		user.setStackInHand(hand, ItemStack.EMPTY);
		Deployments.fromHand(player, packed);
		return TypedActionResult.success(ItemStack.EMPTY, false);
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		List<ItemStack> packed = stack.get(ModComponents.PACKED);
		if (packed != null && packed.size() == 6) {
			ItemStack chest = packed.get(SuitSlot.CHEST.ordinal());
			tooltip.add(Text.translatable("tooltip.orbitwright.energy", String.format("%,d", SuitPieceItem.energy(chest)), String.format("%,d", SuitPieceItem.capacity(chest))).formatted(Formatting.AQUA));
		}
		tooltip.add(Text.translatable("tooltip.orbitwright.suitcase").formatted(Formatting.DARK_GRAY));
		tooltip.add(Text.translatable("tooltip.orbitwright.suitcase_air").formatted(Formatting.DARK_GRAY));
	}
}
