package dev.orbitwright.orbital;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtOps;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.PersistentState;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** What waits in orbit for each player: the six components of a Mammoth. Saved with the world. */
public class OrbitalState extends PersistentState {
	private static final Type<OrbitalState> TYPE = new Type<>(OrbitalState::new, OrbitalState::fromNbt, null);
	private final Map<UUID, List<ItemStack>> bay = new HashMap<>();

	public static OrbitalState get(MinecraftServer server) {
		return server.getOverworld().getPersistentStateManager().getOrCreate(TYPE, "orbitwright_orbit");
	}

	private static OrbitalState fromNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		OrbitalState s = new OrbitalState();
		NbtCompound players = nbt.getCompound("bay");
		for (String k : players.getKeys()) {
			try {
				List<ItemStack> l = ItemStack.OPTIONAL_CODEC.listOf().parse(lookup.getOps(NbtOps.INSTANCE), players.get(k)).result().orElse(List.of());
				if (l.size() == 6) s.bay.put(UUID.fromString(k), l);
			} catch (IllegalArgumentException ignored) {
				// a damaged entry must not break the whole world
			}
		}
		return s;
	}

	@Override
	public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		NbtCompound players = new NbtCompound();
		bay.forEach((k, v) -> ItemStack.OPTIONAL_CODEC.listOf().encodeStart(lookup.getOps(NbtOps.INSTANCE), v).ifSuccess(e -> players.put(k.toString(), e)));
		nbt.put("bay", players);
		return nbt;
	}

	@Nullable
	public List<ItemStack> peek(UUID player) {
		return bay.get(player);
	}

	public List<ItemStack> take(UUID player) {
		List<ItemStack> l = bay.remove(player);
		markDirty();
		return l == null ? List.of() : l;
	}

	public void store(UUID player, List<ItemStack> suit) {
		bay.put(player, suit.stream().map(ItemStack::copy).toList());
		markDirty();
	}
}
