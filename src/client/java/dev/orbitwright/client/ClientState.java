package dev.orbitwright.client;

import dev.orbitwright.suit.SuitType;

/** What the server told this client. */
public final class ClientState {
	public static int research = 1;

	public static boolean unlocked(SuitType suit) {
		return (research >> suit.ordinal() & 1) != 0;
	}
}
