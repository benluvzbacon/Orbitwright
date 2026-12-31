package dev.orbitwright.moon;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.orbitwright.Orbitwright;
import dev.orbitwright.registry.ModBlocks;
import dev.orbitwright.space.Cosmos;
import dev.orbitwright.space.Noise;
import net.minecraft.block.AmethystClusterBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.util.Util;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.ChunkRegion;
import net.minecraft.world.HeightLimitView;
import net.minecraft.world.Heightmap;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.biome.source.BiomeAccess;
import net.minecraft.world.biome.source.BiomeSource;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.gen.GenerationStep;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.chunk.Blender;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.chunk.VerticalBlockSample;
import net.minecraft.world.gen.noise.NoiseConfig;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/** Builds the Moon from {@link LunarTerrain}: dust over rock, dark lava plains, boulders, tunnels and halls. */
public final class MoonChunkGenerator extends ChunkGenerator {
	public static final MapCodec<MoonChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(BiomeSource.CODEC.fieldOf("biome_source").forGetter(g -> g.biomeSource)).apply(i, MoonChunkGenerator::new));
	private static final Map<Long, LunarTerrain> KNOWN = new ConcurrentHashMap<>();
	private static final BlockState AIR = Blocks.AIR.getDefaultState();
	/** Distance between the points at which the tunnels are computed. */
	private static final int GAP = 4;

	private record Boulder(float x, float y, float z, float r) { }

	public MoonChunkGenerator(BiomeSource biomes) {
		super(biomes);
	}

	/** The number everything on the Moon of this world is made from; clients are told it, never the seed of the world. */
	public static long seed(NoiseConfig noise) {
		return noise.getOrCreateRandomDeriver(Orbitwright.id("moon")).split(0, 0, 0).nextLong();
	}

	public static LunarTerrain terrain(NoiseConfig noise) {
		if (KNOWN.size() > 8) KNOWN.clear();
		return KNOWN.computeIfAbsent(seed(noise), LunarTerrain::new);
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> getCodec() {
		return CODEC;
	}

	@Override
	public CompletableFuture<Chunk> populateNoise(Blender blender, NoiseConfig noise, StructureAccessor structures, Chunk chunk) {
		LunarTerrain land = terrain(noise);
		return CompletableFuture.supplyAsync(() -> {
			Set<ChunkSection> locked = new HashSet<>();
			for (ChunkSection s : chunk.getSectionArray()) {
				s.lock();
				locked.add(s);
			}
			try {
				build(land, chunk);
			} finally {
				locked.forEach(ChunkSection::unlock);
			}
			return chunk;
		}, Util.getMainWorkerExecutor());
	}

	private static void build(LunarTerrain land, Chunk chunk) {
		ChunkPos pos = chunk.getPos();
		int x0 = pos.getStartX(), z0 = pos.getStartZ(), bottom = chunk.getBottomY(), highest = 0;
		int[] tops = new int[324];                                          // with one more column on every side, for the slopes
		for (int x = -1; x <= 16; x++) for (int z = -1; z <= 16; z++) {
			int h = MathHelper.floor(land.height(x0 + x, z0 + z));
			tops[(x + 1) * 18 + z + 1] = h;
			highest = Math.max(highest, h);
		}
		List<Boulder> boulders = boulders(land, x0, z0);
		for (Boulder b : boulders) highest = Math.max(highest, MathHelper.ceil(b.y + b.r));
		Tunnels tunnels = new Tunnels(land, x0, z0, bottom, highest);
		LunarTerrain.Pit pit = null;
		for (int i = -1; i <= 1 && pit == null; i++) for (int k = -1; k <= 1 && pit == null; k++) {
			LunarTerrain.Pit p = land.pitNear(x0 + 8 + i * 40, z0 + 8 + k * 40);
			if (p != null && Math.abs(p.x() - x0 - 8) < 44 && Math.abs(p.z() - z0 - 8) < 44) pit = p;
		}
		Heightmap ocean = chunk.getHeightmap(Heightmap.Type.OCEAN_FLOOR_WG), surface = chunk.getHeightmap(Heightmap.Type.WORLD_SURFACE_WG);
		BlockState rock = ModBlocks.LUNAR_ROCK.getDefaultState(), basalt = ModBlocks.LUNAR_BASALT.getDefaultState(), dust = ModBlocks.MOON_DUST.getDefaultState(), bedrock = Blocks.BEDROCK.getDefaultState();
		for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
			int at = (x + 1) * 18 + z + 1, top = tops[at], wx = x0 + x, wz = z0 + z;
			int steep = Math.max(Math.abs(tops[at + 18] - tops[at - 18]), Math.abs(tops[at + 1] - tops[at - 1]));
			float mare = land.mare(wx, wz), grain = Noise.at(wx / 9f, 3.3f, wz / 9f, 99);
			int depth = steep >= 4 ? grain > .1f ? 1 : 0 : steep >= 3 ? 1 : 2 + (grain > 0 ? 1 : 0) + Math.round(mare), lava = mare > .4f + grain * .2f ? 13 + (int) (grain * 6) : 0;
			int end = top;
			for (Boulder b : boulders) if (sq(wx - b.x) + sq(wz - b.z) < b.r * b.r) end = Math.max(end, MathHelper.ceil(b.y + b.r));
			boolean covered = false;
			for (int y = end; y >= bottom; y--) {
				BlockState state;
				if (y > top) {
					state = AIR;
					for (Boulder b : boulders) if (sq(wx - b.x) + sq((y - b.y) * 1.2f) + sq(wz - b.z) < b.r * b.r * (.8f + .5f * Noise.unit(wx, y, wz))) state = lava > 0 ? basalt : rock;
				} else if (y <= bottom + 1) state = y == bottom || Noise.unit(wx, y, wz) < .5f ? bedrock : rock;
				else if (hollow(land, tunnels, pit, wx, y, wz, top)) state = AIR;
				else state = y > top - depth ? dust : y > top - depth - lava ? basalt : rock;
				if (state == AIR) continue;
				ChunkSection section = chunk.getSection(chunk.getSectionIndex(y));
				section.setBlockState(x, y & 15, z, state, false);
				if (!covered) {
					covered = true;
					ocean.trackUpdate(x, y, z, state);
					surface.trackUpdate(x, y, z, state);
				}
			}
		}
	}

	private static float sq(float v) {
		return v * v;
	}

	private static boolean hollow(LunarTerrain land, Tunnels tunnels, LunarTerrain.Pit pit, int x, int y, int z, int top) {
		if (pit != null) {
			float dx = x - pit.x(), dz = z - pit.z(), d = MathHelper.sqrt(dx * dx + dz * dz), rough = 1.6f * Noise.at(x / 7f, y / 7f, z / 7f, 17);
			if (y >= pit.middle() && d < pit.shaft() + rough + Math.max(0, y - pit.top() + 5) * .45f) return true;
			float hall = sq(d / pit.hall()) + sq((y - pit.middle()) / (float) pit.tall() * (y < pit.middle() ? 1.5f : 1));
			if (hall < 1 + rough * .12f) return true;
		}
		return tunnels.at(x, y, z, top);
	}

	private static List<Boulder> boulders(LunarTerrain land, int x0, int z0) {
		List<Boulder> out = new ArrayList<>();
		int cell = 13;
		for (int gx = Math.floorDiv(x0 - 5, cell); gx <= Math.floorDiv(x0 + 21, cell); gx++) for (int gz = Math.floorDiv(z0 - 5, cell); gz <= Math.floorDiv(z0 + 21, cell); gz++) {
			int h = Noise.hash(gx, 8181, gz);
			if ((h & 255) > 84) continue;
			float s = (h >>> 8 & 255) / 255f, r = .75f + 3.1f * s * s * s * s, x = (gx + (h >>> 16 & 255) / 255f) * cell, z = (gz + (h >>> 24) / 255f) * cell;
			out.add(new Boulder(x, land.height(x, z) + r * .35f, z, r));
		}
		return out;
	}

	/** Old lava tubes: where two noises are both near zero. They stay below the ground except in a few regions. */
	private static final class Tunnels {
		private final float[] open;
		private final int x0, z0, y0, tall;

		Tunnels(LunarTerrain land, int x0, int z0, int bottom, int highest) {
			this.x0 = x0;
			this.z0 = z0;
			y0 = bottom;
			tall = (highest - bottom) / GAP + 2;
			open = new float[25 * tall];
			for (int i = 0; i < 5; i++) for (int k = 0; k < 5; k++) for (int j = 0; j < tall; j++) {
				float x = x0 + i * GAP, y = y0 + j * GAP, z = z0 + k * GAP;
				float a = Noise.at(x / 58, y / 34, z / 58, 301), b = Noise.at(x / 58, y / 34, z / 58, 302), wide = .0075f + .006f * Noise.at(x / 120, y / 90, z / 120, 303);
				open[(i * 5 + k) * tall + j] = wide - a * a - b * b;
			}
		}

		boolean at(int x, int y, int z, int top) {
			if (y < y0 + 6) return false;
			float fx = (x - x0) / (float) GAP, fz = (z - z0) / (float) GAP, fy = (y - y0) / (float) GAP;
			int i = Math.min(3, (int) fx), k = Math.min(3, (int) fz), j = Math.min(tall - 2, (int) fy);
			fx -= i;
			fz -= k;
			fy -= j;
			float v = MathHelper.lerp(fx, MathHelper.lerp(fz, column(i, k, j, fy), column(i, k + 1, j, fy)), MathHelper.lerp(fz, column(i + 1, k, j, fy), column(i + 1, k + 1, j, fy)));
			float roof = MathHelper.clamp((top - y - 3) / 8f, 0, 1);
			if (roof < 1 && Noise.at(x / 150f, .5f, z / 150f, 304) < .26f) v -= (1 - roof) * .03f;
			return v > 0;
		}

		private float column(int i, int k, int j, float fy) {
			int at = (i * 5 + k) * tall + j;
			return open[at] + (open[at + 1] - open[at]) * fy;
		}
	}

	/** Crystals of frozen helium grow where no sunlight has ever been. */
	@Override
	public void generateFeatures(StructureWorldAccess world, Chunk chunk, StructureAccessor structures) {
		super.generateFeatures(world, chunk, structures);
		ChunkPos pos = chunk.getPos();
		Random random = Random.create(world.getSeed() ^ pos.toLong() * 341873128712L);
		BlockPos.Mutable at = new BlockPos.Mutable();
		for (int n = 0; n < 50; n++) {
			int x = pos.getStartX() + random.nextInt(16), z = pos.getStartZ() + random.nextInt(16), roof = world.getTopY(Heightmap.Type.WORLD_SURFACE_WG, x, z) - 9, floor = world.getBottomY() + 6;
			if (roof <= floor) continue;
			int y = floor + random.nextInt(roof - floor);
			if (Noise.at(x / 40f, y / 40f, z / 40f, 305) < .04f || !world.getBlockState(at.set(x, y, z)).isAir()) continue;
			Direction side = Direction.random(random);                        // straight on to the nearest wall, floor or ceiling
			for (int far = side.getAxis().isVertical() ? 24 : 9; far > 0 && world.getBlockState(at).isAir(); far--) at.move(side.getOpposite());
			if (!rock(world.getBlockState(at))) continue;
			BlockPos wall = at.toImmutable();
			for (int k = 2 + random.nextInt(4); k >= 0; k--) {                // a small cluster around that place
				int u = k == 0 ? 0 : random.nextBetween(-2, 2), v = k == 0 ? 0 : random.nextBetween(-2, 2);
				BlockPos on = side.getAxis() == Direction.Axis.X ? wall.add(0, u, v) : side.getAxis() == Direction.Axis.Y ? wall.add(u, 0, v) : wall.add(u, v, 0), spot = on.offset(side);
				if (spot.getY() < world.getTopY(Heightmap.Type.WORLD_SURFACE_WG, spot.getX(), spot.getZ()) - 7 && world.getBlockState(spot).isAir() && rock(world.getBlockState(on))) world.setBlockState(spot, ModBlocks.HELIUM_CRYSTAL.getDefaultState().with(AmethystClusterBlock.FACING, side), Block.NOTIFY_LISTENERS);
			}
		}
	}

	private static boolean rock(BlockState s) {
		return s.isOf(ModBlocks.LUNAR_ROCK) || s.isOf(ModBlocks.LUNAR_BASALT);
	}

	@Override
	public int getHeight(int x, int z, Heightmap.Type type, HeightLimitView world, NoiseConfig noise) {
		return MathHelper.floor(terrain(noise).height(x, z)) + 1;
	}

	@Override
	public VerticalBlockSample getColumnSample(int x, int z, HeightLimitView world, NoiseConfig noise) {
		int top = MathHelper.floor(terrain(noise).height(x, z));
		BlockState[] out = new BlockState[Math.max(1, top - world.getBottomY() + 1)];
		java.util.Arrays.fill(out, ModBlocks.LUNAR_ROCK.getDefaultState());
		return new VerticalBlockSample(world.getBottomY(), out);
	}

	@Override
	public void buildSurface(ChunkRegion region, StructureAccessor structures, NoiseConfig noise, Chunk chunk) { }

	@Override
	public void carve(ChunkRegion region, long seed, NoiseConfig noise, BiomeAccess biomes, StructureAccessor structures, Chunk chunk, GenerationStep.Carver step) { }

	@Override
	public void populateEntities(ChunkRegion region) { }

	@Override
	public int getWorldHeight() {
		return LunarTerrain.CEILING - LunarTerrain.FLOOR;
	}

	@Override
	public int getSeaLevel() {
		return LunarTerrain.FLOOR;
	}

	@Override
	public int getMinimumY() {
		return LunarTerrain.FLOOR;
	}

	@Override
	public void getDebugHudText(List<String> text, NoiseConfig noise, BlockPos pos) {
		LunarTerrain t = terrain(noise);
		text.add(String.format(java.util.Locale.ROOT, "Moon: height %.1f, mare %.2f, light %.2f", t.height(pos.getX(), pos.getZ()), t.mare(pos.getX(), pos.getZ()), t.light(pos.getX(), pos.getZ())));
	}
}
