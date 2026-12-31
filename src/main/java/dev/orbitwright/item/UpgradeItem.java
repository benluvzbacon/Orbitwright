package dev.orbitwright.item;

import dev.orbitwright.suit.SuitUpgrades;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Rarity;

import java.util.List;

public class UpgradeItem extends Item {
	public final SuitUpgrades.Kind kind;

	public UpgradeItem(SuitUpgrades.Kind kind) {
		super(new Item.Settings().maxCount(16).rarity(Rarity.UNCOMMON));
		this.kind = kind;
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable("tooltip.orbitwright.upgrade_item." + kind.key()).formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.orbitwright.upgrade_hint").formatted(Formatting.DARK_GRAY));
	}
}
