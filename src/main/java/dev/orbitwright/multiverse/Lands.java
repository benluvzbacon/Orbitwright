package dev.orbitwright.multiverse;

import dev.orbitwright.registry.ModBlocks;
import dev.orbitwright.registry.ModItems;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.item.Item;

/** What the ground of each Earth is made of. */
public final class Lands {
	public static BlockState ground(Earth e) {
		return (switch (e) {
			case HOME -> Blocks.GRASS_BLOCK;
			case CINDER -> ModBlocks.ASH;
			case VIRIDIA -> ModBlocks.LUMEN_MOSS;
			case RIME -> Blocks.SNOW_BLOCK;
			case PRISMA -> ModBlocks.PRISM_SAND;
		}).getDefaultState();
	}

	public static BlockState rock(Earth e) {
		return (switch (e) {
			case HOME -> Blocks.STONE;
			case CINDER -> ModBlocks.CINDER_ROCK;
			case VIRIDIA -> ModBlocks.VIRIDIAN_ROCK;
			case RIME -> ModBlocks.RIME_ROCK;
			case PRISMA -> ModBlocks.PRISMITE;
		}).getDefaultState();
	}

	public static BlockState ore(Earth e) {
		return (switch (e) {
			case HOME -> Blocks.DIAMOND_ORE;
			case CINDER -> ModBlocks.EMBER_ORE;
			case VIRIDIA -> ModBlocks.LUMEN_ORE;
			case RIME -> ModBlocks.CRYON_ORE;
			case PRISMA -> ModBlocks.PRISM_ORE;
		}).getDefaultState();
	}

	/** The rare thing that is found nowhere else. */
	public static Item crystal(Earth e) {
		return switch (e) {
			case HOME -> ModItems.RIFT_SHARD;
			case CINDER -> ModItems.EMBER_CRYSTAL;
			case VIRIDIA -> ModItems.LUMEN_SPORE;
			case RIME -> ModItems.CRYON_CRYSTAL;
			case PRISMA -> ModItems.PRISM_CRYSTAL;
		};
	}
}
