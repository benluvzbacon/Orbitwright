package dev.orbitwright.client.screen;

import dev.orbitwright.client.suit.SuitRig;
import dev.orbitwright.jim.Jim;
import dev.orbitwright.net.JimOrderPayload;
import dev.orbitwright.net.JimPanelPayload;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

import java.util.ArrayList;
import java.util.List;

/** What JIM shows when the earpiece is touched: every stored suit as a hologram, with the button that calls it. */
public final class JimScreen extends Screen {
	private static final int CARD = 78, GAP = 6, H = 196, SHOWN = 4;
	private final JimPanelPayload state;
	private final List<JimPanelPayload.Entry> suits;
	private final List<SuitRig> rigs = new ArrayList<>();
	private final long opened = System.nanoTime();
	private int left, top, first, w;

	private JimScreen(JimPanelPayload state) {
		super(tr("title"));
		this.state = state;
		suits = state.bays().stream().filter(e -> e.suit() >= 0 && e.suit() < SuitType.values().length).toList();
		for (JimPanelPayload.Entry e : suits) {
			SuitRig r = SuitRig.stand(SuitType.values()[e.suit()]);
			for (SuitSlot s : SuitSlot.VALUES) if ((e.mask() >> s.ordinal() & 1) == 0) r.type[s.ordinal()] = null;
			rigs.add(r);
		}
	}

	public static void open(JimPanelPayload state) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.player != null && (mc.currentScreen == null || mc.currentScreen instanceof JimScreen)) mc.setScreen(new JimScreen(state));
	}

	private static net.minecraft.text.MutableText tr(String key, Object... args) {
		return Text.translatable("screen.orbitwright.jim." + key, args);
	}

	private float time() {
		return (System.nanoTime() - opened) / 1e9f;
	}

	private void order(int suit) {
		ClientPlayNetworking.send(new JimOrderPayload(suit));
		close();
	}

	@Override
	protected void init() {
		int n = MathHelper.clamp(suits.size(), 3, SHOWN);
		w = n * CARD + (n - 1) * GAP + 24;
		left = (width - w) / 2;
		top = (height - H) / 2;
		first = MathHelper.clamp(first, 0, Math.max(0, suits.size() - SHOWN));
		for (int i = 0; i < Math.min(SHOWN, suits.size()); i++) {
			int at = i;
			addDrawableChild(new OwButton(left + 12 + i * (CARD + GAP) + 4, top + 140, CARD - 8, 14, () -> tr("call"), Ui.CYAN, () -> true, () -> state.worn() < 0, () -> order(suits.get(first + at).suit())));
		}
		if (suits.size() > SHOWN) {
			addDrawableChild(new OwButton(left + 1, top + 78, 10, 22, () -> Text.literal("<"), Ui.CYAN, () -> first > 0, () -> true, () -> first--));
			addDrawableChild(new OwButton(left + w - 11, top + 78, 10, 22, () -> Text.literal(">"), Ui.CYAN, () -> first < suits.size() - SHOWN, () -> true, () -> first++));
		}
		int half = (w - 24 - GAP) / 2;
		addDrawableChild(new OwButton(left + 12, top + 162, half, 16, () -> tr("back"), Ui.GOLD, () -> true, () -> state.worn() >= 0 || suits.stream().anyMatch(e -> e.standing() && e.distance() >= 0 && e.distance() < 96), () -> order(-1)));
		addDrawableChild(new OwButton(left + 12 + half + GAP, top + 162, half, 16, () -> tr("orbit"), Ui.GOLD, () -> true, () -> state.orbit() && state.worn() < 0, () -> order(SuitType.MK_44.ordinal())));
	}

	@Override
	public boolean mouseScrolled(double x, double y, double dx, double dy) {
		first = MathHelper.clamp(first - (int) Math.signum(dy), 0, Math.max(0, suits.size() - SHOWN));
		return true;
	}

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		for (net.minecraft.client.gui.Element e : children()) if (e instanceof OwButton b) b.update();
		super.render(ctx, mouseX, mouseY, delta);
	}

	@Override
	public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
		super.renderBackground(ctx, mouseX, mouseY, delta);
		float t = time(), open = MathHelper.clamp(t * 4, 0, 1);
		ctx.getMatrices().push();
		ctx.getMatrices().translate(left, top, 0);
		Ui.panel(ctx, 0, 0, w, H, 9, 0xE8060E18, 0xFF2F8FC0);
		for (int i = 10; i < w - 4; i += 12) Ui.rect(ctx, i, 17, .4f, H - 20, 0x0C5FD8FF);
		Ui.gradient(ctx, 9, 1, w - 10, 14, 0x90246E96, 0x10246E96);
		Ui.line(ctx, 1, 15.5f, w * open, 15.5f, .6f, Ui.CYAN);
		Ui.text(ctx, title, 23, 4, Ui.PALE, 1);
		for (int i = 0; i < 3; i++) Ui.arc(ctx, 13, 8, 2.4f + i * 1.7f, .7f, t * (70 - i * 55) % 360, t * (70 - i * 55) % 360 + 210 - i * 40, Ui.fade(Ui.CYAN, 1 - i * .25f));
		float voice = 0;
		for (int i = 0; i < 26; i++) {                                         // a voice print that settles after the greeting
			voice = (1.2f + 4.2f * Math.abs(MathHelper.sin(i * 1.7f + t * 9)) * (float) Math.exp(-t * .7f) + MathHelper.sin(t * 2 + i * .5f) * .5f);
			Ui.rect(ctx, w - 70 + i * 2.4f, 8.2f - voice / 2, 1.2f, voice, Ui.fade(Ui.CYAN, .75f));
		}
		if (suits.isEmpty()) Ui.wrap(ctx, tr("none"), 24, 70, w - 48, Ui.DIM, 1);
		for (int i = 0; i < Math.min(SHOWN, suits.size()); i++) {
			float in = MathHelper.clamp(t * 4 - i * .5f, 0, 1);
			if (in > 0) card(ctx, first + i, 12 + i * (CARD + GAP), in, t, mouseX - left, mouseY - top);
		}
		Text foot = state.worn() >= 0 ? tr("wearing", SuitType.values()[state.worn()].title()) : tr("hint");
		Ui.centred(ctx, foot, w / 2f, 184, Ui.DIM, .8f);
		ctx.draw();
		ctx.getMatrices().pop();
	}

	private void card(DrawContext ctx, int index, float x, float in, float t, float mx, float my) {
		JimPanelPayload.Entry e = suits.get(index);
		SuitType type = SuitType.values()[e.suit()];
		boolean over = mx >= x && mx < x + CARD && my >= 21 && my < 157;
		Ui.panel(ctx, x, 21, CARD, 136, 5, over ? 0x90103048 : 0x700A1C2A, over ? Ui.CYAN : 0x702F8FC0);
		Ui.gradient(ctx, x + 5, 21.5f, CARD - 6, 11, 0x603A9CC8, 0);
		Text name = e.name().isEmpty() ? type.title() : Text.literal(e.name());
		Ui.fit(ctx, name, x + 6, 23.5f, CARD - 12, Ui.PALE, .9f);
		Ui.arc(ctx, x + CARD / 2f, 104, 17, .8f, t * 40, t * 40 + 200, 0x905FD8FF);
		Ui.arc(ctx, x + CARD / 2f, 104, 13, .6f, -t * 60, -t * 60 + 120, 0x605FD8FF);
		SuitRig rig = rigs.get(index);
		rig.power = 1;
		float yaw = 200 + MathHelper.sin(t * .7f + index) * 24 + (over ? t * 40 % 360 : 0);
		if (in < 1) Ui.model(ctx, null, rig, x + CARD / 2f, 104, 31, yaw, in * .5f, 0x58D0FF);
		else Ui.model(ctx, rig, null, x + CARD / 2f, 104, 31, yaw, 0, 0);
		stat(ctx, x + 6, 112, tr("charge"), e.charge(), e.charge() < 20 ? Ui.RED : Ui.CYAN);
		stat(ctx, x + 6, 121, tr("condition"), e.integrity(), e.integrity() < 40 ? Ui.RED : Ui.GREEN);
		int parts = Integer.bitCount(e.mask());
		if (e.standing()) Ui.fit(ctx, tr("standing"), x + 6, 33, CARD - 12, Ui.GOLD, .7f);
		Text where = parts < 6 ? tr("parts", parts) : e.distance() < 0 ? Jim.place(e.dimension()) : e.distance() < 4 ? tr("here") : tr("away", e.distance());
		Ui.fit(ctx, where, x + 6, 130.5f, CARD - 12, parts < 6 ? Ui.GOLD : Ui.DIM, .75f);
	}

	private static void stat(DrawContext ctx, float x, float y, Text label, int percent, int color) {
		Ui.text(ctx, label, x, y, Ui.DIM, .6f);
		Ui.right(ctx, Text.literal(percent + "%"), x + CARD - 12, y, color, .6f);
		Ui.bar(ctx, x, y + 5.5f, CARD - 12, 1.8f, percent / 100f, 12, color);
	}

	@Override
	public boolean shouldPause() {
		return false;
	}
}
