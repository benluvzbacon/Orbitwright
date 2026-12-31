package dev.orbitwright.energy;

import dev.orbitwright.Orbitwright;
import net.fabricmc.fabric.api.lookup.v1.block.BlockApiLookup;
import net.minecraft.util.math.Direction;

/** Anything that holds suit energy (SE). Exposed through a Fabric API lookup so other mods can connect too. */
public interface EnergyNode {
	BlockApiLookup<EnergyNode, Direction> SIDED = BlockApiLookup.get(Orbitwright.id("energy"), EnergyNode.class, Direction.class);

	enum Role { GENERATOR, STORAGE, CONSUMER }

	Role role();

	int stored();

	int capacity();

	/** Accepts up to {@code max}; returns the amount accepted. */
	int insert(int max);

	/** Gives up to {@code max}; returns the amount given. */
	int extract(int max);
}
