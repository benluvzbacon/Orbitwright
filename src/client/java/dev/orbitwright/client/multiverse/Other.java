package dev.orbitwright.client.multiverse;

import dev.orbitwright.client.space.OtherEarths;
import dev.orbitwright.multiverse.Homes;
import dev.orbitwright.client.cinema.Director;
import dev.orbitwright.client.hud.OwHud;
import dev.orbitwright.config.OwConfig;
import dev.orbitwright.multiverse.Earth;
import dev.orbitwright.multiverse.Incursion;
import dev.orbitwright.multiverse.Multiverse;
import dev.orbitwright.multiverse.Outcome;
import dev.orbitwright.multiverse.Phase;
import dev.orbitwright.net.AnomalyPayload;
import dev.orbitwright.net.MultiversePayload;
import dev.orbitwright.registry.ModSounds;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.random.Random;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** What this client knows about the other Earths, and how much of it can be seen and heard at the moment. */
public final class Other {
	/** A strange thing that lasts a few seconds. */
	public static final class Strange {
		public final AnomalyPayload what;
		public int age;
		public final int life;
		public final Vector3f dir;
		public final float seed;

		Strange(AnomalyPayload what) {
			this.what = what;
			Random r = Random.create(what.seed());
			life = switch (what.kind()) {
				case PULSE -> 80 + r.nextInt(70);
				case LIFT -> 40;
				case TREMOR -> 70;
				case WHISPER -> 50;
				case DRIFT -> 60;
			};
			double a = r.nextDouble() * Math.PI * 2, e = .25 + r.nextDouble() * .8;
			dir = new Vector3f((float) (Math.cos(a) * Math.cos(e)), (float) Math.sin(e), (float) (Math.sin(a) * Math.cos(e)));
			seed = r.nextFloat() * 20;
		}

		public float strength(float delta) {
			float t = (age + delta) / life;
			return MathHelper.clamp(Math.min(t * 7, (1 - t) * 3.5f), 0, 1);
		}
	}

	private static final Map<Earth, Incursion> INCURSIONS = new EnumMap<>(Earth.class);
	private static final Map<Earth, Float> HOLD = new EnumMap<>(Earth.class);
	private static final Map<Earth, Multiverse.Aftermath> AFTER = new EnumMap<>(Earth.class);
	private static final Map<Earth, Long> GONE = new EnumMap<>(Earth.class);
	private static final java.util.Set<Earth> KNOWN = java.util.EnumSet.noneOf(Earth.class);
	private static final List<NbtCompound> LOG = new ArrayList<>();
	public static final List<Strange> STRANGE = new ArrayList<>();
	public static double probability = 5, interval = 30, holds = 50;
	private static int anchors;
	private static Phase told;
	private static Outcome ended;
	private static long toldSeed;
	private static Drone drone;
	private static float flash;
	/** Number of the Earth the player was on last, ticks the light takes that hides the way to another one. */
	private static int home, arriving;

	/** On the way from one Earth like ours to another. */
	public static boolean arriving() {
		return arriving > 0 || here() instanceof Incursion i && i.outcome() == Outcome.COLLAPSE && i.outcomeTicks() > Outcome.TOUCH;
	}

	public static void accept(MultiversePayload p) {
		NbtCompound n = p.state();
		Homes.told(n.getInt("home"));
		INCURSIONS.clear();
		AFTER.clear();
		GONE.clear();
		for (NbtElement e : n.getList("incursions", NbtElement.COMPOUND_TYPE)) {
			Incursion i = Incursion.read((NbtCompound) e);
			if (i == null) continue;
			INCURSIONS.put(i.affected, i);
			HOLD.put(i.affected, ((NbtCompound) e).getFloat("hold"));
			anchors = ((NbtCompound) e).getInt("anchors");
		}
		for (NbtElement e : n.getList("aftermath", NbtElement.COMPOUND_TYPE)) {
			Multiverse.Aftermath a = Multiverse.Aftermath.read((NbtCompound) e);
			Earth at = Earth.byKey(((NbtCompound) e).getString("earth"));
			if (a != null && at != null) AFTER.put(at, a);
		}
		NbtCompound g = n.getCompound("gone");
		for (Earth e : Earth.ALL) if (g.contains(e.key)) GONE.put(e, g.getLong(e.key));
		KNOWN.clear();
		for (NbtElement e : n.getList("known", NbtElement.STRING_TYPE)) if (Earth.byKey(e.asString()) != null) KNOWN.add(Earth.byKey(e.asString()));
		LOG.clear();
		for (NbtElement e : n.getList("log", NbtElement.COMPOUND_TYPE)) LOG.addFirst((NbtCompound) e);
		probability = n.getDouble("probability");
		interval = n.getDouble("interval");
		holds = n.getDouble("holds");
	}

	public static void clear() {
		INCURSIONS.clear();
		AFTER.clear();
		GONE.clear();
		KNOWN.clear();
		LOG.clear();
		STRANGE.clear();
		Floaters.clear();
		home = arriving = 0;
		Homes.told(1);
		told = null;
		ended = null;
		toldSeed = 0;
		drone = null;
	}

	// ------------------------------------------------------------------ questions

	@Nullable
	public static Incursion here() {
		ClientWorld w = MinecraftClient.getInstance().world;
		return w == null ? null : INCURSIONS.get(Earth.of(w.getRegistryKey()) == null ? Earth.HOME : Earth.of(w.getRegistryKey()));
	}

	@Nullable
	public static Incursion at(Earth e) {
		return INCURSIONS.get(e);
	}

	/** The incursion this Earth takes part in as the one that comes. */
	@Nullable
	public static Incursion coming(Earth e) {
		for (Incursion i : INCURSIONS.values()) if (i.target == e) return i;
		return null;
	}

	@Nullable
	public static Multiverse.Aftermath after() {
		ClientWorld w = MinecraftClient.getInstance().world;
		Earth e = w == null ? null : Earth.of(w.getRegistryKey());
		return e == null ? null : AFTER.get(e);
	}

	/** Has anybody identified it? */
	public static boolean known(Earth e) {
		return e == Earth.HOME || KNOWN.contains(e);
	}

	/** The last things that happened, the newest first. */
	public static List<NbtCompound> log() {
		return LOG;
	}

	public static boolean gone(Earth e) {
		return GONE.containsKey(e);
	}

	public static int anchors() {
		return anchors;
	}

	public static float hold(Earth e) {
		return HOLD.getOrDefault(e, 0f);
	}

	/** 0..1 how strong everything is that an incursion shows, as set by the player. */
	public static float vividness() {
		return (float) OwConfig.get().graphics.incursion;
	}

	/** Smooth position on the way from 0 to 5. */
	public static float step(Incursion i, float delta) {
		return i.running() ? i.step() + delta / i.length() : i.step();
	}

	/** 0..1: how different the air is from normal. */
	public static float strangeness(float delta) {
		Incursion i = here();
		Multiverse.Aftermath a = after();
		float s = 0;
		if (i != null) {
			float x = step(i, delta), t = i.outcomeTicks() + delta;
			s = MathHelper.clamp(x < 1 ? .10f + .12f * x : x < 2 ? .22f + .16f * (x - 1) : x < 3 ? .38f + .22f * (x - 2) : .60f + .25f * (x - 3), 0, 1) * (.65f + .35f * i.violence);
			if (i.outcome() == Outcome.COLLAPSE) s = MathHelper.lerp(MathHelper.clamp(t / Outcome.WHITE, 0, 1), s, 1);
			else if (i.outcome() != null) s *= 1 - MathHelper.clamp(t / i.outcome().ticks * 1.3f, 0, 1);
		} else if (a != null) s = (a.outcome() == Outcome.COLLAPSE ? .5f : a.outcome() == Outcome.SEVERED ? .22f : .08f) * a.amount();
		return s * vividness();
	}

	/** Colour of everything that comes from the other side. */
	@Nullable
	public static Earth colour() {
		Incursion i = here();
		Multiverse.Aftermath a = after();
		return i != null ? i.target : a != null ? a.target() : null;
	}

	/** A short light over the whole sky. */
	public static float flash(float delta) {
		return Math.max(0, flash - delta * .06f);
	}

	/** 0..1: everything is white. */
	public static float white(float delta) {
		Incursion i = here();
		if (arriving > 0) return MathHelper.clamp((arriving - delta) / 50, 0, 1);
		if (i == null || i.outcome() != Outcome.COLLAPSE) return 0;
		float t = i.outcomeTicks() + delta;
		if (OtherEarths.outside()) return MathHelper.clamp((t - Outcome.COLLAPSE.ticks + 46) / 44, 0, 1);
		return t < Outcome.WHITE ? (float) Math.pow(MathHelper.clamp((t - Outcome.WHITE + 120) / 120, 0, 1), 2.2) : 1 - MathHelper.clamp((t - Outcome.AWAKE) / (Outcome.COLLAPSE.ticks - Outcome.AWAKE), 0, 1);
	}

	// ------------------------------------------------------------------ time

	public static void accept(AnomalyPayload p) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.world == null || mc.player == null) return;
		if (OtherEarths.outside() && p.kind() != AnomalyPayload.Kind.PULSE) return;                 // all of that happens down there
		Strange s = new Strange(p);
		if (STRANGE.size() > 12) STRANGE.removeFirst();
		STRANGE.add(s);
		float power = p.power() * vividness();
		switch (p.kind()) {
			case TREMOR -> {
				Director.shake(.5f * p.power());
				play(ModSounds.INCURSION_TREMOR, .5f + .6f * p.power(), .9f);
			}
			case PULSE -> play(ModSounds.PORTAL_PULSE, .35f + .5f * p.power(), .9f + .2f * mc.world.random.nextFloat());
			case LIFT -> Floaters.burst(mc.world, p.x(), p.z(), power);
			case WHISPER -> {
				play(ModSounds.INCURSION_WHISPER, .4f + .4f * p.power(), 1.15f);
				for (int i = 0; i < 26 * power + 6; i++) mc.world.addParticle(ParticleTypes.REVERSE_PORTAL, p.x() + mc.world.random.nextGaussian() * 2, p.y() + 1.2 + mc.world.random.nextGaussian(), p.z() + mc.world.random.nextGaussian() * 2, 0, .03, 0);
			}
			case DRIFT -> {
				play(ModSounds.INCURSION_TREMOR, .5f, 1.5f);
				for (int i = 0; i < 60; i++) mc.world.addParticle(ParticleTypes.END_ROD, p.x() + mc.world.random.nextGaussian() * 9, p.y() + mc.world.random.nextFloat() * 2, p.z() + mc.world.random.nextGaussian() * 9, 0, .06 + .05 * mc.world.random.nextFloat(), 0);
			}
		}
	}

	private static void play(SoundEvent s, float volume, float pitch) {
		MinecraftClient.getInstance().getSoundManager().play(new PositionedSoundInstance(s.getId(), SoundCategory.AMBIENT, volume, pitch, SoundInstance.createRandom(), false, 0, SoundInstance.AttenuationType.NONE, 0, 0, 0, true));
	}

	public static void tick(ClientWorld w) {
		MinecraftClient mc = MinecraftClient.getInstance();
		ClientPlayerEntity p = mc.player;
		if (p == null) return;
		int number = Homes.number(w.getRegistryKey());
		if (number > 0) {
			if (home > 0 && number != home) {
				arriving = 110;
				play(ModSounds.NEW_EARTH, 1, 1);
				tell(p, "new_earth", false);
			}
			home = number;
		}
		// as long as nothing can be seen of the new Earth, the light stays
		if (arriving > 0 && (arriving > 50 || OtherEarths.ready() || p.getY() < 400)) arriving -= arriving > 50 && OtherEarths.ready() ? 2 : 1;
		if (!w.getTickManager().shouldTick()) return;
		for (Incursion i : INCURSIONS.values()) i.advance(hold(i.affected));
		STRANGE.removeIf(s -> ++s.age > s.life);
		flash = Math.max(0, flash - .06f);
		Incursion i = Earth.of(w.getRegistryKey()) == null ? null : here();
		Floaters.tick(w, p, i);
		if (i != null && (drone == null || drone.isDone())) mc.getSoundManager().play(drone = new Drone());
		if (i == null) {
			told = null;
			ended = null;
			return;
		}
		if (toldSeed != i.seed) {
			toldSeed = i.seed;
			told = null;
			ended = null;
		}
		if (i.running() && told != i.phase()) {
			boolean fresh = i.ticks() < 200;
			told = i.phase();
			if (fresh) {
				if (told == Phase.ANOMALIES) play(ModSounds.INCURSION_BEGIN, .55f, 1);
				else {
					play(ModSounds.INCURSION_PHASE, .9f, 1.06f - .06f * told.ordinal());
					if (told == Phase.INSTABILITY) play(ModSounds.PORTAL_OPEN, 1, .8f);                // the spark becomes a gate
					flash = Math.max(flash, .5f * vividness());
					if (told.ordinal() >= Phase.CRITICAL.ordinal()) Director.shake(.5f);
				}
			}
			if (OwHud.worn(p) || told != Phase.ANOMALIES) tell(p, told == Phase.ANOMALIES ? "anomaly" : told.key(), told != Phase.ANOMALIES);
		}
		if (i.running()) return;
		int t = i.outcomeTicks();
		if (ended != i.outcome()) {
			ended = i.outcome();
			tell(p, switch (ended) {
				case PREVENTED -> "held";
				case STABILIZED -> "stabilized";
				case SEVERED -> "target_locked";
				case COLLAPSE -> "collapse";
			}, ended == Outcome.COLLAPSE || ended == Outcome.SEVERED);
			if (t < 60) {
				if (ended == Outcome.PREVENTED || ended == Outcome.STABILIZED) play(ModSounds.INCURSION_HELD, 1, 1);
				flash = .6f * vividness();
			}
		}
		if ((ended == Outcome.PREVENTED || ended == Outcome.STABILIZED) && t == (int) (ended.ticks * .64f) || ended == Outcome.SEVERED && t == Outcome.BREAK + 60) {
			play(ModSounds.PORTAL_CLOSE, 1, .8f);
			flash = Math.max(flash, .5f * vividness());
		}
		if (ended == Outcome.SEVERED) {
			if (t == Outcome.BREAK) {
				play(ModSounds.EARTH_SHATTER, 1, 1);
				flash = 1;
				Director.shake(.8f);
			}
			if (t == Outcome.GONE) tell(p, "severed", false);
		}
		if (ended == Outcome.COLLAPSE && OtherEarths.outside()) {
			if (t == Outcome.GLOW) play(ModSounds.INCURSION_CRACK, 1, .6f);
			if (t == Outcome.TOUCH) {
				play(ModSounds.WORLD_BREAK, 1, 1);
				flash = 1;
				Director.shake(1);
			}
			if (t == Outcome.TOUCH + 90) Director.shake(.4f);                                // and what flies past
			return;
		}
		if (ended == Outcome.COLLAPSE) {
			if (t == Outcome.WHITE - 380) play(ModSounds.INCURSION_COLLAPSE, 1, 1);
			if (t < Outcome.WHITE && t % 24 == 0) Director.shake(.15f + .75f * t / Outcome.WHITE);
			if (t == Outcome.WHITE - 20) play(ModSounds.EARTH_SHATTER, 1, .7f);
		}
		if (w.random.nextInt(4) == 0 && ended == Outcome.COLLAPSE && t < Outcome.WHITE) for (int k = 0; k < 3; k++) w.addParticle(ParticleTypes.REVERSE_PORTAL, p.getX() + w.random.nextGaussian() * 14, p.getY() + w.random.nextFloat() * 3, p.getZ() + w.random.nextGaussian() * 14, 0, .2, 0);
	}

	private static void tell(ClientPlayerEntity p, String key, boolean warning) {
		String k = "notice.orbitwright." + key;
		if (OwHud.worn(p)) OwHud.notice(k, warning);
		else p.sendMessage(net.minecraft.text.Text.translatable(k).withColor(warning ? 0xFF6A55 : 0x7FE3FF), true);
	}

	/** The voice of the whole thing: louder the further it gets. */
	private static final class Drone extends MovingSoundInstance {
		Drone() {
			super(ModSounds.INCURSION_DRONE, SoundCategory.AMBIENT, SoundInstance.createRandom());
			repeat = true;
			repeatDelay = 0;
			relative = true;
			attenuationType = AttenuationType.NONE;
			volume = .01f;
		}

		@Override
		public void tick() {
			ClientWorld w = MinecraftClient.getInstance().world;
			Incursion i = w == null || Earth.of(w.getRegistryKey()) == null ? null : here();
			float want = i == null ? 0 : MathHelper.clamp((Other.step(i, 0) - .3f) / 4.5f, 0, 1) * .75f;
			if (i != null && !i.running()) want = i.outcome() == Outcome.COLLAPSE ? i.outcomeTicks() < Outcome.WHITE ? 1 : 0 : want * .3f;
			volume += MathHelper.clamp(want - volume, -.012f, .006f);
			pitch = i == null ? 1 : .9f + .04f * Other.step(i, 0);
			if (volume <= .001f && i == null) setDone();
		}

		@Override
		public boolean canPlay() {
			return true;
		}

		@Override
		public boolean shouldAlwaysPlay() {
			return true;
		}
	}

	private Other() {}
}
