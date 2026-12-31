package dev.orbitwright.client.horizon;

import dev.orbitwright.Orbitwright;
import dev.orbitwright.horizon.LandTile;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.fluid.FluidState;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.chunk.WorldChunk;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/**
 * Places the player has really been to, as they looked from above: their buildings, too. Kept in small files next to the game's
 * own settings, one per 8 × 8 chunks, so they are still seen from afar after a restart.
 */
final class Memories {
	/** Chunks along the edge of one file, cells along the edge of a chunk, and how many levels of the land look here. */
	static final int CHUNKS = 8, CELLS = 8, SIZE = LandTile.SIZE, LEVELS = 4;
	private static final int BYTES = 8 + SIZE * SIZE * 6;

	/** One square of the finest level. */
	static final class Area {
		/** Only there once something is known: most squares have never been visited. */
		short[] height;
		int[] color;
		/** Which chunks are known, one bit each. */
		long known;
		volatile boolean changed, empty = true;

		boolean knows(int chunk) {
			return (known >> chunk & 1) != 0;
		}

		synchronized void open() {
			if (height != null) return;
			height = new short[SIZE * SIZE];
			color = new int[SIZE * SIZE];
		}
	}

	private final Path folder;
	private final ExecutorService disk;
	private final Map<Long, Area> areas = new LinkedHashMap<>(64, .75f, true);

	Memories(Path folder, ExecutorService disk) {
		this.folder = folder;
		this.disk = disk;
	}

	private Path file(long key) {
		return folder.resolve((int) (key >> 32) + "." + (int) key + ".land");
	}

	/** Any thread; reads the file when it is asked for the first time. */
	Area area(int tx, int tz) {
		long key = (long) tx << 32 | tz & 0xFFFFFFFFL;
		synchronized (areas) {
			Area a = areas.get(key);
			if (a != null) return a;
		}
		Area read = read(key);
		synchronized (areas) {
			Area a = areas.putIfAbsent(key, read);
			return a != null ? a : read;
		}
	}

	private Area read(long key) {
		Area a = new Area();
		Path f = file(key);
		if (!Files.exists(f)) return a;
		try {
			byte[] raw = new byte[BYTES];
			Inflater z = new Inflater();
			z.setInput(Files.readAllBytes(f));
			int at = 0;
			for (int got; at < BYTES && (got = z.inflate(raw, at, BYTES - at)) > 0; ) at += got;
			z.end();
			if (at < BYTES) return a;
			ByteBuffer b = ByteBuffer.wrap(raw);
			a.open();
			a.known = b.getLong();
			for (int i = 0; i < a.height.length; i++) a.height[i] = b.getShort();
			for (int i = 0; i < a.color.length; i++) a.color[i] = b.getInt();
			a.empty = false;
		} catch (IOException | java.util.zip.DataFormatException e) {
			Orbitwright.LOGGER.warn("Unreadable land {}: {}", f.getFileName(), e.toString());
		}
		return a;
	}

	private void write(long key, Area a) {
		a.changed = false;
		ByteBuffer b = ByteBuffer.allocate(BYTES);
		synchronized (a) {
			b.putLong(a.known);
			for (short h : a.height) b.putShort(h);
			for (int c : a.color) b.putInt(c);
		}
		Deflater z = new Deflater(6);
		z.setInput(b.array());
		z.finish();
		byte[] out = new byte[BYTES + 256];
		int n = 0;
		while (!z.finished() && n < out.length) n += z.deflate(out, n, out.length - n);
		z.end();
		try {
			Files.createDirectories(folder);
			Files.write(file(key), java.util.Arrays.copyOf(out, n));
		} catch (IOException e) {
			Orbitwright.LOGGER.warn("Could not remember the land at {}: {}", file(key).getFileName(), e.toString());
		}
	}

	/** Writes what has changed; forgets what has not been needed for long. */
	void save(boolean all) {
		synchronized (areas) {
			for (Map.Entry<Long, Area> e : areas.entrySet()) if (e.getValue().changed) disk.execute(() -> write(e.getKey(), e.getValue()));
			var it = areas.entrySet().iterator();
			while (areas.size() > 2500 && it.hasNext()) if (!it.next().getValue().changed || all) it.remove();
		}
	}

	/** Looks at a loaded chunk from above. Render thread. @return whether anything is different now */
	boolean see(ClientWorld world, WorldChunk chunk) {
		ChunkPos cp = chunk.getPos();
		Area a = area(Math.floorDiv(cp.x, CHUNKS), Math.floorDiv(cp.z, CHUNKS));
		int cx = Math.floorMod(cp.x, CHUNKS), cz = Math.floorMod(cp.z, CHUNKS), index = cz * CHUNKS + cx, bottom = world.getBottomY();
		Heightmap top = chunk.getHeightmap(Heightmap.Type.MOTION_BLOCKING);
		BlockPos.Mutable pos = new BlockPos.Mutable();
		boolean changed = !a.knows(index);
		a.open();
		int wide = 16 / CELLS;
		int[] waters = new int[CELLS * CELLS / 4];                               // colour of the water, asked once for 4 × 4 blocks: the question is a slow one
		java.util.Arrays.fill(waters, -1);
		for (int k = 0; k < CELLS; k++) for (int i = 0; i < CELLS; i++) {
			int[] high = new int[4];
			int r = 0, g = 0, b = 0, wr = 0, wg = 0, wb = 0, deeps = 0, water = 0, leaves = 0, green = 0, n = 0;
			for (int q = 0; q < 4; q++) {
				int x = i * wide + (q & 1), z = k * wide + (q >> 1), y = top.get(x, z);
				pos.set(cp.getStartX() + x, y - 1, cp.getStartZ() + z);
				high[q] = y;
				if (y <= bottom) continue;
				BlockState s = chunk.getBlockState(pos);
				FluidState f = s.getFluidState();
				if (f.isIn(FluidTags.WATER)) {
					int deep = 1, part = k / 2 * (CELLS / 2) + i / 2;
					if (waters[part] < 0) waters[part] = Tones.water(world, pos);
					int w = waters[part];
					while (deep < Biomes.DEEP && chunk.getFluidState(pos.move(0, -1, 0)).isIn(FluidTags.WATER)) deep++;
					deeps += deep;
					wr += w >> 16 & 255;
					wg += w >> 8 & 255;
					wb += w & 255;
					water++;
				} else {
					BlockState over = chunk.getBlockState(pos.up());
					if (over.isOf(Blocks.SNOW)) s = Blocks.SNOW_BLOCK.getDefaultState();
					int c = Tones.at(world, s, pos);
					if (s.isIn(BlockTags.LEAVES)) leaves++;
					else if (s.isOf(Blocks.GRASS_BLOCK) || s.isIn(BlockTags.DIRT)) green++;
					r += c >> 16 & 255;
					g += c >> 8 & 255;
					b += c & 255;
				}
				n++;
			}
			int at = (cz * CELLS + k) * SIZE + cx * CELLS + i;
			short h = Horizon.NOTHING;
			int color = 0;
			if (n > 0) {
				java.util.Arrays.sort(high);
				h = (short) high[water > 2 ? 1 : 2];                             // rather the higher ones: a tower stays a tower
				int dry = Math.max(1, n - water);
				color = water * 2 > n ? Biomes.water(wr / water << 16 | wg / water << 8 | wb / water, deeps / water) : (leaves > 1 ? Biomes.CANOPY : green > 1 ? Biomes.GRASSY : Biomes.PLAIN) | r / dry << 16 | g / dry << 8 | b / dry;
			}
			if (a.height[at] != h || a.color[at] != color) {
				synchronized (a) {
					a.height[at] = h;
					a.color[at] = color;
				}
				changed = true;
			}
		}
		if (changed) {
			a.known |= 1L << index;
			a.changed = true;
			a.empty = false;
		}
		return changed;
	}

	/** Lays what is remembered over a tile of one of the finer levels. Worker threads. */
	void over(int level, int tx, int tz, short[] height, int[] color) {
		if (level >= LEVELS) return;
		int side = 1 << level, cells = SIZE >> level;                         // areas along the edge of the tile, cells of the tile per area
		for (int az = 0; az < side; az++) for (int ax = 0; ax < side; ax++) {
			Area a = area(tx * side + ax, tz * side + az);
			if (a.empty) continue;
			for (int k = 0; k < cells; k++) for (int i = 0; i < cells; i++) {
				int fx = i << level, fz = k << level;
				if (!a.knows((fz / CELLS) * CHUNKS + fx / CELLS)) continue;
				int n = 0, sum = 0, max = Integer.MIN_VALUE, r = 0, g = 0, b = 0, kinds = 0, wet = 0, wr = 0, wg = 0, wb = 0, deeps = 0;
				for (int q = 0; q < side; q++) for (int p = 0; p < side; p++) {
					int at = (fz + q) * SIZE + fx + p, h = a.height[at], c = a.color[at];
					if (h == Horizon.NOTHING) continue;
					sum += h;
					max = Math.max(max, h);
					n++;
					if (Biomes.water(c)) {
						wr += c >> 16 & 255;
						wg += c >> 8 & 255;
						wb += c & 255;
						deeps += c >>> 24;
						wet++;
						continue;
					}
					r += c >> 16 & 255;
					g += c >> 8 & 255;
					b += c & 255;
					kinds += c >>> 24;
				}
				int to = (az * cells + k) * SIZE + ax * cells + i;
				if (n == 0) {
					height[to] = Horizon.NOTHING;
					continue;
				}
				if (wet * 2 > n) {
					height[to] = (short) (sum / n);
					color[to] = Biomes.water(wr / wet << 16 | wg / wet << 8 | wb / wet, deeps / wet);
					continue;
				}
				height[to] = (short) (level == 0 ? sum : (sum / n + max) / 2);
				int dry = n - wet, kind = kinds / dry < 128 ? Biomes.PLAIN : kinds / dry < 213 ? Biomes.GRASSY : Biomes.CANOPY;
				color[to] = kind | r / dry << 16 | g / dry << 8 | b / dry;
			}
		}
	}
}
