package dev.orbitwright.net;

import dev.orbitwright.cinema.Deployments;
import dev.orbitwright.config.OwConfig;
import dev.orbitwright.jim.Jim;
import dev.orbitwright.jim.Order;
import dev.orbitwright.orbital.Orbital;
import dev.orbitwright.research.ResearchState;
import dev.orbitwright.space.Space;
import dev.orbitwright.suit.SuitManager;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.List;

public final class OwNetworking {
	public static void init() {
		PayloadTypeRegistry.playC2S().register(SuitActionPayload.ID, SuitActionPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(ConfigPayload.ID, ConfigPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(ResearchPayload.ID, ResearchPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(NoticePayload.ID, NoticePayload.CODEC);
		PayloadTypeRegistry.playS2C().register(FlightConfigPayload.ID, FlightConfigPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(PlanetPayload.ID, PlanetPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(MoonPayload.ID, MoonPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(OrbitalStatusPayload.ID, OrbitalStatusPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(OrbitalRequestPayload.ID, OrbitalRequestPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(LandRequestPayload.ID, LandRequestPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(LandPayload.ID, LandPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(JimLinePayload.ID, JimLinePayload.CODEC);
		PayloadTypeRegistry.playS2C().register(JimPanelPayload.ID, JimPanelPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(JimOrderPayload.ID, JimOrderPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(MultiversePayload.ID, MultiversePayload.CODEC);
		PayloadTypeRegistry.playS2C().register(AnomalyPayload.ID, AnomalyPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(SkyPayload.ID, SkyPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(BoltPayload.ID, BoltPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(ShipPayload.ID, ShipPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(QuestPayload.ID, QuestPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(QuestPayload.ID, (payload, context) -> dev.orbitwright.quest.QuestEngine.handle(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(ShipPayload.ID, (payload, context) -> {
			dev.orbitwright.entity.StarshipEntity ship = dev.orbitwright.entity.StarshipEntity.of(context.player());
			if (ship == null) return;
			if (payload.what() == ShipPayload.LEAVE) ship.eject(context.player());
			else if (ship.pilot() != context.player()) return;
			else if (payload.what() >= ShipPayload.FIRE) ship.trigger(payload.what() == ShipPayload.FIRE);
			else ship.boost(payload.what() == ShipPayload.BOOST);
		});
		ServerPlayNetworking.registerGlobalReceiver(JimOrderPayload.ID, (payload, context) -> {
			ServerPlayerEntity p = context.player();
			dev.orbitwright.suit.SuitType[] all = dev.orbitwright.suit.SuitType.values();
			if (!Jim.linked(p) || payload.suit() >= all.length) return;
			Jim.hear(p, payload.suit() < 0 ? new Order(Order.What.RETURN, null, null, null) : Order.call(all[payload.suit()]));
		});
		ServerPlayNetworking.registerGlobalReceiver(LandRequestPayload.ID, (payload, context) -> dev.orbitwright.horizon.HorizonServer.request(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(OrbitalRequestPayload.ID, (payload, context) -> {
			switch (payload.request()) {
				case SCAN -> Orbital.show(context.player(), payload.site());
				case DEPLOY -> Orbital.deploy(context.player(), payload.site());
				case RETURN -> Orbital.recall(context.player());
			}
		});

		ServerPlayNetworking.registerGlobalReceiver(SuitActionPayload.ID, (payload, context) -> SuitManager.handleAction(context.player(), payload.action(), payload.pressed(), payload.value()));
		ServerPlayNetworking.registerGlobalReceiver(ConfigPayload.ID, (payload, context) -> {
			ServerPlayerEntity player = context.player();
			if (!player.hasPermissionLevel(2) && !player.server.isHost(player.getGameProfile())) return;
			apply(payload.values());
			OwConfig.save();
			syncConfig(player.server);
		});
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			ServerPlayerEntity player = handler.getPlayer();
			send(player, flightConfig());
			ResearchState.sync(player);
			SuitManager.onJoin(player);
			dev.orbitwright.multiverse.Multiverse.join(player);
			dev.orbitwright.weather.Skies.show(player);
			dev.orbitwright.quest.QuestEngine.join(player);
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			Deployments.onLeave(handler.getPlayer());
			SuitManager.onLeave(handler.getPlayer());
			Space.onLeave(handler.getPlayer());
		});
	}

	private static FlightConfigPayload flightConfig() {
		return new FlightConfigPayload(OwConfig.get().flightSpeed, OwConfig.get().flightAcceleration, OwConfig.get().spaceAltitude);
	}

	public static void syncConfig(MinecraftServer server) {
		for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
			send(p, flightConfig());
			ResearchState.sync(p);
			SuitManager.refresh(p);
		}
	}

	public static void send(ServerPlayerEntity player, net.minecraft.network.packet.CustomPayload payload) {
		if (ServerPlayNetworking.canSend(player, payload.getId())) ServerPlayNetworking.send(player, payload);
	}

	public static void notice(ServerPlayerEntity player, String key, boolean warning) {
		send(player, new NoticePayload(key, warning));
	}

	public static List<Double> gameplayValues() {
		OwConfig c = OwConfig.get();
		return List.of(c.flightSpeed, c.flightAcceleration, c.pulsarDamage, c.energyConsumption, c.reactorCapacity, c.reactorRecharge, c.abilityCooldown, c.suitDurability, c.assemblyTime,
				c.weaponsBreakBlocks ? 1.0 : 0.0, c.requireResearch ? 1.0 : 0.0, c.spaceAltitude, c.vacuum ? 1.0 : 0.0,
				c.incursions.enabled ? 1.0 : 0.0, c.incursions.probability, c.incursions.intervalMinutes, c.incursions.scars ? 1.0 : 0.0, c.weather.tornadoChance, c.weather.tornadoStrength, c.weather.tornadoDamage, c.weather.tornadoEntities ? 1.0 : 0.0, c.weather.lightning, c.weather.icing);
	}

	private static void apply(List<Double> v) {
		if (v.size() != gameplayValues().size() || v.stream().anyMatch(d -> d == null || !Double.isFinite(d))) return;
		OwConfig c = OwConfig.get();
		c.flightSpeed = v.get(0);
		c.flightAcceleration = v.get(1);
		c.pulsarDamage = v.get(2);
		c.energyConsumption = v.get(3);
		c.reactorCapacity = v.get(4);
		c.reactorRecharge = v.get(5);
		c.abilityCooldown = v.get(6);
		c.suitDurability = v.get(7);
		c.assemblyTime = v.get(8);
		c.weaponsBreakBlocks = v.get(9) > .5;
		c.requireResearch = v.get(10) > .5;
		c.spaceAltitude = v.get(11);
		c.vacuum = v.get(12) > .5;
		c.incursions.enabled = v.get(13) > .5;
		c.incursions.probability = v.get(14);
		c.incursions.intervalMinutes = v.get(15);
		c.incursions.scars = v.get(16) > .5;
		c.weather.tornadoChance = v.get(17);
		c.weather.tornadoStrength = v.get(18);
		c.weather.tornadoDamage = v.get(19);
		c.weather.tornadoEntities = v.get(20) > .5;
		c.weather.lightning = v.get(21);
		c.weather.icing = v.get(22);
	}
}
