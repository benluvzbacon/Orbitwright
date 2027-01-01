package dev.orbitwright.registry;

import dev.orbitwright.Orbitwright;
import dev.orbitwright.screen.MachineScreenHandlers;
import dev.orbitwright.screen.SuitBayScreenHandler;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.resource.featuretoggle.FeatureFlags;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.util.math.BlockPos;

public final class ModScreenHandlers {
	public static final ScreenHandlerType<MachineScreenHandlers.Gantry> GANTRY = machine("gantry", MachineScreenHandlers.Gantry::new);
	public static final ScreenHandlerType<MachineScreenHandlers.Generator> GENERATOR = machine("generator", MachineScreenHandlers.Generator::new);
	public static final ScreenHandlerType<MachineScreenHandlers.Storage> STORAGE = machine("storage", MachineScreenHandlers.Storage::new);
	public static final ScreenHandlerType<MachineScreenHandlers.Fabricator> FABRICATOR = machine("fabricator", MachineScreenHandlers.Fabricator::new);
	public static final ScreenHandlerType<MachineScreenHandlers.AssemblyTable> ASSEMBLY_TABLE = machine("assembly_table", MachineScreenHandlers.AssemblyTable::new);
	public static final ScreenHandlerType<MachineScreenHandlers.Computer> COMPUTER = machine("computer", MachineScreenHandlers.Computer::new);
	public static final ScreenHandlerType<MachineScreenHandlers.ArmorBay> ARMOR_BAY = machine("armor_bay", MachineScreenHandlers.ArmorBay::new);
	public static final ScreenHandlerType<SuitBayScreenHandler> SUIT_BAY = Registry.register(Registries.SCREEN_HANDLER, Orbitwright.id("suit_bay"), new ScreenHandlerType<>(SuitBayScreenHandler::new, FeatureFlags.VANILLA_FEATURES));

	public static final ScreenHandlerType<MachineScreenHandlers.OmegaForge> OMEGA_FORGE = machine("omega_forge", MachineScreenHandlers.OmegaForge::new);
	public static final ScreenHandlerType<MachineScreenHandlers.Earthbreaker> EARTHBREAKER = machine("earthbreaker", MachineScreenHandlers.Earthbreaker::new);
	public static final ScreenHandlerType<MachineScreenHandlers.Panel> PANEL = machine("panel", MachineScreenHandlers.Panel::new);

	private static <T extends ScreenHandler> ScreenHandlerType<T> machine(String name, ExtendedScreenHandlerType.ExtendedFactory<T, BlockPos> factory) {
		return Registry.register(Registries.SCREEN_HANDLER, Orbitwright.id(name), new ExtendedScreenHandlerType<>(factory, BlockPos.PACKET_CODEC));
	}

	public static void init() { }
}
