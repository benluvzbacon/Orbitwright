package dev.orbitwright.block;

import com.mojang.serialization.MapCodec;
import dev.orbitwright.block.entity.ChargingStationBlockEntity;
import dev.orbitwright.block.entity.HoloDisplayBlockEntity;
import dev.orbitwright.block.entity.MachineBlockEntity;
import dev.orbitwright.item.SuitPieceItem;
import dev.orbitwright.suit.SuitType;
import net.minecraft.block.*;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.DirectionProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.ActionResult;
import net.minecraft.util.ItemScatterer;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.function.BiFunction;

/** Single-block machine that faces the player who placed it. */
public class MachineBlock extends BlockWithEntity {
	public static final DirectionProperty FACING = Properties.HORIZONTAL_FACING;
	private final BiFunction<BlockPos, BlockState, ? extends MachineBlockEntity> factory;
	private final VoxelShape shape;
	@Nullable private final VoxelShape[] turned;

	public MachineBlock(Settings settings, VoxelShape shape, BiFunction<BlockPos, BlockState, ? extends MachineBlockEntity> factory) {
		super(settings);
		this.shape = shape;
		net.minecraft.util.math.Box b = shape.getBoundingBox();
		turned = Math.abs(b.minZ + b.maxZ - 1) < .01 && Math.abs(b.minX + b.maxX - 1) < .01 && shape.getBoundingBoxes().size() < 2 ? null : turn(shape);
		this.factory = factory;
		setDefaultState(getDefaultState().with(FACING, Direction.SOUTH));
	}

	@Override
	protected MapCodec<? extends BlockWithEntity> getCodec() {
		return createCodec(s -> new MachineBlock(s, shape, factory));
	}

	@Override
	protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	public BlockState getPlacementState(ItemPlacementContext ctx) {
		return getDefaultState().with(FACING, ctx.getHorizontalPlayerFacing().getOpposite());
	}

	@Override
	protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
		if (!(world.getBlockEntity(pos) instanceof MachineBlockEntity m)) return ActionResult.PASS;
		if (m instanceof ChargingStationBlockEntity c) {
			if (player instanceof ServerPlayerEntity sp && !c.interact(sp)) sp.sendMessage(net.minecraft.text.Text.translatable("message.orbitwright.station_empty"), true);
			return ActionResult.success(world.isClient);
		}
		if (m instanceof HoloDisplayBlockEntity h) {
			if (!world.isClient) {
				SuitType[] all = SuitType.values();
				h.show(player.getMainHandStack().getItem() instanceof SuitPieceItem p ? p.suit : all[Math.floorMod(h.suit().ordinal() + (player.isSneaking() ? -1 : 1), all.length)]);
			}
			return ActionResult.success(world.isClient);
		}
		if (!world.isClient) player.openHandledScreen(m);
		return ActionResult.success(world.isClient);
	}

	@Override
	protected void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
		if (!state.isOf(newState.getBlock()) && world.getBlockEntity(pos) instanceof MachineBlockEntity m && !world.isClient) {
			ItemScatterer.spawn(world, pos, m);
			m.dropExtras(world, pos);
			world.updateComparators(pos, this);
		}
		super.onStateReplaced(state, world, pos, newState, moved);
	}

	@Override
	public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
		return factory.apply(pos, state);
	}

	@Nullable
	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(World world, BlockState state, BlockEntityType<T> type) {
		return MachineBlockEntity::tick;
	}

	@Override
	protected BlockRenderType getRenderType(BlockState state) {
		return BlockRenderType.ENTITYBLOCK_ANIMATED;
	}

	@Override
	protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
		return turned == null ? shape : turned[state.get(FACING).getHorizontal()];
	}

	/** The shape is given for a machine that faces south. */
	private static VoxelShape[] turn(VoxelShape shape) {
		VoxelShape[] all = new VoxelShape[4];
		for (Direction d : Direction.Type.HORIZONTAL) {
			VoxelShape[] s = {net.minecraft.util.shape.VoxelShapes.empty()};
			shape.forEachBox((x0, y0, z0, x1, y1, z1) -> {
				double a = x0, b = z0, c = x1, e = z1;
				for (int i = 0; i < d.getHorizontal(); i++) {
					double x = 1 - e, z = a, u = 1 - b, v = c;
					a = x;
					b = z;
					c = u;
					e = v;
				}
				s[0] = net.minecraft.util.shape.VoxelShapes.union(s[0], net.minecraft.util.shape.VoxelShapes.cuboid(a, y0, b, c, y1, e));
			});
			all[d.getHorizontal()] = s[0];
		}
		return all;
	}

	@Override
	protected BlockState rotate(BlockState state, net.minecraft.util.BlockRotation rotation) {
		return state.with(FACING, rotation.rotate(state.get(FACING)));
	}

	@Override
	protected BlockState mirror(BlockState state, net.minecraft.util.BlockMirror mirror) {
		return state.rotate(mirror.getRotation(state.get(FACING)));
	}

	@Override
	protected boolean hasComparatorOutput(BlockState state) {
		return true;
	}

	@Override
	protected int getComparatorOutput(BlockState state, World world, BlockPos pos) {
		if (world.getBlockEntity(pos) instanceof HoloDisplayBlockEntity h) return h.signal();
		return world.getBlockEntity(pos) instanceof MachineBlockEntity m && m.capacity() > 0 ? m.stored() == 0 ? 0 : 1 + (int) (14L * m.stored() / m.capacity()) : ScreenHandler.calculateComparatorOutput(world.getBlockEntity(pos));
	}
}
