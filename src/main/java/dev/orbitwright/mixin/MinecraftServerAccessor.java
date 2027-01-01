package dev.orbitwright.mixin;

import net.minecraft.registry.RegistryKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.World;
import net.minecraft.world.level.storage.LevelStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;
import java.util.concurrent.Executor;

/** What it takes to add a world while the game is running. */
@Mixin(MinecraftServer.class)
public interface MinecraftServerAccessor {
	@Accessor("worlds")
	Map<RegistryKey<World>, ServerWorld> orbitwright$worlds();

	@Accessor("workerExecutor")
	Executor orbitwright$executor();

	@Accessor("session")
	LevelStorage.Session orbitwright$session();
}
