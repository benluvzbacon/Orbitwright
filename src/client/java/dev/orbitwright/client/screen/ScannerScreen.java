package dev.orbitwright.client.screen;

import dev.orbitwright.block.entity.ScannerBlockEntity;
import dev.orbitwright.client.multiverse.Other;
import dev.orbitwright.multiverse.Earth;
import dev.orbitwright.multiverse.Incursion;
import dev.orbitwright.screen.MachineScreenHandlers;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

/** Scan, choose a target, open the gate. */
public final class ScannerScreen extends OwScreen<MachineScreenHandlers.Panel> {
	private static final int ROW = 24;
	private final ScannerBlockEntity be;

	public ScannerScreen(MachineScreenHandlers.Panel handler, PlayerInventory inv, Text title) {
		super(handler, inv, title, 306, 184);
		be = (ScannerBlockEntity) handler.machine;
	}

	@Override
	protected void init() {
		super.init();
		button(9, 162, 66, 16, () -> tr("scanner.scan"), 0x5FD8FF, () -> true, () -> be.scan(0) <= 0 && be.stored() >= ScannerBlockEntity.SCAN_DRAW * ScannerBlockEntity.SCAN_TIME, () -> press(ScannerBlockEntity.SCAN));
		button(79, 162, 66, 16, () -> tr(be.gate() ? "scanner.gate_close" : "scanner.gate_open"), 0xFFC860, () -> true, () -> be.gate() || be.target() != null && !Other.gone(be.target()) && be.target() != MonitorScreen.here() && be.stored() >= ScannerBlockEntity.GATE_COST, () -> press(ScannerBlockEntity.GATE));
	}

	@Override
	protected void draw(DrawContext ctx, float mx, float my, float delta) {
		box(ctx, 5, 19, 144, 139, tr("scanner.view"));
		float cx = 77, cy = 84, scan = be.scan(delta);
		for (int i = 1; i <= 3; i++) Ui.arc(ctx, cx, cy, i * 17, .5f, 0, 360, 0x405FD8FF);
		Ui.line(ctx, cx - 56, cy, cx + 56, cy, .5f, 0x305FD8FF);
		Ui.line(ctx, cx, cy - 54, cx, cy + 54, .5f, 0x305FD8FF);
		Earth t = be.target();
		if (scan > 0) {
			float a = scan * 1440;
			for (int i = 0; i < 9; i++) Ui.arc(ctx, cx, cy, 51 - i * 5.5f, 1.4f, a - i * 7, a - i * 7 + 46 - i * 3, Ui.fade(Ui.CYAN, .9f - i * .09f));
			Ui.centred(ctx, Text.literal(MathHelper.floor(scan * 100) + "%"), cx, cy - 4, 0xFFFFFFFF, 1.1f);
			Ui.centred(ctx, tr("scanner.scanning"), cx, 142, Ui.CYAN, .8f);
		} else if (t != null) {
			if (!Other.gone(t)) MonitorScreen.globe(ctx, cx, cy, 31, t, time() * .35f);
			Ui.arc(ctx, cx, cy, 38, 1, time() * 25, time() * 25 + 70, MonitorScreen.RISK[MonitorScreen.risk(t)]);
			Ui.arc(ctx, cx, cy, 38, 1, time() * 25 + 180, time() * 25 + 250, MonitorScreen.RISK[MonitorScreen.risk(t)]);
			Ui.centred(ctx, t.title(), cx, 132, 0xFFFFFFFF, .85f);
			Ui.centred(ctx, Other.gone(t) ? tr("monitor.state.gone") : MonitorScreen.km(MonitorScreen.distance(t)), cx, 142, Ui.DIM, .8f);
		} else Ui.centred(ctx, tr("scanner.nothing"), cx, 142, Ui.DIM, .8f);
		box(ctx, 153, 19, 136, 160, tr("scanner.found"));
		int n = 0;
		for (Earth e : Earth.ALL) {
			if (e == MonitorScreen.here()) continue;
			float y = 31 + n++ * ROW;
			boolean known = Other.known(e), gone = Other.gone(e), sel = e == t, in = mx >= 156 && mx < 286 && my >= y && my < y + ROW - 2;
			Ui.panel(ctx, 156, y, 130, ROW - 2, 4, sel ? 0xB01C5A7C : in && known && !gone ? 0x90184258 : 0x50123040, sel ? Ui.CYAN : 0x503A8AB0);
			if (!known) {
				Ui.text(ctx, tr("monitor.unknown"), 162, y + 7, Ui.DIM, .8f);
				continue;
			}
			if (!gone) MonitorScreen.globe(ctx, 168, y + 11, 8, e, time() * .5f);
			Ui.fit(ctx, e.title(), 180, y + 3, 102, gone ? Ui.RED : 0xFFFFFFFF, .8f);
			int r = MonitorScreen.risk(e);
			Incursion i = Other.coming(e);
			Ui.text(ctx, gone ? tr("monitor.state.gone") : i != null ? i.phase().title() : tr("monitor.risk." + r), 180, y + 12.5f, gone ? Ui.RED : MonitorScreen.RISK[r], .65f);
			if (!gone) Ui.right(ctx, MonitorScreen.km(MonitorScreen.distance(e)), 283, y + 12.5f, Ui.DIM, .62f);
		}
		power(ctx, 293, 21, 7, 156, be.stored(), be.capacity(), mx, my);
	}

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		int n = 0;
		for (Earth e : Earth.ALL) {
			if (e == MonitorScreen.here()) continue;
			if (button == 0 && over(mx, my, 156, 31 + n * ROW, 130, ROW - 2) && Other.known(e) && !Other.gone(e) && !be.gate()) {
				press(ScannerBlockEntity.TARGET + e.ordinal());
				click();
				return true;
			}
			n++;
		}
		return super.mouseClicked(mx, my, button);
	}
}
