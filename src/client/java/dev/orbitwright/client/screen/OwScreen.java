package dev.orbitwright.client.screen;

import dev.orbitwright.registry.ModSounds;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/** Common look of all Orbitwright screens. Coordinates in {@link #draw} are relative to the window. */
public abstract class OwScreen<H extends ScreenHandler> extends HandledScreen<H> {
	protected float open;
	protected long opened;
	private List<Text> hint;

	protected OwScreen(H handler, PlayerInventory inv, Text title, int w, int h) {
		super(handler, inv, title);
		backgroundWidth = w;
		backgroundHeight = h;
		opened = System.nanoTime();
	}

	/** seconds since the screen opened */
	protected float time() {
		return (System.nanoTime() - opened) / 1e9f;
	}

	protected OwButton button(int x, int y, int w, int h, Supplier<Text> label, int color, BooleanSupplier shown, BooleanSupplier enabled, Runnable action) {
		return addDrawableChild(new OwButton(this.x + x, this.y + y, w, h, label, color, shown, enabled, action));
	}

	protected static net.minecraft.text.MutableText tr(String key, Object... args) {
		return Text.translatable("screen.orbitwright." + key, args);
	}

	protected void press(int id) {
		client.interactionManager.clickButton(handler.syncId, id);
	}

	protected void click() {
		client.getSoundManager().play(PositionedSoundInstance.master(ModSounds.UI_CLICK, 1f));
	}

	protected boolean over(double mx, double my, double x, double y, double w, double h) {
		return mx >= this.x + x && my >= this.y + y && mx < this.x + x + w && my < this.y + y + h;
	}

	protected void hint(List<Text> lines) {
		hint = lines;
	}

	protected abstract void draw(DrawContext ctx, float mx, float my, float delta);

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		for (Element e : children()) if (e instanceof OwButton b) b.update();
		hint = null;
		super.render(ctx, mouseX, mouseY, delta);
		drawMouseoverTooltip(ctx, mouseX, mouseY);
		if (hint != null && handler.getCursorStack().isEmpty() && (focusedSlot == null || !focusedSlot.hasStack())) ctx.drawTooltip(textRenderer, hint, mouseX, mouseY);
	}

	@Override
	protected void drawBackground(DrawContext ctx, float delta, int mouseX, int mouseY) {
		open = MathHelper.clamp(time() * 5, 0, 1);
		ctx.getMatrices().push();
		ctx.getMatrices().translate(x, y, 0);
		Ui.panel(ctx, 0, 0, backgroundWidth, backgroundHeight, 9, 0xF0060E18, 0xFF2F8FC0);
		for (int i = 10; i < backgroundWidth - 4; i += 12) Ui.rect(ctx, i, 17, .4f, backgroundHeight - 20, 0x0C5FD8FF);          // engineering grid
		for (int i = 28; i < backgroundHeight - 2; i += 12) Ui.rect(ctx, 3, i, backgroundWidth - 6, .4f, 0x0C5FD8FF);
		float scan = time() * 38 % (backgroundHeight + 50) - 25;
		if (scan > 0 && scan < backgroundHeight - 6) Ui.quad(ctx, 1, scan, 0, 1, scan + 6, 0x125FD8FF, backgroundWidth - 1, scan + 6, 0x125FD8FF, backgroundWidth - 1, scan, 0);
		Ui.gradient(ctx, 9, 1, backgroundWidth - 10, 14, 0x90246E96, 0x10246E96);
		Ui.line(ctx, 1, 15.5f, backgroundWidth * open, 15.5f, .6f, 0xFF5FD8FF);
		Ui.arc(ctx, 14, 8, 3.6f, 1.1f, time() * 90 % 360, time() * 90 % 360 + 250, Ui.CYAN);
		Ui.rect(ctx, 13, 7, 2, 2, 0xFFFFFFFF);
		Ui.text(ctx, title, 23, 4, Ui.PALE, 1);
		draw(ctx, mouseX - x, mouseY - y, delta);
		for (Slot s : handler.slots) Ui.slot(ctx, s.x, s.y, s.inventory != client.player.getInventory());
		ctx.draw();
		ctx.getMatrices().pop();
	}

	@Override
	protected void drawForeground(DrawContext ctx, int mouseX, int mouseY) { }

	/** A titled sub-panel. */
	protected void box(DrawContext ctx, float x, float y, float w, float h, Text title) {
		Ui.panel(ctx, x, y, w, h, 4, 0x700A1C2A, 0x702F8FC0);
		if (title != null) {
			Ui.gradient(ctx, x + 4, y + .5f, w - 5, 10, 0x603A9CC8, 0);
			Ui.text(ctx, title, x + 6, y + 2, Ui.CYAN, .8f);
		}
	}

	/** Item with "have/need" underneath; returns true while hovered. */
	protected void need(DrawContext ctx, ItemStack stack, int have, int need, float x, float y, float mx, float my) {
		boolean ok = have >= need || client.player.isCreative();
		Ui.rect(ctx, x, y, 17, 23, ok ? 0x30308050 : 0x38903828);
		ctx.draw();
		ctx.drawItemWithoutEntity(stack, (int) x, (int) y);
		Ui.centred(ctx, Math.min(have, 999) + "/" + need, x + 8.5f, y + 17.2f, ok ? Ui.GREEN : Ui.RED, .55f);
		if (mx >= x && my >= y && mx < x + 17 && my < y + 23) {
			List<Text> l = new ArrayList<>(getTooltipFromItem(client, stack));
			l.add(1, Text.literal(have + " / " + need).withColor(ok ? 0x6BFF9C : 0xFF6A55));
			hint(l);
		}
	}

	/** Vertical power gauge. */
	protected void power(DrawContext ctx, float x, float y, float w, float h, int stored, int capacity, float mx, float my) {
		int n = (int) (h / 4);
		float v = capacity == 0 ? 0 : stored / (float) capacity;
		for (int i = 0; i < n; i++) {
			boolean on = i < v * n;
			Ui.rect(ctx, x, y + h - (i + 1) * 4, w, 3, on ? Ui.mix(0xFF2F8FE0, 0xFF9FF4FF, i / (float) n) : 0x30406878);
		}
		if (mx >= x && my >= y && mx < x + w && my < y + h) hint(List.of(tr("energy"), Text.literal(String.format("%,d / %,d SE", stored, capacity)).withColor(0x8FE8FF)));
	}

	/** The screen of a machine without slots. */
	public static OwScreen<dev.orbitwright.screen.MachineScreenHandlers.Panel> panel(dev.orbitwright.screen.MachineScreenHandlers.Panel h, PlayerInventory inv, Text title) {
		return switch (h.machine) {
			case dev.orbitwright.block.entity.ScannerBlockEntity b -> new ScannerScreen(h, inv, title);
			case dev.orbitwright.block.entity.AnchorBlockEntity b -> new AnchorScreen(h, inv, title);
			case dev.orbitwright.block.entity.StabilizerBlockEntity b -> new StabilizerScreen(h, inv, title);
			case dev.orbitwright.block.entity.RobotDockBlockEntity b -> new DockScreen(h, inv, title);
			default -> new MonitorScreen(h, inv, title);
		};
	}
}
