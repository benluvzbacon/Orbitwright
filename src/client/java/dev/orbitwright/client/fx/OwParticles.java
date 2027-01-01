package dev.orbitwright.client.fx;

import dev.orbitwright.registry.ModParticles;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.minecraft.client.particle.*;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.SimpleParticleType;
import net.minecraft.util.math.MathHelper;
import org.joml.Quaternionf;

/** Particle looks; every kind has its own motion, size curve and colour curve. */
public final class OwParticles {
	private enum Kind { THRUSTER, PLASMA, SHOCKWAVE, SPARK, NANITE, ARC, DUST, STEAM, HAZE }

	public static void init() {
		register(ModParticles.THRUSTER, Kind.THRUSTER);
		register(ModParticles.PLASMA, Kind.PLASMA);
		register(ModParticles.SHOCKWAVE, Kind.SHOCKWAVE);
		register(ModParticles.SPARK, Kind.SPARK);
		register(ModParticles.NANITE, Kind.NANITE);
		register(ModParticles.ARC, Kind.ARC);
		register(ModParticles.MOON_DUST, Kind.DUST);
		register(ModParticles.STEAM, Kind.STEAM);
		register(ModParticles.HAZE, Kind.HAZE);
		Flake.init();
	}

	private static void register(SimpleParticleType type, Kind kind) {
		ParticleFactoryRegistry.getInstance().register(type, sprites -> (effect, world, x, y, z, vx, vy, vz) -> new Mote(world, x, y, z, vx, vy, vz, sprites, kind));
	}

	private static final class Mote extends SpriteBillboardParticle {
		private final SpriteProvider sprites;
		private final Kind kind;
		private final float size;
		private final Quaternionf facing;

		Mote(ClientWorld world, double x, double y, double z, double vx, double vy, double vz, SpriteProvider sprites, Kind kind) {
			super(world, x, y, z);
			this.sprites = sprites;
			this.kind = kind;
			velocityX = vx;
			velocityY = vy;
			velocityZ = vz;
			collidesWithWorld = kind == Kind.SPARK || kind == Kind.THRUSTER || kind == Kind.DUST;
			Quaternionf face = null;
			switch (kind) {
				case THRUSTER -> set(9 + random.nextInt(8), .13f, .90f, 0);
				case PLASMA -> set(7 + random.nextInt(7), .11f, .86f, 0);
				case SHOCKWAVE -> {
					set(10, 1.1f, 1, 0);
					double l = Math.sqrt(vx * vx + vy * vy + vz * vz);
					face = l < 1e-6 ? new Quaternionf().rotateX(MathHelper.HALF_PI) : new Quaternionf().rotateTo(0, 0, 1, (float) (vx / l), (float) (vy / l), (float) (vz / l));
					velocityX = velocityY = velocityZ = 0;
				}
				case SPARK -> set(9 + random.nextInt(14), .045f, .97f, .9f);
				case DUST -> {
					set(26 + random.nextInt(26), .085f, 1, .165f);
					float grey = .55f + random.nextFloat() * .22f;
					setColor(grey, grey * .985f, grey * .955f);
				}
				case STEAM -> {
					set(14 + random.nextInt(14), .17f, .87f, -.012f);
					float grey = .86f + random.nextFloat() * .14f;
					setColor(grey, grey, grey);
					angle = prevAngle = random.nextFloat() * MathHelper.TAU;
					alpha = 0;
				}
				case HAZE -> {
					set(22 + random.nextInt(26), .34f, .88f, -.004f);
					float grey = .58f + random.nextFloat() * .18f;
					setColor(grey, grey * .95f, grey * .86f);
					angle = prevAngle = random.nextFloat() * MathHelper.TAU;
					alpha = 0;
				}
				case NANITE -> set(12 + random.nextInt(14), .035f, .9f, -.02f);
				case ARC -> {
					set(4 + random.nextInt(4), .22f, .8f, 0);
					angle = prevAngle = random.nextFloat() * MathHelper.TAU;
				}
			}
			facing = face;
			size = scale;
			if (still()) setSprite(sprites.getSprite(random)); else setSpriteForAge(sprites);
		}

		/** one picture for the whole life instead of a sequence */
		private boolean still() {
			return kind == Kind.ARC || kind == Kind.DUST || vapour();
		}

		private boolean vapour() {
			return kind == Kind.STEAM || kind == Kind.HAZE;
		}

		private void set(int life, float size, float drag, float gravity) {
			maxAge = life;
			scale = size * (kind == Kind.SHOCKWAVE ? 1 : .75f + random.nextFloat() * .5f);
			velocityMultiplier = drag;
			gravityStrength = gravity;
		}

		@Override
		public void tick() {
			super.tick();
			if (dead) return;
			if (!still()) setSpriteForAge(sprites);
			float t = age / (float) maxAge;
			switch (kind) {
				case THRUSTER -> alpha = (1 - t) * .85f;
				case SHOCKWAVE -> alpha = 1 - t * t;
				case NANITE -> alpha = 1 - t;
				case STEAM, HAZE -> {
					alpha = (kind == Kind.STEAM ? .55f : .42f) * Math.min(1, age / 2.5f) * (1 - t) * (1.2f - t * .4f);
					prevAngle = angle;
					angle += (hashCode() & 1) == 0 ? .012f : -.012f;
				}
				case DUST -> {
					alpha = .62f * (1 - t * t);
					if (onGround) maxAge = Math.min(maxAge, age + 6);
				}
				case SPARK -> {
					green = 1 - t * .5f;
					blue = 1 - t * .8f;
				}
				default -> alpha = 1 - t * t;
			}
			if (kind == Kind.SPARK && onGround) velocityY = .12 * random.nextFloat();
		}

		@Override
		public float getSize(float delta) {
			float t = (age + delta) / maxAge;
			return switch (kind) {
				case THRUSTER -> size * (.7f + t * 2.6f);
				case SHOCKWAVE -> size * (.12f + 1.1f * MathHelper.sqrt(t));
				case ARC -> size;
				case STEAM -> size * (.6f + 2.6f * MathHelper.sqrt(t));
				case HAZE -> size * (.6f + 2.9f * MathHelper.sqrt(t));
				case DUST -> size * (.7f + 1.3f * t);
				default -> size * (1 - t * .7f);
			};
		}

		@Override
		public void buildGeometry(VertexConsumer out, Camera camera, float delta) {
			if (facing == null) {
				super.buildGeometry(out, camera, delta);
				return;
			}
			method_60373(out, camera, facing, delta);
			method_60373(out, camera, new Quaternionf(facing).rotateY(MathHelper.PI), delta);
		}

		@Override
		protected int getBrightness(float tint) {
			return kind == Kind.DUST || vapour() ? super.getBrightness(tint) : 0xF000F0;
		}

		@Override
		public ParticleTextureSheet getType() {
			return ParticleTextureSheet.PARTICLE_SHEET_TRANSLUCENT;
		}
	}
}
