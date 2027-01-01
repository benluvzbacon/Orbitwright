package dev.orbitwright.horizon;

import dev.orbitwright.Orbitwright;
import dev.orbitwright.config.OwConfig;
import dev.orbitwright.net.LandPayload;
import dev.orbitwright.net.LandRequestPayload;
import dev.orbitwright.net.OwNetworking;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Tells clients what the land looks like far beyond the chunks they get. Everything is computed on a few threads of its own with
 * low priority, so neither the game nor the generator of real chunks waits for it.
 */
public final class HorizonServer {
	private record Key(RegistryKey<World> world, int level, int x, int z) { }

	/** Finished tiles, packed; about ten megabytes at most. */
	private static final Map<Key, byte[]> CACHE = Collections.synchronizedMap(new LinkedHashMap<>(256, .75f, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<Key, byte[]> eldest) {
			return size() > 2048;
		}
	});
	private static final Map<RegistryKey<World>, LandSampler> SAMPLERS = new ConcurrentHashMap<>();
	private static final Map<UUID, Integer> WAITING = new ConcurrentHashMap<>();
	/** Tiles one player may wait for at the same time. */
	public static final int PATIENCE = 48;
	private static ExecutorService workers;
	/** For the test that measures the speed. */
	public static final AtomicLong TILES = new AtomicLong(), NANOS = new AtomicLong();

	private static synchronized ExecutorService workers() {
		if (workers == null) workers = Executors.newFixedThreadPool(MathHelper.clamp(Runtime.getRuntime().availableProcessors() / 3, 1, 6), r -> {
			Thread t = new Thread(r, "Distant land");
			t.setDaemon(true);
			t.setPriority(Thread.MIN_PRIORITY);
			return t;
		});
		return workers;
	}

	/** Which worlds have a horizon that the generator can tell. */
	public static boolean covers(World world) {
		return dev.orbitwright.multiverse.Homes.is(world);
	}

	public static void request(ServerPlayerEntity p, LandRequestPayload r) {
		ServerWorld world = p.getServerWorld();
		if (!OwConfig.get().distantLand || !covers(world) || !world.getRegistryKey().getValue().equals(r.world()) || r.level() < 0 || r.level() >= LandTile.LEVELS) return;
		int span = LandTile.cell(r.level()) * LandTile.SIZE;
		MinecraftServer server = p.server;
		UUID id = p.getUuid();
		for (long at : r.tiles()) {
			int x = (int) (at >> 32), z = (int) at;
			if (Math.abs(x + .5 - p.getX() / span) > LandTile.WINDOW || Math.abs(z + .5 - p.getZ() / span) > LandTile.WINDOW) continue;
			if (WAITING.getOrDefault(id, 0) >= PATIENCE * 2) return;
			Key key = new Key(world.getRegistryKey(), r.level(), x, z);
			byte[] known = CACHE.get(key);
			if (known != null) {
				OwNetworking.send(p, new LandPayload(r.world(), key.level, x, z, known));
				continue;
			}
			WAITING.merge(id, 1, Integer::sum);
			LandSampler land = SAMPLERS.computeIfAbsent(world.getRegistryKey(), k -> new LandSampler(world));
			workers().execute(() -> {
				byte[] made = null;
				try {
					made = make(land, key.level, x, z);
					CACHE.put(key, made);
				} catch (RuntimeException e) {
					Orbitwright.LOGGER.warn("No distant land at {}: {}", key, e.toString());
				}
				byte[] done = made;
				server.execute(() -> {
					WAITING.computeIfPresent(id, (k, n) -> n > 1 ? n - 1 : null);
					ServerPlayerEntity now = server.getPlayerManager().getPlayer(id);
					if (now != null && done != null && now.getWorld().getRegistryKey() == key.world) OwNetworking.send(now, new LandPayload(r.world(), key.level, x, z, done));
				});
			});
		}
	}

	static byte[] make(LandSampler land, int level, int tx, int tz) {
		long start = System.nanoTime();
		LandTile t = new LandTile();
		int cell = LandTile.cell(level), n = LandTile.SIZE, exact = cell <= 4 ? 2 : cell <= 8 ? 4 : 10;
		// the generator itself knows the ground only every four blocks; in between it is a plane
		int[] corner = cell < 4 ? corners(land, tx * n * cell, tz * n * cell, n * cell / 4 + 1) : null;
		for (int k = 0; k < n; k++) for (int i = 0; i < n; i++) {
			int x = (tx * n + i) * cell + cell / 2, z = (tz * n + k) * cell + cell / 2, at = k * n + i;
			int near = corner != null || cell > 16 ? LandSampler.UNKNOWN : i > 0 ? t.height[at - 1] - (t.water[at - 1] & 255) : k > 0 ? t.height[at - n] - (t.water[at - n] & 255) : LandSampler.UNKNOWN;
			if (near != LandSampler.UNKNOWN && (i & 3) == 0) near = Math.max(near, land.guess(x, z));             // not caught in a cave below the edge of a cliff
			int h = corner != null ? between(corner, n * cell / 4 + 1, x - tx * n * cell, z - tz * n * cell) : land.ground(x, z, near, exact);
			if (h < land.sea) {
				t.water[at] = (byte) Math.min(255, land.sea - h);
				h = land.sea;
			}
			t.height[at] = (short) h;
			t.biome[at] = (i & 1) == 1 ? t.biome[at - 1] : (k & 1) == 1 ? t.biome[at - n] : (short) land.biome(x, z);
		}
		byte[] out = t.pack();
		TILES.incrementAndGet();
		NANOS.addAndGet(System.nanoTime() - start);
		return out;
	}

	private static int[] corners(LandSampler land, int x, int z, int n) {
		int[] h = new int[n * n];
		for (int k = 0; k < n; k++) for (int i = 0; i < n; i++) {
			int near = i > 0 ? h[k * n + i - 1] : k > 0 ? h[(k - 1) * n] : LandSampler.UNKNOWN;
			if (near != LandSampler.UNKNOWN && (i & 3) == 0) near = Math.max(near, land.guess(x + i * 4, z + k * 4));
			h[k * n + i] = land.ground(x + i * 4, z + k * 4, near, 1);
		}
		return h;
	}

	private static int between(int[] h, int n, int x, int z) {
		int i = x >> 2, k = z >> 2, at = k * n + i;
		float u = (x & 3) / 4f, v = (z & 3) / 4f;
		return Math.round((h[at] * (1 - u) + h[at + 1] * u) * (1 - v) + (h[at + n] * (1 - u) + h[at + n + 1] * u) * v);
	}

	/** One tile, made at once on this thread. */
	public static LandTile now(ServerWorld world, int level, int tx, int tz) {
		return LandTile.unpack(make(SAMPLERS.computeIfAbsent(world.getRegistryKey(), k -> new LandSampler(world)), level, tx, tz));
	}

	public static void clear() {
		SAMPLERS.clear();
		CACHE.clear();
		WAITING.clear();
		synchronized (HorizonServer.class) {
			if (workers != null) workers.shutdownNow();
			workers = null;
		}
	}

	private HorizonServer() {}
}
