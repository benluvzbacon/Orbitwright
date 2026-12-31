package dev.orbitwright.block.entity;

import dev.orbitwright.block.GantryBlock;
import dev.orbitwright.cinema.Deployments;
import dev.orbitwright.cinema.Sequence;
import dev.orbitwright.config.OwConfig;
import dev.orbitwright.item.SuitPieceItem;
import dev.orbitwright.recipe.CountedIngredient;
import dev.orbitwright.recipe.GantryRecipe;
import dev.orbitwright.registry.*;
import dev.orbitwright.research.ResearchState;
import dev.orbitwright.screen.MachineScreenHandlers;
import dev.orbitwright.suit.SuitLoadout;
import dev.orbitwright.suit.SuitManager;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventories;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.ItemScatterer;
import net.minecraft.util.collection.DefaultedList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The gantry's controller. Materials are taken when a job starts, every stage builds its real components, and the whole job
 * (stage, tick, reserved materials, finished parts) is saved, so it continues exactly where it was after a reload.
 */
public class GantryBlockEntity extends MachineBlockEntity implements SuitHolder {
	public static final int SLOTS = 18;
	public static final int CAPACITY = 500_000;
	public static final int BUTTON_START = 20, BUTTON_PAUSE = 21, BUTTON_CANCEL = 22, BUTTON_COLLECT = 23, BUTTON_SUIT_UP = 24;

	public enum Status { IDLE, RUNNING, PAUSED, NO_POWER, COMPLETE }

	/** Manufacturing stages in order, with their share of the total time. */
	public enum Stage {
		CALIBRATION(.08f), HELMET(.17f, SuitSlot.HELMET), CHEST(.25f, SuitSlot.CHEST), ARMS(.20f, SuitSlot.LEFT_ARM, SuitSlot.RIGHT_ARM),
		LEGS(.20f, SuitSlot.LEFT_LEG, SuitSlot.RIGHT_LEG), FINALIZING(.10f);

		public final float share;
		public final SuitSlot[] builds;

		Stage(float share, SuitSlot... builds) {
			this.share = share;
			this.builds = builds;
		}

		public String key() {
			return "gantry.orbitwright.stage." + name().toLowerCase(java.util.Locale.ROOT);
		}
	}

	public enum Refusal { NONE, UNKNOWN_SUIT, LOCKED, MATERIALS, POWER, OCCUPIED, FORGED }

	private SuitType selected = SuitType.MK_1;
	private SuitType building = SuitType.MK_1;
	private Status status = Status.IDLE;
	private Stage stage = Stage.CALIBRATION;
	private int progress;                    // ticks inside the current stage
	private int untilNoise;
	private int total = 1200;                // length of the whole job in ticks
	private int energyPerTick;
	@Nullable private UUID owner;
	private final DefaultedList<ItemStack> pieces = DefaultedList.ofSize(6, ItemStack.EMPTY);
	/** Materials reserved for each building stage, kept so a cancelled job can be refunded. */
	private final List<List<ItemStack>> reserved = new ArrayList<>();
	private Refusal refusal = Refusal.NONE;
	/** Who is standing in the machine. Not saved: a sequence does not outlive the session. */
	@Nullable private UUID wearer;

	public GantryBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.GANTRY, pos, state, SLOTS, CAPACITY);
	}

	// ---- state for screens and renderers
	public SuitType selected() { return selected; }
	public SuitType building() { return building; }
	public Status status() { return status; }
	public Stage stage() { return stage; }
	public Refusal refusal() { return refusal; }
	public int energyPerTick() { return energyPerTick; }
	public boolean active() { return status == Status.RUNNING || status == Status.PAUSED || status == Status.NO_POWER; }

	public int stageTicks(Stage s) {
		return Math.max(1, Math.round(total * s.share));
	}

	public float stageProgress(float delta) {
		return Math.min(1, (progress + (status == Status.RUNNING ? delta : 0)) / stageTicks(stage));
	}

	public float totalProgress(float delta) {
		if (status == Status.COMPLETE) return 1;
		if (!active()) return 0;
		float t = 0;
		for (Stage s : Stage.values()) {
			if (s == stage) return t + s.share * stageProgress(delta);
			t += s.share;
		}
		return t;
	}

	/** How much of a component exists: 0 = nothing, 1 = finished. */
	public float built(SuitSlot slot, float delta) {
		if (!pieces.get(slot.ordinal()).isEmpty()) return 1;
		if (!active()) return 0;
		for (SuitSlot s : stage.builds) if (s == slot) {
			float p = stageProgress(delta);
			if (stage.builds.length == 2) return clamp(slot == stage.builds[0] ? p * 2 : p * 2 - 1);
			return p;
		}
		return 0;
	}

	private static float clamp(float v) {
		return Math.max(0, Math.min(1, v));
	}

	/** The component the arms are working on right now. */
	@Nullable
	public SuitSlot focus() {
		return focus(0);
	}

	@Nullable
	public SuitSlot focus(float delta) {
		if (!active() || stage.builds.length == 0) return null;
		return stage.builds.length == 1 || stageProgress(delta) < .5f ? stage.builds[0] : stage.builds[1];
	}

	/** How long the machine works on this component of the current job. */
	public int ticksFor(SuitSlot slot) {
		for (Stage s : Stage.values()) for (SuitSlot b : s.builds) if (b == slot) return Math.max(1, stageTicks(s) / s.builds.length);
		return 1;
	}

	/** Set by the client: sparks and sounds that belong to what the arms are doing. */
	public static java.util.function.Consumer<GantryBlockEntity> working = g -> { };

	// ---- work
	@Override
	protected void serverTick(ServerWorld world) {
		if (status == Status.NO_POWER && energy >= energyPerTick * 20) {
			status = Status.RUNNING;
			changed();
		}
		if (status != Status.RUNNING) return;
		if (!use(energyPerTick)) {
			status = Status.NO_POWER;
			sound(world, ModSounds.POWER_DOWN, 1f, 1f);
			changed();
			return;
		}
		progress++;
		effects(world);
		if (progress >= stageTicks(stage)) finishStage(world);
		else if (progress % 20 == 0) changed();
	}

	private void effects(ServerWorld world) {
		if (--untilNoise > 0) return;                                        // now a long swing, now a short one, sometimes a breath of steam
		untilNoise = 30 + world.random.nextInt(45);
		int n = world.random.nextInt(7);
		sound(world, n < 3 ? ModSounds.ARM_REACH : n < 5 ? ModSounds.ARM_SWING : n == 5 ? ModSounds.GANTRY_SERVO : ModSounds.RIG_STEAM, n == 6 ? .25f : .4f, .9f + world.random.nextFloat() * .25f);
	}

	private void finishStage(ServerWorld world) {
		for (SuitSlot s : stage.builds) pieces.set(s.ordinal(), create(s));
		int building = stage.ordinal() - 1;
		if (building >= 0 && building < reserved.size()) reserved.set(building, new ArrayList<>());     // used up
		progress = 0;
		if (stage == Stage.FINALIZING) {
			status = Status.COMPLETE;
			stage = Stage.CALIBRATION;
			reserved.clear();
			ItemStack chest = pieces.get(SuitSlot.CHEST.ordinal());
			chest.set(ModComponents.ENERGY, SuitPieceItem.capacity(chest));
			sound(world, ModSounds.GANTRY_COMPLETE, 1.4f, 1f);
			Vec3d c = piecePos(SuitSlot.CHEST);
			world.spawnParticles(ModParticles.ARC, c.x, c.y, c.z, 30, .5, .8, .5, .1);
		} else {
			stage = Stage.values()[stage.ordinal() + 1];
			sound(world, ModSounds.GANTRY_STAGE, 1f, 1f);
		}
		changed();
	}

	private ItemStack create(SuitSlot slot) {
		ItemStack s = new ItemStack(ModItems.piece(building, slot));
		if (owner != null) s.set(ModComponents.OWNER, owner);
		int cap = SuitPieceItem.capacity(s);
		if (cap > 0) s.set(ModComponents.ENERGY, slot == SuitSlot.CHEST ? 0 : cap);
		return s;
	}

	private void sound(ServerWorld world, SoundEvent sound, float volume, float pitch) {
		world.playSound(null, pos.getX() + .5, pos.getY() + 2, pos.getZ() + .5, sound, SoundCategory.BLOCKS, volume, pitch);
	}

	// ---- controls
	@Override
	public boolean onButton(ServerPlayerEntity player, int id) {
		if (id >= 0 && id < SuitType.values().length) {
			selected = SuitType.values()[id];
			refusal = Refusal.NONE;
		} else switch (id) {
			case BUTTON_START -> refusal = start(player);
			case BUTTON_PAUSE -> {
				if (status == Status.RUNNING || status == Status.NO_POWER) status = Status.PAUSED;
				else if (status == Status.PAUSED) status = Status.RUNNING;
				else return false;
			}
			case BUTTON_CANCEL -> {
				if (!active()) return false;
				cancel(player);
			}
			case BUTTON_COLLECT -> {
				if (status != Status.COMPLETE || wearer != null) return false;
				for (int i = 0; i < 6; i++) if (!pieces.get(i).isEmpty()) player.getInventory().offerOrDrop(pieces.get(i));
				release();
			}
			case BUTTON_SUIT_UP -> {
				if (status != Status.COMPLETE || wearer != null || !suitUp(player)) return false;
			}
			default -> {
				return false;
			}
		}
		changed();
		return true;
	}

	public Refusal check(ServerPlayerEntity player) {
		if (status != Status.IDLE || wearer != null) return Refusal.OCCUPIED;
		if (selected == SuitType.MK_1) return player.isCreative() || complete(player.getInventory(), selected) ? Refusal.NONE : Refusal.FORGED;
		GantryRecipe recipe = GantryRecipe.find(world, selected);
		if (recipe == null) return Refusal.UNKNOWN_SUIT;
		if (!ResearchState.get(player.server).isUnlocked(player.getUuid(), selected)) return Refusal.LOCKED;
		if (!player.isCreative()) for (CountedIngredient c : recipe.total()) if (c.countIn(this) < c.count()) return Refusal.MATERIALS;
		int perTick = Math.max(1, recipe.energy() / recipe.time());
		return energy < Math.min(CAPACITY / 4, perTick * 100) ? Refusal.POWER : Refusal.NONE;
	}

	private Refusal start(ServerPlayerEntity player) {
		Refusal why = check(player);
		if (why != Refusal.NONE) return why;
		if (selected == SuitType.MK_1) return mount(player);
		GantryRecipe recipe = GantryRecipe.find(world, selected);
		reserved.clear();
		for (List<CountedIngredient> list : List.of(recipe.helmet(), recipe.chest(), recipe.arms(), recipe.legs())) {
			List<ItemStack> taken = new ArrayList<>();
			for (CountedIngredient c : list) c.take(this, taken);
			reserved.add(taken);
		}
		building = selected;
		owner = player.getUuid();
		total = Math.max(60, (int) (recipe.time() * OwConfig.get().assemblyTime));
		energyPerTick = Math.max(1, Math.min(CAPACITY / 40, recipe.energy() / total));
		stage = Stage.CALIBRATION;
		progress = 0;
		status = Status.RUNNING;
		sound((ServerWorld) world, ModSounds.POWER_UP, 1f, .9f);
		return Refusal.NONE;
	}

	/** Is there a component for every part of the body? */
	public static boolean complete(net.minecraft.inventory.Inventory inv, SuitType suit) {
		for (SuitSlot s : SuitSlot.VALUES) if (find(inv, suit, s) < 0) return false;
		return true;
	}

	private static int find(net.minecraft.inventory.Inventory inv, SuitType suit, SuitSlot slot) {
		for (int i = 0; i < inv.size(); i++) if (inv.getStack(i).isOf(ModItems.piece(suit, slot))) return i;
		return -1;
	}

	/** No machine makes an MK 1. But once it is forged, the arms can put it on. */
	private Refusal mount(ServerPlayerEntity player) {
		for (SuitSlot s : SuitSlot.VALUES) {
			int at = find(player.getInventory(), selected, s);
			pieces.set(s.ordinal(), at < 0 ? ModItems.charged(ModItems.piece(selected, s)) : player.getInventory().removeStack(at));      // only creative players get here without
		}
		building = selected;
		owner = player.getUuid();
		reserved.clear();
		stage = Stage.CALIBRATION;
		progress = 0;
		status = Status.COMPLETE;
		sound((ServerWorld) world, ModSounds.RIG_CLAMP, 1f, .8f);
		return Refusal.NONE;
	}

	/** Unfinished stages give their materials back; components that are already finished are handed over. */
	private void cancel(@Nullable ServerPlayerEntity player) {
		for (List<ItemStack> list : reserved) for (ItemStack s : list) giveBack(player, s);
		for (int i = 0; i < 6; i++) giveBack(player, pieces.get(i));
		release();
		sound((ServerWorld) world, ModSounds.POWER_DOWN, 1f, 1.1f);
	}

	private void giveBack(@Nullable ServerPlayerEntity player, ItemStack s) {
		if (s.isEmpty()) return;
		if (player != null) player.getInventory().offerOrDrop(s);
		else ItemScatterer.spawn(world, pos.getX() + .5, pos.getY() + 1, pos.getZ() + .5, s);
	}

	private void release() {
		for (int i = 0; i < 6; i++) pieces.set(i, ItemStack.EMPTY);
		reserved.clear();
		status = Status.IDLE;
		stage = Stage.CALIBRATION;
		progress = 0;
	}

	/** The arms put the suit on, piece by piece; nanotech flows over by itself. */
	private boolean suitUp(ServerPlayerEntity player) {
		if (Sequence.mechanical(building)) {
			wearer = player.getUuid();
			if (Deployments.gantry(player, this, building, pos, getCachedState().get(GantryBlock.FACING).asRotation())) return true;
			wearer = null;
			return false;
		}
		SuitLoadout old = SuitLoadout.of(player);
		for (SuitSlot s : SuitSlot.VALUES) {
			ItemStack p = pieces.get(s.ordinal());
			if (p.isEmpty()) continue;
			if (!old.get(s).isEmpty()) player.getInventory().offerOrDrop(old.get(s));
			SuitManager.equip(player, s, p.copy());
		}
		release();
		return true;
	}

	/** Components are kept for the player the arms are working on. */
	public boolean reservedFor(ServerPlayerEntity player) {
		return player.getUuid().equals(wearer);
	}

	/** Somebody is being suited up. */
	public boolean occupied() {
		return wearer != null;
	}

	public void released(ServerPlayerEntity player) {
		if (!reservedFor(player)) return;
		wearer = null;
		changed();
	}

	// ---- suit stand
	@Override
	public BlockPos holderPos() {
		return pos;
	}

	@Override
	public ItemStack heldPiece(SuitSlot slot) {
		return status == Status.COMPLETE ? pieces.get(slot.ordinal()) : ItemStack.EMPTY;
	}

	public ItemStack displayPiece(SuitSlot slot) {
		return pieces.get(slot.ordinal());
	}

	@Override
	public void takePiece(SuitSlot slot) {
		pieces.set(slot.ordinal(), ItemStack.EMPTY);
		if (pieces.stream().allMatch(ItemStack::isEmpty)) release();
		changed();
	}

	@Override
	public boolean putPiece(SuitSlot slot, ItemStack stack) {
		return false;
	}

	@Override
	public boolean acceptsPieces() {
		return false;
	}

	@Override
	public Vec3d piecePos(SuitSlot slot) {
		double side = switch (slot) {
			case LEFT_ARM -> .4;
			case RIGHT_ARM -> -.4;
			case LEFT_LEG -> .14;
			case RIGHT_LEG -> -.14;
			default -> 0;
		};
		double y = slot == SuitSlot.HELMET ? 2.25 : slot.isLeg() ? .9 : 1.65;
		Vec3d right = Vec3d.of(GantryBlock.right(getCachedState()).getVector());
		return Vec3d.ofBottomCenter(pos).add(right.multiply(side * (building == SuitType.MK_44 ? 1.7 : 1))).add(0, y, 0);
	}

	// ---- inventory, saving
	@Override
	public boolean isValid(int slot, ItemStack stack) {
		return !(stack.getItem() instanceof SuitPieceItem);
	}

	@Override
	public boolean canPlayerUse(PlayerEntity player) {
		return !isRemoved() && player.squaredDistanceTo(pos.toCenterPos()) < 144;
	}

	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		super.writeNbt(nbt, lookup);
		nbt.putString("selected", selected.key);
		nbt.putString("building", building.key);
		nbt.putString("status", status.name());
		nbt.putString("stage", stage.name());
		nbt.putInt("progress", progress);
		nbt.putInt("total", total);
		nbt.putInt("energy_per_tick", energyPerTick);
		nbt.putString("refusal", refusal.name());
		if (owner != null) nbt.putUuid("owner", owner);
		NbtCompound p = new NbtCompound();
		Inventories.writeNbt(p, pieces, true, lookup);
		nbt.put("pieces", p);
		net.minecraft.nbt.NbtList list = new net.minecraft.nbt.NbtList();
		for (List<ItemStack> l : reserved) {
			net.minecraft.nbt.NbtList stage = new net.minecraft.nbt.NbtList();
			for (ItemStack s : l) if (!s.isEmpty()) stage.add(s.encode(lookup));
			NbtCompound c = new NbtCompound();
			c.put("items", stage);
			list.add(c);
		}
		nbt.put("reserved", list);
	}

	@Override
	protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		super.readNbt(nbt, lookup);
		SuitType s = SuitType.byKey(nbt.getString("selected")), b = SuitType.byKey(nbt.getString("building"));
		selected = s == null ? SuitType.MK_1 : s;
		building = b == null ? selected : b;
		boolean ran = status == Status.RUNNING && world != null && world.isClient;
		status = parse(Status.class, nbt.getString("status"), Status.IDLE);
		Stage before = stage;
		stage = parse(Stage.class, nbt.getString("stage"), Stage.CALIBRATION);
		refusal = parse(Refusal.class, nbt.getString("refusal"), Refusal.NONE);
		int now = nbt.getInt("progress");
		// a client that is a tick or two off keeps its own count, or the arms would twitch with every update
		if (!ran || status != Status.RUNNING || before != stage || Math.abs(now - progress) > 4) progress = now;
		total = Math.max(60, nbt.getInt("total"));
		energyPerTick = nbt.getInt("energy_per_tick");
		owner = nbt.containsUuid("owner") ? nbt.getUuid("owner") : null;
		for (int i = 0; i < 6; i++) pieces.set(i, ItemStack.EMPTY);
		Inventories.readNbt(nbt.getCompound("pieces"), pieces, lookup);
		reserved.clear();
		net.minecraft.nbt.NbtList list = nbt.getList("reserved", 10);
		for (int i = 0; i < list.size(); i++) {
			List<ItemStack> l = new ArrayList<>();
			net.minecraft.nbt.NbtList items = list.getCompound(i).getList("items", 10);
			for (int k = 0; k < items.size(); k++) ItemStack.fromNbt(lookup, items.getCompound(k)).ifPresent(l::add);
			reserved.add(l);
		}
	}

	private static <E extends Enum<E>> E parse(Class<E> type, String name, E fallback) {
		for (E e : type.getEnumConstants()) if (e.name().equals(name)) return e;
		return fallback;
	}

	@Override
	protected void clientTick(World world) {
		if (status != Status.RUNNING) return;
		if (progress < stageTicks(stage)) progress++;
		working.accept(this);
	}

	@Override
	public void dropExtras(World world, BlockPos pos) {
		for (List<ItemStack> list : reserved) for (ItemStack s : list) giveBack(null, s);
		for (ItemStack s : pieces) giveBack(null, s);
		reserved.clear();
		for (int i = 0; i < 6; i++) pieces.set(i, ItemStack.EMPTY);
	}

	@Override
	public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) {
		return new MachineScreenHandlers.Gantry(syncId, inv, this);
	}
}
