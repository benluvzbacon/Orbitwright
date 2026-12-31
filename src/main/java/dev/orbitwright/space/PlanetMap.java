package dev.orbitwright.space;

import dev.orbitwright.Orbitwright;
import dev.orbitwright.net.PlanetPayload;
import dev.orbitwright.net.OwNetworking;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.source.BiomeSource;
import net.minecraft.world.biome.source.util.MultiNoiseUtil;
import org.joml.Vector3f;

import java.util.*;
import java.util.concurrent.CompletableFuture;

/**
 * The planet seen from space is the world itself. The land around the pilot is charted one to one; the rest of the globe is
 * made of the biomes further out, enlarged into continents. The generator can tell the biome of any place without creating a chunk.
 */
public final class PlanetMap {
	/** Pixels along an edge of the chart of the land below, blocks per pixel, blocks along the edge. */
	public static final int NEAR = 512, STEP = 16, SPAN = NEAR * STEP;
	/** Pixels along an edge of the octahedral map of the whole globe, and how much larger its features are than in the world. */
	public static final int GLOBE = 512;
	private static final float ENLARGED = 3;
	/** Centres snap to this grid, so pilots who fly together share a chart. */
	private static final int GRID = 512, KEEP = 4, TASKS = 16;

	private static final Map<Long, PlanetPayload> CACHE = new LinkedHashMap<>(8, .75f, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<Long, PlanetPayload> eldest) {
			return size() > KEEP;
		}
	};
	private static final Map<UUID, Long> SENT = new HashMap<>();
	private static final Set<UUID> BUSY = new HashSet<>();

	/** Offset in the world of a point on the globe, relative to the centre of the chart (which is the +y pole). */
	public static void offset(Vector3f d, int[] out) {
		float flat = MathHelper.sqrt(d.x * d.x + d.z * d.z), angle = (float) MathHelper.atan2(flat, d.y), k = flat < 1e-6f ? 0 : 1 / flat;
		// a sphere cannot be unrolled without a cut: the two halves meet along a ragged line that looks like any other border of biomes
		boolean far = angle > 1.8f + .42f * Noise.fbm(d.x * 2.6f, d.y * 2.6f, d.z * 2.6f, 5, 77);
		float r = Cosmos.EARTH * (far ? MathHelper.PI - angle : angle) / ENLARGED;
		out[0] = Math.round(d.x * k * r);
		out[1] = Math.round(d.z * k * r) + (far ? 14_000 : 0);
	}

	static void tick(ServerPlayerEntity p, boolean away) {
		ServerWorld earth = p.server.getOverworld();
		if (!away && p.getY() < (earth.isFlat() ? -30 : 120) || BUSY.contains(p.getUuid())) return;
		Long sent = SENT.get(p.getUuid());
		if (away && sent != null) return;
		BlockPos at = away ? earth.getSpawnPos() : p.getBlockPos();
		if (sent != null) {
			double dx = at.getX() - (int) (sent >> 32), dz = at.getZ() - (int) (long) sent;
			// far above the ground passes by much slower, see Cosmos.DRIFT
			if (Math.max(Math.abs(dx), Math.abs(dz)) < (Space.contains(p) ? SPAN * .7 : SPAN / 8.0)) return;
		}
		chart(p, earth, at.getX(), at.getZ());
	}

	private static void chart(ServerPlayerEntity p, ServerWorld earth, int x, int z) {
		int cx = MathHelper.floor((double) x / GRID + .5) * GRID, cz = MathHelper.floor((double) z / GRID + .5) * GRID;
		long key = (long) cx << 32 | cz & 0xFFFFFFFFL;
		PlanetPayload known = CACHE.get(key);
		if (known != null) {
			SENT.put(p.getUuid(), key);
			OwNetworking.send(p, known);
			return;
		}
		UUID id = p.getUuid();
		BUSY.add(id);
		var server = p.server;
		scan(earth, cx, cz).whenCompleteAsync((map, error) -> {
			BUSY.remove(id);
			if (error != null) {
				Orbitwright.LOGGER.warn("Could not chart the planet: {}", error.toString());
				SENT.put(id, key);                                         // do not try the same place again
				return;
			}
			CACHE.put(key, map);
			ServerPlayerEntity now = server.getPlayerManager().getPlayer(id);
			if (now == null) return;
			SENT.put(id, key);
			OwNetworking.send(now, map);
		}, server);
	}

	private static CompletableFuture<PlanetPayload> scan(ServerWorld world, int cx, int cz) {
		BiomeSource source = world.getChunkManager().getChunkGenerator().getBiomeSource();
		MultiNoiseUtil.MultiNoiseSampler sampler = world.getChunkManager().getNoiseConfig().getMultiNoiseSampler();
		boolean flat = world.isFlat();
		Identifier[] all = new Identifier[PlanetPayload.CELLS];
		CompletableFuture<?>[] tasks = new CompletableFuture[TASKS];
		for (int t = 0; t < TASKS; t++) {
			int task = t;
			tasks[t] = CompletableFuture.runAsync(() -> {
				Vector3f d = new Vector3f();
				int[] at = new int[2];
				for (int v = task; v < NEAR; v += TASKS) for (int u = 0; u < NEAR; u++) {
					all[v * NEAR + u] = biome(source, sampler, cx + u * STEP - SPAN / 2 + STEP / 2, cz + v * STEP - SPAN / 2 + STEP / 2);
				}
				for (int v = task; v < GLOBE; v += TASKS) for (int u = 0; u < GLOBE; u++) {
					offset(Cosmos.direction((u + .5f) / GLOBE, (v + .5f) / GLOBE, d), at);
					all[NEAR * NEAR + v * GLOBE + u] = biome(source, sampler, cx + at[0], cz + at[1]);
				}
			}, Util.getMainWorkerExecutor());
		}
		return CompletableFuture.allOf(tasks).thenApplyAsync(done -> {
			List<Identifier> palette = new ArrayList<>();
			Map<Identifier, Integer> index = new HashMap<>();
			byte[] cells = new byte[all.length];
			for (int n = 0; n < all.length; n++) {
				Integer i = index.get(all[n]);
				if (i == null) {
					i = Math.min(palette.size(), 255);
					index.put(all[n], i);
					if (palette.size() < 256) palette.add(all[n]);
				}
				cells[n] = (byte) (int) i;
			}
			return new PlanetPayload(cx, cz, flat, palette, PlanetPayload.pack(cells));
		}, Util.getMainWorkerExecutor());
	}

	/** High above the ground, so no cave biome is picked. */
	private static Identifier biome(BiomeSource source, MultiNoiseUtil.MultiNoiseSampler sampler, int x, int z) {
		RegistryEntry<Biome> biome = source.getBiome(x >> 2, 80, z >> 2, sampler);
		return biome.getKey().map(RegistryKey::getValue).orElse(PlanetPayload.UNKNOWN);
	}

	/** Has this player been given a map? */
	public static boolean charted(ServerPlayerEntity p) {
		return SENT.containsKey(p.getUuid());
	}

	static void forget(UUID player) {
		SENT.remove(player);
	}

	static void clear() {
		CACHE.clear();
		SENT.clear();
		BUSY.clear();
	}
}
