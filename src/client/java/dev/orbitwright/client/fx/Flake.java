package dev.orbitwright.client.fx;

import dev.orbitwright.Orbitwright;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.particle.ParticleTextureSheet;
import net.minecraft.client.particle.SpriteBillboardParticle;
import net.minecraft.client.particle.SpriteProvider;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** A little block of armour that has come off: tumbles, bounces, and if it was a nanite it fades into nothing with a last glow. */
public final class Flake extends SpriteBillboardParticle {
	static SpriteProvider sprites;
	public static final int CHIP = 0, NANITE = 1, DROP = 2;
	private final boolean nano, drop;
	private final Quaternionf turn = new Quaternionf();
	private final Vector3f axis = new Vector3f();
	private final float speed, size;
	private float spin, lastSpin;

	private Flake(ClientWorld w, double x, double y, double z, double vx, double vy, double vz, int rgb, int kind) {
		super(w, x, y, z);
		nano = kind == NANITE;
		drop = kind == DROP;
		velocityX = vx;
		velocityY = vy;
		velocityZ = vz;
		float k = .8f + random.nextFloat() * .35f;
		setColor(Math.min(1, (rgb >> 16 & 255) / 255f * k), Math.min(1, (rgb >> 8 & 255) / 255f * k), Math.min(1, (rgb & 255) / 255f * k));
		setSprite(sprites.getSprite(random));
		maxAge = nano ? 22 + random.nextInt(22) : drop ? 26 + random.nextInt(16) : 40 + random.nextInt(50);
		size = (nano ? .012f : drop ? .0095f : .016f) * (.7f + random.nextFloat() * .9f);
		gravityStrength = nano ? .55f : .9f;
		velocityMultiplier = .97f;
		axis.set(random.nextFloat() - .5f, random.nextFloat() - .5f, random.nextFloat() - .5f);
		if (axis.lengthSquared() < .001f) axis.set(1, 0, 0);
		axis.normalize();
		spin = lastSpin = random.nextFloat() * 6.28f;
		speed = .2f + random.nextFloat() * .5f;
	}

	public static void add(World w, double x, double y, double z, double vx, double vy, double vz, int rgb, int kind) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (sprites == null || !(w instanceof ClientWorld c) || mc.gameRenderer.getCamera().getPos().squaredDistanceTo(x, y, z) > 40 * 40) return;
		if (mc.options.getParticles().getValue() == net.minecraft.client.option.ParticlesMode.MINIMAL && mc.world.random.nextInt(4) != 0) return;
		mc.particleManager.addParticle(new Flake(c, x, y, z, vx, vy, vz, rgb, kind));
	}

	@Override
	public void tick() {
		super.tick();
		lastSpin = spin;
		if (!onGround) spin += speed;
		else {
			velocityX *= drop ? .2 : .6;
			velocityZ *= drop ? .2 : .6;
			if (drop) age += 3;                                               // spreads and is gone
		}
	}

	@Override
	public void buildGeometry(VertexConsumer out, Camera camera, float delta) {
		Vec3d cam = camera.getPos();
		float x = (float) (MathHelper.lerp(delta, prevPosX, this.x) - cam.x), y = (float) (MathHelper.lerp(delta, prevPosY, this.y) - cam.y), z = (float) (MathHelper.lerp(delta, prevPosZ, this.z) - cam.z);
		float t = (age + delta) / maxAge, s = size * (t > .7f ? (1 - t) / .3f : 1);
		if (s <= 0 || x * x + y * y + z * z < .5f) return;
		float wide = 1, tall = 1;
		if (drop) {                                                          // long while it falls, a flat bead when it has landed
			float v = (float) Math.sqrt(velocityX * velocityX + velocityY * velocityY + velocityZ * velocityZ);
			if (onGround || v < .01f) {
				turn.identity();
				wide = onGround ? 1.5f : 1;
				tall = onGround ? .4f : 1;
			} else {
				turn.rotationTo(0, 1, 0, (float) velocityX, (float) velocityY, (float) velocityZ);
				tall = 1 + Math.min(2.2f, v * 9);
				wide = 1 / MathHelper.sqrt(tall);
			}
		} else turn.identity().rotateAxis(MathHelper.lerp(delta, lastSpin, spin), axis);
		// a nanite that dies lights up once more
		float heat = nano ? MathHelper.clamp((t - .55f) / .3f, 0, 1) : 0;
		int light = heat > .3f ? 0xF000F0 : getBrightness(delta);
		Vector3f p = new Vector3f();
		for (int f = 0; f < 6; f++) {
			int a = f >> 1, side = (f & 1) * 2 - 1;
			float shade = a == 1 ? side > 0 ? drop ? 1.25f : 1 : drop ? .38f : .55f : a == 0 ? drop ? .95f : .8f : .68f;
			float r = Math.min(1, MathHelper.lerp(heat, red * shade, .56f)), g = Math.min(1, MathHelper.lerp(heat, green * shade, .88f)), b = Math.min(1, MathHelper.lerp(heat, blue * shade, 1));
			for (int v = 0; v < 4; v++) {
				float i = (v == 0 || v == 3 ? -1 : 1) * side, j = v < 2 ? -1 : 1;
				p.set(a == 0 ? side : a == 1 ? j : i, a == 1 ? side : a == 2 ? j : i, a == 2 ? side : a == 0 ? j : i);
				p.mul(wide, tall, wide);
				turn.transform(p).mul(s);
				out.vertex(x + p.x, y + p.y, z + p.z).texture(i < 0 ? getMinU() : getMaxU(), j < 0 ? getMinV() : getMaxV()).color(r, g, b, 1).light(light);
			}
		}
	}

	@Override
	public ParticleTextureSheet getType() {
		return ParticleTextureSheet.PARTICLE_SHEET_OPAQUE;
	}

	/** The atlas only loads pictures that belong to a registered kind of particle. */
	static void init() {
		net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry.getInstance().register(dev.orbitwright.registry.ModParticles.FLAKE, s -> {
			sprites = s;
			return (effect, world, x, y, z, vx, vy, vz) -> new Flake(world, x, y, z, vx, vy, vz, 0xB8BEC6, CHIP);
		});
	}
}
