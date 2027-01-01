package dev.orbitwright.block.entity;

import dev.orbitwright.suit.SuitSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/** A block that stores suit components on a stand, so they can be recalled from there. */
public interface SuitHolder {
	/** Loaded holders per world, maintained by block entity load events. Weak keys: a closed world is not kept alive. */
	Map<ServerWorld, Set<SuitHolder>> LOADED = new WeakHashMap<>();

	static Collection<SuitHolder> loaded(ServerWorld world) {
		return List.copyOf(LOADED.getOrDefault(world, Set.of()));
	}

	static void add(ServerWorld world, SuitHolder h) {
		LOADED.computeIfAbsent(world, w -> Collections.newSetFromMap(new IdentityHashMap<>())).add(h);
	}

	static void remove(ServerWorld world, SuitHolder h) {
		Set<SuitHolder> s = LOADED.get(world);
		if (s != null) s.remove(h);
	}

	/** Nearest empty station that would accept a dispatched suit. */
	@Nullable
	static SuitHolder findSpace(ServerWorld world, BlockPos near, double range) {
		return loaded(world).stream().filter(h -> h.acceptsPieces() && h.holderPos().isWithinDistance(near, range))
				.min(Comparator.comparingDouble(h -> h.holderPos().getSquaredDistance(near))).orElse(null);
	}

	BlockPos holderPos();

	ItemStack heldPiece(SuitSlot slot);

	/** Removes the piece from the stand. */
	void takePiece(SuitSlot slot);

	/** Puts a piece on the stand; false when it does not fit. */
	boolean putPiece(SuitSlot slot, ItemStack stack);

	/** Somebody works on what hangs here. @return whether there was something to repair */
	default boolean mendPiece(SuitSlot slot, int points) {
		ItemStack s = heldPiece(slot);
		if (s.isEmpty() || !dev.orbitwright.suit.SuitWear.mend(s, points)) return false;
		if (this instanceof MachineBlockEntity m) m.changed();
		return true;
	}

	boolean acceptsPieces();

	Vec3d piecePos(SuitSlot slot);
}
