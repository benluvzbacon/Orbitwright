package dev.orbitwright.harness;

import dev.orbitwright.cinema.Deployment;
import dev.orbitwright.entity.StandingSuitEntity;
import dev.orbitwright.suit.SuitLoadout;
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

/** Two real clients: the guest steps out of a suit and back in, the host watches and tries to take it. */
final class WaitTest extends Script {
	private static final int PORT = 25599;
	private final boolean host;

	WaitTest(boolean host) {
		this.host = host;
	}

	private void mark(String name) throws Exception {
		Files.writeString(out.resolve(scenario + "_" + name + ".mark"), "x");
	}

	private void await(String name) {
		long limit = System.currentTimeMillis() + 60_000;
		while (!Files.exists(out.resolve((host ? "wait_guest_" : "wait_host_") + name + ".mark"))) {
			sleep(50);
			if (System.currentTimeMillis() > limit) throw new IllegalStateException("other client never reached " + name);
		}
	}

	private AbstractClientPlayerEntity other() {
		return mc.world.getPlayers().stream().filter(p -> p != mc.player).findFirst().orElse(null);
	}

	private StandingSuitEntity near() {
		for (var e : mc.world.getEntities()) if (e instanceof StandingSuitEntity s) return s;
		return null;
	}

	private void film(String name) {
		for (int i = 0; i < 400 && call(() -> other() != null && Deployment.of(other()) != null); i++) {
			if (i % 14 == 6) shot(String.format("%s_%03d", name, i));
			ticks(1);
		}
	}

	@Override
	void play() throws Exception {
		if (host) host();
		else guest();
	}

	private void host() throws Exception {
		create("wait", true, GameMode.SURVIVAL);
		cmd("time set 5000");
		cmd("gamerule doMobSpawning false");
		cmd("tp @s 3.5 -60 4.5 140 8");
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
		cmd("orbitwright suit Wingman mk_3");
		until(100, () -> other() != null && SuitLoadout.of(other()).suit() == SuitType.MK_3);
		ticks(20);
		hud(false);
		mark("dressed");
		check("sees the other player step out", until(200, () -> other() != null && Deployment.of(other()) != null && Deployment.of(other()).kind() == Deployment.Kind.STEP_OUT), "");
		film("out");
		await("out");
		check("the empty suit stands there for everybody", until(40, () -> near() != null && near().suit() == SuitType.MK_3 && !near().belongsTo(me())), "");
		check("and its wearer is without armor", call(() -> SuitLoadout.of(other()).isEmpty()), "");
		ticks(20);
		cmd("tp @s 0.5 -60 3 180 8");
		ticks(5);
		lookAt(.5, -58.8, .5);
		use();
		ticks(15);
		shot("not_mine");
		check("a stranger cannot take it", call(() -> Deployment.of(me()) == null && SuitLoadout.of(me()).isEmpty() && near() != null), "");
		cmd("tp @s 3.5 -60 4.5 140 8");
		ticks(5);
		mark("tried");
		check("sees the owner climb in again", until(200, () -> other() != null && Deployment.of(other()) != null && Deployment.of(other()).kind() == Deployment.Kind.STEP_IN), "");
		film("in");
		await("in");
		check("afterwards the owner wears it and nothing stands there", until(60, () -> SuitLoadout.of(other()).suit() == SuitType.MK_3 && near() == null), "");
		shot("worn");
		mark("seen");
		await("gone");
	}

	private void guest() throws Exception {
		await("open");
		run(() -> ConnectScreen.connect(new TitleScreen(), mc, new ServerAddress("127.0.0.1", PORT), new ServerInfo("wait", "127.0.0.1:" + PORT, ServerInfo.ServerType.OTHER), false, null));
		joined();
		mark("joined");
		await("dressed");
		until(100, () -> SuitLoadout.of(me()).suit() == SuitType.MK_3);
		ticks(10);
		tap(GLFW.GLFW_KEY_U);
		check("steps out on a remote server", until(60, () -> Deployment.of(me()) != null && Deployment.of(me()).kind() == Deployment.Kind.STEP_OUT), "");
		until(400, () -> Deployment.of(me()) == null);
		check("the suit stands in front of its wearer", until(40, () -> near() != null && near().belongsTo(me()) && near().distanceTo(me()) < 2.3 && SuitLoadout.of(me()).isEmpty()), call(() -> near() == null ? -1 : near().distanceTo(me())));
		mark("out");
		await("tried");
		lookAt(.5, -58.8, .5);
		use();
		check("and lets its owner in again", until(60, () -> Deployment.of(me()) != null && Deployment.of(me()).kind() == Deployment.Kind.STEP_IN), "");
		until(400, () -> Deployment.of(me()) == null);
		check("the whole suit is on again", until(40, () -> SuitLoadout.of(me()).suit() == SuitType.MK_3 && SuitLoadout.of(me()).pieces().stream().noneMatch(net.minecraft.item.ItemStack::isEmpty)), call(() -> SuitLoadout.of(me()).suit()));
		mark("in");
		await("seen");
		run(() -> {
			mc.world.disconnect();
			mc.disconnect(new TitleScreen());
		});
		mark("gone");
	}
}
