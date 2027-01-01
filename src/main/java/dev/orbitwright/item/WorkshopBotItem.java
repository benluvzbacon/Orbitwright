package dev.orbitwright.item;

import dev.orbitwright.block.entity.RobotDockBlockEntity;
import dev.orbitwright.entity.WorkshopBotEntity;
import dev.orbitwright.registry.ModComponents;
import dev.orbitwright.registry.ModEntities;
import dev.orbitwright.registry.ModSounds;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Rarity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.List;

/** The workshop robot, folded up. */
public class WorkshopBotItem extends Item {
	public WorkshopBotItem() {
		super(new Settings().maxCount(1).fireproof().rarity(Rarity.RARE));
	}

	@Override
	public ActionResult useOnBlock(ItemUsageContext ctx) {
		PlayerEntity p = ctx.getPlayer();
		if (p == null) return ActionResult.FAIL;
		if (!(ctx.getWorld() instanceof ServerWorld w)) return ActionResult.SUCCESS;
		BlockPos b = ctx.getBlockPos();
		Vec3d at;
		float yaw = p.getYaw() + 180;
		if (w.getBlockEntity(b) instanceof RobotDockBlockEntity d) {
			at = d.parking();
			yaw = d.facing().asRotation();
		} else {
			at = w.getBlockState(b).getCollisionShape(w, b).isEmpty() ? b.toBottomCenterPos() : b.offset(ctx.getSide()).toBottomCenterPos();
			if (!w.isSpaceEmpty(ModEntities.WORKSHOP_BOT.getDimensions().getBoxAt(at))) {
				p.sendMessage(Text.translatable("message.orbitwright.bot_room").formatted(Formatting.RED), true);
				return ActionResult.FAIL;
			}
		}
		WorkshopBotEntity bot = new WorkshopBotEntity(w, p, at, yaw, ctx.getStack());
		w.spawnEntity(bot);
		w.playSound(null, at.x, at.y, at.z, ModSounds.BOT_PROUD, SoundCategory.NEUTRAL, .9f, 1);
		dev.orbitwright.space.Space.grant((net.minecraft.server.network.ServerPlayerEntity) p, "bot");
		ctx.getStack().decrementUnlessCreative(1, p);
		return ActionResult.SUCCESS;
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		if (stack.contains(ModComponents.ENERGY)) tooltip.add(Text.translatable("tooltip.orbitwright.workshop_bot_battery", stack.get(ModComponents.ENERGY) * 100 / WorkshopBotEntity.BATTERY).formatted(Formatting.AQUA));
		for (int i = 1; i <= 3; i++) tooltip.add(Text.translatable("tooltip.orbitwright.workshop_bot_" + i).formatted(Formatting.DARK_GRAY));
	}
}
