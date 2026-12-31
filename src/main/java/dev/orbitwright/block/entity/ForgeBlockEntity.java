package dev.orbitwright.block.entity;

import dev.orbitwright.Orbitwright;
import dev.orbitwright.block.MachineBlock;
import dev.orbitwright.item.SuitPieceItem;
import dev.orbitwright.recipe.CountedIngredient;
import dev.orbitwright.recipe.GantryRecipe;
import dev.orbitwright.registry.*;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
import net.minecraft.advancement.AdvancementEntry;
import net.minecraft.block.BlockState;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.network.packet.s2c.play.SubtitleS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleFadeS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleS2CPacket;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.ItemScatterer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * The forge in which the MK 1 is made. Scrap goes onto the anvil, the bellows bring it to a glow, and every blow of the
 * hammer beats it further into the shape of one component. It cools down meanwhile, and cold iron does not give way.
 */
public class ForgeBlockEntity extends MachineBlockEntity {
	/** Below this the metal is too cold to be worked. */
	public static final float COLD = .30f;
	/** Blows that hit the glowing spot exactly, for each component. */
	private static final int[] WORK = {9, 15, 10, 10, 10, 10};
	public static final int REST = 9, COOLING = 34;
	private static final int STRIKE = 1, PUMP = 2, DONE = 3;

	/** What everybody nearby is shown at the moment it happens. */
	public interface Show {
		/** @param quality 0 cold, 1 beside the spot, 2 near it, 3 right on it */
		void strike(ForgeBlockEntity f, int quality);

		void pump(ForgeBlockEntity f);

		void done(ForgeBlockEntity f);

		void tick(ForgeBlockEntity f);
	}

	@Nullable public static Show show;

	private SuitSlot slot = SuitSlot.HELMET;
	private final List<ItemStack> metal = new ArrayList<>();
	private float work, heat;
	private int blows, cooling;
	/** Everybody who had a hand in the component on the anvil. */
	private final Set<UUID> smiths = new LinkedHashSet<>();
	@Nullable private UUID last;
	/** The second half of the sentence, a moment later. */
	@Nullable private UUID cheered;
	private int encore;

	public ForgeBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.FORGE_ANVIL, pos, state, 0, 0);
	}

	// ---- state
	public SuitSlot slot() { return slot; }
	public boolean loaded() { return !metal.isEmpty(); }
	public float heat() { return heat; }
	public int blows() { return blows; }
	/** Ticks since it was finished, 0 while it is being worked on. */
	public int cooling() { return cooling; }

	public float progress() {
		return cooling > 0 ? 1 : MathHelper.clamp(work / WORK[slot.ordinal()], 0, 1);
	}

	/** What the next component takes. The recipe names both arms and both legs together, each of them gets its half. */
	public static List<CountedIngredient> needs(World world, SuitSlot slot) {
		GantryRecipe r = GantryRecipe.find(world, SuitType.MK_1);
		if (r == null) return List.of();
		if (slot == SuitSlot.HELMET) return r.helmet();
		if (slot == SuitSlot.CHEST) return r.chest();
		List<CountedIngredient> out = new ArrayList<>();
		boolean first = slot == SuitSlot.LEFT_ARM || slot == SuitSlot.LEFT_LEG;
		for (CountedIngredient c : slot.isArm() ? r.arms() : r.legs()) {
			int n = first ? (c.count() + 1) / 2 : c.count() / 2;
			if (n > 0) out.add(new CountedIngredient(c.ingredient(), n));
		}
		return out;
	}

	/** Upper side of the anvil, in sixteenths. Whatever lies on it has to end inside the block, higher up it could not be aimed at. */
	public static final float FACE = 9.6f;

	/** How high the metal is by now: it grows with the work. */
	public static float tall(SuitSlot slot, float progress) {
		return MathHelper.lerp(progress, 3.5f, slot == SuitSlot.HELMET ? 6.3f : slot == SuitSlot.CHEST ? 5 : 4.6f);
	}

	/** Upper side of the metal on the anvil, in blocks. */
	public float top() {
		return (FACE + tall(slot, progress())) / 16;
	}

	/** Where the next blow should land: right and front of the middle of the anvil, in blocks. */
	public static float[] spot(BlockPos pos, SuitSlot slot, int blows) {
		long h = (pos.asLong() * 31 + slot.ordinal()) * 0x9E3779B97F4A7C15L + blows * 0xC2B2AE3D27D4EB4FL;
		h ^= h >>> 29;
		h *= 0xBF58476D1CE4E5B9L;
		h ^= h >>> 32;
		float a = (h & 0xFFFF) / 65535f * 2 - 1, b = (h >>> 16 & 0xFFFF) / 65535f * 2 - 1;
		return slot == SuitSlot.HELMET ? new float[]{a * .20f, b * .15f} : slot == SuitSlot.CHEST ? new float[]{a * .30f, b * .20f} : new float[]{a * .32f, b * .10f};
	}

	public float[] spot() {
		return spot(pos, slot, blows);
	}

	/** From the anvil's own directions into the world. */
	public Vec3d at(float right, float up, float front) {
		Direction f = getCachedState().get(MachineBlock.FACING), r = f.rotateYCounterclockwise();
		return Vec3d.ofBottomCenter(pos).add(r.getOffsetX() * right + f.getOffsetX() * front, up, r.getOffsetZ() * right + f.getOffsetZ() * front);
	}

	// ---- work
	/** The anvil has just been turned into a forge. */
	public void lit(ServerPlayerEntity p) {
		slot = next(p, slot);
		changed();
		say(p, Text.translatable("message.orbitwright.forge_lit"));
	}

	public void use(ServerPlayerEntity p, boolean hammer, Vec3d hit) {
		if (cooling > 0) return;
		if (!loaded()) {
			if (hammer || p.getMainHandStack().isOf(ModItems.SCRAP_METAL)) load(p);
			else say(p, Text.translatable("message.orbitwright.forge_hammer"));
		} else if (!hammer || heat < COLD) pump(p);
		else strike(p, hit);
	}

	/** Sneaking: another component, or, while nothing has been done to it yet, the metal back. */
	public void turn(ServerPlayerEntity p) {
		if (cooling > 0) return;
		if (loaded()) {
			if (blows > 0 || heat > .05f) {
				pump(p);
				return;
			}
			for (ItemStack s : metal) p.getInventory().offerOrDrop(s);
			clearWork();
			changed();
			return;
		}
		slot = SuitSlot.VALUES[(slot.ordinal() + 1) % SuitSlot.VALUES.length];
		sound(ModSounds.UI_CLICK, .5f, .8f);
		changed();
	}

	private void load(ServerPlayerEntity p) {
		List<CountedIngredient> needs = needs(world, slot);
		if (needs.isEmpty()) return;
		if (!p.isCreative()) for (CountedIngredient c : needs) {
			int have = c.countIn(p.getInventory());
			if (have >= c.count()) continue;
			say(p, Text.translatable("message.orbitwright.forge_missing", c.count() - have, c.display().getName(), name(slot)));
			return;
		}
		metal.clear();
		for (CountedIngredient c : needs) {
			if (p.isCreative()) metal.add(c.display().copyWithCount(Math.min(c.count(), c.display().getMaxCount())));
			else c.take(p.getInventory(), metal);
		}
		work = heat = blows = 0;
		smiths.clear();
		p.getItemCooldownManager().set(ModItems.FORGING_HAMMER, REST);
		sound(ModSounds.FORGE_LOAD, .9f, 1);
		say(p, Text.translatable("message.orbitwright.forge_bellows"));
		changed();
	}

	private void pump(ServerPlayerEntity p) {
		if (p.getItemCooldownManager().isCoolingDown(ModItems.FORGING_HAMMER)) return;
		p.getItemCooldownManager().set(ModItems.FORGING_HAMMER, REST);
		boolean cold = heat < COLD;
		heat = Math.min(1, heat + .36f);
		sound(ModSounds.FORGE_BELLOWS, .8f, .9f + world.random.nextFloat() * .2f);
		event(PUMP, 0);
		if (cold && heat >= COLD && blows == 0) say(p, Text.translatable("message.orbitwright.forge_strike"));
		changed();
	}

	public void strike(ServerPlayerEntity p, Vec3d hit) {
		if (!loaded()) {
			if (!p.getItemCooldownManager().isCoolingDown(ModItems.FORGING_HAMMER)) {
				p.getItemCooldownManager().set(ModItems.FORGING_HAMMER, REST);
				load(p);
			}
			return;
		}
		if (cooling > 0 || p.getItemCooldownManager().isCoolingDown(ModItems.FORGING_HAMMER)) return;
		p.getItemCooldownManager().set(ModItems.FORGING_HAMMER, REST);
		if (heat < COLD) {
			sound(ModSounds.FORGE_DULL, .9f, .9f + world.random.nextFloat() * .15f);
			event(STRIKE, 0);
			say(p, Text.translatable("message.orbitwright.forge_cold"));
			return;
		}
		float[] s = spot();
		// what counts is where the look meets the upper side of the metal, whichever face of the block was hit
		Vec3d eye = p.getEyePos(), look = hit.subtract(eye), mark = at(s[0], top(), s[1]);
		double far = Math.abs(look.y) < 1e-3 ? 1 : MathHelper.clamp((mark.y - eye.y) / look.y, 0, 1.6);
		double off = eye.add(look.multiply(far)).subtract(mark).horizontalLength();
		int quality = off < .13 ? 3 : off < .26 ? 2 : 1;
		work += (quality == 3 ? 1 : quality == 2 ? .7f : .4f) * (heat > .7f ? 1 : .8f);
		heat = Math.max(0, heat - .03f);
		blows++;
		smiths.add(p.getUuid());
		last = p.getUuid();
		p.getMainHandStack().damage(1, p, EquipmentSlot.MAINHAND);
		p.addExhaustion(.05f);
		sound(quality == 3 ? ModSounds.FORGE_RING : ModSounds.FORGE_STRIKE, 1, (quality == 1 ? .82f : .95f) + world.random.nextFloat() * .12f);
		event(STRIKE, quality);
		if (work >= WORK[slot.ordinal()] - .001f) {
			cooling = 1;
			sound(ModSounds.FORGE_QUENCH, 1, 1);
			event(DONE, 0);
		}
		changed();
	}

	private void event(int type, int data) {
		world.addSyncedBlockEvent(pos, getCachedState().getBlock(), type, data);
	}

	@Override
	public boolean onSyncedBlockEvent(int type, int data) {
		if (world != null && world.isClient && show != null) {
			if (type == STRIKE) show.strike(this, data);
			else if (type == PUMP) show.pump(this);
			else if (type == DONE) show.done(this);
		}
		return type >= STRIKE && type <= DONE;
	}

	@Override
	protected void serverTick(ServerWorld world) {
		if (encore > 0 && --encore == 0 && cheered != null) {
			ServerPlayerEntity p = world.getServer().getPlayerManager().getPlayer(cheered);
			if (p != null) p.networkHandler.sendPacket(new SubtitleS2CPacket(Text.translatable("title.orbitwright.scrap_2").formatted(Formatting.GOLD)));
		}
		if (cooling > 0) {
			heat *= .86f;
			markDirty();
			if (++cooling > COOLING) finish(world);
			return;
		}
		if (loaded() && heat > 0) {
			heat = Math.max(0, heat - .0030f);
			if (age % 20 == 0) changed();
		}
	}

	private void finish(ServerWorld world) {
		SuitSlot made = slot;
		ItemStack piece = ModItems.charged(ModItems.piece(SuitType.MK_1, made));
		if (last != null) piece.set(ModComponents.OWNER, last);
		ServerPlayerEntity smith = last == null ? null : world.getServer().getPlayerManager().getPlayer(last);
		List<UUID> by = List.copyOf(smiths);
		Vec3d top = at(0, 1.05f, 0);
		if (smith != null && smith.isAlive() && smith.getWorld() == world && smith.squaredDistanceTo(top) < 64) smith.getInventory().offerOrDrop(piece);
		else {
			ItemEntity e = new ItemEntity(world, top.x, top.y, top.z, piece, 0, .2, 0);
			world.spawnEntity(e);
		}
		sound(net.minecraft.sound.SoundEvents.ENTITY_ITEM_PICKUP, .6f, .7f);
		clearWork();
		slot = SuitSlot.VALUES[(made.ordinal() + 1) % SuitSlot.VALUES.length];
		for (UUID id : by) {
			ServerPlayerEntity p = world.getServer().getPlayerManager().getPlayer(id);
			if (p == null) continue;
			int all = (1 << SuitSlot.VALUES.length) - 1, had = p.getAttachedOrElse(ModAttachments.FORGED, 0) | 1 << made.ordinal();
			if (had == all) {
				p.setAttached(ModAttachments.FORGED, 0);                          // the next one starts from the beginning
				triumph(p);
			} else {
				p.setAttached(ModAttachments.FORGED, had);
				say(p, Text.translatable("message.orbitwright.forge_done", name(made), Integer.bitCount(had), SuitSlot.VALUES.length));
			}
			if (p == smith) slot = next(p, slot);
		}
		changed();
	}

	/** The first component this player has not made yet. */
	private static SuitSlot next(ServerPlayerEntity p, SuitSlot from) {
		int had = p.getAttachedOrElse(ModAttachments.FORGED, 0);
		for (int i = 0; i < SuitSlot.VALUES.length; i++) {
			SuitSlot s = SuitSlot.VALUES[(from.ordinal() + i) % SuitSlot.VALUES.length];
			if ((had & 1 << s.ordinal()) == 0) return s;
		}
		return from;
	}

	/** All six made with one's own hands. */
	private void triumph(ServerPlayerEntity p) {
		AdvancementEntry entry = p.server.getAdvancementLoader().get(Orbitwright.id("mk_1"));
		if (entry != null) p.getAdvancementTracker().grantCriterion(entry, "forged");
		p.networkHandler.sendPacket(new TitleFadeS2CPacket(8, 115, 20));
		p.networkHandler.sendPacket(new SubtitleS2CPacket(Text.translatable("title.orbitwright.scrap_1").formatted(Formatting.YELLOW)));
		p.networkHandler.sendPacket(new TitleS2CPacket(Text.translatable("suit.orbitwright.mk_1")));
		cheered = p.getUuid();
		encore = 52;
		((ServerWorld) world).playSound(null, pos, ModSounds.FORGE_TRIUMPH, SoundCategory.PLAYERS, 1.2f, 1);
		Vec3d c = at(0, 1.2f, 0);
		((ServerWorld) world).spawnParticles(ModParticles.SPARK, c.x, c.y, c.z, 60, .25, .1, .25, .28);
	}

	public static Text name(SuitSlot slot) {
		return Text.translatable("suit_slot.orbitwright." + slot.key);
	}

	private static void say(ServerPlayerEntity p, Text t) {
		p.sendMessage(t, true);
	}

	private void sound(SoundEvent s, float volume, float pitch) {
		world.playSound(null, pos, s, SoundCategory.BLOCKS, volume, pitch);
	}

	private void clearWork() {
		metal.clear();
		smiths.clear();
		work = heat = blows = cooling = 0;
	}

	@Override
	protected void clientTick(World world) {
		if (cooling > 0) {
			cooling++;
			heat *= .86f;
		} else if (loaded()) heat = Math.max(0, heat - .0030f);
		if (show != null) show.tick(this);
	}

	/** Broken in the middle of the work: the metal is not lost. A component that is only cooling down is finished. */
	@Override
	public void dropExtras(World world, BlockPos pos) {
		if (cooling > 0) ItemScatterer.spawn(world, pos.getX(), pos.getY(), pos.getZ(), ModItems.charged(ModItems.piece(SuitType.MK_1, slot)));
		else for (ItemStack s : metal) ItemScatterer.spawn(world, pos.getX(), pos.getY(), pos.getZ(), s);
		clearWork();
	}

	// ---- saving
	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		super.writeNbt(nbt, lookup);
		nbt.putString("slot", slot.key);
		NbtList l = new NbtList();
		for (ItemStack s : metal) if (!s.isEmpty()) l.add(s.encode(lookup));
		nbt.put("metal", l);
		nbt.putFloat("work", work);
		nbt.putFloat("heat", heat);
		nbt.putInt("blows", blows);
		nbt.putInt("cooling", cooling);
		NbtList who = new NbtList();
		for (UUID id : smiths) who.add(net.minecraft.nbt.NbtHelper.fromUuid(id));
		nbt.put("smiths", who);
		if (last != null) nbt.putUuid("last", last);
	}

	@Override
	protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		super.readNbt(nbt, lookup);
		slot = SuitSlot.HELMET;
		for (SuitSlot s : SuitSlot.VALUES) if (s.key.equals(nbt.getString("slot"))) slot = s;
		metal.clear();
		NbtList l = nbt.getList("metal", NbtElement.COMPOUND_TYPE);
		for (int i = 0; i < l.size(); i++) ItemStack.fromNbt(lookup, l.getCompound(i)).ifPresent(metal::add);
		work = nbt.getFloat("work");
		heat = MathHelper.clamp(nbt.getFloat("heat"), 0, 1);
		blows = nbt.getInt("blows");
		cooling = nbt.getInt("cooling");
		smiths.clear();
		for (NbtElement e : nbt.getList("smiths", NbtElement.INT_ARRAY_TYPE)) smiths.add(net.minecraft.nbt.NbtHelper.toUuid(e));
		last = nbt.containsUuid("last") ? nbt.getUuid("last") : null;
	}

	@Override
	public boolean isValid(int slot, ItemStack stack) {
		return false;
	}

	@Nullable
	@Override
	public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) {
		return null;
	}
}
