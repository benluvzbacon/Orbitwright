package dev.orbitwright.client.weather;

import dev.orbitwright.client.space.SpaceView;
import dev.orbitwright.config.OwConfig;
import dev.orbitwright.multiverse.Earth;
import dev.orbitwright.net.SkyPayload;
import dev.orbitwright.registry.ModSounds;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.LightType;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The weather the server tells about, made smooth; its sounds, and what the wind carries past. */
public final class Weather {
	/** A tornado as it is seen here. */
	public static final class Seen {
		public final int id;
		public final long seed;
		private double x, y, z, px, py, pz, tx, ty, tz;
		private float down, pdown, tdown, strength, pstrength, tstrength, radius = 4, pradius = 4, tradius = 4;
		public int age;
		private int missing;
		@Nullable private Roar roar;

		Seen(SkyPayload.Funnel f) {
			id = f.id();
			seed = f.seed();
			aim(f);
			x = px = tx;
			y = py = ty;
			z = pz = tz;
			down = pdown = tdown;
			strength = pstrength = tstrength;
			radius = pradius = tradius;
		}

		private void aim(SkyPayload.Funnel f) {
			tx = f.x();
			ty = f.y();
			tz = f.z();
			tdown = f.down();
			tstrength = f.strength();
			tradius = f.radius();
			missing = 0;
		}

		private void tick() {
			age++;
			missing++;
			px = x;
			py = y;
			pz = z;
			pdown = down;
			pstrength = strength;
			pradius = radius;
			x += (tx - x) * .2;
			y += (ty - y) * .2;
			z += (tz - z) * .2;
			if (missing > 40) tdown = tstrength = 0;
			down += MathHelper.clamp(tdown - down, -.01f, .01f);
			strength += MathHelper.clamp(tstrength - strength, -.02f, .02f);
			radius += (tradius - radius) * .1f;
		}

		public Vec3d at(float d) {
			return new Vec3d(MathHelper.lerp(d, px, x), MathHelper.lerp(d, py, y), MathHelper.lerp(d, pz, z));
		}

		public float down(float d) {
			return MathHelper.lerp(d, pdown, down);
		}

		public float strength(float d) {
			return MathHelper.lerp(d, pstrength, strength);
		}

		public float radius(float d) {
			return MathHelper.lerp(d, pradius, radius);
		}

		public float phase() {
			return (seed & 1023) / 1023f * 6.28f;
		}
	}

	private static final Map<Integer, Seen> FUNNELS = new LinkedHashMap<>();
	private static boolean known;
	private static float cover = .3f, tcover = .3f, storm, pstorm, tstorm, angle, wind, twind;
	@Nullable private static Howl howl;

	public static void accept(SkyPayload p) {
		if (!known) {
			cover = p.cover();
			storm = pstorm = p.storm();
			wind = p.wind();
		}
		known = true;
		tcover = p.cover();
		tstorm = p.storm();
		angle = p.angle();
		twind = p.wind();
		for (SkyPayload.Funnel f : p.funnels()) {
			Seen s = FUNNELS.get(f.id());
			if (s == null) FUNNELS.put(f.id(), new Seen(f));
			else s.aim(f);
		}
	}

	public static void clear() {
		known = false;
		cover = tcover = .3f;
		storm = pstorm = tstorm = wind = twind = 0;
		FUNNELS.clear();
		howl = null;
		Bolts.clear();
	}

	/** Does the server say how the weather is? Without the mod on it, rain and thunder have to do. */
	public static boolean known() {
		return known;
	}

	public static float cover() {
		return cover;
	}

	public static float storm(float delta) {
		return MathHelper.lerp(delta, pstorm, storm);
	}

	public static float windAngle() {
		return angle;
	}

	/** 0 calm to 1 gale. */
	public static float wind() {
		return wind;
	}

	/** Thin clouds of ice high up: they come and go on their own, and go ahead of bad weather. */
	public static float high(long time) {
		return MathHelper.clamp(.34f + .34f * MathHelper.sin(time / 13100f) + .20f * MathHelper.sin(time / 5300f + 1) + .35f * Math.min(1, Math.max(0, tcover - cover) * 4), 0, 1);
	}

	public static Collection<Seen> funnels() {
		return FUNNELS.values();
	}

	/** The ones that matter most for the picture: the nearest first. */
	public static List<Seen> nearest(Vec3d cam, int most) {
		if (FUNNELS.isEmpty()) return List.of();
		List<Seen> l = new ArrayList<>(FUNNELS.values());
		l.removeIf(s -> s.down < .01f);
		l.sort(java.util.Comparator.comparingDouble(s -> s.at(1).squaredDistanceTo(cam)));
		return l.size() > most ? l.subList(0, most) : l;
	}

	public static void tick(ClientWorld w) {
		if (Earth.of(w.getRegistryKey()) == null) {
			if (known) clear();
			return;
		}
		pstorm = storm;
		cover += MathHelper.clamp(tcover - cover, -.004f, .004f);
		storm += MathHelper.clamp(tstorm - storm, -.005f, .005f);
		wind += MathHelper.clamp(twind - wind, -.01f, .01f);
		FUNNELS.values().forEach(Seen::tick);
		FUNNELS.values().removeIf(s -> s.missing > 60 && s.down <= 0);
		Bolts.tick(w);
		MinecraftClient mc = MinecraftClient.getInstance();
		PlayerEntity p = mc.player;
		if (p == null) return;
		if ((storm > .2f || !FUNNELS.isEmpty()) && (howl == null || howl.isDone())) mc.getSoundManager().play(howl = new Howl());
		for (Seen s : FUNNELS.values()) if (s.strength > .02f && (s.roar == null || s.roar.isDone()) && s.at(1).squaredDistanceTo(p.getPos()) < 300 * 300) mc.getSoundManager().play(s.roar = new Roar(s));
		particles(w, p, w.random);
	}

	/** How much of the open air somebody hears and feels. */
	static float outside(PlayerEntity p) {
		return p.getWorld().getLightLevel(LightType.SKY, BlockPos.ofFloored(p.getEyePos())) / 15f * (1 - SpaceView.dark());
	}

	private static void particles(ClientWorld w, PlayerEntity p, Random r) {
		double much = OwConfig.get().graphics.particles;
		if (much <= 0) return;
		float rain = w.getRainGradient(1), out = outside(p);
		if (rain > .4f && out > .2f && p.getY() < 260) {                       // spray where hard rain hits the ground
			int n = (int) (much * rain * (3 + 22 * storm));
			for (int i = 0; i < n; i++) {
				int x = p.getBlockX() + r.nextInt(25) - 12, z = p.getBlockZ() + r.nextInt(25) - 12, y = w.getTopY(Heightmap.Type.MOTION_BLOCKING, x, z);
				if (Math.abs(y - p.getY()) > 10 || w.getBiome(new BlockPos(x, y, z)).value().getPrecipitation(new BlockPos(x, y, z)) != net.minecraft.world.biome.Biome.Precipitation.RAIN) continue;
				w.addParticle(ParticleTypes.RAIN, x + r.nextDouble(), y + .05, z + r.nextDouble(), 0, 0, 0);
				if (storm > .35f && r.nextInt(7) == 0) w.addParticle(ParticleTypes.POOF, x + r.nextDouble(), y + .2, z + r.nextDouble(), Math.cos(angle) * .12 * wind, .01, Math.sin(angle) * .12 * wind);
			}
		}
		int quality = OwConfig.get().graphics.tornado;
		if (quality <= 0) return;
		for (Seen s : FUNNELS.values()) {
			if (s.strength < .05f) continue;
			Vec3d at = s.at(1);
			double d = at.distanceTo(new Vec3d(p.getX(), at.y, p.getZ()));
			if (d > 110) continue;
			int n = (int) (much * s.strength * (4 + 5 * quality) * (1 - d / 140));
			for (int i = 0; i < n; i++) {                                         // dirt that is torn off the ground
				double a = r.nextDouble() * Math.PI * 2, q = s.radius * (.5 + 2.2 * r.nextDouble()), x = at.x + Math.cos(a) * q, z = at.z + Math.sin(a) * q;
				int y = w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, MathHelper.floor(x), MathHelper.floor(z));
				if (Math.abs(y - at.y) > 14) continue;
				BlockState ground = w.getBlockState(new BlockPos(MathHelper.floor(x), y - 1, MathHelper.floor(z)));
				if (ground.isAir()) continue;
				double v = .5 + .5 * s.strength;
				if (r.nextInt(3) == 0) w.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, true, x, y + .3 + r.nextDouble() * 2, z, -Math.sin(a) * .22 * v, .05 + .06 * r.nextDouble(), Math.cos(a) * .22 * v);
				else w.addParticle(new BlockStateParticleEffect(ParticleTypes.BLOCK, ground), true, x, y + .2, z, -Math.sin(a) * 9 * v, 4 + 5 * r.nextDouble(), Math.cos(a) * 9 * v);
			}
			// the wind that runs towards it
			if (d < 60 && r.nextInt(2) == 0) {
				Vec3d to = at.subtract(p.getPos()).multiply(1, 0, 1).normalize();
				BlockState ground = w.getBlockState(BlockPos.ofFloored(p.getX(), p.getY() - .6, p.getZ()));
				if (!ground.isAir()) w.addParticle(new BlockStateParticleEffect(ParticleTypes.BLOCK, ground), p.getX() + r.nextGaussian() * 6, p.getY() + r.nextDouble() * .6, p.getZ() + r.nextGaussian() * 6, to.x * 14, 2.5, to.z * 14);
			}
		}
	}

	private static float volume() {
		return (float) MathHelper.clamp(OwConfig.get().hud.hum, 0, 1);
	}

	/** Wind in a storm, heard from everywhere at once. */
	private static final class Howl extends MovingSoundInstance {
		Howl() {
			super(ModSounds.STORM_WIND, SoundCategory.WEATHER, SoundInstance.createRandom());
			repeat = true;
			repeatDelay = 0;
			volume = .002f;
			relative = true;
			attenuationType = AttenuationType.NONE;
		}

		@Override
		public boolean shouldAlwaysPlay() {
			return true;
		}

		@Override
		public void tick() {
			PlayerEntity p = MinecraftClient.getInstance().player;
			if (p == null || howl != this) {
				setDone();
				return;
			}
			float near = 0;
			for (Seen s : FUNNELS.values()) near = Math.max(near, s.strength * (1 - (float) Math.min(1, s.at(1).distanceTo(p.getPos()) / 160)));
			float want = Math.max(MathHelper.clamp((storm - .15f) * 1.1f, 0, .85f), near) * (.18f + .82f * outside(p)) * volume();
			volume = MathHelper.clamp(volume + MathHelper.clamp(want - volume, -.01f, .01f), .002f, 1);
			pitch = .88f + .25f * Math.max(storm, near) + .05f * MathHelper.sin(p.age * .013f);
			if (want <= 0 && volume <= .003f) setDone();
		}
	}

	private static final class Roar extends MovingSoundInstance {
		private final Seen of;

		Roar(Seen of) {
			super(ModSounds.TORNADO_ROAR, SoundCategory.WEATHER, SoundInstance.createRandom());
			this.of = of;
			repeat = true;
			repeatDelay = 0;
			volume = .002f;
			attenuationType = AttenuationType.NONE;
			pitch = .92f + (of.seed & 15) / 100f;
		}

		@Override
		public boolean shouldAlwaysPlay() {
			return true;
		}

		@Override
		public void tick() {
			PlayerEntity p = MinecraftClient.getInstance().player;
			if (p == null || !FUNNELS.containsValue(of)) {
				setDone();
				return;
			}
			Vec3d at = of.at(1), eye = p.getEyePos(), to = at.add(0, 6, 0).subtract(eye);
			double d = to.length();
			// played close to the ear in the right direction: its own fading is not meant for something this loud
			Vec3d here = d > 8 ? eye.add(to.multiply(8 / d)) : at;
			x = here.x;
			y = here.y;
			z = here.z;
			float f = (float) MathHelper.clamp(1 - d / 280, 0, 1);
			volume = MathHelper.clamp(f * f * of.strength * 1.3f * (.35f + .65f * outside(p)) * volume(), .002f, 1);
			if (d > 320 || of.strength <= .01f && of.missing > 40) setDone();
		}
	}

	private Weather() {}
}
