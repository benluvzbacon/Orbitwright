package dev.orbitwright.harness;

import dev.orbitwright.block.GantryBlock;
import dev.orbitwright.block.entity.*;
import dev.orbitwright.client.screen.GantryScreen;
import dev.orbitwright.config.OwConfig;
import dev.orbitwright.recipe.CountedIngredient;
import dev.orbitwright.recipe.GantryRecipe;
import dev.orbitwright.registry.ModAttachments;
import dev.orbitwright.registry.ModItems;
import dev.orbitwright.suit.*;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameMode;
import org.lwjgl.glfw.GLFW;

import java.net.InetAddress;
import java.nio.file.Files;
import java.util.function.Function;

/** Two real clients in one world: the host runs the server, the guest joins over the loopback interface. */
final class DuoTest extends Script {
	private static final BlockPos GANTRY = new BlockPos(-6, -60, 6), STATION = new BlockPos(5, -60, 5);
	private static final int PORT = 25599;
	private final boolean host;

	DuoTest(boolean host) {
		this.host = host;
	}

	private void mark(String name) throws Exception {
		Files.writeString(out.resolve(scenario + "_" + name + ".mark"), "x");
	}

	private void await(String name) {
		long limit = System.currentTimeMillis() + 80_000;
		while (!Files.exists(out.resolve((host ? "duo_guest_" : "duo_host_") + name + ".mark"))) {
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

	private float dummy() {
		return world(w -> {
			for (var e : w.iterateEntities()) if (e.getCommandTags().contains("dummy") && e instanceof LivingEntity l) return l.getHealth();
			return -1f;
		});
	}

	@Override
	void play() throws Exception {
		if (host) host();
		else guest();
	}

	private void host() throws Exception {
		create("duo", true, GameMode.SURVIVAL);
		OwConfig.get().assemblyTime = .3;
		cmd("time set 6000");
		cmd("gamerule doImmediateRespawn true");
		cmd("tp @s 0.5 -60 0.5 0 0");
		world(w -> {
			var dir = net.minecraft.util.math.Direction.NORTH;
			for (int[] p : GantryBlock.parts()) w.setBlockState(GantryBlock.partPos(GANTRY, dir, p[0], p[1], p[2]), dev.orbitwright.registry.ModBlocks.GANTRY.getDefaultState().with(GantryBlock.FACING, dir).with(GantryBlock.X, p[0]).with(GantryBlock.Y, p[1]).with(GantryBlock.Z, p[2]), 2);
			return null;
		});
		cmd("setblock -2 -60 6 orbitwright:flux_core_generator[facing=north]");
		cmd("setblock -3 -60 6 orbitwright:power_cable");
		cmd("setblock 5 -60 5 orbitwright:charging_station[facing=north]");
		cmd("summon iron_golem 0.5 -60 14.5 {NoAI:1b,Tags:[\"dummy\"],attributes:[{id:\"generic.max_health\",base:1000}],Health:1000f}");
		world(w -> {
			((GeneratorBlockEntity) w.getBlockEntity(new BlockPos(-2, -60, 6))).setStack(0, new ItemStack(ModItems.FLUX_CORE));
			GantryBlockEntity e = (GantryBlockEntity) w.getBlockEntity(GANTRY);
			int i = 0;
			for (CountedIngredient c : GantryRecipe.find(w, SuitType.MK_2).total()) for (int left = c.count(); left > 0; i++) {
				ItemStack one = c.ingredient().getMatchingStacks()[0];
				ItemStack s = one.copyWithCount(Math.min(left, one.getMaxCount()));
				left -= s.getCount();
				e.setStack(i, s);
			}
			return null;
		});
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
		check("second player joins", server(s -> s.getPlayerManager().getPlayerList().size()) == 2, "");
		cmd("tp Wingman 0.5 -60 6.5 180 0");
		cmd("orbitwright suit TestPilot mk_43");
		cmd("orbitwright suit Wingman mk_3");
		cmd("orbitwright unlock Wingman mk_2");
		lookAt(.5, -59, 6.5);
		ticks(40);
		check("host sees the other player's suit", call(() -> other() != null && SuitLoadout.of(other()).suit() == SuitType.MK_3), "");
		shot("sees_guest");
		mark("dressed");
		await("flying");
		boolean up = until(60, () -> other() != null && SuitFlag.FLYING.on(other()) && other().getY() > -58);
		run(() -> me().lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES, other().getEyePos().add(0, -.6, 0)));
		shot("guest_flying");
		check("host sees the other player fly", up, call(() -> other().getY()));
		mark("seen_flying");
		await("landed");
		float hp = dummy();
		mark("shoot");
		until(100, () -> SuitFlag.CHARGE_RIGHT.on(other()));
		ticks(8);
		shot("guest_charging");
		await("shot");
		ticks(20);
		check("other player's pulsar hits", dummy() < hp, hp + " > " + dummy());

		// machines used by one player are visible to the other
		cmd("tp Wingman -5.5 -60 3.2 0 0");
		mark("gantry");
		await("started");
		boolean runs = until(60, () -> mc.world.getBlockEntity(GANTRY) instanceof GantryBlockEntity g && g.status() == GantryBlockEntity.Status.RUNNING);
		cmd("tp @s -5.5 -60 -1.5 0 -6");
		ticks(60);
		float seen = call(() -> ((GantryBlockEntity) mc.world.getBlockEntity(GANTRY)).totalProgress(0));
		shot("guest_builds");
		check("host sees the assembly the other player started", runs && seen > 0, seen);
		cmd("tp Wingman 5.5 -60 2.5 0 40");
		mark("station");
		await("docked");
		boolean held = until(40, () -> mc.world.getBlockEntity(STATION) instanceof ChargingStationBlockEntity s && !s.heldPiece(SuitSlot.CHEST).isEmpty());
		check("host sees the suit the other player parked", held && call(() -> SuitLoadout.of(other()).isEmpty()) && guest(p -> SuitLoadout.of(p).isEmpty()), "");
		mark("leave");
		boolean left = until(200, () -> mc.getServer().getPlayerManager().getPlayerList().size() == 1);
		ticks(40);
		check("other player leaves cleanly", left, "");
		boolean done = until(400, () -> ((GantryBlockEntity) mc.world.getBlockEntity(GANTRY)).status() == GantryBlockEntity.Status.COMPLETE);
		check("assembly finishes after its owner left", done, call(() -> ((GantryBlockEntity) mc.world.getBlockEntity(GANTRY)).status()));
	}

	private void guest() throws Exception {
		await("open");
		run(() -> ConnectScreen.connect(new TitleScreen(), mc, new ServerAddress("127.0.0.1", PORT), new ServerInfo("duo", "127.0.0.1:" + PORT, ServerInfo.ServerType.OTHER), false, null));
		joined();
		check("connected to a remote server", mc.getServer() == null, "");
		mark("joined");
		await("dressed");
		check("guest sees the host's suit", until(40, () -> other() != null && SuitLoadout.of(other()).suit() == SuitType.MK_43), "");
		check("own suit and energy arrive", call(() -> SuitLoadout.of(me()).suit() == SuitType.MK_3 && me().getAttachedOrElse(ModAttachments.ENERGY, 0) > 50_000), call(() -> me().getAttachedOrElse(ModAttachments.ENERGY, 0)));
		lookAt(.5, -59, .5);
		shot("sees_host");
		int tries = 0;
		do {                                                                    // two games start at once: a stutter can pull the two taps too far apart
			key(GLFW.GLFW_KEY_SPACE, true);
			ticks(2);
			key(GLFW.GLFW_KEY_SPACE, false);
			ticks(2);
			key(GLFW.GLFW_KEY_SPACE, true);
			ticks(20);
			key(GLFW.GLFW_KEY_SPACE, false);
			ticks(3);
		} while (!SuitFlag.FLYING.on(me()) && ++tries < 3);
		check("guest takes off with double jump", SuitFlag.FLYING.on(me()) && until(20, () -> me().getY() > -58), me().getY());
		mark("flying");
		await("seen_flying");
		key(GLFW.GLFW_KEY_LEFT_SHIFT, true);
		boolean down = until(200, () -> me().isOnGround() && !SuitFlag.FLYING.on(me()));
		key(GLFW.GLFW_KEY_LEFT_SHIFT, false);
		check("guest lands", down, me().getY());
		lookAt(.5, -58.7, 14.5);
		mark("landed");
		await("shoot");
		hold(GLFW.GLFW_KEY_R, 30);
		ticks(10);
		mark("shot");
		await("gantry");
		ticks(10);
		lookAt(-5.5, -59.5, 6.5);
		use();
		boolean gui = until(40, () -> mc.currentScreen instanceof GantryScreen);
		clickIn(394, 228, 50, 40 + 19);
		ticks(5);
		clickIn(394, 228, 150, 211);
		boolean on = until(40, () -> mc.world.getBlockEntity(GANTRY) instanceof GantryBlockEntity g && g.status() == GantryBlockEntity.Status.RUNNING);
		shot("gui");
		check("guest runs the gantry through its GUI", gui && on, screen());
		close();
		mark("started");
		await("station");
		ticks(10);
		lookAt(5.5, -59.9, 5.3);
		use();
		check("guest parks the suit in the station", until(40, () -> SuitLoadout.of(me()).isEmpty()), "");
		mark("docked");
		await("leave");
	}
}
