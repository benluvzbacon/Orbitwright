package dev.orbitwright.command;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import dev.orbitwright.config.OwConfig;
import dev.orbitwright.multiverse.Earth;
import dev.orbitwright.multiverse.Incursion;
import dev.orbitwright.multiverse.Multiverse;
import dev.orbitwright.multiverse.Outcome;
import dev.orbitwright.multiverse.Phase;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

/** /incursion: every part of it works on {@link Multiverse}, the same state the game itself runs on. */
public final class IncursionCommand {
	private static final SuggestionProvider<ServerCommandSource> EARTHS = (c, b) -> {
		Earth here = earth(c.getSource());
		for (Earth e : Multiverse.get(c.getSource().getServer()).candidates(here)) if (e.key.startsWith(b.getRemainingLowerCase())) b.suggest(e.key, e.title());
		return b.buildFuture();
	};

	public static void init() {
		CommandRegistrationCallback.EVENT.register((dispatcher, access, env) -> {
			var start = literal("start").executes(c -> start(c, Phase.ANOMALIES, null));
			for (Phase p : Phase.ALL) start.then(literal(p.key()).executes(c -> start(c, p, null))
					.then(argument("earth", StringArgumentType.word()).suggests(EARTHS).executes(c -> start(c, p, StringArgumentType.getString(c, "earth")))));
			dispatcher.register(literal("incursion").requires(s -> s.hasPermissionLevel(2)).executes(IncursionCommand::status)
					.then(start)
					.then(literal("force").executes(c -> start(c, Phase.ANOMALIES, null)))
					.then(literal("status").executes(IncursionCommand::status))
					.then(literal("stop").executes(IncursionCommand::stop))
					.then(literal("resolve").executes(IncursionCommand::resolve))
					.then(literal("advance").executes(IncursionCommand::advance))
					.then(literal("reset").executes(IncursionCommand::reset))
					.then(literal("check").executes(IncursionCommand::check))
					.then(literal("probability").executes(c -> say(c, "probability_is", false, number(OwConfig.get().incursions.probability)))
							.then(argument("percentage", DoubleArgumentType.doubleArg(0, 100)).suggests((c, b) -> b.suggest("5").buildFuture()).executes(c -> {
								double v = DoubleArgumentType.getDouble(c, "percentage");
								OwConfig.get().incursions.probability = v;
								OwConfig.save();
								return say(c, "probability", true, number(v));
							})))
					.then(literal("interval").executes(c -> say(c, "interval_is", false, number(OwConfig.get().incursions.intervalMinutes)))
							.then(argument("minutes", DoubleArgumentType.doubleArg(.05, 10080)).suggests((c, b) -> b.suggest("30").buildFuture()).executes(c -> {
								double v = DoubleArgumentType.getDouble(c, "minutes");
								OwConfig.get().incursions.intervalMinutes = v;
								OwConfig.save();
								return say(c, "interval", true, number(v));
							}))));
		});
	}

	/** The Earth the command is given on; from the Nether, the End or space it means the home world. */
	private static Earth earth(ServerCommandSource s) {
		Earth e = Earth.of(s.getWorld().getRegistryKey());
		return e == null ? Earth.HOME : e;
	}

	private static String number(double v) {
		return v == Math.rint(v) ? String.valueOf((long) v) : String.format(Locale.ROOT, "%.2f", v).replaceAll("0+$", "");
	}

	static String time(int ticks) {
		int s = Math.max(0, ticks / 20);
		return s >= 3600 ? String.format(Locale.ROOT, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) : String.format(Locale.ROOT, "%d:%02d", s / 60, s % 60);
	}

	private static int say(CommandContext<ServerCommandSource> c, String key, boolean ops, Object... args) {
		c.getSource().sendFeedback(() -> Text.translatable("command.orbitwright.incursion." + key, args), ops);
		return 1;
	}

	private static int fail(CommandContext<ServerCommandSource> c, String key, Object... args) {
		c.getSource().sendError(Text.translatable("command.orbitwright.incursion." + key, args));
		return 0;
	}

	@Nullable
	private static Incursion running(CommandContext<ServerCommandSource> c) {
		return Multiverse.get(c.getSource().getServer()).incursion(earth(c.getSource()));
	}

	// ------------------------------------------------------------------ the commands

	private static int start(CommandContext<ServerCommandSource> c, Phase phase, @Nullable String target) {
		Multiverse m = Multiverse.get(c.getSource().getServer());
		Earth here = earth(c.getSource());
		Incursion now = m.incursion(here);
		if (now != null) return fail(c, now.running() ? "already" : "ending", now.target.designation, now.phase().title());
		Earth to = target == null ? null : Earth.byKey(target.toLowerCase(Locale.ROOT));
		if (target != null && (to == null || !m.candidates(here).contains(to))) return fail(c, "unknown_earth", target);
		if (m.candidates(here).isEmpty()) return fail(c, "no_earth");
		Incursion i = m.start(here, phase, to);
		if (i == null) return fail(c, "no_earth");
		return say(c, "started", true, i.target.designation, i.target.title(), phase.number(), phase.title());
	}

	private static int stop(CommandContext<ServerCommandSource> c) {
		if (running(c) == null) return fail(c, "none");
		Multiverse.get(c.getSource().getServer()).stop(c.getSource().getServer(), earth(c.getSource()));
		return say(c, "stopped", true);
	}

	private static int resolve(CommandContext<ServerCommandSource> c) {
		Incursion i = running(c);
		if (i == null) return fail(c, "none");
		if (!i.running()) return fail(c, "ending", i.target.designation, i.phase().title());
		Multiverse.get(c.getSource().getServer()).end(i, Outcome.PREVENTED);
		return say(c, "resolved", true, i.target.designation);
	}

	private static int advance(CommandContext<ServerCommandSource> c) {
		Incursion i = running(c);
		if (i == null) return fail(c, "none");
		if (!i.running()) return fail(c, "ending", i.target.designation, i.phase().title());
		if (!Multiverse.get(c.getSource().getServer()).advance(i)) return fail(c, "last_phase", time(i.left()));
		return say(c, "advanced", true, i.phase().number(), i.phase().title());
	}

	private static int reset(CommandContext<ServerCommandSource> c) {
		int back = Multiverse.get(c.getSource().getServer()).reset(c.getSource().getServer());
		return say(c, "reset", true, back);
	}

	private static int check(CommandContext<ServerCommandSource> c) {
		Multiverse m = Multiverse.get(c.getSource().getServer());
		Earth here = earth(c.getSource());
		if (m.incursion(here) != null) return fail(c, "already", m.incursion(here).target.designation, m.incursion(here).phase().title());
		if (m.candidates(here).isEmpty()) return fail(c, "no_earth");
		Incursion i = m.check(here);
		String p = number(OwConfig.get().incursions.probability);
		say(c, i == null ? "check_nothing" : "check_hit", true, p, i == null ? "" : i.target.designation);
		return i == null ? 1 : 2;
	}

	private static int status(CommandContext<ServerCommandSource> c) {
		Multiverse m = Multiverse.get(c.getSource().getServer());
		Earth here = earth(c.getSource());
		Incursion i = m.incursion(here);
		OwConfig.Incursions k = OwConfig.get().incursions;
		MutableText t = Text.translatable("command.orbitwright.incursion.status.title", here.designation, here.title()).formatted(Formatting.AQUA);
		if (i == null) {
			t.append("\n").append(Text.translatable("command.orbitwright.incursion.status.calm").formatted(Formatting.GREEN));
			t.append("\n").append(Text.translatable(k.enabled ? "command.orbitwright.incursion.status.next" : "command.orbitwright.incursion.status.off", time(m.untilCheck(here)), number(k.probability), number(k.intervalMinutes)).formatted(Formatting.GRAY));
		} else {
			line(t, "phase", i.running() ? i.phase().title().copy().append(" (" + i.phase().number() + "/5)") : i.outcome().title(), Formatting.GOLD);
			line(t, "progress", Math.round(i.progress() * 100) + " %", Formatting.WHITE);
			line(t, "target", i.target.designation + " \"" + i.target.title().getString() + "\"", Formatting.LIGHT_PURPLE);
			line(t, "left", i.running() ? time(i.left()) : time(i.outcome().ticks - i.outcomeTicks()), Formatting.WHITE);
			line(t, "stability", String.format(Locale.ROOT, "%.1f %%", i.stability()), i.stability() > k.holdsAt ? Formatting.GREEN : i.stability() > 25 ? Formatting.YELLOW : Formatting.RED);
			MutableText o = Text.empty();
			for (String v : i.options()) o.append(o.getSiblings().isEmpty() ? "" : ", ").append(Text.translatable("incursion.orbitwright.option." + v));
			line(t, "options", i.running() ? o : Text.translatable("incursion.orbitwright.option.none"), Formatting.AQUA);
		}
		c.getSource().sendFeedback(() -> t, false);
		return i == null ? 0 : i.phase().number();
	}

	private static void line(MutableText t, String key, Object value, Formatting colour) {
		t.append("\n").append(Text.translatable("command.orbitwright.incursion.status." + key, (value instanceof Text x ? x.copy() : Text.literal(String.valueOf(value))).formatted(colour)).formatted(Formatting.GRAY));
	}
}
