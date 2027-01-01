package dev.orbitwright.multiverse;

import com.google.common.collect.ImmutableList;
import dev.orbitwright.Orbitwright;
import dev.orbitwright.mixin.MinecraftServerAccessor;
import dev.orbitwright.space.PlanetMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerWorldEvents;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.WorldGenerationProgressListener;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.village.ZombieSiegeManager;
import net.minecraft.world.PersistentState;
import net.minecraft.world.WanderingTraderManager;
import net.minecraft.world.World;
import net.minecraft.world.biome.source.BiomeAccess;
import net.minecraft.world.border.WorldBorderListener;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.dimension.DimensionOptions;
import net.minecraft.world.level.ServerWorldProperties;
import net.minecraft.world.spawner.CatSpawner;
import net.minecraft.world.spawner.PatrolSpawner;
import net.minecraft.world.spawner.PhantomSpawner;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * The Earths the players have lived on. The first one is the Overworld. Whoever gets away from it while it breaks apart finds another Earth in its
 * place: a world like the Overworld that grows out of a seed of its own. No world is ever deleted; one can go back to each of them by command.
 */
public final class Homes extends PersistentState {
	private static final Type<Homes> TYPE = new Type<>(Homes::new, Homes::fromNbt, null);
	private static final String PREFIX = "home_";
	/** The Earth people live on now, on this server or on the one this client is connected to. */
	private static volatile RegistryKey<World> current = World.OVERWORLD;

	/** What has to be remembered of a later Earth. */
	static final class Home {
		final int number;
		final long seed;
		BlockPos spawn;
		boolean raining, thundering;
		int clear, rain, thunder;

		Home(int number, long seed) {
			this.number = number;
			this.seed = seed;
		}

		NbtCompound write() {
			NbtCompound n = new NbtCompound();
			n.putInt("number", number);
			n.putLong("seed", seed);
			if (spawn != null) n.putLong("spawn", spawn.asLong());
			n.putBoolean("raining", raining);
			n.putBoolean("thundering", thundering);
			n.putIntArray("weather", new int[]{clear, rain, thunder});
			return n;
		}

		static Home read(NbtCompound n) {
			Home h = new Home(n.getInt("number"), n.getLong("seed"));
			if (n.contains("spawn")) h.spawn = BlockPos.fromLong(n.getLong("spawn"));
			h.raining = n.getBoolean("raining");
			h.thundering = n.getBoolean("thundering");
			int[] w = n.getIntArray("weather");
			if (w.length == 3) {
				h.clear = w[0];
				h.rain = w[1];
				h.thunder = w[2];
			}
			return h;
		}
	}

	private final Map<Integer, Home> later = new TreeMap<>();
	private int now = 1;

	// ------------------------------------------------------------------ questions

	/** Is this world an Earth like ours, the first one or a later one? */
	public static boolean is(@Nullable RegistryKey<World> w) {
		return number(w) > 0;
	}

	public static boolean is(@Nullable World w) {
		return w != null && is(w.getRegistryKey());
	}

	/** 1 for the Overworld, 2 and up for those that came after it, 0 for everything else. */
	public static int number(@Nullable RegistryKey<World> w) {
		if (w == World.OVERWORLD) return 1;
		if (w == null || !w.getValue().getNamespace().equals(Orbitwright.ID) || !w.getValue().getPath().startsWith(PREFIX)) return 0;
		try {
			return Integer.parseInt(w.getValue().getPath().substring(PREFIX.length()));
		} catch (NumberFormatException e) {
			return 0;
		}
	}

	public static RegistryKey<World> key(int number) {
		return number <= 1 ? World.OVERWORLD : RegistryKey.of(RegistryKeys.WORLD, Orbitwright.id(PREFIX + number));
	}

	/** The Earth people live on now. */
	public static RegistryKey<World> key() {
		return current;
	}

	/** For clients: the server has told. */
	public static void told(int number) {
		current = key(number);
	}

	public static Homes get(MinecraftServer server) {
		return server.getOverworld().getPersistentStateManager().getOrCreate(TYPE, "orbitwright_homes");
	}

	public static ServerWorld world(MinecraftServer server) {
		ServerWorld w = server.getWorld(current);
		return w == null ? server.getOverworld() : w;
	}

	/** The Earth somebody belongs to: the one under their feet, otherwise the one people live on now. */
	public static ServerWorld of(Entity e) {
		return e.getWorld() instanceof ServerWorld w && is(w) ? w : world(e.getServer());
	}

	public int now() {
		return now;
	}

	public int count() {
		return 1 + later.size();
	}

	public List<Integer> numbers() {
		List<Integer> all = new java.util.ArrayList<>(List.of(1));
		all.addAll(later.keySet());
		return all;
	}

	// ------------------------------------------------------------------ worlds

	/** Opens the later Earths of a save. Nobody is there yet. */
	public static void open(MinecraftServer server) {
		Homes h = get(server);
		for (Home x : h.later.values()) h.build(server, x);
		current = key(h.now);
		if (server.getWorld(current) == null) current = World.OVERWORLD;
	}

	public static void close() {
		current = World.OVERWORLD;
	}

	/** Another Earth, grown from a seed nobody has seen before. Must not be called while the worlds tick. */
	public static ServerWorld create(MinecraftServer server) {
		Homes h = get(server);
		int n = 2;
		while (h.later.containsKey(n)) n++;
		Home x = new Home(n, Random.create().nextLong());
		ServerWorld w = h.build(server, x);
		BlockPos best = w.getChunkManager().getNoiseConfig().getMultiNoiseSampler().findBestSpawnPosition();
		x.spawn = new BlockPos(best.getX(), w.getSeaLevel() + 1, best.getZ());
		h.later.put(n, x);
		h.markDirty();
		Orbitwright.LOGGER.info("Earth {} has been found, its seed is {}", n, x.seed);
		return w;
	}

	/** From now on this is home: here people wake up, here portals and flights lead. */
	public static void settle(MinecraftServer server, int number) {
		Homes h = get(server);
		if (number != 1 && !h.later.containsKey(number)) return;
		h.now = number;
		current = key(number);
		h.markDirty();
		Multiverse.get(server).moved();
	}

	/** Finds the exact place to stand at, as soon as the land around it may be looked at. */
	public static BlockPos spawn(ServerWorld w) {
		Home x = get(w.getServer()).later.get(number(w.getRegistryKey()));
		if (x == null) return w.getSpawnPos();
		BlockPos at = Gates.land(w, x.spawn.getX(), x.spawn.getZ());
		if (!at.equals(x.spawn)) w.setSpawnPos(at, 0);
		return at;
	}

	private ServerWorld build(MinecraftServer server, Home x) {
		RegistryKey<World> key = key(x.number);
		ServerWorld there = server.getWorld(key), first = server.getOverworld();
		if (there != null) return there;
		MinecraftServerAccessor a = (MinecraftServerAccessor) server;
		ServerWorldProperties main = server.getSaveProperties().getMainWorldProperties();
		DimensionOptions like = server.getCombinedDynamicRegistries().getCombinedRegistryManager().get(RegistryKeys.DIMENSION).get(DimensionOptions.OVERWORLD);
		ServerWorld w = HomeWorld.build(server, a.orbitwright$executor(), a.orbitwright$session(), new HomeProperties(server.getSaveProperties(), main, x, this), key, like, new Silent(), server.getSaveProperties().isDebugWorld(),
				x.seed, BiomeAccess.hashSeed(x.seed), ImmutableList.of(new PhantomSpawner(), new PatrolSpawner(), new CatSpawner(), new ZombieSiegeManager(), new WanderingTraderManager(main)), first.getRandomSequences());
		first.getWorldBorder().addListener(new WorldBorderListener.WorldBorderSyncer(w.getWorldBorder()));
		a.orbitwright$worlds().put(key, w);
		ServerWorldEvents.LOAD.invoker().onWorldLoad(server, w);
		PlanetMap.forgetAll();
		return w;
	}

	private record Silent() implements WorldGenerationProgressListener {
		@Override
		public void start(ChunkPos spawn) {
		}

		@Override
		public void setChunkStatus(ChunkPos pos, @Nullable ChunkStatus status) {
		}

		@Override
		public void start() {
		}

		@Override
		public void stop() {
		}
	}

	// ------------------------------------------------------------------ saving

	private static Homes fromNbt(NbtCompound n, RegistryWrapper.WrapperLookup lookup) {
		Homes h = new Homes();
		for (NbtElement e : n.getList("homes", NbtElement.COMPOUND_TYPE)) {
			Home x = Home.read((NbtCompound) e);
			if (x.number > 1) h.later.put(x.number, x);
		}
		h.now = Math.max(1, n.getInt("now"));
		return h;
	}

	@Override
	public NbtCompound writeNbt(NbtCompound n, RegistryWrapper.WrapperLookup lookup) {
		NbtList l = new NbtList();
		for (Home x : later.values()) l.add(x.write());
		n.put("homes", l);
		n.putInt("now", now);
		return n;
	}
}
