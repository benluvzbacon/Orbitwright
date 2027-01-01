package dev.orbitwright.client.screen;

import dev.orbitwright.block.entity.RobotDockBlockEntity;
import dev.orbitwright.client.render.BotRenderer;
import dev.orbitwright.entity.WorkshopBotEntity;
import dev.orbitwright.screen.MachineScreenHandlers;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.text.Text;

/** The dock: how its robot is doing, and where it should be. */
public final class DockScreen extends OwScreen<MachineScreenHandlers.Panel> {
	private final RobotDockBlockEntity be;

	public DockScreen(MachineScreenHandlers.Panel handler, PlayerInventory inv, Text title) {
		super(handler, inv, title, 244, 138);
		be = (RobotDockBlockEntity) handler.machine;
	}

	@Override
	protected void init() {
		super.init();
		button(116, 97, 108, 16, () -> tr("dock.call"), 0x5FD8FF, () -> true, () -> be.known() && be.away() >= 0 && !be.follows(), () -> press(RobotDockBlockEntity.CALL));
		button(116, 116, 108, 16, () -> tr("dock.home"), 0xFFC860, () -> true, () -> be.known() && be.away() >= 0 && be.follows(), () -> press(RobotDockBlockEntity.HOME));
	}

	private void line(DrawContext ctx, String key, Text v, float y, int c) {
		Ui.text(ctx, tr("dock." + key), 120, y, Ui.DIM, .75f);
		Ui.right(ctx, v, 222, y, c, .8f);
	}

	@Override
	protected void draw(DrawContext ctx, float mx, float my, float delta) {
		box(ctx, 5, 19, 106, 113, be.known() ? be.name().isEmpty() ? Text.translatable("entity.orbitwright.workshop_bot") : Text.literal(be.name()) : tr("dock.nobody"));
		float t = time();
		for (int i = 0; i < 3; i++) Ui.arc(ctx, 58, 104, 30 - i * 7, .7f, t * (20 + i * 14), t * (20 + i * 14) + 220, Ui.fade(Ui.CYAN, .5f - i * .12f));
		if (be.known()) BotRenderer.picture(ctx, 58, 108, 42, 25 + t * 14, t, be.charge(), be.away() >= 0);
		else Ui.wrap(ctx, tr("dock.nobody_text"), 13, 52, 92, Ui.DIM, .8f);
		box(ctx, 114, 19, 112, 74, null);
		if (!be.known()) {
			Ui.wrap(ctx, tr("dock.about"), 120, 27, 100, Ui.PALE, .75f);
		} else {
			line(ctx, "battery", Text.literal(be.charge() + "%"), 26, be.charge() > 50 ? Ui.GREEN : be.charge() > 15 ? Ui.GOLD : Ui.RED);
			Ui.bar(ctx, 120, 37, 102, 4, be.charge() / 100f, 20, be.charge() > 15 ? Ui.CYAN : Ui.RED);
			line(ctx, "state", Text.translatable("entity.orbitwright.workshop_bot.job." + (be.charging() ? "charging" : be.away() < 0 ? "unknown" : be.job().name().toLowerCase(java.util.Locale.ROOT))), 47, be.job() == WorkshopBotEntity.Job.FLAT ? Ui.RED : Ui.PALE);
			line(ctx, "place", be.occupied() ? tr("dock.here") : be.away() < 0 ? tr("dock.far") : tr("dock.away", be.away()), 60, Ui.PALE);
			line(ctx, "orders", tr(be.follows() ? "dock.follows" : "dock.stays"), 73, Ui.PALE);
		}
		power(ctx, 231, 21, 7, 111, be.stored(), be.capacity(), mx, my);
	}
}
