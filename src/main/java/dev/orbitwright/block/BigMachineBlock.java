package dev.orbitwright.block;

import com.mojang.serialization.MapCodec;
import dev.orbitwright.block.entity.MachineBlockEntity;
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
import java.util.function.BiFunction;

/** One block of a machine that fills many. X, Y and Z tell which part it is; the part at the plan's (cx, 0, cz) runs the machine. */
public class BigMachineBlock extends BlockWithEntity {
	/** Size in blocks, place of the controller, and solid boxes in pixels: centre of the controller's floor is zero, +z is the front. */
	public record Plan(int w, int h, int d, int cx, int cz, double[]... boxes) {
		boolean solid(int x, int y, int z) {
			double ox = (x - cx) * 16 - 8, oy = y * 16, oz = (z - cz) * 16 - 8;
			for (double[] b : boxes) if (Math.min(b[3], ox + 16) - Math.max(b[0], ox) >= 1 && Math.min(b[4], oy + 16) - Math.max(b[1], oy) >= 1 && Math.min(b[5], oz + 16) - Math.max(b[2], oz) >= 1) return true;
			return false;
		}
	}

	public static final Plan FORGE = new Plan(7, 6, 5, 3, 2,
			new double[]{-56, 0, -40, 56, 6, 40}, new double[]{-17, 6, -17, 17, 14, 17}, new double[]{-13, 14, -13, 13, 60, 13}, new double[]{-16, 60, -16, 16, 92, 16},
			new double[]{40, 6, -38, 56, 84, -22}, new double[]{-56, 6, -38, -40, 84, -22}, new double[]{42, 6, 24, 56, 30, 38}, new double[]{-56, 6, 24, -42, 30, 38},
			new double[]{46, 30, 26, 56, 84, 36}, new double[]{-56, 30, 26, -46, 84, 36},
			new double[]{26, 26, -24, 56, 31, 24}, new double[]{-56, 26, -24, -26, 31, 24}, new double[]{-56, 82, -38, 56, 94, -22}, new double[]{-56, 82, 24, 56, 92, 36}, new double[]{-22, 6, -40, 22, 82, -28},
			new double[]{14, 6, 27, 34, 20, 38});
	public static final Plan STABILIZER = new Plan(3, 4, 3, 1, 1,
			new double[]{-24, 0, -24, 24, 7, 24}, new double[]{-10, 7, -10, 10, 20, 10}, new double[]{-5, 20, -5, 5, 46, 5}, new double[]{-22, 7, -22, -13, 52, -13}, new double[]{13, 7, -22, 22, 52, -13}, new double[]{-22, 7, 13, -13, 52, 22},
			new double[]{13, 7, 13, 22, 52, 22}, new double[]{-9, 46, -9, 9, 64, 9}, new double[]{-7, 7, 14, 7, 20, 23});
	public static final Plan BREAKER = new Plan(5, 5, 5, 2, 2,
			new double[]{-40, 0, -40, 40, 8, 40}, new double[]{-22, 8, -22, 22, 24, 22}, new double[]{-12, 24, -12, 12, 80, 12}, new double[]{-38, 8, -38, -22, 44, -22}, new double[]{22, 8, -38, 38, 44, -22}, new double[]{-38, 8, 22, -22, 44, 38},
			new double[]{22, 8, 22, 38, 44, 38}, new double[]{-9, 8, 26, 9, 22, 39});

	public static final DirectionProperty FACING = Properties.HORIZONTAL_FACING;
	public static final IntProperty X = IntProperty.of("x", 0, 6), Y = IntProperty.of("y", 0, 5), Z = IntProperty.of("z", 0, 4);
	private static final ThreadLocal<Boolean> DISMANTLING = ThreadLocal.withInitial(() -> false);
	public final Plan plan;
	private final BiFunction<BlockPos, BlockState, ? extends MachineBlockEntity> factory;
	private final Map<Integer, VoxelShape> shapes = new HashMap<>();

	public BigMachineBlock(Settings settings, Plan plan, BiFunction<BlockPos, BlockState, ? extends MachineBlockEntity> factory) {
		super(settings);
		this.plan = plan;
		this.factory = factory;
		setDefaultState(getDefaultState().with(FACING, Direction.SOUTH).with(X, plan.cx).with(Y, 0).with(Z, plan.cz));
	}

	@Override
	protected MapCodec<? extends BlockWithEntity> getCodec() {
		return createCodec(s -> new BigMachineBlock(s, plan, factory));
	}

	@Override
	protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
		builder.add(FACING, X, Y, Z);
	}

	public BlockPos partPos(BlockPos controller, Direction facing, int x, int y, int z) {
		return controller.offset(facing.rotateYCounterclockwise(), x - plan.cx).up(y).offset(facing, z - plan.cz);
	}

	public BlockPos controllerPos(BlockPos part, BlockState state) {
		Direction f = state.get(FACING);
		return part.offset(f.rotateYCounterclockwise(), plan.cx - state.get(X)).down(state.get(Y)).offset(f, plan.cz - state.get(Z));
	}

	/** All blocks the machine consists of; the free space between its supports is left open. */
	public List<int[]> parts() {
		List<int[]> l = new ArrayList<>();
		for (int y = 0; y < plan.h; y++) for (int z = 0; z < plan.d; z++) for (int x = 0; x < plan.w; x++) if (plan.solid(x, y, z)) l.add(new int[]{x, y, z});
		return l;
	}

	private boolean isController(BlockState s) {
		return s.get(X) == plan.cx && s.get(Y) == 0 && s.get(Z) == plan.cz;
	}

	@Nullable
	public static MachineBlockEntity controller(BlockView world, BlockPos pos, BlockState state) {
		return state.getBlock() instanceof BigMachineBlock b && world.getBlockEntity(b.controllerPos(pos, state)) instanceof MachineBlockEntity m ? m : null;
	}

	@Override
	protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
		MachineBlockEntity m = controller(world, pos, state);
		if (m == null) return ActionResult.PASS;
		if (!world.isClient) player.openHandledScreen(m);
		return ActionResult.success(world.isClient);
	}

	@Override
	protected void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
		if (!state.isOf(newState.getBlock())) {
			if (isController(state) && world.getBlockEntity(pos) instanceof MachineBlockEntity m && !world.isClient) {
				ItemScatterer.spawn(world, pos.up(), m);
				m.dropExtras(world, pos);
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
		return isController(state) ? factory.apply(pos, state) : null;
	}

	@Nullable
	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(World world, BlockState state, BlockEntityType<T> type) {
		return isController(state) ? MachineBlockEntity::tick : null;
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
		int key = state.get(X) | state.get(Y) << 3 | state.get(Z) << 6 | state.get(FACING).getHorizontal() << 9;
		synchronized (shapes) {
			return shapes.computeIfAbsent(key, k -> shape(state));
		}
	}

	@Override
	protected VoxelShape getCameraCollisionShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
		return VoxelShapes.empty();
	}

	private VoxelShape shape(BlockState s) {
		double ox = (s.get(X) - plan.cx) * 16 - 8, oy = s.get(Y) * 16, oz = (s.get(Z) - plan.cz) * 16 - 8;
		VoxelShape out = VoxelShapes.empty();
		for (double[] b : plan.boxes) {
			double x0 = Math.max(0, b[0] - ox), y0 = Math.max(0, b[1] - oy), z0 = Math.max(0, b[2] - oz), x1 = Math.min(16, b[3] - ox), y1 = Math.min(16, b[4] - oy), z1 = Math.min(16, b[5] - oz);
			if (x1 - x0 < 1 || y1 - y0 < 1 || z1 - z0 < 1) continue;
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
