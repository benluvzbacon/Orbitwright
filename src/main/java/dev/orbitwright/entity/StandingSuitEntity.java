package dev.orbitwright.entity;

import dev.orbitwright.cinema.Deployment;
import dev.orbitwright.cinema.Deployments;
import dev.orbitwright.item.SuitPieceItem;
import dev.orbitwright.jim.Jim;
import dev.orbitwright.jim.SuitVault;
import dev.orbitwright.registry.ModEntities;
import dev.orbitwright.registry.ModSounds;
import dev.orbitwright.suit.SuitLoadout;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
import dev.orbitwright.suit.SuitWear;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.GlobalPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * A suit whose wearer has stepped out. It stands where it was left, keeps its components and its charge, and waits: there is no
 * wearer whose reactor could fill it up and no bay to plug it into, so what it has used stays used.
 */
public class StandingSuitEntity extends Entity {
	/** LEAVING: its components are on their way already, only the show is left */
	public enum Phase { STANDING, LEAVING }

	/** Ticks a departure takes until nothing of it can be seen any more; the engines light after {@link #IGNITE}. */
	public static final int GONE = 64, IGNITE = 10;
	/** While the wearer is still climbing out nobody bumps into it. */
	private static final int SETTLED = 80;

	private static final TrackedData<Integer> PHASE = DataTracker.registerData(StandingSuitEntity.class, TrackedDataHandlerRegistry.INTEGER);
	private static final TrackedData<Long> SINCE = DataTracker.registerData(StandingSuitEntity.class, TrackedDataHandlerRegistry.LONG);
	/** four bits for each slot: 0 nothing, otherwise the suit + 1 */
	private static final TrackedData<Integer> PARTS = DataTracker.registerData(StandingSuitEntity.class, TrackedDataHandlerRegistry.INTEGER);
	private static final TrackedData<Integer> CHARGE = DataTracker.registerData(StandingSuitEntity.class, TrackedDataHandlerRegistry.INTEGER);
	private static final TrackedData<Integer> HULL = DataTracker.registerData(StandingSuitEntity.class, TrackedDataHandlerRegistry.INTEGER);
	private static final TrackedData<Optional<UUID>> OWNER = DataTracker.registerData(StandingSuitEntity.class, TrackedDataHandlerRegistry.OPTIONAL_UUID);

	/** for each slot how damaged it is in percent, and the marks on it */
	private static final TrackedData<NbtCompound> WEAR = DataTracker.registerData(StandingSuitEntity.class, TrackedDataHandlerRegistry.NBT_COMPOUND);

	private List<ItemStack> pieces = List.of();
	private boolean known;
	/** Client only: whatever the renderer wants to remember. */
	@Nullable public Object clientState;

	public StandingSuitEntity(EntityType<? extends StandingSuitEntity> type, World world) {
		super(type, world);
	}

	public StandingSuitEntity(ServerWorld world, PlayerEntity owner, Vec3d at, float yaw, List<ItemStack> pieces) {
		this(ModEntities.STANDING_SUIT, world);
		refreshPositionAndAngles(at.x, at.y, at.z, yaw, 0);
		dataTracker.set(OWNER, Optional.of(owner.getUuid()));
		dataTracker.set(SINCE, world.getTime());
		load(pieces);
	}

	private void load(List<ItemStack> l) {
		List<ItemStack> all = new ArrayList<>(6);
		int parts = 0;
		for (int i = 0; i < 6; i++) {
			ItemStack s = i < l.size() ? l.get(i).copy() : ItemStack.EMPTY;
			all.add(s);
			if (s.getItem() instanceof SuitPieceItem p) parts |= p.suit.ordinal() + 1 << i * 4;
		}
		pieces = List.copyOf(all);
		dataTracker.set(PARTS, parts);
		show();
		calculateDimensions();
	}

	/** Tells the clients how it is doing. */
	private void show() {
		dataTracker.set(CHARGE, Jim.charge(pieces));
		dataTracker.set(HULL, Jim.integrity(pieces));
		NbtCompound wear = new NbtCompound();
		for (int i = 0; i < pieces.size(); i++) if (pieces.get(i).isDamaged()) {
			wear.putFloat("d" + i, SuitWear.level(pieces.get(i)));
			wear.putIntArray("m" + i, SuitWear.marks(pieces.get(i)));
		}
		dataTracker.set(WEAR, wear);
	}

	public float worn(SuitSlot s) {
		return dataTracker.get(WEAR).getFloat("d" + s.ordinal());
	}

	public List<Integer> marks(SuitSlot s) {
		return java.util.Arrays.stream(dataTracker.get(WEAR).getIntArray("m" + s.ordinal())).boxed().toList();
	}

	/** Somebody works on it. @return whether there was something to repair */
	public boolean mend(SuitSlot s, int points) {
		if (phase() != Phase.STANDING || pieces.size() <= s.ordinal() || !SuitWear.mend(pieces.get(s.ordinal()), points)) return false;
		show();
		if (getWorld() instanceof ServerWorld w) register(w);
		return true;
	}

	// ------------------------------------------------------------------ what it is

	public Phase phase() {
		return Phase.values()[dataTracker.get(PHASE)];
	}

	/** Ticks since it was left, or since it began to leave. */
	public float clock(float delta) {
		return Math.max(0, getWorld().getTime() - dataTracker.get(SINCE)) + delta;
	}

	@Nullable
	public SuitType type(SuitSlot s) {
		int n = dataTracker.get(PARTS) >> s.ordinal() * 4 & 15;
		return n == 0 || n > SuitType.values().length ? null : SuitType.values()[n - 1];
	}

	public SuitType suit() {
		SuitType t = type(SuitSlot.CHEST);
		return t == null ? SuitType.MK_3 : t;
	}

	public boolean heavy() {
		return suit() == SuitType.MK_44;
	}

	/** Reactor charge in percent, as it was when the suit was left. */
	public int charge() {
		return dataTracker.get(CHARGE);
	}

	public int integrity() {
		return dataTracker.get(HULL);
	}

	public boolean belongsTo(PlayerEntity p) {
		return dataTracker.get(OWNER).filter(p.getUuid()::equals).isPresent();
	}

	public Optional<UUID> owner() {
		return dataTracker.get(OWNER);
	}

	public List<ItemStack> pieces() {
		return pieces;
	}

	@Nullable
	public String customName() {
		return pieces.isEmpty() || !pieces.get(1).contains(DataComponentTypes.CUSTOM_NAME) ? null : pieces.get(1).getName().getString();
	}

	@Override
	protected void initDataTracker(DataTracker.Builder builder) {
		builder.add(PHASE, 0);
		builder.add(SINCE, 0L);
		builder.add(PARTS, 0);
		builder.add(CHARGE, 0);
		builder.add(HULL, 100);
		builder.add(WEAR, new NbtCompound());
		builder.add(OWNER, Optional.empty());
	}

	@Override
	public void onTrackedDataSet(TrackedData<?> data) {
		super.onTrackedDataSet(data);
		if (PARTS.equals(data)) calculateDimensions();
	}

	@Override
	public EntityDimensions getDimensions(EntityPose pose) {
		return heavy() ? EntityDimensions.fixed(1.9f, 3.5f) : super.getDimensions(pose);
	}

	// ------------------------------------------------------------------ standing around

	@Override
	public void tick() {
		super.tick();
		if (phase() == Phase.LEAVING) {
			if (getWorld().isClient) return;
			int t = (int) clock(0);
			if (t == 1) sound(ModSounds.POWER_UP, .7f, 1.15f);
			if (t == IGNITE) sound(ModSounds.THRUSTER_START, 1.2f, heavy() ? .7f : 1f);
			if (t == IGNITE + 9 && heavy()) sound(ModSounds.POD_LAUNCH, 1.4f, 1.3f);
			if (t > GONE) discard();
			return;
		}
		// it falls when the ground is taken away, and it does not drift
		if (!hasNoGravity()) setVelocity(0, isOnGround() ? -.04 : Math.max(-2, (getVelocity().y - .06) * .98), 0);
		boolean falling = !isOnGround() && getVelocity().y < -.45;
		if (!isOnGround() || age % 10 == 0 || falling) move(MovementType.SELF, getVelocity());
		if (!(getWorld() instanceof ServerWorld w)) return;
		if (falling && isOnGround()) sound(ModSounds.HEAVY_STEP, 1.2f, heavy() ? .7f : 1f);
		if (getY() < w.getBottomY() + 1 && !hasNoGravity()) {                    // hovers above the void instead of being lost
			setPosition(getX(), w.getBottomY() + 1, getZ());
			setVelocity(Vec3d.ZERO);
			setNoGravity(true);
		}
		if (!known || age % 100 == 0) register(w);
	}

	private void register(ServerWorld w) {
		known = true;
		SuitVault.get(w.getServer()).put(uuid, new SuitVault.Standing(uuid, GlobalPos.create(w.getRegistryKey(), getBlockPos()), dataTracker.get(OWNER), suit(), charge(), integrity(), customName() == null ? "" : customName()));
	}

	private void sound(SoundEvent s, float volume, float pitch) {
		getWorld().playSound(null, getX(), getY() + 1, getZ(), s, SoundCategory.PLAYERS, volume, pitch);
	}

	@Override
	public ActionResult interact(PlayerEntity player, Hand hand) {
		if (phase() != Phase.STANDING || hand != Hand.MAIN_HAND) return ActionResult.PASS;
		if (!(player instanceof ServerPlayerEntity p)) return ActionResult.SUCCESS;
		if (Deployments.busy(p) || clock(0) < 20) return ActionResult.CONSUME;
		if (!belongsTo(p)) say(p, "not_your_suit");
		else if (p.isSneaking()) pack(p);
		else if (!SuitLoadout.of(p).isEmpty()) say(p, "already_suited");
		else enter(p);
		return ActionResult.CONSUME;
	}

	private static void say(ServerPlayerEntity p, String key) {
		p.sendMessage(Text.translatable("message.orbitwright." + key), true);
	}

	public boolean enter(ServerPlayerEntity p) {
		if (pieces.isEmpty() || !Deployments.stepIn(p, this, suit(), pieces)) return false;
		pieces = List.of();                                                  // from here on they belong to the deployment
		discard();
		return true;
	}

	/** Taken apart, into the bag of its owner. */
	private void pack(ServerPlayerEntity p) {
		List<ItemStack> l = pieces;
		pieces = List.of();
		for (ItemStack s : l) if (!s.isEmpty()) p.getInventory().offerOrDrop(s.copy());
		sound(ModSounds.RIG_UNFOLD, 1f, 1.1f);
		sound(ModSounds.EQUIP, .8f, .85f);
		discard();
	}

	/** Hands the components over and flies away. */
	public List<ItemStack> release() {
		List<ItemStack> l = pieces;
		pieces = List.of();
		if (getWorld() instanceof ServerWorld w) SuitVault.get(w.getServer()).remove(uuid);
		dataTracker.set(PHASE, Phase.LEAVING.ordinal());
		dataTracker.set(SINCE, getWorld().getTime());
		return l;
	}

	/** Whatever removes it, its components are never lost. */
	@Override
	public void remove(RemovalReason reason) {
		if (reason.shouldDestroy() && getWorld() instanceof ServerWorld w) {
			SuitVault.get(w.getServer()).remove(uuid);
			List<ItemStack> l = pieces;
			pieces = List.of();
			for (ItemStack s : l) if (!s.isEmpty()) dropStack(s.copy(), .6f);
		}
		super.remove(reason);
	}

	// ------------------------------------------------------------------ in the way

	@Override
	public boolean damage(DamageSource source, float amount) {
		return false;
	}

	@Override
	public boolean canHit() {
		return phase() == Phase.STANDING;
	}

	/** Solid, except for whoever is just climbing out of it. */
	@Override
	public boolean isCollidable() {
		return phase() == Phase.STANDING && clock(0) > SETTLED;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Nullable
	@Override
	public ItemStack getPickBlockStack() {
		return null;
	}

	@Override
	public boolean shouldRender(double distance) {
		return distance < 128 * 128;
	}

	/** Is its owner stepping out of it at this moment? Then it is drawn around them. */
	@Nullable
	public Deployment leaving() {
		if (clock(0) > SETTLED + 20) return null;
		for (PlayerEntity p : getWorld().getPlayers()) {
			Deployment d = Deployment.of(p);
			if (d != null && (d.kind() == Deployment.Kind.STEP_OUT || d.kind() == Deployment.Kind.HEAVY_STAY) && d.anchor().squaredDistanceTo(getPos()) < .3) return d;
		}
		return null;
	}

	// ------------------------------------------------------------------ saving

	@Override
	protected void readCustomDataFromNbt(NbtCompound nbt) {
		dataTracker.set(OWNER, nbt.containsUuid("owner") ? Optional.of(nbt.getUuid("owner")) : Optional.empty());
		load(ItemStack.OPTIONAL_CODEC.listOf().parse(getRegistryManager().getOps(NbtOps.INSTANCE), nbt.get("pieces")).result().orElse(List.of()));
		dataTracker.set(SINCE, nbt.getLong("since"));
		if (pieces.stream().allMatch(ItemStack::isEmpty)) dataTracker.set(PHASE, Phase.LEAVING.ordinal());      // the world was closed while it flew away
	}

	@Override
	protected void writeCustomDataToNbt(NbtCompound nbt) {
		dataTracker.get(OWNER).ifPresent(o -> nbt.putUuid("owner", o));
		ItemStack.OPTIONAL_CODEC.listOf().encodeStart(getRegistryManager().getOps(NbtOps.INSTANCE), pieces).ifSuccess(e -> nbt.put("pieces", e));
		nbt.putLong("since", dataTracker.get(SINCE));
	}
}
