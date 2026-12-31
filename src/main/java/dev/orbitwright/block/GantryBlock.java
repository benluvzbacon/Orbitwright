package dev.orbitwright.block;

import com.mojang.serialization.MapCodec;
import dev.orbitwright.block.entity.GantryBlockEntity;
import dev.orbitwright.block.entity.MachineBlockEntity;
import dev.orbitwright.registry.ModBlockEntities;
import net.minecraft.block.*;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.DirectionProperty;
import net.minecraft.state.property.IntProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.ActionResult;
import net.minecraft.util.ItemScatterer;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** One block of the 5 x 5 x 3 gantry. X/Y/Z tell which part it is; the platform centre (2,0,1) is the controller. */
public class GantryBlock extends BlockWithEntity {
	public static final MapCodec<GantryBlock> CODEC = createCodec(GantryBlock::new);
	public static final DirectionProperty FACING = Properties.HORIZONTAL_FACING;
	public static final IntProperty X = IntProperty.of("x", 0, 4), Y = IntProperty.of("y", 0, 4), Z = IntProperty.of("z", 0, 2);
	private static final ThreadLocal<Boolean> DISMANTLING = ThreadLocal.withInitial(() -> false);
	private static final Map<Integer, VoxelShape> SHAPES = new HashMap<>();

	public GantryBlock(Settings settings) {
		super(settings);
		setDefaultState(getDefaultState().with(FACING, Direction.SOUTH).with(X, 2).with(Y, 0).with(Z, 1));
	}

	@Override
	protected MapCodec<? extends BlockWithEntity> getCodec() {
		return CODEC;
	}

	@Override
	protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
		builder.add(FACING, X, Y, Z);
	}

	/** Which cells of the 5x5x3 box are solid. The working space around the platform stays open so players can step in. */
	public static boolean isPart(int x, int y, int z) {
		if (y == 0 || y == 4) return true;
		if (z == 2) return y == 1 && x == 4;                         // control console
		if (x == 0 || x == 4) return true;                           // towers
		return z == 0 && (x == 2 || y == 1);                         // power trunk and lockers
	}

	/** World direction of the gantry's right-hand side, seen from the front. */
	public static Direction right(BlockState state) {
		return state.get(FACING).rotateYCounterclockwise();
	}

	public static BlockPos partPos(BlockPos controller, Direction facing, int x, int y, int z) {
		return controller.offset(facing.rotateYCounterclockwise(), x - 2).up(y).offset(facing, z - 1);
	}

	public static BlockPos controllerPos(BlockPos part, BlockState state) {
		Direction f = state.get(FACING);
		return part.offset(f.rotateYCounterclockwise(), 2 - state.get(X)).down(state.get(Y)).offset(f, 1 - state.get(Z));
	}

	public static List<int[]> parts() {
		List<int[]> l = new ArrayList<>();
		for (int y = 0; y < 5; y++) for (int z = 0; z < 3; z++) for (int x = 0; x < 5; x++) if (isPart(x, y, z)) l.add(new int[]{x, y, z});
		return l;
	}

	private static boolean isController(BlockState s) {
		return s.get(X) == 2 && s.get(Y) == 0 && s.get(Z) == 1;
	}

	@Nullable
	public static GantryBlockEntity controller(BlockView world, BlockPos pos, BlockState state) {
		return state.getBlock() instanceof GantryBlock && world.getBlockEntity(controllerPos(pos, state)) instanceof GantryBlockEntity g ? g : null;
	}

	@Override
	protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
		GantryBlockEntity g = controller(world, pos, state);
		if (g == null) return ActionResult.PASS;
		if (!world.isClient) player.openHandledScreen(g);
		return ActionResult.success(world.isClient);
	}

	@Override
	protected void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
		if (!state.isOf(newState.getBlock())) {
			if (isController(state) && world.getBlockEntity(pos) instanceof GantryBlockEntity g && !world.isClient) {
				ItemScatterer.spawn(world, pos.up(), g);
				g.dropExtras(world, pos);
			}
			if (!DISMANTLING.get() && !world.isClient) {
				DISMANTLING.set(true);
				try {
					BlockPos c = controllerPos(pos, state);
					for (int[] p : parts()) {
						BlockPos q = partPos(c, state.get(FACING), p[0], p[1], p[2]);
						BlockState s = world.getBlockState(q);
						if (!q.equals(pos) && s.isOf(this) && controllerPos(q, s).equals(c)) world.setBlockState(q, Blocks.AIR.getDefaultState(), NOTIFY_LISTENERS | FORCE_STATE | SKIP_DROPS);
					}
				} finally {
					DISMANTLING.set(false);
				}
			}
		}
		super.onStateReplaced(state, world, pos, newState, moved);
	}

	@Nullable
	@Override
	public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
		return isController(state) ? new GantryBlockEntity(pos, state) : null;
	}

	@Nullable
	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(World world, BlockState state, BlockEntityType<T> type) {
		return type == ModBlockEntities.GANTRY ? MachineBlockEntity::tick : null;
	}

	@Override
	protected BlockRenderType getRenderType(BlockState state) {
		return BlockRenderType.ENTITYBLOCK_ANIMATED;
	}

	@Override
	protected boolean isTransparent(BlockState state, BlockView world, BlockPos pos) {
		return true;
	}

	@Override
	protected float getAmbientOcclusionLightLevel(BlockState state, BlockView world, BlockPos pos) {
		return 1f;
	}

	@Override
	protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
		int key = state.get(X) | state.get(Y) << 3 | state.get(Z) << 6 | state.get(FACING).getHorizontal() << 8;
		synchronized (SHAPES) {
			return SHAPES.computeIfAbsent(key, k -> shape(state));
		}
	}

	/** Cameras may look in from between the towers. */
	@Override
	protected VoxelShape getCameraCollisionShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
		return VoxelShapes.empty();
	}

	/** Boxes in the sculpted model's own space (pixels, controller centre = 0), cut to this block and turned. */
	private static final double[][] BOXES = {
			{-40, 0, -24, 40, 5.6, 24}, {-19, 5.6, -19, 19, 7.4, 19}, {31, 5, -20, 40, 18, 2}, {-40, 5, -20, -31, 18, 2}, {33, 18, -19, 40, 64, -3}, {-40, 18, -19, -33, 64, -3},
			{30, 64, -20, 40, 72, 14}, {-40, 64, -20, -30, 72, 14}, {-40, 70, -20, 40, 79, -12}, {-40, 70, 8, 40, 77, 14}, {-34, 70, -12, 34, 73, 8},
			{12, 5.5, -23, 31, 27, -18}, {-31, 5.5, -23, -12, 27, -18}, {-11, 5.5, -23, 11, 71, -19}, {26, 5.5, 13, 39, 22, 23}, {-39, 5.5, 10, -25, 15, 22}};

	private static VoxelShape shape(BlockState s) {
		double ox = (s.get(X) - 2) * 16 - 8, oy = s.get(Y) * 16, oz = (s.get(Z) - 1) * 16 - 8;
		VoxelShape out = VoxelShapes.empty();
		for (double[] b : BOXES) {
			double x0 = Math.max(0, b[0] - ox), y0 = Math.max(0, b[1] - oy), z0 = Math.max(0, b[2] - oz), x1 = Math.min(16, b[3] - ox), y1 = Math.min(16, b[4] - oy), z1 = Math.min(16, b[5] - oz);
			if (x1 - x0 < .5 || y1 - y0 < .3 || z1 - z0 < .5) continue;
			out = VoxelShapes.union(out, switch (s.get(FACING)) {
				case SOUTH -> createCuboidShape(x0, y0, z0, x1, y1, z1);
				case NORTH -> createCuboidShape(16 - x1, y0, 16 - z1, 16 - x0, y1, 16 - z0);
				case WEST -> createCuboidShape(16 - z1, y0, x0, 16 - z0, y1, x1);
				default -> createCuboidShape(z0, y0, 16 - x1, z1, y1, 16 - x0);
			});
		}
		return out.isEmpty() ? createCuboidShape(6, 6, 6, 10, 10, 10) : out;
	}
}
