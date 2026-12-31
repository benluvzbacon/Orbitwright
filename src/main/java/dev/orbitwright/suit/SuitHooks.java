package dev.orbitwright.suit;

import net.minecraft.entity.player.PlayerEntity;

/** Bridge from the common mixins to client-only flight code, so no client class is touched on a server. */
public final class SuitHooks {
	public interface Travel {
		/** Moves the local player; returns false to fall back to vanilla movement. */
		boolean travel(PlayerEntity player);
	}

	public static Travel clientTravel = player -> false;

	public static boolean flying(PlayerEntity player) {
		return SuitFlag.FLYING.on(player);
	}
}
