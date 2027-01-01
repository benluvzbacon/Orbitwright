package dev.orbitwright.registry;

import dev.orbitwright.Orbitwright;
import dev.orbitwright.moon.LunarPiece;
import dev.orbitwright.moon.LunarStructure;
import dev.orbitwright.moon.MoonChunkGenerator;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.structure.StructurePieceType;
import net.minecraft.world.gen.structure.StructureType;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.world.gen.GenerationStep;

public final class ModWorldGen {
	public static final StructureType<LunarStructure> LUNAR_SITE = Registry.register(Registries.STRUCTURE_TYPE, Orbitwright.id("lunar_site"), () -> LunarStructure.CODEC);
	public static final StructurePieceType LUNAR_PIECE = Registry.register(Registries.STRUCTURE_PIECE, Orbitwright.id("lunar_site"), (StructurePieceType.Simple) LunarPiece::new);

	public static void init() {
		Registry.register(Registries.CHUNK_GENERATOR, Orbitwright.id("moon"), MoonChunkGenerator.CODEC);
		Registry.register(Registries.CHUNK_GENERATOR, Orbitwright.id("alternate_earth"), dev.orbitwright.multiverse.AlienChunkGenerator.CODEC);
		for (String ore : new String[]{"titanium_ore", "palladium_ore"})
			BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Feature.UNDERGROUND_ORES, RegistryKey.of(RegistryKeys.PLACED_FEATURE, Orbitwright.id(ore)));
	}
}
