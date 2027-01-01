package dev.orbitwright.client.screen;

import dev.orbitwright.block.entity.MachineBlockEntity;
import dev.orbitwright.block.entity.MonitorBlockEntity;
import dev.orbitwright.client.multiverse.Other;
import dev.orbitwright.client.render.Globes;
import dev.orbitwright.multiverse.Earth;
import dev.orbitwright.multiverse.Incursion;
import dev.orbitwright.screen.MachineScreenHandlers;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

import java.util.Locale;

/** A chart of the known Earths around this one; whatever is chosen on it is explained on the right. */
public final class MonitorScreen extends OwScreen<MachineScreenHandlers.Panel> {
	private static final float CX = 103, CY = 112;
	private Earth chosen;

	public MonitorScreen(MachineScreenHandlers.Panel handler, PlayerInventory inv, Text title) {
		super(handler, inv, title, 366, 234);
	}

	static Earth here() {
		net.minecraft.client.world.ClientWorld w = net.minecraft.client.MinecraftClient.getInstance().world;
		Earth e = w == null ? null : Earth.of(w.getRegistryKey());
		return e == null ? Earth.HOME : e;
	}

	static long now() {
		net.minecraft.client.world.ClientWorld w = net.minecraft.client.MinecraftClient.getInstance().world;
		return w == null ? 0 : w.getTime();
	}

	static double distance(Earth e) {
		Incursion i = Other.coming(e);
		return i != null ? i.distance() : e.distanceAt(now());
	}

	static Text km(double d) {
		return d >= 1e6 ? tr("monitor.mkm", String.format(Locale.ROOT, "%,.1f", d / 1e6)) : tr("monitor.km", String.format(Locale.ROOT, "%,.0f", d));
	}

	/** 0 calm, 1 drifting closer than usual, 2 on its way, 3 critical. */
	static int risk(Earth e) {
		Incursion i = Other.coming(e);
		return i != null && i.running() ? i.phase().ordinal() >= 3 ? 3 : 2 : e.distanceAt(now()) < e.distance * 0.98e6 ? 1 : 0;
	}

	static final int[] RISK = {Ui.GREEN, Ui.GOLD, 0xFFFF9A40, Ui.RED};

	private float[] place(Earth e, float delta) {
		Earth here = here();
		if (e == here) return new float[]{CX, CY, 13};
		float a = e.ordinal() * 1.53f + time() * .03f + .4f;
		float far = MathHelper.clamp((float) (Math.log10(Math.max(6.6e3, distance(e))) - 3.8) / (float) (Math.log10(1.6e9) - 3.8), 0, 1);
		return new float[]{CX + MathHelper.cos(a) * (20 + 64 * far), CY + MathHelper.sin(a) * (20 + 62 * far), 7.5f};
	}

	private boolean shown(Earth e) {
		return e == here() || Other.known(e);
	}

	static void globe(DrawContext ctx, float x, float y, float r, Earth e, float turn) {
		ctx.draw();
		ctx.getMatrices().push();
		ctx.getMatrices().translate(x, y, 60);
		ctx.getMatrices().scale(1, -1, 1);
		Globes.draw(ctx.getVertexConsumers(), ctx.getMatrices().peek().getPositionMatrix(), 0, 0, 0, r, e, turn, 1, .75f);
		ctx.getMatrices().pop();
		ctx.draw();
	}

	@Override
	protected void draw(DrawContext ctx, float mx, float my, float delta) {
		MachineBlockEntity be = handler.machine;
		box(ctx, 5, 19, 196, 210, tr("monitor.chart"));
		box(ctx, 205, 19, 156, 128, null);
		box(ctx, 205, 150, 156, 79, tr("monitor.log"));
		if (!(be instanceof MonitorBlockEntity m) || !m.powered()) {
			Ui.centred(ctx, tr("monitor.no_power"), CX, CY, Ui.RED, 1);
			return;
		}
		Earth here = here(), lit = null;
		for (int i = 1; i <= 4; i++) Ui.arc(ctx, CX, CY, 20 + i * 15.5f, .5f, 0, 360, 0x305FD8FF);
		for (int i = 0; i < 12; i++) Ui.line(ctx, CX + MathHelper.cos(i * .5236f) * 78, CY + MathHelper.sin(i * .5236f) * 78, CX + MathHelper.cos(i * .5236f) * 82, CY + MathHelper.sin(i * .5236f) * 82, .6f, 0x505FD8FF);
		Ui.arc(ctx, CX, CY, 82, .8f, time() * 40 % 360, time() * 40 % 360 + 40, 0xA05FD8FF);
		for (Earth e : Earth.ALL) {
			float[] p = place(e, delta);
			if (mx > p[0] - p[2] - 3 && mx < p[0] + p[2] + 3 && my > p[1] - p[2] - 3 && my < p[1] + p[2] + 3) lit = e;
			if (e == here) continue;
			if (!shown(e)) {
				Ui.centred(ctx, "?", p[0], p[1] - 4, 0x805B8FA8, 1);
				continue;
			}
			Incursion i = Other.coming(e);
			int c = Other.gone(e) ? 0x80806060 : RISK[risk(e)];
			if (i != null) for (int k = 0; k < 9; k++) {                       // it is on its way
				float u = (k / 9f + time() * .12f) % 1, x = MathHelper.lerp(u, p[0], CX), y = MathHelper.lerp(u, p[1], CY);
				Ui.rect(ctx, x - .8f, y - .8f, 1.6f, 1.6f, Ui.fade(c, .9f));
			}
			if (!Other.gone(e)) Ui.arc(ctx, p[0], p[1], p[2] + 3, .8f, 0, 360, Ui.fade(c, e == chosen ? 1 : .6f));
			Ui.centred(ctx, e.designation, p[0], p[1] + p[2] + 4, c, .65f);
			if (Other.gone(e)) {
				Ui.line(ctx, p[0] - 5, p[1] - 5, p[0] + 5, p[1] + 5, 1, c);
				Ui.line(ctx, p[0] + 5, p[1] - 5, p[0] - 5, p[1] + 5, 1, c);
			}
		}
		Ui.centred(ctx, here.designation, CX, CY + 17, Ui.PALE, .7f);
		for (Earth e : Earth.ALL) if (shown(e) && !Other.gone(e)) {
			float[] p = place(e, delta);
			globe(ctx, p[0], p[1], p[2], e, time() * .5f);
		}
		ctx.getMatrices().push();
		ctx.getMatrices().translate(0, 0, 90);
		if (lit != null) hint(java.util.List.of(shown(lit) ? lit.title() : tr("monitor.unknown")));
		if (chosen == null || !shown(chosen)) {
			Incursion i = Other.here();
			chosen = i != null && shown(i.target) ? i.target : here;
		}
		details(ctx, chosen, here);
		int y = 163, n = 0;
		for (NbtCompound l : Other.log()) {
			if (n++ >= 6) break;
			Earth t = Earth.byKey(l.getString("target"));
			if (t == null) continue;
			String what = l.getString("what");
			Ui.text(ctx, tr("monitor.day", l.getLong("time") / 24000 + 1), 211, y, Ui.DIM, .65f);
			Ui.fit(ctx, Text.literal(t.designation + "  ").append(Text.translatable("incursion.orbitwright.outcome." + what)), 243, y, 114, what.equals("collapse") || what.equals("severed") ? Ui.GOLD : Ui.GREEN, .7f);
			y += 10;
		}
		if (n == 0) Ui.text(ctx, tr("monitor.log_empty"), 211, 165, Ui.DIM, .7f);
		ctx.getMatrices().pop();
	}

	private void line(DrawContext ctx, String key, Text value, float y, int c) {
		Ui.text(ctx, tr("monitor." + key), 211, y, Ui.DIM, .7f);
		MutableText v = value.copy();
		float w = 92;
		Ui.fit(ctx, v, 356 - Math.min(w, Ui.font().getWidth(v) * .78f), y - .5f, w, c, .78f);
	}

	private void details(DrawContext ctx, Earth e, Earth here) {
		Ui.gradient(ctx, 209, 19.5f, 151, 12, 0x603A9CC8, 0);
		Ui.fit(ctx, e.title(), 211, 22, 145, 0xFFFFFFFF, .95f);
		// an Earth is part of an event as the one that comes or as the one it comes to
		Incursion i = Other.coming(e) != null ? Other.coming(e) : Other.at(e);
		boolean gone = Other.gone(e);
		line(ctx, "state", gone ? tr("monitor.state.gone") : e == here ? tr("monitor.state.here") : i == null ? tr("monitor.state.apart") : i.affected == e ? tr("monitor.state.affected") : tr("monitor.state.coming"), 36, gone ? Ui.RED : i != null ? Ui.GOLD : Ui.GREEN);
		if (e != here && !gone) line(ctx, "distance", km(distance(e)), 46, Ui.PALE);
		if (!gone) line(ctx, "risk", tr("monitor.risk." + risk(e)), 56, RISK[risk(e)]);
		if (i == null) {
			line(ctx, "checks", tr("monitor.chance", String.format(Locale.ROOT, "%.4s", Other.probability), String.format(Locale.ROOT, "%.4s", Other.interval)), 66, Ui.PALE);
			line(ctx, "anchors", Text.literal(String.valueOf(Other.anchors())), 76, Ui.PALE);
			return;
		}
		int st = Math.round(i.stability()), left = (i.running() ? i.left() : i.outcome().ticks - i.outcomeTicks()) / 20;
		line(ctx, "incursion", i.running() ? Text.literal(i.phase().number() + "/5 ").append(i.phase().title()) : i.outcome().title(), 66, Ui.GOLD);
		line(ctx, "progress", Text.literal(Math.round(i.progress() * 100) + " %"), 76, Ui.PALE);
		Ui.bar(ctx, 211, 85, 145, 4, i.progress(), 30, 0xFFFF9A40);
		line(ctx, "stability", Text.literal(st + " %"), 92, st >= Other.holds ? Ui.GREEN : Ui.RED);
		Ui.bar(ctx, 211, 101, 145, 4, st / 100f, 30, st >= Other.holds ? Ui.GREEN : Ui.RED);
		Ui.rect(ctx, 211 + 145 * (float) Other.holds / 100, 99.5f, .8f, 7, 0xFFFFFFFF);
		line(ctx, "left", Text.literal(String.format(Locale.ROOT, "%d:%02d", left / 60, left % 60)), 109, Ui.PALE);
		line(ctx, "label.hold", tr("monitor.hold", Math.round(Other.hold(i.affected) * 100), Other.anchors()), 119, Ui.PALE);
		MutableText o = Text.empty();
		for (String s : i.options()) o.append(o.getSiblings().isEmpty() ? "" : ", ").append(Text.translatable("incursion.orbitwright.option." + s));
		Ui.wrap(ctx, tr("monitor.options", o), 211, 129, 146, Ui.CYAN, .62f);
	}

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		for (Earth e : Earth.ALL) {
			float[] p = place(e, 0);
			if (button == 0 && shown(e) && over(mx, my, p[0] - p[2] - 3, p[1] - p[2] - 3, p[2] * 2 + 6, p[2] * 2 + 6)) {
				chosen = e;
				click();
				return true;
			}
		}
		return super.mouseClicked(mx, my, button);
	}
}
