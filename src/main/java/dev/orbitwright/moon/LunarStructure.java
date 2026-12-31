package dev.orbitwright.moon;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.orbitwright.registry.ModWorldGen;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.world.gen.structure.Structure;
import net.minecraft.world.gen.structure.StructureType;

import java.util.Optional;

public final class LunarStructure extends Structure {
	public static final MapCodec<LunarStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(configCodecBuilder(i), LunarSite.CODEC.fieldOf("site").forGetter(s -> s.site)).apply(i, LunarStructure::new));
	private final LunarSite site;

	public LunarStructure(Config config, LunarSite site) {
		super(config);
		this.site = site;
	}

	@Override
	protected Optional<StructurePosition> getStructurePosition(Context context) {
		if (site.crowded(context.chunkPos(), context.dynamicRegistryManager().get(RegistryKeys.STRUCTURE_SET), context.seed())) return Optional.empty();
		LunarSite.Seat seat = site.seat(context.chunkPos(), MoonChunkGenerator.terrain(context.noiseConfig()));
		return Optional.of(new StructurePosition(seat.pos(), pieces -> pieces.addPiece(new LunarPiece(site, seat))));
	}

	@Override
	public StructureType<?> getType() {
		return ModWorldGen.LUNAR_SITE;
	}
}
