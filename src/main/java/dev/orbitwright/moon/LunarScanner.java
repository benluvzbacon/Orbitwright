package dev.orbitwright.moon;

import dev.orbitwright.net.MoonPayload;
import dev.orbitwright.net.OwNetworking;
import dev.orbitwright.space.Journey;
import dev.orbitwright.space.Voyage;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructureSet;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Knows where the sites and the ways into the caves are, without creating a single chunk. */
public final class LunarScanner {
	/** What the scanner of a suit finds from the ground, in blocks. */
	public static final int RANGE = 1600;
	private static final Map<Long, BlockPos> SEATS = new ConcurrentHashMap<>();
	private static final BlockPos NOWHERE = new BlockPos(0, -9999, 0);
	private static long seatsOf;

	public static LunarTerrain terrain(ServerWorld moon) {
		return MoonChunkGenerator.terrain(moon.getChunkManager().getNoiseConfig());
	}

	/** The sites of one kind in the nine placement regions around a place, nearest first. */
	public static List<BlockPos> sites(ServerWorld moon, LunarSite kind, int x, int z) {
		if (!moon.getServer().getSaveProperties().getGeneratorOptions().shouldGenerateStructures()) return List.of();
		Registry<StructureSet> sets = moon.getRegistryManager().get(RegistryKeys.STRUCTURE_SET);
		LunarTerrain land = terrain(moon);
		if (seatsOf != moon.getSeed()) {
			SEATS.clear();
			seatsOf = moon.getSeed();
		}
		List<BlockPos> out = new ArrayList<>();
		for (ChunkPos chunk : kind.chunks(sets, moon.getSeed(), x >> 4, z >> 4)) {
			BlockPos seat = SEATS.computeIfAbsent(chunk.toLong() * 3 + kind.ordinal(), c -> kind.crowded(chunk, sets, moon.getSeed()) ? NOWHERE : kind.seat(chunk, land).pos());
			if (seat != NOWHERE) out.add(seat);
		}
		out.sort(Comparator.comparingDouble(p -> distance(p, x, z)));
		return out;
	}

	public static List<BlockPos> caves(ServerWorld moon, int x, int z) {
		LunarTerrain land = terrain(moon);
		List<BlockPos> out = new ArrayList<>();
		for (int i = -2; i <= 2; i++) for (int k = -2; k <= 2; k++) {
			LunarTerrain.Pit p = land.pitNear(x + i * 416, z + k * 416);
			if (p != null) out.add(new BlockPos(p.x(), p.top(), p.z()));
		}
		out.sort(Comparator.comparingDouble(p -> distance(p, x, z)));
		return out;
	}

	private static double distance(BlockPos p, double x, double z) {
		return (p.getX() - x) * (p.getX() - x) + (p.getZ() - z) * (p.getZ() - z);
	}

	/** Where a first visitor comes down: in sight of the nearest foundry. */
	public static BlockPos landing(ServerWorld moon) {
		List<BlockPos> found = sites(moon, LunarSite.FACILITY, 0, 0);
		return found.isEmpty() ? BlockPos.ORIGIN : found.getFirst().add(0, 0, 34);
	}

	/** Tells a visitor about the ground and what stands on it. */
	public static void tick(ServerPlayerEntity p) {
		ServerWorld moon = p.server.getWorld(Voyage.MOON);
		if (moon == null) return;
		boolean there = p.getWorld() == moon;
		BlockPos goal = BlockPos.ofFloored(Journey.arrival(p, moon));
		int x = there ? p.getBlockX() : goal.getX(), z = there ? p.getBlockZ() : goal.getZ();
		List<MoonPayload.Mark> marks = new ArrayList<>();
		if (there) {
			for (LunarSite kind : LunarSite.values()) for (BlockPos s : sites(moon, kind, x, z).stream().limit(2).toList()) marks.add(new MoonPayload.Mark(kind.ordinal(), s));
			for (BlockPos c : caves(moon, x, z).stream().limit(2).toList()) marks.add(new MoonPayload.Mark(MoonPayload.CAVE, c));
			marks.removeIf(m -> distance(m.pos(), x, z) > (double) RANGE * RANGE);
		}
		OwNetworking.send(p, new MoonPayload(MoonChunkGenerator.seed(moon.getChunkManager().getNoiseConfig()), goal, marks));
	}

	private LunarScanner() {}
}
