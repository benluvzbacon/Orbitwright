package dev.orbitwright.block.entity;

import dev.orbitwright.item.SuitPieceItem;
import dev.orbitwright.item.UpgradeItem;
import dev.orbitwright.registry.*;
import dev.orbitwright.screen.MachineScreenHandlers;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
import dev.orbitwright.suit.SuitUpgrades;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Installs upgrades in chestplates and repairs any component with plating. */
public class AssemblyTableBlockEntity extends MachineBlockEntity {
	public static final int PIECE = 0, MODULE = 1, BUTTON_START = 0;
	public static final int DURATION = 80, ENERGY = 16_000;

	public enum Job { NONE, UPGRADE, REPAIR }

	private int progress = -1;
	private int nextNoise;

	public AssemblyTableBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.ASSEMBLY_TABLE, pos, state, 2, 60_000);
	}

	public static Item repairMaterial(SuitType suit) {
		return switch (suit) {
			case MK_1 -> ModItems.IRON_PLATE;
			case MK_2, MK_5 -> ModItems.TITANIUM_PLATE;
			case MK_50, MK_85 -> ModItems.NANITES;
			case MK_100 -> ModItems.LIVING_METAL;
			default -> ModItems.GOLD_TITANIUM_PLATE;
		};
	}

	/** What pressing the button would do with the current items. */
	public Job job() {
		ItemStack p = items.get(PIECE), m = items.get(MODULE);
		if (!(p.getItem() instanceof SuitPieceItem piece) || m.isEmpty()) return Job.NONE;
		if (m.getItem() instanceof UpgradeItem u) return piece.slot == SuitSlot.CHEST && piece.suit != SuitType.MK_1 && SuitPieceItem.upgrades(p).get(u.kind) < SuitUpgrades.MAX ? Job.UPGRADE : Job.NONE;
		return p.isDamaged() && m.isOf(repairMaterial(piece.suit)) ? Job.REPAIR : Job.NONE;
	}

	public boolean running() {
		return progress >= 0;
	}

	public float progress(float delta) {
		return progress < 0 ? 0 : Math.min(1, (progress + delta) / DURATION);
	}

	@Override
	protected void serverTick(ServerWorld world) {
		if (progress < 0) return;
		Job job = job();
		if (job == Job.NONE) {
			progress = -1;
			changed();
			return;
		}
		if (!use(ENERGY / DURATION)) return;            // waits for power
		progress++;
		if (progress >= nextNoise || progress <= 1) {
			nextNoise = progress + 12 + world.random.nextInt(18);
			world.playSound(null, pos, world.random.nextInt(3) == 0 ? ModSounds.BOLT_GUN : ModSounds.GANTRY_WELD, SoundCategory.BLOCKS, .32f, 1.05f + world.random.nextFloat() * .3f);
		}
		if (progress % 4 == 0) world.spawnParticles(ModParticles.SPARK, pos.getX() + .5, pos.getY() + .95, pos.getZ() + .5, 2, .08, .02, .08, .06);
		if (progress < DURATION) return;
		ItemStack p = items.get(PIECE);
		if (job == Job.UPGRADE) p.set(ModComponents.UPGRADES, SuitPieceItem.upgrades(p).plus(((UpgradeItem) items.get(MODULE).getItem()).kind));
		else dev.orbitwright.suit.SuitWear.mend(p, (p.getMaxDamage() + 3) / 4);
		items.get(MODULE).decrement(1);
		progress = job == Job.REPAIR && job() == Job.REPAIR ? 0 : -1;
		world.playSound(null, pos, ModSounds.GANTRY_COMPLETE, SoundCategory.BLOCKS, .5f, 1.3f);
		changed();
	}

	@Override
	protected void clientTick(World world) {
		if (progress >= 0 && progress < DURATION - 1) progress++;
	}

	@Override
	public boolean onButton(ServerPlayerEntity player, int id) {
		if (id != BUTTON_START || progress >= 0 || job() == Job.NONE || energy < 1_000) return false;
		progress = 0;
		changed();
		return true;
	}

	@Override
	public boolean isValid(int slot, ItemStack stack) {
		if (slot == PIECE) return stack.getItem() instanceof SuitPieceItem;
		return stack.getItem() instanceof UpgradeItem || stack.isOf(ModItems.IRON_PLATE) || stack.isOf(ModItems.TITANIUM_PLATE) || stack.isOf(ModItems.GOLD_TITANIUM_PLATE) || stack.isOf(ModItems.NANITES);
	}

	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		super.writeNbt(nbt, lookup);
		nbt.putInt("progress", progress);
	}

	@Override
	protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		super.readNbt(nbt, lookup);
		progress = nbt.contains("progress") ? nbt.getInt("progress") : -1;
	}

	@Override
	public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) {
		return new MachineScreenHandlers.AssemblyTable(syncId, inv, this);
	}
}
