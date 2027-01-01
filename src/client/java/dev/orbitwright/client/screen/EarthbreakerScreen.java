package dev.orbitwright.client.screen;

import dev.orbitwright.block.entity.EarthbreakerBlockEntity;
import dev.orbitwright.block.entity.EarthbreakerBlockEntity.Lack;
import dev.orbitwright.block.entity.EarthbreakerBlockEntity.State;
import dev.orbitwright.client.multiverse.Other;
import dev.orbitwright.multiverse.Earth;
import dev.orbitwright.registry.ModItems;
import dev.orbitwright.screen.MachineScreenHandlers;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

import java.util.Locale;

/** Choose an Earth, see what is missing, and press twice. */
public final class EarthbreakerScreen extends OwScreen<MachineScreenHandlers.Earthbreaker> {
	private static final int ROW = 30;
	private final EarthbreakerBlockEntity be;
	private float armed = -99;

	public EarthbreakerScreen(MachineScreenHandlers.Earthbreaker handler, PlayerInventory inv, Text title) {
		super(handler, inv, title, 316, 236);
		be = handler.machine;
	}

	private boolean ready() {
		return be.lack(be.target() != null && Other.gone(be.target())) == Lack.NONE && Other.known(be.target());
	}

	@Override
	protected void init() {
		super.init();
		button(178, 120, 118, 20, () -> be.state() == State.CHARGING ? tr("breaker.abort") : time() - armed < 4 ? tr("breaker.confirm") : tr("breaker.fire"), 0xFF6A40, () -> true, () -> be.state() == State.CHARGING || ready(), () -> {
			if (be.state() == State.CHARGING) press(EarthbreakerBlockEntity.ABORT);
			else if (time() - armed < 4) {
				armed = -99;
				press(EarthbreakerBlockEntity.FIRE);
			} else armed = time();
		});
	}

	private void test(DrawContext ctx, String key, boolean ok, float y) {
		Ui.rect(ctx, 139, y + 1, 5, 5, ok ? Ui.GREEN : Ui.RED);
		Ui.text(ctx, tr("breaker." + key), 148, y, ok ? Ui.PALE : Ui.GOLD, .75f);
	}

	@Override
	protected void draw(DrawContext ctx, float mx, float my, float delta) {
		box(ctx, 5, 19, 124, 212, tr("breaker.targets"));
		int n = 0;
		for (Earth e : Earth.ALL) {
			if (!e.alternate() || e == MonitorScreen.here()) continue;
			float y = 31 + n++ * ROW;
			boolean known = Other.known(e), gone = Other.gone(e), sel = e == be.target(), in = mx >= 8 && mx < 126 && my >= y && my < y + ROW - 2;
			Ui.panel(ctx, 8, y, 118, ROW - 2, 4, sel ? 0xB0702818 : in && known && !gone ? 0x90582418 : 0x50301814, sel ? 0xFFFF7A50 : 0x50B06040);
			if (!known) {
				Ui.text(ctx, tr("monitor.unknown"), 14, y + 10, Ui.DIM, .8f);
				continue;
			}
			if (!gone) MonitorScreen.globe(ctx, 22, y + 14, 10, e, time() * .5f);
			Ui.fit(ctx, e.title(), 36, y + 5, 87, gone ? Ui.RED : 0xFFFFFFFF, .8f);
			Ui.text(ctx, gone ? tr("monitor.state.gone") : Other.coming(e) != null ? tr("monitor.state.coming") : tr("monitor.state.apart"), 36, y + 16, gone ? Ui.RED : Other.coming(e) != null ? Ui.GOLD : Ui.DIM, .68f);
		}
		box(ctx, 133, 19, 178, 92, null);
		State s = be.state();
		float fill = be.stored() / (float) be.capacity(), t = be.time() + delta;
		if (s == State.IDLE) {
			Ui.text(ctx, tr("breaker.checks"), 139, 24, Ui.CYAN, .8f);
			test(ctx, "need_target", be.target() != null && !Other.gone(be.target()) && be.target() != MonitorScreen.here(), 37);
			test(ctx, "need_power", be.stored() >= be.capacity(), 48);
			test(ctx, "need_lens", be.getStack(0).isOf(ModItems.SINGULARITY_LENS), 59);
			test(ctx, "need_sky", be.open(), 70);
		} else {
			String big = s == State.CHARGING ? String.format(Locale.ROOT, "%.1f", Math.max(0, (EarthbreakerBlockEntity.COUNTDOWN - t) / 20)) : "";
			if (s == State.CHARGING) {
				Ui.arc(ctx, 222, 60, 27, 3, 0, 360 * MathHelper.clamp(t / EarthbreakerBlockEntity.COUNTDOWN, 0, 1), Ui.RED);
				Ui.centred(ctx, big, 222, 54, 0xFFFFFFFF, 1.7f);
			}
			Ui.centred(ctx, tr("breaker.state." + s.name().toLowerCase(Locale.ROOT)), 222, s == State.CHARGING ? 24 : 54, Ui.RED, 1);
		}
		Ui.text(ctx, tr("breaker.energy", Ui.number(be.stored()), Ui.number(be.capacity())), 139, 90, Ui.DIM, .72f);
		Ui.bar(ctx, 139, 99, 166, 7, fill, 40, fill >= 1 ? 0xFFFF7A50 : Ui.CYAN);
		box(ctx, 133, 114, 178, 32, null);
		box(ctx, 133, 148, 178, 83, null);
		if (mx >= 139 && mx < 305 && my >= 97 && my < 108) hint(java.util.List.of(Text.literal(String.format(Locale.ROOT, "%,d / %,d SE", be.stored(), be.capacity()))));
	}

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		int n = 0;
		for (Earth e : Earth.ALL) {
			if (!e.alternate() || e == MonitorScreen.here()) continue;
			if (button == 0 && be.state() == State.IDLE && over(mx, my, 8, 31 + n * ROW, 118, ROW - 2) && Other.known(e) && !Other.gone(e)) {
				press(EarthbreakerBlockEntity.TARGET + e.ordinal());
				click();
				return true;
			}
			n++;
		}
		return super.mouseClicked(mx, my, button);
	}
}
