package dev.orbitwright.client.space;

import dev.orbitwright.multiverse.Homes;
import dev.orbitwright.space.Voyage;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.registry.RegistryKey;
import net.minecraft.world.World;

/** Going from one world to the next in space is one continuous flight: no loading screen, only the glare of the burn. */
public final class Passage {
	private static RegistryKey<World> now, before;
	private static long since, changed;
	private static boolean burn, ship, riding;

	/** Called whenever somebody wants to know, so it never lags behind the world. */
	private static void look() {
		MinecraftClient mc = MinecraftClient.getInstance();
		// the network handler knows the next world before the game has moved into it
		World world = mc.getNetworkHandler() != null && mc.getNetworkHandler().getWorld() != null ? mc.getNetworkHandler().getWorld() : mc.world;
		RegistryKey<World> key = world == null ? null : world.getRegistryKey();
		if (key == now) return;
		before = now;
		now = key;
		since = changed = System.currentTimeMillis();
		ship = riding && before != null && now != null;
		burn = ship || before != null && now != null && (before == Voyage.DEEP && Homes.is(now) || now == Voyage.DEEP);
	}

	public static void tick() {
		riding = MinecraftClient.getInstance().player != null && dev.orbitwright.client.ship.ShipView.aboard();
		look();
	}

	/** Is the world behind the loading screen one that is there at once? */
	public static boolean seamless() {
		look();
		return before != null && (now == Voyage.DEEP || now == Voyage.MOON && before == Voyage.DEEP || Homes.is(now) && (before == Voyage.DEEP || Homes.is(before) && SpaceView.globe() > .5f || Homes.is(before) && dev.orbitwright.client.multiverse.Other.arriving()));
	}

	public static void render(DrawContext ctx) {
		if (!burn) return;
		long clock = System.currentTimeMillis();
		// the ship arrives a moment after its crew: the glare lasts until they sit in it again
		if (ship && !dev.orbitwright.client.ship.ShipView.aboard() && clock - changed < 2500) since = clock;
		float t = (clock - since) / 1100f;
		if (t >= 1) return;
		int a = (int) ((ship ? 255 : 190) * (1 - t) * (1 - t));
		ctx.fill(0, 0, ctx.getScaledWindowWidth(), ctx.getScaledWindowHeight(), a << 24 | 0xCFEBFF);
	}

	private Passage() {}
}
