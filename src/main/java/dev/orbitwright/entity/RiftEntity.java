package dev.orbitwright.entity;

import dev.orbitwright.multiverse.Earth;
import dev.orbitwright.multiverse.Gates;
import dev.orbitwright.multiverse.Incursion;
import dev.orbitwright.multiverse.Multiverse;
import dev.orbitwright.multiverse.Phase;
import dev.orbitwright.registry.ModEntities;
import dev.orbitwright.registry.ModItems;
import dev.orbitwright.registry.ModSounds;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.GlobalPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** A crack in reality with another Earth behind it. Fractures of an incursion can be shot closed, gates and ways back stay as long as they are held. */
public class RiftEntity extends Entity {
	public enum Kind { FRACTURE, GATE, RETURN }

	private static final TrackedData<Integer> WHAT = DataTracker.registerData(RiftEntity.class, TrackedDataHandlerRegistry.INTEGER);
	/** 0..1 of what it can still take, and whether it is closing. */
	private static final TrackedData<Float> HOLD = DataTracker.registerData(RiftEntity.class, TrackedDataHandlerRegistry.FLOAT);
	private static final TrackedData<Integer> CLOSING = DataTracker.registerData(RiftEntity.class, TrackedDataHandlerRegistry.INTEGER);
	private static final float TOUGH = 46;
	private int life = -1;
	private GlobalPos back;

	public RiftEntity(EntityType<? extends RiftEntity> type, World world) {
		super(type, world);
		noClip = true;
		setNoGravity(true);
	}

	public static RiftEntity make(World w, Vec3d at, Kind kind, Earth behind, int life) {
		RiftEntity r = new RiftEntity(ModEntities.RIFT, w);
		r.setPosition(at);
		r.dataTracker.set(WHAT, kind.ordinal() | behind.ordinal() << 4);
		r.life = life;
		r.setYaw(w.random.nextFloat() * 360);
		return r;
	}

	@Override
	protected void initDataTracker(DataTracker.Builder b) {
		b.add(WHAT, 0).add(HOLD, 1f).add(CLOSING, 0);
	}

	public Kind kind() {
		return Kind.values()[MathHelper.clamp(dataTracker.get(WHAT) & 15, 0, 2)];
	}

	public Earth behind() {
		return Earth.ALL[MathHelper.clamp(dataTracker.get(WHAT) >> 4, 0, Earth.ALL.length - 1)];
	}

	public float hold() {
		return dataTracker.get(HOLD);
	}

	/** Ticks since it began to close, 0 as long as it is open. */
	public int closing() {
		return dataTracker.get(CLOSING);
	}

	public void leadsTo(GlobalPos p) {
		back = p;
	}

	/** Keeps a gate open for some more ticks. */
	public void feed(int ticks) {
		life = Math.max(life, age + ticks);
	}

	public void close() {
		if (closing() == 0) {
			dataTracker.set(CLOSING, 1);
			getWorld().playSound(null, getX(), getY() + 1.5, getZ(), ModSounds.RIFT_CLOSE, SoundCategory.AMBIENT, 1.6f, .9f + random.nextFloat() * .2f);
		}
	}

	/** Can somebody walk through it now? */
	public boolean passable() {
		if (closing() > 0 || age < 30) return false;
		if (kind() != Kind.FRACTURE) return true;
		Incursion i = Multiverse.get(getServer()).incursion(getWorld());
		return i != null && i.running() && i.phase().ordinal() >= Phase.EMERGENCE.ordinal();
	}

	@Override
	public void tick() {
		super.tick();
		if (!(getWorld() instanceof ServerWorld w)) return;
		int c = closing();
		if (c > 0) {
			dataTracker.set(CLOSING, c + 1);
			if (c > 24) discard();
			return;
		}
		if (life >= 0 && age > life) close();
		if (kind() == Kind.FRACTURE && age % 40 == 0) {
			Incursion i = Multiverse.get(w.getServer()).incursion(w);
			if (i == null || !i.running()) close();
		}
		if (age % 90 == 1) w.playSound(null, getX(), getY() + 1.5, getZ(), ModSounds.RIFT_HUM, SoundCategory.AMBIENT, 1.1f, .85f + random.nextFloat() * .3f);
		boolean open = passable();
		for (Entity e : w.getOtherEntities(this, getBoundingBox().expand(kind() == Kind.FRACTURE ? 4 : 0))) {
			if (e.isSpectator() || e instanceof RiftEntity || e.hasVehicle() || e.hasPassengers()) continue;
			Vec3d to = getPos().add(0, 1.5, 0).subtract(e.getPos().add(0, e.getHeight() / 2, 0));
			double d = to.length();
			if (kind() == Kind.FRACTURE && d > .8 && d < 5 && !(e instanceof ServerPlayerEntity p && p.getAbilities().flying)) {           // it draws things in
				e.addVelocity(to.multiply(.016 / d));
				if (age % 4 == 0) e.velocityModified = true;
			}
			if (!getBoundingBox().intersects(e.getBoundingBox())) continue;
			if (open && !e.hasPortalCooldown()) {
				if (Gates.cross(e, behind(), kind() == Kind.RETURN ? back != null ? back : GlobalPos.create(dev.orbitwright.multiverse.Homes.key(), dev.orbitwright.multiverse.Homes.world(w.getServer()).getSpawnPos()) : null)) continue;
			}
			if (kind() == Kind.FRACTURE && age % 15 == 0 && e instanceof LivingEntity l) l.damage(w.getDamageSources().magic(), 2);
		}
	}

	@Override
	public boolean canHit() {
		return kind() == Kind.FRACTURE && closing() == 0;
	}

	@Override
	public boolean damage(DamageSource source, float amount) {
		if (getWorld().isClient || kind() != Kind.FRACTURE || closing() > 0 || amount <= 0) return false;
		if (!(source.getAttacker() instanceof ServerPlayerEntity p)) return false;
		float left = hold() - amount / TOUGH;
		dataTracker.set(HOLD, Math.max(0, left));
		getWorld().playSound(null, getX(), getY() + 1.5, getZ(), ModSounds.RIFT_HIT, SoundCategory.AMBIENT, 1, .8f + .5f * (1 - Math.max(0, left)));
		if (left > 0) return true;
		close();
		ServerWorld w = (ServerWorld) getWorld();
		Multiverse.get(w.getServer()).sealed(w, p);
		dropStack(new ItemStack(ModItems.RIFT_SHARD, 1 + random.nextInt(2)), 1.2f);
		if (random.nextInt(3) == 0) dropStack(new ItemStack(dev.orbitwright.multiverse.Lands.crystal(behind())), 1.2f);
		p.addExperience(12);
		dev.orbitwright.space.Space.grant(p, "sealed");
		return true;
	}

	@Override
	public boolean shouldRender(double distance) {
		return distance < 200 * 200;
	}

	@Override
	public net.minecraft.block.piston.PistonBehavior getPistonBehavior() {
		return net.minecraft.block.piston.PistonBehavior.IGNORE;
	}

	@Override
	protected void readCustomDataFromNbt(NbtCompound n) {
		dataTracker.set(WHAT, n.getInt("what"));
		dataTracker.set(HOLD, n.contains("hold") ? n.getFloat("hold") : 1);
		int left = n.contains("life") ? n.getInt("life") : -1;
		life = left < 0 ? -1 : age + left;
		Identifier w = Identifier.tryParse(n.getString("back"));
		if (n.contains("back") && w != null) back = GlobalPos.create(RegistryKey.of(RegistryKeys.WORLD, w), BlockPos.fromLong(n.getLong("back_pos")));
	}

	@Override
	protected void writeCustomDataToNbt(NbtCompound n) {
		n.putInt("what", dataTracker.get(WHAT));
		n.putFloat("hold", hold());
		n.putInt("life", life < 0 ? -1 : Math.max(0, life - age));
		if (back != null) {
			n.putString("back", back.dimension().getValue().toString());
			n.putLong("back_pos", back.pos().asLong());
		}
	}

	/** How many fractures there are near somebody. */
	public static int near(ServerWorld w, Vec3d p, double range) {
		return w.getEntitiesByClass(RiftEntity.class, new net.minecraft.util.math.Box(p, p).expand(range), r -> r.kind() == Kind.FRACTURE && r.closing() == 0).size();
	}

}
