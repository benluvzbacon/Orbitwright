package dev.orbitwright.weather;

import dev.orbitwright.config.OwConfig;
import dev.orbitwright.net.SkyPayload;
import dev.orbitwright.suit.SuitFlag;
import dev.orbitwright.suit.SuitLoadout;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.LeavesBlock;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.AbstractDecorationEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;

/** A tornado: grows out of a storm, wanders with the wind and dies down again. It lives in the sky of its world, not in a chunk. */
public final class Tornado {
	/** What the wind may take along: always the first, the second only when the server allows real damage. */
	public static final TagKey<Block> LOOSE = TagKey.of(RegistryKeys.BLOCK, dev.orbitwright.Orbitwright.id("tornado_loose")), FRAGILE = TagKey.of(RegistryKeys.BLOCK, dev.orbitwright.Orbitwright.id("tornado_fragile"));
	private static final int GROW = 900, FADE = 700;
	private static int next = 1;

	public final int id;
	public final long seed;
	public double x, y, z;
	public int age;
	public final int life;
	/** Highest strength it reaches, 0.3..1.3; also how wide it gets. */
	public final float peak;
	private float heading;

	public Tornado(double x, double y, double z, float heading, float peak, int life, long seed) {
		this(next++, x, y, z, heading, peak, life, seed);
	}

	private Tornado(int id, double x, double y, double z, float heading, float peak, int life, long seed) {
		this.id = id;
		this.x = x;
		this.y = y;
		this.z = z;
		this.heading = heading;
		this.peak = peak;
		this.life = life;
		this.seed = seed;
	}

	/** 0..1: how far the funnel has come down from the cloud. */
	public float funnel() {
		return MathHelper.clamp(age / (float) GROW, 0, 1) * MathHelper.clamp((life - age) / (float) FADE, 0, 1);
	}

	/** Its strength now: comes up slowly, breathes, dies down. */
	public float strength() {
		float f = MathHelper.clamp((funnel() - .55f) / .45f, 0, 1);
		return peak * f * (.85f + .15f * MathHelper.sin(age * .013f + (seed & 63)));
	}

	/** Blocks from the middle to the strongest wind. */
	public float radius() {
		return 3.5f + 7.5f * strength();
	}

	void tick(ServerWorld w, Skies sky) {
		age++;
		OwConfig.Weather c = OwConfig.get().weather;
		// turns with the wind, but has a will of its own
		float want = sky.windAngle() + 1.1f * MathHelper.sin(age * .0031f + (seed >> 6 & 255)) + .5f * MathHelper.sin(age * .011f + (seed >> 14 & 255));
		heading += MathHelper.clamp(MathHelper.wrapDegrees((want - heading) * MathHelper.DEGREES_PER_RADIAN) * MathHelper.RADIANS_PER_DEGREE, -.02f, .02f);
		double speed = .10 + .16 * strength();
		x += Math.cos(heading) * speed;
		z += Math.sin(heading) * speed;
		BlockPos at = BlockPos.ofFloored(x, 0, z);
		if (!w.isChunkLoaded(at.getX() >> 4, at.getZ() >> 4)) return;
		int ground = w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ());
		y += MathHelper.clamp(ground - y, -.35, .35);
		float s = strength() * (float) c.tornadoStrength;
		if (s < .05f) return;
		if (c.tornadoEntities) pull(w, s);
		if (c.tornadoDamage > 0) tear(w, s, c.tornadoDamage);
	}

	/** Wind at a place: around the middle, inwards near the ground, up in the middle. */
	public Vec3d wind(Vec3d p, float s) {
		double dx = p.x - x, dz = p.z - z, d = Math.sqrt(dx * dx + dz * dz), up = p.y - y, r = radius() * (1 + Math.max(0, up) * .012);
		if (d < .01 || d > r * 5 || up < -12 || up > 90) return Vec3d.ZERO;
		double f = d < r ? d / r : Math.pow(r / d, 1.25), height = MathHelper.clamp(1 - (up - 50) / 40, 0, 1);
		double around = .17 * f, in = (d > r * .6 ? .060 : -.02) * f, lift = .135 * Math.max(0, 1 - d / (r * 1.9));
		dx /= d;
		dz /= d;
		return new Vec3d((-dz * around - dx * in) * s * height, lift * s * height, (dx * around - dz * in) * s * height);
	}

	private void pull(ServerWorld w, float s) {
		double reach = radius() * 5;
		for (Entity e : w.getOtherEntities(null, new Box(x - reach, y - 10, z - reach, x + reach, y + 80, z + reach))) {
			if (e.isSpectator() || e.noClip || e.hasVehicle() || e instanceof AbstractDecorationEntity || e instanceof ArmorStandEntity || e instanceof dev.orbitwright.entity.RiftEntity) continue;
			if (e instanceof ServerPlayerEntity p && (p.isCreative() && p.getAbilities().flying)) continue;
			Vec3d f = wind(e.getPos(), s);
			if (f == Vec3d.ZERO) continue;
			// heavy things, sneaking people with both feet on the ground and armor hold on better
			double hold = e.getWidth() * e.getHeight() > 6 ? .25 : 1;
			if (e instanceof LivingEntity l && l.isSneaking() && l.isOnGround()) hold *= .35;
			if (e instanceof ServerPlayerEntity p) hold *= SuitFlag.FLYING.on(p) ? .55 : SuitLoadout.of(p).suit() != null ? .6 : 1;
			if (e instanceof dev.orbitwright.entity.StarshipEntity || e instanceof dev.orbitwright.entity.StandingSuitEntity) hold *= .12;
			f = f.multiply(hold);
			if (f.lengthSquared() < 1e-5) continue;
			Vec3d v = e.getVelocity().add(f);
			double most = e instanceof ItemEntity ? 1.1 : 1.35;
			e.setVelocity(v.length() > most ? v.normalize().multiply(most) : v);
			if (f.y > .03) e.fallDistance = Math.min(e.fallDistance, 6);
			if (e instanceof ServerPlayerEntity) {
				if (age % 2 == 0) e.velocityModified = true;
			} else e.velocityDirty = true;
			if (age % 20 == 0 && e instanceof LivingEntity l && f.horizontalLength() > .07) l.damage(w.getDamageSources().create(Skies.DEBRIS), (float) (OwConfig.get().weather.tornadoDamage * (1 + 2 * s)));
		}
	}

	/** Takes loose things off the ground: leaves, grass, flowers, snow. With a damage of more than 1 also what people build of glass, wood and cloth. */
	private void tear(ServerWorld w, float s, double damage) {
		Random r = w.random;
		int tries = (int) (26 * s * Math.min(2, damage));
		for (int i = 0; i < tries; i++) {
			double a = r.nextDouble() * Math.PI * 2, d = radius() * 1.5 * Math.sqrt(r.nextDouble());
			int bx = MathHelper.floor(x + Math.cos(a) * d), bz = MathHelper.floor(z + Math.sin(a) * d);
			if (!w.isChunkLoaded(bx >> 4, bz >> 4)) continue;
			int top = w.getTopY(Heightmap.Type.MOTION_BLOCKING, bx, bz);
			BlockPos p = new BlockPos(bx, top - r.nextInt(5) + 1, bz);
			BlockState b = w.getBlockState(p);
			if (b.isAir() || b.hasBlockEntity()) continue;
			boolean loose = b.isIn(LOOSE) && !(b.contains(LeavesBlock.PERSISTENT) && b.get(LeavesBlock.PERSISTENT));
			if (!loose && !(damage > 1 && b.isIn(FRAGILE) && r.nextInt(6) == 0)) continue;
			w.breakBlock(p, r.nextInt(4) == 0);
		}
	}

	SkyPayload.Funnel funnelPacket() {
		return new SkyPayload.Funnel(id, x, y, z, funnel(), strength(), radius(), seed);
	}

	NbtCompound write() {
		NbtCompound n = new NbtCompound();
		n.putDouble("x", x);
		n.putDouble("y", y);
		n.putDouble("z", z);
		n.putFloat("heading", heading);
		n.putFloat("peak", peak);
		n.putInt("life", life);
		n.putInt("age", age);
		n.putLong("seed", seed);
		return n;
	}

	static Tornado read(NbtCompound n) {
		Tornado t = new Tornado(n.getDouble("x"), n.getDouble("y"), n.getDouble("z"), n.getFloat("heading"), n.getFloat("peak"), Math.max(1, n.getInt("life")), n.getLong("seed"));
		t.age = n.getInt("age");
		return t;
	}

	/** A tornado that is in full strength at once, for the command. */
	public Tornado grown() {
		age = Math.max(age, GROW);
		return this;
	}

	public void dissolve() {
		if (life - age > FADE) age = life - FADE;
	}

	public boolean over() {
		return age >= life;
	}
}
