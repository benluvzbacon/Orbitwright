package dev.orbitwright.entity;

import dev.orbitwright.cinema.Deployment;
import dev.orbitwright.cinema.Deployments;
import dev.orbitwright.orbital.Descent;
import dev.orbitwright.orbital.Orbital;
import dev.orbitwright.orbital.OrbitalState;
import dev.orbitwright.registry.ModEntities;
import dev.orbitwright.registry.ModSounds;
import dev.orbitwright.suit.SuitAbilities;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtOps;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * A Mammoth on its way down from orbit. The entity itself stays at the landing site from the start; where the machine is in the
 * sky follows from {@link Descent} and the time, so nothing has to be sent while it falls.
 */
public class OrbitalPodEntity extends Entity {
	/** OCCUPIED: the owner is stepping in, the suit is already theirs; LEAVING: the armour lets its pilot out and flies home by itself */
	public enum Phase { APPROACH, OPENING, READY, OCCUPIED, DEPARTING, LEAVING }

	/** LEAVING: ticks until its feet leave the ground */
	public static final int TAKE_OFF = 78;

	private static final TrackedData<Integer> PHASE = DataTracker.registerData(OrbitalPodEntity.class, TrackedDataHandlerRegistry.INTEGER);
	private static final TrackedData<Long> SINCE = DataTracker.registerData(OrbitalPodEntity.class, TrackedDataHandlerRegistry.LONG);
	private static final TrackedData<Float> FROM = DataTracker.registerData(OrbitalPodEntity.class, TrackedDataHandlerRegistry.FLOAT);
	private static final TrackedData<Integer> OWNER = DataTracker.registerData(OrbitalPodEntity.class, TrackedDataHandlerRegistry.INTEGER);
	private static final int PATIENCE = 6000;

	@Nullable private UUID owner;
	private List<ItemStack> cargo = List.of();
	/** Client only: what the renderer has already set off. */
	public int effects;

	public OrbitalPodEntity(EntityType<? extends OrbitalPodEntity> type, World world) {
		super(type, world);
		ignoreCameraFrustum = true;                                          // it is in the sky long before it is at its site
		noClip = true;
	}

	public OrbitalPodEntity(ServerWorld world, ServerPlayerEntity pilot, BlockPos site, float yaw, float from, List<ItemStack> cargo) {
		this(ModEntities.ORBITAL_POD, world);
		refreshPositionAndAngles(site.getX() + .5, site.getY(), site.getZ() + .5, yaw, 0);
		owner = pilot.getUuid();
		this.cargo = List.copyOf(cargo);
		dataTracker.set(OWNER, pilot.getId());
		dataTracker.set(FROM, from);
		phase(Phase.APPROACH);
	}

	/** The armour somebody steps out of. */
	public static OrbitalPodEntity departing(ServerPlayerEntity pilot) {
		OrbitalPodEntity e = new OrbitalPodEntity(ModEntities.ORBITAL_POD, pilot.getWorld());
		e.refreshPositionAndAngles(pilot.getX(), pilot.getY(), pilot.getZ(), pilot.bodyYaw, 0);
		e.owner = pilot.getUuid();
		e.dataTracker.set(OWNER, pilot.getId());
		e.phase(Phase.LEAVING);
		if (!pilot.isOnGround()) e.dataTracker.set(SINCE, pilot.getWorld().getTime() - TAKE_OFF + 4);     // no time to land first
		return e;
	}

	public Phase phase() {
		return Phase.values()[dataTracker.get(PHASE)];
	}

	private void phase(Phase p) {
		dataTracker.set(PHASE, p.ordinal());
		dataTracker.set(SINCE, getWorld().getTime());
	}

	/** Ticks since the current phase began. */
	public float clock(float delta) {
		return Math.max(0, getWorld().getTime() - dataTracker.get(SINCE)) + delta;
	}

	public float approachYaw() {
		return dataTracker.get(FROM);
	}

	public int ownerId() {
		return dataTracker.get(OWNER);
	}

	public boolean belongsTo(PlayerEntity p) {
		return p.getUuid().equals(owner);
	}

	/** Offset of the machine from its landing site. */
	public Vec3d offset(float delta) {
		return switch (phase()) {
			case APPROACH -> Descent.approach(clock(delta), approachYaw());
			case DEPARTING -> new Vec3d(0, Descent.climb(clock(delta) - 30), 0);
			case LEAVING -> new Vec3d(0, lift(clock(delta)), 0);
			default -> Vec3d.ZERO;
		};
	}

	/** Height of the armour that leaves by itself. */
	public float lift(float t) {
		return (float) Descent.climb(t - TAKE_OFF);
	}

	@Override
	protected void initDataTracker(DataTracker.Builder builder) {
		builder.add(PHASE, 0);
		builder.add(SINCE, 0L);
		builder.add(FROM, 0f);
		builder.add(OWNER, -1);
	}

	@Override
	public void tick() {
		super.tick();
		if (!(getWorld() instanceof ServerWorld w)) return;
		int t = (int) clock(0);
		ServerPlayerEntity pilot = owner == null ? null : w.getServer().getPlayerManager().getPlayer(owner);
		if (pilot != null && pilot.getId() != ownerId()) dataTracker.set(OWNER, pilot.getId());
		switch (phase()) {
			case APPROACH -> {
				if (t == 70) sound(ModSounds.ORBITAL_ENTRY, 5f, 1f);
				if (t == Descent.RETRO) sound(ModSounds.RETRO_BURN, 5f, 1f);
				if (t < Descent.TIME) return;
				impact(w);
				phase(Phase.OPENING);
			}
			case OPENING -> {
				if (t == 10) sound(ModSounds.POD_OPEN, 1.6f, .9f);
				if (t >= Descent.OPENING) phase(Phase.READY);
			}
			case READY -> {
				// walking into the open armour is enough
				if (t > 8 && pilot != null && pilot.getWorld() == w && pilot.squaredDistanceTo(this) < 2.9 && !pilot.isSneaking()) enter(pilot);
				else if (t > PATIENCE) goHome(w);
			}
			case OCCUPIED -> {
				// stays open until the pilot has walked out
				if (t < 182 || t < 460 && pilot != null && pilot.getWorld() == w && (Deployment.of(pilot) != null || pilot.squaredDistanceTo(this) < 11)) return;
				phase(Phase.DEPARTING);
			}
			case DEPARTING -> {
				if (t == 22) sound(ModSounds.POD_LAUNCH, 3f, 1f);
				if (t > 30 + Descent.LAUNCH) discard();
			}
			case LEAVING -> {
				if (t == 44) sound(ModSounds.RIG_HYDRAULIC, 1.2f, .6f);
				if (t == 60) sound(ModSounds.RIG_CLAMP, 1.4f, .6f);
				if (t == TAKE_OFF - 4) sound(ModSounds.THRUSTER_START, 1.6f, .7f);
				if (t == TAKE_OFF) sound(ModSounds.POD_LAUNCH, 1.6f, 1.3f);
				if (t > TAKE_OFF + Descent.LAUNCH) discard();
			}
		}
	}

	private void sound(SoundEvent s, float volume, float pitch) {
		getWorld().playSound(null, getX(), getY() + 2, getZ(), s, SoundCategory.PLAYERS, volume, pitch);
	}

	/** Pushes everybody aside. Blocks are left alone. */
	private void impact(ServerWorld w) {
		sound(ModSounds.POD_IMPACT, 4f, 1f);
		for (Entity e : w.getOtherEntities(this, getBoundingBox().expand(5, 2, 5), e -> e instanceof LivingEntity && !e.isSpectator())) {
			Vec3d away = e.getPos().subtract(getPos()).multiply(1, 0, 1);
			double d = away.length();
			away = d < .05 ? new Vec3d(1, 0, 0) : away.multiply(1 / d);
			if (e instanceof Monster && d < 4) e.damage(new DamageSource(w.getRegistryManager().get(RegistryKeys.DAMAGE_TYPE).entryOf(SuitAbilities.IMPACT), this), 14);
			double k = Math.max(0, 1 - d / 7);
			e.addVelocity(away.x * .75 * k, .32 * k, away.z * .75 * k);
			e.velocityModified = true;
		}
	}

	@Override
	public ActionResult interact(PlayerEntity player, Hand hand) {
		if (phase() != Phase.READY) return ActionResult.PASS;
		if (player instanceof ServerPlayerEntity p) {
			if (!belongsTo(p)) p.sendMessage(Text.translatable("message.orbitwright.not_your_suit"), true);
			else enter(p);
		}
		return ActionResult.success(getWorld().isClient);
	}

	private void enter(ServerPlayerEntity p) {
		if (cargo.isEmpty() || !Deployments.heavy(p, this, cargo)) return;
		cargo = List.of();                                                   // from here on the suit belongs to the deployment
		phase(Phase.OCCUPIED);
	}

	/** Nobody came: back to where it was. */
	private void goHome(ServerWorld w) {
		if (owner != null && !cargo.isEmpty()) OrbitalState.get(w.getServer()).store(owner, cargo.stream().map(s -> Orbital.service(s.copy())).toList());
		cargo = List.of();
		phase(Phase.DEPARTING);
	}

	/** Is somebody stepping into it right now? Then the armour is drawn on them. */
	public boolean worn(@Nullable Entity wearer) {
		return phase() == Phase.OCCUPIED || phase() == Phase.DEPARTING || phase() == Phase.LEAVING || wearer instanceof PlayerEntity p && Deployment.of(p) != null;
	}

	@Override
	public boolean damage(DamageSource source, float amount) {
		return false;
	}

	/** Never without its cargo: whatever removes the entity, the suit goes back to orbit. */
	@Override
	public void remove(RemovalReason reason) {
		if (reason.shouldDestroy() && !cargo.isEmpty() && owner != null && getWorld() instanceof ServerWorld w) {
			OrbitalState.get(w.getServer()).store(owner, cargo);
			cargo = List.of();
		}
		super.remove(reason);
	}

	@Override
	public boolean canHit() {
		return phase() == Phase.READY;
	}

	@Override
	public boolean shouldRender(double distance) {
		return true;
	}

	@Override
	protected void readCustomDataFromNbt(NbtCompound nbt) {
		owner = nbt.containsUuid("owner") ? nbt.getUuid("owner") : null;
		cargo = ItemStack.OPTIONAL_CODEC.listOf().parse(getRegistryManager().getOps(NbtOps.INSTANCE), nbt.get("cargo")).result().orElse(List.of());
		dataTracker.set(PHASE, Math.clamp(nbt.getInt("phase"), 0, Phase.values().length - 1));
		dataTracker.set(SINCE, nbt.getLong("since"));
		dataTracker.set(FROM, nbt.getFloat("from"));
	}

	@Override
	protected void writeCustomDataToNbt(NbtCompound nbt) {
		if (owner != null) nbt.putUuid("owner", owner);
		ItemStack.OPTIONAL_CODEC.listOf().encodeStart(getRegistryManager().getOps(NbtOps.INSTANCE), cargo).ifSuccess(e -> nbt.put("cargo", e));
		nbt.putInt("phase", dataTracker.get(PHASE));
		nbt.putLong("since", dataTracker.get(SINCE));
		nbt.putFloat("from", dataTracker.get(FROM));
	}
}
