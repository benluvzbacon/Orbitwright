package dev.orbitwright.command;

import dev.orbitwright.weather.Skies;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.orbitwright.cinema.Deployments;
import dev.orbitwright.config.OwConfig;
import dev.orbitwright.net.OwNetworking;
import dev.orbitwright.registry.ModItems;
import dev.orbitwright.research.ResearchState;
import dev.orbitwright.suit.SuitLoadout;
import dev.orbitwright.suit.SuitManager;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;

import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

/** /orbitwright suit|unlock|lock|charge|config - operator tools for creative play and administration. */
public final class OwCommand {
	public static void init() {
		CommandRegistrationCallback.EVENT.register((dispatcher, access, env) -> dispatcher.register(literal("orbitwright").requires(s -> s.hasPermissionLevel(2))
				.then(literal("suit").then(argument("players", EntityArgumentType.players()).then(suits(false).executes(c -> each(c, OwCommand::wear)))))
				.then(literal("unlock").then(argument("players", EntityArgumentType.players()).then(suits(true).executes(c -> each(c, OwCommand::unlock)))))
				.then(literal("lock").then(argument("players", EntityArgumentType.players()).executes(c -> {
					for (ServerPlayerEntity p : EntityArgumentType.getPlayers(c, "players")) ResearchState.get(p.server).lockAll(p.server, p.getUuid());
					c.getSource().sendFeedback(() -> Text.translatable("command.orbitwright.locked"), true);
					return 1;
				})))
				.then(literal("charge").then(argument("players", EntityArgumentType.players()).executes(c -> {
					for (ServerPlayerEntity p : EntityArgumentType.getPlayers(c, "players")) SuitManager.charge(p, Integer.MAX_VALUE / 2);
					c.getSource().sendFeedback(() -> Text.translatable("command.orbitwright.charged"), true);
					return 1;
				})))
				.then(literal("quests").then(argument("players", EntityArgumentType.players()).then(literal("reset").executes(c -> {
					for (ServerPlayerEntity p : EntityArgumentType.getPlayers(c, "players")) dev.orbitwright.quest.QuestEngine.reset(p);
					c.getSource().sendFeedback(() -> Text.translatable("command.orbitwright.quests_reset"), true);
					return 1;
				})).then(literal("complete").then(argument("quest", StringArgumentType.word()).suggests((c, b) -> {
					b.suggest("all");
					for (String q : dev.orbitwright.quest.Quests.ALL.keySet()) if (q.startsWith(b.getRemainingLowerCase())) b.suggest(q);
					return b.buildFuture();
				}).executes(c -> {
					String name = StringArgumentType.getString(c, "quest");
					dev.orbitwright.quest.Quests.Quest q = dev.orbitwright.quest.Quests.get(name);
					if (q == null && !name.equals("all")) {
						c.getSource().sendError(Text.translatable("command.orbitwright.quests_unknown", name));
						return 0;
					}
					for (ServerPlayerEntity p : EntityArgumentType.getPlayers(c, "players")) dev.orbitwright.quest.QuestEngine.complete(p, q);
					c.getSource().sendFeedback(() -> Text.translatable("command.orbitwright.quests_done"), true);
					return 1;
				})))))
				.then(weather("clear", Skies.Kind.CLEAR, weather("overcast", Skies.Kind.OVERCAST, weather("rain", Skies.Kind.RAIN, weather("storm", Skies.Kind.STORM, literal("weather"))))))
				.then(literal("wear").then(argument("players", EntityArgumentType.players()).then(argument("percent", com.mojang.brigadier.arguments.IntegerArgumentType.integer(0, 100)).executes(c -> {
					int n = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "percent"), all = 0;
					for (ServerPlayerEntity p : EntityArgumentType.getPlayers(c, "players")) if (dev.orbitwright.suit.SuitWear.age(p, n / 100f)) all++;
					return all;
				}))))
				.then(literal("ice").then(argument("players", EntityArgumentType.players()).then(argument("percent", com.mojang.brigadier.arguments.IntegerArgumentType.integer(0, 100)).executes(c -> {
					Collection<ServerPlayerEntity> all = EntityArgumentType.getPlayers(c, "players");
					int percent = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "percent");
					for (ServerPlayerEntity p : all) dev.orbitwright.suit.Icing.put(p, percent / 100f);
					c.getSource().sendFeedback(() -> Text.translatable("command.orbitwright.ice", all.size(), percent), true);
					return all.size();
				}))))
				.then(literal("tornado").executes(c -> tornado(c.getSource(), 70, .9f)).then(argument("distance", com.mojang.brigadier.arguments.IntegerArgumentType.integer(10, 400)).executes(c -> tornado(c.getSource(), com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "distance"), .9f))
						.then(argument("strength", com.mojang.brigadier.arguments.FloatArgumentType.floatArg(.2f, 1.3f)).executes(c -> tornado(c.getSource(), com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "distance"), com.mojang.brigadier.arguments.FloatArgumentType.getFloat(c, "strength"))))))
				.then(literal("earth").executes(c -> earths(c.getSource())).then(argument("number", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1)).suggests((c, b) -> {
					for (int n : dev.orbitwright.multiverse.Homes.get(c.getSource().getServer()).numbers()) b.suggest(n);
					return b.buildFuture();
				}).executes(c -> {
					int n = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "number");
					if (dev.orbitwright.multiverse.Escape.go(c.getSource().getPlayerOrThrow(), n)) return n;
					c.getSource().sendError(Text.translatable("command.orbitwright.earth_gone", n));
					return 0;
				})))
				.then(literal("config").then(literal("reload").executes(c -> {
					OwConfig.load();
					OwNetworking.syncConfig(c.getSource().getServer());
					c.getSource().sendFeedback(() -> Text.translatable("command.orbitwright.reloaded"), true);
					return 1;
				})))));
	}

	private static com.mojang.brigadier.builder.RequiredArgumentBuilder<ServerCommandSource, String> suits(boolean all) {
		return argument("suit", StringArgumentType.word()).suggests((c, b) -> {
			if (all) b.suggest("all");
			for (SuitType t : SuitType.values()) if (t.key.startsWith(b.getRemainingLowerCase())) b.suggest(t.key);
			return b.buildFuture();
		});
	}

	private static int earths(ServerCommandSource s) {
		dev.orbitwright.multiverse.Homes h = dev.orbitwright.multiverse.Homes.get(s.getServer());
		s.sendFeedback(() -> Text.translatable("command.orbitwright.earth_list", String.join(", ", h.numbers().stream().map(String::valueOf).toList()), h.now()), false);
		return h.count();
	}

	private interface Action {
		void run(ServerPlayerEntity player, SuitType suit);
	}

	private static int each(CommandContext<ServerCommandSource> c, Action action) throws CommandSyntaxException {
		String name = StringArgumentType.getString(c, "suit");
		SuitType one = SuitType.byKey(name);
		List<SuitType> list = one != null ? List.of(one) : name.equals("all") ? Arrays.asList(SuitType.values()) : List.of();
		if (list.isEmpty()) {
			c.getSource().sendError(Text.translatable("command.orbitwright.unknown", name));
			return 0;
		}
		Collection<ServerPlayerEntity> players = EntityArgumentType.getPlayers(c, "players");
		for (ServerPlayerEntity p : players) for (SuitType t : list) action.run(p, t);
		c.getSource().sendFeedback(() -> Text.translatable("command.orbitwright.done", name, players.size()), true);
		return players.size();
	}

	private static void wear(ServerPlayerEntity p, SuitType t) {
		Deployments.cancel(p);
		SuitLoadout old = SuitLoadout.of(p);
		for (SuitSlot s : SuitSlot.VALUES) {
			if (!old.get(s).isEmpty()) p.getInventory().offerOrDrop(old.get(s));
			SuitManager.equip(p, s, ModItems.charged(ModItems.piece(t, s)));
		}
	}

	private static void unlock(ServerPlayerEntity p, SuitType t) {
		ResearchState.get(p.server).unlock(p.server, p.getUuid(), t);
	}

	private static com.mojang.brigadier.builder.LiteralArgumentBuilder<ServerCommandSource> weather(String name, Skies.Kind kind, com.mojang.brigadier.builder.LiteralArgumentBuilder<ServerCommandSource> to) {
		return to.then(literal(name).executes(c -> {
			net.minecraft.server.world.ServerWorld w = c.getSource().getWorld();
			if (dev.orbitwright.multiverse.Earth.of(w.getRegistryKey()) == null) {
				c.getSource().sendError(Text.translatable("command.orbitwright.tornado_none"));
				return 0;
			}
			Skies.get(w).set(w, kind, 24000);
			c.getSource().sendFeedback(() -> Text.translatable("command.orbitwright.weather", name), true);
			return 1;
		}));
	}

	/** In front of whoever asks for it, already in full strength. It lasts five minutes and brings the storm it needs. */
	private static int tornado(ServerCommandSource s, int distance, float strength) {
		net.minecraft.server.world.ServerWorld w = s.getWorld();
		if (dev.orbitwright.multiverse.Earth.of(w.getRegistryKey()) == null) {
			s.sendError(Text.translatable("command.orbitwright.tornado_none"));
			return 0;
		}
		net.minecraft.util.math.Vec3d p = s.getPosition().add(net.minecraft.util.math.Vec3d.fromPolar(0, s.getRotation().y).multiply(distance));
		Skies sky = Skies.get(w);
		if (sky.kind(w) != Skies.Kind.STORM) sky.set(w, Skies.Kind.STORM, 12000);
		sky.rise(.6f);
		sky.spawn(w, p.x, p.z, strength, 7600).grown();
		s.sendFeedback(() -> Text.translatable("command.orbitwright.tornado", distance), true);
		return 1;
	}
}
