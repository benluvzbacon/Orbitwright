package dev.orbitwright.weather;

import dev.orbitwright.config.OwConfig;
import dev.orbitwright.multiverse.Earth;
import dev.orbitwright.multiverse.Incursion;
import dev.orbitwright.multiverse.Multiverse;
import dev.orbitwright.net.BoltPayload;
import dev.orbitwright.net.OwNetworking;
import dev.orbitwright.net.SkyPayload;
import dev.orbitwright.space.Noise;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.GameRules;
import net.minecraft.world.Heightmap;
import net.minecraft.world.PersistentState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * The weather of one Earth beyond "rain or no rain": how much of the sky is covered, how hard a storm is, the wind, lightning and
 * tornadoes. The home world keeps the rhythm of the game; the alternate Earths have a weather of their own.
 */
public final class Skies extends PersistentState {
	private static final Type<Skies> TYPE = new Type<>(Skies::new, Skies::fromNbt, null);
	public static final RegistryKey<DamageType> DEBRIS = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, dev.orbitwright.Orbitwright.id("debris"));

	public enum Kind { CLEAR, OVERCAST, RAIN, STORM }

	/** 0..1, moving slowly towards what the weather wants. */
	private float cover = .3f, storm, rain;
	private float angle = .7f, wind = .2f;
	/** Alternate Earths only: the weather there and how long it will last. */
	private Kind own = Kind.CLEAR;
	private int left = 12000;
	/** Home world: a spell of grey sky without rain. */
	private int grey, untilGrey = 24000;
	/** How bad the storm that is under way will get. */
	private float severity = .6f;
	private final List<Tornado> tornadoes = new ArrayList<>();
	private int untilBolt = 100, sync;
	private boolean stormed;

	public static Skies get(ServerWorld w) {
		return w.getPersistentStateManager().getOrCreate(TYPE, "orbitwright_sky");
	}

	// ------------------------------------------------------------------ questions

	public float cover() {
		return cover;
	}

	public float storm() {
		return storm;
	}

	public float windAngle() {
		return angle;
	}

	public float wind() {
		return wind;
	}

	public Collection<Tornado> tornadoes() {
		return tornadoes;
	}

	public Kind kind(ServerWorld w) {
		if (Earth.of(w.getRegistryKey()) != Earth.HOME) return own;
		return w.getLevelProperties().isRaining() ? w.getLevelProperties().isThundering() ? Kind.STORM : Kind.RAIN : grey > 0 ? Kind.OVERCAST : Kind.CLEAR;
	}

	/** Wind that moves things here, blocks per tick and tick; only tornadoes have enough of it. */
	public boolean tornadoNear(Vec3d p, double range) {
		for (Tornado t : tornadoes) if (t.strength() > .05f && (t.x - p.x) * (t.x - p.x) + (t.z - p.z) * (t.z - p.z) < range * range) return true;
		return false;
	}

	// ------------------------------------------------------------------ changes

	/** Sets the weather by hand. */
	public void set(ServerWorld w, Kind k, int ticks) {
		if (Earth.of(w.getRegistryKey()) == Earth.HOME) {
			grey = k == Kind.OVERCAST ? ticks : 0;
			if (k == Kind.CLEAR || k == Kind.OVERCAST) w.setWeather(ticks, 0, false, false);
			else w.setWeather(0, ticks, true, k == Kind.STORM);
		} else {
			own = k;
			left = ticks;
		}
		if (k == Kind.STORM) severity = Math.max(severity, .8f);
		sync = 0;
		markDirty();
	}

	/** One step of time without lightning and tornadoes, for tests: the sky changes slowly. */
	public void forward(ServerWorld w) {
		int bolt = untilBolt;
		untilBolt = 9999;
		run(w);
		untilBolt = bolt;
	}

	/** At once at least this stormy, for the command and for tests. */
	public void rise(float least) {
		storm = Math.max(storm, least);
		cover = Math.max(cover, least + .3f);
		wind = Math.max(wind, least);
		sync = 0;
	}

	/** An incursion is over: the weather it has brought goes, and every tornado with it. */
	public void calm(ServerWorld w, boolean brought) {
		tornadoes.forEach(Tornado::dissolve);
		if (brought) set(w, Kind.CLEAR, 9000);
		sync = 0;
	}

	public Tornado spawn(ServerWorld w, double x, double z, float peak, int life) {
		int y = w.isChunkLoaded(MathHelper.floor(x) >> 4, MathHelper.floor(z) >> 4) ? w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, MathHelper.floor(x), MathHelper.floor(z)) : w.getSeaLevel() + 2;
		Tornado t = new Tornado(x, y, z, angle, peak, life, w.random.nextLong());
		tornadoes.add(t);
		sync = 0;
		markDirty();
		return t;
	}

	// ------------------------------------------------------------------ time

	public static void tick(ServerWorld w) {
		if (Earth.of(w.getRegistryKey()) == null || !w.getTickManager().shouldTick() || w.getPlayers().isEmpty()) return;
		get(w).run(w);
	}

	private void run(ServerWorld w) {
		Random r = w.random;
		Earth earth = Earth.of(w.getRegistryKey());
		OwConfig.Weather c = OwConfig.get().weather;
		long time = w.getTime();
		float calm = .30f + .16f * MathHelper.sin(time / 9100f) + .12f * MathHelper.sin(time / 3700f + 2), want = calm, hard = 0, wet = 0;
		if (earth == Earth.HOME) {
			if (w.getGameRules().getBoolean(GameRules.DO_WEATHER_CYCLE) && !w.isRaining()) {
				if (grey > 0) grey--;
				else if (--untilGrey <= 0) {
					grey = r.nextBetween(5000, 14000);
					untilGrey = r.nextBetween(20000, 70000);
				}
			}
			Kind k = kind(w);
			// the clouds come before the rain does
			int until = w.getLevelProperties() instanceof net.minecraft.world.level.ServerWorldProperties p && p.getClearWeatherTime() <= 0 && !p.isRaining() && w.getGameRules().getBoolean(GameRules.DO_WEATHER_CYCLE) ? p.getRainTime() : 99999;
			if (until < 2400) want = MathHelper.lerp(1 - until / 2400f, want, .8f);
			if (k == Kind.OVERCAST) want = .74f;
			if (k == Kind.RAIN) want = .9f;
			if (k == Kind.STORM) want = 1;
			hard = k == Kind.STORM ? severity : k == Kind.RAIN ? .22f : 0;
		} else {
			if (--left <= 0) change(earth, r);
			want = switch (own) {
				case CLEAR -> calm + (earth == Earth.CINDER ? .2f : earth == Earth.RIME ? .1f : 0);
				case OVERCAST -> .76f;
				case RAIN -> .9f;
				case STORM -> 1;
			};
			hard = own == Kind.STORM ? severity : own == Kind.RAIN ? .25f : 0;
			wet = own == Kind.RAIN || own == Kind.STORM ? 1 : 0;
		}
		if (!stormed && hard > .3f) severity = .55f + .45f * r.nextFloat();
		stormed = hard > .3f;
		Incursion i = Multiverse.get(w.getServer()).incursion(earth);
		if (i != null) {
			float s = i.storm();
			want = Math.max(want, MathHelper.clamp(.3f + s, 0, 1));
			if (s > hard) hard = s;
			if (s > .42f && !i.ownWeather() && kind(w) != Kind.STORM) {                    // now it makes weather of its own
				set(w, s > .55f ? Kind.STORM : Kind.RAIN, 24000);
				i.markWeather();
			} else if (s > .6f && i.ownWeather() && kind(w) == Kind.RAIN) set(w, Kind.STORM, 24000);
		}
		cover += MathHelper.clamp(want - cover, -.0009f, .0009f);
		storm += MathHelper.clamp(hard - storm, -.0016f, .0012f);
		wind += MathHelper.clamp(.15f + .25f * cover + .6f * storm - wind, -.002f, .002f);
		angle += .0009f * MathHelper.sin(time / 2900f) + .0006f * MathHelper.sin(time / 1300f + 1);
		if (earth != Earth.HOME) {
			rain += MathHelper.clamp(wet - rain, -.004f, .004f);
			w.setRainGradient(rain);
			w.setThunderGradient(own == Kind.STORM ? MathHelper.clamp(storm * 1.6f, 0, 1) : 0);
		}
		lightning(w, earth, i, r, c);
		tornadoes(w, r, c);
		if (time % 20 == 0) markDirty();
		if (sync-- <= 0) {
			sync = tornadoes.isEmpty() ? 20 : 4;
			send(w);
		}
	}

	private void change(Earth e, Random r) {
		float x = r.nextFloat();
		own = switch (e) {
			case CINDER -> x < .45f ? Kind.OVERCAST : x < .8f ? Kind.STORM : Kind.CLEAR;
			case VIRIDIA -> x < .35f ? Kind.CLEAR : x < .5f ? Kind.OVERCAST : x < .9f ? Kind.RAIN : Kind.STORM;
			case RIME -> x < .4f ? Kind.CLEAR : x < .55f ? Kind.OVERCAST : Kind.RAIN;
			default -> x < .7f ? Kind.CLEAR : x < .85f ? Kind.OVERCAST : Kind.STORM;
		};
		left = r.nextBetween(5000, 15000);
	}

	// ------------------------------------------------------------------ lightning

	private void lightning(ServerWorld w, Earth earth, @Nullable Incursion i, Random r, OwConfig.Weather c) {
		float strange = i == null || !i.running() && i.outcome() != dev.orbitwright.multiverse.Outcome.COLLAPSE ? 0 : Math.max(0, i.step() - .6f) / 4 * i.violence;
		float power = Math.max(storm > .28f ? storm : 0, strange);
		if (power <= .02f || c.lightning <= 0) {
			untilBolt = Math.min(untilBolt, 60);
			return;
		}
		if (--untilBolt > 0) return;
		untilBolt = (int) ((18 + 220 * (1 - power) * (1 - power)) * (.3 + 1.4 * r.nextDouble()) / c.lightning);
		if (r.nextFloat() < power * .35f) untilBolt = Math.min(untilBolt, 3 + r.nextInt(8));                       // they like to come in groups
		List<ServerPlayerEntity> all = w.getPlayers();
		ServerPlayerEntity p = all.get(r.nextInt(all.size()));
		boolean odd = strange > 0 && r.nextFloat() < strange * 1.6f || storm <= .28f, sky = r.nextFloat() < (odd ? .5f : .42f);
		double a = r.nextDouble() * Math.PI * 2, far = 50 + 850 * Math.pow(r.nextDouble(), .8);
		double x = p.getX() + Math.cos(a) * far, z = p.getZ() + Math.sin(a) * far;
		int colour = odd && i != null ? i.target.rift : earth.alternate() ? earth.rift : 0xC9D8FF;
		if (!sky && far < 140 && !odd && w.isRaining() && w.isChunkLoaded(MathHelper.floor(x) >> 4, MathHelper.floor(z) >> 4)) {       // close enough to be a real one
			net.minecraft.entity.LightningEntity e = net.minecraft.entity.EntityType.LIGHTNING_BOLT.create(w);
			BlockPos at = w.getTopPosition(Heightmap.Type.MOTION_BLOCKING, BlockPos.ofFloored(x, 0, z));
			if (e != null && w.hasRain(at)) {
				e.refreshPositionAfterTeleport(Vec3d.ofBottomCenter(at));
				e.setCosmetic(r.nextInt(5) != 0);
				w.spawnEntity(e);
				return;
			}
		}
		bolt(w, new BoltPayload(sky ? BoltPayload.Kind.CLOUD : BoltPayload.Kind.GROUND, x, ground(w, x, z), z, r.nextLong(), colour, .6f + .6f * r.nextFloat() * (.5f + power)));
	}

	private static double ground(ServerWorld w, double x, double z) {
		int bx = MathHelper.floor(x), bz = MathHelper.floor(z);
		return w.isChunkLoaded(bx >> 4, bz >> 4) ? w.getTopY(Heightmap.Type.MOTION_BLOCKING, bx, bz) : w.getSeaLevel();
	}

	public static void bolt(ServerWorld w, BoltPayload b) {
		for (ServerPlayerEntity s : w.getPlayers()) OwNetworking.send(s, b);
	}

	// ------------------------------------------------------------------ tornadoes

	private void tornadoes(ServerWorld w, Random r, OwConfig.Weather c) {
		for (Tornado t : List.copyOf(tornadoes)) {
			t.tick(w, this);
			if (storm < .25f) t.dissolve();
			if (t.over()) {
				tornadoes.remove(t);
				sync = 0;
			}
		}
		// once a minute a hard storm may make one, never more than two
		if (w.getTime() % 1200 != 0 || storm < .55f || tornadoes.size() > 1 || r.nextDouble() * 100 >= c.tornadoChance * (storm - .4) / .6) return;
		ServerPlayerEntity p = w.getPlayers().get(r.nextInt(w.getPlayers().size()));
		double a = r.nextDouble() * Math.PI * 2, far = 130 + r.nextDouble() * 120;
		spawn(w, p.getX() + Math.cos(a) * far, p.getZ() + Math.sin(a) * far, .35f + .9f * r.nextFloat() * storm, r.nextBetween(3600, 9000));
	}

	// ------------------------------------------------------------------ network, saving

	private SkyPayload payload() {
		List<SkyPayload.Funnel> l = new ArrayList<>();
		for (Tornado t : tornadoes) l.add(t.funnelPacket());
		return new SkyPayload(cover, storm, angle, wind, l);
	}

	private void send(ServerWorld w) {
		SkyPayload p = payload();
		for (ServerPlayerEntity s : w.getPlayers()) OwNetworking.send(s, p);
	}

	/** For somebody who has just come here. */
	public static void show(ServerPlayerEntity p) {
		if (Earth.of(p.getServerWorld().getRegistryKey()) != null) OwNetworking.send(p, get(p.getServerWorld()).payload());
	}

	/** Cold or heat of a place in degrees: what the biome says, colder with height, at night and in bad weather. */
	public static float temperature(ServerWorld w, Vec3d p) {
		BlockPos at = BlockPos.ofFloored(p);
		Earth e = Earth.of(w.getRegistryKey());
		float biome = w.getBiome(at).value().getTemperature(), deg = -14 + 30 * MathHelper.clamp(biome, -.6f, 2f);
		if (e == Earth.CINDER) deg = 46;
		if (e == Earth.RIME) deg = -38;
		if (w.getDimension().ultrawarm()) return 60;
		float high = (float) Math.max(0, p.y - Math.max(w.getSeaLevel(), 64));
		deg -= high * .125f;                                                                  // a Minecraft mountain is as cold as a real one ten times its size
		if (w.getDimension().hasSkyLight() && !w.getDimension().hasFixedTime()) deg -= 5 * (1 - MathHelper.clamp(MathHelper.cos(w.getSkyAngle(1) * MathHelper.TAU) + .6f, 0, 1));
		deg -= 5 * w.getRainGradient(1);
		if (w.getLightLevel(net.minecraft.world.LightType.BLOCK, at) > 11) deg += 18;
		return deg + 2 * Noise.at((float) p.x / 90, 3, (float) p.z / 90, 7);
	}

	private static Skies fromNbt(NbtCompound n, RegistryWrapper.WrapperLookup lookup) {
		Skies s = new Skies();
		s.cover = n.getFloat("cover");
		s.storm = n.getFloat("storm");
		s.rain = n.getFloat("rain");
		s.angle = n.getFloat("angle");
		s.wind = n.getFloat("wind");
		s.severity = n.getFloat("severity");
		s.left = n.getInt("left");
		s.grey = n.getInt("grey");
		s.untilGrey = n.getInt("until_grey");
		s.own = Kind.values()[MathHelper.clamp(n.getInt("own"), 0, 3)];
		for (NbtElement e : n.getList("tornadoes", NbtElement.COMPOUND_TYPE)) s.tornadoes.add(Tornado.read((NbtCompound) e));
		return s;
	}

	@Override
	public NbtCompound writeNbt(NbtCompound n, RegistryWrapper.WrapperLookup lookup) {
		n.putFloat("cover", cover);
		n.putFloat("storm", storm);
		n.putFloat("rain", rain);
		n.putFloat("angle", angle);
		n.putFloat("wind", wind);
		n.putFloat("severity", severity);
		n.putInt("left", left);
		n.putInt("grey", grey);
		n.putInt("until_grey", untilGrey);
		n.putInt("own", own.ordinal());
		NbtList l = new NbtList();
		for (Tornado t : tornadoes) l.add(t.write());
		n.put("tornadoes", l);
		return n;
	}
}
