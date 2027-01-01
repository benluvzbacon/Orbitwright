package dev.orbitwright.harness;

import dev.orbitwright.block.ArmorBayBlock;
import dev.orbitwright.block.entity.ArmorBayBlockEntity;
import dev.orbitwright.cinema.Deployment;
import dev.orbitwright.entity.StarshipEntity;
import dev.orbitwright.registry.ModAttachments;
import dev.orbitwright.registry.ModBlocks;
import dev.orbitwright.registry.ModItems;
import dev.orbitwright.space.Voyage;
import dev.orbitwright.suit.SuitLoadout;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.option.Perspective;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import org.lwjgl.glfw.GLFW;

import java.net.InetAddress;
import java.nio.file.Files;
import java.util.Locale;
import java.util.function.Function;

/** Two real clients: the guest calls a stored suit and then flies the shuttle with the host in the seat behind. */
final class CrewTest extends Script {
	private static final BlockPos BAY = new BlockPos(0, -60, -30);
	private static final int PORT = 25597;
	private final boolean host;

	CrewTest(boolean host) {
		this.host = host;
	}

	private void mark(String name) throws Exception {
		Files.writeString(out.resolve(scenario + "_" + name + ".mark"), "x");
	}

	private void await(String name) {
		long limit = System.currentTimeMillis() + 100_000;
		while (!Files.exists(out.resolve((host ? "crew_guest_" : "crew_host_") + name + ".mark"))) {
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

	private StarshipEntity mine() {
		return StarshipEntity.of(mc.player);
	}

	private StarshipEntity near() {
		for (var e : mc.world.getEntities()) if (e instanceof StarshipEntity s) return s;
		return null;
	}

	@Override
	void play() throws Exception {
		if (host) host();
		else guest();
	}

	private void host() throws Exception {
		create("crew", true, GameMode.SURVIVAL);
		cmd("time set 5000");
		cmd("gamerule doMobSpawning false");
		cmd("tp @s 6.5 -60 1.5 60 0");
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
		guest(p -> {
			for (int i = 0; i < 3; i++) p.getWorld().setBlockState(BAY.up(i), ModBlocks.ARMOR_BAY.getDefaultState().with(ArmorBayBlock.FACING, Direction.SOUTH).with(ArmorBayBlock.PART, i), 2);
			ArmorBayBlockEntity b = (ArmorBayBlockEntity) p.getWorld().getBlockEntity(BAY);
			b.claim(p);
			b.insert(ArmorBayBlockEntity.CAPACITY);
			for (SuitSlot s : SuitSlot.VALUES) b.putPiece(s, ModItems.charged(ModItems.piece(SuitType.MK_42, s)));
			p.getInventory().insertStack(5, new ItemStack(ModItems.EARPIECE));
			return null;
		});
		ticks(20);
		hud(false);
		mark("bay");
		boolean began = until(600, () -> other() != null && Deployment.of(other()) != null);
		for (int i = 0; i < 700 && call(() -> other() != null && Deployment.of(other()) != null); i++) {
			if (i % 40 == 0) lookAt(.5, -58.9, 1.5);
			if (i % 60 == 50) shot(String.format("call_%03d", i));
			ticks(1);
		}
		check("sees the other player's suit arrive", began && call(() -> SuitLoadout.of(other()).suit()) == SuitType.MK_42, began);
		await("called");

		// the shuttle
		cmd("clear Wingman");
		guest(p -> {
			dev.orbitwright.suit.SuitManager.setLoadout(p, SuitLoadout.EMPTY);
			return null;
		});
		world(w -> w.spawnEntity(new StarshipEntity(w, new Vec3d(0, -60, 12), 0, null)));
		cmd("tp Wingman 4.5 -60 14 90 5");
		cmd("tp @s -4.5 -60 13 -90 5");
		ticks(10);
		mark("ship");
		await("boarded");
		lookAt(0, -58.6, 13);
		use();
		check("the second seat", until(40, () -> mine() != null && mine().pilot() == other()), "");
		look(20, 5);
		ticks(10);
		shot("behind_the_pilot");
		view(Perspective.THIRD_PERSON_BACK);
		look(60, 14);
		mark("seated");
		double[] worst = {0}, last = {0, 0, 0}, far = {0};
		await("flying");
		for (int i = 0; i < 160; i++) {
			ticks(1);
			run(() -> {
				StarshipEntity s = mine();
				if (s == null) return;
				Vec3d off = me().getPos().subtract(s.getPos());
				worst[0] = Math.max(worst[0], off.length());
				far[0] = Math.max(far[0], s.speed());
			});
			if (i == 60 || i == 130) shot("passenger_" + i);
		}
		check("the passenger rides along at full speed", worst[0] < 3 && far[0] > 1.5, String.format(Locale.ROOT, "%.1f blocks from the middle, up to %.0f m/s", worst[0], far[0] * 20));
		check("the server follows a remote pilot", guest(p -> StarshipEntity.of(p) != null && p.getY() > 40), guest(p -> p.getPos()));
		mark("watched");
		await("deep");
		check("the whole crew leaves for the Moon", until(200, () -> mc.world.getRegistryKey() == Voyage.DEEP && mine() != null), "");
		check("in the same seats", until(40, () -> mine() != null && mine().pilot() != null && mine().pilot() == other()), "");
		ticks(20);
		shot("deep");
		mark("deep_seen");
		await("gone");
		check("with the pilot gone the passenger takes over", until(200, () -> mine() != null && mine().pilot() == mc.player), "");
		ticks(10);
		mark("done");
	}

	private void guest() throws Exception {
		await("open");
		run(() -> ConnectScreen.connect(new TitleScreen(), mc, new ServerAddress("127.0.0.1", PORT), new ServerInfo("crew", "127.0.0.1:" + PORT, ServerInfo.ServerType.OTHER), false, null));
		joined();
		mark("joined");
		await("bay");
		until(60, () -> me().hasAttached(ModAttachments.EARPIECE));
		run(() -> me().networkHandler.sendChatMessage("Jim call MK 42"));
		boolean began = until(600, () -> Deployment.of(me()) != null);
		if (!began) {                                                         // it stands open in front: walk in
			key(GLFW.GLFW_KEY_W, true);
			began = until(100, () -> Deployment.of(me()) != null);
			key(GLFW.GLFW_KEY_W, false);
		}
		until(800, () -> Deployment.of(me()) == null);
		check("a call on a remote server puts the suit on", began && call(() -> SuitLoadout.of(me()).suit()) == SuitType.MK_42, call(() -> SuitLoadout.of(me()).suit()));
		mark("called");
		await("ship");
		until(100, () -> near() != null);
		ticks(20);
		lookAt(0, -58.6, 14);
		use();
		check("boards", until(40, () -> mine() != null && mine().pilot() == mc.player), "");
		mark("boarded");
		await("seated");
		look(0, 0);
		hold(GLFW.GLFW_KEY_SPACE, 30);
		look(0, -30);
		key(GLFW.GLFW_KEY_W, true);
		key(GLFW.GLFW_KEY_LEFT_CONTROL, true);
		mark("flying");
		int[] back = {0};
		double[] y = {-100};
		for (int i = 0; i < 130; i++) {
			ticks(1);
			run(() -> {
				if (mine() == null) return;
				if (mine().getY() < y[0] - .5) back[0]++;
				y[0] = mine().getY();
			});
		}
		shot("pilot");
		check("the server never pulls the ship back", back[0] == 0 && y[0] > 60, back[0] + " times, height " + Math.round(y[0]));
		key(GLFW.GLFW_KEY_W, false);
		key(GLFW.GLFW_KEY_LEFT_CONTROL, false);
		await("watched");
		// up to the edge of space the short way
		look(0, -84);
		key(GLFW.GLFW_KEY_W, true);
		key(GLFW.GLFW_KEY_LEFT_CONTROL, true);
		until(1200, () -> mine() == null || mine().getY() > StarshipEntity.top() + 70);
		Vec3d m = call(() -> new Vec3d(dev.orbitwright.space.Journey.moon(me().getY())));
		for (int i = 0; i < 400 && !call(() -> mc.world != null && mc.world.getRegistryKey() == Voyage.DEEP); i++) {
			look(Math.toDegrees(Math.atan2(-m.x, m.z)), -Math.toDegrees(Math.asin(m.y)));       // no further than one can turn in the seat; the ship follows
			ticks(1);
		}
		check("flies out of orbit from a remote client", until(100, () -> mc.world.getRegistryKey() == Voyage.DEEP && mine() != null && mine().pilot() == mc.player), "");
		mark("deep");
		ticks(40);
		shot("deep");
		check("and keeps flying there", call(() -> mine() != null && mine().speed() > 3), call(() -> mine() == null ? -1 : mine().speed()));
		key(GLFW.GLFW_KEY_W, false);
		key(GLFW.GLFW_KEY_LEFT_CONTROL, false);
		await("deep_seen");
		run(() -> {
			mc.world.disconnect();
			mc.disconnect(new TitleScreen());
		});
		mark("gone");
		await("done");
	}
}
