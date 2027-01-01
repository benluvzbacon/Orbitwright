package dev.orbitwright.registry;

import dev.orbitwright.Orbitwright;
import dev.orbitwright.block.ArmorBayBlock;
import dev.orbitwright.block.GantryBlock;
import dev.orbitwright.block.LifeSupportBlock;
import dev.orbitwright.block.MachineBlock;
import dev.orbitwright.block.PowerCableBlock;
import dev.orbitwright.block.SuitcaseBlock;
import dev.orbitwright.block.entity.*;
import net.minecraft.block.*;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.intprovider.UniformIntProvider;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;

import java.util.function.BiFunction;

public final class ModBlocks {
	public static final Block GANTRY = register("assembly_gantry", new GantryBlock(machine().strength(4f, 12f).luminance(s -> 9).nonOpaque().pistonBehavior(net.minecraft.block.piston.PistonBehavior.BLOCK)));
	public static final Block GENERATOR = machine("flux_core_generator", Block.createCuboidShape(0, 0, 0, 16, 15.4, 16), 12, GeneratorBlockEntity::new);
	public static final Block STORAGE = machine("energy_storage", VoxelShapes.fullCube(), 7, StorageBlockEntity::new);
	public static final Block FABRICATOR = machine("component_fabricator", VoxelShapes.fullCube(), 6, FabricatorBlockEntity::new);
	public static final Block ASSEMBLY_TABLE = machine("assembly_table", VoxelShapes.union(Block.createCuboidShape(0, 10, 0, 16, 12.6, 16), Block.createCuboidShape(.5, 0, .5, 15.5, 10, 15.5)), 6, AssemblyTableBlockEntity::new);
	public static final Block FORGE_ANVIL = register("forge_anvil", new dev.orbitwright.block.ForgeBlock(AbstractBlock.Settings.create().mapColor(MapColor.IRON_GRAY).requiresTool().sounds(BlockSoundGroup.ANVIL).strength(4f, 1200f).nonOpaque().luminance(s -> 8).pistonBehavior(net.minecraft.block.piston.PistonBehavior.BLOCK)));
	public static final Block COMPUTER = machine("research_computer", Block.createCuboidShape(0, 0, 0, 16, 11, 16), 9, ComputerBlockEntity::new);
	public static final Block HOLO_DISPLAY = machine("holo_display", Block.createCuboidShape(0, 0, 0, 16, 4, 16), 8, HoloDisplayBlockEntity::new);
	public static final Block CHARGING_STATION = machine("charging_station", Block.createCuboidShape(0, 0, 0, 16, 3, 16), 9, ChargingStationBlockEntity::new);
	public static final Block ROBOT_DOCK = machine("robot_dock", VoxelShapes.union(Block.createCuboidShape(0, 0, 0, 16, 2.7, 16), Block.createCuboidShape(1, 2.7, 0, 15, 21, 3)), 8, dev.orbitwright.block.entity.RobotDockBlockEntity::new);
	public static final Block ARMOR_BAY = register("armor_bay", new ArmorBayBlock(machine().nonOpaque().luminance(s -> 11).pistonBehavior(net.minecraft.block.piston.PistonBehavior.BLOCK)));
	public static final Block POWER_CABLE = register("power_cable", new PowerCableBlock(AbstractBlock.Settings.create().mapColor(MapColor.BLACK).strength(.6f).sounds(BlockSoundGroup.COPPER).nonOpaque().luminance(s -> 3)));
	public static final Block SUITCASE = register("mk_5_case", new SuitcaseBlock(AbstractBlock.Settings.create().mapColor(MapColor.RED).strength(.6f, 1200f).sounds(BlockSoundGroup.NETHERITE).nonOpaque().pistonBehavior(net.minecraft.block.piston.PistonBehavior.BLOCK)));
	public static final Block TITANIUM_ORE = register("titanium_ore", new ExperienceDroppingBlock(UniformIntProvider.create(0, 2), AbstractBlock.Settings.copy(Blocks.IRON_ORE).strength(3.5f, 4f)));
	public static final Block DEEPSLATE_TITANIUM_ORE = register("deepslate_titanium_ore", new ExperienceDroppingBlock(UniformIntProvider.create(0, 2), AbstractBlock.Settings.copy(Blocks.DEEPSLATE_IRON_ORE).strength(5f, 4f)));
	public static final Block PALLADIUM_ORE = register("palladium_ore", new ExperienceDroppingBlock(UniformIntProvider.create(1, 4), AbstractBlock.Settings.copy(Blocks.IRON_ORE).strength(3.5f, 4f)));
	public static final Block DEEPSLATE_PALLADIUM_ORE = register("deepslate_palladium_ore", new ExperienceDroppingBlock(UniformIntProvider.create(1, 4), AbstractBlock.Settings.copy(Blocks.DEEPSLATE_IRON_ORE).strength(5f, 4f)));
	public static final Block TITANIUM_BLOCK = register("titanium_block", new Block(AbstractBlock.Settings.copy(Blocks.IRON_BLOCK)));

	// the Moon
	private static final BlockSoundGroup DUST = new BlockSoundGroup(1, 1, net.minecraft.sound.SoundEvents.BLOCK_SAND_BREAK, ModSounds.MOON_STEP, net.minecraft.sound.SoundEvents.BLOCK_SAND_PLACE, net.minecraft.sound.SoundEvents.BLOCK_SAND_HIT, ModSounds.MOON_STEP);
	public static final Block MOON_DUST = register("moon_dust", new Block(AbstractBlock.Settings.create().mapColor(MapColor.LIGHT_GRAY).strength(.5f).sounds(DUST)));
	public static final Block LUNAR_ROCK = register("lunar_rock", new Block(AbstractBlock.Settings.create().mapColor(MapColor.STONE_GRAY).requiresTool().strength(1.6f, 6f).sounds(BlockSoundGroup.STONE)));
	public static final Block LUNAR_BASALT = register("lunar_basalt", new Block(AbstractBlock.Settings.create().mapColor(MapColor.DEEPSLATE_GRAY).requiresTool().strength(1.9f, 6f).sounds(BlockSoundGroup.BASALT)));
	public static final Block LUNAR_TITANIUM_ORE = register("lunar_titanium_ore", new ExperienceDroppingBlock(UniformIntProvider.create(0, 2), AbstractBlock.Settings.create().mapColor(MapColor.STONE_GRAY).requiresTool().strength(3f, 4f).sounds(BlockSoundGroup.STONE)));
	public static final Block LUNAR_ICE = register("lunar_ice", new Block(AbstractBlock.Settings.create().mapColor(MapColor.PALE_PURPLE).requiresTool().strength(1.2f, 3f).slipperiness(.98f).sounds(BlockSoundGroup.GLASS)));
	public static final Block HELIUM_CRYSTAL = register("helium_crystal", new AmethystClusterBlock(7, 3, AbstractBlock.Settings.create().mapColor(MapColor.CYAN).solid().nonOpaque().requiresTool().strength(1.2f).luminance(s -> 9).sounds(BlockSoundGroup.AMETHYST_CLUSTER).pistonBehavior(net.minecraft.block.piston.PistonBehavior.DESTROY)));
	public static final Block HABITAT_PANEL = register("habitat_panel", new Block(AbstractBlock.Settings.create().mapColor(MapColor.WHITE).requiresTool().strength(2.5f, 9f).sounds(BlockSoundGroup.METAL)));
	public static final Block HABITAT_LAMP = register("habitat_lamp", new Block(AbstractBlock.Settings.create().mapColor(MapColor.WHITE).requiresTool().strength(1.5f, 6f).luminance(s -> 15).sounds(BlockSoundGroup.METAL)));
	public static final Block GOLD_FOIL = register("gold_foil", new Block(AbstractBlock.Settings.create().mapColor(MapColor.GOLD).strength(.8f, 2f).sounds(BlockSoundGroup.METAL)));
	public static final Block LIFE_SUPPORT = register("life_support_unit", new LifeSupportBlock(machine().luminance(s -> 10)));

	// machines of the multiverse
	public static final Block MULTIVERSE_MONITOR = machine("multiverse_monitor", Block.createCuboidShape(0, 0, 0, 16, 14, 16), 9, MonitorBlockEntity::new);
	public static final Block DIMENSIONAL_SCANNER = machine("dimensional_scanner", Block.createCuboidShape(0, 0, 0, 16, 15, 16), 9, ScannerBlockEntity::new);
	public static final Block SPATIAL_ANCHOR = machine("spatial_anchor", Block.createCuboidShape(2, 0, 2, 14, 16, 14), 10, AnchorBlockEntity::new);
	public static final Block OMEGA_FORGE = big("omega_forge", dev.orbitwright.block.BigMachineBlock.FORGE, OmegaForgeBlockEntity::new);
	public static final Block REALITY_STABILIZER = big("reality_stabilizer", dev.orbitwright.block.BigMachineBlock.STABILIZER, StabilizerBlockEntity::new);
	public static final Block EARTHBREAKER = big("earthbreaker", dev.orbitwright.block.BigMachineBlock.BREAKER, EarthbreakerBlockEntity::new);

	private static Block big(String name, dev.orbitwright.block.BigMachineBlock.Plan plan, BiFunction<BlockPos, BlockState, ? extends MachineBlockEntity> factory) {
		return register(name, new dev.orbitwright.block.BigMachineBlock(machine().strength(5f, 1200f).luminance(s -> 9).nonOpaque().pistonBehavior(net.minecraft.block.piston.PistonBehavior.BLOCK), plan, factory));
	}

	// the other Earths
	public static final Block ASH = register("ash", new Block(AbstractBlock.Settings.create().mapColor(MapColor.BLACK).strength(.6f).sounds(BlockSoundGroup.SAND)));
	public static final Block CINDER_ROCK = rock("cinder_rock", MapColor.DARK_RED, BlockSoundGroup.BASALT, 0);
	public static final Block EMBER_ORE = ore("ember_ore", MapColor.DARK_RED, BlockSoundGroup.BASALT, 7);
	public static final Block LUMEN_MOSS = register("lumen_moss", new Block(AbstractBlock.Settings.create().mapColor(MapColor.TEAL).strength(.6f).luminance(s -> 3).sounds(BlockSoundGroup.MOSS_BLOCK)));
	public static final Block VIRIDIAN_ROCK = rock("viridian_rock", MapColor.DARK_AQUA, BlockSoundGroup.TUFF, 0);
	public static final Block LUMEN_ORE = ore("lumen_ore", MapColor.DARK_AQUA, BlockSoundGroup.TUFF, 8);
	public static final Block LUMEN_STEM = register("lumen_stem", new net.minecraft.block.PillarBlock(AbstractBlock.Settings.create().mapColor(MapColor.TEAL).strength(1.6f).luminance(s -> 4).sounds(BlockSoundGroup.NETHER_STEM)));
	public static final Block LUMEN_CAP = register("lumen_cap", new Block(AbstractBlock.Settings.create().mapColor(MapColor.EMERALD_GREEN).strength(.5f).luminance(s -> 12).sounds(BlockSoundGroup.WART_BLOCK)));
	public static final Block RIME_ROCK = rock("rime_rock", MapColor.LIGHT_BLUE, BlockSoundGroup.CALCITE, 0);
	public static final Block CRYON_ORE = ore("cryon_ore", MapColor.LIGHT_BLUE, BlockSoundGroup.GLASS, 7);
	public static final Block PRISM_SAND = register("prism_sand", new Block(AbstractBlock.Settings.create().mapColor(MapColor.PINK).strength(.5f).sounds(BlockSoundGroup.SAND)));
	public static final Block PRISMITE = rock("prismite", MapColor.PURPLE, BlockSoundGroup.AMETHYST_BLOCK, 2);
	public static final Block PRISM_ORE = ore("prism_ore", MapColor.PURPLE, BlockSoundGroup.AMETHYST_BLOCK, 9);

	private static Block rock(String name, MapColor colour, BlockSoundGroup sound, int light) {
		return register(name, new Block(AbstractBlock.Settings.create().mapColor(colour).requiresTool().strength(1.8f, 6f).luminance(s -> light).sounds(sound)));
	}

	private static Block ore(String name, MapColor colour, BlockSoundGroup sound, int light) {
		return register(name, new ExperienceDroppingBlock(UniformIntProvider.create(3, 7), AbstractBlock.Settings.create().mapColor(colour).requiresTool().strength(4.5f, 6f).luminance(s -> light).sounds(sound)));
	}

	private static AbstractBlock.Settings machine() {
		return AbstractBlock.Settings.create().mapColor(MapColor.IRON_GRAY).requiresTool().sounds(BlockSoundGroup.NETHERITE).strength(3f, 8f);
	}

	private static Block machine(String name, VoxelShape shape, int light, BiFunction<BlockPos, BlockState, ? extends MachineBlockEntity> factory) {
		return register(name, new MachineBlock(machine().nonOpaque().luminance(s -> light), shape, factory));
	}

	private static Block register(String name, Block block) {
		return Registry.register(Registries.BLOCK, Orbitwright.id(name), block);
	}

	public static void init() { }
}
