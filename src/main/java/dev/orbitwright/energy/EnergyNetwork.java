package dev.orbitwright.energy;

import dev.orbitwright.registry.ModBlocks;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerBlockEntityEvents;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.util.*;

/** Finds what a machine is wired to. The search result is cached and only repeated when the wiring changed. */
public final class EnergyNetwork {
	public static final int CABLE_RATE = 5_000;
	private static final int MAX_CABLES = 2_048;
	private static volatile int version;

	/** Call whenever a cable or machine appears or disappears. */
	public static void changed() {
		version++;
	}

	public static void init() {
		ServerBlockEntityEvents.BLOCK_ENTITY_LOAD.register((be, world) -> {
			if (be instanceof EnergyNode) changed();
		});
		ServerBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register((be, world) -> {
			if (be instanceof EnergyNode) changed();
		});
	}

	public static final class Links {
		private int seen = -1;
		private List<EnergyNode> nodes = List.of();

		/** Every machine reachable from {@code pos} by direct contact or through cables. */
		public List<EnergyNode> get(ServerWorld world, BlockPos pos, EnergyNode self) {
			if (seen != version) {
				seen = version;
				nodes = search(world, pos, self);
			}
			return nodes;
		}
	}

	private static List<EnergyNode> search(ServerWorld world, BlockPos start, EnergyNode self) {
		Set<EnergyNode> found = Collections.newSetFromMap(new IdentityHashMap<>());
		List<EnergyNode> ordered = new ArrayList<>();
		Set<BlockPos> seen = new HashSet<>();
		Deque<BlockPos> queue = new ArrayDeque<>();
		seen.add(start);
		queue.add(start);
		int cables = 0;
		while (!queue.isEmpty()) {
			BlockPos p = queue.poll();
			for (Direction d : Direction.values()) {
				BlockPos n = p.offset(d);
				if (!world.isChunkLoaded(n.getX() >> 4, n.getZ() >> 4) || !seen.add(n)) continue;
				if (world.getBlockState(n).isOf(ModBlocks.POWER_CABLE)) {
					if (++cables <= MAX_CABLES) queue.add(n);
					continue;
				}
				EnergyNode node = EnergyNode.SIDED.find(world, n, d.getOpposite());
				if (node != null && node != self && found.add(node)) ordered.add(node);
			}
		}
		return ordered;
	}

	/** Generators feed consumers first and storage with the rest; storage only feeds consumers. */
	public static int push(ServerWorld world, BlockPos pos, EnergyNode from, Links links, int max) {
		int left = Math.min(max, from.stored()), sent = 0;
		if (left <= 0) return 0;
		List<EnergyNode> nodes = links.get(world, pos, from);
		for (EnergyNode.Role role : from.role() == EnergyNode.Role.GENERATOR ? new EnergyNode.Role[]{EnergyNode.Role.CONSUMER, EnergyNode.Role.STORAGE} : new EnergyNode.Role[]{EnergyNode.Role.CONSUMER}) {
			int open = 0;
			for (EnergyNode n : nodes) if (n.role() == role && n.stored() < n.capacity()) open++;
			for (EnergyNode n : nodes) {
				if (left <= 0 || open == 0) break;
				if (n.role() != role || n.stored() >= n.capacity()) continue;
				int given = n.insert(Math.max(1, left / open--));
				left -= given;
				sent += given;
			}
		}
		if (sent > 0) from.extract(sent);
		return sent;
	}
}
