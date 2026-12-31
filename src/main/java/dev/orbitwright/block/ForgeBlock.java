package dev.orbitwright.block;

import dev.orbitwright.block.entity.ForgeBlockEntity;
import dev.orbitwright.registry.ModBlocks;
import dev.orbitwright.registry.ModItems;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.ItemActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.block.ShapeContext;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

/** An anvil with a coal fire beside it: here the MK 1 is made, by hand. */
public class ForgeBlock extends MachineBlock {
	public ForgeBlock(Settings settings) {
		super(settings, VoxelShapes.union(Block.createCuboidShape(0, 0, 0, 16, 6, 16), Block.createCuboidShape(0, 6, 4.5, 16, ForgeBlockEntity.FACE, 11.5)), ForgeBlockEntity::new);
	}

	public static void init() {
		// any anvil will do: one blow with the hammer and it is ready for work
		UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
			BlockPos pos = hit.getBlockPos();
			if (hand != Hand.MAIN_HAND || player.isSpectator() || !player.getMainHandStack().isOf(ModItems.FORGING_HAMMER) || !world.getBlockState(pos).isIn(BlockTags.ANVIL)) return ActionResult.PASS;
			if (!player.getAbilities().allowModifyWorld || !world.canPlayerModifyAt(player, pos)) return ActionResult.PASS;
			if (!world.isClient) {
				world.setBlockState(pos, ModBlocks.FORGE_ANVIL.getDefaultState().with(FACING, player.getHorizontalFacing().getOpposite()), Block.NOTIFY_ALL);
				world.playSound(null, pos, SoundEvents.ITEM_FIRECHARGE_USE, SoundCategory.BLOCKS, .8f, .8f);
				if (world.getBlockEntity(pos) instanceof ForgeBlockEntity f) f.lit((ServerPlayerEntity) player);
				dev.orbitwright.quest.QuestEngine.happened((ServerPlayerEntity) player, "forge_lit");
			}
			return ActionResult.success(world.isClient);
		});
		// the hammer strikes, it does not break the anvil
		AttackBlockCallback.EVENT.register((player, world, hand, pos, side) -> {
			if (player.isSpectator() || !player.getMainHandStack().isOf(ModItems.FORGING_HAMMER) || !(world.getBlockEntity(pos) instanceof ForgeBlockEntity f)) return ActionResult.PASS;
			if (player instanceof ServerPlayerEntity p && p.raycast(p.getBlockInteractionRange() + 1, 1, false) instanceof BlockHitResult hit) f.strike(p, hit.getPos());
			return ActionResult.SUCCESS;
		});
	}

	@Override
	protected ItemActionResult onUseWithItem(ItemStack stack, BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand, BlockHitResult hit) {
		if (hand != Hand.MAIN_HAND || !(world.getBlockEntity(pos) instanceof ForgeBlockEntity f)) return ItemActionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
		if (player.getItemCooldownManager().isCoolingDown(ModItems.FORGING_HAMMER)) return ItemActionResult.CONSUME;
		if (player instanceof ServerPlayerEntity p) {
			f.use(p, stack.isOf(ModItems.FORGING_HAMMER), hit.getPos());
			if (stack.isOf(ModItems.FORGING_HAMMER)) dev.orbitwright.quest.QuestEngine.happened(p, "forge_lit");
		}
		return ItemActionResult.success(world.isClient);
	}

	@Override
	protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
		if (world.getBlockEntity(pos) instanceof ForgeBlockEntity f && player instanceof ServerPlayerEntity p && player.isSneaking()) f.turn(p);
		return ActionResult.success(world.isClient);
	}

	/** While there is something on the anvil, it can be aimed at. */
	@Override
	protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
		VoxelShape s = super.getOutlineShape(state, world, pos, context);
		return world.getBlockEntity(pos) instanceof ForgeBlockEntity f && f.loaded() ? VoxelShapes.union(s, Block.createCuboidShape(2, 9, 2, 14, f.top() * 16, 14)) : s;
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
		return super.getOutlineShape(state, world, pos, context);
	}

	@Override
	protected int getComparatorOutput(BlockState state, World world, BlockPos pos) {
		return world.getBlockEntity(pos) instanceof ForgeBlockEntity f && f.loaded() ? 1 + (int) (14 * f.progress()) : 0;
	}
}
