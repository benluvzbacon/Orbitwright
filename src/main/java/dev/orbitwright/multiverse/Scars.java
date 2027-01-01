package dev.orbitwright.multiverse;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.nbt.NbtList;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Patches of another Earth that stay behind when two of them have met. Only bare, natural ground is exchanged, never anywhere near
 * something with a block entity, and what was there before is written down so that it can be put back.
 */
final class Scars {
	private static final int LIMIT = 9000, CLEAR = 18;

	private record Old(RegistryKey<World> world, BlockPos pos, BlockState before, Block now) { }

	private final Map<Long, List<Old>> old = new LinkedHashMap<>();
	private int count;

	int count() {
		return count;
	}

	private static boolean natural(BlockState s) {
		return s.isIn(BlockTags.DIRT) || s.isIn(BlockTags.BASE_STONE_OVERWORLD) || s.isIn(BlockTags.SAND) || s.isIn(BlockTags.TERRACOTTA) || s.isOf(Blocks.GRAVEL) || s.isOf(Blocks.SNOW_BLOCK) || s.isOf(Blocks.SANDSTONE) || s.isOf(Blocks.CLAY);
	}

	private static boolean alone(ServerWorld w, BlockPos at, int r) {
		for (int x = at.getX() - r - CLEAR >> 4; x <= at.getX() + r + CLEAR >> 4; x++) for (int z = at.getZ() - r - CLEAR >> 4; z <= at.getZ() + r + CLEAR >> 4; z++) {
			if (!w.isChunkLoaded(x, z)) return false;
			for (BlockPos b : w.getChunk(x, z).getBlockEntityPositions()) if (Math.abs(b.getX() - at.getX()) < r + CLEAR && Math.abs(b.getZ() - at.getZ()) < r + CLEAR) return false;
		}
		BlockPos spawn = w.getSpawnPos();
		return Math.abs(spawn.getX() - at.getX()) > r + 12 || Math.abs(spawn.getZ() - at.getZ()) > r + 12;
	}

	/** Leaves some patches around everybody who is there. @return how many */
	int leave(ServerWorld w, Earth from, Random random) {
		int made = 0;
		BlockState ground = Lands.ground(from), glow = Lands.ore(from);
		for (ServerPlayerEntity p : w.getPlayers()) for (int n = 0, tries = 0; n < 5 && tries < 24 && count < LIMIT; tries++) {
			double a = random.nextDouble() * Math.PI * 2, far = 26 + random.nextDouble() * 60;
			int x = MathHelper.floor(p.getX() + Math.cos(a) * far), z = MathHelper.floor(p.getZ() + Math.sin(a) * far), r = 3 + random.nextInt(4);
			BlockPos top = new BlockPos(x, 0, z);
			if (Multiverse.get(w.getServer()).anchored(w, x, p.getY(), z)) continue;
			if (!w.isChunkLoaded(x >> 4, z >> 4)) continue;
			top = w.getTopPosition(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, top).down();
			if (!natural(w.getBlockState(top)) || !alone(w, top, r)) continue;
			for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
				BlockPos on = w.getTopPosition(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, top.add(dx, 0, dz)).down();
				if (Math.abs(on.getY() - top.getY()) > 5) continue;
				for (int dy = 0; dy > -3; dy--) {
					BlockPos q = on.up(dy);
					BlockState s = w.getBlockState(q);
					if (dx * dx + dz * dz + dy * dy * 4 > (r - .4 + random.nextDouble()) * r || !natural(s)) continue;
					BlockState to = random.nextInt(14) == 0 ? glow : ground;
					old.computeIfAbsent(ChunkPos.toLong(q), k -> new ArrayList<>()).add(new Old(w.getRegistryKey(), q.toImmutable(), s, to.getBlock()));
					count++;
					w.setBlockState(q, to, Block.NOTIFY_LISTENERS);
				}
			}
			n++;
			made++;
		}
		return made;
	}

	/** Puts everything back that nobody has touched since. @return blocks that were put back */
	int restore(MinecraftServer server) {
		int n = 0;
		for (List<Old> chunk : old.values()) for (Old o : chunk) {
			ServerWorld w = server.getWorld(o.world);
			if (w == null || !w.getBlockState(o.pos).isOf(o.now)) continue;
			w.setBlockState(o.pos, o.before, Block.NOTIFY_LISTENERS);
			n++;
		}
		old.clear();
		count = 0;
		return n;
	}

	NbtList write() {
		NbtList l = new NbtList();
		for (List<Old> chunk : old.values()) for (Old o : chunk) {
			NbtCompound n = new NbtCompound();
			n.putString("world", o.world.getValue().toString());
			n.putLong("pos", o.pos.asLong());
			n.put("before", NbtHelper.fromBlockState(o.before));
			n.putString("now", net.minecraft.registry.Registries.BLOCK.getId(o.now).toString());
			l.add(n);
		}
		return l;
	}

	void read(NbtList l, RegistryWrapper.WrapperLookup lookup) {
		var blocks = lookup.getWrapperOrThrow(RegistryKeys.BLOCK);
		for (NbtElement e : l) {
			NbtCompound n = (NbtCompound) e;
			Identifier w = Identifier.tryParse(n.getString("world")), now = Identifier.tryParse(n.getString("now"));
			if (w == null || now == null) continue;
			BlockPos p = BlockPos.fromLong(n.getLong("pos"));
			old.computeIfAbsent(ChunkPos.toLong(p), k -> new ArrayList<>()).add(new Old(RegistryKey.of(RegistryKeys.WORLD, w), p, NbtHelper.toBlockState(blocks, n.getCompound("before")), net.minecraft.registry.Registries.BLOCK.get(now)));
			count++;
		}
	}
}
