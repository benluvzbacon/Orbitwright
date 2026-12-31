package dev.orbitwright.block;

import com.mojang.serialization.MapCodec;
import dev.orbitwright.block.entity.SuitcaseBlockEntity;
import dev.orbitwright.cinema.Deployments;
import dev.orbitwright.registry.ModSounds;
import net.minecraft.block.Block;
import net.minecraft.block.BlockEntityProvider;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.DirectionProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.ActionResult;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldView;
import org.jetbrains.annotations.Nullable;

/** The MK 5 standing on the ground as a briefcase. Use it to suit up, sneak and use it to pick it up. */
public class SuitcaseBlock extends BlockWithEntity implements BlockEntityProvider {
	public static final MapCodec<SuitcaseBlock> CODEC = createCodec(SuitcaseBlock::new);
	public static final DirectionProperty FACING = Properties.HORIZONTAL_FACING;
	private static final VoxelShape ACROSS = createCuboidShape(1, 0, 5.5, 15, 12, 10.5), ALONG = createCuboidShape(5.5, 0, 1, 10.5, 12, 15);

	public SuitcaseBlock(Settings settings) {
		super(settings);
		setDefaultState(getDefaultState().with(FACING, Direction.SOUTH));
	}

	@Override
	protected MapCodec<? extends BlockWithEntity> getCodec() {
		return CODEC;
	}

	@Override
	protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	public BlockState getPlacementState(ItemPlacementContext ctx) {
		BlockState s = getDefaultState().with(FACING, ctx.getHorizontalPlayerFacing().getOpposite());
		return canPlaceAt(s, ctx.getWorld(), ctx.getBlockPos()) ? s : null;
	}

	@Override
	protected boolean canPlaceAt(BlockState state, WorldView world, BlockPos pos) {
		return Block.sideCoversSmallSquare(world, pos.down(), Direction.UP);
	}

	@Override
	protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
		if (!(world.getBlockEntity(pos) instanceof SuitcaseBlockEntity be)) return ActionResult.PASS;
		if (player instanceof ServerPlayerEntity p) {
			if (p.isSneaking()) {
				ItemStack stack = be.asItem();
				be.take();
				world.removeBlock(pos, false);
				world.playSound(null, pos, ModSounds.CASE_SET, SoundCategory.BLOCKS, .7f, 1.3f);
				if (p.getMainHandStack().isEmpty()) p.setStackInHand(net.minecraft.util.Hand.MAIN_HAND, stack);
				else p.getInventory().offerOrDrop(stack);
			} else Deployments.suitcase(p, be);
		}
		return ActionResult.success(world.isClient);
	}

	/** Creative players destroy blocks without drops; a packed suit is never thrown away like that. */
	@Override
	public BlockState onBreak(World world, BlockPos pos, BlockState state, PlayerEntity player) {
		if (!world.isClient && player.isCreative() && world.getBlockEntity(pos) instanceof SuitcaseBlockEntity be && be.isPacked()) dropStack(world, pos, be.asItem());
		return super.onBreak(world, pos, state, player);
	}

	@Override
	public ItemStack getPickStack(WorldView world, BlockPos pos, BlockState state) {
		return world.getBlockEntity(pos) instanceof SuitcaseBlockEntity be ? be.asItem() : super.getPickStack(world, pos, state);
	}

	@Nullable
	@Override
	public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
		return new SuitcaseBlockEntity(pos, state);
	}

	@Override
	protected BlockRenderType getRenderType(BlockState state) {
		return BlockRenderType.ENTITYBLOCK_ANIMATED;
	}

	@Override
	protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
		return state.get(FACING).getAxis() == Direction.Axis.Z ? ACROSS : ALONG;
	}

	@Override
	protected BlockState rotate(BlockState state, BlockRotation rotation) {
		return state.with(FACING, rotation.rotate(state.get(FACING)));
	}

	@Override
	protected BlockState mirror(BlockState state, BlockMirror mirror) {
		return state.rotate(mirror.getRotation(state.get(FACING)));
	}
}
