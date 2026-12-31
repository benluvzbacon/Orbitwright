package dev.orbitwright.entity;

import dev.orbitwright.registry.ModEntities;
import dev.orbitwright.registry.ModParticles;
import dev.orbitwright.suit.SuitAbilities;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/** Shoulder missile: pops out, then homes in on its target. */
public class MicroMissileEntity extends ProjectileEntity {
	private float damage = 9;
	private int life = 90;
	@Nullable private LivingEntity target;

	public MicroMissileEntity(EntityType<? extends MicroMissileEntity> type, World world) {
		super(type, world);
	}

	public MicroMissileEntity(World world, LivingEntity owner, Vec3d pos, Vec3d velocity, float damage) {
		this(ModEntities.MICRO_MISSILE, world);
		setOwner(owner);
		setPosition(pos);
		setVelocity(velocity);
		this.damage = damage;
		ProjectileUtil.setRotationFromVelocity(this, 1);
	}

	public void setTarget(@Nullable LivingEntity target) {
		this.target = target;
	}

	@Override
	protected void initDataTracker(DataTracker.Builder builder) { }

	@Override
	public void tick() {
		super.tick();
		World w = getWorld();
		if (w.isClient) {
			setPosition(getPos().add(getVelocity()));
			ProjectileUtil.setRotationFromVelocity(this, .5f);
			w.addParticle(ParticleTypes.SMOKE, getX(), getY() + .1, getZ(), 0, 0, 0);
			w.addParticle(ModParticles.THRUSTER, getX(), getY() + .1, getZ(), -getVelocity().x * .2, -getVelocity().y * .2, -getVelocity().z * .2);
			return;
		}
		if (--life <= 0) {
			explode();
			return;
		}
		int flown = 90 - life;
		Vec3d v = getVelocity();
		if (flown > 6) {
			double speed = Math.min(1.9, v.length() + .14);
			Vec3d dir = v.normalize();
			if (target != null && target.isAlive()) dir = dir.lerp(target.getBoundingBox().getCenter().subtract(getPos()).normalize(), Math.min(.6, .16 + flown * .012)).normalize();
			setVelocity(dir.multiply(speed));
			velocityDirty = true;
		}
		HitResult hit = ProjectileUtil.getCollision(this, this::canHit);
		if (hit.getType() != HitResult.Type.MISS) {
			setPosition(hit.getPos());
			explode();
			return;
		}
		setPosition(getPos().add(getVelocity()));
		ProjectileUtil.setRotationFromVelocity(this, 1);
	}

	private void explode() {
		if (!(getWorld() instanceof ServerWorld w)) return;
		DamageSource src = new DamageSource(w.getRegistryManager().get(RegistryKeys.DAMAGE_TYPE).entryOf(SuitAbilities.IMPACT), this, getOwner());
		for (Entity e : w.getOtherEntities(this, new Box(getPos(), getPos()).expand(2.6), e -> e instanceof LivingEntity && e != getOwner())) {
			double k = 1 - Math.min(1, e.getBoundingBox().getCenter().distanceTo(getPos()) / 4.5);
			e.timeUntilRegen = 0;
			if (e.damage(src, (float) (damage * k))) e.addVelocity(e.getPos().subtract(getPos()).normalize().multiply(.4 * k).add(0, .15, 0));
		}
		w.spawnParticles(ParticleTypes.EXPLOSION, getX(), getY(), getZ(), 1, 0, 0, 0, 0);
		w.spawnParticles(ModParticles.SPARK, getX(), getY(), getZ(), 14, .1, .1, .1, .3);
		w.playSound(null, getX(), getY(), getZ(), SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.PLAYERS, .7f, 1.5f);
		discard();
	}

	@Override
	protected boolean canHit(Entity entity) {
		return super.canHit(entity) && entity != getOwner() && !(entity instanceof MicroMissileEntity);
	}

	@Override
	public boolean shouldSave() {
		return false;
	}

	@Override
	protected void writeCustomDataToNbt(NbtCompound nbt) { }

	@Override
	protected void readCustomDataFromNbt(NbtCompound nbt) { }
}
