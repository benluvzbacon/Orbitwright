package dev.orbitwright.space;

import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.block.BedBlock;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Loaded life support units. Each keeps the air around itself fit to breathe. */
public final class LifeSupport {
	public static final double RANGE = 12;
	private static final Map<RegistryKey<World>, Set<BlockPos>> UNITS = new HashMap<>();

	public static void add(World world, BlockPos pos) {
		if (!world.isClient) UNITS.computeIfAbsent(world.getRegistryKey(), k -> new HashSet<>()).add(pos.toImmutable());
	}

	public static void remove(World world, BlockPos pos) {
		Set<BlockPos> units = world.isClient ? null : UNITS.get(world.getRegistryKey());
		if (units != null) units.remove(pos);
	}

	/** On the Moon it is always the same time of day, so nobody can sleep. A bed with air around it still marks the way home. */
	public static void init() {
		UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
			if (world.getRegistryKey() != Voyage.MOON || player.isSpectator() || !(world.getBlockState(hit.getBlockPos()).getBlock() instanceof BedBlock)) return ActionResult.PASS;
			if (player.shouldCancelInteraction() && !player.getMainHandStack().isEmpty()) return ActionResult.PASS;
			if (player instanceof ServerPlayerEntity p) {
				if (covers(p.getServerWorld(), hit.getBlockPos().toCenterPos())) p.setSpawnPoint(Voyage.MOON, hit.getBlockPos(), p.getYaw(), false, true);
				else p.sendMessage(Text.translatable("message.orbitwright.no_air_here"), true);
			}
			return ActionResult.success(world.isClient);
		});
	}

	static boolean covers(ServerWorld world, Vec3d at) {
		Set<BlockPos> units = UNITS.get(world.getRegistryKey());
		if (units == null) return false;
		for (BlockPos u : units) if (u.toCenterPos().squaredDistanceTo(at) < RANGE * RANGE) return true;
		return false;
	}

	static void clear() {
		UNITS.clear();
	}

	private LifeSupport() {}
}
