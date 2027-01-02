package dev.orbitwright.registry;

import dev.orbitwright.Orbitwright;
import dev.orbitwright.item.EarpieceItem;
import dev.orbitwright.item.GantryItem;
import dev.orbitwright.item.SuitPieceItem;
import dev.orbitwright.item.SuitcaseItem;
import dev.orbitwright.item.UplinkItem;
import dev.orbitwright.item.UpgradeItem;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
import dev.orbitwright.suit.SuitUpgrades;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.block.Block;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.text.Text;
import net.minecraft.util.Rarity;

import java.util.ArrayList;
import java.util.List;

public final class ModItems {
	private static final List<Item> TAB = new ArrayList<>();
	private static final SuitPieceItem[][] PIECES = new SuitPieceItem[SuitType.values().length][SuitSlot.VALUES.length];

	public static final Item QUEST_BOOK = register("quest_book", new dev.orbitwright.item.QuestBookItem());
	// blocks
	public static final Item SCRAP_METAL = simple("scrap_metal");
	public static final Item FORGING_HAMMER = register("forging_hammer", new dev.orbitwright.item.HammerItem());
	public static final Item FORGE_ANVIL = block("forge_anvil", ModBlocks.FORGE_ANVIL);
	public static final Item GANTRY = register("assembly_gantry", new GantryItem(ModBlocks.GANTRY, new Item.Settings().maxCount(1).rarity(Rarity.EPIC).fireproof()));
	public static final Item GENERATOR = block("flux_core_generator", ModBlocks.GENERATOR);
	public static final Item STORAGE = block("energy_storage", ModBlocks.STORAGE);
	public static final Item POWER_CABLE = block("power_cable", ModBlocks.POWER_CABLE);
	public static final Item FABRICATOR = block("component_fabricator", ModBlocks.FABRICATOR);
	public static final Item ASSEMBLY_TABLE = block("assembly_table", ModBlocks.ASSEMBLY_TABLE);
	public static final Item COMPUTER = block("research_computer", ModBlocks.COMPUTER);
	public static final Item HOLO_DISPLAY = block("holo_display", ModBlocks.HOLO_DISPLAY);
	public static final Item CHARGING_STATION = block("charging_station", ModBlocks.CHARGING_STATION);
	public static final Item WORKSHOP_BOT = register("workshop_bot", new dev.orbitwright.item.WorkshopBotItem());
	public static final Item ROBOT_DOCK = block("robot_dock", ModBlocks.ROBOT_DOCK);
	public static final Item ARMOR_BAY = block("armor_bay", ModBlocks.ARMOR_BAY);
	public static final Item TITANIUM_ORE = block("titanium_ore", ModBlocks.TITANIUM_ORE);
	public static final Item DEEPSLATE_TITANIUM_ORE = block("deepslate_titanium_ore", ModBlocks.DEEPSLATE_TITANIUM_ORE);
	public static final Item PALLADIUM_ORE = block("palladium_ore", ModBlocks.PALLADIUM_ORE);
	public static final Item DEEPSLATE_PALLADIUM_ORE = block("deepslate_palladium_ore", ModBlocks.DEEPSLATE_PALLADIUM_ORE);
	public static final Item TITANIUM_BLOCK = block("titanium_block", ModBlocks.TITANIUM_BLOCK);
	// the Moon
	public static final Item MOON_DUST = block("moon_dust", ModBlocks.MOON_DUST);
	public static final Item LUNAR_ROCK = block("lunar_rock", ModBlocks.LUNAR_ROCK);
	public static final Item LUNAR_BASALT = block("lunar_basalt", ModBlocks.LUNAR_BASALT);
	public static final Item LUNAR_TITANIUM_ORE = block("lunar_titanium_ore", ModBlocks.LUNAR_TITANIUM_ORE);
	public static final Item LUNAR_ICE = block("lunar_ice", ModBlocks.LUNAR_ICE);
	public static final Item HELIUM_CRYSTAL = block("helium_crystal", ModBlocks.HELIUM_CRYSTAL);
	public static final Item HABITAT_PANEL = block("habitat_panel", ModBlocks.HABITAT_PANEL);
	public static final Item HABITAT_LAMP = block("habitat_lamp", ModBlocks.HABITAT_LAMP);
	public static final Item GOLD_FOIL = block("gold_foil", ModBlocks.GOLD_FOIL);
	public static final Item LIFE_SUPPORT = block("life_support_unit", ModBlocks.LIFE_SUPPORT);
	// the other Earths
	public static final Item ASH = block("ash", ModBlocks.ASH);
	public static final Item CINDER_ROCK = block("cinder_rock", ModBlocks.CINDER_ROCK);
	public static final Item EMBER_ORE = block("ember_ore", ModBlocks.EMBER_ORE);
	public static final Item LUMEN_MOSS = block("lumen_moss", ModBlocks.LUMEN_MOSS);
	public static final Item VIRIDIAN_ROCK = block("viridian_rock", ModBlocks.VIRIDIAN_ROCK);
	public static final Item LUMEN_ORE = block("lumen_ore", ModBlocks.LUMEN_ORE);
	public static final Item LUMEN_STEM = block("lumen_stem", ModBlocks.LUMEN_STEM);
	public static final Item LUMEN_CAP = block("lumen_cap", ModBlocks.LUMEN_CAP);
	public static final Item RIME_ROCK = block("rime_rock", ModBlocks.RIME_ROCK);
	public static final Item CRYON_ORE = block("cryon_ore", ModBlocks.CRYON_ORE);
	public static final Item PRISM_SAND = block("prism_sand", ModBlocks.PRISM_SAND);
	public static final Item PRISMITE = block("prismite", ModBlocks.PRISMITE);
	public static final Item PRISM_ORE = block("prism_ore", ModBlocks.PRISM_ORE);
	// materials
	public static final Item RAW_TITANIUM = simple("raw_titanium");
	public static final Item TITANIUM_INGOT = simple("titanium_ingot");
	public static final Item RAW_PALLADIUM = simple("raw_palladium");
	public static final Item PALLADIUM_INGOT = simple("palladium_ingot");
	public static final Item GOLD_TITANIUM_INGOT = simple("gold_titanium_ingot");
	public static final Item IRON_PLATE = simple("iron_plate");
	public static final Item TITANIUM_PLATE = simple("titanium_plate");
	public static final Item GOLD_TITANIUM_PLATE = simple("gold_titanium_plate");
	public static final Item NANITES = simple("nanites");
	/** metal that remembers a shape and follows a thought: all an MK 100 is made of */
	public static final Item LIVING_METAL = rare("living_metal");
	// mechanical and electronic parts
	public static final Item SERVO_MOTOR = simple("servo_motor");
	public static final Item HEAVY_SERVO = simple("heavy_servo");
	public static final Item HYDRAULIC_PISTON = simple("hydraulic_piston");
	public static final Item PRECISION_CIRCUIT = simple("precision_circuit");
	public static final Item QUANTUM_PROCESSOR = simple("quantum_processor");
	public static final Item PULSAR_EMITTER = simple("pulsar_emitter");
	public static final Item FLIGHT_THRUSTER = simple("flight_thruster");
	public static final Item HUD_VISOR = simple("hud_visor");
	public static final Item POWER_CELL = simple("power_cell");
	public static final Item DATA_CHIP = simple("data_chip");
	// reactors
	public static final Item MINI_FLUX_CORE = register("mini_flux_core", new Item(new Item.Settings().maxCount(16).rarity(Rarity.UNCOMMON)));
	public static final Item PALLADIUM_CORE = register("palladium_core", new Item(new Item.Settings().maxDamage(3_600)));
	public static final Item FLUX_CORE = register("flux_core", new Item(new Item.Settings().maxCount(16).rarity(Rarity.RARE)));
	public static final Item EXOTIC_CORE = register("exotic_core", new Item(new Item.Settings().maxCount(16).rarity(Rarity.EPIC).fireproof()));
	public static final Item HELIUM_3 = register("helium_3", new Item(new Item.Settings().rarity(Rarity.UNCOMMON)));
	public static final Item FUSION_CORE = register("fusion_core", new Item(new Item.Settings().maxCount(16).rarity(Rarity.EPIC).fireproof()));
	// what other Earths leave behind, and what can be made of it
	public static final Item RIFT_SHARD = rare("rift_shard"), EMBER_CRYSTAL = rare("ember_crystal"), LUMEN_SPORE = rare("lumen_spore"), CRYON_CRYSTAL = rare("cryon_crystal"), PRISM_CRYSTAL = rare("prism_crystal");
	public static final Item OMEGA_ALLOY = rare("omega_alloy"), ENTANGLED_CORE = rare("entangled_core"), QUANTUM_CELL = rare("quantum_cell"), FIELD_COIL = rare("field_coil"), SINGULARITY_LENS = rare("singularity_lens");
	// upgrades
	public static final Item REACTOR_UPGRADE = register("reactor_upgrade", new UpgradeItem(SuitUpgrades.Kind.REACTOR));
	public static final Item THRUSTER_UPGRADE = register("thruster_upgrade", new UpgradeItem(SuitUpgrades.Kind.THRUSTERS));
	public static final Item PULSAR_UPGRADE = register("pulsar_upgrade", new UpgradeItem(SuitUpgrades.Kind.PULSARS));
	public static final Item PLATING_UPGRADE = register("plating_upgrade", new UpgradeItem(SuitUpgrades.Kind.PLATING));

	static {
		for (SuitType t : SuitType.values()) for (SuitSlot s : SuitSlot.VALUES) PIECES[t.ordinal()][s.ordinal()] = register(t.key + "_" + s.key, new SuitPieceItem(t, s));
	}

	public static final SuitcaseItem SUITCASE = register("mk_5_case", new SuitcaseItem());
	public static final Item EARPIECE = register("jim_earpiece", new EarpieceItem());
	public static final Item UPLINK = register("orbital_uplink", new UplinkItem());
	public static final Item STARSHIP = register("starship", new dev.orbitwright.item.StarshipItem());

	public static final ItemGroup GROUP = Registry.register(Registries.ITEM_GROUP, Orbitwright.id("main"), FabricItemGroup.builder()
			.displayName(Text.translatable("itemGroup.orbitwright.main"))
			.icon(() -> new ItemStack(piece(SuitType.MK_3, SuitSlot.HELMET)))
			.entries((context, entries) -> {
				for (Item i : TAB) {
					entries.add(i instanceof SuitPieceItem p ? charged(p) : i == ModItems.SUITCASE ? SuitcaseItem.pack(java.util.Arrays.stream(SuitSlot.VALUES).map(s -> charged(piece(SuitType.MK_5, s))).toList()) : new ItemStack(i));
				}
			}).build());

	public static SuitPieceItem piece(SuitType suit, SuitSlot slot) {
		return PIECES[suit.ordinal()][slot.ordinal()];
	}

	/** A fully charged component, as handed out by the creative tab and commands. */
	public static ItemStack charged(SuitPieceItem item) {
		ItemStack s = new ItemStack(item);
		int cap = SuitPieceItem.capacity(s);
		if (cap > 0) s.set(ModComponents.ENERGY, cap);
		return s;
	}

	private static Item rare(String name) {
		return register(name, new Item(new Item.Settings().rarity(Rarity.RARE).fireproof()));
	}

	private static Item simple(String name) {
		return register(name, new Item(new Item.Settings()));
	}

	public static final Item MULTIVERSE_MONITOR = device("multiverse_monitor", ModBlocks.MULTIVERSE_MONITOR), DIMENSIONAL_SCANNER = device("dimensional_scanner", ModBlocks.DIMENSIONAL_SCANNER), SPATIAL_ANCHOR = device("spatial_anchor", ModBlocks.SPATIAL_ANCHOR);
	public static final Item OMEGA_FORGE = big("omega_forge", ModBlocks.OMEGA_FORGE), REALITY_STABILIZER = big("reality_stabilizer", ModBlocks.REALITY_STABILIZER), EARTHBREAKER = big("earthbreaker", ModBlocks.EARTHBREAKER);

	private static Item device(String name, Block block) {
		return register(name, new BlockItem(block, new Item.Settings().rarity(Rarity.RARE)) {
			@Override
			public void appendTooltip(ItemStack stack, TooltipContext context, java.util.List<net.minecraft.text.Text> tooltip, net.minecraft.item.tooltip.TooltipType type) {
				tooltip.add(net.minecraft.text.Text.translatable("tooltip.orbitwright." + name).formatted(net.minecraft.util.Formatting.GRAY));
				super.appendTooltip(stack, context, tooltip, type);
			}
		});
	}

	private static Item big(String name, Block block) {
		return register(name, new dev.orbitwright.item.BigMachineItem(block, new Item.Settings().maxCount(1).rarity(Rarity.EPIC).fireproof()));
	}

	private static Item block(String name, Block block) {
		return register(name, new BlockItem(block, new Item.Settings()));
	}

	private static <T extends Item> T register(String name, T item) {
		TAB.add(item);
		return Registry.register(Registries.ITEM, Orbitwright.id(name), item);
	}

	/** Everything the mod adds, in the order of the creative tab. */
	public static List<Item> all() {
		return java.util.Collections.unmodifiableList(TAB);
	}

	public static int count() {
		return TAB.size();
	}

	public static void init() { }
}
