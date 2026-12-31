package dev.orbitwright.jim;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.orbitwright.suit.SuitType;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtOps;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Uuids;
import net.minecraft.util.math.GlobalPos;
import net.minecraft.world.PersistentState;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Where every armor bay of a world stands and what is in it, so that a suit can be called from a place nobody is near. The suits
 * themselves stay in their bays; this is only the list JIM reads from.
 */
public class SuitVault extends PersistentState {
	/** @param pilot whoever wore the suit first; @param name given on an anvil, or empty */
	public record Bay(Optional<UUID> owner, Optional<UUID> pilot, Optional<SuitType> suit, int mask, int charge, int integrity, String name) {
		static final Codec<Bay> CODEC = RecordCodecBuilder.create(i -> i.group(Uuids.INT_STREAM_CODEC.optionalFieldOf("owner").forGetter(Bay::owner), Uuids.INT_STREAM_CODEC.optionalFieldOf("pilot").forGetter(Bay::pilot),
				SuitType.CODEC.optionalFieldOf("suit").forGetter(Bay::suit), Codec.INT.fieldOf("mask").forGetter(Bay::mask), Codec.INT.fieldOf("charge").forGetter(Bay::charge), Codec.INT.fieldOf("integrity").forGetter(Bay::integrity),
				Codec.STRING.optionalFieldOf("name", "").forGetter(Bay::name)).apply(i, Bay::new));

		/** JIM only answers to whoever built the bay or wears the suit. */
		public boolean obeys(UUID player) {
			return owner.isEmpty() && pilot.isEmpty() || owner.filter(player::equals).isPresent() || pilot.filter(player::equals).isPresent();
		}
	}

	/** A suit that was left standing somewhere. */
	public record Standing(UUID entity, GlobalPos place, Optional<UUID> owner, SuitType suit, int charge, int integrity, String name) {
		static final Codec<Standing> CODEC = RecordCodecBuilder.create(i -> i.group(Uuids.INT_STREAM_CODEC.fieldOf("entity").forGetter(Standing::entity), GlobalPos.CODEC.fieldOf("place").forGetter(Standing::place),
				Uuids.INT_STREAM_CODEC.optionalFieldOf("owner").forGetter(Standing::owner), SuitType.CODEC.fieldOf("suit").forGetter(Standing::suit), Codec.INT.fieldOf("charge").forGetter(Standing::charge),
				Codec.INT.fieldOf("integrity").forGetter(Standing::integrity), Codec.STRING.optionalFieldOf("name", "").forGetter(Standing::name)).apply(i, Standing::new));
	}

	private record Entry(GlobalPos place, Bay bay) {
		static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(GlobalPos.CODEC.fieldOf("place").forGetter(Entry::place), Bay.CODEC.fieldOf("bay").forGetter(Entry::bay)).apply(i, Entry::new));
	}

	private static final Type<SuitVault> TYPE = new Type<>(SuitVault::new, SuitVault::fromNbt, null);
	private final Map<GlobalPos, Bay> bays = new LinkedHashMap<>();
	private final Map<UUID, Standing> standing = new LinkedHashMap<>();

	public static SuitVault get(MinecraftServer server) {
		return server.getOverworld().getPersistentStateManager().getOrCreate(TYPE, "orbitwright_vault");
	}

	private static SuitVault fromNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		SuitVault v = new SuitVault();
		// one damaged entry must not cost the others
		for (net.minecraft.nbt.NbtElement e : nbt.getList("bays", net.minecraft.nbt.NbtElement.COMPOUND_TYPE)) Entry.CODEC.parse(NbtOps.INSTANCE, e).result().ifPresent(x -> v.bays.put(x.place, x.bay));
		for (net.minecraft.nbt.NbtElement e : nbt.getList("standing", net.minecraft.nbt.NbtElement.COMPOUND_TYPE)) Standing.CODEC.parse(NbtOps.INSTANCE, e).result().ifPresent(x -> v.standing.put(x.entity, x));
		return v;
	}

	@Override
	public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		net.minecraft.nbt.NbtList l = new net.minecraft.nbt.NbtList();
		bays.forEach((k, v) -> Entry.CODEC.encodeStart(NbtOps.INSTANCE, new Entry(k, v)).ifSuccess(l::add));
		nbt.put("bays", l);
		net.minecraft.nbt.NbtList s = new net.minecraft.nbt.NbtList();
		standing.values().forEach(x -> Standing.CODEC.encodeStart(NbtOps.INSTANCE, x).ifSuccess(s::add));
		nbt.put("standing", s);
		return nbt;
	}

	public void put(GlobalPos place, Bay bay) {
		if (!bay.equals(bays.put(place, bay))) markDirty();
	}

	public void remove(GlobalPos place) {
		if (bays.remove(place) != null) markDirty();
	}

	public void put(UUID entity, Standing s) {
		if (!s.equals(standing.put(entity, s))) markDirty();
	}

	public void remove(UUID entity) {
		if (standing.remove(entity) != null) markDirty();
	}

	/** Suits this player has left standing. */
	public List<Standing> standing(UUID player) {
		return standing.values().stream().filter(s -> s.owner.filter(player::equals).isPresent()).toList();
	}

	/** Everything this player may give orders to. */
	public List<Map.Entry<GlobalPos, Bay>> of(UUID player) {
		return bays.entrySet().stream().filter(e -> e.getValue().obeys(player)).map(e -> Map.entry(e.getKey(), e.getValue())).toList();
	}
}
