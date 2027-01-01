package dev.orbitwright.client.hud;

import dev.orbitwright.client.multiverse.Other;
import dev.orbitwright.client.screen.Ui;
import dev.orbitwright.config.OwConfig;
import dev.orbitwright.multiverse.Incursion;
import dev.orbitwright.multiverse.Outcome;
import dev.orbitwright.multiverse.Phase;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

/** How stable reality is, which Earth is coming and how long is left. In the first phase nobody knows anything yet. */
public final class IncursionHud {
	private static float shown;

	public static void tick() {
		Incursion i = Other.here();
		MinecraftClient mc = MinecraftClient.getInstance();
		boolean on = i != null && mc.world != null && dev.orbitwright.multiverse.Earth.of(mc.world.getRegistryKey()) != null && (i.phase() != Phase.ANOMALIES || !i.running()) && !(i.outcome() == Outcome.COLLAPSE && i.outcomeTicks() > Outcome.WHITE && !dev.orbitwright.client.space.OtherEarths.outside());
		shown = MathHelper.clamp(shown + (on ? .06f : -.06f), 0, 1);
	}

	static boolean visible() {
		return shown > .01f;
	}

	public static void render(DrawContext ctx, float delta) {
		MinecraftClient mc = MinecraftClient.getInstance();
		int w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight();
		float white = Other.white(delta);
		if (white > 0) ctx.fill(0, 0, w, h, (int) (255 * white) << 24 | 0xFFFBF4);
		Incursion i = Other.here();
		if (shown <= 0 || i == null || mc.options.hudHidden || !OwConfig.get().hud.visible || mc.getDebugHud().shouldShowDebugHud()) return;
		float a = shown * (1 - white), time = (mc.world == null ? 0 : mc.world.getTime() % 24000) + delta, st = i.stability() / 100;
		escape(ctx, i, a, w, h);
		boolean bad = st < OwConfig.get().incursions.holdsAt / 100 && st < Other.holds / 100, worse = i.phase().ordinal() >= Phase.CRITICAL.ordinal();
		int c = i.outcome() == Outcome.PREVENTED || i.outcome() == Outcome.STABILIZED ? Ui.GREEN : worse ? Ui.RED : bad ? Ui.GOLD : Ui.CYAN;
		float beat = worse && i.running() ? .7f + .3f * MathHelper.sin(time * .35f) : 1;
		float pw = 128, ph = 43, x = w - pw - 6, y = MathHelper.clamp(h / 2f - 102, 12, 26) - 14 * (1 - shown);       // in low windows clear of the altimeter below it
		// the picture tears when reality does
		if (i.running() && worse && Math.floorMod((int) time, 47) < 3) x += 3 * MathHelper.sin(time * 9);
		Ui.panel(ctx, x, y, pw, ph, 5, Ui.alpha(0x060D16, .62f * a), Ui.alpha(c & 0xFFFFFF, .8f * a * beat));
		Ui.text(ctx, i.running() ? i.phase().title() : i.outcome().title(), x + 6, y + 5, Ui.alpha(c & 0xFFFFFF, a * beat), .8f);
		Ui.right(ctx, Text.literal(i.target.designation), x + pw - 6, y + 5, Ui.alpha(0xCFF4FF, a), .8f);
		Ui.text(ctx, Text.translatable("hud.orbitwright.stability"), x + 6, y + 16, Ui.alpha(0x8FB4C8, a), .6f);
		Ui.right(ctx, Text.literal(Math.round(i.stability()) + " %"), x + pw - 6, y + 15.5f, Ui.alpha(c & 0xFFFFFF, a), .7f);
		Ui.bar(ctx, x + 6, y + 23, pw - 12, 5, st, 22, Ui.alpha(c & 0xFFFFFF, a));
		float hold = (float) Other.holds / 100;                              // above this mark it holds by itself
		Ui.rect(ctx, x + 6 + (pw - 12) * hold - .5f, y + 21.5f, 1, 8, Ui.alpha(0xFFFFFF, .8f * a));
		int left = (i.running() ? i.left() : i.outcome().ticks - i.outcomeTicks()) / 20;
		Ui.text(ctx, Text.translatable(i.running() ? "hud.orbitwright.next_phase" : "hud.orbitwright.over_in", left / 60, String.format(java.util.Locale.ROOT, "%02d", left % 60)), x + 6, y + 33, Ui.alpha(0x8FB4C8, a), .6f);
		Ui.right(ctx, Text.literal(i.phase().number() + " / 5"), x + pw - 6, y + 33, Ui.alpha(0x8FB4C8, a), .6f);
	}

	/** There is one way out while two Earths meet: up. */
	private static void escape(DrawContext ctx, Incursion i, float a, int w, int h) {
		MinecraftClient mc = MinecraftClient.getInstance();
		boolean late = i.outcome() == Outcome.COLLAPSE;
		if (mc.player == null || mc.world == null || !dev.orbitwright.multiverse.Homes.is(mc.world) || !late && !(i.running() && i.phase() == Phase.FINAL && i.phaseProgress() > .5f) || late && i.outcomeTicks() > Outcome.TOUCH + 120) return;
		int up = (int) Math.ceil(OwConfig.spaceAltitude() - mc.player.getY());
		float beat = .7f + .3f * MathHelper.sin((mc.world.getTime() % 24000) * .3f);
		int c = up > 0 ? Ui.RED : Ui.GREEN;
		Text t = up > 0 ? Text.translatable("hud.orbitwright.escape", up) : Text.translatable(late && i.outcomeTicks() > Outcome.TOUCH ? "hud.orbitwright.escaped" : "hud.orbitwright.clear");
		float half = mc.textRenderer.getWidth(t) * .45f + 12, y = h * .345f;
		Ui.panel(ctx, w / 2f - half, y - 5, half * 2, 17, 5, Ui.alpha(0x060D16, .6f * a), Ui.alpha(c & 0xFFFFFF, .8f * a * (up > 0 ? beat : 1)));
		Ui.centred(ctx, t, w / 2f, y, Ui.alpha(c & 0xFFFFFF, a), .9f);
	}

	private IncursionHud() {}
}
