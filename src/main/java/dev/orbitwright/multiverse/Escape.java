package dev.orbitwright.multiverse;

import dev.orbitwright.config.OwConfig;
import dev.orbitwright.entity.StarshipEntity;
import dev.orbitwright.net.OwNetworking;
import dev.orbitwright.space.PlanetMap;
import dev.orbitwright.space.Space;
import dev.orbitwright.suit.SuitFlag;
import dev.orbitwright.suit.SuitManager;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.TeleportTarget;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Whoever is in space when two Earths meet gets away, and finds another Earth where the old one was. */
public final class Escape {
	private static final Set<UUID> AWAY = new HashSet<>();
	/** Number of the Earth that is being made ready; 0 when there is none. */
	private static int next;

	/** Off the ground for good: in orbit, on the way to the Moon, on the Moon. */
	public static boolean outside(ServerPlayerEntity p) {
		return Space.zone(p) != Space.Zone.AIR;
	}

	static boolean escaped(ServerPlayerEntity p) {
		return AWAY.contains(p.getUuid()) || outside(p);
	}

	/** Every tick of a collapse of the Earth people live on. */
	static void tick(MinecraftServer server, int t) {
		if (t == 1) clear();
		if (t < Outcome.TOUCH) return;
		if (t == Outcome.TOUCH) for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) if (outside(p) && AWAY.add(p.getUuid())) OwNetworking.notice(p, "notice.orbitwright.escaped", false);
		if (t % 20 == 0) for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) if (AWAY.contains(p.getUuid())) Gates.unharmed(p, 60);
		if (next == 0 && t >= Outcome.WHITE && server.getPlayerManager().getPlayerList().stream().anyMatch(Escape::escaped)) {
			ServerWorld w = Homes.create(server);                           // early, so that land and chart are there when somebody arrives
			next = Homes.number(w.getRegistryKey());
			BlockPos at = w.getSpawnPos();
			PlanetMap.prepare(w, at.getX(), at.getZ());
		}
	}

	/** The old Earth is gone. @return whether anybody has gone on to another one */
	static boolean finish(MinecraftServer server) {
		List<ServerPlayerEntity> all = new ArrayList<>();
		for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) if (escaped(p)) all.add(p);
		int number = next;
		clear();
		if (all.isEmpty()) return false;
		if (number == 0) number = Homes.number(Homes.create(server).getRegistryKey());
		Homes.settle(server, number);
		for (ServerPlayerEntity p : all) arrive(p, number);
		return true;
	}

	private static void arrive(ServerPlayerEntity p, int number) {
		ServerWorld w = p.server.getWorld(Homes.key(number));
		if (w == null) return;
		// the bed is gone with the house it stood in
		if (Homes.is(p.getSpawnPointDimension()) && p.getSpawnPointDimension() != w.getRegistryKey()) p.setSpawnPoint(w.getRegistryKey(), null, 0, false, false);
		if (Homes.is(p.getWorld())) move(p, w, over(w, p.getY()), p.getVelocity());
		SuitManager.charge(p, Integer.MAX_VALUE / 2);
		p.setAir(p.getMaxAir());
		p.extinguish();
		p.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 400, 4, false, false));
		p.addExperience(500);
		Space.grant(p, "new_earth");
		Multiverse.join(p);
		tell(p, number, w);
	}

	static void tell(ServerPlayerEntity p, int number, ServerWorld w) {
		p.sendMessage(Text.translatable("message.orbitwright.new_earth", number, Text.literal(String.valueOf(w.getSeed())).formatted(Formatting.GREEN)).withColor(0x8FE3FF), false);
	}

	/** High over the place where people begin on that Earth, as high as somebody is now. */
	private static Vec3d over(ServerWorld w, double y) {
		BlockPos at = w.getSpawnPos();
		return new Vec3d(at.getX() + .5, MathHelper.clamp(y, OwConfig.spaceAltitude() + 320, OwConfig.spaceAltitude() + 1600), at.getZ() + .5);
	}

	private static void move(ServerPlayerEntity p, ServerWorld w, Vec3d at, Vec3d speed) {
		if (StarshipEntity.of(p) instanceof StarshipEntity ship) {
			if (ship.pilot() == p) ship.travel(w, at, speed, p.getYaw(), MathHelper.clamp(p.getPitch(), -80, 80));
			return;                                                         // the crew goes where the ship goes
		}
		boolean flying = SuitFlag.FLYING.on(p), hover = SuitFlag.HOVER.on(p), wings = p.getAbilities().flying;
		if (p.teleportTo(new TeleportTarget(w, at, speed, p.getYaw(), p.getPitch(), TeleportTarget.NO_OP)) == null) return;
		SuitFlag.FLYING.set(p, flying);
		SuitFlag.HOVER.set(p, hover);
		if (wings && p.getAbilities().allowFlying) {
			p.getAbilities().flying = true;
			p.sendAbilitiesUpdate();
		}
		p.fallDistance = 0;
		p.networkHandler.sendPacket(new EntityVelocityUpdateS2CPacket(p.getId(), speed));
	}

	/** Takes somebody to another Earth of this save, to its first place or to where their bed stands there. It is home from then on. */
	public static boolean go(ServerPlayerEntity p, int number) {
		ServerWorld w = p.server.getWorld(Homes.key(number));
		if (w == null) return false;
		Homes.settle(p.server, number);
		BlockPos at = p.getSpawnPointPosition() != null && p.getSpawnPointDimension() == w.getRegistryKey() ? Gates.stand(w, p.getSpawnPointPosition()) : Gates.stand(w, Homes.spawn(w));
		move(p, w, Vec3d.ofBottomCenter(at), Vec3d.ZERO);
		Multiverse.join(p);
		tell(p, number, w);
		return true;
	}

	public static void clear() {
		AWAY.clear();
		next = 0;
	}

	private Escape() {}
}
