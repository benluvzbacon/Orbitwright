package dev.orbitwright.suit;

import dev.orbitwright.config.OwConfig;
import dev.orbitwright.net.OwNetworking;
import dev.orbitwright.registry.ModAttachments;
import dev.orbitwright.registry.ModSounds;
import dev.orbitwright.space.Space;
import dev.orbitwright.weather.Skies;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.MathHelper;
import org.jetbrains.annotations.Nullable;

/** Ice on the armour: it grows in cold air, faster at speed and in clouds, slows the suit down and melts again where it is warm. */
public final class Icing {
	/** How it looks and what it does. {@link #from}: the level it begins at. */
	public enum Stage {
		NONE(0), FROST(.06f), ICE(.30f), HEAVY(.55f), SEVERE(.80f);

		public final float from;

		Stage(float from) {
			this.from = from;
		}

		public static Stage of(float level) {
			Stage s = NONE;
			for (Stage t : values()) if (level >= t.from) s = t;
			return s;
		}
	}

	/** From this level on the thrusters give up. */
	public static final float FAIL = .985f;

	/** 0 bare metal to 1 frozen solid, known to everyone who sees the player. */
	public static float level(PlayerEntity p) {
		return p.getAttachedOrElse(ModAttachments.ICE, 0) / 1000f;
	}

	/** Degrees around the pilot, only known to themself. */
	public static float temperature(PlayerEntity p) {
		return p.getAttachedOrElse(ModAttachments.COLD, 150) / 10f;
	}

	/** What a suit does against the cold: 0 nothing, 1 it stays free of ice whatever happens. Ice never covers more than the rest. */
	public static float proof(@Nullable SuitType t) {
		return t == null ? 1 : switch (t) {
			case MK_1 -> .40f;
			case MK_2 -> 0;
			case MK_5 -> .72f;
			case MK_3 -> .80f;
			case MK_4, MK_42 -> .86f;
			case MK_44 -> .88f;
			case MK_43 -> .92f;
			case MK_50, MK_85, MK_100 -> 1;
		};
	}

	/** How much it gets in the way, 0..1: nothing at all as long as it is only frost. */
	public static float burden(PlayerEntity p) {
		return MathHelper.clamp((level(p) - Stage.ICE.from) / (1 - Stage.ICE.from), 0, 1);
	}

	/** Change in one tick. @param deg temperature @param speed blocks per tick @param wet rain or cloud */
	public static float rate(float deg, double speed, boolean flying, boolean wet) {
		if (deg < -2) return MathHelper.clamp((-2 - deg) / 22, .08f, 1.8f) / 900 * (flying ? .5f + .6f * (float) Math.min(1.2, speed) : .35f) * (wet ? 1.7f : 1);
		return deg < 1 ? 0 : -MathHelper.clamp(deg / 14, .15f, 3) / 480;
	}

	static void tick(ServerPlayerEntity p, SuitRuntime r, SuitLoadout l) {
		float before = level(p);
		if (r.ice < 0) r.ice = before;
		SuitType suit = l.type(SuitSlot.CHEST) != null ? l.type(SuitSlot.CHEST) : l.suit();
		boolean flying = SuitFlag.FLYING.on(p), hot = p.isOnFire() || p.isInLava();
		if (p.age % 10 == 0) {
			r.degrees = Space.airless(p) ? -120 : hot ? 300 : Skies.temperature(p.getServerWorld(), p.getPos());
			r.wet = p.getY() > 190 && p.getY() < 420 && p.getWorld().isRaining() || p.isTouchingWaterOrRain();
			int deg = Math.round(r.degrees * 2) * 5;
			if (p.getAttachedOrElse(ModAttachments.COLD, 9999) != deg) p.setAttached(ModAttachments.COLD, deg);
		}
		float most = SuitFlag.RETRACTED.on(p) ? 0 : 1 - proof(suit), change;
		if (Space.airless(p)) change = -1 / 3000f;                          // no water, no ice; what is there goes slowly
		else change = rate(r.degrees, r.speed, flying, r.wet) * (float) OwConfig.get().weather.icing;
		if (change > 0) change *= .25f + .75f * most;
		if (OwConfig.get().weather.icing <= 0) change = -.01f;
		if (r.ice > most) change = -1 / 240f;
		r.ice = MathHelper.clamp(r.ice + change, 0, Math.max(most, r.ice));
		set(p, r.ice);
		Stage was = Stage.of(before), now = Stage.of(level(p));
		SuitFlag.ICING.set(p, now.ordinal() >= Stage.ICE.ordinal());
		if (now.ordinal() > was.ordinal()) {
			SuitManager.sound(p, ModSounds.ICE_GROW, .5f + .15f * now.ordinal(), 1.15f - .08f * now.ordinal());
			if (now == Stage.ICE) OwNetworking.notice(p, "notice.orbitwright.icing", true);
			if (now == Stage.HEAVY) OwNetworking.notice(p, "notice.orbitwright.icing_heavy", true);
			if (now == Stage.SEVERE) OwNetworking.notice(p, "notice.orbitwright.icing_severe", true);
		} else if (now.ordinal() < was.ordinal()) {
			SuitManager.sound(p, ModSounds.ICE_BREAK, .55f + .12f * was.ordinal(), 1.1f - .05f * was.ordinal());
			if (now == Stage.NONE) OwNetworking.notice(p, "notice.orbitwright.ice_gone", false);
		}
		if (r.ice >= FAIL && flying) {
			SuitManager.stopFlight(p);
			r.emergencyCooldown = 100;
			r.ice = .90f;                                                         // the jolt breaks some of it off
			OwNetworking.notice(p, "notice.orbitwright.frozen", true);
			SuitManager.sound(p, ModSounds.POWER_DOWN, 1f, 1.2f);
		}
	}

	/** At once this much, for commands and tests. */
	public static void put(ServerPlayerEntity p, float level) {
		SuitManager.runtime(p).ice = level;
		set(p, level);
	}

	static void set(ServerPlayerEntity p, float level) {
		int v = Math.round(level * 250) * 4;                                       // steps nobody can see, but not a packet in every tick
		if (p.getAttachedOrElse(ModAttachments.ICE, 0) != v) p.setAttached(ModAttachments.ICE, v);
	}

	private Icing() {}
}
