package dev.orbitwright.orbital;

import dev.orbitwright.cinema.Deployments;
import dev.orbitwright.config.OwConfig;
import dev.orbitwright.entity.OrbitalPodEntity;
import dev.orbitwright.item.SuitPieceItem;
import dev.orbitwright.net.OrbitalStatusPayload;
import dev.orbitwright.net.OwNetworking;
import dev.orbitwright.registry.ModComponents;
import dev.orbitwright.registry.ModItems;
import dev.orbitwright.registry.ModSounds;
import dev.orbitwright.research.ResearchState;
import dev.orbitwright.suit.SuitLoadout;
import dev.orbitwright.suit.SuitManager;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
import net.minecraft.block.BlockState;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.Heightmap;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** CRADLE: the satellite that carries a Mammoth for every pilot with an uplink. */
public final class Orbital {
	/** Landing sites are looked for this far around the pilot. */
	public static final int RANGE = 40;

	public enum Status { READY, EMPTY, LOCKED, NO_SKY, NO_SITE, INBOUND, SERVICING }

	private static OrbitalPodEntity pod(ServerPlayerEntity p) {
		for (ServerWorld w : p.server.getWorlds()) for (OrbitalPodEntity e : w.getEntitiesByType(net.minecraft.util.TypeFilter.instanceOf(OrbitalPodEntity.class), e -> !e.isRemoved() && e.belongsTo(p) && e.phase() != OrbitalPodEntity.Phase.DEPARTING)) return e;
		return null;
	}

	/** The first use of a new uplink registers the suit that was built with it. */
	public static void link(ServerPlayerEntity p, ItemStack uplink) {
		if (uplink.contains(ModComponents.LINKED) || !ResearchState.get(p.server).isUnlocked(p.getUuid(), SuitType.MK_44) && !p.isCreative()) return;
		OrbitalState s = OrbitalState.get(p.server);
		if (s.peek(p.getUuid()) != null || pod(p) != null) return;
		uplink.set(ModComponents.LINKED, p.getUuid());
		List<ItemStack> suit = new ArrayList<>();
		for (SuitSlot slot : SuitSlot.VALUES) {
			ItemStack piece = ModItems.charged(ModItems.piece(SuitType.MK_44, slot));
			piece.set(ModComponents.OWNER, p.getUuid());
			suit.add(piece);
		}
		s.store(p.getUuid(), suit);
	}

	public static Status status(ServerPlayerEntity p, @Nullable BlockPos site) {
		if (!ResearchState.get(p.server).isUnlocked(p.getUuid(), SuitType.MK_44) && !p.isCreative()) return Status.LOCKED;
		if (pod(p) != null) return Status.INBOUND;
		if (OrbitalState.get(p.server).peek(p.getUuid()) == null) return Status.EMPTY;
		if (p.getItemCooldownManager().isCoolingDown(ModItems.UPLINK)) return Status.SERVICING;
		if (p.getWorld().getDimension().hasCeiling() || !p.getWorld().getDimension().hasSkyLight()) return Status.NO_SKY;
		return site == null ? Status.NO_SITE : Status.READY;
	}

	/** Opens the targeting interface, or refreshes it for another site. */
	public static void show(ServerPlayerEntity p, @Nullable BlockPos wanted) {
		BlockPos site = findSite(p.getServerWorld(), p.getBlockPos(), wanted == null ? p.getBlockPos().offset(Direction.fromRotation(p.getYaw()), 5) : wanted);
		List<ItemStack> bay = OrbitalState.get(p.server).peek(p.getUuid());
		int energy = 0, capacity = 0, worst = 100;
		if (bay != null) for (ItemStack s : bay) {
			energy += SuitPieceItem.energy(s);
			capacity += SuitPieceItem.capacity(s);
			if (s.isDamageable()) worst = Math.min(worst, 100 - 100 * s.getDamage() / s.getMaxDamage());
		}
		OwNetworking.send(p, new OrbitalStatusPayload(status(p, site), site == null ? p.getBlockPos() : site, capacity == 0 ? 0 : (int) (100L * energy / capacity), bay == null ? 0 : worst, SuitLoadout.of(p).isComplete(SuitType.MK_44) && bay == null));
	}

	public static boolean deploy(ServerPlayerEntity p, BlockPos wanted) {
		if (Deployments.busy(p) || !p.isAlive() || p.isSpectator()) return false;
		if (!hasUplink(p)) return false;
		ServerWorld w = p.getServerWorld();
		BlockPos site = findSite(w, p.getBlockPos(), wanted);
		Status s = status(p, site);
		if (s != Status.READY) {
			show(p, wanted);
			return false;
		}
		List<ItemStack> suit = OrbitalState.get(p.server).take(p.getUuid());
		// it comes in across the pilot's view and ends up facing them
		double dx = p.getX() - site.getX() - .5, dz = p.getZ() - site.getZ() - .5;
		float facing = dx * dx + dz * dz < 1 ? p.getYaw() + 180 : (float) Math.toDegrees(Math.atan2(-dx, dz));
		w.spawnEntity(new OrbitalPodEntity(w, p, site, Math.round(facing / 45) * 45f, facing + 180 + 38, suit));
		p.playSoundToPlayer(ModSounds.ORBITAL_REQUEST, SoundCategory.PLAYERS, 1f, 1f);
		dev.orbitwright.quest.QuestEngine.happened(p, "orbital_drop");
		OwNetworking.notice(p, "notice.orbitwright.orbital_inbound", false);
		return true;
	}

	/** Sends a worn Mammoth back up, where it is repaired and charged. */
	public static boolean recall(ServerPlayerEntity p) {
		SuitLoadout l = SuitLoadout.of(p);
		if (Deployments.busy(p) || !hasUplink(p) || !l.isComplete(SuitType.MK_44) || OrbitalState.get(p.server).peek(p.getUuid()) != null || pod(p) != null) return false;
		if (p.getWorld().getDimension().hasCeiling()) {
			OwNetworking.notice(p, "notice.orbitwright.no_sky", true);
			return false;
		}
		List<ItemStack> suit = new ArrayList<>();
		for (ItemStack s : l.pieces()) suit.add(service(s.copy()));
		p.getServerWorld().spawnEntity(OrbitalPodEntity.departing(p));
		SuitManager.setLoadout(p, SuitLoadout.EMPTY);
		OrbitalState.get(p.server).store(p.getUuid(), suit);
		Deployments.climbOut(p, p.bodyYaw);
		p.getItemCooldownManager().set(ModItems.UPLINK, (int) Math.ceil(600 * OwConfig.get().abilityCooldown));
		SuitManager.sound(p, ModSounds.POD_OPEN, 1f, 1.2f);
		OwNetworking.notice(p, "notice.orbitwright.orbital_return", false);
		return true;
	}

	public static ItemStack service(ItemStack s) {
		if (s.isDamageable()) dev.orbitwright.suit.SuitWear.mend(s, s.getMaxDamage());
		int cap = SuitPieceItem.capacity(s);
		if (cap > 0) s.set(ModComponents.ENERGY, cap);
		return s;
	}

	private static boolean hasUplink(ServerPlayerEntity p) {
		return p.isCreative() || p.getInventory().containsAny(s -> s.isOf(ModItems.UPLINK));
	}

	// ------------------------------------------------------------------ landing sites

	/**
	 * The best place near {@code wanted}: level ground under open sky, big enough for the machine, not in water and not on
	 * leaves. Nothing is ever cleared away for a landing. Null when there is none in range.
	 */
	@Nullable
	public static BlockPos findSite(ServerWorld w, BlockPos pilot, BlockPos wanted) {
		int wx = Math.clamp(wanted.getX(), pilot.getX() - RANGE, pilot.getX() + RANGE), wz = Math.clamp(wanted.getZ(), pilot.getZ() - RANGE, pilot.getZ() + RANGE);
		BlockPos best = null;
		double score = 1e9;
		for (int r = 0; r <= RANGE && (best == null || r <= Math.sqrt(score) + 1); r++) for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz += Math.abs(dx) == r ? 1 : Math.max(1, 2 * r)) {
			int x = wx + dx, z = wz + dz;
			if (Math.max(Math.abs(x - pilot.getX()), Math.abs(z - pilot.getZ())) > RANGE + 4) continue;
			double d = dx * dx + dz * dz;
			if (d >= score || !w.isChunkLoaded(ChunkPos.toLong(x >> 4, z >> 4))) continue;
			int y = w.getTopY(Heightmap.Type.MOTION_BLOCKING, x, z);
			if (Math.max(Math.abs(x - pilot.getX()), Math.abs(z - pilot.getZ())) < 3 && Math.abs(y - pilot.getY()) < 6) continue;      // not on the pilot's head
			if (Math.abs(y - pilot.getY()) > 24) d += 400;                                                                              // a roof far above is a last resort
			if (d < score && level(w, x, y, z)) {
				score = d;
				best = new BlockPos(x, y, z);
			}
		}
		return best;
	}

	private static boolean level(ServerWorld w, int x, int y, int z) {
		if (y <= w.getBottomY() + 1 || y > w.getTopY() - 8) return false;
		for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
			if (!w.isChunkLoaded(ChunkPos.toLong(x + dx >> 4, z + dz >> 4))) return false;
			boolean core = Math.abs(dx) < 2 && Math.abs(dz) < 2;
			int h = w.getTopY(Heightmap.Type.MOTION_BLOCKING, x + dx, z + dz);
			if (h > y + (core ? 0 : 1) || h < y - (core ? 0 : 2)) return false;
			if (!core) continue;
			BlockPos ground = new BlockPos(x + dx, y - 1, z + dz);
			BlockState s = w.getBlockState(ground);
			if (!s.getFluidState().isEmpty() || s.isIn(BlockTags.LEAVES) || !net.minecraft.block.Block.sideCoversSmallSquare(w, ground, Direction.UP)) return false;
		}
		return true;
	}
}
