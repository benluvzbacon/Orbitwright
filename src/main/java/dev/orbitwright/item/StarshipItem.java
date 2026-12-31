package dev.orbitwright.item;

import dev.orbitwright.entity.StarshipEntity;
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
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** The lunar shuttle, packed up. It is set down across the view, so that one stands next to the cockpit. */
public class StarshipItem extends Item {
	public StarshipItem() {
		super(new Settings().maxCount(1).fireproof().rarity(Rarity.EPIC));
	}

	@Override
	public ActionResult useOnBlock(ItemUsageContext ctx) {
		PlayerEntity p = ctx.getPlayer();
		if (p == null) return ActionResult.FAIL;
		if (!(ctx.getWorld() instanceof ServerWorld w)) return ActionResult.SUCCESS;
		Vec3d ahead = Vec3d.fromPolar(0, p.getYaw()), at = place(w, p, ctx.getHitPos(), ahead);
		if (at == null) {
			p.sendMessage(Text.translatable("message.orbitwright.ship_room").formatted(Formatting.RED), true);
			return ActionResult.FAIL;
		}
		w.spawnEntity(new StarshipEntity(w, at, p.getYaw() + 90, p));
		w.playSound(null, at.x, at.y, at.z, ModSounds.SHIP_LAND, SoundCategory.PLAYERS, 1.2f, 1);
		ctx.getStack().decrementUnlessCreative(1, p);
		return ActionResult.SUCCESS;
	}

	@Nullable
	private static Vec3d place(World w, PlayerEntity p, Vec3d hit, Vec3d ahead) {
		double far = Math.max(6, hit.subtract(p.getPos()).dotProduct(ahead) + 2.5);
		Vec3d at = p.getPos().add(ahead.multiply(far));
		for (double y = 2; y >= -3; y -= .5) {
			Vec3d q = new Vec3d(at.x, Math.floor(hit.y * 2 + .01) / 2 + y, at.z);
			Box stand = ModEntities.STARSHIP.getDimensions().getBoxAt(q);
			if (!w.isSpaceEmpty(null, stand.contract(.01)) || w.isSpaceEmpty(null, stand.offset(0, -.3, 0))) continue;
			if (!w.isSpaceEmpty(null, new Box(q.x - 3.8, q.y + 1.1, q.z - 3.8, q.x + 3.8, q.y + 3.9, q.z + 3.8)) || !w.getWorldBorder().contains(stand)) return null;
			Vec3d nose = Vec3d.fromPolar(0, p.getYaw() + 90);                // the beak and the tail reach further
			for (double k : new double[]{-5.5, -4.5, 4.5, 5.5, 6.6}) if (!w.isSpaceEmpty(null, Box.of(q.add(nose.multiply(k)).add(0, 2.2, 0), 1.4, 1.6, 1.4))) return null;
			return q;
		}
		return null;
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		for (int i = 1; i <= 3; i++) tooltip.add(Text.translatable("tooltip.orbitwright.starship_" + i).formatted(i == 2 ? Formatting.AQUA : Formatting.DARK_GRAY));
	}
}
