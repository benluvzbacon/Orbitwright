package dev.orbitwright.item;

import dev.orbitwright.orbital.Orbital;
import dev.orbitwright.registry.ModSounds;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.Rarity;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

import java.util.List;

/** Handheld link to the satellite that carries the Mammoth. */
public class UplinkItem extends Item {
	public UplinkItem() {
		super(new Settings().maxCount(1).rarity(Rarity.EPIC).fireproof());
	}

	@Override
	public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
		ItemStack stack = user.getStackInHand(hand);
		if (user instanceof ServerPlayerEntity p) {
			Orbital.link(p, stack);
			Orbital.show(p, null);
			world.playSound(null, p.getBlockPos(), ModSounds.HUD_BOOT, SoundCategory.PLAYERS, .7f, .9f);
		}
		return TypedActionResult.success(stack, world.isClient);
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable("tooltip.orbitwright.uplink").formatted(Formatting.DARK_GRAY));
		tooltip.add(Text.translatable("tooltip.orbitwright.uplink_2").formatted(Formatting.DARK_GRAY));
	}
}
