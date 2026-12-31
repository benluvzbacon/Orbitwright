package dev.orbitwright.block;

import dev.orbitwright.energy.EnergyNetwork;
import dev.orbitwright.energy.EnergyNode;
import net.minecraft.block.*;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;

import java.util.Map;

/** Connects generators, storage and consumers. */
public class PowerCableBlock extends Block {
	public static final Map<Direction, BooleanProperty> SIDES = ConnectingBlock.FACING_PROPERTIES;
	private final VoxelShape[] shapes = new VoxelShape[64];

	public PowerCableBlock(Settings settings) {
		super(settings);
		BlockState s = getDefaultState();
		for (BooleanProperty p : SIDES.values()) s = s.with(p, false);
		setDefaultState(s);
		for (int m = 0; m < 64; m++) {
			VoxelShape v = createCuboidShape(5, 5, 5, 11, 11, 11);
			for (Direction d : Direction.values()) if ((m & 1 << d.getId()) != 0) v = VoxelShapes.union(v, switch (d) {
				case DOWN -> createCuboidShape(5.5, 0, 5.5, 10.5, 5, 10.5);
				case UP -> createCuboidShape(5.5, 11, 5.5, 10.5, 16, 10.5);
				case NORTH -> createCuboidShape(5.5, 5.5, 0, 10.5, 10.5, 5);
				case SOUTH -> createCuboidShape(5.5, 5.5, 11, 10.5, 10.5, 16);
				case WEST -> createCuboidShape(0, 5.5, 5.5, 5, 10.5, 10.5);
				case EAST -> createCuboidShape(11, 5.5, 5.5, 16, 10.5, 10.5);
			});
			shapes[m] = v;
		}
	}

	@Override
	protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
		builder.add(ConnectingBlock.NORTH, ConnectingBlock.EAST, ConnectingBlock.SOUTH, ConnectingBlock.WEST, ConnectingBlock.UP, ConnectingBlock.DOWN);
	}

	private boolean connects(WorldAccess world, BlockPos pos, Direction side) {
		BlockPos n = pos.offset(side);
		BlockState s = world.getBlockState(n);
		if (s.isOf(this) || s.getBlock() instanceof MachineBlock || s.getBlock() instanceof GantryBlock) return true;
		return world instanceof World w && s.hasBlockEntity() && EnergyNode.SIDED.find(w, n, side.getOpposite()) != null;
	}

	@Override
	public BlockState getPlacementState(ItemPlacementContext ctx) {
		BlockState s = getDefaultState();
		for (Direction d : Direction.values()) s = s.with(SIDES.get(d), connects(ctx.getWorld(), ctx.getBlockPos(), d));
		return s;
	}

	@Override
	protected BlockState getStateForNeighborUpdate(BlockState state, Direction direction, BlockState neighbor, WorldAccess world, BlockPos pos, BlockPos neighborPos) {
		return state.with(SIDES.get(direction), connects(world, pos, direction));
	}

	@Override
	protected void onBlockAdded(BlockState state, World world, BlockPos pos, BlockState old, boolean notify) {
		if (!old.isOf(this)) EnergyNetwork.changed();
	}

	@Override
	protected void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState now, boolean moved) {
		if (!now.isOf(this)) EnergyNetwork.changed();
		super.onStateReplaced(state, world, pos, now, moved);
	}

	@Override
	protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
		int m = 0;
		for (Direction d : Direction.values()) if (state.get(SIDES.get(d))) m |= 1 << d.getId();
		return shapes[m];
	}

	@Override
	protected boolean isTransparent(BlockState state, BlockView world, BlockPos pos) {
		return true;
	}
}
