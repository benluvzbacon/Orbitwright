package dev.orbitwright.client.screen;

import dev.orbitwright.block.entity.AnchorBlockEntity;
import dev.orbitwright.client.multiverse.Other;
import dev.orbitwright.screen.MachineScreenHandlers;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.text.Text;

/** What an anchor holds, and the switch. */
public final class AnchorScreen extends OwScreen<MachineScreenHandlers.Panel> {
	private final AnchorBlockEntity be;

	public AnchorScreen(MachineScreenHandlers.Panel handler, PlayerInventory inv, Text title) {
		super(handler, inv, title, 236, 128);
		be = (AnchorBlockEntity) handler.machine;
	}

	@Override
	protected void init() {
		super.init();
		button(9, 106, 92, 16, () -> tr(be.on() ? "anchor.off" : "anchor.on"), 0x5FD8FF, () -> true, () -> true, () -> press(AnchorBlockEntity.TOGGLE));
	}

	private void line(DrawContext ctx, String key, Text v, float y, int c) {
		Ui.text(ctx, tr("anchor." + key), 112, y, Ui.DIM, .75f);
		Ui.right(ctx, v, 216, y, c, .8f);
	}

	@Override
	protected void draw(DrawContext ctx, float mx, float my, float delta) {
		box(ctx, 5, 19, 100, 83, null);
		float t = time(), k = be.holding() ? 1 : 0;
		for (int i = 0; i < 3; i++) Ui.arc(ctx, 55, 60, 4 + (t * 12 + i * 11) % 33, .9f, 0, 360, Ui.fade(Ui.CYAN, k * (1 - (t * 12 + i * 11) % 33 / 33)));
		Ui.arc(ctx, 55, 60, 36, 1.2f, 0, 360, be.holding() ? Ui.CYAN : 0x60406878);
		Ui.quad(ctx, 55, 44, Ui.PALE, 50, 60, Ui.DIM, 55, 76, Ui.PALE, 60, 60, 0xFFFFFFFF);
		box(ctx, 108, 19, 112, 104, null);
		line(ctx, "state", tr(be.holding() ? "anchor.holding" : be.on() ? "anchor.no_power" : "anchor.is_off"), 25, be.holding() ? Ui.GREEN : Ui.RED);
		line(ctx, "radius", tr("anchor.blocks", AnchorBlockEntity.RADIUS), 38, Ui.PALE);
		line(ctx, "draw", tr("anchor.se", AnchorBlockEntity.DRAW), 51, Ui.PALE);
		line(ctx, "closed", Text.literal(String.valueOf(be.closed())), 64, Ui.PALE);
		line(ctx, "others", Text.literal(String.valueOf(Other.here() == null ? be.holding() ? 1 : 0 : Other.anchors())), 77, Ui.PALE);
		Ui.wrap(ctx, tr("anchor.effect"), 112, 91, 104, Ui.CYAN, .62f);
		power(ctx, 224, 21, 7, 100, be.stored(), be.capacity(), mx, my);
	}
}
