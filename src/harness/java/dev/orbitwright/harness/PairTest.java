package dev.orbitwright.harness;

import dev.orbitwright.block.GantryBlock;
import dev.orbitwright.block.entity.GantryBlockEntity;
import dev.orbitwright.cinema.Deployment;
import dev.orbitwright.cinema.Deployments;
import dev.orbitwright.client.render.PodRenderer;
import dev.orbitwright.item.SuitcaseItem;
import dev.orbitwright.orbital.Orbital;
import dev.orbitwright.registry.ModBlocks;
import dev.orbitwright.registry.ModItems;
import dev.orbitwright.space.Voyage;
import dev.orbitwright.suit.*;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.GameMode;

import java.net.InetAddress;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.function.Function;

/** What one player sees while another one is suited up: gantry, suitcase, the Mammoth from orbit, and the Moon together. */
final class PairTest extends Script {
	private static final BlockPos GANTRY = new BlockPos(0, -60, 6);
	private static final int PORT = 25598;
	private final boolean host;

	PairTest(boolean host) {
		this.host = host;
	}

	private void mark(String name) throws Exception {
		Files.writeString(out.resolve(scenario + "_" + name + ".mark"), "x");
	}

	private void await(String name) {
		long limit = System.currentTimeMillis() + 90_000;
		while (!Files.exists(out.resolve((host ? "pair_guest_" : "pair_host_") + name + ".mark"))) {
			sleep(50);
			if (System.currentTimeMillis() > limit) throw new IllegalStateException("other client never reached " + name);
		}
	}

	private AbstractClientPlayerEntity other() {
		return mc.world.getPlayers().stream().filter(p -> p != mc.player).findFirst().orElse(null);
	}

	private <T> T guest(Function<ServerPlayerEntity, T> f) {
		return server(s -> f.apply(s.getPlayerManager().getPlayer("Wingman")));
	}

	private int seenPieces() {
		return call(() -> other() == null ? -1 : (int) SuitLoadout.of(other()).pieces().stream().filter(i -> !i.isEmpty()).count());
	}

	private boolean seenBusy() {
		return call(() -> other() != null && Deployment.of(other()) != null);
	}

	/** Looks at the guest for the whole sequence and keeps what this client shows of it. */
	private void observe(String what, int limit) {
		boolean began = until(100, this::seenBusy);
		int last = seenPieces(), steps = 0, start = last;
		boolean back = false;
		for (int i = 0; i < limit && seenBusy(); i++) {
			ticks(1);
			int n = seenPieces();
			if (n > last) {
				steps++;
				if (steps == 2 || steps == 5) shot(what + "_" + steps);
			}
			back |= n < last;
			last = n;
		}
		ticks(4);
		shot(what + "_done");
		check("the other player sees the " + what + " at work, piece by piece", began && start < 2 && steps >= 3 && !back && last == 6, "began " + began + ", " + start + " > " + last + " in " + steps + " steps");
	}

	@Override
	void play() throws Exception {
		if (host) host();
		else guest();
	}

	private void host() throws Exception {
		create("pair", true, GameMode.CREATIVE);
		cmd("time set 6000");
		cmd("tp @s 5.5 -60 0.5 40 0");
		world(w -> {
			for (int[] p : GantryBlock.parts()) w.setBlockState(GantryBlock.partPos(GANTRY, Direction.NORTH, p[0], p[1], p[2]), ModBlocks.GANTRY.getDefaultState().with(GantryBlock.FACING, Direction.NORTH).with(GantryBlock.X, p[0]).with(GantryBlock.Y, p[1]).with(GantryBlock.Z, p[2]), 2);
			return null;
		});
		ticks(3);
		DressTest.complete(this, GANTRY, SuitType.MK_3);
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
		cmd("tp Wingman 0.5 -60 4.2 0 0");
		hud(false);
		lookAt(.5, -58.6, 6);
		ticks(20);
		guest(p -> ((GantryBlockEntity) p.getWorld().getBlockEntity(GANTRY)).onButton(p, GantryBlockEntity.BUTTON_SUIT_UP));
		observe("gantry", 700);
		check("the guest really wears it", guest(p -> SuitLoadout.of(p).suit() == SuitType.MK_3), "");
		mark("gantry_done");
		await("gantry_checked");

		guest(p -> {
			SuitManager.setLoadout(p, SuitLoadout.EMPTY);
			p.getInventory().clear();
			p.setStackInHand(Hand.MAIN_HAND, SuitcaseItem.pack(Arrays.stream(SuitSlot.VALUES).map(s -> ModItems.charged(ModItems.piece(SuitType.MK_5, s))).toList()));
			return null;
		});
		cmd("tp Wingman 9.5 -60 5.5 150 0");
		lookAt(9.5, -58.9, 5.5);
		ticks(10);
		mark("case");
		observe("suitcase", 500);

		guest(p -> {
			SuitManager.setLoadout(p, SuitLoadout.EMPTY);
			p.getInventory().clear();
			p.setStackInHand(Hand.MAIN_HAND, new ItemStack(ModItems.UPLINK));
			return null;
		});
		cmd("orbitwright unlock Wingman all");
		cmd("tp Wingman 30.5 -60 0.5 0 0");
		cmd("tp @s 40.5 -60 -8.5 0 0");
		ticks(20);
		boolean sent = guest(p -> {
			Orbital.link(p, p.getMainHandStack());
			return Orbital.deploy(p, new BlockPos(30, -60, 9));
		});
		boolean seen = until(100, () -> !PodRenderer.PODS.isEmpty());
		check("the other player's Mammoth comes down here too", sent && seen, sent);
		int n = 0;
		for (int i = 0; i < 900 && !call(() -> PodRenderer.PODS.isEmpty()); i++) {
			var e = call(() -> PodRenderer.PODS.stream().findFirst().orElse(null));
			if (e == null) break;
			var at = call(() -> e.getPos().add(e.offset(0)).add(0, 2, 0));
			lookAt(at.x, at.y, at.z);
			if (i % 70 == 40 && n < 6) shot("heavy_" + n++);
			if (call(e::phase) == dev.orbitwright.entity.OrbitalPodEntity.Phase.READY) break;
		}
		ticks(10);
		shot("heavy_open");
		var pod = call(() -> PodRenderer.PODS.stream().findFirst().orElse(null));
		check("it stands open", pod != null, pod == null ? "gone" : call(pod::phase));
		mark("heavy_ready");
		observe("mk_44", 500);

		// together on the Moon
		for (String who : new String[]{"TestPilot", "Wingman"}) cmd("orbitwright suit " + who + " mk_43");
		cmd("execute in orbitwright:moon run tp Wingman 3.5 90 9.5 180 0");
		cmd("execute in orbitwright:moon run tp @s 0.5 90 0.5 0 10");
		mark("moon");
		boolean both = until(200, () -> mc.world.getRegistryKey() == Voyage.MOON && other() != null);
		until(300, () -> other() != null && other().isOnGround() && me().isOnGround());
		run(() -> me().lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES, other().getEyePos()));
		ticks(20);
		shot("moon");
		check("both stand on the Moon", both, "");
		mark("done");
		await("left");
	}

	private void guest() throws Exception {
		await("open");
		run(() -> ConnectScreen.connect(new TitleScreen(), mc, new ServerAddress("127.0.0.1", PORT), new ServerInfo("pair", "127.0.0.1:" + PORT, ServerInfo.ServerType.OTHER), false, null));
		joined();
		mark("joined");
		until(400, () -> Deployment.of(me()) != null);
		ticks(150);
		shot("gantry");
		await("gantry_done");
		check("own suit after the gantry", until(60, () -> SuitLoadout.of(me()).suit() == SuitType.MK_3), call(() -> SuitLoadout.of(me()).suit()));
		mark("gantry_checked");
		await("case");
		until(60, () -> me().getMainHandStack().isOf(ModItems.SUITCASE));
		look(150, -20);
		ticks(5);
		use();
		boolean began = until(40, () -> Deployment.of(me()) != null);
		ticks(60);
		shot("suitcase");
		until(500, () -> !Deployments.busy(me()));
		check("opens the suitcase from the hand on a remote server", began && call(() -> SuitLoadout.of(me()).suit()) == SuitType.MK_5, began);
		await("heavy_ready");
		var pod = call(() -> PodRenderer.PODS.stream().findFirst().orElse(null));
		check("sees the own Mammoth", pod != null, "");
		if (pod != null) {
			var at = call(pod::getPos);
			var f = net.minecraft.util.math.Vec3d.fromPolar(0, call(pod::getYaw));
			run(() -> me().setPosition(at.x + f.x * 3, at.y, at.z + f.z * 3));
			ticks(6);
			lookAt(at.x, at.y + 1.6, at.z);
			ticks(3);
			shot("pod");
			use();
			began = until(60, () -> Deployment.of(me()) != null);
			ticks(50);
			shot("inside");
			until(500, () -> !Deployments.busy(me()));
			check("steps into it", began && call(() -> SuitLoadout.of(me()).suit()) == SuitType.MK_44, began);
		}
		await("moon");
		check("the Moon arrives on a remote client", until(300, () -> mc.world.getRegistryKey() == Voyage.MOON && dev.orbitwright.client.space.SpaceProbe.land()), "");
		until(200, () -> me().isOnGround() && other() != null);
		run(() -> me().lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES, other().getEyePos()));
		ticks(20);
		shot("moon");
		await("done");
		mark("left");
	}
}
