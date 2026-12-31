package dev.orbitwright.client.screen;

import dev.orbitwright.block.entity.GeneratorBlockEntity;
import dev.orbitwright.screen.MachineScreenHandlers;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

public final class GeneratorScreen extends OwScreen<MachineScreenHandlers.Generator> {
	private float level;

	public GeneratorScreen(MachineScreenHandlers.Generator handler, PlayerInventory inv, Text title) {
		super(handler, inv, title, 202, 194);
	}

	@Override
	protected void draw(DrawContext ctx, float mx, float my, float delta) {
		GeneratorBlockEntity be = handler.machine;
		ItemStack core = be.getStack(0);
		int out = be.currentOutput();
		level += ((out > 0 ? 1 : .12f) - level) * .06f;
		float cx = 100, cy = 56, t = time();
		Ui.arc(ctx, cx, cy, 32, 5, 0, 360, Ui.alpha(0x4FC8FF, .10f + .12f * level));
		for (int i = 0; i < 10; i++) Ui.arc(ctx, cx, cy, 32, 4, i * 36 + t * 30 * level + 4, i * 36 + t * 30 * level + 30, Ui.alpha(0x8FE8FF, .2f + .65f * level * (.75f + .25f * MathHelper.sin(t * 5 + i))));
		Ui.arc(ctx, cx, cy, 23, 1.4f, -t * 60 * level, -t * 60 * level + 270, Ui.alpha(0x5FD8FF, .2f + .6f * level));
		Ui.arc(ctx, cx, cy, 17, .8f, 0, 360, Ui.alpha(0xBFF4FF, .2f + .6f * level));
		Ui.centred(ctx, tr("core"), cx, 91, Ui.DIM, .75f);
		box(ctx, 6, 20, 52, 82, tr("power"));
		power(ctx, 12, 33, 8, 64, be.stored(), be.capacity(), mx, my);
		Ui.text(ctx, tr("stored"), 24, 36, Ui.DIM, .7f);
		Ui.text(ctx, Ui.number(be.stored()), 24, 44, Ui.PALE, .9f);
		Ui.text(ctx, "/ " + Ui.number(be.capacity()), 24, 54, Ui.DIM, .7f);
		box(ctx, 142, 20, 54, 82, tr("production"));
		Ui.text(ctx, tr("output_rate", out), 147, 34, out > 0 ? Ui.GREEN : Ui.DIM, .8f);
		Ui.text(ctx, tr("lifetime"), 147, 50, Ui.DIM, .7f);
		if (core.isEmpty()) Ui.wrap(ctx, tr("no_core"), 147, 59, 46, Ui.RED, .75f);
		else if (core.isDamageable()) {
			int left = core.getMaxDamage() - core.getDamage();
			Ui.text(ctx, String.format("%d:%02d", left / 60, left % 60), 147, 59, Ui.PALE, .9f);
			Ui.bar(ctx, 147, 70, 44, 3, left / (float) core.getMaxDamage(), 11, Ui.CYAN);
		} else Ui.text(ctx, tr("infinite"), 147, 59, Ui.GREEN, .8f);
		if (be.stored() >= be.capacity()) Ui.fit(ctx, tr("full"), 147, 86, 46, Ui.GOLD, .75f);
		box(ctx, 17, 106, 168, 82, null);
	}
}
