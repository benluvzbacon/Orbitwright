package dev.orbitwright.multiverse;

import dev.orbitwright.entity.RiftEntity;
import dev.orbitwright.registry.ModSounds;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.GlobalPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import net.minecraft.world.TeleportTarget;
import org.jetbrains.annotations.Nullable;

/** The way from one Earth to another. */
public final class Gates {
	/** Takes somebody through. A way back always stands where they come out. */
	public static boolean cross(Entity e, Earth to, @Nullable GlobalPos exact) {
		if (!(e.getWorld() instanceof ServerWorld from)) return false;
		ServerWorld w = from.getServer().getWorld(exact != null ? exact.dimension() : to.world());
		Earth here = Earth.of(from.getRegistryKey());
		if (w == null || w == from) return false;
		Vec3d at;
		if (exact != null) at = Vec3d.ofBottomCenter(stand(w, exact.pos()));
		else {
			BlockPos p = land(w, MathHelper.floor(e.getX()), MathHelper.floor(e.getZ()));
			RiftEntity back = w.getEntitiesByClass(RiftEntity.class, new Box(p).expand(48, 200, 48), r -> r.kind() == RiftEntity.Kind.RETURN).stream().findFirst().orElse(null);
			if (back == null) {
				back = RiftEntity.make(w, Vec3d.ofBottomCenter(p).add(0, 0, -5), RiftEntity.Kind.RETURN, here == null ? Earth.HOME : here, -1);
				w.spawnEntity(back);
			}
			Vec3d in = Vec3d.fromPolar(0, e.getYaw()).multiply(-3.5);                 // in front of this gate, not inside it
			back.leadsTo(GlobalPos.create(from.getRegistryKey(), BlockPos.ofFloored(e.getPos().add(in))));
			at = Vec3d.ofBottomCenter(p);
		}
		from.playSound(null, e.getX(), e.getY(), e.getZ(), ModSounds.GATE_CROSS, SoundCategory.PLAYERS, 1, 1);
		float yaw = e.getYaw(), pitch = e.getPitch();
		e.setPortalCooldown(60);
		if (e instanceof ServerPlayerEntity p) {
			p.teleport(w, at.x, at.y, at.z, yaw, pitch);
			p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING, 100, 0, false, false));
			if (to.alternate()) dev.orbitwright.space.Space.grant(p, "other_earth");
			Multiverse.join(p);
		} else if (e.teleportTo(new TeleportTarget(w, at, Vec3d.ZERO, yaw, pitch, TeleportTarget.NO_OP)) == null) return false;
		w.playSound(null, at.x, at.y, at.z, ModSounds.GATE_CROSS, SoundCategory.PLAYERS, 1, 1.1f);
		return true;
	}

	/** Home, before the Earth under somebody's feet is gone. */
	static void rescue(ServerPlayerEntity p) {
		ServerWorld home = Homes.world(p.server);
		BlockPos bed = p.getSpawnPointPosition();
		ServerWorld w = bed != null && p.server.getWorld(p.getSpawnPointDimension()) instanceof ServerWorld s && !(Earth.of(s.getRegistryKey()) instanceof Earth e && e.alternate()) ? s : home;
		BlockPos at = stand(w, w == home && bed == null ? home.getSpawnPos() : bed == null ? home.getSpawnPos() : bed);
		p.teleport(w, at.getX() + .5, at.getY(), at.getZ() + .5, p.getYaw(), p.getPitch());
		unharmed(p, 200);
		p.sendMessage(net.minecraft.text.Text.translatable("message.orbitwright.rescued").withColor(0xFFC860), false);
		Multiverse.join(p);
	}

	static BlockPos stand(ServerWorld w, BlockPos p) {
		w.getChunk(p.getX() >> 4, p.getZ() >> 4);
		for (int y = 0; y < 24; y++) if (free(w, p.up(y))) return p.up(y);
		return w.getTopPosition(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, p);
	}

	private static boolean free(ServerWorld w, BlockPos p) {
		return w.getBlockState(p).getCollisionShape(w, p).isEmpty() && w.getBlockState(p.up()).getCollisionShape(w, p.up()).isEmpty() && w.getFluidState(p).isEmpty();
	}

	/** Dry, level ground near a place; where there is none, a small island is laid. */
	public static BlockPos land(ServerWorld w, int x, int z) {
		for (int ring = 0; ring < 7; ring++) for (int i = 0, n = Math.max(1, ring * 6); i < n; i++) {
			double a = i * Math.PI * 2 / n;
			int px = x + (int) (Math.cos(a) * ring * 14), pz = z + (int) (Math.sin(a) * ring * 14);
			w.getChunk(px >> 4, pz >> 4);
			BlockPos p = w.getTopPosition(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, new BlockPos(px, 0, pz));
			if (good(w, p) && good(w, p.add(0, 0, -5))) return p;
		}
		BlockPos p = new BlockPos(x, Math.max(w.getSeaLevel(), 48) + 1, z);
		Earth e = Earth.of(w.getRegistryKey());
		BlockState rock = e == null ? Blocks.STONE.getDefaultState() : Lands.rock(e);
		for (int dx = -4; dx <= 4; dx++) for (int dz = -8; dz <= 4; dz++) {
			w.setBlockState(p.add(dx, -1, dz), rock, Block.NOTIFY_LISTENERS);
			for (int dy = 0; dy < 4; dy++) w.setBlockState(p.add(dx, dy, dz), Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
		}
		return p;
	}

	private static boolean good(ServerWorld w, BlockPos p) {
		int lo = 999, hi = -999;
		for (int dx = -2; dx <= 2; dx += 2) for (int dz = -2; dz <= 2; dz += 2) {
			w.getChunk(p.getX() + dx >> 4, p.getZ() + dz >> 4);
			BlockPos q = w.getTopPosition(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, p.add(dx, 0, dz)).down();
			BlockState s = w.getBlockState(q);
			if (!s.getFluidState().isEmpty() || s.getFluidState().isIn(FluidTags.LAVA) || s.isOf(Blocks.MAGMA_BLOCK) || s.isOf(Blocks.POWDER_SNOW)) return false;
			lo = Math.min(lo, q.getY());
			hi = Math.max(hi, q.getY());
		}
		return hi - lo <= 3 && lo > w.getBottomY() + 8 && lo < 220;
	}

	static void unharmed(LivingEntity e, int ticks) {
		e.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, ticks, 4, false, false));
		e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING, ticks, 0, false, false));
	}
}
