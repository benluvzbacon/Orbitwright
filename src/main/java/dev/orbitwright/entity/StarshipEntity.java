package dev.orbitwright.entity;

import dev.orbitwright.cinema.Deployments;
import dev.orbitwright.config.OwConfig;
import dev.orbitwright.registry.ModEntities;
import dev.orbitwright.registry.ModItems;
import dev.orbitwright.registry.ModParticles;
import dev.orbitwright.registry.ModSounds;
import dev.orbitwright.space.Space;
import dev.orbitwright.space.Voyage;
import dev.orbitwright.suit.SuitLoadout;
import dev.orbitwright.suit.SuitManager;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ChunkTicketType;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.TeleportTarget;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * The Peregrine starfighter. Whoever sits in front flies it: their own game moves it, like a boat, and the server follows. Without a pilot
 * it holds its place in space and comes down by itself everywhere else.
 */
public class StarshipEntity extends Entity {
	/** Point the ship turns around, above the ground. */
	public static final double PIVOT = 1.9;
	/** Hips of the crew in the axes of the ship: x = left, z = nose. The first one flies. */
	private static final Vec3d[] SEATS = {new Vec3d(0, 1.66, 34 / 16.0), new Vec3d(10 / 16.0, 1.66, 10 / 16.0), new Vec3d(-10 / 16.0, 1.66, 10 / 16.0), new Vec3d(10 / 16.0, 1.66, -12 / 16.0), new Vec3d(-10 / 16.0, 1.66, -12 / 16.0)};
	/** Muzzle of the left gun. */
	private static final Vec3d GUN = new Vec3d(57.8 / 16, 23 / 16.0, 76 / 16.0);
	/** How far the wings turn back in a dive. */
	public static final float SWEEP = .62f;
	private static final TrackedData<Boolean> BOOST = DataTracker.registerData(StarshipEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
	private static final ChunkTicketType<ChunkPos> AHEAD = ChunkTicketType.create("orbitwright_ship", Comparator.comparingLong(ChunkPos::toLong), 40);
	/** Flies the ship on the computer of its pilot. */
	public static Consumer<StarshipEntity> helm = s -> { };
	/** How far one may look round in a seat. */
	private static final float VIEW = 115;

	@Nullable private UUID owner;
	private int wear, lerp, aloft;
	private boolean released, firing;
	private int loading, shots;
	/** Counts as a player for the lists of what is loaded. */
	private boolean held;
	private double toX, toY, toZ;
	private float toYaw, toPitch;
	private Vec3d last;

	/** Client: how the machine looks at the moment. {@code tilt} 1 = engines downwards, {@code gear} 1 = down, {@code hatch} 1 = open. */
	public float roll, prevRoll, tilt = 1, prevTilt = 1, gear = 1, prevGear = 1, hatch, prevHatch, thrust, prevThrust, spool, prevSpool;
	/** Client: {@code fold} 1 = wings up, {@code sweep} 1 = wings back, {@code flash} = how long ago a gun fired, left and right. */
	public float fold = 1, prevFold = 1, sweep, prevSweep;
	public final float[] flash = new float[2], prevFlash = new float[2];
	/** Client: rates of turn the pilot's side keeps between ticks. */
	public float turnYaw, turnPitch;
	/** Client: path of the engines and of the wing tips for their trails, newest first. */
	public final Vec3d[][] wake = new Vec3d[4][26];

	public StarshipEntity(EntityType<? extends StarshipEntity> type, World world) {
		super(type, world);
		ignoreCameraFrustum = true;
		intersectionChecked = true;
	}

	public StarshipEntity(ServerWorld world, Vec3d at, float yaw, @Nullable PlayerEntity owner) {
		this(ModEntities.STARSHIP, world);
		refreshPositionAndAngles(at.x, at.y, at.z, yaw, 0);
		this.owner = owner == null ? null : owner.getUuid();
	}

	/** The ship somebody sits in, or null. */
	@Nullable
	public static StarshipEntity of(@Nullable Entity e) {
		return e != null && e.getVehicle() instanceof StarshipEntity s ? s : null;
	}

	@Nullable
	public PlayerEntity pilot() {
		return getFirstPassenger() instanceof PlayerEntity p ? p : null;
	}

	@Nullable
	public UUID owner() {
		return owner;
	}

	public boolean boosting() {
		return dataTracker.get(BOOST);
	}

	public void boost(boolean on) {
		if (on && !boosting() && pilot() != null) sound(ModSounds.SHIP_BOOST, 2.2f, 1);
		dataTracker.set(BOOST, on);
	}

	/** The pilot pulls or lets go of the trigger. */
	public void trigger(boolean on) {
		firing = on;
	}

	/** Real movement per tick. */
	public double speed() {
		return getWorld().isClient ? Math.sqrt(squaredDistanceTo(prevX, prevY, prevZ)) : getVelocity().length();
	}

	/** Something under the landing gear, or water. */
	public boolean landed() {
		return !noClip && (afloat() || !getWorld().isSpaceEmpty(this, getBoundingBox().offset(0, -.14, 0)));
	}

	/** On the water, not under it. */
	public boolean afloat() {
		return isTouchingWater() && !isSubmergedIn(FluidTags.WATER);
	}

	/** Free height below the ship, at most {@code max}. */
	public double height(double max) {
		HitResult hit = getWorld().raycast(new RaycastContext(getPos().add(0, .2, 0), getPos().add(0, -max, 0), RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.ANY, this));
		return hit.getType() == HitResult.Type.MISS ? max : Math.max(0, getY() - hit.getPos().y);
	}

	/** From standing level with the same heading to how it lies in the air now. */
	public Quaternionf lie(float delta) {
		float yaw = getYaw(delta) * MathHelper.RADIANS_PER_DEGREE;
		return attitude(delta).rotateY(yaw);
	}

	public Quaternionf attitude(float delta) {
		return new Quaternionf().rotateY(-getYaw(delta) * MathHelper.RADIANS_PER_DEGREE).rotateX(getPitch(delta) * MathHelper.RADIANS_PER_DEGREE).rotateZ(MathHelper.lerp(delta, prevRoll, roll) * MathHelper.RADIANS_PER_DEGREE);
	}

	// ------------------------------------------------------------------ movement

	@Override
	public void tick() {
		super.tick();
		if (last == null) last = getPos();
		noClip = getWorld().getRegistryKey() == Voyage.DEEP;
		if (isLogicalSideForUpdatingMovement()) {
			lerp = 0;
			updateTrackedPosition(getX(), getY(), getZ());
			if (getWorld().isClient) helm.accept(this);
			else drift();
		} else if (getWorld().isClient) {
			if (lerp > 0) lerpPosAndRotation(lerp--, toX, toY, toZ, toYaw, toPitch);
			else setPitch(getPitch() * .9f);
		} else setVelocity(getPos().subtract(last));
		boolean crew = hasPassenger(e -> e instanceof PlayerEntity);
		if (crew != held && (getWorld() instanceof ServerWorld w ? w.shouldTickEntity(getBlockPos())
			: getWorld().getChunkManager().isChunkLoaded(getBlockX() >> 4, getBlockZ() >> 4))) held = crew;      // only where it makes no difference at this moment
		if (getWorld() instanceof ServerWorld w) serve(w);
		else look();
		last = getPos();
	}

	/** Nobody at the controls. */
	private void drift() {
		Space.Zone zone = Space.zone(this);
		Vec3d v = getVelocity();
		if (zone == Space.Zone.DEEP && hasPassengers()) {                       // passengers alone are not left out there
			double s = Voyage.progress(getPos());
			v = v.lerp(Voyage.heading(s).multiply(s > .6 ? 3 : -3).subtract(getPos().subtract(Voyage.point(s)).multiply(.01)), .06);
		} else if (zone == Space.Zone.DEEP || zone == Space.Zone.ORBIT) v = v.multiply(.9);
		else if (isTouchingWater()) v = new Vec3d(v.x * .8, isSubmergedIn(FluidTags.WATER) ? .12 : 0, v.z * .8);
		else if (landed()) v = new Vec3d(0, -.04, 0);
		else {
			double sink = .07 + height(48) * .032;
			v = new Vec3d(v.x * .93, v.y + MathHelper.clamp(-sink - v.y, -.07, .12), v.z * .93);
		}
		boost(false);
		if (v.lengthSquared() < 1e-7) v = Vec3d.ZERO;
		setVelocity(v);
		if (v != Vec3d.ZERO) move(MovementType.SELF, v);
		setPitch(getPitch() * .92f);
	}

	private void serve(ServerWorld w) {
		if (wear > 0 && age % 2 == 0) wear--;
		PlayerEntity pilot = pilot();
		boolean down = landed();
		if (down && aloft > 25) sound(ModSounds.SHIP_LAND, 1.5f, 1);
		aloft = down ? 0 : aloft + 1;
		// whoever holds sneak to come down must let go before it means climbing out
		released = down && (released || pilot == null || !pilot.isSneaking());
		if (pilot == null && boosting()) dataTracker.set(BOOST, false);
		if (pilot == null) firing = false;
		if (loading > 0) loading--;
		else if (firing && pilot != null) shoot(w, pilot);
		for (Entity e : getPassengerList()) {
			e.fallDistance = 0;
			if (e.getAir() < e.getMaxAir()) e.setAir(e.getMaxAir());
		}
		// the land ahead is made before the land on the other side
		double fast = getVelocity().horizontalLength();
		if (fast > .8 && age % 5 == 0 && w.getRegistryKey() != Voyage.DEEP) for (int i = 40; i <= 100; i += 60) {
			ChunkPos c = new ChunkPos(MathHelper.floor(getX() + getVelocity().x / fast * i) >> 4, MathHelper.floor(getZ() + getVelocity().z / fast * i) >> 4);
			w.getChunkManager().addTicket(AHEAD, c, 2, c);
		}
		if (getY() < w.getBottomY() - 80) setPosition(getX(), w.getBottomY() - 80, getZ());       // never lost in the void
	}

	/** The long guns take turns and meet where the pilot looks, as far as they can be turned. */
	private void shoot(ServerWorld w, PlayerEntity pilot) {
		loading = 1;
		if (pilot instanceof net.minecraft.server.network.ServerPlayerEntity p) dev.orbitwright.quest.QuestEngine.happened(p, "ship_fire");
		boolean left = shots++ % 2 == 0;
		Vec3d move = getVelocity().length() < 6 ? getVelocity() : getVelocity().normalize().multiply(6);       // the pilot is already a little further than the server knows
		Vec3d muzzle = point(1, left ? GUN.x : -GUN.x, GUN.y, GUN.z).add(move.multiply(1.6)), nose = Vec3d.fromPolar(getPitch(), getYaw()), eye = pilot.getEyePos(), look = pilot.getRotationVector();
		if (look.dotProduct(nose) < .82) look = nose;
		HitResult seen = w.raycast(new RaycastContext(eye, eye.add(look.multiply(180)), RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, this));
		double far = Math.max(12, seen.getPos().distanceTo(eye));
		net.minecraft.util.hit.EntityHitResult hit = net.minecraft.entity.projectile.ProjectileUtil.raycast(this, eye, eye.add(look.multiply(far)), new Box(eye, eye.add(look.multiply(far))).expand(2),
			e -> !e.isSpectator() && e.canHit() && !isConnectedThroughVehicle(e) && !(e instanceof PulsarBoltEntity), far * far);
		if (hit != null) far = Math.max(12, hit.getPos().distanceTo(eye));
		Vec3d dir = eye.add(look.multiply(far)).subtract(muzzle).normalize();
		w.spawnEntity(PulsarBoltEntity.cannon(w, pilot, muzzle, dir.multiply(6.5 + MathHelper.clamp(getVelocity().dotProduct(dir), 0, w.getRegistryKey() == Voyage.DEEP ? 10.5 : 5.3)), (float) (9 * dev.orbitwright.config.OwConfig.get().pulsarDamage)));
		w.sendEntityStatus(this, left ? (byte) 61 : (byte) 62);
		w.playSound(null, muzzle.x, muzzle.y, muzzle.z, ModSounds.SHIP_CANNON, SoundCategory.PLAYERS, 1.5f, .96f + .08f * random.nextFloat());
	}

	@Override
	public void handleStatus(byte status) {
		if (status == 61 || status == 62) flash[status - 61] = 1;
		else super.handleStatus(status);
	}

	/** Client: everything about the machine that follows from how it moves. */
	private void look() {
		prevRoll = roll;
		prevTilt = tilt;
		prevGear = gear;
		prevHatch = hatch;
		prevThrust = thrust;
		prevSpool = spool;
		prevFold = fold;
		prevSweep = sweep;
		for (int i = 0; i < 2; i++) {
			prevFlash[i] = flash[i];
			flash[i] = Math.max(0, flash[i] - .3f);
		}
		Space.Zone zone = Space.zone(this);
		boolean loose = zone == Space.Zone.DEEP || zone == Space.Zone.ORBIT, manned = hasPassengers(), down = !loose && landed();
		Vec3d v = new Vec3d(getX() - prevX, getY() - prevY, getZ() - prevZ), nose = Vec3d.fromPolar(getPitch(), getYaw());
		double ahead = v.dotProduct(nose), speed = v.length();
		float swing = MathHelper.wrapDegrees(getYaw() - prevYaw), slide = (float) v.dotProduct(new Vec3d(MathHelper.cos(getYaw() * MathHelper.RADIANS_PER_DEGREE), 0, MathHelper.sin(getYaw() * MathHelper.RADIANS_PER_DEGREE)));
		float bank = down ? 0 : MathHelper.clamp(swing * (4.5f + 4 * (float) Math.min(1, speed)) - slide * 16, -46, 46);
		roll += (bank - roll) * .14f;
		float forward = loose ? 1 : (float) MathHelper.clamp((ahead - .25) / .75, 0, 1);
		tilt += ((down ? 1 : 1 - forward) - tilt) * .12f;
		double h = loose ? 99 : height(11);
		gear = MathHelper.clamp(gear + (down || h < 10 && speed < .8 ? .07f : -.05f), 0, 1);
		boolean parked = down && !(manned && spool > .8f && thrust > .3f);
		if (parked && fold == 0 || !parked && fold == 1) getWorld().playSound(getX(), getY() + 1.5, getZ(), ModSounds.SHIP_HATCH, SoundCategory.PLAYERS, .55f, parked ? .72f : .8f, false);
		fold = MathHelper.clamp(fold + (parked ? .035f : -.035f), 0, 1);
		sweep = MathHelper.clamp(sweep + (boosting() && ahead > .9 ? .045f : -.05f), 0, 1);
		boolean open = down && !manned && getWorld().getClosestPlayer(getX(), getY() + 1, getZ(), 7.5, false) != null;
		if (open && hatch == 0 || !open && hatch == 1) getWorld().playSound(getX(), getY() + 2, getZ(), ModSounds.SHIP_HATCH, SoundCategory.PLAYERS, .7f, open ? 1 : .92f, false);
		hatch = MathHelper.clamp(hatch + (open ? .05f : -.06f), 0, 1);
		if (manned && spool == 0) getWorld().playSound(getX(), getY() + 1.5, getZ(), ModSounds.SHIP_IGNITE, SoundCategory.PLAYERS, 1.1f, 1, false);
		spool = MathHelper.clamp(spool + (manned || !down && !loose ? .035f : -.03f), 0, 1);
		float power = down ? .10f : boosting() ? 1.15f : loose && speed < .05 ? .12f : .42f + (float) Math.min(.4, speed * .22);
		thrust += (power * spool - thrust) * .16f;
		for (int i = 0; i < 4; i++) {
			System.arraycopy(wake[i], 0, wake[i], 1, wake[i].length - 1);
			wake[i][0] = trailing(1, i);
		}
	}

	/** Where a trail begins: behind the left and the right engine, at the left and the right tip of the wings. */
	public Vec3d trailing(float delta, int i) {
		double side = i % 2 == 0 ? 1 : -1;
		if (i < 2) return point(delta, side * 27 / 16, 37 / 16.0, -94 / 16.0);
		double a = SWEEP * MathHelper.lerp(delta, prevSweep, sweep), x = 50, z = -28;
		return point(delta, side * (62 + Math.cos(a) * x + Math.sin(a) * z) / 16, 22.6 / 16, (-20 - Math.sin(a) * x + Math.cos(a) * z) / 16);
	}

	/** A place on the ship, given like the seats, where it is in the world. */
	public Vec3d point(float delta, double x, double y, double z) {
		org.joml.Vector3f p = attitude(delta).transform(new org.joml.Vector3f((float) x, (float) (y - PIVOT), (float) z));
		return getLerpedPos(delta).add(p.x, p.y + PIVOT, p.z);
	}

	@Override
	public void updateTrackedPositionAndAngles(double x, double y, double z, float yaw, float pitch, int steps) {
		toX = x;
		toY = y;
		toZ = z;
		toYaw = yaw;
		toPitch = pitch;
		lerp = 3;
	}

	/** What the pilot's side does is newer than what the server heard of it. */
	@Override
	public void setVelocityClient(double x, double y, double z) {
		if (!isLogicalSideForUpdatingMovement()) super.setVelocityClient(x, y, z);
	}

	@Override
	protected double getGravity() {
		return 0;
	}

	/**
	 * Takes the ship and everybody in it to another place, in this world or in the next.
	 *
	 * @return the ship that is there now
	 */
	public StarshipEntity travel(ServerWorld to, Vec3d at, Vec3d speed, float yaw, float pitch) {
		List<Entity> crew = List.copyOf(getPassengerList());
		boolean boost = boosting();
		removeAllPassengers();
		StarshipEntity ship = this;
		if (to != getWorld()) {
			ship = ModEntities.STARSHIP.create(to);
			if (ship == null) return this;
			ship.copyFrom(this);
			ship.held = crew.stream().anyMatch(e -> e instanceof PlayerEntity);
			removeFromDimension();
		}
		ship.refreshPositionAndAngles(at.x, at.y, at.z, yaw, pitch);
		ship.setVelocity(speed);
		ship.last = at;
		for (Entity e : crew) e.teleportTo(new TeleportTarget(to, at.add(0, 1, 0), Vec3d.ZERO, e.getYaw(), e.getPitch(), TeleportTarget.NO_OP));
		if (ship != this) to.onDimensionChanged(ship);
		for (Entity e : crew) if (!e.isRemoved()) e.startRiding(ship, true);
		// within one world their games notice nothing of having been out of it: the pilot's must be told
		if (ship == this) for (Entity e : crew) if (e instanceof ServerPlayerEntity p) p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.VehicleMoveS2CPacket(this));
		ship.dataTracker.set(BOOST, boost);
		return ship;
	}

	// ------------------------------------------------------------------ crew

	@Override
	public ActionResult interact(PlayerEntity player, Hand hand) {
		if (player.shouldCancelInteraction() || player.hasVehicle()) return ActionResult.PASS;
		if (player instanceof ServerPlayerEntity p) {
			String no = getPassengerList().size() >= SEATS.length ? "ship_full" : Deployments.busy(p) ? "ship_busy" : heavy(p) ? "ship_heavy" : null;
			if (no != null) {
				p.sendMessage(Text.translatable("message.orbitwright." + no), true);
				return ActionResult.FAIL;
			}
			SuitManager.stopFlight(p);
			p.setYaw(getYaw());
			p.setPitch(6);
			if (p.startRiding(this)) sound(ModSounds.SHIP_HATCH, .9f, .95f);
		}
		return ActionResult.success(getWorld().isClient);
	}

	private static boolean heavy(PlayerEntity p) {
		SuitLoadout l = SuitLoadout.of(p);
		for (SuitSlot s : SuitSlot.VALUES) if (l.type(s) == SuitType.MK_44) return true;
		return false;
	}

	@Override
	protected boolean canAddPassenger(Entity passenger) {
		return getPassengerList().size() < SEATS.length;
	}

	@Nullable
	@Override
	public LivingEntity getControllingPassenger() {
		return pilot();
	}

	/** Sneaking means "down" as long as the ship is in the air. */
	public boolean lets(PlayerEntity p) {
		return landed() && (p != pilot() || released);
	}

	/**
	 * The game lets go of everything but players where the land is not loaded yet. A fast ship gets there before the land does, and its
	 * crew would drop out of it: with somebody aboard it is kept like a player.
	 */
	@Override
	public boolean isPlayer() {
		return held;
	}

	/** Out of a flying ship. */
	public void eject(PlayerEntity p) {
		if (p.getVehicle() != this) return;
		p.stopRiding();
		sound(ModSounds.SHIP_HATCH, 1, 1.2f);
	}

	@Override
	protected Vec3d getPassengerAttachmentPos(Entity passenger, EntityDimensions dimensions, float scale) {
		return SEATS[Math.clamp(getPassengerList().indexOf(passenger), 0, SEATS.length - 1)].rotateY(-getYaw() * MathHelper.RADIANS_PER_DEGREE);
	}

	@Override
	protected void updatePassengerPosition(Entity passenger, PositionUpdater updater) {
		super.updatePassengerPosition(passenger, updater);
		if (!(passenger instanceof LivingEntity e)) return;
		// passengers turn with the ship; the pilot's view leads it
		if (passenger != pilot()) e.setYaw(e.getYaw() + MathHelper.wrapDegrees(getYaw() - prevYaw));
		float off = MathHelper.wrapDegrees(e.getYaw() - getYaw()), in = MathHelper.clamp(off, -VIEW, VIEW) - off;
		e.prevYaw += in;
		e.setYaw(e.getYaw() + in);
		e.setBodyYaw(getYaw());
		e.setHeadYaw(getYaw() + MathHelper.clamp(off, -80, 80));
	}

	@Override
	public Vec3d updatePassengerForDismount(LivingEntity e) {
		if (landed()) for (double[] o : new double[][]{{2.3, 4.3}, {-2.3, 4.3}, {0, 8.2}, {4.9, 0}, {-4.9, 0}, {3.4, -5.6}, {-3.4, -5.6}, {0, -7.6}}) {
			Vec3d side = new Vec3d(o[0], 0, o[1]).rotateY(-getYaw() * MathHelper.RADIANS_PER_DEGREE).add(getPos());
			for (double y = 1.5; y >= -3; y -= .25) {
				Box room = e.getDimensions(net.minecraft.entity.EntityPose.STANDING).getBoxAt(side.x, side.y + y, side.z);
				if (getWorld().isSpaceEmpty(e, room) && !getWorld().isSpaceEmpty(e, room.offset(0, -.26, 0))) return new Vec3d(side.x, side.y + y, side.z);
			}
		}
		return getPos().add(0, 3.7, 0);
	}

	// ------------------------------------------------------------------ a thing in the world

	@Override
	public boolean damage(DamageSource source, float amount) {
		if (isRemoved() || !(source.getAttacker() instanceof PlayerEntity p) || source.getSource() != p || hasPassengers()) return false;
		if (!(getWorld() instanceof ServerWorld w)) return true;
		wear += 24;
		sound(ModSounds.RIG_CLAMP, .7f, 1.2f + wear * .003f);
		Vec3d at = p.getEyePos().add(p.getRotationVec(1).multiply(2.2));
		w.spawnParticles(ModParticles.SPARK, at.x, at.y, at.z, 6, .1, .1, .1, .12);
		if (wear < 100 && !p.getAbilities().creativeMode) return true;
		if (!p.getAbilities().creativeMode) dropStack(new ItemStack(ModItems.STARSHIP), 1);
		else if (!p.getInventory().containsAny(s -> s.isOf(ModItems.STARSHIP))) dropStack(new ItemStack(ModItems.STARSHIP), 1);
		discard();
		return true;
	}

	private void sound(SoundEvent s, float volume, float pitch) {
		if (!getWorld().isClient) getWorld().playSoundFromEntity(null, this, s, SoundCategory.PLAYERS, volume, pitch);
	}

	@Override
	public boolean canHit() {
		return !isRemoved();
	}

	/** Nose and wings stick out of the box. */
	@Override
	public float getTargetingMargin() {
		return .8f;
	}

	@Override
	public boolean isCollidable() {
		return true;
	}

	@Override
	public boolean collidesWith(Entity other) {
		return other instanceof StarshipEntity && !isConnectedThroughVehicle(other);
	}

	@Override
	public boolean canUsePortals(boolean allowVehicles) {
		return false;
	}

	@Override
	public boolean shouldRender(double distance) {
		return distance < 640 * 640;
	}

	@Override
	public ItemStack getPickBlockStack() {
		return new ItemStack(ModItems.STARSHIP);
	}

	@Override
	protected void initDataTracker(DataTracker.Builder builder) {
		builder.add(BOOST, false);
	}

	@Override
	protected void readCustomDataFromNbt(NbtCompound nbt) {
		owner = nbt.containsUuid("owner") ? nbt.getUuid("owner") : null;
	}

	@Override
	protected void writeCustomDataToNbt(NbtCompound nbt) {
		if (owner != null) nbt.putUuid("owner", owner);
	}

	/** Height at which the sky ends, for the display. */
	public static double top() {
		return OwConfig.spaceAltitude();
	}
}
