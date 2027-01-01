package dev.orbitwright.entity;

import dev.orbitwright.block.entity.ArmorBayBlockEntity;
import dev.orbitwright.block.entity.RobotDockBlockEntity;
import dev.orbitwright.block.entity.SuitHolder;
import dev.orbitwright.jim.Jim;
import dev.orbitwright.registry.ModComponents;
import dev.orbitwright.registry.ModItems;
import dev.orbitwright.registry.ModParticles;
import dev.orbitwright.registry.ModSounds;
import dev.orbitwright.suit.SuitLoadout;
import dev.orbitwright.suit.SuitManager;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.workshop.Bots;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtOps;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.GlobalPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.TeleportTarget;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.Optional;
import java.util.UUID;

/**
 * An old robot arm on wheels that looks after suits. It follows whoever built it, welds what a fight has left of the suit they wear,
 * goes on with whatever stands around in the workshop, and drives back to its dock when its battery runs low.
 */
public class WorkshopBotEntity extends PathAwareEntity {
	/** DOCKED: it stands on its dock. FLAT: the battery is empty. */
	public enum Job { IDLE, DRIVE, REPAIR, SPRAY, DOCKED, FLAT }

	public static final int BATTERY = 80_000, LOW = BATTERY / 10, STROKE = 160, CELL = BATTERY / 2;
	/** Sent to the clients: how it feels. */
	public static final byte PROUD = 70, SAD = 71, CURIOUS = 72;
	/** How near it has to be to work on something, and how far it looks around for work. */
	private static final double REACH = 2.6, AROUND = 16;

	private static final TrackedData<Optional<UUID>> OWNER = DataTracker.registerData(WorkshopBotEntity.class, TrackedDataHandlerRegistry.OPTIONAL_UUID);
	private static final TrackedData<Integer> JOB = DataTracker.registerData(WorkshopBotEntity.class, TrackedDataHandlerRegistry.INTEGER);
	private static final TrackedData<Integer> CHARGE = DataTracker.registerData(WorkshopBotEntity.class, TrackedDataHandlerRegistry.INTEGER);
	private static final TrackedData<Boolean> FOLLOW = DataTracker.registerData(WorkshopBotEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
	/** whose suit it works on (entity id, -1: nobody), which part, and where that is when it is not on anybody */
	private static final TrackedData<Integer> PATIENT = DataTracker.registerData(WorkshopBotEntity.class, TrackedDataHandlerRegistry.INTEGER);
	private static final TrackedData<Integer> PART = DataTracker.registerData(WorkshopBotEntity.class, TrackedDataHandlerRegistry.INTEGER);
	private static final TrackedData<Vector3f> SPOT = DataTracker.registerData(WorkshopBotEntity.class, TrackedDataHandlerRegistry.VECTOR3F);

	private int battery = BATTERY;
	private String ownerName = "";
	@Nullable private GlobalPos dock;
	/** the last place where it stood safely */
	@Nullable private Vec3d safe;
	@Nullable private Work work;
	private int stuck, spray, sulk, worked, mute, said;
	private boolean homeward, known;
	/** Client only: whatever the renderer wants to remember, and its mood. */
	@Nullable public Object clientState;
	public int proudAt = -999, sadAt = -999, curiousAt = -999;

	/** Something with a damaged part: a worn suit, one that stands around, or one that hangs in a machine. */
	private record Work(@Nullable Entity entity, @Nullable SuitHolder holder) {
		boolean there() {
			return entity != null ? entity.isAlive() && !entity.isRemoved() : holder instanceof net.minecraft.block.entity.BlockEntity b && !b.isRemoved();
		}

		ItemStack piece(SuitSlot s) {
			if (entity instanceof PlayerEntity p) return SuitLoadout.of(p).get(s);
			if (entity instanceof StandingSuitEntity e) return e.pieces().size() > s.ordinal() ? e.pieces().get(s.ordinal()) : ItemStack.EMPTY;
			return holder == null ? ItemStack.EMPTY : holder.heldPiece(s);
		}

		/** The part that needs it most, or null. */
		@Nullable
		SuitSlot worst() {
			SuitSlot best = null;
			float most = 0;
			for (SuitSlot s : SuitSlot.VALUES) {
				ItemStack i = piece(s);
				float d = i.isEmpty() || !i.isDamaged() ? 0 : i.getDamage() / (float) i.getMaxDamage();
				if (d > most) {
					most = d;
					best = s;
				}
			}
			return best;
		}

		boolean mend(SuitSlot s) {
			int points = Math.max(1, piece(s).getMaxDamage() / 100);
			if (entity instanceof ServerPlayerEntity p) return SuitManager.mend(p, s, points);
			if (entity instanceof StandingSuitEntity e) return e.mend(s, points);
			return holder != null && holder.mendPiece(s, points);
		}

		Vec3d at() {
			return entity != null ? entity.getPos() : holder.holderPos().toBottomCenterPos();
		}

		/** From where it is easiest to get at. */
		Vec3d front(Entity bot) {
			if (holder instanceof net.minecraft.block.entity.BlockEntity b && b.getCachedState().contains(dev.orbitwright.block.MachineBlock.FACING))
				return at().add(Vec3d.of(b.getCachedState().get(dev.orbitwright.block.MachineBlock.FACING).getVector()).multiply(holder instanceof dev.orbitwright.block.entity.GantryBlockEntity ? 2.6 : 1.6));
			Vec3d way = bot.getPos().subtract(at()).multiply(1, 0, 1);
			return at().add((way.lengthSquared() < .01 ? new Vec3d(1, 0, 0) : way.normalize()).multiply(1.4));
		}

		boolean is(@Nullable Work o) {
			return o != null && o.entity == entity && o.holder == holder;
		}
	}

	public WorkshopBotEntity(EntityType<? extends WorkshopBotEntity> type, World world) {
		super(type, world);
		setPersistent();
		setPathfindingPenalty(net.minecraft.entity.ai.pathing.PathNodeType.WATER, 2);
	}

	public WorkshopBotEntity(ServerWorld world, PlayerEntity owner, Vec3d at, float yaw, ItemStack from) {
		this(dev.orbitwright.registry.ModEntities.WORKSHOP_BOT, world);
		refreshPositionAndAngles(at.x, at.y, at.z, yaw, 0);
		bodyYaw = headYaw = yaw;
		dataTracker.set(OWNER, Optional.of(owner.getUuid()));
		ownerName = owner.getGameProfile().getName();
		battery = MathHelper.clamp(from.getOrDefault(ModComponents.ENERGY, BATTERY), 0, BATTERY);
		if (from.contains(DataComponentTypes.CUSTOM_NAME)) setCustomName(from.getName());
		safe = at;
		show();
	}

	public static DefaultAttributeContainer.Builder attributes() {
		return MobEntity.createMobAttributes().add(EntityAttributes.GENERIC_MAX_HEALTH, 40).add(EntityAttributes.GENERIC_MOVEMENT_SPEED, .26).add(EntityAttributes.GENERIC_FOLLOW_RANGE, 40)
				.add(EntityAttributes.GENERIC_STEP_HEIGHT, 1.1).add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 1);
	}

	@Override
	protected void initDataTracker(DataTracker.Builder builder) {
		super.initDataTracker(builder);
		builder.add(OWNER, Optional.empty());
		builder.add(JOB, 0);
		builder.add(CHARGE, 100);
		builder.add(FOLLOW, true);
		builder.add(PATIENT, -1);
		builder.add(PART, 1);
		builder.add(SPOT, new Vector3f());
	}

	// ------------------------------------------------------------------ what it is doing

	public Job job() {
		return Job.values()[dataTracker.get(JOB)];
	}

	private void job(Job j) {
		dataTracker.set(JOB, j.ordinal());
	}

	/** Battery in percent. */
	public int charge() {
		return dataTracker.get(CHARGE);
	}

	public int battery() {
		return battery;
	}

	public boolean follows() {
		return dataTracker.get(FOLLOW);
	}

	public void follow(boolean on) {
		dataTracker.set(FOLLOW, on);
		if (on) homeward = false;
		register();
	}

	public boolean belongsTo(PlayerEntity p) {
		return dataTracker.get(OWNER).filter(p.getUuid()::equals).isPresent();
	}

	public Optional<UUID> owner() {
		return dataTracker.get(OWNER);
	}

	public String ownerName() {
		return ownerName;
	}

	@Nullable
	public PlayerEntity master() {
		UUID id = dataTracker.get(OWNER).orElse(null);
		return id == null ? null : getWorld().getPlayerByUuid(id);
	}

	/** Where the tool has to go, null when there is nothing to do. */
	@Nullable
	public Vec3d aim(float delta) {
		if (job() != Job.REPAIR && job() != Job.SPRAY) return null;
		int id = dataTracker.get(PATIENT);
		if (id < 0) {
			Vector3f s = dataTracker.get(SPOT);
			return new Vec3d(s.x, s.y, s.z);
		}
		Entity e = getWorld().getEntityById(id);
		if (e == null) return null;
		SuitSlot part = SuitSlot.VALUES[dataTracker.get(PART)];
		float yaw = e instanceof net.minecraft.entity.LivingEntity l ? MathHelper.lerpAngleDegrees(delta, l.prevBodyYaw, l.bodyYaw) : e.getYaw();
		Vec3d right = Vec3d.fromPolar(0, yaw + 90);
		double size = e instanceof StandingSuitEntity s && s.heavy() ? 1.8 : 1, side = switch (part) {
			case LEFT_ARM -> -.38;
			case RIGHT_ARM -> .38;
			case LEFT_LEG -> -.14;
			case RIGHT_LEG -> .14;
			default -> 0;
		}, up = part == SuitSlot.HELMET ? 1.66 : part.isLeg() ? .45 : 1.12;
		return e.getLerpedPos(delta).add(right.multiply(side * size)).add(0, up * size - (e.isSneaking() ? .25 : 0), 0);
	}

	public boolean sprays() {
		return job() == Job.SPRAY;
	}

	// ------------------------------------------------------------------ thinking

	@Override
	protected void mobTick() {
		super.mobTick();
		if (!(getWorld() instanceof ServerWorld w)) return;
		if (sulk > 0) sulk--;
		if (mute > 0) mute--;
		if (said > 0) said--;
		if (!known || age % 100 == 0) register();
		rescue(w);
		RobotDockBlockEntity at = onDock(w);
		if (at != null && battery < BATTERY) battery += at.extract(Math.min(RobotDockBlockEntity.RATE, BATTERY - battery));
		if (age % 5 == 0) show();
		if (battery <= 0) {
			if (job() != Job.FLAT) {
				getNavigation().stop();
				work = null;
				job(Job.FLAT);
				sound(ModSounds.BOT_SAD, .8f, .7f);
				if (master() instanceof ServerPlayerEntity p) p.sendMessage(Text.translatable("message.orbitwright.bot_flat", getDisplayName()).withColor(0xFFB060), true);
			}
			return;
		}
		if (job() == Job.FLAT) {
			if (battery < BATTERY / 50) return;
			job(Job.IDLE);
			sound(ModSounds.BOT_CHIRP, .8f, 1);
		}
		if (getNavigation().isFollowingPath()) battery = Math.max(0, battery - 3);
		if (sulk > 0) {
			getNavigation().stop();
			return;
		}
		ServerPlayerEntity p = master() instanceof ServerPlayerEntity o && o.isAlive() && !o.isSpectator() ? o : null;
		if (spray(w, p)) return;
		if (battery < LOW) homeward = true;
		if (homeward && at != null && battery > (follows() ? BATTERY * 9 / 10 : BATTERY / 2)) homeward = false;
		if (homeward && goHome(w, at)) return;
		if (age % 10 == 0 || work != null && !work.there()) choose(w, p);
		if (work != null && repair(w)) return;
		if (follows() && p != null && !p.isSleeping()) {
			double d = squaredDistanceTo(p);
			if (d > 30 * 30 && p.isOnGround() && !dev.orbitwright.space.Space.airless(p)) {
				if (appear(w, p.getPos(), p)) return;
			}
			if (d > 5 * 5) {
				drive(p.getX(), p.getY(), p.getZ(), d > 12 * 12 ? 1.35 : 1);
				return;
			}
			if (d < 3.4 * 3.4) getNavigation().stop();
			if (!getNavigation().isFollowingPath()) idle(w, at, p);
			return;
		}
		if (at == null && goHome(w, null)) return;
		idle(w, at, p);
	}

	private void idle(ServerWorld w, @Nullable RobotDockBlockEntity at, @Nullable PlayerEntity p) {
		work = null;
		job(at != null ? Job.DOCKED : Job.IDLE);
		if (at != null) at.hold(this);
		else if (p != null && squaredDistanceTo(p) < 64) turn(p.getPos(), 3);
		if (age % 20 == 0 && random.nextInt(38) == 0) {
			sound(ModSounds.BOT_CHIRP, .45f, .9f + random.nextFloat() * .25f);
			getWorld().sendEntityStatus(this, CURIOUS);
		}
	}

	/** Turns on the spot, as far as four wheels allow that. */
	private void turn(Vec3d to, float speed) {
		float want = (float) Math.toDegrees(MathHelper.atan2(-(to.x - getX()), to.z - getZ())), by = MathHelper.clamp(MathHelper.wrapDegrees(want - getYaw()), -speed, speed);
		if (Math.abs(MathHelper.wrapDegrees(want - getYaw())) < (speed > 4 ? 2 : 50)) return;                 // the arm can look round by itself
		setYaw(getYaw() + by);
		bodyYaw = headYaw = getYaw();
	}

	/** @return whether it is on its way; after a while it gives up */
	private boolean drive(double x, double y, double z, double speed) {
		job(Job.DRIVE);
		if (age % 10 == 0 || !getNavigation().isFollowingPath()) {
			boolean ok = getNavigation().startMovingTo(x, y, z, speed);
			stuck = ok && getVelocity().horizontalLengthSquared() > .0004 ? 0 : stuck + 1;
		}
		return stuck < 24;
	}

	/** Whoever it belongs to is on fire: that is what the extinguisher is for. */
	private boolean spray(ServerWorld w, @Nullable ServerPlayerEntity p) {
		if (p == null || !p.isOnFire() || p.isInLava() || p.isInsideWaterOrBubbleColumn() || squaredDistanceTo(p) > 14 * 14) {
			if (spray > 0 && --spray > 0 && p != null) {
				job(Job.SPRAY);
				turn(p.getPos(), 12);
				return true;
			}
			return false;
		}
		dataTracker.set(PATIENT, p.getId());
		dataTracker.set(PART, SuitSlot.CHEST.ordinal());
		if (squaredDistanceTo(p) > 4.2 * 4.2) return drive(p.getX(), p.getY(), p.getZ(), 1.6);
		getNavigation().stop();
		turn(p.getPos(), 20);
		job(Job.SPRAY);
		if (spray == 0) sound(ModSounds.BOT_SPRAY, 1, 1);
		if (++spray < 14) return true;
		p.extinguish();
		battery = Math.max(0, battery - 400);
		BlockPos.stream(p.getBoundingBox().expand(1, .5, 1)).filter(b -> w.getBlockState(b).getBlock() instanceof net.minecraft.block.FireBlock).forEach(b -> w.removeBlock(b, false));
		dev.orbitwright.quest.QuestEngine.happened(p, "bot_spray");
		dev.orbitwright.space.Space.grant(p, "bot_spray");
		spray = 24;
		return true;
	}

	/** Looks for something to repair: first the suit of its owner, then whatever stands around, nearest first. */
	private void choose(ServerWorld w, @Nullable ServerPlayerEntity p) {
		if (p != null && !SuitLoadout.of(p).isEmpty() && squaredDistanceTo(p) < (follows() ? 26 * 26 : AROUND * AROUND)) {
			Work mine = new Work(p, null);
			if (mine.worst() != null) {
				take(mine);
				return;
			}
		}
		if (work != null && work.there() && work.worst() != null && work.at().squaredDistanceTo(getPos()) < AROUND * AROUND * 1.5) return;
		Work best = null;
		double near = AROUND * AROUND;
		for (StandingSuitEntity e : w.getEntitiesByClass(StandingSuitEntity.class, getBoundingBox().expand(AROUND), e -> e.phase() == StandingSuitEntity.Phase.STANDING && (e.integrity() < 100 || new Work(e, null).worst() != null))) {
			if (!owns(e) || squaredDistanceTo(e) >= near) continue;
			near = squaredDistanceTo(e);
			best = new Work(e, null);
		}
		for (SuitHolder h : SuitHolder.loaded(w)) {
			double d = h.holderPos().toCenterPos().squaredDistanceTo(getPos());
			if (d >= near || h instanceof ArmorBayBlockEntity b && b.owner() != null && !owner().filter(b.owner()::equals).isPresent()) continue;
			Work x = new Work(null, h);
			if (x.worst() == null) continue;
			near = d;
			best = x;
		}
		for (ServerPlayerEntity o : w.getPlayers(o -> o != p && o.isAlive() && !o.isSpectator() && squaredDistanceTo(o) < 36)) {      // friends who come and stand beside it
			Work x = new Work(o, null);
			if (squaredDistanceTo(o) >= near || x.worst() == null) continue;
			near = squaredDistanceTo(o);
			best = x;
		}
		take(best);
	}

	private boolean owns(StandingSuitEntity e) {
		PlayerEntity p = master();
		return p != null ? e.belongsTo(p) : owner().isPresent() && e.owner().equals(owner());
	}

	private void take(@Nullable Work x) {
		if (x != null && x.is(work)) return;
		if (x == null && work != null && worked > 0 && work.there() && work.worst() == null) done(work);
		work = x;
		stuck = worked = 0;
	}

	/** @return whether it is busy with it */
	private boolean repair(ServerWorld w) {
		SuitSlot part = work.worst();
		if (part == null) {
			if (worked > 0) done(work);
			work = null;
			worked = 0;
			return false;
		}
		Vec3d at = work.at();
		double flat = at.subtract(getPos()).horizontalLengthSquared(), reach = work.entity instanceof StandingSuitEntity s && s.heavy() || work.holder instanceof dev.orbitwright.block.entity.GantryBlockEntity ? 3.4 : REACH;
		if (flat > reach * reach || Math.abs(at.y - getY()) > 2) {
			if (job() == Job.REPAIR && flat < (reach + .8) * (reach + .8)) turn(at, 12);
			if (flat < (reach + 1.6) * (reach + 1.6) && flat > reach * reach && !getNavigation().isFollowingPath() && Math.abs(at.y - getY()) < 1) {
				job(Job.DRIVE);                                                // a path ends in the middle of a block, the rest is a straight line
				getMoveControl().moveTo(at.x, at.y, at.z, 1);
				if (++stuck < 60) return true;
			}
			Vec3d to = work.front(this);
			if (drive(to.x, to.y, to.z, work.entity instanceof PlayerEntity && flat > 36 ? 1.45 : 1.1)) return true;
			if (!(work.entity instanceof PlayerEntity)) work = null;                // it cannot get there
			stuck = 0;
			return false;
		}
		if (!getNavigation().isFollowingPath()) getMoveControl().moveTo(getX(), getY(), getZ(), 0);
		if (flat < 1.5 * 1.5 || getNavigation().isFollowingPath() && flat < 2.1 * 2.1) getNavigation().stop();
		turn(at, 12);
		SuitSlot now = SuitSlot.VALUES[dataTracker.get(PART)];
		if (job() != Job.REPAIR || worked % 60 == 0 || !work.piece(now).isDamaged()) now = part;
		dataTracker.set(PART, now.ordinal());
		if (work.entity != null) dataTracker.set(PATIENT, work.entity.getId());
		else {
			dataTracker.set(PATIENT, -1);
			Vec3d spot = work.holder.piecePos(now);
			dataTracker.set(SPOT, spot.toVector3f());
		}
		if (job() != Job.REPAIR) {
			job(Job.REPAIR);
			worked = Math.max(1, worked);
			return true;
		}
		worked++;
		if (worked < 12) return true;                                          // the arm has to get there first
		if (worked % 22 == 12) sound(ModSounds.BOT_WELD, .55f, .9f + random.nextFloat() * .2f);
		if (worked % 5 == 0 && battery >= STROKE && work.mend(now)) battery -= STROKE;
		return true;
	}

	private void done(Work x) {
		getWorld().sendEntityStatus(this, PROUD);
		sound(ModSounds.BOT_PROUD, .8f, 1);
		if (!(master() instanceof ServerPlayerEntity p)) return;
		if (x.entity == p) {
			if (said == 0) p.sendMessage(Text.translatable("message.orbitwright.bot_done", getDisplayName()).withColor(0x8FF0B0), true);
			said = 100;
			dev.orbitwright.space.Space.grant(p, "bot_repair");
		}
		dev.orbitwright.quest.QuestEngine.happened(p, x.entity == p ? "bot_repair" : "bot_workshop");
	}

	// ------------------------------------------------------------------ its dock

	@Nullable
	public GlobalPos dock() {
		return dock;
	}

	@Nullable
	private RobotDockBlockEntity dock(ServerWorld w) {
		if (dock != null && dock.dimension() == w.getRegistryKey() && w.getBlockEntity(dock.pos()) instanceof RobotDockBlockEntity d && d.belongs(uuid)) return d;
		if (age % 40 != 0) return null;
		RobotDockBlockEntity d = Bots.freeDock(w, getBlockPos(), 32);
		if (d == null) return null;
		d.claim(this);
		dock = GlobalPos.create(w.getRegistryKey(), d.getPos());
		return d;
	}

	/** The dock it stands on at the moment. */
	@Nullable
	private RobotDockBlockEntity onDock(ServerWorld w) {
		RobotDockBlockEntity d = dock(w);
		return d != null && d.parking().squaredDistanceTo(getPos()) < .2 ? d : null;
	}

	/** @return whether there is anything to do about that */
	private boolean goHome(ServerWorld w, @Nullable RobotDockBlockEntity at) {
		work = null;
		if (at != null) {
			getNavigation().stop();
			job(Job.DOCKED);
			at.hold(this);
			return true;
		}
		RobotDockBlockEntity d = dock(w);
		if (d == null) return false;
		Vec3d to = d.parking(), ahead = d.parking().add(Vec3d.of(d.facing().getVector()).multiply(1.3));
		double flat = to.subtract(getPos()).horizontalLengthSquared();
		if (flat < 2.6 * 2.6 && Math.abs(to.y - getY()) < 1.2) {                     // the last bit it backs in by itself, in a straight line
			Vec3d side = getPos().subtract(to);
			boolean lined = side.normalize().dotProduct(Vec3d.of(d.facing().getVector())) > .93 || flat < .09;
			if (lined) {
				getNavigation().stop();
				job(Job.DRIVE);
				float yaw = d.facing().asRotation(), off = MathHelper.wrapDegrees(yaw - getYaw());
				setYaw(getYaw() + MathHelper.clamp(off, -9, 9));
				bodyYaw = headYaw = getYaw();
				if (Math.abs(off) < 20) {
					Vec3d by = to.subtract(getPos());
					double l = Math.min(by.horizontalLength(), .09);
					Vec3d go = l < .001 ? Vec3d.ZERO : by.multiply(1, 0, 1).normalize().multiply(l);
					move(MovementType.SELF, new Vec3d(go.x, 0, go.z));
					if (to.subtract(getPos()).horizontalLengthSquared() < .004) {
						refreshPositionAndAngles(to.x, to.y, to.z, yaw, 0);
						bodyYaw = headYaw = yaw;
						sound(ModSounds.DOCK_PLUG, .8f, 1);
						d.hold(this);
						job(Job.DOCKED);
						if (master() instanceof ServerPlayerEntity p) dev.orbitwright.quest.QuestEngine.happened(p, "bot_dock");
					}
				}
				return true;
			}
		}
		if (drive(ahead.x, ahead.y, ahead.z, 1)) return true;
		stuck = 0;
		refreshPositionAndAngles(to.x, to.y, to.z, d.facing().asRotation(), 0);       // something is in the way, and nobody wants to look for it
		bodyYaw = headYaw = getYaw();
		sound(ModSounds.DOCK_PLUG, .8f, 1);
		return true;
	}

	// ------------------------------------------------------------------ called, sent away, moved

	/** It drops everything and comes. @return what JIM has to say about it */
	public String call(ServerPlayerEntity p) {
		if (battery <= 0) return "bot_flat";
		follow(true);
		homeward = false;
		if (getWorld() == p.getWorld() && squaredDistanceTo(p) < 24 * 24) {
			sound(ModSounds.BOT_CHIRP, 1, 1.05f);
			return "bot_comes";
		}
		return appear(p.getServerWorld(), p.getPos(), p) ? "bot_there" : "bot_no_room";
	}

	public void sendHome() {
		follow(false);
		homeward = true;
		work = null;
		sound(ModSounds.BOT_CHIRP, .9f, .9f);
	}

	/** Turns up beside a place. */
	private boolean appear(ServerWorld w, Vec3d near, @Nullable PlayerEntity p) {
		for (int i = 0; i < 40; i++) {
			double a = random.nextDouble() * Math.PI * 2, r = 2 + random.nextDouble() * 2.5;
			for (int y = 1; y >= -2; y--) {
				BlockPos b = BlockPos.ofFloored(near.x + Math.cos(a) * r, near.y + y, near.z + Math.sin(a) * r);
				Vec3d to = b.toBottomCenterPos();
				Box room = getDimensions(getPose()).getBoxAt(to);
				if (!w.getBlockState(b.down()).isSideSolidFullSquare(w, b.down(), net.minecraft.util.math.Direction.UP) || !w.isSpaceEmpty(this, room) || w.containsFluid(room)) continue;
				float yaw = p == null ? getYaw() : (float) Math.toDegrees(MathHelper.atan2(-(p.getX() - to.x), p.getZ() - to.z));
				getNavigation().stop();
				Entity e = this;
				if (w == getWorld()) {
					refreshPositionAndAngles(to.x, to.y, to.z, yaw, 0);
					bodyYaw = headYaw = yaw;
				} else e = teleportTo(new TeleportTarget(w, to, Vec3d.ZERO, yaw, 0, TeleportTarget.NO_OP));
				if (!(e instanceof WorkshopBotEntity n)) return false;
				n.safe = to;
				n.register();
				w.spawnParticles(ModParticles.STEAM, to.x, to.y + .3, to.z, 10, .4, .1, .4, .02);
				n.sound(ModSounds.BOT_CHIRP, 1, 1.05f);
				return true;
			}
		}
		return false;
	}

	/** Lava, the void and the like: it cannot be lost there. */
	private void rescue(ServerWorld w) {
		if (getY() < w.getBottomY() - 8 || isInLava()) {
			setVelocity(Vec3d.ZERO);
			fallDistance = 0;
			PlayerEntity p = master();
			if (safe != null && safe.squaredDistanceTo(getPos()) > 1 && safe.y > w.getBottomY()) refreshPositionAndAngles(safe.x, safe.y, safe.z, getYaw(), 0);
			else if (p != null && p.isOnGround() && !p.isInLava()) appear(w, p.getPos(), p);
			else refreshPositionAndAngles(getX(), Math.max(getY() + 3, w.getBottomY() + 2), getZ(), getYaw(), 0);
			extinguish();
		} else if (age % 20 == 0 && isOnGround() && !isTouchingWater()) safe = getPos();
	}

	private void sound(SoundEvent s, float volume, float pitch) {
		getWorld().playSound(null, getX(), getY() + .8, getZ(), s, SoundCategory.NEUTRAL, volume, pitch);
	}

	private void show() {
		dataTracker.set(CHARGE, battery <= 0 ? 0 : Math.max(1, Math.round(battery * 100f / BATTERY)));
	}

	private void register() {
		if (!(getWorld() instanceof ServerWorld w)) return;
		known = true;
		Bots.get(w.getServer()).put(new Bots.Entry(uuid, GlobalPos.create(w.getRegistryKey(), getBlockPos()), owner(), charge(), hasCustomName() ? getCustomName().getString() : ""));
	}

	/** Filled up by hand or by command. */
	public void fill(int energy) {
		battery = MathHelper.clamp(battery + energy, 0, BATTERY);
		show();
	}

	// ------------------------------------------------------------------ people

	@Override
	protected ActionResult interactMob(PlayerEntity player, Hand hand) {
		if (hand != Hand.MAIN_HAND) return ActionResult.PASS;
		if (!(player instanceof ServerPlayerEntity p)) return ActionResult.SUCCESS;
		if (!belongsTo(p)) {
			p.sendMessage(Text.translatable("message.orbitwright.bot_not_yours", getDisplayName(), ownerName), true);
			return ActionResult.CONSUME;
		}
		ItemStack held = p.getMainHandStack();
		if (held.isOf(ModItems.POWER_CELL) && battery < BATTERY - CELL / 4) {
			held.decrementUnlessCreative(1, p);
			fill(CELL);
			sound(ModSounds.DOCK_PLUG, .8f, 1.25f);
			return ActionResult.CONSUME;
		}
		if (held.isOf(net.minecraft.item.Items.NAME_TAG)) return ActionResult.PASS;
		if (p.isSneaking()) {
			p.getInventory().offerOrDrop(pack());
			sound(ModSounds.RIG_UNFOLD, .9f, 1.2f);
			discard();
			return ActionResult.CONSUME;
		}
		if (battery <= 0) {
			p.sendMessage(Text.translatable("message.orbitwright.bot_flat", getDisplayName()).withColor(0xFFB060), true);
			return ActionResult.CONSUME;
		}
		if (follows()) sendHome();
		else call(p);
		p.sendMessage(Text.translatable(follows() ? "message.orbitwright.bot_follow" : dock != null ? "message.orbitwright.bot_home" : "message.orbitwright.bot_stay", getDisplayName()).withColor(0x9FE8FF), true);
		return ActionResult.CONSUME;
	}

	public ItemStack pack() {
		ItemStack s = new ItemStack(ModItems.WORKSHOP_BOT);
		s.set(ModComponents.ENERGY, battery);
		if (hasCustomName()) s.set(DataComponentTypes.CUSTOM_NAME, getCustomName());
		return s;
	}

	@Override
	public ItemStack getPickBlockStack() {
		return new ItemStack(ModItems.WORKSHOP_BOT);
	}

	@Override
	protected Text getDefaultName() {
		return Text.translatable("entity.orbitwright.workshop_bot");
	}

	/** Nothing breaks it, but it takes a slap to heart. */
	@Override
	public boolean damage(DamageSource source, float amount) {
		if (getWorld().isClient || isRemoved()) return false;
		if (source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			if (source.isOf(net.minecraft.entity.damage.DamageTypes.OUT_OF_WORLD)) return false;
			discard();                                                            // /kill
			return true;
		}
		if (source.getAttacker() == null || mute > 0) return false;
		mute = 50;
		sulk = 34;
		sound(ModSounds.BOT_SAD, .8f, 1);
		getWorld().sendEntityStatus(this, SAD);
		return false;
	}

	@Override
	public void remove(RemovalReason reason) {
		if (reason.shouldDestroy() && getWorld() instanceof ServerWorld w) Bots.get(w.getServer()).remove(uuid);
		super.remove(reason);
	}

	@Override
	public void handleStatus(byte status) {
		switch (status) {
			case PROUD -> proudAt = age;
			case SAD -> sadAt = age;
			case CURIOUS -> curiousAt = age;
			default -> super.handleStatus(status);
		}
	}

	@Override
	public void tick() {
		super.tick();
		if (!getWorld().isClient) return;
		double by = Math.hypot(getX() - prevX, getZ() - prevZ);
		if (by > .03 && age % 7 == 0) getWorld().playSound(getX(), getY(), getZ(), ModSounds.BOT_MOVE, SoundCategory.NEUTRAL, .22f, .85f + (float) Math.min(.4, by * 1.4), false);
	}

	// ------------------------------------------------------------------ not an animal

	@Override
	public boolean cannotDespawn() {
		return true;
	}

	@Override
	public boolean canImmediatelyDespawn(double distance) {
		return false;
	}

	@Override
	protected boolean isDisallowedInPeaceful() {
		return false;
	}

	@Override
	public boolean canBeLeashed() {
		return false;
	}

	@Override
	public boolean canHaveStatusEffect(StatusEffectInstance effect) {
		return false;
	}

	@Override
	public boolean isPushedByFluids() {
		return false;
	}

	@Override
	public boolean canFreeze() {
		return false;
	}

	@Override
	public boolean isPushable() {
		return job() != Job.DOCKED;
	}

	@Override
	protected boolean canStartRiding(Entity entity) {
		return false;
	}

	@Override
	public boolean handleFallDamage(float distance, float multiplier, DamageSource source) {
		return false;
	}

	@Override
	protected void playStepSound(BlockPos pos, net.minecraft.block.BlockState state) { }

	@Nullable
	@Override
	protected SoundEvent getAmbientSound() {
		return null;
	}

	@Override
	public int getMaxHeadRotation() {
		return 1;
	}

	// ------------------------------------------------------------------ saving

	@Override
	public void writeCustomDataToNbt(NbtCompound nbt) {
		super.writeCustomDataToNbt(nbt);
		owner().ifPresent(o -> nbt.putUuid("owner", o));
		nbt.putString("owner_name", ownerName);
		nbt.putInt("battery", battery);
		nbt.putBoolean("follow", follows());
		nbt.putBoolean("homeward", homeward);
		if (dock != null) GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, dock).ifSuccess(e -> nbt.put("dock", e));
	}

	@Override
	public void readCustomDataFromNbt(NbtCompound nbt) {
		super.readCustomDataFromNbt(nbt);
		dataTracker.set(OWNER, nbt.containsUuid("owner") ? Optional.of(nbt.getUuid("owner")) : Optional.empty());
		ownerName = nbt.getString("owner_name");
		battery = nbt.contains("battery") ? MathHelper.clamp(nbt.getInt("battery"), 0, BATTERY) : BATTERY;
		dataTracker.set(FOLLOW, !nbt.contains("follow") || nbt.getBoolean("follow"));
		homeward = nbt.getBoolean("homeward");
		dock = GlobalPos.CODEC.parse(NbtOps.INSTANCE, nbt.get("dock")).result().orElse(null);
		show();
	}

	/** Used by JIM: how it is doing. */
	public boolean needsNothing(ServerPlayerEntity p) {
		return Jim.integrity(SuitLoadout.of(p).pieces()) >= 100 && SuitLoadout.of(p).pieces().stream().noneMatch(ItemStack::isDamaged);
	}
}
