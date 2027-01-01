package dev.orbitwright.space;

import dev.orbitwright.multiverse.Homes;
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
 * The planet seen from space is the world itself. The land around the pilot is charted one to one and is the upper face of
 * the cube. The other faces carry on from there: the world is folded over the edges. The generator can tell the biome of any place without creating a chunk.
 */
public final class PlanetMap {
	/** Pixels along an edge of the chart of the land below, blocks per pixel, blocks along the edge. */
	public static final int NEAR = 1024, STEP = 16, SPAN = NEAR * STEP;
	/** Pixels along an edge of the octahedral map of the whole cube. */
	public static final int GLOBE = 768;
	/** Centres snap to this grid, so pilots who fly together share a chart. */
	private static final int GRID = 512, KEEP = 4, TASKS = 16;

	/** A chart belongs to one of the Earths. */
	private record Spot(int home, int x, int z) { }

	private static final Map<Spot, PlanetPayload> CACHE = new LinkedHashMap<>(8, .75f, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<Spot, PlanetPayload> eldest) {
			return size() > KEEP;
		}
	};
	private static final Map<UUID, Spot> SENT = new HashMap<>();
	private static final Set<UUID> BUSY = new HashSet<>();

	/** Offset in the world of a point on the cube, relative to the centre of its upper face. */
	public static void offset(Vector3f d, int[] out) {
		Cosmos.cube(d);
		float ax = Math.abs(d.x), az = Math.abs(d.z), sx = d.x < 0 ? -1 : 1, sz = d.z < 0 ? -1 : 1, x = d.x, z = d.z;
		if (d.y < .9999f) {
			// A cube cannot be unfolded without cuts. They follow ragged lines that look like any other border of biomes, not the edges.
			float down = 1 - d.y, rag = Noise.fbm(d.x * 2.6f, d.y * 2.6f, d.z * 2.6f, 5, 77), low = d.y + 1;
			if (d.y < -.9999f || low < .16f + .5f * rag) {                       // the lower face, and what of it reaches around its edges
				if (d.y > -.9999f) {
					if (ax > az) x = sx * (1 + low);
					else z = sz * (1 + low);
				}
				z += 6;
			} else if (ax - az + .5f * rag * Math.min(1, down * 2.5f) > 0) {
				z = az >= 1 ? sz * (1 + 1 - ax) : z;
				x = sx * (1 + down);
			} else {
				x = ax >= 1 ? sx * (1 + 1 - az) : x;
				z = sz * (1 + down);
			}
		}
		out[0] = Math.round(x * Cosmos.EARTH);
		out[1] = Math.round(z * Cosmos.EARTH);
	}

	static void tick(ServerPlayerEntity p, boolean away) {
		ServerWorld earth = Homes.of(p);
		if (!away && p.getY() < (earth.isFlat() ? -30 : 120) || BUSY.contains(p.getUuid())) return;
		Spot sent = SENT.get(p.getUuid());
		if (sent != null && sent.home != Homes.number(earth.getRegistryKey())) sent = null;            // that was another Earth
		if (away && sent != null) return;
		BlockPos at = away ? earth.getSpawnPos() : p.getBlockPos();
		if (sent != null) {
			double dx = at.getX() - sent.x, dz = at.getZ() - sent.z;
			// up there the cube is seen as a whole and must not slide under the pilot
			if (Space.contains(p) || Math.max(Math.abs(dx), Math.abs(dz)) < SPAN / 8.0) return;
		}
		chart(p, earth, at.getX(), at.getZ());
	}

	private static void chart(ServerPlayerEntity p, ServerWorld earth, int x, int z) {
		Spot key = spot(earth, x, z);
		PlanetPayload known = CACHE.get(key);
		if (known != null) {
			SENT.put(p.getUuid(), key);
			OwNetworking.send(p, known);
			return;
		}
		UUID id = p.getUuid();
		BUSY.add(id);
		var server = p.server;
		scan(earth, key).whenCompleteAsync((map, error) -> {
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

	private static Spot spot(ServerWorld earth, int x, int z) {
		return new Spot(Homes.number(earth.getRegistryKey()), MathHelper.floor((double) x / GRID + .5) * GRID, MathHelper.floor((double) z / GRID + .5) * GRID);
	}

	/** Charts an Earth nobody has seen yet. */
	public static void prepare(ServerWorld earth, int x, int z) {
		Spot key = spot(earth, x, z);
		scan(earth, key).whenCompleteAsync((map, error) -> {
			if (error == null) CACHE.put(key, map);
		}, earth.getServer());
	}

	private interface Place {
		Identifier at(int u, int v);
	}

	/** One of the stripes of a picture. Every other pixel is asked for; those in between only where their neighbours differ. */
	private static void fill(Identifier[] all, int from, int size, int task, Place place) {
		int rows = size / TASKS, v0 = task * rows, v1 = v0 + rows;
		Identifier[] edge = new Identifier[size];                                // the first row of the next stripe, which another thread works on
		for (int v = v0; v <= v1 && v < size; v += 2) for (int u = 0; u < size; u += 2) {
			Identifier b = place.at(u, v);
			if (v < v1) all[from + v * size + u] = b;
			else edge[u] = b;
		}
		for (int v = v0; v < v1; v++) for (int u = (v & 1) == 0 ? 1 : 0; u < size; u += (v & 1) == 0 ? 2 : 1) {
			int ul = u & ~1, ur = Math.min(ul + 2, size - 2), vu = v & ~1, vd = Math.min(vu + 2, size - 2);
			Identifier a = all[from + vu * size + ul], b = all[from + vu * size + ur], c = vd < v1 ? all[from + vd * size + ul] : edge[ul], e = vd < v1 ? all[from + vd * size + ur] : edge[ur];
			all[from + v * size + u] = a == b && a == c && a == e ? a : place.at(u, v);
		}
	}

	private static CompletableFuture<PlanetPayload> scan(ServerWorld world, Spot spot) {
		int cx = spot.x, cz = spot.z;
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
				Place near = (u, v) -> biome(source, sampler, cx + u * STEP - SPAN / 2 + STEP / 2, cz + v * STEP - SPAN / 2 + STEP / 2);
				Place whole = (u, v) -> {
					offset(Cosmos.direction((u + .5f) / GLOBE, (v + .5f) / GLOBE, d), at);
					return biome(source, sampler, cx + at[0], cz + at[1]);
				};
				fill(all, 0, NEAR, task, near);
				fill(all, NEAR * NEAR, GLOBE, task, whole);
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
			return new PlanetPayload(spot.home, cx, cz, flat, palette, PlanetPayload.pack(cells));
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

	/** Everybody gets a new chart. */
	public static void forgetAll() {
		SENT.clear();
	}

	static void clear() {
		CACHE.clear();
		SENT.clear();
		BUSY.clear();
	}
}
