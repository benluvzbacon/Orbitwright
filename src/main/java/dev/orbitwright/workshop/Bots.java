package dev.orbitwright.workshop;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.orbitwright.block.entity.RobotDockBlockEntity;
import dev.orbitwright.entity.WorkshopBotEntity;
import dev.orbitwright.jim.Jim;
import dev.orbitwright.quest.QuestEngine;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtOps;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ChunkTicketType;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Uuids;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.GlobalPos;
import net.minecraft.world.PersistentState;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/** Where all workshop robots are, so that they can be called from anywhere, and which docks are loaded. */
public final class Bots extends PersistentState {
	public record Entry(UUID id, GlobalPos place, Optional<UUID> owner, int charge, String name) {
		static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(Uuids.INT_STREAM_CODEC.fieldOf("id").forGetter(Entry::id), GlobalPos.CODEC.fieldOf("place").forGetter(Entry::place),
				Uuids.INT_STREAM_CODEC.optionalFieldOf("owner").forGetter(Entry::owner), Codec.INT.fieldOf("charge").forGetter(Entry::charge), Codec.STRING.optionalFieldOf("name", "").forGetter(Entry::name)).apply(i, Entry::new));
	}

	/** Somebody has called one whose part of the world has to be loaded first. */
	private record Call(UUID bot, boolean home, int until) { }

	private static final Type<Bots> TYPE = new Type<>(Bots::new, Bots::read, null);
	private static final Map<ServerWorld, Set<RobotDockBlockEntity>> DOCKS = new WeakHashMap<>();
	private static final Map<UUID, Call> CALLS = new HashMap<>();
	private final Map<UUID, Entry> all = new LinkedHashMap<>();

	public static Bots get(MinecraftServer server) {
		return server.getOverworld().getPersistentStateManager().getOrCreate(TYPE, "orbitwright_bots");
	}

	private static Bots read(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		Bots b = new Bots();
		for (NbtElement e : nbt.getList("bots", NbtElement.COMPOUND_TYPE)) Entry.CODEC.parse(NbtOps.INSTANCE, e).result().ifPresent(x -> b.all.put(x.id, x));
		return b;
	}

	@Override
	public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		NbtList l = new NbtList();
		all.values().forEach(x -> Entry.CODEC.encodeStart(NbtOps.INSTANCE, x).ifSuccess(l::add));
		nbt.put("bots", l);
		return nbt;
	}

	public void put(Entry e) {
		if (!e.equals(all.put(e.id, e))) markDirty();
	}

	public void remove(UUID id) {
		if (all.remove(id) != null) markDirty();
	}

	@Nullable
	public Entry entry(UUID id) {
		return all.get(id);
	}

	/** The robots of a player, the nearest one first. */
	public List<Entry> of(ServerPlayerEntity p) {
		return all.values().stream().filter(e -> e.owner.filter(p.getUuid()::equals).isPresent()).sorted(Comparator.comparingInt((Entry e) -> e.place.dimension() == p.getWorld().getRegistryKey() ? 0 : 1)
				.thenComparingDouble(e -> e.place.pos().getSquaredDistance(p.getPos()))).toList();
	}

	@Nullable
	public static WorkshopBotEntity find(MinecraftServer server, UUID id) {
		for (ServerWorld w : server.getWorlds()) if (w.getEntity(id) instanceof WorkshopBotEntity b && !b.isRemoved()) return b;
		return null;
	}

	// ------------------------------------------------------------------ docks

	public static void add(ServerWorld w, RobotDockBlockEntity d) {
		DOCKS.computeIfAbsent(w, k -> Collections.newSetFromMap(new java.util.IdentityHashMap<>())).add(d);
	}

	public static void remove(ServerWorld w, RobotDockBlockEntity d) {
		Set<RobotDockBlockEntity> s = DOCKS.get(w);
		if (s != null) s.remove(d);
	}

	@Nullable
	public static RobotDockBlockEntity freeDock(ServerWorld w, BlockPos near, double range) {
		return DOCKS.getOrDefault(w, Set.of()).stream().filter(d -> !d.isRemoved() && d.free() && d.getPos().isWithinDistance(near, range)).min(Comparator.comparingDouble(d -> d.getPos().getSquaredDistance(near))).orElse(null);
	}

	// ------------------------------------------------------------------ orders

	/** JIM passes an order on. @param repair it was about a suit, not about the robot */
	public static void order(ServerPlayerEntity p, boolean home, boolean repair) {
		List<Entry> mine = get(p.server).of(p);
		if (mine.isEmpty()) {
			Jim.say(p, true, "bot_none");
			return;
		}
		Entry e = mine.get(0);
		WorkshopBotEntity b = find(p.server, e.id);
		if (b != null) {
			answer(p, b, home, repair);
			return;
		}
		ServerWorld w = p.server.getWorld(e.place.dimension());
		if (w == null) {
			Jim.say(p, true, "bot_lost");
			return;
		}
		w.getChunkManager().addTicket(ChunkTicketType.PORTAL, new ChunkPos(e.place.pos()), 3, e.place.pos());
		CALLS.put(p.getUuid(), new Call(e.id, home, p.server.getTicks() + 200));
		if (!home) Jim.say(p, false, "bot_far");
	}

	private static void answer(ServerPlayerEntity p, WorkshopBotEntity b, boolean home, boolean repair) {
		if (home) {
			b.sendHome();
			Jim.say(p, false, b.dock() != null ? "bot_home" : "bot_stays");
			return;
		}
		String how = b.call(p);
		boolean bad = how.equals("bot_flat") || how.equals("bot_no_room");
		if (repair && !bad && b.needsNothing(p)) how = "bot_nothing";
		Jim.say(p, bad, how);
		if (!bad) QuestEngine.happened(p, "bot_call");
	}

	public static void tick(MinecraftServer server) {
		if (CALLS.isEmpty()) return;
		for (Iterator<Map.Entry<UUID, Call>> i = CALLS.entrySet().iterator(); i.hasNext(); ) {
			Map.Entry<UUID, Call> c = i.next();
			ServerPlayerEntity p = server.getPlayerManager().getPlayer(c.getKey());
			Entity e = p == null ? null : find(server, c.getValue().bot);
			if (e instanceof WorkshopBotEntity b) answer(p, b, c.getValue().home, false);
			else if (p != null && server.getTicks() < c.getValue().until) continue;
			else if (p != null) Jim.say(p, true, "bot_lost");
			i.remove();
		}
	}

	public static void clear() {
		CALLS.clear();
		DOCKS.clear();
	}
}
