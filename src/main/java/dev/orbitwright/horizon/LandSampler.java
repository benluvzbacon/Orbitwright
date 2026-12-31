package dev.orbitwright.horizon;

import dev.orbitwright.mixin.RangeChoiceAccessor;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.StringIdentifiable;
import net.minecraft.util.dynamic.CodecHolder;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.Heightmap;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.source.BiomeSource;
import net.minecraft.world.biome.source.util.MultiNoiseUtil;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.chunk.NoiseChunkGenerator;
import net.minecraft.world.gen.densityfunction.DensityFunction;
import net.minecraft.world.gen.densityfunction.DensityFunctionTypes;
import net.minecraft.world.gen.noise.NoiseConfig;
import net.minecraft.world.gen.noise.NoiseRouter;

import java.util.HashMap;
import java.util.Map;

/**
 * How high the ground of a world is and what grows there, asked from the generator without making a chunk.
 * Safe to use from any thread: each one works on its own simplified copy of the generator's formula. The copy has no caves, which
 * nobody sees from afar, and works out what is the same for a whole column only once; that makes it several times faster.
 */
final class LandSampler {
	static final int UNKNOWN = Integer.MIN_VALUE;
	private final ServerWorld world;
	private final ChunkGenerator generator;
	private final NoiseConfig noise;
	private final BiomeSource source;
	private final Registry<Biome> biomes;
	private final boolean shaped;
	private final int low, high;
	final int sea;

	/** What one thread uses. */
	private final class Own {
		final DensityFunction depth, density;
		final MultiNoiseUtil.MultiNoiseSampler climate;

		Own() {
			Lighter l = new Lighter();
			NoiseRouter r = noise.getNoiseRouter();
			depth = r.depth().apply(l);
			density = r.finalDensity().apply(l);
			climate = new MultiNoiseUtil.MultiNoiseSampler(r.temperature().apply(l), r.vegetation().apply(l), r.continents().apply(l), r.erosion().apply(l), depth, r.ridges().apply(l), noise.getMultiNoiseSampler().spawnTarget());
		}
	}

	private final ThreadLocal<Own> own = ThreadLocal.withInitial(Own::new);

	/** Takes the caves out of the formula and puts a memory where the generator would have one. */
	private static final class Lighter implements DensityFunction.DensityFunctionVisitor {
		private final Map<DensityFunction, DensityFunction> columns = new HashMap<>();

		@Override
		public DensityFunction apply(DensityFunction f) {
			if (f instanceof RangeChoiceAccessor c) {
				if (c.orbitwright$max() == 1.5625) return c.orbitwright$input();       // solid ground or caves: the ground
				DensityFunction in = c.orbitwright$inRange();
				if (in.minValue() == in.maxValue() && in.minValue() >= 60) return SOLID;    // thin tunnels, 64 where there are none
			}
			if (f instanceof DensityFunctionTypes.RegistryEntryHolder h) return h.function().value();
			if (f instanceof DensityFunctionTypes.Wrapper w) {
				String kind = ((StringIdentifiable) (Object) w.type()).asString();
				if (kind.equals("flat_cache") || kind.equals("cache_2d")) return columns.computeIfAbsent(w.wrapped(), k -> new Column(k, kind.equals("flat_cache")));
				return w.wrapped();
			}
			return f;
		}
	}

	/** Stands where no tunnel is. Its range says that it could be anything, or the game would warn that asking it is pointless. */
	private static final DensityFunction SOLID = new Column(null, false) {
		@Override
		public double sample(NoisePos pos) {
			return 64;
		}

		@Override
		public double minValue() {
			return -1_000_000;
		}

		@Override
		public double maxValue() {
			return 1_000_000;
		}
	};

	/** A part of the formula that does not depend on the height. */
	private static class Column implements DensityFunction {
		private final DensityFunction of;
		private final boolean coarse;
		private int x = UNKNOWN, z = UNKNOWN;
		private double value;

		Column(DensityFunction of, boolean coarse) {
			this.of = of;
			this.coarse = coarse;
		}

		@Override
		public double sample(NoisePos pos) {
			int px = pos.blockX(), pz = pos.blockZ();
			if (coarse) {
				px &= ~3;
				pz &= ~3;
			}
			if (px != x || pz != z) {
				value = of.sample(new UnblendedNoisePos(px, 0, pz));
				x = px;
				z = pz;
			}
			return value;
		}

		@Override
		public void fill(double[] densities, EachApplier applier) {
			applier.fill(densities, this);
		}

		@Override
		public DensityFunction apply(DensityFunctionVisitor visitor) {
			return visitor.apply(this);
		}

		@Override
		public double minValue() {
			return of.minValue();
		}

		@Override
		public double maxValue() {
			return of.maxValue();
		}

		@Override
		public CodecHolder<? extends DensityFunction> getCodecHolder() {
			throw new UnsupportedOperationException("only for sampling");
		}
	}

	LandSampler(ServerWorld world) {
		this.world = world;
		generator = world.getChunkManager().getChunkGenerator();
		noise = world.getChunkManager().getNoiseConfig();
		source = generator.getBiomeSource();
		biomes = world.getRegistryManager().get(RegistryKeys.BIOME);
		low = world.getBottomY();
		high = world.getTopY() - 1;
		sea = world.isFlat() ? low : generator.getSeaLevel();
		shaped = generator instanceof NoiseChunkGenerator;
	}

	/** Where the terrain would lie without any overhangs: the depth falls by one every 128 blocks. */
	int guess(int x, int z) {
		if (!shaped) return UNKNOWN + 1;
		return 64 + (int) (own.get().depth.sample(new DensityFunction.UnblendedNoisePos(x, 64, z)) * 128);
	}

	/**
	 * Height of the top side of the highest solid block. The density falls almost evenly around the surface, so two or three
	 * samples usually suffice.
	 * @param near  height of a place close by, or {@link #UNKNOWN}
	 * @param exact a remaining gap of so many blocks is good enough
	 */
	int ground(int x, int z, int near, int exact) {
		if (!shaped) return generator.getHeight(x, z, Heightmap.Type.OCEAN_FLOOR_WG, world, noise);
		DensityFunction density = own.get().density;
		int solid = low, air = high, y = MathHelper.clamp(near == UNKNOWN ? guess(x, z) : near, low + 1, high - 1);
		double inside = 0, outside = 0;
		for (int i = 0; i < 40 && air - solid > 1; i++) {
			double d = density.sample(new DensityFunction.UnblendedNoisePos(x, y, z));
			if (d > 0) {
				solid = y;
				inside = d;
			} else {
				air = y;
				outside = -d;
			}
			if (inside > 0 && outside > 0) {
				double cut = solid + (air - solid) * inside / (inside + outside);
				if (air - solid <= exact) return (int) Math.round(cut) + 1;
				y = MathHelper.clamp((int) Math.round(cut), solid + 1, air - 1);
			} else {
				int step = MathHelper.clamp((int) (Math.abs(d) * 14), 3, 24);
				y = d > 0 ? Math.min(air - 1, y + step) : Math.max(solid + 1, y - step);
			}
		}
		return solid + 1;
	}

	/** Index of the biome in the registry both sides share. Asked high above the ground, so no cave is picked. */
	int biome(int x, int z) {
		return biomes.getRawId(source.getBiome(x >> 2, 80, z >> 2, shaped ? own.get().climate : noise.getMultiNoiseSampler()).value());
	}
}
