package dev.orbitwright.client.horizon;

import dev.orbitwright.horizon.LandTile;
import dev.orbitwright.space.Noise;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.biome.Biome;

/** Paints distant land the server has only measured: which blocks a biome is covered with, where trees stand, where snow lies. */
final class Biomes {
	/** Fourth byte of a colour: what the shader makes of it. Water has its depth there, 1 to {@link #DEEP}, and its tint as colour. */
	static final int PLAIN = 85 << 24, GRASSY = 170 << 24, CANOPY = 255 << 24, DEEP = 24;

	static boolean water(int color) {
		return color >>> 24 <= DEEP;
	}

	static int water(int tint, int depth) {
		return Math.clamp(depth, 1, DEEP) << 24 | tint & 0xFFFFFF;
	}

	private static final class Look {
		Biome biome;
		int ground, leaf, leaf2, water;
		float trees, wide = 2.7f;
		int low, high;
		boolean grassy, stony, bands, dunes, cone;
	}

	private final Look[] looks;
	private final int stone, dirt, snow, ice, sand, gravel;
	private final int[] terracotta;

	/** On the render thread, when a world appears: colours are looked up in the textures. */
	Biomes(ClientWorld world) {
		Registry<Biome> all = world.getRegistryManager().get(RegistryKeys.BIOME);
		stone = Tones.plain(Blocks.STONE);
		dirt = Tones.plain(Blocks.DIRT);
		snow = Tones.plain(Blocks.SNOW_BLOCK);
		ice = Tones.plain(Blocks.PACKED_ICE);
		sand = Tones.plain(Blocks.SAND);
		gravel = Tones.plain(Blocks.GRAVEL);
		int red = Tones.plain(Blocks.TERRACOTTA), orange = Tones.plain(Blocks.ORANGE_TERRACOTTA), yellow = Tones.plain(Blocks.YELLOW_TERRACOTTA), brown = Tones.plain(Blocks.BROWN_TERRACOTTA), deep = Tones.plain(Blocks.RED_TERRACOTTA), pale = Tones.plain(Blocks.WHITE_TERRACOTTA), grey = Tones.plain(Blocks.LIGHT_GRAY_TERRACOTTA);
		terracotta = new int[]{red, orange, red, red, yellow, red, orange, orange, brown, red, deep, red, pale, grey, red, orange};
		looks = new Look[all.size()];
		boolean flat = world.getLevelProperties().getHorizonShadingRatio() == 1;   // nothing grows on superflat worlds
		for (Biome b : all) {
			RegistryEntry<Biome> e = all.getEntry(b);
			Look l = looks[all.getRawId(b)] = look(e, all.getId(b) == null ? "" : all.getId(b).getPath());
			if (flat) l.trees = 0;
		}
	}

	private static Look trees(Look l, float density, int low, int high, Block leaf, int tint, Block other, int tint2) {
		l.trees = density;
		l.low = low;
		l.high = high;
		l.leaf = Tones.leaves(leaf, tint);
		l.leaf2 = other == null ? l.leaf : Tones.leaves(other, tint2);
		return l;
	}

	private Look look(RegistryEntry<Biome> e, String path) {
		Biome b = e.value();
		Look l = new Look();
		l.biome = b;
		l.water = b.getWaterColor();
		int grass = Tones.times(Tones.plain(Blocks.GRASS_BLOCK), b.getGrassColorAt(0, 0)), foliage = b.getFoliageColor(), birch = 0x80A755, spruce = 0x619961;
		l.ground = grass;
		l.grassy = true;
		l.leaf = l.leaf2 = Tones.leaves(Blocks.OAK_LEAVES, foliage);
		if (path.contains("badlands")) {
			l.ground = Tones.plain(Blocks.RED_SAND);
			l.bands = true;
			l.grassy = false;
			if (path.contains("wooded")) trees(l, .16f, 5, 7, Blocks.OAK_LEAVES, foliage, null, 0);
		} else if (path.contains("desert") || path.contains("beach") && !path.contains("snowy")) {
			l.ground = sand;
			l.grassy = false;
			l.dunes = true;
		} else if (path.contains("snowy_beach")) {
			l.ground = Tones.mix(sand, snow, .7f);
			l.grassy = false;
		} else if (path.contains("ice_spikes")) {
			l.ground = snow;
			l.grassy = false;
			l.trees = .05f;
			l.low = 6;
			l.high = 22;
			l.leaf = l.leaf2 = ice;
		} else if (path.contains("stony") || path.contains("gravelly") || path.contains("jagged") || path.contains("frozen_peaks")) {
			l.ground = path.contains("gravelly") ? Tones.mix(stone, gravel, .5f) : stone;
			l.stony = true;
			l.grassy = false;
		} else if (path.contains("mushroom")) {
			l.ground = Tones.plain(Blocks.MYCELIUM);
			trees(l, .03f, 5, 8, Blocks.RED_MUSHROOM_BLOCK, 0xFFFFFF, Blocks.BROWN_MUSHROOM_BLOCK, 0xFFFFFF);
			l.leaf = Tones.plain(Blocks.RED_MUSHROOM_BLOCK);
			l.leaf2 = Tones.plain(Blocks.BROWN_MUSHROOM_BLOCK);
		} else if (path.contains("cherry")) trees(l, .42f, 6, 9, Blocks.CHERRY_LEAVES, 0xFFFFFF, null, 0);
		else if (path.contains("dark_forest")) trees(l, .92f, 7, 10, Blocks.DARK_OAK_LEAVES, foliage, null, 0);
		else if (path.contains("birch")) trees(l, .58f, path.contains("old") ? 9 : 6, path.contains("old") ? 13 : 9, Blocks.BIRCH_LEAVES, birch, null, 0);
		else if (path.contains("old_growth")) trees(l, .66f, 12, 24, Blocks.SPRUCE_LEAVES, spruce, null, 0);
		else if (path.contains("taiga")) trees(l, .52f, 6, 11, Blocks.SPRUCE_LEAVES, spruce, null, 0);
		else if (path.contains("grove")) trees(l, .45f, 6, 11, Blocks.SPRUCE_LEAVES, spruce, null, 0);
		else if (path.contains("sparse_jungle")) trees(l, .20f, 6, 12, Blocks.JUNGLE_LEAVES, foliage, null, 0);
		else if (b != null && e.isIn(BiomeTags.IS_JUNGLE)) trees(l, .84f, 8, 22, Blocks.JUNGLE_LEAVES, foliage, null, 0);
		else if (path.contains("mangrove")) trees(l, .80f, 7, 12, Blocks.MANGROVE_LEAVES, 0x8DB127, null, 0);
		else if (path.contains("swamp")) trees(l, .34f, 5, 8, Blocks.OAK_LEAVES, foliage, null, 0);
		else if (path.contains("flower_forest")) trees(l, .32f, 5, 8, Blocks.OAK_LEAVES, foliage, Blocks.BIRCH_LEAVES, birch);
		else if (e.isIn(BiomeTags.IS_FOREST)) trees(l, .56f, 5, 8, Blocks.OAK_LEAVES, foliage, Blocks.BIRCH_LEAVES, birch);
		else if (e.isIn(BiomeTags.IS_SAVANNA)) trees(l, .07f, 5, 8, Blocks.ACACIA_LEAVES, foliage, null, 0);
		else if (path.contains("windswept_forest")) trees(l, .30f, 6, 10, Blocks.SPRUCE_LEAVES, spruce, Blocks.OAK_LEAVES, foliage);
		else if (path.contains("windswept")) {
			trees(l, .04f, 6, 9, Blocks.SPRUCE_LEAVES, spruce, null, 0);
			l.ground = Tones.mix(grass, stone, .22f);
		} else if (e.isIn(BiomeTags.IS_OCEAN) || e.isIn(BiomeTags.IS_RIVER)) l.trees = 0;
		else trees(l, .012f, 5, 7, Blocks.OAK_LEAVES, foliage, null, 0);
		if (e.isIn(BiomeTags.IS_MOUNTAIN)) l.stony = true;
		l.cone = path.contains("taiga") || path.contains("grove") || path.contains("old_growth_pine") || path.contains("old_growth_spruce") || path.contains("windswept") || path.contains("ice_spikes");
		if (path.contains("dark_forest") || path.contains("mangrove")) l.wide = 4;
		else if (path.contains("cherry") || path.contains("jungle") || path.contains("savanna")) l.wide = 3.6f;
		else if (path.contains("old_growth") && l.cone) l.wide = 3.4f;
		return l;
	}

	private static float random(int x, int z, int salt) {
		return (Noise.hash(x, salt, z) & 0xFFFF) / 65536f;
	}

	private static final int GAP = 6;

	/**
	 * The crown of a tree over this place, if there is one: height above the ground in the low byte, a number for the tree above it.
	 * One tree at most stands in every square of six blocks; it is round, or pointed where firs grow.
	 */
	private static int crown(Look l, float much, float x, float z) {
		int gx = MathHelper.floor(x / GAP), gz = MathHelper.floor(z / GAP), best = 0;
		float share = Math.min(1, much * 1.25f);
		for (int k = -1; k <= 1; k++) for (int i = -1; i <= 1; i++) {
			int a = gx + i, b = gz + k;
			if (random(a, b, 3) >= share) continue;
			float dx = (a + .2f + .6f * random(a, b, 11)) * GAP - x, dz = (b + .2f + .6f * random(a, b, 12)) * GAP - z, r = l.wide * (.8f + .4f * random(a, b, 13)), d = (float) Math.sqrt(dx * dx + dz * dz) / r;
			if (d >= 1) continue;
			float tall = l.low + (l.high - l.low) * random(a, b, 6);
			int up = Math.max(1, Math.round(l.cone ? 2 + (tall - 1) * (1 - d) : tall - d * d * 2.6f));
			if (up > (best & 255)) best = Math.min(255, up) | (Noise.hash(a, 7, b) & 0xFFFF) << 8;
		}
		return best;
	}

	/** Biomes do not change the colour of the water from one block to the next. */
	private int tint(LandTile in, int i, int k, int reach) {
		int r = 0, g = 0, b = 0;
		for (int q = -1; q <= 1; q++) for (int p = -1; p <= 1; p++) {
			int id = in.biome[MathHelper.clamp(k + q * reach, 0, LandTile.SIZE - 1) * LandTile.SIZE + MathHelper.clamp(i + p * reach, 0, LandTile.SIZE - 1)] & 0xFFFF, c = (id < looks.length ? looks[id] : looks[0]).water;
			r += c >> 16 & 255;
			g += c >> 8 & 255;
			b += c & 255;
		}
		return r / 9 << 16 | g / 9 << 8 | b / 9;
	}

	/** Turns measurements into the heights and colours of one tile. Any thread. */
	void paint(LandTile in, int level, int tx, int tz, short[] height, int[] color) {
		int n = LandTile.SIZE, cell = LandTile.cell(level);
		BlockPos.Mutable pos = new BlockPos.Mutable();
		for (int k = 0; k < n; k++) for (int i = 0; i < n; i++) {
			int at = k * n + i, h = in.height[at], x = (tx * n + i) * cell, z = (tz * n + k) * cell, id = in.biome[at] & 0xFFFF;
			Look l = id < looks.length ? looks[id] : looks[0];
			int deep = in.water[at] & 255;
			boolean cold = l.biome.isCold(pos.set(x, h, z));
			if (deep > 0) {
				if (cold) {
					height[at] = (short) h;
					color[at] = PLAIN | Tones.mix(ice, snow, .4f + .3f * random(x, z, 5));
					continue;
				}
				height[at] = (short) h;
				color[at] = water(tint(in, i, k, Math.max(1, 12 / cell)), deep);
				continue;
			}
			// how steep it is here, from the neighbours
			int west = in.height[i > 0 ? at - 1 : at], east = in.height[i < n - 1 ? at + 1 : at], north = in.height[k > 0 ? at - n : at], south = in.height[k < n - 1 ? at + n : at];
			float steep = Math.max(Math.abs(east - west), Math.abs(south - north)) / (float) (cell * 2);
			boolean shore = Math.min(Math.min(in.water[i > 0 ? at - 1 : at], in.water[i < n - 1 ? at + 1 : at]), Math.min(in.water[k > 0 ? at - n : at], in.water[k < n - 1 ? at + n : at])) != 0;
			float mottle = (.95f + .10f * random(x, z, 1)) * (.93f + .14f * Noise.at(x / 46f, 1, z / 46f, 33));      // meadows are not all the same
			int c = l.ground, kind = l.grassy ? GRASSY : PLAIN;
			if (l.bands && (steep > .55f || h > 90)) {
				c = terracotta[Math.floorMod(h / 2 + (int) (Noise.at(x / 260f, 0, z / 260f, 9) * 3), terracotta.length)];
				kind = PLAIN;
			}
			if (l.stony && steep > (cold ? .95f : .75f) && !l.bands) {
				c = Tones.mix(stone, dirt, .08f);
				kind = PLAIN;
			} else if (cold) {
				c = Tones.mix(snow, l.ground, l.trees > .2f ? .10f : .03f);
				kind = PLAIN;
			}
			if (shore && l.grassy && !cold) c = Tones.mix(c, sand, .25f);
			int up = 0;
			if (l.trees > 0 && steep < 1.6f) {
				float clump = l.trees * (.75f + .5f * Noise.at(x / 90f, 3, z / 90f, 21)), much = l.trees > .3f ? clump + .12f : clump;
				if (cell <= 8) {
					// with small cells one can tell the trees apart
					int tree = crown(l, much, x + cell * .5f, z + cell * .5f);
					if (tree != 0) {
						up = tree & 255;
						int of = tree >>> 8 & 0xFFFF, leaf = (of & 255) < 90 ? l.leaf2 : l.leaf;
						c = Tones.scale(cold ? Tones.mix(leaf, snow, .62f) : leaf, .84f + .32f * (of >>> 8) / 255f);
						kind = CANOPY;
					} else if (l.trees > .3f) c = Tones.scale(c, .80f);           // shade between the trees
				} else {
					float share = Math.min(.95f, much), lumps = random(x, z, 3);
					up = Math.round((l.low + (l.high - l.low) * lumps) * (lumps < share ? .95f : .25f) * Math.min(1, share * 1.5f));
					int leaf = random(x, z, 7) < .35f ? l.leaf2 : l.leaf;
					c = Tones.mix(c, cold ? Tones.mix(leaf, snow, .62f) : leaf, Math.min(1, share * (.8f + .4f * lumps)));
					if (share > .3f) kind = CANOPY;
				}
			}
			height[at] = (short) (h + up);
			color[at] = kind | Tones.scale(c, mottle);
		}
	}
}
