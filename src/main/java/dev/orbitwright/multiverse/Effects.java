package dev.orbitwright.multiverse;

import dev.orbitwright.config.OwConfig;
import dev.orbitwright.entity.RiftEntity;
import dev.orbitwright.net.AnomalyPayload;
import dev.orbitwright.net.BoltPayload;
import dev.orbitwright.net.OwNetworking;
import dev.orbitwright.registry.ModItems;
import dev.orbitwright.suit.SuitFlag;
import dev.orbitwright.weather.Skies;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** What an incursion does to the world while it lasts, and how it ends. Everything here follows from its state. */
final class Effects {
	/** Ticks between two strange things, and fractures that are open at once near one player, by phase. */
	private static final int[] REST = {2600, 1500, 950, 420, 160}, OPEN = {1, 2, 4, 7, 8}, RIFTS = {5200, 2600, 1500, 700, 400};

	static void tick(ServerWorld w, Incursion i, Random r) {
		int p = i.phase().ordinal();
		if (i.untilAnomaly-- <= 0) {
			i.untilAnomaly = (int) (REST[p] * (.6 + .9 * r.nextDouble()) / (.6 + .6 * i.violence));
			anomaly(w, i, r);
		}
		if (i.untilRift-- <= 0) {
			i.untilRift = (int) (RIFTS[p] * (.6 + .8 * r.nextDouble()));
			for (ServerPlayerEntity s : w.getPlayers()) if (RiftEntity.near(w, s.getPos(), 110) < OPEN[p]) rift(w, i, s, r);
		}
		if (p >= Phase.CRITICAL.ordinal() && i.untilTremor-- <= 0) {
			i.untilTremor = (int) ((p == 4 ? 180 : 700) * (.6 + .8 * r.nextDouble()));
			Multiverse.anomaly(w, new AnomalyPayload(AnomalyPayload.Kind.TREMOR, 0, 0, 0, r.nextLong(), (p == 4 ? 1 : .35f + .5f * i.phaseProgress()) * (.5f + .5f * i.violence)));
		}
	}

	private static void anomaly(ServerWorld w, Incursion i, Random r) {
		if (w.getPlayers().isEmpty()) return;
		int p = i.phase().ordinal(), x = r.nextInt(100);
		AnomalyPayload.Kind k = x < 36 && p > 0 ? AnomalyPayload.Kind.PULSE : x < 64 && p > 1 ? AnomalyPayload.Kind.LIFT : x < 88 || p < 2 ? AnomalyPayload.Kind.WHISPER : AnomalyPayload.Kind.DRIFT;
		ServerPlayerEntity s = w.getPlayers().get(r.nextInt(w.getPlayers().size()));
		Vec3d at = s.getPos().add(r.nextGaussian() * 12, 0, r.nextGaussian() * 12);
		float power = (.35f + .16f * p) * (.6f + .4f * i.violence);
		Multiverse.anomaly(w, new AnomalyPayload(k, at.x, at.y, at.z, r.nextLong(), power));
		if (k == AnomalyPayload.Kind.DRIFT && !Multiverse.get(w.getServer()).anchored(w, at.x, at.y, at.z)) for (Entity e : w.getOtherEntities(null, new Box(at, at).expand(20))) {           // for a moment nothing there weighs anything
			if (!(e instanceof LivingEntity l) || e instanceof PlayerEntity q && SuitFlag.FLYING.on(q)) continue;
			l.addStatusEffect(new StatusEffectInstance(StatusEffects.LEVITATION, 30, 0, false, false));
			l.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING, 160, 0, false, false));
		}
	}

	/** Opens a fracture a short walk away from somebody. */
	@Nullable
	static RiftEntity rift(ServerWorld w, Incursion i, ServerPlayerEntity p, Random r) {
		for (int n = 0; n < 12; n++) {
			double a = r.nextDouble() * Math.PI * 2, far = 22 + r.nextDouble() * 50;
			int x = MathHelper.floor(p.getX() + Math.cos(a) * far), z = MathHelper.floor(p.getZ() + Math.sin(a) * far);
			if (!w.isChunkLoaded(x >> 4, z >> 4)) continue;
			BlockPos at = w.getTopPosition(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
			if (at.getY() <= w.getBottomY() + 1 || Math.abs(at.getY() - p.getY()) > 60) continue;
			if (Multiverse.get(w.getServer()).anchored(w, x, at.getY(), z)) continue;
			double up = r.nextInt(3) == 0 ? 2 + r.nextDouble() * 9 : .4;                                                     // some hang in the air
			RiftEntity e = RiftEntity.make(w, Vec3d.ofBottomCenter(at).add(0, up, 0), RiftEntity.Kind.FRACTURE, i.target, 2400 + r.nextInt(3600));
			w.spawnEntity(e);
			w.playSound(null, e.getX(), e.getY(), e.getZ(), dev.orbitwright.registry.ModSounds.RIFT_OPEN, net.minecraft.sound.SoundCategory.AMBIENT, 2.5f, .9f + r.nextFloat() * .2f);
			return e;
		}
		return null;
	}

	/** The end of it. Called every tick until it is over; the pictures are made by the clients from the same numbers. */
	static void finale(MinecraftServer server, ServerWorld w, Incursion i, Multiverse m) {
		int t = i.outcomeTicks();
		Random r = w.random;
		List<ServerPlayerEntity> all = w.getPlayers();
		boolean home = i.affected == Earth.HOME && i.outcome() == Outcome.COLLAPSE;
		if (home) Escape.tick(server, t);
		if (home) all = all.stream().filter(p -> !Escape.escaped(p)).toList();                                     // for those in space it goes on elsewhere
		switch (i.outcome()) {
			case PREVENTED, STABILIZED -> {
				if (t == 160) for (ServerPlayerEntity p : all) {
					p.addExperience(i.outcome() == Outcome.STABILIZED ? 200 : 120);
					dev.orbitwright.space.Space.grant(p, "held");
				}
			}
			case SEVERED -> {
				if (t > Outcome.STRIKE && t < Outcome.GONE && t % 9 == 0 && !all.isEmpty()) sky(w, i, r);
				if (t == Outcome.BREAK || t == Outcome.BREAK + 130) Multiverse.anomaly(w, new AnomalyPayload(AnomalyPayload.Kind.TREMOR, 0, 0, 0, r.nextLong(), 1));
				if (t == Outcome.GONE) for (ServerPlayerEntity p : all) {
					p.addExperience(300);
					dev.orbitwright.space.Space.grant(p, "severed");
				}
			}
			case COLLAPSE -> {
				if (t < Outcome.WHITE && t % 6 == 0 && !all.isEmpty()) sky(w, i, r);
				if (t < Outcome.WHITE && t % 110 == 0) Multiverse.anomaly(w, new AnomalyPayload(AnomalyPayload.Kind.TREMOR, 0, 0, 0, r.nextLong(), .6f + .9f * t / Outcome.WHITE));
				if (t > Outcome.WHITE - 200 && t < Outcome.AWAKE && t % 20 == 0) for (ServerPlayerEntity p : all) Gates.unharmed(p, 120);           // nobody loses anything to it
				if (t == Outcome.WHITE + 30) {
					for (RiftEntity e : w.getEntitiesByType(dev.orbitwright.registry.ModEntities.RIFT, e -> e.kind() == RiftEntity.Kind.FRACTURE)) e.discard();
					int n = OwConfig.get().incursions.scars && !(home && all.isEmpty()) ? m.scars.leave(w, i.target, r) : 0;
					dev.orbitwright.Orbitwright.LOGGER.info("Incursion: {} and {} have met, {} places were exchanged", i.affected.designation, i.target.designation, n);
					for (ServerPlayerEntity p : all) {
						p.getInventory().offerOrDrop(new ItemStack(ModItems.RIFT_SHARD, 3));
						p.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 1800, 0));
						p.addStatusEffect(new StatusEffectInstance(StatusEffects.HUNGER, 300, 0));
						dev.orbitwright.space.Space.grant(p, "remnant");
						OwNetworking.notice(p, "notice.orbitwright.remnant", true);
					}
				}
			}
		}
	}

	private static void sky(ServerWorld w, Incursion i, Random r) {
		ServerPlayerEntity p = w.getPlayers().get(r.nextInt(w.getPlayers().size()));
		double a = r.nextDouble() * Math.PI * 2, far = 60 + 500 * r.nextDouble();
		Skies.bolt(w, new BoltPayload(r.nextInt(3) == 0 ? BoltPayload.Kind.GROUND : BoltPayload.Kind.CLOUD, p.getX() + Math.cos(a) * far, w.getSeaLevel(), p.getZ() + Math.sin(a) * far, r.nextLong(), i.target.rift, 1.2f));
	}
}
