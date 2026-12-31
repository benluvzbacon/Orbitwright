package dev.orbitwright.client.fx;

import dev.orbitwright.registry.ModBlocks;
import dev.orbitwright.registry.ModParticles;
import dev.orbitwright.registry.ModSounds;
import dev.orbitwright.space.Space;
import dev.orbitwright.space.Voyage;
import dev.orbitwright.suit.SuitFlag;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

import java.util.Map;
import java.util.WeakHashMap;

/** Dust that flies in perfect arcs, because no air holds it back, and the silence out there. */
public final class MoonFx {
	/** Fastest fall and distance walked since the last puff. */
	private static final Map<PlayerEntity, float[]> STATE = new WeakHashMap<>();
	private static Silence silence;

	public static void tick(World world) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.player != null && Space.airless(mc.player) && (silence == null || silence.isDone() || mc.player.age % 60 == 0 && !mc.getSoundManager().isPlaying(silence))) mc.getSoundManager().play(silence = new Silence());
		if (world.getRegistryKey() != Voyage.MOON) return;
		for (PlayerEntity p : world.getPlayers()) {
			if (p.isSpectator()) continue;
			float[] s = STATE.computeIfAbsent(p, k -> new float[3]);
			double dx = p.getX() - p.prevX, dy = p.getY() - p.prevY, dz = p.getZ() - p.prevZ;
			boolean ground = p.isOnGround();
			if (ground && dusty(world, p.getBlockPos().down())) {
				if (s[2] == 0 && s[0] > .22f) burst(world, p.getPos(), Math.min(1, s[0] * 1.3f) * p.getScale());
				s[1] += (float) Math.sqrt(dx * dx + dz * dz);
				if (s[1] > 1.5f) {
					s[1] = 0;
					for (int i = 0; i < 5; i++) mote(world, p.getX(), p.getY() + .06, p.getZ(), dx * .7 + world.random.nextGaussian() * .035, .05 + world.random.nextFloat() * .06, dz * .7 + world.random.nextGaussian() * .035);
				}
			}
			s[0] = ground ? 0 : Math.max((float) -dy, s[0] * .96f);
			s[2] = ground ? 1 : 0;
			if (SuitFlag.FLYING.on(p)) wash(world, p);
		}
	}

	private static boolean dusty(World world, BlockPos pos) {
		return world.getBlockState(pos).isOf(ModBlocks.MOON_DUST);
	}

	private static void mote(World world, double x, double y, double z, double vx, double vy, double vz) {
		world.addParticle(ModParticles.MOON_DUST, x, y, z, vx, vy, vz);
	}

	private static void burst(World world, Vec3d at, float force) {
		int n = (int) (26 + 60 * force);
		for (int i = 0; i < n; i++) {
			double a = i * MathHelper.TAU / n + world.random.nextFloat() * .3, v = (.06 + .13 * world.random.nextFloat()) * (.5 + force);
			mote(world, at.x + Math.cos(a) * .4, at.y + .08, at.z + Math.sin(a) * .4, Math.cos(a) * v, (.05 + .11 * world.random.nextFloat()) * (.4 + force), Math.sin(a) * v);
		}
	}

	/** Thrusters sweep the ground bare. */
	private static void wash(World world, PlayerEntity p) {
		BlockHitResult hit = world.raycast(new RaycastContext(p.getPos(), p.getPos().add(0, -7, 0), RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, p));
		if (hit.getType() == HitResult.Type.MISS || !dusty(world, hit.getBlockPos())) return;
		double k = 1 - (p.getY() - hit.getPos().y) / 7;
		for (int i = 0; i < 2 + 7 * k; i++) {
			double a = world.random.nextFloat() * MathHelper.TAU, v = .14 + .22 * k * world.random.nextFloat();
			mote(world, hit.getPos().x + Math.cos(a) * .5, hit.getPos().y + .08, hit.getPos().z + Math.sin(a) * .5, Math.cos(a) * v, .02 + .05 * world.random.nextFloat(), Math.sin(a) * v);
		}
	}

	/** A low tone instead of wind. */
	private static final class Silence extends MovingSoundInstance {
		private int age;

		Silence() {
			super(ModSounds.COSMOS_DRONE, SoundCategory.AMBIENT, SoundInstance.createRandom());
			repeat = true;
			repeatDelay = 0;
			relative = true;
			attenuationType = AttenuationType.NONE;
			volume = .01f;
		}

		@Override
		public void tick() {
			PlayerEntity p = MinecraftClient.getInstance().player;
			boolean on = p != null && Space.airless(p);
			// strong at first, then only now and then: most of the time space is silent
			age++;
			float tide = age < 500 ? 1 : .22f + .55f * (float) Math.pow(MathHelper.sin(age * .0021f) * .5 + .5, 2);
			float goal = on ? (Space.zone(p) == Space.Zone.MOON ? .28f : .40f) * tide * (float) dev.orbitwright.config.OwConfig.get().hud.hum : 0;
			volume += (goal - volume) * .015f;
			if (!on && volume < .012f) setDone();
		}

		@Override
		public boolean shouldAlwaysPlay() {
			return true;
		}
	}

	private MoonFx() {}
}
