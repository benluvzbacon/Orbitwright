package dev.orbitwright.item;

import dev.orbitwright.block.entity.ForgeBlockEntity;
import net.minecraft.component.type.AttributeModifierSlot;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.item.Items;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;

import java.util.List;

/** Turns an anvil into a forge and scrap into armour. */
public class HammerItem extends Item {
	public HammerItem() {
		super(new Settings().maxDamage(512).attributeModifiers(AttributeModifiersComponent.builder()
				.add(EntityAttributes.GENERIC_ATTACK_DAMAGE, new EntityAttributeModifier(BASE_ATTACK_DAMAGE_MODIFIER_ID, 6, EntityAttributeModifier.Operation.ADD_VALUE), AttributeModifierSlot.MAINHAND)
				.add(EntityAttributes.GENERIC_ATTACK_SPEED, new EntityAttributeModifier(BASE_ATTACK_SPEED_MODIFIER_ID, -3, EntityAttributeModifier.Operation.ADD_VALUE), AttributeModifierSlot.MAINHAND).build()));
	}

	/** Sneaking with something in the hand never reaches the block itself. */
	@Override
	public ActionResult useOnBlock(ItemUsageContext ctx) {
		if (!(ctx.getWorld().getBlockEntity(ctx.getBlockPos()) instanceof ForgeBlockEntity f) || ctx.getPlayer() == null) return ActionResult.PASS;
		if (ctx.getPlayer() instanceof ServerPlayerEntity p) f.turn(p);
		return ActionResult.success(ctx.getWorld().isClient);
	}

	@Override
	public boolean postHit(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		return true;
	}

	@Override
	public void postDamageEntity(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		stack.damage(1, attacker, EquipmentSlot.MAINHAND);
	}

	@Override
	public boolean canRepair(ItemStack stack, ItemStack ingredient) {
		return ingredient.isOf(Items.IRON_INGOT) || super.canRepair(stack, ingredient);
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> lines, TooltipType type) {
		lines.add(Text.translatable("tooltip.orbitwright.hammer_1").formatted(Formatting.GRAY));
		lines.add(Text.translatable("tooltip.orbitwright.hammer_2").formatted(Formatting.GRAY));
	}
}
