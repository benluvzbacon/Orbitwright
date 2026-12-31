package dev.orbitwright.item;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.Rarity;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

import java.util.List;

/** Tells its reader what to do next. Lost ones are cheap to replace, and the key opens the book without it. */
public class QuestBookItem extends Item {
	/** Set by the client. */
	public static Runnable open = () -> { };

	public QuestBookItem() {
		super(new Settings().maxCount(1).rarity(Rarity.UNCOMMON));
	}

	@Override
	public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
		if (world.isClient) open.run();
		return TypedActionResult.success(user.getStackInHand(hand), false);
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable("tooltip.orbitwright.quest_book").formatted(Formatting.GRAY));
	}
}
