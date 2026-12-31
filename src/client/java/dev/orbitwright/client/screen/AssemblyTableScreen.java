package dev.orbitwright.client.screen;

import dev.orbitwright.block.entity.AssemblyTableBlockEntity;
import dev.orbitwright.item.SuitPieceItem;
import dev.orbitwright.item.UpgradeItem;
import dev.orbitwright.screen.MachineScreenHandlers;
import dev.orbitwright.suit.SuitUpgrades;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;

public final class AssemblyTableScreen extends OwScreen<MachineScreenHandlers.AssemblyTable> {
	private final AssemblyTableBlockEntity be;

	public AssemblyTableScreen(MachineScreenHandlers.AssemblyTable handler, PlayerInventory inv, Text title) {
		super(handler, inv, title, 202, 208);
		be = handler.machine;
	}

	@Override
	protected void init() {
		super.init();
		button(72, 94, 112, 18, () -> be.running() ? tr("working") : tr(be.job() == AssemblyTableBlockEntity.Job.REPAIR ? "repair" : "upgrade"), Ui.CYAN, () -> true, () -> !be.running() && be.job() != AssemblyTableBlockEntity.Job.NONE && be.stored() >= 1000, () -> press(AssemblyTableBlockEntity.BUTTON_START));
	}

	private static Text upgrade(SuitUpgrades.Kind kind) {
		return (switch (kind) {
			case REACTOR -> dev.orbitwright.registry.ModItems.REACTOR_UPGRADE;
			case THRUSTERS -> dev.orbitwright.registry.ModItems.THRUSTER_UPGRADE;
			case PULSARS -> dev.orbitwright.registry.ModItems.PULSAR_UPGRADE;
			case PLATING -> dev.orbitwright.registry.ModItems.PLATING_UPGRADE;
		}).getName();
	}

	@Override
	protected void draw(DrawContext ctx, float mx, float my, float delta) {
		ItemStack piece = be.getStack(AssemblyTableBlockEntity.PIECE), module = be.getStack(AssemblyTableBlockEntity.MODULE);
		box(ctx, 6, 20, 58, 96, null);
		Ui.centred(ctx, tr("component"), 42, 31, Ui.DIM, .7f);
		Ui.centred(ctx, tr("module"), 42, 100, Ui.DIM, .7f);
		Ui.line(ctx, 42, 62, 42, 76, 1, be.running() ? Ui.GOLD : 0x605FD8FF);
		if (be.running()) {
			Ui.arc(ctx, 42, 52, 13, 1.4f, 0, 360 * be.progress(delta), Ui.GOLD);
			Ui.rect(ctx, 41, 62 + 14 * (1 - time() * 1.6f % 1), 2, 3, 0xFFFFFFFF);
		}
		power(ctx, 11, 33, 6, 78, be.stored(), be.capacity(), mx, my);
		box(ctx, 68, 20, 128, 96, piece.isEmpty() ? tr("levels") : piece.getName());
		if (piece.getItem() instanceof SuitPieceItem p) {
			int max = piece.getMaxDamage(), left = max - piece.getDamage();
			Ui.text(ctx, tr("durability", left, max), 74, 33, Ui.DIM, .75f);
			Ui.bar(ctx, 74, 41, 114, 3, left / (float) max, 24, left > max / 4 ? Ui.GREEN : Ui.RED);
			SuitUpgrades u = SuitPieceItem.upgrades(piece);
			int i = 0;
			if (p.slot == dev.orbitwright.suit.SuitSlot.CHEST) for (SuitUpgrades.Kind k : SuitUpgrades.Kind.values()) {
				float y = 47 + i++ * 8;
				Ui.fit(ctx, upgrade(k), 74, y, 80, Ui.PALE, .72f);
				for (int n = 0; n < SuitUpgrades.MAX; n++) Ui.panel(ctx, 160 + n * 9, y, 7, 5, 1.5f, n < u.get(k) ? 0xE0FFC860 : 0x30406878, 0x80FFC860);
			}
		}
		Text line = switch (be.job()) {
			case NONE -> piece.isEmpty() || module.isEmpty() ? tr("insert_piece") : tr("cannot");
			case REPAIR -> tr("will_repair");
			case UPGRADE -> tr("will_upgrade", module.getItem() instanceof UpgradeItem ? module.getName() : "");
		};
		Ui.fit(ctx, line, 74, 83, 116, be.job() == AssemblyTableBlockEntity.Job.NONE ? Ui.DIM : Ui.GOLD, .72f);
		box(ctx, 17, 120, 168, 82, null);
	}
}
