package dev.orbitwright.block.entity;

import dev.orbitwright.block.ArmorBayBlock;
import dev.orbitwright.block.MachineBlock;
import dev.orbitwright.cinema.Deployment;
import dev.orbitwright.cinema.Deployments;
import dev.orbitwright.item.SuitPieceItem;
import dev.orbitwright.jim.Jim;
import dev.orbitwright.jim.SuitVault;
import dev.orbitwright.registry.ModBlockEntities;
import dev.orbitwright.registry.ModComponents;
import dev.orbitwright.registry.ModParticles;
import dev.orbitwright.registry.ModSounds;
import dev.orbitwright.screen.MachineScreenHandlers;
import dev.orbitwright.suit.SuitLoadout;
import dev.orbitwright.suit.SuitManager;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
import net.minecraft.block.BlockState;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.GlobalPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Keeps one suit: charges it, mends it, and lets JIM open the door for it. */
public class ArmorBayBlockEntity extends MachineBlockEntity implements SuitHolder {
	public static final int CAPACITY = 150_000, RATE = 1_200, MEND = 60;
	public static final int WEAR = 0, STORE = 1;
	/** How long the doors are busy when a suit leaves, and when one comes home. */
	public static final int LEAVE = 44, ARRIVE = 46;

	@Nullable private UUID owner;
	private String ownerName = "";
	private boolean working;
	/** World time of the last departure and of the next arrival, and what it was; only for show. */
	private long left = Long.MIN_VALUE / 2, comes = Long.MIN_VALUE / 2;
	private int movingMask;
	@Nullable private SuitType moving;
	private boolean known;

	public ArmorBayBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.ARMOR_BAY, pos, state, 6, CAPACITY);
	}

	// ------------------------------------------------------------------ what is in it

	/** The suit that is stored here: the chest decides, otherwise whatever is there. */
	@Nullable
	public SuitType suit() {
		if (items.get(SuitSlot.CHEST.ordinal()).getItem() instanceof SuitPieceItem c) return c.suit;
		for (ItemStack s : items) if (s.getItem() instanceof SuitPieceItem p) return p.suit;
		return null;
	}

	public int mask() {
		int m = 0;
		for (int i = 0; i < 6; i++) if (!items.get(i).isEmpty()) m |= 1 << i;
		return m;
	}

	/** Reactor charge in percent. */
	public int charge() {
		return Jim.charge(items);
	}

	/** Condition of the worst component in percent. */
	public int integrity() {
		return Jim.integrity(items);
	}

	public boolean working() {
		return working;
	}

	public String ownerName() {
		return ownerName;
	}

	@Nullable
	public UUID owner() {
		return owner;
	}

	public long left() {
		return left;
	}

	public long comes() {
		return comes;
	}

	@Nullable
	public SuitType moving() {
		return moving;
	}

	public int movingMask() {
		return movingMask;
	}

	public GlobalPos place() {
		return GlobalPos.create(world.getRegistryKey(), pos);
	}

	public int signal() {
		return isEmpty() ? 0 : 1 + (charge() * 14) / 100;
	}

	public void claim(ServerPlayerEntity p) {
		owner = p.getUuid();
		ownerName = p.getGameProfile().getName();
		register();
		changed();
	}

	private void register() {
		if (!(world instanceof ServerWorld w)) return;
		known = true;
		ItemStack chest = items.get(SuitSlot.CHEST.ordinal());
		SuitVault.get(w.getServer()).put(place(), new SuitVault.Bay(java.util.Optional.ofNullable(owner), java.util.Optional.ofNullable(pilot()), java.util.Optional.ofNullable(suit()), mask(), charge(), integrity(),
				chest.contains(DataComponentTypes.CUSTOM_NAME) ? chest.getName().getString() : ""));
	}

	@Nullable
	private UUID pilot() {
		for (ItemStack s : items) if (s.contains(ModComponents.OWNER)) return s.get(ModComponents.OWNER);
		return null;
	}

	@Override
	protected void changed() {
		super.changed();
		known = false;
	}

	// ------------------------------------------------------------------ work

	@Override
	protected void serverTick(ServerWorld world) {
		boolean busy = false;
		if (energy > 0) for (ItemStack s : items) {
			if (s.isEmpty()) continue;
			int given = SuitPieceItem.charge(s, Math.min(RATE, energy));
			energy -= given;
			busy |= given > 0;
			if (s.isDamageable() && s.isDamaged() && age % 4 == 0 && energy >= MEND) {
				s.setDamage(Math.max(0, s.getDamage() - Math.max(1, s.getMaxDamage() / 400)));
				energy -= MEND;
				busy = true;
			} else busy |= s.isDamaged() && energy >= MEND;
		}
		if (busy) markDirty();
		if (busy != working) {
			working = busy;
			changed();
		}
		long now = world.getTime();
		if (now == comes) world.playSound(null, pos, ModSounds.RIG_HYDRAULIC, SoundCategory.BLOCKS, .8f, 1.1f);
		if (now == comes + 14) world.playSound(null, pos, ModSounds.THRUSTER_START, SoundCategory.BLOCKS, .8f, 1.15f);
		if (now == comes + 30) {
			world.playSound(null, pos, ModSounds.RIG_CLAMP, SoundCategory.BLOCKS, .9f, 1f);
			world.spawnParticles(ModParticles.STEAM, pos.getX() + .5, pos.getY() + .3, pos.getZ() + .5, 6, .3, .1, .3, .02);
		}
		if (!known && age % 5 == 0 || working && age % 100 == 0) register();
	}

	/** Set by the client: steam from the open door. */
	@Nullable public static java.util.function.BiConsumer<World, ArmorBayBlockEntity> show;

	@Override
	protected void clientTick(World world) {
		if (show != null) show.accept(world, this);
	}

	// ------------------------------------------------------------------ suits come and go

	/** Takes the whole suit out; the doors open for it. */
	public List<ItemStack> release() {
		List<ItemStack> out = new ArrayList<>(6);
		moving = suit();
		movingMask = mask();
		for (int i = 0; i < 6; i++) {
			out.add(items.get(i));
			items.set(i, ItemStack.EMPTY);
		}
		left = world.getTime();
		comes = Long.MIN_VALUE / 2;
		if (world instanceof ServerWorld w) {
			Vec3d f = Vec3d.of(getCachedState().get(MachineBlock.FACING).getVector()), c = Vec3d.ofBottomCenter(pos).add(f.multiply(.5));
			w.playSound(null, pos, ModSounds.RIG_HYDRAULIC, SoundCategory.BLOCKS, .9f, 1.25f);
			w.playSound(null, pos, ModSounds.THRUSTER_START, SoundCategory.BLOCKS, 1f, 1f);
			w.spawnParticles(ModParticles.STEAM, c.x, c.y + .3, c.z, 12, .3, .15, .3, .03);
		}
		changed();
		register();                                                           // nobody may be near, and then this bay does not tick
		return out;
	}

	/** Puts a whole suit in. @param delay ticks until it is seen to arrive */
	public void store(List<ItemStack> suit, int delay) {
		for (int i = 0; i < 6; i++) items.set(i, i < suit.size() ? suit.get(i).copy() : ItemStack.EMPTY);
		moving = suit();
		movingMask = mask();
		comes = world.getTime() + Math.max(1, delay);
		left = Long.MIN_VALUE / 2;
		changed();
		register();
	}

	/** A call that was called off: as if nothing had happened. */
	public boolean putBack(List<ItemStack> suit) {
		if (!isEmpty()) return false;
		store(suit, 1);
		return true;
	}

	public void use(ServerPlayerEntity p) {
		if (p.isSneaking() || SuitLoadout.of(p).isEmpty() && isEmpty() || !SuitLoadout.of(p).isEmpty() && !isEmpty()) {
			p.openHandledScreen(this);
			return;
		}
		onButton(p, isEmpty() ? STORE : WEAR);
	}

	@Override
	public boolean onButton(ServerPlayerEntity p, int id) {
		if (Deployments.busy(p)) return false;
		SuitLoadout worn = SuitLoadout.of(p);
		if (id == WEAR) {
			SuitType suit = suit();
			if (suit == null || !worn.isEmpty() || !Deployments.canStart(p)) return false;
			List<ItemStack> pieces = release();
			if (Deployments.call(p, suit, pieces, pos, Deployment.Kind.PREHENSILE)) Jim.from(p, place());
			else store(pieces, 1);
			return true;
		}
		if (id == STORE) {
			if (worn.isEmpty() || !isEmpty()) return false;
			return Jim.sendBack(p, this) == null;
		}
		return false;
	}

	/** The Mammoth does not fit through the door. */
	public static boolean fits(SuitType t) {
		return t != SuitType.MK_44;
	}

	// ------------------------------------------------------------------ holder

	@Override
	public BlockPos holderPos() {
		return pos;
	}

	@Override
	public ItemStack heldPiece(SuitSlot slot) {
		return items.get(slot.ordinal());
	}

	@Override
	public void takePiece(SuitSlot slot) {
		items.set(slot.ordinal(), ItemStack.EMPTY);
		changed();
	}

	@Override
	public boolean putPiece(SuitSlot slot, ItemStack stack) {
		if (!items.get(slot.ordinal()).isEmpty() || !isValid(slot.ordinal(), stack)) return false;
		items.set(slot.ordinal(), stack);
		changed();
		return true;
	}

	@Override
	public boolean acceptsPieces() {
		return isEmpty();
	}

	@Override
	public Vec3d piecePos(SuitSlot slot) {
		Direction right = getCachedState().get(MachineBlock.FACING).rotateYCounterclockwise();
		double side = switch (slot) {
			case LEFT_ARM -> .36;
			case RIGHT_ARM -> -.36;
			case LEFT_LEG -> .13;
			case RIGHT_LEG -> -.13;
			default -> 0;
		};
		return Vec3d.ofBottomCenter(pos).add(Vec3d.of(right.getVector()).multiply(side)).add(0, slot == SuitSlot.HELMET ? 1.95 : slot.isLeg() ? .65 : 1.35, 0);
	}

	/** All components of one suit; the first one decides which. */
	@Override
	public boolean isValid(int slot, ItemStack stack) {
		return stack.getItem() instanceof SuitPieceItem p && p.slot.ordinal() == slot && fits(p.suit) && (suit() == null || suit() == p.suit);
	}

	@Override
	public int getMaxCountPerStack() {
		return 1;
	}

	/** Bays that stand next to each other share their light and their floor. */
	public static boolean joins(BlockState a, BlockState b) {
		return b.getBlock() instanceof ArmorBayBlock && b.get(ArmorBayBlock.PART).equals(a.get(ArmorBayBlock.PART)) && b.get(MachineBlock.FACING) == a.get(MachineBlock.FACING);
	}

	// ------------------------------------------------------------------ saving

	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		super.writeNbt(nbt, lookup);
		if (owner != null) nbt.putUuid("owner", owner);
		nbt.putString("owner_name", ownerName);
		nbt.putBoolean("working", working);
		nbt.putLong("left", left);
		nbt.putLong("comes", comes);
		nbt.putInt("moving_mask", movingMask);
		if (moving != null) nbt.putString("moving", moving.key);
	}

	@Override
	protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		super.readNbt(nbt, lookup);
		owner = nbt.containsUuid("owner") ? nbt.getUuid("owner") : null;
		ownerName = nbt.getString("owner_name");
		working = nbt.getBoolean("working");
		left = nbt.getLong("left");
		comes = nbt.getLong("comes");
		movingMask = nbt.getInt("moving_mask");
		moving = SuitType.byKey(nbt.getString("moving"));
	}

	@Nullable
	@Override
	public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) {
		return new MachineScreenHandlers.ArmorBay(syncId, inv, this);
	}
}
