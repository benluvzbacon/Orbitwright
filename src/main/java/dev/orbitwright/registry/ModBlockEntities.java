package dev.orbitwright.registry;

import dev.orbitwright.Orbitwright;
import dev.orbitwright.block.GantryBlock;
import dev.orbitwright.block.LifeSupportBlock;
import dev.orbitwright.space.LifeSupport;
import dev.orbitwright.block.entity.*;
import dev.orbitwright.energy.EnergyNode;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerBlockEntityEvents;
import net.minecraft.block.Block;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;

public final class ModBlockEntities {
	public static final BlockEntityType<GantryBlockEntity> GANTRY = register("gantry", GantryBlockEntity::new, ModBlocks.GANTRY);
	public static final BlockEntityType<GeneratorBlockEntity> GENERATOR = register("generator", GeneratorBlockEntity::new, ModBlocks.GENERATOR);
	public static final BlockEntityType<StorageBlockEntity> STORAGE = register("storage", StorageBlockEntity::new, ModBlocks.STORAGE);
	public static final BlockEntityType<FabricatorBlockEntity> FABRICATOR = register("fabricator", FabricatorBlockEntity::new, ModBlocks.FABRICATOR);
	public static final BlockEntityType<AssemblyTableBlockEntity> ASSEMBLY_TABLE = register("assembly_table", AssemblyTableBlockEntity::new, ModBlocks.ASSEMBLY_TABLE);
	public static final BlockEntityType<ForgeBlockEntity> FORGE_ANVIL = register("forge_anvil", ForgeBlockEntity::new, ModBlocks.FORGE_ANVIL);
	public static final BlockEntityType<ComputerBlockEntity> COMPUTER = register("computer", ComputerBlockEntity::new, ModBlocks.COMPUTER);
	public static final BlockEntityType<HoloDisplayBlockEntity> HOLO_DISPLAY = register("holo_display", HoloDisplayBlockEntity::new, ModBlocks.HOLO_DISPLAY);
	public static final BlockEntityType<ChargingStationBlockEntity> CHARGING_STATION = register("charging_station", ChargingStationBlockEntity::new, ModBlocks.CHARGING_STATION);

	public static final BlockEntityType<dev.orbitwright.block.entity.RobotDockBlockEntity> ROBOT_DOCK = register("robot_dock", dev.orbitwright.block.entity.RobotDockBlockEntity::new, ModBlocks.ROBOT_DOCK);
	public static final BlockEntityType<ArmorBayBlockEntity> ARMOR_BAY = register("armor_bay", ArmorBayBlockEntity::new, ModBlocks.ARMOR_BAY);

	public static final BlockEntityType<SuitcaseBlockEntity> SUITCASE = register("mk_5_case", SuitcaseBlockEntity::new, ModBlocks.SUITCASE);

	public static final BlockEntityType<LifeSupportBlock.Unit> LIFE_SUPPORT = register("life_support_unit", LifeSupportBlock.Unit::new, ModBlocks.LIFE_SUPPORT);

	public static final BlockEntityType<OmegaForgeBlockEntity> OMEGA_FORGE = register("omega_forge", OmegaForgeBlockEntity::new, ModBlocks.OMEGA_FORGE);
	public static final BlockEntityType<MonitorBlockEntity> MULTIVERSE_MONITOR = register("multiverse_monitor", MonitorBlockEntity::new, ModBlocks.MULTIVERSE_MONITOR);
	public static final BlockEntityType<ScannerBlockEntity> DIMENSIONAL_SCANNER = register("dimensional_scanner", ScannerBlockEntity::new, ModBlocks.DIMENSIONAL_SCANNER);
	public static final BlockEntityType<AnchorBlockEntity> SPATIAL_ANCHOR = register("spatial_anchor", AnchorBlockEntity::new, ModBlocks.SPATIAL_ANCHOR);
	public static final BlockEntityType<StabilizerBlockEntity> REALITY_STABILIZER = register("reality_stabilizer", StabilizerBlockEntity::new, ModBlocks.REALITY_STABILIZER);
	public static final BlockEntityType<EarthbreakerBlockEntity> EARTHBREAKER = register("earthbreaker", EarthbreakerBlockEntity::new, ModBlocks.EARTHBREAKER);

	private static <T extends BlockEntity> BlockEntityType<T> register(String name, BlockEntityType.BlockEntityFactory<T> factory, Block block) {
		return Registry.register(Registries.BLOCK_ENTITY_TYPE, Orbitwright.id(name), BlockEntityType.Builder.create(factory, block).build());
	}

	public static void init() {
		EnergyNode.SIDED.registerSelf(GENERATOR, STORAGE, FABRICATOR, ASSEMBLY_TABLE, COMPUTER, HOLO_DISPLAY, CHARGING_STATION, ROBOT_DOCK, MULTIVERSE_MONITOR, DIMENSIONAL_SCANNER, SPATIAL_ANCHOR);
		EnergyNode.SIDED.registerForBlocks((world, pos, state, be, side) -> dev.orbitwright.block.BigMachineBlock.controller(world, pos, state), ModBlocks.OMEGA_FORGE, ModBlocks.REALITY_STABILIZER, ModBlocks.EARTHBREAKER);
		// the upper parts of a bay belong to its base
		EnergyNode.SIDED.registerForBlocks((world, pos, state, be, side) -> world.getBlockEntity(dev.orbitwright.block.ArmorBayBlock.base(pos, state)) instanceof EnergyNode n ? n : null, ModBlocks.ARMOR_BAY);
		// any part of the gantry passes power on to its controller
		EnergyNode.SIDED.registerForBlocks((world, pos, state, be, side) -> GantryBlock.controller(world, pos, state), ModBlocks.GANTRY);
		ServerBlockEntityEvents.BLOCK_ENTITY_LOAD.register((be, world) -> {
			if (be instanceof SuitHolder h) SuitHolder.add(world, h);
			if (be instanceof dev.orbitwright.block.entity.RobotDockBlockEntity d) dev.orbitwright.workshop.Bots.add(world, d);
			if (be instanceof LifeSupportBlock.Unit) LifeSupport.add(world, be.getPos());
		});
		ServerBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register((be, world) -> {
			if (be instanceof SuitHolder h) SuitHolder.remove(world, h);
			if (be instanceof dev.orbitwright.block.entity.RobotDockBlockEntity d) dev.orbitwright.workshop.Bots.remove(world, d);
			if (be instanceof LifeSupportBlock.Unit) LifeSupport.remove(world, be.getPos());
		});
	}
}
