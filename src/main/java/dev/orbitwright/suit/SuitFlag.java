package dev.orbitwright.suit;

import net.minecraft.entity.player.PlayerEntity;
import dev.orbitwright.registry.ModAttachments;

/** Live suit state, synchronised to everyone who can see the player. */
public enum SuitFlag {
	FLYING, HOVER, BOOST, EMERGENCY, CHARGE_LEFT, CHARGE_RIGHT, COREBEAM_CHARGE, COREBEAM_FIRE, FACEPLATE_OPEN, OFFLINE, SENTRY, SPECIAL, RETRACTED, ICING, LOW_POWER, SUPERCHARGED;

	public final int bit = 1 << ordinal();

	public static int flags(PlayerEntity player) {
		return player.getAttachedOrElse(ModAttachments.STATE, 0);
	}

	public boolean on(PlayerEntity player) {
		return (flags(player) & bit) != 0;
	}

	public boolean in(int flags) {
		return (flags & bit) != 0;
	}

	/** Server side only: the attachment API sends the change to clients. */
	public void set(PlayerEntity player, boolean value) {
		int old = flags(player);
		int now = value ? old | bit : old & ~bit;
		if (now != old) player.setAttached(ModAttachments.STATE, now);
	}
}
