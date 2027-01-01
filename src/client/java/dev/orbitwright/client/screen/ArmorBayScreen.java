package dev.orbitwright.client.screen;

import dev.orbitwright.block.entity.ArmorBayBlockEntity;
import dev.orbitwright.client.suit.SuitRig;
import dev.orbitwright.item.SuitPieceItem;
import dev.orbitwright.screen.MachineScreenHandlers;
import dev.orbitwright.suit.SuitLoadout;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

/** One bay of the hall of armor from the inside: the suit, its six components, charge and condition. */
public final class ArmorBayScreen extends OwScreen<MachineScreenHandlers.ArmorBay> {
	private final SuitRig rig = SuitRig.stand(null);

	public ArmorBayScreen(MachineScreenHandlers.ArmorBay handler, PlayerInventory inv, Text title) {
		super(handler, inv, title, 320, 212);
	}

	private boolean suited() {
		return !SuitLoadout.of(client.player).isEmpty();
	}

	@Override
	protected void init() {
		super.init();
		ArmorBayBlockEntity be = handler.machine;
		button(146, 104, 162, 16, () -> tr(suited() ? "bay_store" : "bay_wear"), Ui.GOLD, () -> true, () -> suited() == be.isEmpty() && (suited() || be.suit() != null), () -> {
			press(suited() ? ArmorBayBlockEntity.STORE : ArmorBayBlockEntity.WEAR);
			close();
		});
	}

	@Override
	protected void draw(DrawContext ctx, float mx, float my, float delta) {
		ArmorBayBlockEntity be = handler.machine;
		SuitType t = be.suit();
		box(ctx, 8, 20, 130, 184, t == null ? tr("bay_empty") : t.title());
		float spin = time() * 30;
		Ui.arc(ctx, 73, 172, 34, 1f, spin, spin + 240, 0x905FD8FF);
		Ui.arc(ctx, 73, 172, 28, .7f, -spin * 1.4f, -spin * 1.4f + 130, 0x605FD8FF);
		if (t != null) {
			for (SuitSlot s : SuitSlot.VALUES) rig.type[s.ordinal()] = be.heldPiece(s).getItem() instanceof SuitPieceItem p ? p.suit : null;
			for (SuitSlot s : SuitSlot.VALUES) dev.orbitwright.client.mesh.Wear.put(rig.wear, s, be.heldPiece(s));
			rig.relax(t);
			rig.power = be.working() ? .6f + .4f * MathHelper.sin(time() * 3) : 1;
			Ui.model(ctx, rig, null, 73, 176, 62, 200 + MathHelper.sin(time() * .6f) * 26, 0, 0);
		}
		box(ctx, 146, 20, 146, 78, t == null ? null : Text.translatable("suit.orbitwright." + t.key + ".role"));
		if (t != null) {
			row(ctx, 40, tr("energy"), be.charge(), be.charge() < 20 ? Ui.RED : Ui.CYAN);
			row(ctx, 58, tr("jim.condition"), be.integrity(), be.integrity() < 40 ? Ui.RED : Ui.GREEN);
			Ui.text(ctx, tr(be.working() ? "bay_mending" : "bay_ready"), 154, 78, be.working() ? Ui.GOLD : Ui.GREEN, .75f);
		}
		if (!be.ownerName().isEmpty()) Ui.fit(ctx, tr("bay_owner", be.ownerName()), 154, 88, 130, Ui.DIM, .7f);
		power(ctx, 297, 22, 11, 76, be.stored(), be.capacity(), mx, my);
	}

	private void row(DrawContext ctx, float y, Text label, int percent, int color) {
		Ui.text(ctx, label, 154, y - 6, Ui.DIM, .75f);
		Ui.right(ctx, Text.literal(percent + "%"), 284, y - 6, color, .75f);
		Ui.bar(ctx, 154, y + 2, 130, 4, percent / 100f, 26, color);
	}
}
