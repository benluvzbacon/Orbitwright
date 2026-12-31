package dev.orbitwright.item;

import dev.orbitwright.block.GantryBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;

import java.util.List;

/** Places the whole 5 x 5 x 3 structure at once, or explains why it does not fit. */
public class GantryItem extends BlockItem {
	public GantryItem(Block block, Settings settings) {
		super(block, settings);
	}

	@Override
	public ActionResult place(ItemPlacementContext ctx) {
		if (!ctx.canPlace()) return ActionResult.FAIL;
		World world = ctx.getWorld();
		PlayerEntity player = ctx.getPlayer();
		Direction facing = ctx.getHorizontalPlayerFacing().getOpposite();
		BlockPos controller = ctx.getBlockPos().offset(facing, -1);        // the clicked spot becomes the front edge
		for (int[] p : GantryBlock.parts()) {
			BlockPos q = GantryBlock.partPos(controller, facing, p[0], p[1], p[2]);
			if (world.isOutOfHeightLimit(q) || !world.getWorldBorder().contains(q) || !world.getBlockState(q).isReplaceable() || player != null && !player.canModifyAt(world, q)
					|| !world.getOtherEntities(null, new Box(q), e -> !e.isSpectator() && e.intersectionChecked).isEmpty()) {
				if (player != null && !world.isClient) player.sendMessage(Text.translatable("message.orbitwright.gantry_space").formatted(Formatting.RED), true);
				return ActionResult.FAIL;
			}
		}
		if (!world.isClient) {
			BlockState base = getBlock().getDefaultState().with(GantryBlock.FACING, facing);
			for (int[] p : GantryBlock.parts()) world.setBlockState(GantryBlock.partPos(controller, facing, p[0], p[1], p[2]), base.with(GantryBlock.X, p[0]).with(GantryBlock.Y, p[1]).with(GantryBlock.Z, p[2]), Block.NOTIFY_ALL);
			world.playSound(null, controller, BlockSoundGroup.NETHERITE.getPlaceSound(), SoundCategory.BLOCKS, 1.2f, .7f);
		}
		ctx.getStack().decrementUnlessCreative(1, player);
		return ActionResult.success(world.isClient);
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable("tooltip.orbitwright.gantry").formatted(Formatting.GRAY));
		super.appendTooltip(stack, context, tooltip, type);
	}
}
