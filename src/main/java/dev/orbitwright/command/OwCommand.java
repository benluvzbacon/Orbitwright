package dev.orbitwright.command;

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
}
