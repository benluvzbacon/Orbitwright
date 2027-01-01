package dev.orbitwright.item;

import dev.orbitwright.block.BigMachineBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.registry.Registries;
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

/** Places a whole machine at once, or says how much room it needs. */
public class BigMachineItem extends BlockItem {
	private final BigMachineBlock block;

	public BigMachineItem(Block block, Settings settings) {
		super(block, settings);
		this.block = (BigMachineBlock) block;
	}

	@Override
	public ActionResult place(ItemPlacementContext ctx) {
		if (!ctx.canPlace()) return ActionResult.FAIL;
		World world = ctx.getWorld();
		PlayerEntity player = ctx.getPlayer();
		Direction facing = ctx.getHorizontalPlayerFacing().getOpposite();
		BlockPos controller = ctx.getBlockPos().offset(facing, block.plan.cz() + 1 - block.plan.d());        // the clicked spot becomes the front edge
		List<int[]> parts = block.parts();
		for (int[] p : parts) {
			BlockPos q = block.partPos(controller, facing, p[0], p[1], p[2]);
			if (world.isOutOfHeightLimit(q) || !world.getWorldBorder().contains(q) || !world.getBlockState(q).isReplaceable() || player != null && !player.canModifyAt(world, q)
					|| !world.getOtherEntities(null, new Box(q), e -> !e.isSpectator() && e.intersectionChecked).isEmpty()) {
				if (player != null && !world.isClient) player.sendMessage(Text.translatable("message.orbitwright.machine_space", block.plan.w(), block.plan.d(), block.plan.h()).formatted(Formatting.RED), true);
				return ActionResult.FAIL;
			}
		}
		if (!world.isClient) {
			BlockState base = block.getDefaultState().with(BigMachineBlock.FACING, facing);
			for (int[] p : parts) world.setBlockState(block.partPos(controller, facing, p[0], p[1], p[2]), base.with(BigMachineBlock.X, p[0]).with(BigMachineBlock.Y, p[1]).with(BigMachineBlock.Z, p[2]), Block.NOTIFY_ALL);
			world.playSound(null, controller, BlockSoundGroup.NETHERITE.getPlaceSound(), SoundCategory.BLOCKS, 1.4f, .6f);
		}
		ctx.getStack().decrementUnlessCreative(1, player);
		return ActionResult.success(world.isClient);
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable("tooltip.orbitwright." + Registries.ITEM.getId(this).getPath()).formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.orbitwright.machine_space", block.plan.w(), block.plan.d(), block.plan.h()).formatted(Formatting.DARK_AQUA));
		super.appendTooltip(stack, context, tooltip, type);
	}
}
