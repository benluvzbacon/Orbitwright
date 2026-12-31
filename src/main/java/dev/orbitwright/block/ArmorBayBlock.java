package dev.orbitwright.block;

import com.mojang.serialization.MapCodec;
import dev.orbitwright.block.entity.ArmorBayBlockEntity;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.Blocks;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.IntProperty;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import net.minecraft.world.WorldView;
import org.jetbrains.annotations.Nullable;

/** One display case of the hall of armor: three blocks tall, holds one suit. Cases side by side join into a wall. */
public class ArmorBayBlock extends MachineBlock {
	/** 0 is the base, which owns the machine. */
	public static final IntProperty PART = IntProperty.of("part", 0, 2);

	public ArmorBayBlock(Settings settings) {
		super(settings, VoxelShapes.fullCube(), ArmorBayBlockEntity::new);
		setDefaultState(getDefaultState().with(PART, 0));
	}

	@Override
	protected MapCodec<? extends BlockWithEntity> getCodec() {
		return createCodec(ArmorBayBlock::new);
	}

	@Override
	protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
		super.appendProperties(builder);
		builder.add(PART);
	}

	public static BlockPos base(BlockPos pos, BlockState state) {
		return pos.down(state.get(PART));
	}

	@Nullable
	@Override
	public BlockState getPlacementState(ItemPlacementContext ctx) {
		BlockPos pos = ctx.getBlockPos();
		if (pos.getY() > ctx.getWorld().getTopY() - 3) return null;
		for (int i = 1; i < 3; i++) if (!ctx.getWorld().getBlockState(pos.up(i)).canReplace(ctx)) return null;
		return super.getPlacementState(ctx);
	}

	@Override
	public void onPlaced(World world, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
		for (int i = 1; i < 3; i++) world.setBlockState(pos.up(i), state.with(PART, i), Block.NOTIFY_ALL);
		if (placer instanceof ServerPlayerEntity p && world.getBlockEntity(pos) instanceof ArmorBayBlockEntity b) b.claim(p);
		super.onPlaced(world, pos, state, placer, stack);
	}

	/** Any part missing takes the others along. */
	@Override
	protected BlockState getStateForNeighborUpdate(BlockState state, Direction direction, BlockState neighbor, WorldAccess world, BlockPos pos, BlockPos neighborPos) {
		int part = state.get(PART);
		if (direction == Direction.DOWN && part > 0 && !(neighbor.isOf(this) && neighbor.get(PART) == part - 1) || direction == Direction.UP && part < 2 && !(neighbor.isOf(this) && neighbor.get(PART) == part + 1)) return Blocks.AIR.getDefaultState();
		return super.getStateForNeighborUpdate(state, direction, neighbor, world, pos, neighborPos);
	}

	@Override
	protected boolean canPlaceAt(BlockState state, WorldView world, BlockPos pos) {
		return true;
	}

	/** The base carries the drop; in creative nothing is dropped, so it goes first and silently. */
	@Override
	public BlockState onBreak(World world, BlockPos pos, BlockState state, PlayerEntity player) {
		if (!world.isClient && player.isCreative() && state.get(PART) > 0) {
			BlockPos base = base(pos, state);
			if (world.getBlockState(base).isOf(this)) world.setBlockState(base, Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL | Block.SKIP_DROPS);
		}
		return super.onBreak(world, pos, state, player);
	}

	@Override
	protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
		if (!(world.getBlockEntity(base(pos, state)) instanceof ArmorBayBlockEntity b)) return ActionResult.PASS;
		if (player instanceof ServerPlayerEntity p) b.use(p);
		return ActionResult.success(world.isClient);
	}

	@Override
	protected void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
		if (!state.isOf(newState.getBlock()) && world.getBlockEntity(pos) instanceof ArmorBayBlockEntity b && world instanceof net.minecraft.server.world.ServerWorld w) dev.orbitwright.jim.SuitVault.get(w.getServer()).remove(b.place());
		super.onStateReplaced(state, world, pos, newState, moved);
	}

	@Override
	public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
		return state.get(PART) == 0 ? super.createBlockEntity(pos, state) : null;
	}

	@Nullable
	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(World world, BlockState state, BlockEntityType<T> type) {
		return state.get(PART) == 0 ? super.getTicker(world, state, type) : null;
	}

	@Override
	protected BlockRenderType getRenderType(BlockState state) {
		return BlockRenderType.ENTITYBLOCK_ANIMATED;
	}

	@Override
	protected VoxelShape getSidesShape(BlockState state, BlockView world, BlockPos pos) {
		return VoxelShapes.empty();
	}

	@Override
	protected VoxelShape getCameraCollisionShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
		return VoxelShapes.empty();
	}

	@Override
	protected int getComparatorOutput(BlockState state, World world, BlockPos pos) {
		return world.getBlockEntity(base(pos, state)) instanceof ArmorBayBlockEntity b ? b.signal() : 0;
	}

	@Override
	protected float getAmbientOcclusionLightLevel(BlockState state, BlockView world, BlockPos pos) {
		return 1;
	}

	@Override
	protected boolean isTransparent(BlockState state, BlockView world, BlockPos pos) {
		return true;
	}
}
