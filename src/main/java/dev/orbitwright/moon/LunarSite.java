package dev.orbitwright.moon;

import com.mojang.serialization.Codec;
import dev.orbitwright.Orbitwright;
import dev.orbitwright.space.Noise;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.structure.StructureSet;
import net.minecraft.util.StringIdentifiable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.gen.chunk.placement.RandomSpreadStructurePlacement;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Places people have left on the Moon, and where in its chunk each of them stands: on the most level ground around. */
public enum LunarSite implements StringIdentifiable {
	LANDING("lunar_landing_site", 21, 13, 21), STATION("lunar_research_station", 29, 13, 25), FACILITY("lunar_foundry", 41, 22, 33);

	public static final Codec<LunarSite> CODEC = StringIdentifiable.createCodec(LunarSite::values);
	/** The ground is levelled this far around a site. */
	public static final int SLOPE = 7;

	public final String key;
	public final int width, height, depth;
	public final RegistryKey<StructureSet> set;

	LunarSite(String key, int width, int height, int depth) {
		this.key = key;
		this.width = width;
		this.height = height;
		this.depth = depth;
		set = RegistryKey.of(RegistryKeys.STRUCTURE_SET, Orbitwright.id(key));
	}

	@Override
	public String asString() {
		return key;
	}

	private Optional<RandomSpreadStructurePlacement> spread(Registry<StructureSet> sets) {
		StructureSet s = sets.get(set);
		return s != null && s.placement() instanceof RandomSpreadStructurePlacement spread ? Optional.of(spread) : Optional.empty();
	}

	/** Chunks the game may put this kind of site into, in the nine placement regions around a chunk. */
	List<ChunkPos> chunks(Registry<StructureSet> sets, long seed, int x, int z) {
		List<ChunkPos> out = new ArrayList<>();
		spread(sets).ifPresent(s -> {
			for (int i = -1; i <= 1; i++) for (int k = -1; k <= 1; k++) out.add(s.getStartChunk(seed, x + i * s.getSpacing(), z + k * s.getSpacing()));
		});
		return out;
	}

	/** Does a bigger site stand so near that this one would be in its way? */
	boolean crowded(ChunkPos at, Registry<StructureSet> sets, long seed) {
		for (int i = ordinal() + 1; i < values().length; i++) for (ChunkPos c : values()[i].chunks(sets, seed, at.x, at.z)) {
			if (Math.max(Math.abs(c.x - at.x), Math.abs(c.z - at.z)) < 10) return true;
		}
		return false;
	}

	/** Middle of the site at the height of its floor, and the way it faces. */
	public record Seat(BlockPos pos, Direction facing) { }

	public Seat seat(ChunkPos chunk, LunarTerrain land) {
		int cx = chunk.getStartX() + 8, cz = chunk.getStartZ() + 8, r = Math.max(width, depth) / 2;
		float best = Float.MAX_VALUE, level = 0;
		int bx = cx, bz = cz;
		for (int i = -4; i <= 4; i++) for (int k = -4; k <= 4; k++) {
			int x = cx + i * 10, z = cz + k * 10;
			float low = Float.MAX_VALUE, high = -Float.MAX_VALUE, sum = 0;
			for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) {
				float h = land.height(x + a * r / 2f, z + b * r / 2f);
				low = Math.min(low, h);
				high = Math.max(high, h);
				sum += h;
			}
			float rough = high - low + (Math.abs(i) + Math.abs(k)) * .12f;
			LunarTerrain.Pit pit = land.pitNear(x, z);
			if (pit != null && MathHelper.hypot(pit.x() - x, pit.z() - z) < r + 22) rough += 40;
			if (rough >= best) continue;
			best = rough;
			level = sum / 25;
			bx = x;
			bz = z;
		}
		return new Seat(new BlockPos(bx, Math.round(level), bz), Direction.fromHorizontal(Noise.hash(chunk.x, 555, chunk.z) & 3));
	}
}
