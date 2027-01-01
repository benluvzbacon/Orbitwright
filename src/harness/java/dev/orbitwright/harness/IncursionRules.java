package dev.orbitwright.harness;

import com.mojang.brigadier.ParseResults;
import dev.orbitwright.client.multiverse.Other;
import dev.orbitwright.client.weather.Bolts;
import dev.orbitwright.client.weather.Weather;
import dev.orbitwright.config.OwConfig;
import dev.orbitwright.entity.RiftEntity;
import dev.orbitwright.multiverse.Earth;
import dev.orbitwright.multiverse.Incursion;
import dev.orbitwright.multiverse.Multiverse;
import dev.orbitwright.multiverse.Outcome;
import dev.orbitwright.multiverse.Phase;
import dev.orbitwright.suit.Icing;
import dev.orbitwright.weather.Skies;
import net.minecraft.block.Blocks;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameMode;

import java.net.InetAddress;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** The schedule of incursions as the game really runs it, every command, the whole course of an event, and two players who watch the same one. */
final class IncursionRules extends Script {
	private static final int PORT = 25596;
	private final String part;

	IncursionRules(String part) {
		this.part = part;
	}

	@Override
	void play() throws Exception {
		switch (part) {
			case "clock" -> clock();
			case "cmds" -> commands();
			case "course" -> course();
			case "full" -> full();
			case "host" -> host();
			default -> guest();
		}
	}

	private void begin() {
		create("rules_" + part, true, GameMode.CREATIVE);
		cmd("gamerule doMobSpawning false");
		cmd("tp @s 0 -60 0 0 0");
		ticks(10);
	}

	private <T> T multi(java.util.function.BiFunction<net.minecraft.server.MinecraftServer, Multiverse, T> f) {
		return server(s -> f.apply(s, Multiverse.get(s)));
	}

	private static Incursion now(Multiverse m) {
		return m.incursion(Earth.HOME);
	}

	// ------------------------------------------------------------------ the schedule

	private void clock() {
		OwConfig.Incursions d = new OwConfig.Incursions();
		check("a new config says 5 % every 30 minutes", d.probability == 5 && d.intervalMinutes == 30, d.probability + " % every " + d.intervalMinutes);
		check("so does the one in use", OwConfig.get().incursions.probability == 5 && OwConfig.get().incursions.intervalMinutes == 30, OwConfig.get().incursions.probability);
		begin();
		// 1. the real settings, the real method that runs once per tick: when does it throw the dice?
		String r = multi((s, m) -> {
			m.reset(s);
			List<Integer> at = new ArrayList<>();
			int last = 0, t = 0, hits = 0;
			for (; t < 36000 * 30; t++) {
				Multiverse.tick(s);
				int n = m.clock(Earth.HOME).checks;
				if (n != last) at.add(t + 1);
				last = n;
				if (now(m) != null) {                                      // one of them has hit: away with it, the next interval begins
					hits++;
					m.stop(s, Earth.HOME);
				}
			}
			boolean exact = at.size() == 30;
			for (int i = 0; i < at.size(); i++) exact &= at.get(i) == 36000 * (i + 1);
			return exact + " " + at.size() + " checks in 15 hours of world time, first three after " + at.subList(0, 3) + " ticks, " + hits + " hits";
		});
		check("one check every 36000 ticks, none in between", r.startsWith("true"), r);
		// 2. the real dice with the real 5 %, a shorter interval: 60 ticks
		run(() -> OwConfig.get().incursions.intervalMinutes = .05);
		int total = 24000;
		int[] q = multi((s, m) -> {
			m.reset(s);
			int hits = 0, afterHit = 0, hitAfterHit = 0, dry = 0, longest = 0, again = 0;
			boolean was = false;
			for (int n = 0; n < total; ) {
				Multiverse.tick(s);
				if (m.clock(Earth.HOME).checks == n) continue;
				n = m.clock(Earth.HOME).checks;
				boolean hit = now(m) != null;
				if (was) afterHit++;
				if (was && hit) hitAfterHit++;
				if (dry >= 20) again++;
				if (hit) {
					hits++;
					m.stop(s, Earth.HOME);
					longest = Math.max(longest, dry);
					dry = 0;
				} else dry++;
				was = hit;
			}
			return new int[]{hits, afterHit, hitAfterHit, longest, m.clock(Earth.HOME).hits};
		});
		double share = 100.0 * q[0] / total, wide = 100 * 4 * Math.sqrt(.05 * .95 / total);
		check("the share of hits is 5 % within four standard deviations", Math.abs(share - 5) < wide, String.format("%d of %d checks = %.3f %% (allowed 5 +- %.3f)", q[0], total, share, wide));
		check("the mean wait is about ten hours with the default interval", Math.abs(total / (double) q[0] * .5 - 10) < 1.3, String.format("%.2f h", total / (double) q[0] * .5));
		check("a hit does not change the next throw", Math.abs(100.0 * q[2] / Math.max(1, q[1]) - 5) < 400 * Math.sqrt(.05 * .95 / Math.max(1, q[1])), q[2] + " of " + q[1]);
		check("nothing is guaranteed after many misses", q[3] > 60, "longest row without one: " + q[3] + " checks");
		// 3. only one at a time, and no throw while it lasts
		String one = multi((s, m) -> {
			m.reset(s);
			m.start(Earth.HOME, Phase.ANOMALIES, null);
			int before = m.clock(Earth.HOME).checks;
			for (int t = 0; t < 2000; t++) Multiverse.tick(s);
			boolean second = m.start(Earth.HOME, Phase.ANOMALIES, null) != null;
			return (m.clock(Earth.HOME).checks == before && !second && m.incursions().size() == 1) + "";
		});
		check("only one active incursion, no checks while it lasts", one.equals("true"), one);
		// 4. chances of nothing and of everything
		int[] ends = multi((s, m) -> {
			int[] out = new int[2];
			for (int k = 0; k < 2; k++) {
				OwConfig.get().incursions.probability = k * 100;
				for (int n = 0; n < 400; n++) {
					m.stop(s, Earth.HOME);
					if (m.check(Earth.HOME) != null) out[k]++;
				}
			}
			m.reset(s);
			return out;
		});
		check("0 % never, 100 % always", ends[0] == 0 && ends[1] == 400, ends[0] + " / " + ends[1]);
		// 5. everything about the schedule is saved
		run(() -> {
			OwConfig.get().incursions.probability = 5;
			OwConfig.get().incursions.intervalMinutes = 30;
		});
		multi((s, m) -> {
			for (int t = 0; t < 12345; t++) Multiverse.tick(s);
			return null;
		});
		int left = multi((s, m) -> m.untilCheck(Earth.HOME));
		quitToTitle();
		load("rules_clock");
		ticks(5);
		int then = multi((s, m) -> m.untilCheck(Earth.HOME));
		check("the time to the next check survives saving", then <= left && then > left - 400, left + " > " + then);
		// 6. it is world time: a day skipped with a bed or a command is no active time
		cmd("time add 100000");
		ticks(5);
		int skipped = multi((s, m) -> m.untilCheck(Earth.HOME));
		check("turning the clock forward does not bring it closer", skipped > then - 400, then + " > " + skipped);
	}

	// ------------------------------------------------------------------ the commands

	/** Runs a command as the server would for this player. @return what it returns, and what it says */
	private String say(String command, int level) {
		return server(s -> {
			StringBuilder out = new StringBuilder();
			ServerCommandSource source = s.getPlayerManager().getPlayerList().getFirst().getCommandSource().withLevel(level).withOutput(new net.minecraft.server.command.CommandOutput() {
				@Override
				public void sendMessage(net.minecraft.text.Text message) {
					out.append(message.getString()).append(" | ");
				}

				@Override
				public boolean shouldReceiveFeedback() {
					return true;
				}

				@Override
				public boolean shouldTrackOutput() {
					return true;
				}

				@Override
				public boolean shouldBroadcastConsoleToOps() {
					return false;
				}
			});
			var d = s.getCommandManager().getDispatcher();
			ParseResults<ServerCommandSource> p = d.parse(command, source);
			try {
				return d.execute(p) + ": " + out;
			} catch (Exception e) {
				return "ERROR " + e.getMessage();
			}
		});
	}

	private Set<String> complete(String typed) {
		return server(s -> {
			var d = s.getCommandManager().getDispatcher();
			try {
				return d.getCompletionSuggestions(d.parse(typed, s.getCommandSource())).get().getList().stream().map(x -> x.getText()).collect(Collectors.toSet());
			} catch (Exception e) {
				return Set.of(e.toString());
			}
		});
	}

	private String phase() {
		return multi((s, m) -> now(m) == null ? "none" : now(m).running() ? now(m).phase().key() : now(m).outcome().key());
	}

	private void commands() {
		begin();
		say("incursion reset", 2);
		Set<String> all = complete("incursion ");
		check("tab completion knows every command", all.equals(Set.of("start", "force", "status", "stop", "resolve", "advance", "reset", "check", "probability", "interval")), all);
		check("and every phase", complete("incursion start ").equals(Set.of("anomalies", "instability", "emergence", "critical", "final")), complete("incursion start "));
		check("somebody without rights may not use it", say("incursion start", 0).startsWith("ERROR") && phase().equals("none"), say("incursion start", 0));
		check("status without an event", say("incursion status", 2).contains("5"), say("incursion status", 2));
		String r = say("incursion start", 2);
		check("start", r.startsWith("1") && phase().equals("anomalies"), r);
		r = say("incursion start", 2);
		check("no second one", r.startsWith("0") && multi((s, m) -> m.incursions().size()) == 1, r);
		for (String next : new String[]{"instability", "emergence", "critical", "final"}) {
			r = say("incursion advance", 2);
			check("advance to " + next, r.startsWith("1") && phase().equals(next), r);
		}
		r = say("incursion advance", 2);
		check("the last phase has no next one", r.startsWith("0") && phase().equals("final"), r);
		r = say("incursion stop", 2);
		check("stop", r.startsWith("1") && phase().equals("none"), r);
		check("stop without an event says so", say("incursion stop", 2).startsWith("0") && say("incursion resolve", 2).startsWith("0") && say("incursion advance", 2).startsWith("0"), say("incursion stop", 2));
		for (Phase p : Phase.ALL) {
			r = say("incursion start " + p.key(), 2);
			ticks(3);
			String seen = call(() -> Other.here() == null ? "nothing" : Other.here().phase().key());
			check("start " + p.key() + " reaches the client", phase().equals(p.key()) && seen.equals(p.key()), r + " client: " + seen);
			say("incursion stop", 2);
		}
		r = say("incursion start critical rime", 2);
		check("a chosen Earth", multi((s, m) -> now(m).target) == Earth.RIME, r);
		r = say("incursion resolve", 2);
		check("resolve prevents it", r.startsWith("1") && phase().equals("prevented"), r);
		say("incursion stop", 2);
		r = say("incursion force", 2);
		check("force", r.startsWith("1") && phase().equals("anomalies"), r);
		say("incursion reset", 2);
		check("reset", phase().equals("none"), "");
		say("incursion probability 0", 2);
		r = say("incursion check", 2);
		check("check at 0 %: nothing", r.startsWith("1") && phase().equals("none"), r);
		say("incursion probability 100", 2);
		r = say("incursion check", 2);
		check("check at 100 %: an incursion", r.startsWith("2") && phase().equals("anomalies"), r);
		say("incursion reset", 2);
		r = say("incursion probability 12.5", 2) + say("incursion interval 45", 2);
		check("probability and interval are set", OwConfig.get().incursions.probability == 12.5 && multi((s, m) -> m.untilCheck(Earth.HOME)) > 45 * 1200 - 50, r);
		check("nonsense is refused", say("incursion probability 101", 2).startsWith("ERROR") && say("incursion interval 0", 2).startsWith("ERROR"), "");
		say("incursion start emergence viridia", 2);
		ticks(40);
		float[] before = multi((s, m) -> new float[]{now(m).ticks(), now(m).length(), now(m).stability(), now(m).seed});
		quitToTitle();
		run(OwConfig::load);                                                 // as after a restart
		load("rules_cmds");
		ticks(5);
		float[] after = multi((s, m) -> now(m) == null ? new float[4] : new float[]{now(m).ticks(), now(m).length(), now(m).stability(), now(m).seed});
		check("probability and interval survive a restart", OwConfig.get().incursions.probability == 12.5 && OwConfig.get().incursions.intervalMinutes == 45, OwConfig.get().incursions.probability + " %, " + OwConfig.get().incursions.intervalMinutes);
		check("the event goes on where it was", phase().equals("emergence") && multi((s, m) -> now(m).target) == Earth.VIRIDIA && after[0] >= before[0] && after[0] < before[0] + 400 && after[1] == before[1] && Math.abs(after[2] - before[2]) < 1 && after[3] == before[3], java.util.Arrays.toString(before) + " " + java.util.Arrays.toString(after));
		r = say("incursion status", 2);
		check("status tells phase, target, time, stability and options", r.startsWith("3") && r.contains("E-088") && r.contains("3/5"), r);
		say("incursion reset", 2);
		say("incursion probability 5", 2);
		say("incursion interval 30", 2);
	}

	// ------------------------------------------------------------------ the whole way

	/** Nothing shortened: the schedule in the running game, and one incursion from its first sign to its end, with the server running as fast as it can. */
	private void full() {
		OwConfig.Incursions c = OwConfig.get().incursions, d = new OwConfig.Incursions();
		check("nothing is shortened", java.util.Arrays.equals(c.phaseMinutes, d.phaseMinutes) && c.variation == d.variation && c.intervalMinutes == 30, java.util.Arrays.toString(c.phaseMinutes));
		begin();
		say("incursion reset", 2);
		say("incursion probability 0", 2);                     // only to count, so that none begins meanwhile
		java.util.function.Supplier<long[]> at = () -> multi((s, m) -> new long[]{s.getOverworld().getTime(), m.clock(Earth.HOME).ticks, m.clock(Earth.HOME).checks});
		long[] a = at.get();
		sprint(75_000);
		long[] b = at.get();
		long went = b[0] - a[0], checks = b[2] - a[2];
		check("in the running game every tick of the world counts once, and there is a check every 36000", went >= 75_000 && checks == 2 && checks * 36_000 + b[1] - a[1] == went, went + " ticks, " + checks + " checks, " + b[1] + " since the last");
		say("incursion probability 5", 2);
		say("incursion start anomalies rime", 2);
		int total = multi((s, m) -> now(m).total());
		long t0 = at.get()[0], real = System.nanoTime();
		cmd("tick sprint " + (total + 9000));
		List<String> seen = new ArrayList<>();
		long[] end = {0};
		float[] storm = {0};
		until(20 * 1100, () -> {
			String p = phase();
			if (seen.isEmpty() || !seen.getLast().startsWith(p)) {
				end[0] = at.get()[0] - t0;
				seen.add(p + " at " + end[0] / 1200 + " min");
			}
			storm[0] = Math.max(storm[0], Weather.storm(1));
			return p.equals("collapse") || p.equals("prevented") || p.equals("none");
		});
		System.out.println("[harness] real seconds " + (System.nanoTime() - real) / 1_000_000_000L);
		check("one incursion at its real length goes through all five phases by itself", seen.size() == 6 && seen.getLast().startsWith("collapse"), seen);
		check("which takes two to four hours", end[0] >= 2 * 72_000 && end[0] <= 4 * 72_000 && Math.abs(end[0] - total) < 400, end[0] / 72_000.0 + " h, planned " + total / 72_000.0);
		check("with a storm at its height", storm[0] > .3f, storm[0]);
		cmd("tick sprint stop");
		until(3000, () -> phase().equals("none"));
		check("the player and the world are fine", pilot(p -> p.isAlive()) && multi((s, m) -> m.gone(Earth.RIME)), "");
		say("incursion reset", 2);
	}

	private void sprint(int ticks) {
		cmd("tick sprint " + ticks);
		ticks(10);
		until(20 * 900, () -> !server(s -> s.getTickManager().isSprinting()));
	}

	private void course() {
		double[] usual = new OwConfig.Incursions().phaseMinutes;
		double hours = 0;
		for (double v : usual) hours += v / 60;
		check("the whole way takes two to four hours", hours * .8 >= 2 && hours * 1.2 <= 4, hours);
		run(() -> {
			OwConfig.Incursions c = OwConfig.get().incursions;
			c.phaseMinutes = new double[]{.25, .25, .25, .25, .25};
			c.variation = 0;
			c.aftermathMinutes = .5;
		});
		begin();
		cmd("give @s diamond 7");
		world(w -> {
			for (int i = 0; i < 9; i++) w.setBlockState(new BlockPos(20 + i % 3, -60, 20 + i / 3), Blocks.DIAMOND_BLOCK.getDefaultState());
			return null;
		});
		say("incursion reset", 2);
		say("incursion start anomalies cinder", 2);
		List<String> seen = new ArrayList<>();
		float[] max = {0, 0};
		int[] most = {0};
		until(2600, () -> {
			String p = phase();
			if (seen.isEmpty() || !seen.getLast().equals(p)) seen.add(p);
			max[0] = Math.max(max[0], Weather.storm(1));
			most[0] = Math.max(most[0], world(w -> {
				int n = 0;
				for (var e : w.iterateEntities()) if (e instanceof RiftEntity) n++;
				return n;
			}));
			return p.equals("collapse");
		});
		check("the phases follow each other by themselves, and nobody prevents it", seen.equals(List.of("anomalies", "instability", "emergence", "critical", "final", "collapse")), seen);
		check("there are fractures", most[0] > 0, most[0]);
		check("the weather gets worse with it", max[0] > .15f, max[0]);
		until(3000, () -> phase().equals("none"));
		check("afterwards that Earth is gone, and there is something left in the sky", multi((s, m) -> m.gone(Earth.CINDER) && m.aftermath(Earth.HOME) != null), phase());
		int[] kept = world(w -> {
			int n = 0;
			for (int i = 0; i < 9; i++) if (w.getBlockState(new BlockPos(20 + i % 3, -60, 20 + i / 3)).isOf(Blocks.DIAMOND_BLOCK)) n++;
			return new int[]{n, pilotItems()};
		});
		check("buildings and belongings are still there", kept[0] == 9 && kept[1] == 7, kept[0] + " blocks, " + kept[1] + " diamonds");
		check("the player is alive", pilot(p -> p.isAlive()), "");
		quitToTitle();
		load("rules_course");
		ticks(5);
		check("the world can be loaded again, and remembers", multi((s, m) -> m.gone(Earth.CINDER)) && world(w -> w.getBlockState(new BlockPos(20, -60, 20)).isOf(Blocks.DIAMOND_BLOCK)), "");
		String back = say("incursion reset", 2);
		check("reset brings everything back", !multi((s, m) -> m.gone(Earth.CINDER)) && multi((s, m) -> m.candidates(Earth.HOME).size()) == 4, back);
		// anchors hold part of it, closing fractures gives something back: reality can be kept
		multi((s, m) -> {
			for (int i = 0; i < 4; i++) m.device(s.getOverworld(), new BlockPos(1000 + i, 0, 0), Multiverse.Device.Kind.ANCHOR, true);
			return null;
		});
		float hold = multi((s, m) -> m.hold(Earth.HOME));
		check("four anchors hold back a good part of the wear", hold > .4f && hold < .61f, hold);
		say("incursion start anomalies prisma", 2);
		seen.clear();
		until(2200, () -> {
			String p = phase();
			if (seen.isEmpty() || !seen.getLast().equals(p)) seen.add(p);
			if (server(s -> s.getTicks()) % 2 == 0) world(w -> {
				for (var e : List.copyOf(w.getEntitiesByType(dev.orbitwright.registry.ModEntities.RIFT, r -> true))) if (e.behind() != null && Multiverse.get(w.getServer()).incursion(w) != null) {
					Multiverse.get(w.getServer()).sealed(w, null);
					e.discard();
				}
				return null;
			});
			return p.equals("prevented") || p.equals("collapse");
		});
		check("with anchors and closed fractures it is prevented", seen.getLast().equals("prevented"), seen + " stability " + multi((s, m) -> now(m).stability()));
		until(2000, () -> phase().equals("none"));
		check("and the other Earth lives on", !multi((s, m) -> m.gone(Earth.PRISMA)) && multi((s, m) -> m.aftermath(Earth.HOME).outcome()) == Outcome.PREVENTED, "");
		run(() -> OwConfig.get().incursions = new OwConfig.Incursions());
	}

	private static int pilotItems() {
		var s = net.minecraft.client.MinecraftClient.getInstance().getServer();
		return s == null ? -1 : s.getPlayerManager().getPlayerList().getFirst().getInventory().count(Items.DIAMOND);
	}

	// ------------------------------------------------------------------ two players

	private void mark(String name) throws Exception {
		Files.writeString(out.resolve(scenario + "_" + name + ".mark"), "x");
	}

	private void await(String name) {
		long limit = System.currentTimeMillis() + 90_000;
		while (!Files.exists(out.resolve((part.equals("host") ? "sync_guest_" : "sync_host_") + name + ".mark"))) {
			sleep(50);
			if (System.currentTimeMillis() > limit) throw new IllegalStateException("other client never reached " + name);
		}
	}

	private void host() throws Exception {
		create("sync", true, GameMode.CREATIVE);
		cmd("tp @s 0 -60 0 0 0");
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
		check("the other player joins", until(900, () -> server(s -> s.getPlayerManager().getPlayerList().size()) == 2), "");
		cmd("gamemode creative Wingman");
		say("incursion start emergence rime", 2);
		cmd("orbitwright weather storm");
		cmd("orbitwright tornado 60");
		cmd("orbitwright suit Wingman mk_2");
		cmd("orbitwright suit @s mk_2");
		server(s -> OwConfig.get().weather.icing = .0001);
		cmd("orbitwright ice @s 70");
		ticks(60);
		mark("event");
		await("seen");
		server(s -> {
			Skies.bolt(s.getOverworld(), new dev.orbitwright.net.BoltPayload(dev.orbitwright.net.BoltPayload.Kind.GROUND, 0, -60, 200, 1, 0xFFFFFF, 1));
			return null;
		});
		say("incursion advance", 2);
		ticks(20);
		mark("critical");
		await("seen2");
		say("incursion stop", 2);
		ticks(20);
		mark("stopped");
		await("done");
	}

	private void guest() throws Exception {
		await("open");
		run(() -> ConnectScreen.connect(new TitleScreen(), mc, new ServerAddress("127.0.0.1", PORT), new ServerInfo("test", "127.0.0.1:" + PORT, ServerInfo.ServerType.OTHER), false, null));
		check("joined", until(900, () -> mc.world != null && mc.player != null), "");
		await("event");
		check("the guest sees the same incursion", until(200, () -> Other.here() != null && Other.here().phase() == Phase.EMERGENCE && Other.here().target == Earth.RIME), "");
		check("the guest has the same weather", until(200, () -> Weather.known() && Weather.storm(1) > .3f && Weather.funnels().size() == 1), Weather.storm(1) + ", " + Weather.funnels().size());
		float ice = call(() -> mc.world.getPlayers().stream().filter(p -> p != mc.player).map(Icing::level).findFirst().orElse(-1f));
		check("the guest sees the ice on the other suit", Math.abs(ice - .7f) < .05f, ice);
		int bolts = Bolts.seen;
		shot("guest");
		mark("seen");
		await("critical");
		check("the guest sees the next phase", until(100, () -> Other.here() != null && Other.here().phase() == Phase.CRITICAL), "");
		check("the guest sees lightning", Bolts.seen > bolts, Bolts.seen - bolts);
		mark("seen2");
		await("stopped");
		check("the guest sees that it is over", until(100, () -> Other.here() == null), "");
		mark("done");
		ticks(20);
	}
}
