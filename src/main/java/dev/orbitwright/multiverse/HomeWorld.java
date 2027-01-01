package dev.orbitwright.multiverse;

import net.minecraft.registry.RegistryKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.WorldGenerationProgressListener;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.random.RandomSequencesState;
import net.minecraft.world.World;
import net.minecraft.world.dimension.DimensionOptions;
import net.minecraft.world.level.ServerWorldProperties;
import net.minecraft.world.level.storage.LevelStorage;
import net.minecraft.world.spawner.SpecialSpawner;

import java.util.List;
import java.util.concurrent.Executor;
import java.util.function.BooleanSupplier;

/** A later Earth. The game asks for the seed while the world is still being built, before any field of it is set. */
public final class HomeWorld extends ServerWorld {
	private static final ThreadLocal<Long> BUILDING = new ThreadLocal<>();
	private final long own;
	private final boolean built;
	private boolean ticking;

	private HomeWorld(MinecraftServer server, Executor executor, LevelStorage.Session session, ServerWorldProperties properties, RegistryKey<World> key, DimensionOptions options, WorldGenerationProgressListener listener, boolean debug, long own, long seed, List<SpecialSpawner> spawners, RandomSequencesState random) {
		super(server, executor, session, properties, key, options, listener, debug, seed, spawners, false, random);
		this.own = own;
		built = true;
	}

	static HomeWorld build(MinecraftServer server, Executor executor, LevelStorage.Session session, ServerWorldProperties properties, RegistryKey<World> key, DimensionOptions options, WorldGenerationProgressListener listener, boolean debug, long own, long seed, List<SpecialSpawner> spawners, RandomSequencesState random) {
		BUILDING.set(own);
		try {
			return new HomeWorld(server, executor, session, properties, key, options, listener, debug, own, seed, spawners, random);
		} finally {
			BUILDING.remove();
		}
	}

	@Override
	public long getSeed() {
		if (built) return own;
		Long s = BUILDING.get();
		return s == null ? super.getSeed() : s;
	}

	@Override
	public void tick(BooleanSupplier time) {
		ticking = true;
		super.tick(time);
		ticking = false;
	}

	/** There is one clock for all Earths. Only a night that is slept through here moves it from here. */
	@Override
	public void setTimeOfDay(long time) {
		if (ticking) getServer().getOverworld().setTimeOfDay(time);
		else super.setTimeOfDay(time);
	}
}
