package dev.orbitwright.harness;

import dev.orbitwright.client.suit.SuitAnim;
import dev.orbitwright.registry.ModAttachments;
import dev.orbitwright.suit.SuitFlag;
import dev.orbitwright.suit.SuitLoadout;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.world.GameMode;
import org.lwjgl.glfw.GLFW;

import java.net.InetAddress;
import java.nio.file.Files;

/** Two real clients: the guest wears the MK 100, the host watches what it does. */
final class LiquidPair extends Script {
	private static final int PORT = 25595;
	private final boolean host;

	LiquidPair(boolean host) {
		this.host = host;
	}

	private void mark(String name) throws Exception {
		Files.writeString(out.resolve(scenario + "_" + name + ".mark"), "x");
	}

	private void await(String name) {
		long limit = System.currentTimeMillis() + 60_000;
		while (!Files.exists(out.resolve((host ? "metal_guest_" : "metal_host_") + name + ".mark"))) {
			sleep(50);
			if (System.currentTimeMillis() > limit) throw new IllegalStateException("other client never reached " + name);
		}
	}

	private AbstractClientPlayerEntity other() {
		return mc.world.getPlayers().stream().filter(p -> p != mc.player).findFirst().orElse(null);
	}

	private float seen(SuitSlot s) {
		return call(() -> other() == null ? -1 : SuitAnim.of(other()).reveal(s, 0));
	}

	@Override
	void play() throws Exception {
		if (host) host();
		else guest();
	}

	private void host() throws Exception {
		create("metal", true, GameMode.SURVIVAL);
		cmd("time set 3000");
		cmd("gamerule doMobSpawning false");
		cmd("tp @s 3 -60 4.5 146 8");
		server(s -> {
			try {
				s.setOnlineMode(false);                                     // test accounts, loopback only
				s.getNetworkIo().bind(InetAddress.getLoopbackAddress(), PORT);
			} catch (Exception e) {
				throw new RuntimeException(e);
			}
			return null;
		});
		mark("open");
		await("joined");
		cmd("gamemode survival Wingman");
		cmd("tp Wingman 0.5 -60 0.5 0 0");
		until(100, () -> other() != null && other().distanceTo(me()) < 8);
		hud(false);
		ticks(20);
		cmd("orbitwright suit Wingman mk_100");
		check("sees the metal flow over the other player", until(40, () -> SuitAnim.of(other()).reveal(SuitSlot.CHEST, 0) > .1f && SuitAnim.of(other()).reveal(SuitSlot.CHEST, 0) < .9f), seen(SuitSlot.CHEST));
		shot("flow");
		check("until it is closed", until(100, () -> SuitLoadout.of(other()).suit() == SuitType.MK_100 && SuitAnim.of(other()).reveal(SuitSlot.HELMET, 0) == 1 && SuitAnim.of(other()).reveal(SuitSlot.RIGHT_LEG, 0) == 1), seen(SuitSlot.HELMET));
		mark("dressed");
		check("sees the hood flow back", until(100, () -> SuitAnim.of(other()).mask() > .98f), call(() -> SuitAnim.of(other()).mask()));
		shot("hood");
		mark("hood");
		check("and close", until(100, () -> SuitAnim.of(other()).mask() < .02f), call(() -> SuitAnim.of(other()).mask()));
		for (int i = 0; i < 3; i++) cmd("summon husk " + (i * 1.5 - 1) + " -60 7 {Silent:1b}");
		ticks(5);
		mark("husks");
		check("sees the strands reach for the enemies", until(100, () -> other().getAttached(ModAttachments.STRANDS) != null && other().getAttached(ModAttachments.STRANDS).size() == 3), call(() -> String.valueOf(other().getAttached(ModAttachments.STRANDS))));
		ticks(7);
		shot("strands");
		check("and let go of them", until(200, () -> other().getAttached(ModAttachments.STRANDS) == null), "");
		cmd("kill @e[type=husk]");
		server(s -> {
			s.setPvpEnabled(false);
			return null;
		});
		cmd("tp @s 0.5 -60 6 180 0");
		ticks(70);
		net.minecraft.util.math.Vec3d stood = call(() -> me().getPos());
		mark("peace");
		await("tried");
		check("where players cannot fight, they are not dragged about either", call(() -> me().getPos().distanceTo(stood) < .05), stood + " > " + call(() -> me().getPos()));
		cmd("tp @s 3 -60 4.5 146 8");
		cmd("orbitwright wear Wingman 60");
		ticks(25);
		shot("holes");
		mark("torn");
		check("sees the whole suit run back into its core", until(160, () -> SuitFlag.RETRACTED.on(other()) && SuitAnim.of(other()).reveal(SuitSlot.LEFT_ARM, 0) == 0), seen(SuitSlot.LEFT_ARM));
		shot("core");
		mark("seen");
		await("gone");
	}

	private void guest() throws Exception {
		await("open");
		run(() -> ConnectScreen.connect(new TitleScreen(), mc, new ServerAddress("127.0.0.1", PORT), new ServerInfo("metal", "127.0.0.1:" + PORT, ServerInfo.ServerType.OTHER), false, null));
		joined();
		mark("joined");
		await("dressed");
		ticks(10);
		tap(GLFW.GLFW_KEY_N);
		check("opens the hood on a remote server", until(60, () -> SuitAnim.of(me()).mask() > .98f), call(() -> SuitAnim.of(me()).mask()));
		await("hood");
		tap(GLFW.GLFW_KEY_N);
		check("and closes it", until(60, () -> SuitAnim.of(me()).mask() < .02f), call(() -> SuitAnim.of(me()).mask()));
		await("husks");
		lookAt(.5, -59, 7);
		ticks(3);
		tap(GLFW.GLFW_KEY_Y);
		check("grabs three enemies", until(40, () -> me().getAttached(ModAttachments.STRANDS) != null && me().getAttached(ModAttachments.STRANDS).size() == 3), call(() -> String.valueOf(me().getAttached(ModAttachments.STRANDS))));
		await("peace");
		lookAt(.5, -59, 6);
		ticks(3);
		tap(GLFW.GLFW_KEY_Y);
		boolean no = true;
		for (int i = 0; i < 20; i++) {
			no &= call(() -> me().getAttached(ModAttachments.STRANDS) == null);
			ticks(1);
		}
		check("the strands leave the other player alone without PvP", no, "");
		mark("tried");
		await("torn");
		key(GLFW.GLFW_KEY_LEFT_SHIFT, true);
		ticks(4);
		tap(GLFW.GLFW_KEY_N);
		ticks(4);
		key(GLFW.GLFW_KEY_LEFT_SHIFT, false);
		check("sends the suit back into its core", until(100, () -> SuitFlag.RETRACTED.on(me())), "");
		await("seen");
		run(() -> {
			mc.world.disconnect();
			mc.disconnect(new TitleScreen());
		});
		mark("gone");
	}
}
