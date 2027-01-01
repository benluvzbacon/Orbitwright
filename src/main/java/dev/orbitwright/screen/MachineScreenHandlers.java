package dev.orbitwright.screen;

import dev.orbitwright.block.entity.*;
import dev.orbitwright.registry.ModScreenHandlers;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.util.math.BlockPos;

/** Slot layouts. The matching screens draw frames at exactly these positions. */
public final class MachineScreenHandlers {
	public static class Gantry extends MachineScreenHandler<GantryBlockEntity> {
		public Gantry(int id, PlayerInventory inv, BlockPos pos) { this(id, inv, MachineScreenHandler.<GantryBlockEntity>at(inv, pos)); }

		public Gantry(int id, PlayerInventory inv, GantryBlockEntity be) {
			super(ModScreenHandlers.GANTRY, id, be);
			for (int i = 0; i < GantryBlockEntity.SLOTS; i++) slot(i, 224 + i % 9 * 18, 98 + i / 9 * 18);
			playerSlots(inv, 224, 145);
		}
	}

	public static class Generator extends MachineScreenHandler<GeneratorBlockEntity> {
		public Generator(int id, PlayerInventory inv, BlockPos pos) { this(id, inv, MachineScreenHandler.<GeneratorBlockEntity>at(inv, pos)); }

		public Generator(int id, PlayerInventory inv, GeneratorBlockEntity be) {
			super(ModScreenHandlers.GENERATOR, id, be);
			slot(0, 92, 48);
			playerSlots(inv, 20, 110);
		}
	}

	public static class Storage extends MachineScreenHandler<StorageBlockEntity> {
		public Storage(int id, PlayerInventory inv, BlockPos pos) { this(id, inv, MachineScreenHandler.<StorageBlockEntity>at(inv, pos)); }

		public Storage(int id, PlayerInventory inv, StorageBlockEntity be) {
			super(ModScreenHandlers.STORAGE, id, be);
			slot(0, 164, 48);
			playerSlots(inv, 20, 110);
		}
	}

	public static class ArmorBay extends MachineScreenHandler<ArmorBayBlockEntity> {
		/** Where the slots stand around the suit, in the order of {@link dev.orbitwright.suit.SuitSlot}. */
		private static final int[][] AT = {{18, 34}, {18, 62}, {110, 48}, {18, 90}, {110, 76}, {110, 104}};

		public ArmorBay(int id, PlayerInventory inv, BlockPos pos) { this(id, inv, MachineScreenHandler.<ArmorBayBlockEntity>at(inv, pos)); }

		public ArmorBay(int id, PlayerInventory inv, ArmorBayBlockEntity be) {
			super(ModScreenHandlers.ARMOR_BAY, id, be);
			for (int i = 0; i < 6; i++) slot(i, AT[i][0], AT[i][1]);
			playerSlots(inv, 146, 128);
		}
	}

	public static class Fabricator extends MachineScreenHandler<FabricatorBlockEntity> {
		public Fabricator(int id, PlayerInventory inv, BlockPos pos) { this(id, inv, MachineScreenHandler.<FabricatorBlockEntity>at(inv, pos)); }

		public Fabricator(int id, PlayerInventory inv, FabricatorBlockEntity be) {
			super(ModScreenHandlers.FABRICATOR, id, be);
			for (int i = 0; i < FabricatorBlockEntity.INPUTS; i++) slot(i, 138 + i % 3 * 18, 62 + i / 3 * 18);
			slot(FabricatorBlockEntity.OUTPUT, 258, 80);
			playerSlots(inv, 130, 138);
		}
	}

	public static class AssemblyTable extends MachineScreenHandler<AssemblyTableBlockEntity> {
		public AssemblyTable(int id, PlayerInventory inv, BlockPos pos) { this(id, inv, MachineScreenHandler.<AssemblyTableBlockEntity>at(inv, pos)); }

		public AssemblyTable(int id, PlayerInventory inv, AssemblyTableBlockEntity be) {
			super(ModScreenHandlers.ASSEMBLY_TABLE, id, be);
			slot(AssemblyTableBlockEntity.PIECE, 34, 44);
			slot(AssemblyTableBlockEntity.MODULE, 34, 78);
			playerSlots(inv, 20, 124);
		}
	}

	public static class Computer extends MachineScreenHandler<ComputerBlockEntity> {
		public Computer(int id, PlayerInventory inv, BlockPos pos) { this(id, inv, MachineScreenHandler.<ComputerBlockEntity>at(inv, pos)); }

		public Computer(int id, PlayerInventory inv, ComputerBlockEntity be) {
			super(ModScreenHandlers.COMPUTER, id, be);
			slot(0, 292, 108);
			playerSlots(inv, 150, 138);
		}
	}

	public static class OmegaForge extends MachineScreenHandler<OmegaForgeBlockEntity> {
		public OmegaForge(int id, PlayerInventory inv, BlockPos pos) { this(id, inv, MachineScreenHandler.<OmegaForgeBlockEntity>at(inv, pos)); }

		public OmegaForge(int id, PlayerInventory inv, OmegaForgeBlockEntity be) {
			super(ModScreenHandlers.OMEGA_FORGE, id, be);
			for (int i = 0; i < OmegaForgeBlockEntity.INPUTS; i++) slot(i, 150 + i % 6 * 18, 110 + i / 6 * 18);
			slot(OmegaForgeBlockEntity.OUTPUT, 289, 113);
			playerSlots(inv, 150, 154);
		}
	}

	public static class Earthbreaker extends MachineScreenHandler<EarthbreakerBlockEntity> {
		public Earthbreaker(int id, PlayerInventory inv, BlockPos pos) { this(id, inv, MachineScreenHandler.<EarthbreakerBlockEntity>at(inv, pos)); }

		public Earthbreaker(int id, PlayerInventory inv, EarthbreakerBlockEntity be) {
			super(ModScreenHandlers.EARTHBREAKER, id, be);
			slot(0, 150, 122);
			playerSlots(inv, 134, 152);
		}
	}

	/** For machines one only operates: scanner, anchor, stabilizer and monitor. */
	public static class Panel extends MachineScreenHandler<MachineBlockEntity> {
		public Panel(int id, PlayerInventory inv, BlockPos pos) { this(id, inv, MachineScreenHandler.<MachineBlockEntity>at(inv, pos)); }

		public Panel(int id, PlayerInventory inv, MachineBlockEntity be) {
			super(ModScreenHandlers.PANEL, id, be);
		}
	}
}
