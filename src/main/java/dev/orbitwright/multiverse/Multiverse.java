package dev.orbitwright.multiverse;

import dev.orbitwright.Orbitwright;
import dev.orbitwright.config.OwConfig;
import dev.orbitwright.net.AnomalyPayload;
import dev.orbitwright.net.MultiversePayload;
import dev.orbitwright.net.OwNetworking;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.GlobalPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.PersistentState;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * State of all Earths of a save: which incursion is under way where, when the next check is due, which Earths are gone. There is one
 * check per interval of active world time, each of them a fresh throw of the dice; nothing is ever decided per tick.
 */
public final class Multiverse extends PersistentState {
	private static final Type<Multiverse> TYPE = new Type<>(Multiverse::new, Multiverse::fromNbt, null);
	private static final int SYNC = 100;
	/** Blocks around an anchor in which nothing breaks. */
	public static final int ANCHOR_RADIUS = 48;

	/** What is left in the sky and in the air after an incursion. */
	public record Aftermath(Outcome outcome, Earth target, long seed, int left, int total) {
		public float amount() {
			return MathHelper.clamp(Math.min(left / 1200f, 1), 0, 1);
		}

		NbtCompound write() {
			NbtCompound n = new NbtCompound();
			n.putString("outcome", outcome.key());
			n.putString("target", target.key);
			n.putLong("seed", seed);
			n.putInt("left", left);
			n.putInt("total", total);
			return n;
		}

		@Nullable
		public static Aftermath read(NbtCompound n) {
			Earth t = Earth.byKey(n.getString("target"));
			for (Outcome o : Outcome.values()) if (t != null && o.key().equals(n.getString("outcome"))) return new Aftermath(o, t, n.getLong("seed"), n.getInt("left"), Math.max(1, n.getInt("total")));
			return null;
		}
	}

	/** Time of an Earth since its last check, how many checks there have been and how many of them began something. */
	public static final class Clock {
		public int ticks, checks, hits;
	}

	/** A machine that holds on to reality, wherever it stands, loaded or not. */
	public record Device(Kind kind, boolean on) {
		public enum Kind { ANCHOR, STABILIZER }
	}

	private final Map<Earth, Incursion> active = new EnumMap<>(Earth.class);
	private final Map<Earth, Clock> clocks = new EnumMap<>(Earth.class);
	private final Map<Earth, Aftermath> aftermath = new EnumMap<>(Earth.class);
	/** Earths that no longer exist, and the time of the world when that happened. */
	private final Map<Earth, Long> gone = new EnumMap<>(Earth.class);
	private final Map<GlobalPos, Device> devices = new HashMap<>();
	/** Blocks that a collapse has changed, to be able to put them back. */
	final Scars scars = new Scars();
	/** Earths that somebody has identified, and the last things that happened between them. */
	private final Set<Earth> known = EnumSet.of(Earth.HOME);
	private final List<NbtCompound> log = new ArrayList<>();
	private final Random random = Random.create();
	private int sync;

	public static Multiverse get(MinecraftServer server) {
		return server.getOverworld().getPersistentStateManager().getOrCreate(TYPE, "orbitwright_multiverse");
	}

	// ------------------------------------------------------------------ questions

	@Nullable
	public Incursion incursion(Earth e) {
		return e == null ? null : active.get(e);
	}

	@Nullable
	public Incursion incursion(World world) {
		return incursion(Earth.of(world.getRegistryKey()));
	}

	public Collection<Incursion> incursions() {
		return active.values();
	}

	@Nullable
	public Aftermath aftermath(Earth e) {
		return e == null ? null : aftermath.get(e);
	}

	public Clock clock(Earth e) {
		return clocks.computeIfAbsent(e, k -> new Clock());
	}

	public boolean gone(Earth e) {
		return gone.containsKey(e);
	}

	public boolean known(Earth e) {
		return e != null && known.contains(e);
	}

	public void learn(Earth e) {
		if (known.add(e)) changed();
	}

	/** Is this place held by an anchor? */
	public boolean anchored(World world, double x, double y, double z) {
		for (var d : devices.entrySet()) if (d.getValue().on && d.getValue().kind == Device.Kind.ANCHOR && d.getKey().dimension() == world.getRegistryKey() && d.getKey().pos().getSquaredDistance(x, y, z) < ANCHOR_RADIUS * ANCHOR_RADIUS) return true;
		return false;
	}

	/** Something has gone wrong, and reality pays for it. */
	public void strain(Incursion i, float amount) {
		i.stability(Math.max(1, i.stability() - amount));
		changed();
	}

	private void note(MinecraftServer server, String what, Earth target, Earth affected) {
		NbtCompound n = new NbtCompound();
		n.putString("what", what);
		n.putString("target", target.key);
		n.putString("affected", affected.key);
		n.putLong("time", server.getOverworld().getTime());
		log.add(n);
		while (log.size() > 12) log.removeFirst();
	}

	/** Ticks until the next check. */
	public int untilCheck(Earth e) {
		return Math.max(0, interval() - clock(e).ticks);
	}

	private static int interval() {
		return Math.max(1, (int) Math.round(OwConfig.get().incursions.intervalMinutes * Incursion.MINUTE));
	}

	/** Earths that could come close to this one now. */
	public List<Earth> candidates(Earth affected) {
		List<Earth> out = new ArrayList<>();
		for (Earth e : Earth.ALL) if (e.alternate() && e != affected && !gone(e) && active.values().stream().noneMatch(i -> i.target == e || i.affected == e)) out.add(e);
		return out;
	}

	/** Anchors that have power, on the Earth in question. */
	public int anchors(Earth e) {
		return count(e, d -> d.kind == Device.Kind.ANCHOR && d.on);
	}

	public boolean held(Earth e) {
		return count(e, d -> d.kind == Device.Kind.STABILIZER && d.on) > 0;
	}

	private int count(Earth e, Predicate<Device> which) {
		int n = 0;
		for (var d : devices.entrySet()) if (d.getKey().dimension() == e.world() && which.test(d.getValue())) n++;
		return n;
	}

	/** Part of the wear that machines hold back on this Earth. */
	public float hold(Earth e) {
		float left = Math.max(.4f, (float) Math.pow(.85, anchors(e)));
		return 1 - (held(e) ? left * .5f : left);
	}

	/** Kilometres to an Earth, as the instruments show it. */
	public double distance(Earth e, long time) {
		for (Incursion i : active.values()) if (i.target == e) return i.distance();
		return e.distanceAt(time);
	}

	// ------------------------------------------------------------------ changes

	public void device(World world, BlockPos pos, Device.Kind kind, boolean on) {
		GlobalPos at = GlobalPos.create(world.getRegistryKey(), pos.toImmutable());
		Device now = new Device(kind, on);
		if (!now.equals(devices.put(at, now))) changed();
	}

	public void forget(World world, BlockPos pos) {
		if (devices.remove(GlobalPos.create(world.getRegistryKey(), pos.toImmutable())) != null) changed();
	}

	/** People live on another Earth now: what happened around the one before is over. */
	void moved() {
		active.remove(Earth.HOME);
		aftermath.remove(Earth.HOME);
		clocks.remove(Earth.HOME);
		changed();
	}

	void changed() {
		markDirty();
		sync = 0;
	}

	/** Begins an incursion. @return null when this Earth has one already or nothing is left that could come */
	@Nullable
	public Incursion start(Earth affected, Phase phase, @Nullable Earth target) {
		if (active.containsKey(affected)) return null;
		List<Earth> all = candidates(affected);
		if (target == null && !all.isEmpty()) target = all.get(random.nextInt(all.size()));
		if (target == null || !all.contains(target)) return null;
		Incursion i = new Incursion(affected, target, random.nextLong());
		i.begin(phase);
		active.put(affected, i);
		aftermath.remove(affected);
		clock(affected).ticks = 0;
		Orbitwright.LOGGER.info("Incursion: {} approaches {}, phase {}, {} minutes in all", target.designation, affected.designation, phase.key(), i.total() / Incursion.MINUTE);
		changed();
		return i;
	}

	/** One throw of the dice with the settings as they are. @return the incursion it began, or null */
	@Nullable
	public Incursion check(Earth affected) {
		if (active.containsKey(affected) || candidates(affected).isEmpty()) return null;
		Clock c = clock(affected);
		c.checks++;
		markDirty();
		if (random.nextDouble() * 100 >= OwConfig.get().incursions.probability) return null;
		c.hits++;
		return start(affected, Phase.ANOMALIES, null);
	}

	public void end(Incursion i, Outcome how) {
		if (!i.running()) return;
		i.end(how);
		changed();
	}

	/** Goes on to the next phase. @return false at the last one */
	public boolean advance(Incursion i) {
		if (!i.running() || i.phase().next() == null) return false;
		i.begin(i.phase().next());
		changed();
		return true;
	}

	/** Away with it, without any consequence. */
	public void stop(MinecraftServer server, Earth affected) {
		Incursion i = active.remove(affected);
		if (i == null) return;
		calm(server, i);
		clock(affected).ticks = 0;
		changed();
	}

	/** Forgets everything that has to do with events: also what they left in the sky, on the ground and among the Earths. */
	public int reset(MinecraftServer server) {
		for (Incursion i : active.values()) calm(server, i);
		active.clear();
		aftermath.clear();
		gone.clear();
		clocks.clear();
		log.clear();
		int back = scars.restore(server);
		changed();
		return back;
	}

	/** Gives back the weather it has made. */
	private static void calm(MinecraftServer server, Incursion i) {
		ServerWorld w = server.getWorld(i.affected.world());
		if (w == null) return;
		dev.orbitwright.weather.Skies.get(w).calm(w, i.ownWeather());
	}

	/** The crack in reality has been closed by somebody. */
	public void sealed(ServerWorld world, ServerPlayerEntity by) {
		Incursion i = incursion(world);
		if (i == null || !i.running()) return;
		i.sealed++;
		i.stability(i.stability() + (float) OwConfig.get().incursions.sealGain);
		changed();
	}

	// ------------------------------------------------------------------ time

	public static void tick(MinecraftServer server) {
		if (!server.getTickManager().shouldTick()) return;
		get(server).run(server);
	}

	private void run(MinecraftServer server) {
		if (server.getPlayerManager().getPlayerList().isEmpty()) return;      // no active world time without anybody in it
		for (Earth e : Earth.ALL) {
			ServerWorld w = server.getWorld(e.world());
			if (w == null || e.alternate() && w.getPlayers().isEmpty()) continue;
			Incursion i = active.get(e);
			if (i != null) course(server, w, i);
			else if (OwConfig.get().incursions.enabled && !candidates(e).isEmpty()) {
				Clock c = clock(e);
				if (++c.ticks >= interval()) {
					c.ticks = 0;
					check(e);
				}
			}
			Aftermath a = aftermath.get(e);
			if (a != null) {
				if (a.left <= 1) {
					aftermath.remove(e);
					changed();
				} else aftermath.put(e, new Aftermath(a.outcome, a.target, a.seed, a.left - 1, a.total));
			}
		}
		double back = OwConfig.get().incursions.returnDays;
		if (back > 0) for (Iterator<Long> it = gone.values().iterator(); it.hasNext(); ) if (server.getOverworld().getTime() - it.next() > back * 24000) {
			it.remove();                                                   // another branch has taken its place
			changed();
		}
		markDirty();
		if (sync-- <= 0) {
			sync = active.isEmpty() ? SYNC * 6 : SYNC;
			MultiversePayload p = new MultiversePayload(snapshot(server));
			for (ServerPlayerEntity s : server.getPlayerManager().getPlayerList()) OwNetworking.send(s, p);
		}
	}

	private void course(MinecraftServer server, ServerWorld w, Incursion i) {
		i.advance(hold(i.affected));
		if (i.running()) {
			if (i.stability() <= 0 && i.phase() == Phase.FINAL || i.ticks() >= i.length()) {
				if (i.phase() != Phase.FINAL) {
					i.next();
					if (i.phase() == Phase.EMERGENCE) known.add(i.target);               // everybody can see it now
					if (i.phase() == Phase.FINAL && i.stability() >= OwConfig.get().incursions.holdsAt) i.end(Outcome.PREVENTED);      // reality was kept strong enough
					changed();
				} else end(i, Outcome.COLLAPSE);
			}
			Effects.tick(w, i, random);
			return;
		}
		Effects.finale(server, w, i, this);
		if (i.outcomeTicks() < i.outcome().ticks) return;
		active.remove(i.affected);
		calm(server, i);
		note(server, i.outcome().key(), i.target, i.affected);
		if (i.outcome() == Outcome.SEVERED || i.outcome() == Outcome.COLLAPSE) lose(server, i.target);
		int minutes = switch (i.outcome()) {
			case PREVENTED -> 10;
			case STABILIZED -> 20;
			case SEVERED -> 40;
			case COLLAPSE -> 0;
		};
		int left = i.outcome() == Outcome.COLLAPSE ? (int) (OwConfig.get().incursions.aftermathMinutes * Incursion.MINUTE) : minutes * Incursion.MINUTE;
		if (i.affected == Earth.HOME && i.outcome() == Outcome.COLLAPSE && Escape.finish(server)) left = 0;
		if (left > 0) aftermath.put(i.affected, new Aftermath(i.outcome(), i.target, i.seed, left, left));
		changed();
	}

	/** An Earth is no more. Whoever is there is brought home first; the world itself is kept, it only cannot be reached. */
	private void lose(MinecraftServer server, Earth target) {
		gone.put(target, server.getOverworld().getTime());
		active.remove(target);
		ServerWorld w = server.getWorld(target.world());
		if (w != null) for (ServerPlayerEntity p : List.copyOf(w.getPlayers())) Gates.rescue(p);
	}

	/** The shot of an Earthbreaker. It can also hit an Earth that is not close to any other. @return the event the clients show, if there is one */
	@Nullable
	public Incursion destroy(MinecraftServer server, Earth target, @Nullable Earth from) {
		for (Incursion i : active.values()) if (i.target == target) {
			end(i, Outcome.SEVERED);
			return i;
		}
		if (from == null || active.containsKey(from)) {
			note(server, Outcome.SEVERED.key(), target, from == null ? Earth.HOME : from);
			lose(server, target);
			changed();
			return null;
		}
		Incursion i = new Incursion(from, target, random.nextLong());              // far away, but it can be watched
		i.begin(Phase.ANOMALIES);
		active.put(from, i);
		end(i, Outcome.SEVERED);
		return i;
	}

	public static void anomaly(ServerWorld w, AnomalyPayload p) {
		for (ServerPlayerEntity s : w.getPlayers()) OwNetworking.send(s, p);
	}

	// ------------------------------------------------------------------ saving

	/** Everything a client has to know, for the sky and for the monitors. */
	public NbtCompound snapshot(MinecraftServer server) {
		NbtCompound n = new NbtCompound();
		NbtList l = new NbtList();
		for (Incursion i : active.values()) {
			NbtCompound c = i.write();
			c.putFloat("hold", hold(i.affected));
			c.putInt("anchors", anchors(i.affected));
			l.add(c);
		}
		n.put("incursions", l);
		l = new NbtList();
		for (var a : aftermath.entrySet()) {
			NbtCompound c = a.getValue().write();
			c.putString("earth", a.getKey().key);
			l.add(c);
		}
		n.put("aftermath", l);
		NbtCompound g = new NbtCompound();
		gone.forEach((k, v) -> g.putLong(k.key, v));
		n.put("gone", g);
		NbtList k = new NbtList();
		for (Earth e : known) k.add(NbtString.of(e.key));
		n.put("known", k);
		NbtList h = new NbtList();
		h.addAll(log);
		n.put("log", h);
		n.putInt("home", Homes.get(server).now());
		n.putDouble("probability", OwConfig.get().incursions.probability);
		n.putDouble("interval", OwConfig.get().incursions.intervalMinutes);
		n.putDouble("holds", OwConfig.get().incursions.holdsAt);
		return n;
	}

	public static void join(ServerPlayerEntity p) {
		OwNetworking.send(p, new MultiversePayload(get(p.server).snapshot(p.server)));
	}

	public static Multiverse fromNbt(NbtCompound n, RegistryWrapper.WrapperLookup lookup) {
		Multiverse m = new Multiverse();
		for (NbtElement e : n.getList("incursions", NbtElement.COMPOUND_TYPE)) {
			Incursion i = Incursion.read((NbtCompound) e);
			if (i != null) m.active.put(i.affected, i);
		}
		for (NbtElement e : n.getList("aftermath", NbtElement.COMPOUND_TYPE)) {
			Aftermath a = Aftermath.read((NbtCompound) e);
			Earth at = Earth.byKey(((NbtCompound) e).getString("earth"));
			if (a != null && at != null) m.aftermath.put(at, a);
		}
		NbtCompound c = n.getCompound("clocks"), g = n.getCompound("gone");
		for (Earth e : Earth.ALL) {
			int[] v = c.getIntArray(e.key);
			if (v.length == 3) {
				Clock k = m.clock(e);
				k.ticks = v[0];
				k.checks = v[1];
				k.hits = v[2];
			}
			if (g.contains(e.key)) m.gone.put(e, g.getLong(e.key));
		}
		for (NbtElement e : n.getList("devices", NbtElement.COMPOUND_TYPE)) {
			NbtCompound d = (NbtCompound) e;
			Identifier w = Identifier.tryParse(d.getString("world"));
			if (w != null) m.devices.put(GlobalPos.create(RegistryKey.of(RegistryKeys.WORLD, w), BlockPos.fromLong(d.getLong("pos"))), new Device(d.getBoolean("anchor") ? Device.Kind.ANCHOR : Device.Kind.STABILIZER, d.getBoolean("on")));
		}
		for (NbtElement e : n.getList("known", NbtElement.STRING_TYPE)) if (Earth.byKey(e.asString()) != null) m.known.add(Earth.byKey(e.asString()));
		for (NbtElement e : n.getList("log", NbtElement.COMPOUND_TYPE)) m.log.add((NbtCompound) e);
		m.scars.read(n.getList("scars", NbtElement.COMPOUND_TYPE), lookup);
		return m;
	}

	@Override
	public NbtCompound writeNbt(NbtCompound n, RegistryWrapper.WrapperLookup lookup) {
		NbtList l = new NbtList();
		for (Incursion i : active.values()) l.add(i.write());
		n.put("incursions", l);
		l = new NbtList();
		for (var a : aftermath.entrySet()) {
			NbtCompound c = a.getValue().write();
			c.putString("earth", a.getKey().key);
			l.add(c);
		}
		n.put("aftermath", l);
		NbtCompound c = new NbtCompound(), g = new NbtCompound();
		clocks.forEach((k, v) -> c.putIntArray(k.key, new int[]{v.ticks, v.checks, v.hits}));
		n.put("clocks", c);
		gone.forEach((k, v) -> g.putLong(k.key, v));
		n.put("gone", g);
		l = new NbtList();
		for (var d : devices.entrySet()) {
			NbtCompound x = new NbtCompound();
			x.putString("world", d.getKey().dimension().getValue().toString());
			x.putLong("pos", d.getKey().pos().asLong());
			x.putBoolean("anchor", d.getValue().kind == Device.Kind.ANCHOR);
			x.putBoolean("on", d.getValue().on);
			l.add(x);
		}
		n.put("devices", l);
		l = new NbtList();
		for (Earth e : known) l.add(NbtString.of(e.key));
		n.put("known", l);
		l = new NbtList();
		l.addAll(log);
		n.put("log", l);
		n.put("scars", scars.write());
		return n;
	}
}
