package dev.orbitwright.client.screen;

import dev.orbitwright.block.entity.StorageBlockEntity;
import dev.orbitwright.screen.MachineScreenHandlers;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

public final class StorageScreen extends OwScreen<MachineScreenHandlers.Storage> {
	private int last = -1;
	private float flow;
	private long at;

	public StorageScreen(MachineScreenHandlers.Storage handler, PlayerInventory inv, Text title) {
		super(handler, inv, title, 202, 194);
	}

	@Override
	protected void draw(DrawContext ctx, float mx, float my, float delta) {
		StorageBlockEntity be = handler.machine;
		long now = client.world.getTime();
		if (last < 0) {
			last = be.stored();
			at = now;
		} else if (now - at >= 20) {                                      // measured, not guessed
			flow = (be.stored() - last) / (float) (now - at);
			last = be.stored();
			at = now;
		}
		float v = be.stored() / (float) be.capacity();
		box(ctx, 6, 20, 140, 82, tr("stored"));
		for (int i = 0; i < 4; i++) {                                     // the four cells fill one after another
			float x = 13 + i * 32, on = MathHelper.clamp(v * 4 - i, 0, 1);
			Ui.panel(ctx, x, 34, 27, 40, 4, 0x60102838, 0x905FD8FF);
			Ui.rect(ctx, x + 9, 31.5f, 9, 2.5f, 0x905FD8FF);
			float h = 36 * on, wave = on > 0 && on < 1 ? MathHelper.sin(time() * 3) * .8f : 0;
			if (on > .01f) Ui.quad(ctx, x + 2, 72 - h + wave, 0xD08FF0FF, x + 2, 72, 0xD02878C8, x + 25, 72, 0xD02878C8, x + 25, 72 - h - wave, 0xD08FF0FF);
		}
		Ui.text(ctx, String.format("%,d / %,d SE", be.stored(), be.capacity()), 13, 79, Ui.PALE, .8f);
		Ui.text(ctx, MathHelper.floor(v * 100) + "%", 13, 89, Ui.CYAN, .9f);
		Ui.right(ctx, tr("output_rate", (flow > 0 ? "+" : "") + Math.round(flow)), 139, 89, flow < 0 ? Ui.GOLD : flow > 0 ? Ui.GREEN : Ui.DIM, .9f);
		box(ctx, 150, 20, 46, 82, tr("charge_slot"));
		Ui.arc(ctx, 172, 56, 14, 1.2f, time() * 80, time() * 80 + (be.getStack(0).isEmpty() ? 60 : 290), Ui.CYAN);
		box(ctx, 17, 106, 168, 82, null);
	}
}
