package dev.orbitwright.multiverse;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.orbitwright.Orbitwright;
import dev.orbitwright.registry.ModBlocks;
import dev.orbitwright.space.Noise;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.PillarBlock;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.StringIdentifiable;
import net.minecraft.util.Util;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.ChunkRegion;
import net.minecraft.world.HeightLimitView;
import net.minecraft.world.Heightmap;
import net.minecraft.world.SpawnHelper;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.biome.Biome;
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

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/** Builds the land of an alternate Earth out of {@link AlienLand}. */
public final class AlienChunkGenerator extends ChunkGenerator {
	public static final MapCodec<AlienChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(BiomeSource.CODEC.fieldOf("biome_source").forGetter(g -> g.biomeSource),
			StringIdentifiable.createCodec(Earth::values).fieldOf("earth").forGetter(g -> g.earth)).apply(i, AlienChunkGenerator::new));
	private static final Map<Long, AlienLand> KNOWN = new ConcurrentHashMap<>();
	private static final BlockState AIR = Blocks.AIR.getDefaultState();
	private static final int GAP = 4;
	private final Earth earth;

	public AlienChunkGenerator(BiomeSource biomes, Earth earth) {
		super(biomes);
		this.earth = earth;
	}

	public AlienLand land(NoiseConfig noise) {
		long seed = noise.getOrCreateRandomDeriver(Orbitwright.id("earth_" + earth.key)).split(0, 0, 0).nextLong();
		if (KNOWN.size() > 32) KNOWN.clear();
		return KNOWN.computeIfAbsent(seed, s -> new AlienLand(earth, s));
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> getCodec() {
		return CODEC;
	}

	@Override
	public CompletableFuture<Chunk> populateNoise(Blender blender, NoiseConfig noise, StructureAccessor structures, Chunk chunk) {
		AlienLand land = land(noise);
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

	/** Values on a coarse grid, read smoothly in between. */
	private static final class Field {
		private final float[] v;
		private final int x0, y0, z0, tall;

		private interface Of {
			float at(float x, float y, float z);
		}

		Field(int x0, int y0, int z0, int y1, Of f) {
			this.x0 = x0;
			this.y0 = y0;
			this.z0 = z0;
			tall = Math.max(2, (y1 - y0) / GAP + 2);
			v = new float[25 * tall];
			for (int i = 0; i < 5; i++) for (int k = 0; k < 5; k++) for (int j = 0; j < tall; j++) v[(i * 5 + k) * tall + j] = f.at(x0 + i * GAP, y0 + j * GAP, z0 + k * GAP);
		}

		float at(int x, int y, int z) {
			float fx = (x - x0) / (float) GAP, fz = (z - z0) / (float) GAP, fy = (y - y0) / (float) GAP;
			int i = Math.min(3, (int) fx), k = Math.min(3, (int) fz), j = MathHelper.clamp((int) fy, 0, tall - 2);
			fx -= i;
			fz -= k;
			fy -= j;
			return MathHelper.lerp(fx, MathHelper.lerp(fz, column(i, k, j, fy), column(i, k + 1, j, fy)), MathHelper.lerp(fz, column(i + 1, k, j, fy), column(i + 1, k + 1, j, fy)));
		}

		private float column(int i, int k, int j, float fy) {
			int at = (i * 5 + k) * tall + j;
			return v[at] + (v[at + 1] - v[at]) * fy;
		}
	}

	private void build(AlienLand land, Chunk chunk) {
		ChunkPos pos = chunk.getPos();
		int x0 = pos.getStartX(), z0 = pos.getStartZ(), bottom = chunk.getBottomY(), highest = 40, sea = AlienLand.sea(earth);
		int[] tops = new int[324];
		for (int x = -1; x <= 16; x++) for (int z = -1; z <= 16; z++) {
			int h = Math.min(AlienLand.CEILING - 8, MathHelper.floor(land.height(x0 + x, z0 + z)));
			tops[(x + 1) * 18 + z + 1] = h;
			highest = Math.max(highest, h);
		}
		Field caves = new Field(x0, bottom, z0, highest, land::cave), islands = earth == Earth.VIRIDIA || earth == Earth.PRISMA ? new Field(x0, 92, z0, 212, land::island) : null;
		Heightmap ocean = chunk.getHeightmap(Heightmap.Type.OCEAN_FLOOR_WG), surface = chunk.getHeightmap(Heightmap.Type.WORLD_SURFACE_WG);
		BlockState rock = Lands.rock(earth), soil = Lands.ground(earth), bedrock = Blocks.BEDROCK.getDefaultState();
		for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
			int at = (x + 1) * 18 + z + 1, top = tops[at], wx = x0 + x, wz = z0 + z;
			int steep = Math.max(Math.abs(tops[at + 18] - tops[at - 18]), Math.abs(tops[at + 1] - tops[at - 1]));
			float grain = Noise.at(wx / 9f, 3.3f, wz / 9f, 99);
			boolean spire = land.spire(wx, wz);
			boolean covered = false, floor = false;
			int depth = steep >= 5 ? 0 : steep >= 3 ? 1 : 3 + (grain > 0 ? 1 : 0), above = 99;
			for (int y = islands != null ? 211 : Math.max(top, sea); y >= bottom; y--) {
				BlockState s;
				if (y > top) {
					s = AIR;
					if (islands != null && y >= 92 && islands.at(wx, y, wz) > 0) s = above > 0 && y < 211 ? earth == Earth.PRISMA && grain > .2f ? glass(wx, y, wz) : soil : above > -4 && earth == Earth.VIRIDIA ? Blocks.ROOTED_DIRT.getDefaultState() : rock;
					else if (y <= sea) s = fluid(y, sea, top, grain);
				} else if (y <= bottom + 1) s = y == bottom || Noise.unit(wx, y, wz) < .5f ? bedrock : rock;
				else if (caves.at(wx, y, wz) > Math.max(0, (top < sea + 3 ? 9 : 3) - (top - y)) * .02f && y > bottom + 5 && !spire) s = y < -52 && earth != Earth.RIME ? deep() : AIR;
				else s = solid(wx, y, wz, top, depth, sea, steep, spire, grain, rock, soil);
				above = s == AIR ? 99 : above > 0 && above < 99 ? above - 1 : above == 99 ? 0 : above - 1;
				if (s == AIR) continue;
				chunk.getSection(chunk.getSectionIndex(y)).setBlockState(x, y & 15, z, s, false);
				if (!covered) {
					covered = true;
					surface.trackUpdate(x, y, z, s);
				}
				if (!floor && s.getFluidState().isEmpty()) {
					floor = true;
					ocean.trackUpdate(x, y, z, s);
				}
			}
		}
	}

	private BlockState deep() {
		return (earth == Earth.PRISMA ? Blocks.AIR : earth == Earth.VIRIDIA ? Blocks.WATER : Blocks.LAVA).getDefaultState();
	}

	private BlockState fluid(int y, int sea, int top, float grain) {
		return switch (earth) {
			case CINDER -> Blocks.LAVA.getDefaultState();
			case VIRIDIA -> Blocks.WATER.getDefaultState();
			case RIME -> y > sea - 3 - (grain > 0 ? 1 : 0) ? (grain > .28f ? Blocks.BLUE_ICE : Blocks.PACKED_ICE).getDefaultState() : Blocks.WATER.getDefaultState();
			default -> AIR;
		};
	}

	private static BlockState glass(int x, int y, int z) {
		return (switch ((Noise.hash(x >> 2, y >> 2, z >> 2) >>> 4) % 5) {
			case 0 -> Blocks.MAGENTA_STAINED_GLASS;
			case 1 -> Blocks.PURPLE_STAINED_GLASS;
			case 2 -> Blocks.LIGHT_BLUE_STAINED_GLASS;
			case 3 -> Blocks.PINK_STAINED_GLASS;
			default -> Blocks.AMETHYST_BLOCK;
		}).getDefaultState();
	}

	private BlockState solid(int x, int y, int z, int top, int depth, int sea, int steep, boolean spire, float grain, BlockState rock, BlockState soil) {
		int deep = top - y;
		return switch (earth) {
			case CINDER -> top <= sea + 1 && deep < 2 && grain > .05f ? Blocks.MAGMA_BLOCK.getDefaultState() : deep < depth && top > sea ? soil : deep < 9 && grain < -.25f ? Blocks.BLACKSTONE.getDefaultState() : top < 70 && deep < 12 ? Blocks.BASALT.getDefaultState() : rock;
			case VIRIDIA -> top < sea - 1 ? deep < 3 ? (grain > 0 ? Blocks.CLAY : Blocks.SAND).getDefaultState() : rock : deep == 0 && steep < 6 ? soil : deep < depth ? Blocks.ROOTED_DIRT.getDefaultState() : rock;
			case RIME -> spire ? (Noise.unit(x, y >> 1, z) < .3f ? Blocks.BLUE_ICE : Blocks.PACKED_ICE).getDefaultState() : top < sea ? deep < 3 ? Blocks.GRAVEL.getDefaultState() : rock : steep >= 6 && deep < 14 ? (grain > 0 ? Blocks.BLUE_ICE : Blocks.PACKED_ICE).getDefaultState() : deep < depth + 2 ? soil : deep < 12 ? Blocks.PACKED_ICE.getDefaultState() : rock;
			default -> spire && y > top - 30 ? glass(x, y, z) : deep < depth ? soil : steep > 3 || top > 92 ? band(y + (int) (grain * 2)) : rock;
		};
	}

	/** Layers of the table mountains. */
	private BlockState band(int y) {
		return switch (Math.floorMod(y, 13)) {
			case 0, 1 -> Blocks.PURPLE_TERRACOTTA.getDefaultState();
			case 4 -> Blocks.PINK_TERRACOTTA.getDefaultState();
			case 7, 8, 9 -> Blocks.MAGENTA_TERRACOTTA.getDefaultState();
			case 11 -> Blocks.CALCITE.getDefaultState();
			default -> Lands.rock(earth);
		};
	}

	// ------------------------------------------------------------------ what grows there

	@Override
	public void generateFeatures(StructureWorldAccess world, Chunk chunk, StructureAccessor structures) {
		super.generateFeatures(world, chunk, structures);
		ChunkPos pos = chunk.getPos();
		Random r = Random.create(world.getSeed() ^ pos.toLong() * 341873128712L ^ earth.ordinal());
		switch (earth) {
			case VIRIDIA -> {
				float wood = Noise.at(pos.x / 7f, 1, pos.z / 7f, 77);
				for (int n = wood > .15f ? 5 : wood > -.2f ? 2 : 1; n > 0; n--) tree(world, r, spot(world, pos, r));
				for (int n = 0; n < 26; n++) {
					BlockPos p = spot(world, pos, r);
					if (!world.getBlockState(p.down()).isOf(ModBlocks.LUMEN_MOSS) || !world.isAir(p)) continue;
					int k = r.nextInt(12);
					set(world, p, k < 5 ? Blocks.MOSS_CARPET : k < 8 ? Blocks.WARPED_ROOTS : k < 10 ? Blocks.FERN : k < 11 ? Blocks.AZALEA : Blocks.FLOWERING_AZALEA);
				}
				for (int n = 0; n < 10; n++) vines(world, pos, r);
			}
			case CINDER -> {
				if (r.nextInt(3) == 0) {                                      // a burnt trunk
					BlockPos p = spot(world, pos, r);
					if (world.getBlockState(p.down()).isOf(ModBlocks.ASH)) for (int i = 0, h = 3 + r.nextInt(6); i < h && world.isAir(p.up(i)); i++) set(world, p.up(i), i > h - 2 && r.nextBoolean() ? Blocks.BASALT : Blocks.POLISHED_BASALT);
				}
				if (r.nextInt(5) == 0) {
					BlockPos p = spot(world, pos, r);
					for (BlockPos q : BlockPos.iterate(p.add(-1, -1, -1), p.add(1, -1, 1))) if (r.nextBoolean() && world.getBlockState(q).isOf(ModBlocks.ASH)) set(world, q, Blocks.MAGMA_BLOCK);
				}
			}
			case RIME -> {
				for (int n = 0; n < 3; n++) {
					BlockPos p = spot(world, pos, r);
					if (world.getBlockState(p.down()).isOf(Blocks.SNOW_BLOCK)) set(world, p, Blocks.SNOW);
				}
				if (r.nextInt(4) == 0) {                                      // a boulder of blue ice
					BlockPos p = spot(world, pos, r);
					float s = 1.3f + 1.6f * r.nextFloat();
					int b = MathHelper.ceil(s);
					for (BlockPos q : BlockPos.iterate(p.add(-b, -b, -b), p.add(b, b, b))) if (q.getSquaredDistance(p) < s * s && world.isAir(q)) set(world, q, r.nextInt(3) == 0 ? Blocks.BLUE_ICE : Blocks.PACKED_ICE);
				}
			}
			case PRISMA -> {
				for (int n = 0; n < 3; n++) {
					BlockPos p = spot(world, pos, r);
					if (!world.getBlockState(p.down()).isOf(ModBlocks.PRISM_SAND)) continue;
					int h = r.nextInt(3);
					for (int i = 0; i < h; i++) set(world, p.up(i), Blocks.AMETHYST_BLOCK);
					if (world.isAir(p.up(h)) && (h > 0 || r.nextBoolean())) world.setBlockState(p.up(h), (h > 0 ? Blocks.AMETHYST_CLUSTER : Blocks.DEAD_BUSH).getDefaultState(), Block.NOTIFY_LISTENERS);
				}
			}
			default -> { }
		}
	}

	private static void set(StructureWorldAccess w, BlockPos p, Block b) {
		w.setBlockState(p, b.getDefaultState(), Block.NOTIFY_LISTENERS);
	}

	private static BlockPos spot(StructureWorldAccess w, ChunkPos c, Random r) {
		int x = c.getStartX() + r.nextInt(16), z = c.getStartZ() + r.nextInt(16);
		BlockPos p = new BlockPos(x, w.getTopY(Heightmap.Type.WORLD_SURFACE_WG, x, z), z);
		if (p.getY() > 100 && r.nextBoolean()) {                                // sometimes the ground below a floating island
			BlockPos.Mutable m = p.mutableCopy();
			for (int i = 0; i < 90 && m.getY() > 62; i++) {
				m.move(Direction.DOWN);
				if (w.isAir(m) && w.getBlockState(m.down()).isOf(ModBlocks.LUMEN_MOSS) && p.getY() - m.getY() > 8) return m.toImmutable();
			}
		}
		return p;
	}

	/** A stem with one to three glowing caps. */
	private static void tree(StructureWorldAccess w, Random r, BlockPos foot) {
		if (!w.getBlockState(foot.down()).isOf(ModBlocks.LUMEN_MOSS)) return;
		int h = 6 + r.nextInt(13);
		if (foot.getY() + h + 4 > w.getTopY()) return;
		for (int i = 0; i < h; i++) if (!w.isAir(foot.up(i)) && !w.getBlockState(foot.up(i)).isReplaceable()) return;
		BlockState stem = ModBlocks.LUMEN_STEM.getDefaultState().with(PillarBlock.AXIS, Direction.Axis.Y);
		BlockPos p = foot;
		for (int i = 0; i < h; i++) {
			if (i > 3 && r.nextInt(6) == 0 && i < h - 2) p = p.offset(Direction.Type.HORIZONTAL.random(r));          // it is not quite straight
			w.setBlockState(p.up(i), stem, Block.NOTIFY_LISTENERS);
			if (i == 0 && h > 12) for (Direction d : Direction.Type.HORIZONTAL) if (w.isAir(p.offset(d))) w.setBlockState(p.offset(d), stem, Block.NOTIFY_LISTENERS);
		}
		cap(w, r, p.up(h), Math.min(6, 2 + h / 4));
		if (h > 10 && r.nextBoolean()) {
			Direction d = Direction.Type.HORIZONTAL.random(r);
			BlockPos q = foot.up(h / 2);
			for (int i = 1; i <= 3; i++) if (w.isAir(q.offset(d, i).up(i / 2))) w.setBlockState(q.offset(d, i).up(i / 2), ModBlocks.LUMEN_STEM.getDefaultState().with(PillarBlock.AXIS, d.getAxis()), Block.NOTIFY_LISTENERS);
			cap(w, r, q.offset(d, 4).up(2), 2);
		}
	}

	private static void cap(StructureWorldAccess w, Random r, BlockPos top, int size) {
		for (int dx = -size; dx <= size; dx++) for (int dz = -size; dz <= size; dz++) {
			float d = MathHelper.sqrt(dx * dx + dz * dz);
			if (d > size + .35f) continue;
			int y = Math.round(size * .55f * (1 - d * d / (size * size + 1f)));                            // a flat dome
			BlockPos p = top.add(dx, y, dz);
			if (w.isAir(p)) set(w, p, ModBlocks.LUMEN_CAP);
			if (y > 0 && w.isAir(p.down()) && d > size * .5f) set(w, p.down(), ModBlocks.LUMEN_CAP);
			if (d > size - .8f && r.nextInt(3) == 0) for (int i = 1, n = 1 + r.nextInt(3); i <= n && w.isAir(p.down(i)); i++) w.setBlockState(p.down(i), (i == n ? Blocks.CAVE_VINES : Blocks.CAVE_VINES_PLANT).getDefaultState().with(net.minecraft.block.CaveVines.BERRIES, r.nextInt(3) == 0), Block.NOTIFY_LISTENERS);
		}
	}

	/** Roots that hang from the floating islands. */
	private static void vines(StructureWorldAccess w, ChunkPos c, Random r) {
		BlockPos.Mutable m = new BlockPos.Mutable(c.getStartX() + r.nextInt(16), 96 + r.nextInt(50), c.getStartZ() + r.nextInt(16));
		if (!w.isAir(m)) return;
		for (int i = 0; i < 40 && w.isAir(m); i++) m.move(Direction.UP);
		if (!w.getBlockState(m).isOf(ModBlocks.VIRIDIAN_ROCK) && !w.getBlockState(m).isOf(Blocks.ROOTED_DIRT)) return;
		for (int i = 1, n = 2 + r.nextInt(9); i <= n; i++) {
			BlockPos p = m.down(i);
			if (!w.isAir(p)) return;
			w.setBlockState(p, (i == n ? Blocks.CAVE_VINES : Blocks.CAVE_VINES_PLANT).getDefaultState().with(net.minecraft.block.CaveVines.BERRIES, r.nextInt(4) == 0), Block.NOTIFY_LISTENERS);
		}
	}

	// ------------------------------------------------------------------ the rest

	@Override
	public int getHeight(int x, int z, Heightmap.Type type, HeightLimitView world, NoiseConfig noise) {
		int h = MathHelper.floor(land(noise).height(x, z));
		return (type == Heightmap.Type.OCEAN_FLOOR || type == Heightmap.Type.OCEAN_FLOOR_WG ? h : Math.max(h, AlienLand.sea(earth))) + 1;
	}

	@Override
	public VerticalBlockSample getColumnSample(int x, int z, HeightLimitView world, NoiseConfig noise) {
		int top = MathHelper.floor(land(noise).height(x, z));
		BlockState[] out = new BlockState[Math.max(1, top - world.getBottomY() + 1)];
		java.util.Arrays.fill(out, Lands.rock(earth));
		return new VerticalBlockSample(world.getBottomY(), out);
	}

	@Override
	public void buildSurface(ChunkRegion region, StructureAccessor structures, NoiseConfig noise, Chunk chunk) { }

	@Override
	public void carve(ChunkRegion region, long seed, NoiseConfig noise, BiomeAccess biomes, StructureAccessor structures, Chunk chunk, GenerationStep.Carver step) { }

	@Override
	public void populateEntities(ChunkRegion region) {
		ChunkPos pos = region.getCenterPos();
		RegistryEntry<Biome> biome = region.getBiome(pos.getStartPos().withY(region.getTopY() - 1));
		net.minecraft.util.math.random.ChunkRandom random = new net.minecraft.util.math.random.ChunkRandom(new net.minecraft.util.math.random.CheckedRandom(net.minecraft.util.math.random.RandomSeed.getSeed()));
		random.setPopulationSeed(region.getSeed(), pos.getStartX(), pos.getStartZ());
		SpawnHelper.populateEntities(region, biome, pos, random);
	}

	@Override
	public int getWorldHeight() {
		return AlienLand.CEILING - AlienLand.FLOOR;
	}

	@Override
	public int getSeaLevel() {
		return AlienLand.sea(earth);
	}

	@Override
	public int getMinimumY() {
		return AlienLand.FLOOR;
	}

	@Override
	public void getDebugHudText(List<String> text, NoiseConfig noise, BlockPos pos) {
		text.add(earth.designation + " \"" + earth.key + "\"");
	}
}
