package dev.orbitwright.space;

import dev.orbitwright.multiverse.Homes;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.orbitwright.config.OwConfig;
import dev.orbitwright.entity.StarshipEntity;
import dev.orbitwright.moon.LunarScanner;
import dev.orbitwright.net.OwNetworking;
import dev.orbitwright.registry.ModAttachments;
import dev.orbitwright.registry.ModSounds;
import dev.orbitwright.suit.SuitFlag;
import dev.orbitwright.suit.SuitManager;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.TeleportTarget;
import net.minecraft.world.World;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Takes pilots from Earth orbit to the Moon and back. Nobody is moved without having flown there. */
public final class Journey {
	/** Ticks the thrusters burn towards the Moon before the suit leaves orbit, and how exactly it must be aimed (cosine). */
	private static final int BURN = 60, SHIP_BURN = 34;
	private static final double AIM = Math.cos(Math.toRadians(14));
	/** Height on the Moon where its sky ends. */
	public static final int LUNAR_EDGE = 700;
	/** Distance from the course that is still fine, and where the guidance takes over for good. */
	private static final double LOOSE = 120, LOST = 260;

	private static final Map<UUID, Integer> BURNING = new HashMap<>(), IDLE = new HashMap<>();
	private static final Map<UUID, Space.Zone> TOLD = new HashMap<>();

	/** Places above the Earth and on the Moon the pilot departed from; NaN when there is none yet. */
	public record Log(double x, double z, double mx, double mz) {
		static final Log NEW = new Log(Double.NaN, Double.NaN, Double.NaN, Double.NaN);
		public static final Codec<Log> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.xmap(Double::parseDouble, String::valueOf).fieldOf("x").forGetter(Log::x), Codec.STRING.xmap(Double::parseDouble, String::valueOf).fieldOf("z").forGetter(Log::z),
				Codec.STRING.xmap(Double::parseDouble, String::valueOf).fieldOf("moon_x").forGetter(Log::mx), Codec.STRING.xmap(Double::parseDouble, String::valueOf).fieldOf("moon_z").forGetter(Log::mz)).apply(i, Log::new));
	}

	public static Log log(PlayerEntity p) {
		return p.getAttachedOrElse(ModAttachments.VOYAGE, Log.NEW);
	}

	/** Ticks of full thrust that take this pilot out of orbit. */
	public static int burn(PlayerEntity p) {
		return StarshipEntity.of(p) != null ? SHIP_BURN : BURN;
	}

	/** In a flying suit, or at the controls of the shuttle. */
	public static boolean flying(PlayerEntity p) {
		StarshipEntity ship = StarshipEntity.of(p);
		return ship != null ? ship.pilot() == p : SuitFlag.FLYING.on(p);
	}

	private static double speed(ServerPlayerEntity p) {
		StarshipEntity ship = StarshipEntity.of(p);
		return ship != null ? ship.speed() : SuitManager.speed(p);
	}

	/** Out of the atmosphere, thrusters at full power, nose on the Moon. The same test counts down on the pilot's display. */
	public static boolean burning(PlayerEntity p) {
		if (Space.zone(p) != Space.Zone.ORBIT || p.getY() < OwConfig.spaceAltitude() + 60 || !flying(p)) return false;
		StarshipEntity ship = StarshipEntity.of(p);
		return aimed(p) && (ship != null ? ship.boosting() : SuitFlag.BOOST.on(p) && Space.sealed(p));
	}

	/** Direction of the Moon from orbit: the higher the pilot, the lower it stands. */
	public static Vector3f moon(double y) {
		double sea = 62;
		return new Vector3f(Voyage.DIRECTION).mul(Cosmos.DISTANCE).sub(0, Cosmos.EARTH + (float) Cosmos.altitude(y - sea, OwConfig.spaceAltitude() - sea), 0).normalize();
	}

	public static boolean aimed(PlayerEntity p) {
		Vec3d look = p.getRotationVector();
		Vector3f seen = moon(p.getY());
		return look.x * seen.x + look.y * seen.y + look.z * seen.z > AIM;
	}

	static void tick(ServerPlayerEntity p, Space.Zone zone) {
		UUID id = p.getUuid();
		StarshipEntity ship = StarshipEntity.of(p);
		boolean carried = ship != null && ship.pilot() != p;                    // goes where the pilot goes
		if (zone == Space.Zone.ORBIT && burning(p)) {
			int t = BURNING.merge(id, 1, Integer::sum);
			if (t == 1) OwNetworking.notice(p, "notice.orbitwright.injection", false);
			if (t == burn(p) - 34) p.getWorld().playSoundFromEntity(null, p, ship != null ? ModSounds.SHIP_WARP : ModSounds.TRANS_LUNAR, SoundCategory.PLAYERS, 1.4f, 1);
			if (t >= burn(p)) {
				BURNING.remove(id);
				Log l = log(p);
				p.setAttached(ModAttachments.VOYAGE, new Log(p.getX(), p.getZ(), l.mx, l.mz));
				send(p, Voyage.DEEP, Voyage.point(.004), Voyage.heading(0).multiply(Math.clamp(speed(p), 1.2, 3.6)));
			}
		} else BURNING.remove(id);
		if ((zone == Space.Zone.DEEP || zone == Space.Zone.MOON) && (p.age % 100 == 0 || !TOLD.containsKey(id) || TOLD.get(id) != zone)) {
			TOLD.put(id, zone);
			LunarScanner.tick(p);
		}
		if (zone == Space.Zone.DEEP && !carried) deep(p);
		else IDLE.remove(id);
		if (zone == Space.Zone.MOON && p.getY() > LUNAR_EDGE && !p.isSpectator() && !carried) {
			Log l = log(p);
			p.setAttached(ModAttachments.VOYAGE, new Log(l.x, l.z, p.getX(), p.getZ()));
			send(p, Voyage.DEEP, Voyage.point(.985), Voyage.heading(.985).multiply(-Math.clamp(speed(p), .8, 3.6)));
		}
	}

	private static void deep(ServerPlayerEntity p) {
		if (p.isSpectator()) return;
		double s = Voyage.progress(p.getPos());
		if (s >= 1) {
			arrive(p);
			return;
		}
		if (s <= -.004) {
			ServerWorld earth = Homes.world(p.server);
			Log l = log(p);
			BlockPos spawn = earth.getSpawnPos();
			double x = Double.isNaN(l.x) ? spawn.getX() : l.x, z = Double.isNaN(l.z) ? spawn.getZ() : l.z;
			// out of reach of the point where the way to the Moon begins, on the way down
			send(p, earth.getRegistryKey(), new Vec3d(x, OwConfig.spaceAltitude() + 420, z), Voyage.heading(0).multiply(-Math.clamp(speed(p), .8, 1.6)));
			return;
		}
		Vec3d off = p.getPos().subtract(Voyage.point(s));
		double far = off.length();
		if (far > LOST) {                                                  // nothing out there: the guidance brings the pilot back
			Vec3d to = Voyage.point(s).add(off.multiply(LOOSE / far));
			if (StarshipEntity.of(p) instanceof StarshipEntity ship) ship.travel(p.getServerWorld(), to.subtract(0, 1, 0), Vec3d.ZERO, ship.getYaw(), ship.getPitch());
			else p.teleport(p.getServerWorld(), to.x, to.y, to.z, p.getYaw(), p.getPitch());
			OwNetworking.notice(p, "notice.orbitwright.course", true);
		} else if (far > LOOSE && p.age % 40 == 0) OwNetworking.notice(p, "notice.orbitwright.course", true);
		// without thrust one would drift between the worlds for ever
		boolean idle = !flying(p) && !p.getAbilities().flying && !p.isFallFlying();
		int t = idle ? IDLE.merge(p.getUuid(), 1, Integer::sum) : 0;
		if (!idle) IDLE.remove(p.getUuid());
		if (t < 160) return;
		if (t == 160) OwNetworking.notice(p, "notice.orbitwright.drift", true);
		Vec3d v = Voyage.heading(s).multiply(s > .72 ? 1.6 : -1.6).subtract(off.multiply(.01));
		p.setVelocity(p.getVelocity().lerp(v, .08));
		p.networkHandler.sendPacket(new EntityVelocityUpdateS2CPacket(p));
	}

	/** Falls towards the place left last time, or towards the first sign of people on a first visit. */
	private static void arrive(ServerPlayerEntity p) {
		ServerWorld moon = p.server.getWorld(Voyage.MOON);
		if (moon == null) return;
		// what the pilot is beside the course stays the same beside the new one, so nothing in view jumps
		Vec3d off = p.getPos().subtract(Voyage.point(1)), way = Voyage.heading(1);
		send(p, Voyage.MOON, arrival(p, moon).add(off.x, MathHelper.clamp(off.y, -120, 40), off.z), way.multiply(MathHelper.clamp(speed(p), .6, StarshipEntity.of(p) != null ? 3 : 2)));
	}

	/** Point high above the Moon where this pilot's way ends. */
	public static Vec3d arrival(ServerPlayerEntity p, ServerWorld moon) {
		Log l = log(p);
		double x, z;
		if (Double.isNaN(l.mx)) {
			BlockPos goal = LunarScanner.landing(moon);
			x = goal.getX() + .5;
			z = goal.getZ() + .5;
		} else {
			x = l.mx;
			z = l.mz;
		}
		Vec3d way = Voyage.heading(1);
		double high = LUNAR_EDGE - 60, run = (high - 90) / Math.max(.3, -way.y);
		return new Vec3d(x - way.x * run, high, z - way.z * run);
	}

	private static void send(ServerPlayerEntity p, RegistryKey<World> to, Vec3d at, Vec3d speed) {
		ServerWorld world = p.server.getWorld(to);
		if (world == null) return;
		if (StarshipEntity.of(p) instanceof StarshipEntity ship) {
			ship.travel(world, at, speed, p.getYaw(), MathHelper.clamp(p.getPitch(), -80, 80));
			return;
		}
		boolean flying = SuitFlag.FLYING.on(p), boost = SuitFlag.BOOST.on(p), hover = SuitFlag.HOVER.on(p);
		// keeps looking where it was looking; only the last piece of the way to the Moon is steered to the ground below
		if (p.teleportTo(new TeleportTarget(world, at, speed, p.getYaw(), p.getPitch(), TeleportTarget.NO_OP)) == null) return;
		SuitFlag.FLYING.set(p, flying);
		SuitFlag.BOOST.set(p, boost);
		SuitFlag.HOVER.set(p, hover);
		p.fallDistance = 0;
		p.networkHandler.sendPacket(new EntityVelocityUpdateS2CPacket(p.getId(), speed));
	}

	static void forget(UUID id) {
		BURNING.remove(id);
		IDLE.remove(id);
		TOLD.remove(id);
	}

	static void clear() {
		BURNING.clear();
		IDLE.clear();
		TOLD.clear();
	}

	private Journey() {}
}
