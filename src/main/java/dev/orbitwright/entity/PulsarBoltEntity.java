package dev.orbitwright.entity;

import dev.orbitwright.registry.ModEntities;
import dev.orbitwright.registry.ModParticles;
import dev.orbitwright.registry.ModSounds;
import dev.orbitwright.suit.SuitAbilities;
import net.minecraft.block.*;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/** A pulsar blast. Straight and fast, bends slightly towards a locked target. */
public class PulsarBoltEntity extends ProjectileEntity {
	private static final TrackedData<Float> SIZE = DataTracker.registerData(PulsarBoltEntity.class, TrackedDataHandlerRegistry.FLOAT);
	private static final TrackedData<Integer> COLOR = DataTracker.registerData(PulsarBoltEntity.class, TrackedDataHandlerRegistry.INTEGER);
	/** The game cannot tell anybody of more than 3.9 blocks a tick, so what is faster than that is said here: times the velocity. */
	private static final TrackedData<Float> HASTE = DataTracker.registerData(PulsarBoltEntity.class, TrackedDataHandlerRegistry.FLOAT);
	private float damage = 6, charge;
	private int life = 50;
	@Nullable private LivingEntity target;

	public PulsarBoltEntity(EntityType<? extends PulsarBoltEntity> type, World world) {
		super(type, world);
		noClip = true;
	}

	public PulsarBoltEntity(World world, LivingEntity owner, Vec3d pos, Vec3d velocity, float damage, float size, float charge, int color) {
		this(ModEntities.PULSAR_BOLT, world);
		setOwner(owner);
		setPosition(pos.x, pos.y - getHeight() / 2, pos.z);
		setVelocity(velocity);
		this.damage = damage;
		this.charge = charge;
		dataTracker.set(SIZE, size);
		dataTracker.set(COLOR, color);
		ProjectileUtil.setRotationFromVelocity(this, 1);
	}

	/** A shot of the starfighter, as fast as it has to be to get away from one. */
	public static PulsarBoltEntity cannon(World world, LivingEntity owner, Vec3d pos, Vec3d velocity, float damage) {
		double haste = Math.max(1, velocity.length() / 3);
		PulsarBoltEntity b = new PulsarBoltEntity(world, owner, pos, velocity.multiply(1 / haste), damage, 1.6f, 0, 0xFF7E2E);
		b.dataTracker.set(HASTE, (float) haste);
		b.life = 30;
		return b;
	}

	/** Real movement in a tick. */
	public Vec3d way() {
		return getVelocity().multiply(dataTracker.get(HASTE));
	}

	public void setTarget(@Nullable LivingEntity target) {
		this.target = target;
	}

	public float size() {
		return dataTracker.get(SIZE);
	}

	public int color() {
		return dataTracker.get(COLOR);
	}

	@Override
	protected void initDataTracker(DataTracker.Builder builder) {
		builder.add(SIZE, 1f);
		builder.add(COLOR, 0x9FE8FF);
		builder.add(HASTE, 1f);
	}

	@Override
	public void tick() {
		super.tick();
		World w = getWorld();
		if (w.isClient) {
			Vec3d p = getPos();
			setPosition(p.add(way()));
			if (random.nextInt(2) == 0) w.addParticle(ModParticles.PLASMA, p.x, p.y + getHeight() / 2, p.z, random.nextGaussian() * .02, random.nextGaussian() * .02, random.nextGaussian() * .02);
			return;
		}
		if (--life <= 0) {
			discard();
			return;
		}
		if (target != null && target.isAlive()) {
			double speed = getVelocity().length();
			Vec3d want = target.getBoundingBox().getCenter().subtract(getPos()).normalize();
			if (want.dotProduct(getVelocity().normalize()) > .8) {
				setVelocity(getVelocity().normalize().lerp(want, .25).normalize().multiply(speed));
				velocityDirty = true;
			}
		}
		Vec3d told = getVelocity(), way = way();
		setVelocity(way);
		HitResult hit = ProjectileUtil.getCollision(this, this::canHit);
		setVelocity(told);
		if (hit.getType() != HitResult.Type.MISS) {
			setPosition(hit.getPos());
			onCollision(hit);
			burst(hit.getPos());
			discard();
			return;
		}
		setPosition(getPos().add(way));
	}

	@Override
	protected void onEntityHit(EntityHitResult hit) {
		Entity e = hit.getEntity();
		DamageSource src = new DamageSource(getWorld().getRegistryManager().get(RegistryKeys.DAMAGE_TYPE).entryOf(SuitAbilities.PULSAR), this, getOwner());
		e.timeUntilRegen = 0;
		if (e.damage(src, damage)) {
			Vec3d push = getVelocity().normalize().multiply(.45 + charge * 1.1);
			e.addVelocity(push.x, .12 + charge * .25, push.z);
			e.velocityModified = true;
		}
	}

	@Override
	protected void onBlockHit(BlockHitResult hit) {
		super.onBlockHit(hit);                    // rings bells, presses target blocks ...
		if (!(getWorld() instanceof ServerWorld w) || !(getOwner() instanceof ServerPlayerEntity p)) return;
		BlockPos pos = hit.getBlockPos();
		BlockState s = w.getBlockState(pos);
		if (!p.canModifyAt(w, pos)) return;
		if (s.getBlock() instanceof ButtonBlock || s.getBlock() instanceof LeverBlock) {
			s.onUse(w, p, hit);
			return;
		}
		if (!SuitAbilities.canGrief(w)) return;
		if (s.isOf(Blocks.TNT)) {
			TntBlock.primeTnt(w, pos);
			w.removeBlock(pos, false);
			return;
		}
		int r = charge > .95f ? 1 : 0;
		float max = .35f + charge * 1.8f;            // glass and leaves always, stone when charged
		for (BlockPos b : BlockPos.iterate(pos.add(-r, -r, -r), pos.add(r, r, r))) {
			BlockState t = w.getBlockState(b);
			float h = t.getHardness(w, b);
			boolean fragile = t.isIn(BlockTags.LEAVES) || t.getBlock() instanceof TransparentBlock || t.getBlock() instanceof PaneBlock;
			if (t.isAir() || h < 0 || !fragile && (h > max || charge < .5f) || w.getBlockEntity(b) != null || !p.canModifyAt(w, b)) continue;
			w.breakBlock(b.toImmutable(), true, p);
		}
	}

	private void burst(Vec3d at) {
		if (!(getWorld() instanceof ServerWorld w)) return;
		Vec3d back = getVelocity().normalize().multiply(-1);
		w.spawnParticles(ModParticles.PLASMA, at.x + back.x * .2, at.y + back.y * .2, at.z + back.z * .2, (int) (10 + 18 * size()), .12 * size(), .12 * size(), .12 * size(), .16);
		w.spawnParticles(ModParticles.SPARK, at.x + back.x * .2, at.y + back.y * .2, at.z + back.z * .2, (int) (6 + 8 * size()), .05, .05, .05, .22);
		w.spawnParticles(ModParticles.SHOCKWAVE, at.x + back.x * .15, at.y + back.y * .15, at.z + back.z * .15, 0, back.x, back.y, back.z, .35 + size() * .35);
		w.playSound(null, at.x, at.y, at.z, ModSounds.PULSAR_IMPACT, SoundCategory.PLAYERS, .5f + size() * .35f, 1.15f - charge * .25f);
	}

	@Override
	protected boolean canHit(Entity entity) {
		return super.canHit(entity) && entity != getOwner() && !(entity instanceof PulsarBoltEntity) && (getOwner() == null || !getOwner().isConnectedThroughVehicle(entity));
	}

	@Override
	public boolean shouldSave() {
		return false;                             // lives two seconds, nothing worth saving
	}

	@Override
	protected void writeCustomDataToNbt(NbtCompound nbt) { }

	@Override
	protected void readCustomDataFromNbt(NbtCompound nbt) { }

	@Override
	public boolean shouldRender(double distance) {
		return distance < 260 * 260;
	}
}
