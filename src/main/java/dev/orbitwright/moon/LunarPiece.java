package dev.orbitwright.moon;

import dev.orbitwright.Orbitwright;
import dev.orbitwright.block.MachineBlock;
import dev.orbitwright.block.entity.GeneratorBlockEntity;
import dev.orbitwright.registry.ModBlocks;
import dev.orbitwright.registry.ModItems;
import dev.orbitwright.registry.ModWorldGen;
import dev.orbitwright.space.Cosmos;
import dev.orbitwright.space.Noise;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.CropBlock;
import net.minecraft.block.FarmlandBlock;
import net.minecraft.block.LadderBlock;
import net.minecraft.block.LeavesBlock;
import net.minecraft.block.SlabBlock;
import net.minecraft.block.StairsBlock;
import net.minecraft.block.enums.SlabType;
import net.minecraft.inventory.LootableInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.structure.StructureContext;
import net.minecraft.structure.StructurePiece;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.chunk.ChunkGenerator;

/** Builds one site, chunk by chunk. Everything below is in its own coordinates: x to the right, z away, y above its floor. */
public final class LunarPiece extends StructurePiece {
	private static final int DEEP = 16, S = LunarSite.SLOPE;
	private static final BlockState AIR = Blocks.AIR.getDefaultState(), PANEL = ModBlocks.HABITAT_PANEL.getDefaultState(), LAMP = ModBlocks.HABITAT_LAMP.getDefaultState(), DUST = ModBlocks.MOON_DUST.getDefaultState(),
			FOIL = ModBlocks.GOLD_FOIL.getDefaultState(), GREY = Blocks.GRAY_CONCRETE.getDefaultState(), LIGHT = Blocks.LIGHT_GRAY_CONCRETE.getDefaultState(), RED = Blocks.RED_CONCRETE.getDefaultState(), YELLOW = Blocks.YELLOW_CONCRETE.getDefaultState(),
			GLASS = Blocks.LIGHT_BLUE_STAINED_GLASS.getDefaultState(), TITAN = ModBlocks.TITANIUM_BLOCK.getDefaultState(), BARS = Blocks.IRON_BARS.getDefaultState(), DARK = Blocks.REDSTONE_LAMP.getDefaultState();

	private final LunarSite site;
	// only set while a chunk is being built
	private StructureWorldAccess world;
	private BlockBox limits;
	private Random random;

	public LunarPiece(LunarSite site, LunarSite.Seat seat) {
		super(ModWorldGen.LUNAR_PIECE, 0, box(site, seat));
		this.site = site;
		setOrientation(seat.facing());
	}

	public LunarPiece(NbtCompound nbt) {
		super(ModWorldGen.LUNAR_PIECE, nbt);
		site = LunarSite.values()[MathHelper.clamp(nbt.getInt("Site"), 0, LunarSite.values().length - 1)];
	}

	private static BlockBox box(LunarSite site, LunarSite.Seat seat) {
		int w = site.width + 2 * S, d = site.depth + 2 * S;
		boolean straight = seat.facing().getAxis() == Direction.Axis.Z;
		BlockPos p = seat.pos();
		return createBox(p.getX() - (straight ? w : d) / 2, p.getY() - DEEP, p.getZ() - (straight ? d : w) / 2, seat.facing(), w, site.height + DEEP, d);
	}

	@Override
	protected void writeNbt(StructureContext context, NbtCompound nbt) {
		nbt.putInt("Site", site.ordinal());
	}

	@Override
	public void generate(StructureWorldAccess world, StructureAccessor structures, ChunkGenerator generator, Random random, BlockBox chunk, ChunkPos pos, BlockPos pivot) {
		this.world = world;
		this.limits = chunk;
		this.random = random;
		ground();
		switch (site) {
			case LANDING -> landing();
			case STATION -> station();
			case FACILITY -> facility();
		}
		this.world = null;
	}

	/** Levels the floor and lets it run out into the land around. */
	private void ground() {
		LunarTerrain land = MoonChunkGenerator.terrain(world.toServerWorld().getChunkManager().getNoiseConfig());
		BlockBox b = getBoundingBox();
		int base = b.getMinY() + DEEP;
		BlockPos.Mutable at = new BlockPos.Mutable();
		for (int x = Math.max(b.getMinX(), limits.getMinX()); x <= Math.min(b.getMaxX(), limits.getMaxX()); x++) for (int z = Math.max(b.getMinZ(), limits.getMinZ()); z <= Math.min(b.getMaxZ(), limits.getMaxZ()); z++) {
			float out = (float) MathHelper.hypot(Math.max(0, Math.max(b.getMinX() + S - x, x - b.getMaxX() + S)), Math.max(0, Math.max(b.getMinZ() + S - z, z - b.getMaxZ() + S)));
			float k = Cosmos.smooth(0, S + .5f, Math.max(0, out + Math.min(out, 3) * Noise.at(x / 8f, 0, z / 8f, 7)));
			int natural = MathHelper.floor(land.height(x, z)), top = Math.round(MathHelper.lerp(k, (float) base, natural));
			for (int y = Math.min(world.getTopY() - 1, Math.max(natural + 7, out == 0 ? base + site.height : 0)); y > top; y--) if (!world.getBlockState(at.set(x, y, z)).isAir()) world.setBlockState(at, AIR, Block.NOTIFY_LISTENERS);
			for (int y = top; y > base - 40 && y > world.getBottomY() + 3; y--) {
				boolean loose = y > top - 3;
				if (!loose && !world.getBlockState(at.set(x, y, z)).isAir()) break;
				world.setBlockState(at.set(x, y, z), loose ? DUST : ModBlocks.LUNAR_ROCK.getDefaultState(), Block.NOTIFY_LISTENERS);
			}
		}
	}

	// ------------------------------------------------------------------ tools

	private void put(int x, int y, int z, BlockState state) {
		addBlock(world, state, x + S, y + DEEP, z + S, limits);
	}

	private void fill(int x1, int y1, int z1, int x2, int y2, int z2, BlockState state) {
		for (int x = x1; x <= x2; x++) for (int y = y1; y <= y2; y++) for (int z = z1; z <= z2; z++) put(x, y, z, state);
	}

	private void disc(int cx, int cz, float from, float to, int y, BlockState state) {
		for (int x = -(int) to - 1; x <= to + 1; x++) for (int z = -(int) to - 1; z <= to + 1; z++) {
			float d = MathHelper.sqrt(x * x + z * z);
			if (d >= from && d <= to) put(cx + x, y, cz + z, state);
		}
	}

	private BlockPos where(int x, int y, int z) {
		return offsetPos(x + S, y + DEEP, z + S);
	}

	/** Does this place fall apart? The same answer for the same block, whatever chunk asks. */
	private boolean lost(int x, int y, int z, float share) {
		return Noise.unit(x + getBoundingBox().getMinX(), y, z + getBoundingBox().getMinZ()) < share;
	}

	private void chest(int x, int y, int z, Direction facing, String loot) {
		BlockPos at = where(x, y, z);
		if (!limits.contains(at)) return;
		put(x, y, z, Blocks.CHEST.getDefaultState().with(ChestBlock.FACING, facing));
		LootableInventory.setLootTable(world, random, at, RegistryKey.of(RegistryKeys.LOOT_TABLE, Orbitwright.id("chests/" + loot)));
	}

	private void machine(int x, int y, int z, Block block, Direction facing) {
		put(x, y, z, block.getDefaultState().with(MachineBlock.FACING, facing));
	}

	private void lampPost(int x, int z) {
		fill(x, 1, z, x, 2, z, BARS);
		put(x, 3, z, LAMP);
	}

	private void panels(int x1, int x2, int z, float broken) {
		for (int x = x1; x <= x2; x++) {
			if ((x - x1) % 3 == 1) put(x, 1, z, BARS);
			if (!lost(x, 2, z, broken)) put(x, 2, z, Blocks.DAYLIGHT_DETECTOR.getDefaultState());
		}
	}

	// ------------------------------------------------------------------ sites

	/** The lower half of a lander, still standing where it was left. */
	private void landing() {
		for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
			if (Math.abs(x) + Math.abs(z) > 4) continue;
			fill(10 + x, 2, 10 + z, 10 + x, 3, 10 + z, Math.abs(x) == 3 || Math.abs(z) == 3 || (x + z & 1) == 0 ? FOIL : GREY);
			put(10 + x, 4, 10 + z, Math.abs(x) + Math.abs(z) == 4 ? Blocks.SMOOTH_STONE_SLAB.getDefaultState() : LIGHT);
		}
		put(10, 1, 10, Blocks.HOPPER.getDefaultState());
		for (int i = -1; i <= 1; i += 2) for (int k = -1; k <= 1; k += 2) {
			put(10 + i * 3, 2, 10 + k * 3, BARS);
			put(10 + i * 3, 3, 10 + k * 3, FOIL);
			put(10 + i * 4, 2, 10 + k * 4, BARS);
			put(10 + i * 4, 1, 10 + k * 4, BARS);
			put(10 + i * 5, 1, 10 + k * 5, Blocks.SMOOTH_STONE_SLAB.getDefaultState());
		}
		for (int y = 1; y <= 4; y++) {
			put(10, y, 7, y == 4 ? LIGHT : FOIL);
			put(10, y, 6, Blocks.LADDER.getDefaultState().with(LadderBlock.FACING, Direction.NORTH));
		}
		chest(10, 5, 10, Direction.NORTH, "lunar_landing_site");
		put(9, 5, 11, Blocks.LIGHTNING_ROD.getDefaultState());
		put(12, 5, 10, Blocks.COBWEB.getDefaultState());
		// a flag that will never move
		fill(16, 1, 5, 16, 4, 5, BARS);
		for (int x = 17; x <= 19; x++) {
			put(x, 4, 5, x == 17 ? Blocks.BLUE_WOOL.getDefaultState() : Blocks.RED_WOOL.getDefaultState());
			put(x, 3, 5, Blocks.WHITE_WOOL.getDefaultState());
		}
		// the rover
		for (int[] w : new int[][]{{2, 14}, {5, 14}, {2, 18}, {5, 18}}) put(w[0], 1, w[1], Blocks.COAL_BLOCK.getDefaultState());
		fill(3, 1, 14, 4, 1, 18, Blocks.SMOOTH_STONE_SLAB.getDefaultState().with(SlabBlock.TYPE, SlabType.TOP));
		put(2, 1, 16, BARS);
		put(5, 1, 16, BARS);
		for (int x = 3; x <= 4; x++) put(x, 2, 16, Blocks.QUARTZ_STAIRS.getDefaultState().with(StairsBlock.FACING, Direction.SOUTH));
		put(3, 2, 14, Blocks.LIGHTNING_ROD.getDefaultState());
		put(4, 2, 18, Blocks.BARREL.getDefaultState());
		// experiments
		put(16, 1, 15, Blocks.DAYLIGHT_DETECTOR.getDefaultState());
		put(17, 1, 15, Blocks.DAYLIGHT_DETECTOR.getDefaultState());
		put(14, 1, 17, Blocks.LODESTONE.getDefaultState());
		put(18, 1, 18, Blocks.OBSERVER.getDefaultState());
	}

	private void hull(int x, int y, int z, float share) {
		if (!lost(x, y, z, share)) put(x, y, z, lost(x + 90, y, z, .16f) ? LIGHT : PANEL);
		else put(x, y, z, AIR);
	}

	/** Somebody lived here once: holes in the hull, dust in the corridors. */
	private void station() {
		float bad = .13f;
		// long module
		for (int x = 3; x <= 17; x++) for (int z = -4; z <= 4; z++) for (int y = 0; y <= 5; y++) {
			float d = MathHelper.sqrt(z * z + y * y * .9f);
			if (d > 4.6f) continue;
			if (y == 0) put(x, 0, 7 + z, x % 4 == 0 ? LIGHT : GREY);
			else if (d > 3.7f || x == 3) hull(x, y, 7 + z, bad);
			else put(x, y, 7 + z, AIR);
		}
		fill(3, 1, 7, 3, 2, 7, AIR);
		// node
		fill(18, 0, 3, 25, 0, 11, GREY);
		for (int x = 18; x <= 25; x++) for (int y = 1; y <= 5; y++) for (int z = 3; z <= 11; z++) {
			if (x == 18 || x == 25 || z == 3 || z == 11 || y == 5) hull(x, y, z, bad);
			else put(x, y, z, AIR);
		}
		fill(18, 1, 6, 18, 3, 8, AIR);
		fill(20, 1, 11, 22, 3, 12, AIR);
		// dome, half of its windows gone
		disc(21, 17, 0, 5.4f, 0, GREY);
		for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) for (int y = 1; y <= 6; y++) {
			float d = MathHelper.sqrt(x * x + y * y + z * z);
			if (d > 5.6f) continue;
			boolean door = z < -3 && Math.abs(x) <= 1 && y <= 3;
			if (d <= 4.6f || door) put(21 + x, y, 17 + z, AIR);
			else if (y <= 1 || (x == 0 || z == 0)) hull(21 + x, y, 17 + z, bad);
			else put(21 + x, y, 17 + z, lost(x, y, z, .42f) ? AIR : GLASS);
		}
		// what is left inside
		for (int x = 5; x <= 16; x += 4) {
			put(x, 4, 7, x == 9 ? LAMP : DARK);
			put(x, 1, 10, Blocks.BARREL.getDefaultState());
		}
		put(21, 5, 7, DARK);
		put(6, 1, 4, Blocks.CRAFTING_TABLE.getDefaultState());
		put(8, 1, 4, Blocks.FURNACE.getDefaultState());
		put(10, 1, 4, Blocks.CAULDRON.getDefaultState());
		put(13, 1, 4, Blocks.BOOKSHELF.getDefaultState());
		put(14, 1, 4, Blocks.BOOKSHELF.getDefaultState());
		machine(23, 1, 4, ModBlocks.ASSEMBLY_TABLE, Direction.SOUTH);
		chest(12, 1, 4, Direction.SOUTH, "lunar_research_station");
		chest(24, 1, 9, Direction.WEST, "lunar_research_station");
		put(21, 1, 17, Blocks.LODESTONE.getDefaultState());
		put(19, 1, 18, Blocks.DEAD_BUSH.getDefaultState());
		put(23, 1, 15, Blocks.FLOWER_POT.getDefaultState());
		for (int[] w : new int[][]{{5, 3, 8}, {15, 3, 6}, {19, 4, 10}, {24, 4, 4}, {17, 3, 20}}) put(w[0], w[1], w[2], Blocks.COBWEB.getDefaultState());
		// dust has come in
		for (int x = 3; x <= 25; x++) for (int z = 3; z <= 21; z++) if (lost(x, 40, z, .22f) && limits.contains(where(x, 1, z)) && world.getBlockState(where(x, 1, z)).isAir() && world.getBlockState(where(x, 0, z)).isOpaque()) put(x, 1, z, Noise.unit(x, 3, z) < .3f ? DUST : Blocks.WHITE_CARPET.getDefaultState());
		for (int x = 5; x <= 15; x++) for (int z = 12; z <= 15; z++) {        // a drift against the hull
			int h = Math.round(3.4f * (1 - Math.abs(x - 10) / 6f) * (1 - (z - 12) / 4f) + .4f * Noise.at(x / 2f, 0, z / 2f, 3));
			if (h > 0) fill(x, 1, z, x, h, z, DUST);
		}
		// outside
		panels(2, 13, 19, .4f);
		panels(2, 13, 22, .55f);
		fill(27, 1, 4, 27, 6, 4, BARS);
		put(27, 7, 4, Blocks.LIGHTNING_ROD.getDefaultState());
		put(26, 6, 4, BARS);
		put(28, 5, 4, BARS);
	}

	/** Still running, and still paid for. */
	private void facility() {
		// landing pad
		disc(10, 10, 0, 8.4f, 0, LIGHT);
		disc(10, 10, 6.6f, 7.6f, 0, RED);
		disc(10, 10, 2.6f, 3.5f, 0, YELLOW);
		disc(10, 10, 0, 1.2f, 0, YELLOW);
		for (int i = 0; i < 8; i++) put(10 + Math.round(8 * MathHelper.cos(i * MathHelper.PI / 4)), 0, 10 + Math.round(8 * MathHelper.sin(i * MathHelper.PI / 4)), LAMP);
		fill(18, 0, 10, 20, 0, 14, GREY);
		// hall
		for (int x = 20; x <= 38; x++) for (int z = 4; z <= 20; z++) for (int y = 0; y <= 8; y++) {
			boolean side = x == 20 || x == 38 || z == 4 || z == 20, corner = (x == 20 || x == 38) && (z == 4 || z == 20);
			BlockState s;
			if (y == 0) s = (x - 20) % 6 == 0 || (z - 4) % 8 == 0 ? LIGHT : GREY;
			else if (y == 8) s = corner ? TITAN : side ? AIR : z >= 10 && z <= 14 && x % 4 != 0 ? GLASS : x % 4 == 0 && (z == 7 || z == 17) ? LAMP : PANEL;
			else if (corner) s = TITAN;
			else if (side) s = y == 7 ? RED : y >= 3 && y <= 4 && (x + z) % 5 > 1 ? GLASS : PANEL;
			else s = AIR;
			put(x, y, z, s);
		}
		for (int z = 9; z <= 15; z++) for (int y = 1; y <= 6; y++) put(20, y, z, z == 9 || z == 15 || y == 6 ? YELLOW : AIR);
		for (int z = 6; z <= 18; z += 4) put(38, 5, z, LAMP);
		// a line of machines on one circuit
		machine(37, 1, 6, ModBlocks.GENERATOR, Direction.WEST);
		if (limits.contains(where(37, 1, 6)) && world.getBlockEntity(where(37, 1, 6)) instanceof GeneratorBlockEntity g) g.setStack(0, new ItemStack(ModItems.FLUX_CORE));
		machine(37, 1, 7, ModBlocks.STORAGE, Direction.WEST);
		put(37, 1, 8, ModBlocks.POWER_CABLE.getDefaultState());
		machine(37, 1, 9, ModBlocks.CHARGING_STATION, Direction.WEST);
		fill(37, 1, 10, 37, 1, 12, ModBlocks.POWER_CABLE.getDefaultState());
		machine(37, 1, 13, ModBlocks.CHARGING_STATION, Direction.WEST);
		put(37, 1, 14, ModBlocks.POWER_CABLE.getDefaultState());
		machine(37, 1, 15, ModBlocks.COMPUTER, Direction.WEST);
		for (int z : new int[]{8, 10, 11, 12, 14}) if (limits.contains(where(37, 1, z))) world.getChunk(where(37, 1, z)).markBlockForPostProcessing(where(37, 1, z));
		disc(29, 12, 0, 1.5f, 1, Blocks.SMOOTH_STONE_SLAB.getDefaultState());
		put(29, 1, 12, LIGHT);
		machine(29, 2, 12, ModBlocks.HOLO_DISPLAY, Direction.WEST);
		put(24, 1, 19, ModBlocks.LIFE_SUPPORT.getDefaultState());
		machine(33, 1, 19, ModBlocks.ASSEMBLY_TABLE, Direction.NORTH);
		machine(35, 1, 19, ModBlocks.FABRICATOR, Direction.NORTH);
		chest(22, 1, 5, Direction.SOUTH, "lunar_foundry");
		chest(24, 1, 5, Direction.SOUTH, "lunar_foundry");
		fill(26, 1, 5, 28, 2, 5, Blocks.BARREL.getDefaultState());
		put(32, 1, 5, Blocks.CRAFTING_TABLE.getDefaultState());
		put(33, 1, 5, Blocks.FURNACE.getDefaultState());
		put(22, 1, 19, Blocks.POTTED_FERN.getDefaultState());
		// garden under glass
		disc(29, 27, 0, 5.4f, 0, Blocks.GRASS_BLOCK.getDefaultState());
		for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) for (int y = 1; y <= 6; y++) {
			float d = MathHelper.sqrt(x * x + y * y + z * z);
			if (d > 5.6f) continue;
			boolean door = z < -3 && Math.abs(x) <= 1 && y <= 3;
			put(29 + x, y, 27 + z, d <= 4.6f || door ? AIR : y == 1 ? PANEL : x == 0 && z == 0 ? LAMP : GLASS);
		}
		fill(28, 1, 20, 30, 3, 20, AIR);
		fill(27, 0, 21, 31, 4, 22, PANEL);
		fill(28, 1, 21, 30, 3, 22, AIR);
		fill(28, 0, 20, 30, 0, 23, GREY);
		fill(26, 0, 25, 27, 0, 29, Blocks.FARMLAND.getDefaultState().with(FarmlandBlock.MOISTURE, 7));
		fill(26, 1, 26, 26, 1, 28, Blocks.POTATOES.getDefaultState().with(CropBlock.AGE, 7));
		fill(27, 1, 26, 27, 1, 28, Blocks.WHEAT.getDefaultState().with(CropBlock.AGE, 7));
		put(25, 0, 27, Blocks.WATER.getDefaultState());
		put(25, 1, 27, PANEL);
		fill(31, 1, 27, 31, 3, 27, Blocks.OAK_LOG.getDefaultState());
		BlockState leaves = Blocks.OAK_LEAVES.getDefaultState().with(LeavesBlock.PERSISTENT, true);
		for (int[] l : new int[][]{{30, 3, 27}, {32, 3, 27}, {31, 3, 26}, {31, 3, 28}, {31, 4, 27}, {30, 4, 27}, {31, 4, 28}, {30, 3, 28}}) put(l[0], l[1], l[2], leaves);
		put(32, 1, 29, Blocks.OXEYE_DAISY.getDefaultState());
		put(29, 1, 30, Blocks.POPPY.getDefaultState());
		put(30, 1, 25, Blocks.CORNFLOWER.getDefaultState());
		// antenna that always looks at the Earth
		disc(7, 26, 0, 2.3f, 0, LIGHT);
		fill(7, 1, 26, 7, 11, 26, TITAN);
		disc(7, 26, .5f, 1.5f, 1, GREY);
		for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) if (x * x + z * z <= 27) put(7 + x, 12 + (x * x + z * z) / 8, 26 + z, x * x + z * z > 20 ? RED : PANEL);
		fill(7, 13, 26, 7, 15, 26, BARS);
		put(7, 16, 26, LAMP);
		for (int z = 24; z <= 30; z += 3) panels(14, 22, z, 0);
		for (int[] l : new int[][]{{1, 1}, {1, 19}, {17, 21}, {39, 2}, {39, 23}, {2, 31}, {24, 32}}) lampPost(l[0], l[1]);
	}
}
