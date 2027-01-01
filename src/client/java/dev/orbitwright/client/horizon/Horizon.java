package dev.orbitwright.client.horizon;

import dev.orbitwright.multiverse.Homes;
import dev.orbitwright.client.space.Luna;
import dev.orbitwright.config.OwConfig;
import dev.orbitwright.horizon.HorizonServer;
import dev.orbitwright.horizon.LandTile;
import dev.orbitwright.moon.LunarTerrain;
import dev.orbitwright.net.LandPayload;
import dev.orbitwright.net.LandRequestPayload;
import dev.orbitwright.space.Voyage;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.Util;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.*;

/**
 * Land far beyond the render distance. Squares of samples of six sizes around the camera, each covering twice as much as the one
 * before: heights and colours come from the server's generator, from what the player has seen, or on the Moon from its formula.
 */
public final class Horizon {
	static final short NOTHING = Short.MIN_VALUE;
	static final int LEVELS = LandTile.LEVELS, SIZE = LandTile.SIZE, WINDOW = LandTile.WINDOW;

	/** One square, ready for the graphics card. */
	static final class Made {
		final int level, x, z;
		final short[] height;
		final int[] color;
		int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
		/** Quarters that are nothing but level water, one bit each: they are drawn as a plane. */
		int calm;
		/** When it was handed to the graphics card. */
		long since;

		Made(int level, int x, int z, short[] height, int[] color) {
			this.level = level;
			this.x = x;
			this.z = z;
			this.height = height;
			this.color = color;
			for (short h : height) if (h != NOTHING) {
				low = Math.min(low, h);
				high = Math.max(high, h);
			}
			for (int q = 0; q < 4; q++) if (calm((q & 1) * SIZE / 2, (q >> 1) * SIZE / 2)) calm |= 1 << q;
		}

		private boolean calm(int x0, int z0) {
			short h = height[z0 * SIZE + x0];
			if (h == NOTHING) return false;
			for (int k = 0; k < SIZE / 2; k++) for (int i = 0; i < SIZE / 2; i++) {
				int at = (z0 + k) * SIZE + x0 + i;
				if (height[at] != h || !Biomes.water(color[at])) return false;
			}
			return true;
		}
	}

	private static final ExecutorService WORKERS = Executors.newFixedThreadPool(MathHelper.clamp(Runtime.getRuntime().availableProcessors() / 4, 1, 5), r -> {
		Thread t = new Thread(r, "Distant land");
		t.setDaemon(true);
		t.setPriority(Thread.MIN_PRIORITY);
		return t;
	});
	private static final ExecutorService DISK = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "Distant land files");
		t.setDaemon(true);
		return t;
	});

	@Nullable private static ClientWorld world;
	@Nullable private static Biomes biomes;
	@Nullable private static Memories memories;
	private static boolean moon, asks;
	/** Measured by the server, not painted yet: kept so that what the player builds can be laid over it again. */
	private static final Map<Long, LandTile> MEASURED = lru(1000);
	private static final Map<Long, Made> READY = lru(700);
	private static final Map<Long, Long> ASKED = new HashMap<>();
	private static final Set<Long> WORKING = new HashSet<>();
	private static final Queue<Made> FINISHED = new ConcurrentLinkedQueue<>();
	private static final LinkedHashSet<Long> SEEN = new LinkedHashSet<>();
	private static final Set<Long> STALE = new HashSet<>();
	private static int age, walk;
	private static final Grid GRID = new Grid();

	private static <T> Map<Long, T> lru(int size) {
		return new LinkedHashMap<>(256, .75f, true) {
			@Override
			protected boolean removeEldestEntry(Map.Entry<Long, T> eldest) {
				return size() > size;
			}
		};
	}

	static long key(int level, int x, int z) {
		return (long) level << 60 | (long) (x & 0x3FFFFFFF) << 30 | z & 0x3FFFFFFFL;
	}

	private static int keyX(long key) {
		return (int) (key << 4 >> 34);
	}

	private static int keyZ(long key) {
		return (int) (key << 34 >> 34);
	}

	public static void init() {
		ClientPlayNetworking.registerGlobalReceiver(LandPayload.ID, (p, context) -> accept(p));
		ClientChunkEvents.CHUNK_LOAD.register((w, chunk) -> {
			if (w == world || world == null) SEEN.add(chunk.getPos().toLong());
		});
		ClientChunkEvents.CHUNK_UNLOAD.register((w, chunk) -> {
			if (w == world && memories != null && Tones.of(net.minecraft.block.Blocks.STONE.getDefaultState()) != null) see(chunk);
		});
	}

	/** After textures were loaded again. */
	public static void reload() {
		Tones.clear();
		if (world != null) leave();
	}

	/** Another Horizon mod draws the Overworld already. */
	private static final boolean OTHER = FabricLoader.getInstance().isModLoaded("distanthorizons");

	public static int levels() {
		return switch (OwConfig.get().graphics.horizon) {
			case 0 -> 0;
			case 1 -> 4;
			case 2 -> 5;
			default -> 6;
		};
	}

	private static boolean wanted(ClientWorld w) {
		return levels() > 0 && (w.getRegistryKey() == Voyage.MOON || Homes.is(w) && !OTHER);
	}

	private static void enter(ClientWorld w) {
		world = w;
		moon = w.getRegistryKey() == Voyage.MOON;
		biomes = moon ? null : new Biomes(w);
		asks = !moon && ClientPlayNetworking.canSend(LandRequestPayload.ID);
		memories = new Memories(folder(w), DISK);
		age = 0;
		ChunkPos c = MinecraftClient.getInstance().player == null ? new ChunkPos(0, 0) : MinecraftClient.getInstance().player.getChunkPos();
		int r = MinecraftClient.getInstance().options.getClampedViewDistance() + 1;
		for (int z = -r; z <= r; z++) for (int x = -r; x <= r; x++) SEEN.add(ChunkPos.toLong(c.x + x, c.z + z));
	}

	/** Leaves the world, but not what was seen there. */
	public static void leave() {
		if (memories != null) memories.save(true);
		world = null;
		memories = null;
		biomes = null;
		MEASURED.clear();
		READY.clear();
		ASKED.clear();
		WORKING.clear();
		FINISHED.clear();
		SEEN.clear();
		STALE.clear();
		GRID.clear();
	}

	/** A name for this world that says nothing about it: worlds with the same name but another seed are different. */
	private static Path folder(ClientWorld w) {
		MinecraftClient mc = MinecraftClient.getInstance();
		String name = mc.getServer() != null ? "local " + mc.getServer().getSavePath(net.minecraft.util.WorldSavePath.ROOT).toAbsolutePath().normalize() + " " + mc.getServer().getSaveProperties().getGeneratorOptions().getSeed()
				: "server " + (mc.getCurrentServerEntry() == null ? "?" : mc.getCurrentServerEntry().address);
		String id = UUID.nameUUIDFromBytes(name.getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString().substring(0, 18);
		return FabricLoader.getInstance().getGameDir().resolve("orbitwright").resolve("horizon").resolve(id).resolve(w.getRegistryKey().getValue().getPath());
	}

	// ------------------------------------------------------------------ data

	private static void accept(LandPayload p) {
		if (world == null || !world.getRegistryKey().getValue().equals(p.world()) || p.level() < 0 || p.level() >= LEVELS) return;
		long key = key(p.level(), p.x(), p.z());
		ASKED.remove(key);
		Biomes paint = biomes;
		ClientWorld from = world;
		if (paint == null || !WORKING.add(key)) return;
		WORKERS.execute(() -> {
			LandTile t = LandTile.unpack(p.packed());
			MinecraftClient.getInstance().execute(() -> {
				if (world != from) return;
				WORKING.remove(key);
				if (t == null) return;
				MEASURED.put(key, t);
				make(p.level(), p.x(), p.z());
			});
		});
	}

	/** Paints one square on a worker thread. */
	private static void make(int level, int x, int z) {
		long key = key(level, x, z);
		LandTile measured = MEASURED.get(key);
		Memories remember = memories;
		Biomes paint = biomes;
		ClientWorld from = world;
		LunarTerrain land = Luna.terrain();
		if (remember == null || moon && land == null || !WORKING.add(key)) return;
		boolean lunar = moon;
		WORKERS.execute(() -> {
			short[] height = new short[SIZE * SIZE];
			int[] color = new int[SIZE * SIZE];
			try {
				if (lunar) moon(land, level, x, z, height, color);
				else if (measured != null) paint.paint(measured, level, x, z, height, color);
				else Arrays.fill(height, NOTHING);
				remember.over(level, x, z, height, color);
			} catch (RuntimeException e) {
				dev.orbitwright.Orbitwright.LOGGER.warn("No distant land at {} {} {}: {}", level, x, z, e.toString());
				Arrays.fill(height, NOTHING);
			}
			Made m = new Made(level, x, z, height, color);
			MinecraftClient.getInstance().execute(() -> {
				if (world != from) return;
				WORKING.remove(key);
				FINISHED.add(m);
			});
		});
	}

	private static void moon(LunarTerrain land, int level, int tx, int tz, short[] height, int[] color) {
		int cell = LandTile.cell(level), detail = level < 3 ? 0 : level < 4 ? 1 : 2;
		for (int k = 0; k < SIZE; k++) for (int i = 0; i < SIZE; i++) {
			float x = (tx * SIZE + i + .5f) * cell, z = (tz * SIZE + k + .5f) * cell;
			height[k * SIZE + i] = (short) MathHelper.floor(land.height(x, z, detail) + 1);
			color[k * SIZE + i] = Biomes.PLAIN | Luna.tone(land.shade(x, z, Math.max(3, cell * .5f), detail), land.mare(x, z), .765f) & 0xFFFFFF;
		}
	}

	private static void see(WorldChunk chunk) {
		if (memories.see(world, chunk)) {
			ChunkPos c = chunk.getPos();
			for (int l = 0; l < Memories.LEVELS; l++) STALE.add(key(l, Math.floorDiv(c.x, Memories.CHUNKS << l), Math.floorDiv(c.z, Memories.CHUNKS << l)));
		}
	}

	// ------------------------------------------------------------------ every frame

	/** Before the sky is drawn. */
	public static void update(Vec3d cam) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.world == null || !wanted(mc.world)) {
			if (world != null) leave();
			return;
		}
		if (mc.world != world) {
			if (world != null) leave();
			enter(mc.world);
		}
		GRID.follow(cam, levels());
		for (int i = 0; i < 6 && !FINISHED.isEmpty(); i++) {
			Made m = FINISHED.poll();
			READY.put(key(m.level, m.x, m.z), m);
			GRID.put(m);
		}
		GRID.mask(mc, world, cam);
	}

	/** Every tick: look around, ask, save. */
	public static void tick() {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (world == null || mc.world != world || mc.player == null) return;
		age++;
		long until = System.nanoTime() + 1_500_000;                            // never more than a small part of a frame
		Iterator<Long> it = SEEN.iterator();
		while (it.hasNext() && System.nanoTime() < until) {
			long at = it.next();
			it.remove();
			if (world.getChunkManager().getChunk(ChunkPos.getPackedX(at), ChunkPos.getPackedZ(at), ChunkStatus.FULL, false) instanceof WorldChunk c) see(c);
		}
		if (SEEN.isEmpty() && age % 2 == 0) {                                  // things get built: look again at one chunk after the other
			int r = Math.min(12, mc.options.getClampedViewDistance()), n = 2 * r + 1, i = walk++ % (n * n);
			ChunkPos c = mc.player.getChunkPos();
			SEEN.add(ChunkPos.toLong(c.x + i % n - r, c.z + i / n - r));
		}
		if (age % 20 == 0 && !STALE.isEmpty()) {
			for (long k : STALE) if (READY.containsKey(k) || MEASURED.containsKey(k) || !asks && !moon) make((int) (k >>> 60), keyX(k), keyZ(k));
			STALE.clear();
		}
		if (age % 600 == 0) memories.save(false);
		if (age > 5 && age % 2 == 0) fetch();
	}

	/** Asks for what is missing, first the whole view in broad strokes, then the details from near to far. */
	private static void fetch() {
		long now = Util.getMeasuringTimeMs();
		ASKED.values().removeIf(t -> now - t > 30_000);
		int free = asks ? HorizonServer.PATIENCE - ASKED.size() : 24 - WORKING.size();
		if (free <= 0 || WORKING.size() > 40) return;
		for (int level = levels() - 1; level >= 0 && free > 0; level--) {
			List<long[]> want = GRID.missing(level);
			if (want.isEmpty()) continue;
			long[] ask = new long[Math.min(24, want.size())];
			int n = 0;
			for (long[] t : want) {
				if (free <= 0 || n >= ask.length) break;
				int x = (int) t[0], z = (int) t[1];
				long key = key(level, x, z);
				if (WORKING.contains(key) || ASKED.containsKey(key)) continue;
				Made m = READY.get(key);
				if (m != null) {
					FINISHED.add(m);
					continue;
				}
				if (!asks || MEASURED.containsKey(key)) {
					if (asks || moon || level < Memories.LEVELS) make(level, x, z);
					free--;
					continue;
				}
				ASKED.put(key, now);
				ask[n++] = (long) x << 32 | z & 0xFFFFFFFFL;
				free--;
			}
			if (n > 0) ClientPlayNetworking.send(new LandRequestPayload(world.getRegistryKey().getValue(), level, Arrays.copyOf(ask, n)));
			if (n > 0 || !WORKING.isEmpty()) return;                            // one level at a time
		}
	}

	// ------------------------------------------------------------------ for others

	public static Grid grid() {
		return GRID;
	}

	/** Is there land to draw at all, and does it reach all around? */
	public static boolean ready() {
		return world != null && GRID.ready();
	}

	/** The highest land around this place, also where the world itself has not arrived yet; {@link Integer#MAX_VALUE} if it is not known. */
	public static int top(double x, double z) {
		return world == null ? Integer.MAX_VALUE : GRID.top(x, z);
	}

	/** 0..1 for tests: how much of what is wanted has arrived. */
	public static float complete() {
		return world == null ? 0 : GRID.complete();
	}

	private Horizon() {}
}
