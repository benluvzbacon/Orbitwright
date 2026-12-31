package dev.orbitwright.item;

import dev.orbitwright.jim.Jim;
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

/** JIM listens to whoever carries one. Using it opens the list of stored suits. */
public class EarpieceItem extends Item {
	public EarpieceItem() {
		super(new Settings().maxCount(1).rarity(Rarity.RARE).fireproof());
	}

	@Override
	public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
		if (user instanceof ServerPlayerEntity p) {
			Jim.show(p);
			p.playSoundToPlayer(ModSounds.JIM_CHIME, SoundCategory.PLAYERS, .6f, 1f);
		}
		return TypedActionResult.success(user.getStackInHand(hand), false);
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		for (int i = 1; i <= 3; i++) tooltip.add(Text.translatable("tooltip.orbitwright.earpiece_" + i).formatted(i == 1 ? Formatting.GRAY : Formatting.DARK_GRAY));
	}
}
