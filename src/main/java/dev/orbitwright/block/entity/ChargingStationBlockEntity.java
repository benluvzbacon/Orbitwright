package dev.orbitwright.block.entity;

import dev.orbitwright.block.MachineBlock;
import dev.orbitwright.item.SuitPieceItem;
import dev.orbitwright.registry.ModBlockEntities;
import dev.orbitwright.registry.ModParticles;
import dev.orbitwright.registry.ModSounds;
import dev.orbitwright.suit.SuitLoadout;
import dev.orbitwright.suit.SuitManager;
import dev.orbitwright.suit.SuitSlot;
import net.minecraft.block.BlockState;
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
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;

/** Suit stand and fast charger. Step on it to charge what you wear, use it to dock or put on a whole suit. */
public class ChargingStationBlockEntity extends MachineBlockEntity implements SuitHolder {
	public static final int RATE = 1_500;
	private boolean charging;

	public ChargingStationBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.CHARGING_STATION, pos, state, 6, 200_000);
	}

	public boolean charging() {
		return charging;
	}

	@Override
	protected void serverTick(ServerWorld world) {
		boolean busy = false;
		if (energy > 0) {
			for (ItemStack s : items) {
				int given = s.isEmpty() ? 0 : SuitPieceItem.charge(s, Math.min(RATE, energy));
				if (given > 0) {
					energy -= given;
					busy = true;
				}
			}
			for (ServerPlayerEntity p : world.getEntitiesByClass(ServerPlayerEntity.class, new Box(pos).stretch(0, 1, 0), p -> !p.isSpectator())) {
				int given = SuitManager.charge(p, Math.min(RATE, energy));
				if (given <= 0) continue;
				energy -= given;
				busy = true;
				if (age % 8 == 0) world.spawnParticles(ModParticles.ARC, p.getX(), p.getBodyY(.5), p.getZ(), 2, .35, .6, .35, .05);
			}
		}
		if (busy) {
			markDirty();
		}
		if (busy != charging) {
			charging = busy;
			changed();
		}
	}

	/** Right click: take the docked suit, or dock the worn one. */
	public boolean interact(ServerPlayerEntity player) {
		SuitLoadout worn = SuitLoadout.of(player);
		if (!isEmpty()) {
			for (SuitSlot s : SuitSlot.VALUES) {
				ItemStack p = items.get(s.ordinal());
				if (p.isEmpty()) continue;
				items.set(s.ordinal(), ItemStack.EMPTY);
				ItemStack old = SuitManager.equip(player, s, p);
				if (!old.isEmpty()) items.set(s.ordinal(), old);         // swaps with what is worn
			}
			changed();
			return true;
		}
		if (worn.isEmpty()) return false;
		SuitManager.setLoadout(player, SuitLoadout.EMPTY);
		for (SuitSlot s : SuitSlot.VALUES) items.set(s.ordinal(), worn.get(s).copy());
		world.playSound(null, pos, ModSounds.EQUIP, SoundCategory.BLOCKS, 1f, .8f);
		changed();
		return true;
	}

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
		if (!items.get(slot.ordinal()).isEmpty()) return false;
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
			case LEFT_ARM -> .4;
			case RIGHT_ARM -> -.4;
			case LEFT_LEG -> .14;
			case RIGHT_LEG -> -.14;
			default -> 0;
		};
		return Vec3d.ofBottomCenter(pos).add(Vec3d.of(right.getVector()).multiply(side)).add(0, slot == SuitSlot.HELMET ? 1.95 : slot.isLeg() ? .6 : 1.35, 0);
	}

	@Override
	public boolean isValid(int slot, ItemStack stack) {
		return stack.getItem() instanceof SuitPieceItem p && p.slot.ordinal() == slot;
	}

	@Override
	public int getMaxCountPerStack() {
		return 1;
	}

	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		super.writeNbt(nbt, lookup);
		nbt.putBoolean("charging", charging);
	}

	@Override
	protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		super.readNbt(nbt, lookup);
		charging = nbt.getBoolean("charging");
	}

	@Nullable
	@Override
	public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) {
		return null;
	}
}
