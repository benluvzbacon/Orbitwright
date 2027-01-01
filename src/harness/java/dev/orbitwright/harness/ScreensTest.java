package dev.orbitwright.harness;

import dev.orbitwright.block.entity.*;
import dev.orbitwright.client.ClientState;
import dev.orbitwright.client.screen.*;
import dev.orbitwright.config.OwConfig;
import dev.orbitwright.item.SuitPieceItem;
import dev.orbitwright.registry.ModItems;
import dev.orbitwright.suit.*;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameMode;
import org.lwjgl.glfw.GLFW;

/** Opens every screen by hand and presses its buttons with the mouse. */
final class ScreensTest extends Script {
	private final boolean suit;

	ScreensTest(boolean suit) {
		this.suit = suit;
	}

	private void open(int x) {
		cmd("tp @s " + (x + .5) + " -60 1.5 0 0");
		lookAt(x + .5, -59.5, 4.5);
		use();
		ticks(6);
	}

	private void quick() {
		run(() -> {
			var h = me().currentScreenHandler;
			for (var s : h.slots) if (s.inventory == me().getInventory() && s.hasStack()) mc.interactionManager.clickSlot(h.syncId, s.id, 0, SlotActionType.QUICK_MOVE, me());
		});
		ticks(5);
	}

	private boolean is(Class<? extends Screen> c) {
		return c.isInstance(screen());
	}



	@Override
	void play() {
		create("screens", true, GameMode.SURVIVAL);
		cmd("time set 6000");
		if (suit) suit();
		else machines();
	}

	private void machines() {
		String[] m = {"flux_core_generator", "energy_storage", "component_fabricator", "assembly_table", "research_computer", "holo_display", "charging_station"};
		for (int i = 0; i < m.length; i++) {
			cmd("setblock " + (i * 2) + " -60 4 orbitwright:" + m[i] + "[facing=north]");
			cmd("fill " + (i * 2) + " -60 5 " + (i * 2 + 1) + " -60 5 orbitwright:power_cable");
		}
		cmd("item replace block 0 -60 4 container.0 with orbitwright:exotic_core");
		ticks(100);
		open(2);
		check("storage screen", is(StorageScreen.class), screen());
		ticks(30);
		shot("storage");
		close();

		// fabricator: iron plate
		cmd("clear @s");
		cmd("give @s minecraft:iron_ingot 32");
		open(4);
		check("fabricator screen", is(FabricatorScreen.class), screen());
		var list = call(() -> FabricatorBlockEntity.recipes(mc.world));
		int plate = -1;
		for (int i = 0; i < list.size(); i++) if (list.get(i).id().getPath().endsWith("iron_plate")) plate = i;
		shot("fabricator_empty");
		int page = Math.max(0, plate - 6), sy = 31 + plate * 18 + 8;
		if (page > 0) {                                                       // scroll with the wheel first
			int px = (mc.getWindow().getScaledWidth() - 300) / 2 + 50, py = (mc.getWindow().getScaledHeight() - 222) / 2 + 80;
			run(() -> mc.currentScreen.mouseScrolled(px, py, 0, -1));
			ticks(12);
			sy -= 27;
		}
		clickIn(300, 222, 60, sy);
		ticks(5);
		FabricatorBlockEntity fab = world(w -> (FabricatorBlockEntity) w.getBlockEntity(new BlockPos(4, -60, 4)));
		check("clicking a blueprint selects it", fab.recipe() != null && fab.recipe().id().getPath().endsWith("iron_plate"), fab.recipe() == null ? "none" : fab.recipe().id());
		quick();
		ticks(20);
		shot("fabricator_running");
		boolean ran = fab.running();
		until(200, () -> !((FabricatorBlockEntity) mc.world.getBlockEntity(new BlockPos(4, -60, 4))).getStack(FabricatorBlockEntity.OUTPUT).isEmpty());
		check("fabricator makes parts", ran && fab.getStack(FabricatorBlockEntity.OUTPUT).isOf(ModItems.IRON_PLATE), fab.getStack(FabricatorBlockEntity.OUTPUT));
		close();

		// assembly table: upgrade, then repair
		cmd("clear @s");
		pilot(p -> {
			var piece = ModItems.charged(ModItems.piece(SuitType.MK_3, SuitSlot.CHEST));
			piece.setDamage(600);
			p.getInventory().insertStack(piece);
			p.getInventory().insertStack(ModItems.REACTOR_UPGRADE.getDefaultStack());
			return null;
		});
		ticks(3);
		open(6);
		check("assembly table screen", is(AssemblyTableScreen.class), screen());
		quick();
		ticks(8);
		shot("table_ready");
		clickIn(202, 208, 128, 103);
		ticks(30);
		shot("table_running");
		AssemblyTableBlockEntity table = world(w -> (AssemblyTableBlockEntity) w.getBlockEntity(new BlockPos(6, -60, 4)));
		until(120, () -> !((AssemblyTableBlockEntity) mc.world.getBlockEntity(new BlockPos(6, -60, 4))).running());
		ticks(5);
		var up = SuitPieceItem.upgrades(table.getStack(0));
		check("table installs an upgrade", up.reactor() == 1 && table.getStack(1).isEmpty(), up);
		cmd("give @s orbitwright:gold_titanium_plate 1");
		cmd("give @s orbitwright:titanium_plate 1");
		int dmg = table.getStack(0).getDamage();
		quick();
		ticks(5);
		clickIn(202, 208, 128, 103);
		ticks(100);
		check("table repairs a component", table.getStack(0).getDamage() < dmg, dmg + " > " + table.getStack(0).getDamage());
		shot("table_repaired");
		close();

		// computer: research MK 2
		cmd("clear @s");
		cmd("give @s orbitwright:data_chip 16");
		open(8);
		check("computer screen", is(ComputerScreen.class), screen());
		quick();
		ticks(20);
		shot("computer");
		clickIn(320, 222, 9 + 65 + 30, 31 + 10);
		ticks(3);
		clickIn(320, 222, 258, 116);
		ticks(15);
		ComputerBlockEntity pc = world(w -> (ComputerBlockEntity) w.getBlockEntity(new BlockPos(8, -60, 4)));
		boolean busy = pc.researching() == SuitType.MK_2;
		shot("computer_research");
		until(500, () -> ClientState.unlocked(SuitType.MK_2));
		check("research unlocks the next suit", busy && call(() -> ClientState.unlocked(SuitType.MK_2)), "started " + busy);
		check("computer sees the network", pc.generators == 1 && pc.storages == 1 && pc.consumers >= 4, pc.generators + " " + pc.storages + " " + pc.consumers);
		shot("computer_done");
		close();

		// holo display cycles on use
		HoloDisplayBlockEntity holo = world(w -> (HoloDisplayBlockEntity) w.getBlockEntity(new BlockPos(10, -60, 4)));
		SuitType s0 = holo.suit();
		cmd("clear @s");
		cmd("tp @s 10.5 -60 1.5 0 0");
		lookAt(10.5, -59.85, 4.4);
		use();
		ticks(6);
		SuitType s1 = holo.suit();
		cmd("tp @s 10.5 -60 1 0 0");
		ticks(20);
		shot("holo");
		check("hologram switches suit", s0 != s1 && holo.powered(), s0 + " > " + s1 + " powered " + holo.powered());

	}

	private void suit() {
		cmd("clear @s");
		pilot(p -> {
			for (SuitSlot s : SuitSlot.VALUES) p.getInventory().insertStack(ModItems.charged(ModItems.piece(SuitType.MK_4, s)));
			return null;
		});
		ticks(5);
		tap(GLFW.GLFW_KEY_K);
		check("suit bay opens with K", until(20, () -> is(SuitBayScreen.class)), screen());
		shot("bay_empty");
		quick();
		ticks(30);
		check("suit bay equips six separate components", worn() == 6, worn());
		shot("bay_worn");
		run(() -> {
			var h = me().currentScreenHandler;
			mc.interactionManager.clickSlot(h.syncId, 0, 0, SlotActionType.QUICK_MOVE, me());
		});
		ticks(6);
		check("one component can be removed alone", worn() == 5 && pilot(p -> SuitLoadout.of(p).get(SuitSlot.HELMET).isEmpty()), "");

		// settings: opened with the button in the suit bay
		int wx = (mc.getWindow().getScaledWidth() - 316) / 2, wy = (mc.getWindow().getScaledHeight() - 222) / 2;
		click(wx + 274, wy + 8, 0);
		ticks(3);
		check("settings button", is(ConfigScreen.class), screen());
		int left = mc.getWindow().getScaledWidth() / 2 - 190, top = Math.max(4, mc.getWindow().getScaledHeight() / 2 - 90);
		double f0 = OwConfig.get().flightSpeed;
		boolean v0 = OwConfig.get().hud.targetBoxes;
		click(left + 8 + 150, top + 26 + 7, 0);
		ticks(2);
		shot("settings");
		click(left + 92 + 2 * 57 + 27, top + 8, 0);                           // the page of the display
		ticks(3);
		click(left + 8 + 150, top + 26 + 17 + 7, 0);
		ticks(2);
		shot("settings_display");
		double f1 = OwConfig.get().flightSpeed;
		check("sliders and switches change values", f1 != f0 && OwConfig.get().hud.targetBoxes != v0, f0 + " > " + f1);
		click(left + 196 + 40, top + 156 + 7, 0);
		ticks(2);
		check("defaults button", OwConfig.get().flightSpeed == 1 && OwConfig.get().hud.targetBoxes, OwConfig.get().flightSpeed);
		click(left + 92 + 27, top + 8, 0);                                    // back to the first page
		ticks(3);
		click(left + 8 + 150, top + 26 + 7, 0);
		click(left + 196 + 130, top + 156 + 7, 0);
		ticks(5);
		check("done closes and saves", screen() == null, screen());
		double kept = OwConfig.get().flightSpeed;
		run(OwConfig::load);
		check("settings survive on disk", Math.abs(OwConfig.get().flightSpeed - kept) < 1e-6 && kept != 1, kept + " / " + OwConfig.get().flightSpeed);
	}
}
