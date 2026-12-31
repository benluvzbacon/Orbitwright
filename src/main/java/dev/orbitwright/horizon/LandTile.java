package dev.orbitwright.horizon;

import java.util.Arrays;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/** A square of {@value #SIZE} × {@value #SIZE} samples of distant land. Every level has cells twice as large as the one before. */
public final class LandTile {
	public static final int SIZE = 64, LEVELS = 6, CELL = 2;
	/** Tiles along the edge of the square around the player that exist on one level. */
	public static final int WINDOW = 8;
	private static final int BYTES = SIZE * SIZE * 5;

	/** Blocks along the edge of one cell. */
	public static int cell(int level) {
		return CELL << level;
	}

	/** Top of the ground or of the water over it. */
	public final short[] height = new short[SIZE * SIZE];
	/** Depth of the water, 0 on land. */
	public final byte[] water = new byte[SIZE * SIZE];
	public final short[] biome = new short[SIZE * SIZE];

	/** Neighbours differ little, so the differences are stored: they pack to a fifth. */
	public byte[] pack() {
		byte[] raw = new byte[BYTES];
		int n = SIZE * SIZE;
		for (int i = 0; i < n; i++) {
			int before = i % SIZE > 0 ? height[i - 1] : i > 0 ? height[i - SIZE] : 0, d = height[i] - before;
			raw[i] = (byte) (d >> 8);
			raw[n + i] = (byte) d;
			raw[2 * n + i] = water[i];
			raw[3 * n + i] = (byte) (biome[i] >> 8);
			raw[4 * n + i] = (byte) biome[i];
		}
		Deflater z = new Deflater(6);
		z.setInput(raw);
		z.finish();
		byte[] out = new byte[BYTES + 128];
		int size = 0;
		while (!z.finished() && size < out.length) size += z.deflate(out, size, out.length - size);
		z.end();
		return Arrays.copyOf(out, size);
	}

	/** @return null when these are not the bytes of a tile */
	public static LandTile unpack(byte[] packed) {
		byte[] raw = new byte[BYTES];
		Inflater z = new Inflater();
		z.setInput(packed);
		int at = 0;
		try {
			for (int got; at < BYTES && (got = z.inflate(raw, at, BYTES - at)) > 0; ) at += got;
		} catch (DataFormatException e) {
			return null;
		} finally {
			z.end();
		}
		if (at < BYTES) return null;
		LandTile t = new LandTile();
		int n = SIZE * SIZE;
		for (int i = 0; i < n; i++) {
			int before = i % SIZE > 0 ? t.height[i - 1] : i > 0 ? t.height[i - SIZE] : 0;
			t.height[i] = (short) (before + (raw[i] << 8 | raw[n + i] & 255));
			t.water[i] = raw[2 * n + i];
			t.biome[i] = (short) (raw[3 * n + i] << 8 | raw[4 * n + i] & 255);
		}
		return t;
	}
}
