package dev.orbitwright.client;

import dev.orbitwright.Orbitwright;
import dev.orbitwright.client.cinema.Cinema;
import dev.orbitwright.client.cinema.Director;
import dev.orbitwright.client.control.Controls;
import dev.orbitwright.client.control.OwKeys;
import dev.orbitwright.client.control.SuitFlight;
import dev.orbitwright.client.fx.OwParticles;
import dev.orbitwright.client.fx.SuitSounds;
import dev.orbitwright.client.fx.WorldFx;
import dev.orbitwright.client.gfx.Pipeline;
import dev.orbitwright.client.horizon.Horizon;
import dev.orbitwright.client.hud.Projection;
import dev.orbitwright.client.hud.OwHud;
import dev.orbitwright.client.mesh.Meshes;
import dev.orbitwright.client.render.EntityRenderers;
import dev.orbitwright.client.render.BigMachineRenderer;
import dev.orbitwright.client.render.GantryRenderer;
import dev.orbitwright.client.render.ItemRenderers;
import dev.orbitwright.client.render.MachineRenderer;
import dev.orbitwright.client.render.SuitcaseRenderer;
import dev.orbitwright.client.screen.*;
import dev.orbitwright.client.space.Planet;
import dev.orbitwright.client.space.SpaceRenderer;
import dev.orbitwright.client.suit.SuitAnim;
import dev.orbitwright.client.suit.SuitRenderer;
import dev.orbitwright.config.OwConfig;
import dev.orbitwright.net.FlightConfigPayload;
import dev.orbitwright.net.NoticePayload;
import dev.orbitwright.net.PlanetPayload;
import dev.orbitwright.net.ResearchPayload;
import dev.orbitwright.registry.ModBlockEntities;
import dev.orbitwright.registry.ModBlocks;
import dev.orbitwright.registry.ModScreenHandlers;
import dev.orbitwright.suit.SuitHooks;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.ResourceReloadListenerKeys;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.client.gui.screen.ingame.HandledScreens;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactories;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.resource.ResourceManager;
import net.minecraft.resource.ResourceType;
import net.minecraft.util.Identifier;

public class OrbitwrightClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		Meshes.init();
		OwKeys.init();
		OwParticles.init();
		Projection.init();
		WorldFx.init();
		SpaceRenderer.init();
		dev.orbitwright.client.multiverse.Air.init();
		Horizon.init();
		ResourceManagerHelper.get(ResourceType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
			@Override
			public Identifier getFabricId() {
				return Orbitwright.id("light");
			}

			@Override
			public java.util.Collection<Identifier> getFabricDependencies() {
				return java.util.List.of(ResourceReloadListenerKeys.MODELS, ResourceReloadListenerKeys.TEXTURES);
			}

			@Override
			public void reload(ResourceManager manager) {
				Pipeline.reload();
				Horizon.reload();
			}
		});
		dev.orbitwright.block.entity.ArmorBayBlockEntity.show = dev.orbitwright.client.render.BayRenderer::tick;
		dev.orbitwright.block.entity.MachineBlockEntity.hum = dev.orbitwright.client.fx.Hum::tick;
		ItemRenderers.init();
		EntityRenderers.init();
		SuitHooks.clientTravel = SuitFlight::travel;
		dev.orbitwright.item.QuestBookItem.open = dev.orbitwright.client.quest.QuestScreen::open;

		BlockEntityRendererFactories.register(ModBlockEntities.GANTRY, GantryRenderer::new);
		dev.orbitwright.block.entity.GantryBlockEntity.working = GantryRenderer::work;
		BlockEntityRendererFactories.register(ModBlockEntities.FORGE_ANVIL, dev.orbitwright.client.render.ForgeRenderer::new);
		dev.orbitwright.client.render.ForgeRenderer.init();
		BlockEntityRendererFactories.register(ModBlockEntities.GENERATOR, MachineRenderer::generator);
		BlockEntityRendererFactories.register(ModBlockEntities.STORAGE, MachineRenderer::storage);
		BlockEntityRendererFactories.register(ModBlockEntities.FABRICATOR, MachineRenderer::fabricator);
		BlockEntityRendererFactories.register(ModBlockEntities.OMEGA_FORGE, BigMachineRenderer::forge);
		BlockEntityRendererFactories.register(ModBlockEntities.REALITY_STABILIZER, BigMachineRenderer::stabilizer);
		BlockEntityRendererFactories.register(ModBlockEntities.EARTHBREAKER, BigMachineRenderer::breaker);
		BlockEntityRendererFactories.register(ModBlockEntities.MULTIVERSE_MONITOR, MachineRenderer::monitor);
		BlockEntityRendererFactories.register(ModBlockEntities.DIMENSIONAL_SCANNER, MachineRenderer::scanner);
		BlockEntityRendererFactories.register(ModBlockEntities.SPATIAL_ANCHOR, MachineRenderer::anchor);
		BlockEntityRendererFactories.register(ModBlockEntities.ASSEMBLY_TABLE, MachineRenderer::table);
		BlockEntityRendererFactories.register(ModBlockEntities.COMPUTER, MachineRenderer::computer);
		BlockEntityRendererFactories.register(ModBlockEntities.HOLO_DISPLAY, MachineRenderer::holo);
		BlockEntityRendererFactories.register(ModBlockEntities.CHARGING_STATION, MachineRenderer::charging);
		BlockEntityRendererFactories.register(ModBlockEntities.ROBOT_DOCK, MachineRenderer::dock);
		BlockEntityRendererFactories.register(ModBlockEntities.ARMOR_BAY, dev.orbitwright.client.render.BayRenderer::new);
		BlockEntityRendererFactories.register(ModBlockEntities.SUITCASE, SuitcaseRenderer::new);
		BlockRenderLayerMap.INSTANCE.putBlocks(RenderLayer.getCutoutMipped(), ModBlocks.TITANIUM_ORE, ModBlocks.DEEPSLATE_TITANIUM_ORE, ModBlocks.PALLADIUM_ORE, ModBlocks.DEEPSLATE_PALLADIUM_ORE);
		BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.HELIUM_CRYSTAL, RenderLayer.getCutout());

		HandledScreens.register(ModScreenHandlers.GANTRY, GantryScreen::new);
		HandledScreens.register(ModScreenHandlers.GENERATOR, GeneratorScreen::new);
		HandledScreens.register(ModScreenHandlers.STORAGE, StorageScreen::new);
		HandledScreens.register(ModScreenHandlers.FABRICATOR, FabricatorScreen::new);
		HandledScreens.register(ModScreenHandlers.OMEGA_FORGE, OmegaForgeScreen::new);
		HandledScreens.register(ModScreenHandlers.EARTHBREAKER, EarthbreakerScreen::new);
		HandledScreens.<dev.orbitwright.screen.MachineScreenHandlers.Panel, OwScreen<dev.orbitwright.screen.MachineScreenHandlers.Panel>>register(ModScreenHandlers.PANEL, OwScreen::panel);
		HandledScreens.register(ModScreenHandlers.ASSEMBLY_TABLE, AssemblyTableScreen::new);
		HandledScreens.register(ModScreenHandlers.COMPUTER, ComputerScreen::new);
		HandledScreens.register(ModScreenHandlers.ARMOR_BAY, ArmorBayScreen::new);
		HandledScreens.register(ModScreenHandlers.SUIT_BAY, SuitBayScreen::new);

		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof PlayerEntityRenderer player) {
				helper.register(new SuitRenderer(player));
				helper.register(new dev.orbitwright.client.render.EarpieceFeature(player));
			}
		});
		net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> {
			if (stack.isOf(dev.orbitwright.registry.ModItems.SCRAP_METAL)) lines.add(1, net.minecraft.text.Text.translatable("tooltip.orbitwright.scrap").formatted(net.minecraft.util.Formatting.GRAY));
			if (stack.isOf(dev.orbitwright.registry.ModItems.FORGE_ANVIL)) lines.add(1, net.minecraft.text.Text.translatable("tooltip.orbitwright.forge").formatted(net.minecraft.util.Formatting.GRAY));
			int out = dev.orbitwright.block.entity.GeneratorBlockEntity.output(stack);
			if (out > 0) lines.add(1, net.minecraft.text.Text.translatable("tooltip.orbitwright.core", out).formatted(net.minecraft.util.Formatting.GRAY));
		});
		HudRenderCallback.EVENT.register((ctx, counter) -> {
			dev.orbitwright.client.space.Passage.render(ctx);
			dev.orbitwright.client.hud.IncursionHud.render(ctx, counter.getTickDelta(false));
			OwHud.render(ctx, counter.getTickDelta(true));
			dev.orbitwright.client.hud.ShipHud.render(ctx, counter.getTickDelta(true));
			dev.orbitwright.client.hud.OrbitalHud.render(ctx, counter.getTickDelta(true));
			dev.orbitwright.client.quest.QuestHud.render(ctx, counter.getTickDelta(true));
			Director.render(ctx, counter.getTickDelta(true));
		});
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			dev.orbitwright.client.space.Passage.tick();
			Controls.tick(mc);
			Director.tick(mc);
			Horizon.tick();
			OwHud.tick(mc);
			dev.orbitwright.client.hud.IncursionHud.tick();
			dev.orbitwright.client.hud.ShipHud.tick(mc);
			dev.orbitwright.client.quest.QuestHud.tick(mc);
			if (mc.player != null) SuitFlight.idle(mc.player);
		});
		ClientTickEvents.END_WORLD_TICK.register(world -> {
			Cinema.tickAll(world);
			SuitAnim.tickAll(world);
			SuitSounds.tick(world);
			WorldFx.tick(world);
			dev.orbitwright.client.multiverse.Other.tick(world);
			dev.orbitwright.client.weather.Weather.tick(world);
			dev.orbitwright.client.fx.MoonFx.tick(world);
			dev.orbitwright.client.render.PodRenderer.tick(world);
			dev.orbitwright.client.ship.StarshipRenderer.tick(world);
		});

		ClientPlayNetworking.registerGlobalReceiver(ResearchPayload.ID, (payload, context) -> ClientState.research = payload.mask());
		ClientPlayNetworking.registerGlobalReceiver(NoticePayload.ID, (payload, context) -> {
			if (OwHud.worn(context.player())) OwHud.notice(payload.key(), payload.warning());
			else context.player().sendMessage(net.minecraft.text.Text.translatable(payload.key()).withColor(payload.warning() ? 0xFF6A55 : 0x7FE3FF), true);
		});
		ClientPlayNetworking.registerGlobalReceiver(FlightConfigPayload.ID, (payload, context) -> OwConfig.setRemote(new OwConfig.FlightSync(payload.speed(), payload.acceleration(), payload.space())));
		ClientPlayNetworking.registerGlobalReceiver(dev.orbitwright.net.OrbitalStatusPayload.ID, (payload, context) -> dev.orbitwright.client.screen.OrbitalScreen.open(payload));
		ClientPlayNetworking.registerGlobalReceiver(dev.orbitwright.net.JimLinePayload.ID, (payload, context) -> dev.orbitwright.client.jim.JimVoice.say(payload.line()));
		ClientPlayNetworking.registerGlobalReceiver(dev.orbitwright.net.JimPanelPayload.ID, (payload, context) -> JimScreen.open(payload));
		// nothing can be touched while the arms are at work, so nothing is marked
		net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.BLOCK_OUTLINE.register((ctx, hit) -> net.minecraft.client.MinecraftClient.getInstance().player == null || !dev.orbitwright.cinema.Deployments.busy(net.minecraft.client.MinecraftClient.getInstance().player));
		ClientPlayNetworking.registerGlobalReceiver(dev.orbitwright.net.MultiversePayload.ID, (payload, context) -> dev.orbitwright.client.multiverse.Other.accept(payload));
		ClientPlayNetworking.registerGlobalReceiver(dev.orbitwright.net.AnomalyPayload.ID, (payload, context) -> dev.orbitwright.client.multiverse.Other.accept(payload));
		ClientPlayNetworking.registerGlobalReceiver(dev.orbitwright.net.SkyPayload.ID, (payload, context) -> dev.orbitwright.client.weather.Weather.accept(payload));
		ClientPlayNetworking.registerGlobalReceiver(dev.orbitwright.net.BoltPayload.ID, (payload, context) -> dev.orbitwright.client.weather.Bolts.accept(payload));
		net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.AFTER_ENTITIES.register(dev.orbitwright.client.weather.FunnelRenderer::render);
		net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.AFTER_ENTITIES.register(dev.orbitwright.client.multiverse.Floaters::render);
		net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.AFTER_TRANSLUCENT.register(dev.orbitwright.client.weather.Bolts::render);
		ClientPlayNetworking.registerGlobalReceiver(PlanetPayload.ID, (payload, context) -> Planet.accept(payload));
		ClientPlayNetworking.registerGlobalReceiver(dev.orbitwright.net.MoonPayload.ID, (payload, context) -> dev.orbitwright.client.space.Luna.accept(payload));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			OwConfig.setRemote(null);
			ClientState.research = 1;
			client.execute(Planet::forget);
			client.execute(dev.orbitwright.client.multiverse.Other::clear);
			client.execute(dev.orbitwright.client.weather.Weather::clear);
			client.execute(Horizon::leave);
			client.execute(dev.orbitwright.client.space.Luna::forget);
			client.execute(Director::clear);
			client.execute(dev.orbitwright.client.fx.Mixer::clear);
			client.execute(dev.orbitwright.client.fx.Hum::clear);
		});
	}
}
