package dev.orbitwright;

import dev.orbitwright.command.OwCommand;
import dev.orbitwright.config.OwConfig;
import dev.orbitwright.energy.EnergyNetwork;
import dev.orbitwright.net.OwNetworking;
import dev.orbitwright.registry.*;
import dev.orbitwright.suit.SuitEvents;
import net.fabricmc.api.ModInitializer;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Orbitwright implements ModInitializer {
	public static final String ID = "orbitwright";
	public static final Logger LOGGER = LoggerFactory.getLogger("Stark Solutions");

	public static Identifier id(String path) {
		return Identifier.of(ID, path);
	}

	@Override
	public void onInitialize() {
		OwConfig.load();
		ModComponents.init();
		ModSounds.init();
		ModParticles.init();
		ModBlocks.init();
		ModItems.init();
		ModBlockEntities.init();
		ModEntities.init();
		ModRecipes.init();
		ModScreenHandlers.init();
		ModAttachments.init();
		dev.orbitwright.quest.Quests.load();
		ModWorldGen.init();
		OwNetworking.init();
		EnergyNetwork.init();
		SuitEvents.init();
		dev.orbitwright.cinema.Deployments.init();
		dev.orbitwright.space.LifeSupport.init();
		dev.orbitwright.jim.Jim.init();
		OwCommand.init();
		dev.orbitwright.command.IncursionCommand.init();
		dev.orbitwright.block.ForgeBlock.init();
		// what other people left behind underground
		net.fabricmc.fabric.api.loot.v3.LootTableEvents.MODIFY.register((key, table, source, registries) -> {
			if (!source.isBuiltin()) return;
			boolean mine = key.equals(net.minecraft.loot.LootTables.ABANDONED_MINESHAFT_CHEST);
			if (!mine && !key.equals(net.minecraft.loot.LootTables.SIMPLE_DUNGEON_CHEST) && !key.equals(net.minecraft.loot.LootTables.VILLAGE_WEAPONSMITH_CHEST)) return;
			table.pool(net.minecraft.loot.LootPool.builder().conditionally(net.minecraft.loot.condition.RandomChanceLootCondition.builder(mine ? .8f : .5f))
					.with(net.minecraft.loot.entry.ItemEntry.builder(ModItems.SCRAP_METAL).apply(net.minecraft.loot.function.SetCountLootFunction.builder(net.minecraft.loot.provider.number.UniformLootNumberProvider.create(4, 14)))));
		});
		LOGGER.info("Stark Solutions online: {} suits, {} items registered", dev.orbitwright.suit.SuitType.values().length, ModItems.count());
	}
}
