package dev.orbitwright.research;

import dev.orbitwright.config.OwConfig;
import dev.orbitwright.net.ResearchPayload;
import dev.orbitwright.suit.SuitType;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.world.PersistentState;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Which suit blueprints each player has unlocked. Saved with the world, so it also works for offline players. */
public class ResearchState extends PersistentState {
	private static final Type<ResearchState> TYPE = new Type<>(ResearchState::new, ResearchState::fromNbt, null);
	private final Map<UUID, Integer> unlocked = new HashMap<>();

	public static ResearchState get(MinecraftServer server) {
		return server.getOverworld().getPersistentStateManager().getOrCreate(TYPE, "orbitwright_research");
	}

	private static ResearchState fromNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		ResearchState s = new ResearchState();
		NbtCompound players = nbt.getCompound("players");
		for (String k : players.getKeys()) {
			try {
				s.unlocked.put(UUID.fromString(k), players.getInt(k));
			} catch (IllegalArgumentException ignored) {
				// a damaged entry must not break the whole world
			}
		}
		return s;
	}

	@Override
	public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		NbtCompound players = new NbtCompound();
		unlocked.forEach((k, v) -> players.putInt(k.toString(), v));
		nbt.put("players", players);
		return nbt;
	}

	public int mask(UUID player) {
		if (!OwConfig.get().requireResearch) return -1;
		return unlocked.getOrDefault(player, 0) | 1 << SuitType.MK_1.ordinal();
	}

	public boolean isUnlocked(UUID player, SuitType suit) {
		return (mask(player) & 1 << suit.ordinal()) != 0;
	}

	public void unlock(MinecraftServer server, UUID player, SuitType suit) {
		unlocked.merge(player, 1 << suit.ordinal(), (a, b) -> a | b);
		markDirty();
		ServerPlayerEntity online = server.getPlayerManager().getPlayer(player);
		if (online != null) sync(online);
	}

	public void lockAll(MinecraftServer server, UUID player) {
		unlocked.remove(player);
		markDirty();
		ServerPlayerEntity online = server.getPlayerManager().getPlayer(player);
		if (online != null) sync(online);
	}

	public static void sync(ServerPlayerEntity player) {
		if (ServerPlayNetworking.canSend(player, ResearchPayload.ID)) ServerPlayNetworking.send(player, new ResearchPayload(get(player.server).mask(player.getUuid())));
	}
}
