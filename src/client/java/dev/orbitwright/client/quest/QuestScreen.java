package dev.orbitwright.client.quest;

import dev.orbitwright.client.control.OwKeys;
import dev.orbitwright.client.screen.OwButton;
import dev.orbitwright.client.screen.Ui;
import dev.orbitwright.net.QuestPayload;
import dev.orbitwright.quest.QuestLog;
import dev.orbitwright.quest.Quests;
import dev.orbitwright.registry.ModItems;
import dev.orbitwright.registry.ModSounds;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Objects;

/** The quest book: chapters on the left, a map of quests in the middle, and on the right what the chosen one asks for or how an item is made. */
public final class QuestScreen extends Screen {
	private static final float STEP = 46;
	private static final int HEAD = 20, TEXT = 0xFFB4D0DC, GREY = 0xFF6C8796;
	/** Where the reader left off. */
	private static String chapter = "", chosen = "";
	private static boolean guide;

	private record Hot(float x, float y, float w, float h, ItemStack stack) {
		boolean at(double mx, double my) {
			return mx >= x && my >= y && mx < x + w && my < y + h;
		}
	}

	private final List<Hot> hot = new ArrayList<>();
	private final Deque<Item> looked = new ArrayDeque<>();
	private final long opened = System.nanoTime();
	private List<HowTo> ways = List.of();
	private int page;
	private int left, top, w, h, side, det;
	private boolean narrow;
	private float camX, camY, zoom = 1, goalX, goalY, goalZoom = 1, scroll, scrollMax, list, listMax;
	private boolean pressed, dragged;
	private long last;

	public QuestScreen() {
		super(tr("title"));
	}

	public static void open() {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.player == null) return;
		mc.setScreen(new QuestScreen());
		play(SoundEvents.ITEM_BOOK_PAGE_TURN, 1f);
	}

	/** Opens the book at a certain quest. */
	public static void show(@Nullable String quest) {
		Quests.Quest q = quest == null ? null : Quests.get(quest);
		if (q != null) {
			chapter = q.chapter();
			chosen = q.id();
			guide = false;
		}
		open();
	}

	/** Whether the book can say where this item comes from. */
	public static boolean explains(Item item) {
		return !HowTo.of(item).isEmpty() || HowTo.found(item) != null;
	}

	/** Where on the screen a quest is drawn. */
	public double[] place(String quest) {
		Quests.Quest q = Objects.requireNonNull(Quests.get(quest));
		return new double[]{sx(q), sy(q)};
	}

	public float zoom() {
		return zoom;
	}

	public String shown() {
		return chosen;
	}

	public void choose(String quest) {
		looked.clear();
		chosen = quest;
	}

	public void lookUp(Item item) {
		look(item);
	}

	public void guide() {
		turn(null);
	}

	/** Forgets where the reader left off. */
	static void forget() {
		chapter = "";
		chosen = "";
		guide = false;
	}

	private static void play(SoundEvent s, float pitch) {
		MinecraftClient.getInstance().getSoundManager().play(PositionedSoundInstance.master(s, pitch));
	}

	private static MutableText tr(String key, Object... args) {
		return Text.translatable("screen.orbitwright.quests." + key, args);
	}

	private QuestLog log() {
		return QuestLog.of(Objects.requireNonNull(client.player));
	}

	private Quests.Chapter chapter() {
		for (Quests.Chapter c : Quests.CHAPTERS) if (c.id().equals(chapter)) return c;
		return Quests.CHAPTERS.getFirst();
	}

	@Nullable
	private Quests.Quest quest() {
		return guide ? null : Quests.get(chosen);
	}

	// ------------------------------------------------------------------ layout

	@Override
	protected void init() {
		if (chapter.isEmpty()) {                                              // first look: where the player stands
			Quests.Quest next = log().next();
			chapter = next == null ? Quests.CHAPTERS.getFirst().id() : next.chapter();
			chosen = next == null ? "" : next.id();
		}
		w = Math.min(width - 12, 600);
		h = Math.min(height - 12, 330);
		left = (width - w) / 2;
		top = (height - h) / 2;
		narrow = w < 390;
		side = narrow ? 24 : w < 470 ? 92 : 118;
		det = narrow ? w - side : MathHelper.clamp((int) (w * .35f), 150, 204);
		int x = left + w - det + 7, y = top + h - 21, half = (det - 14 - 5) / 2;
		addDrawableChild(new OwButton(x, y, det - 14 - 5 - 56, 15, () -> tr(state() == 1 ? "got_it" : state() == 2 ? "claim" : "claimed"), state() == 1 ? Ui.CYAN : Ui.GOLD, () -> looked.isEmpty() && state() > 0, () -> state() < 3, this::act));
		addDrawableChild(new OwButton(x + det - 14 - 56, y, 56, 15, () -> tr(quest() != null && log().pinned().equals(chosen) ? "unpin" : "pin"), Ui.GREEN, () -> looked.isEmpty() && quest() != null && !log().done(quest()), () -> true, () -> send(QuestPayload.PIN, chosen)));
		addDrawableChild(new OwButton(x, y, half, 15, () -> tr("back"), Ui.CYAN, () -> !looked.isEmpty(), () -> true, this::back));
		addDrawableChild(new OwButton(x + half + 5, y, 16, 15, () -> Text.literal("<"), Ui.CYAN, () -> !looked.isEmpty() && ways.size() > 1, () -> true, () -> page = Math.floorMod(page - 1, ways.size())));
		addDrawableChild(new OwButton(x + det - 14 - 16, y, 16, 15, () -> Text.literal(">"), Ui.CYAN, () -> !looked.isEmpty() && ways.size() > 1, () -> true, () -> page = Math.floorMod(page + 1, ways.size())));
		addDrawableChild(new OwButton(left + w - 118, top + 3, 98, 14, () -> tr("claim_all", waiting()), Ui.GOLD, () -> waiting() > 0, () -> true, () -> send(QuestPayload.CLAIM_ALL, "")));
		addDrawableChild(new OwButton(left + w - 17, top + 3, 14, 14, () -> Text.literal("×"), Ui.CYAN, () -> true, () -> true, this::close));
		if (narrow) addDrawableChild(new OwButton(left + w - det + 3, top + HEAD + 3, 16, 14, () -> Text.literal("<"), Ui.CYAN, () -> looked.isEmpty() && quest() != null, () -> true, () -> chosen = ""));
		fit(true);
	}

	/** What the big button does: 0 nothing yet, 1 tick the box, 2 take the reward, 3 all done. */
	private int state() {
		Quests.Quest q = quest();
		if (q == null) return 0;
		QuestLog l = log();
		if (l.waiting(q)) return 2;
		if (l.claimed(q)) return 3;
		for (int i = 0; i < q.tasks().size(); i++) if (q.tasks().get(i).read() && l.progress(q, i) == 0) return 1;
		return 0;
	}

	private int waiting() {
		QuestLog l = log();
		return (int) Quests.ALL.values().stream().filter(l::waiting).count();
	}

	private void act() {
		send(state() == 1 ? QuestPayload.READ : QuestPayload.CLAIM, chosen);
	}

	private static void send(int what, String quest) {
		if (ClientPlayNetworking.canSend(QuestPayload.ID)) ClientPlayNetworking.send(new QuestPayload(what, quest));
	}

	private float mapX() {
		return left + side;
	}

	private float mapW() {
		return narrow ? w - side : w - side - det;
	}

	private float mapY() {
		return top + HEAD;
	}

	private float mapH() {
		return h - HEAD;
	}

	/** In a narrow window the map makes way for what was chosen. */
	private boolean mapShown() {
		return !narrow || looked.isEmpty() && quest() == null;
	}

	private boolean detailShown() {
		return !narrow || !mapShown();
	}

	private void fit(boolean now) {
		float x0 = 1e9f, x1 = -1e9f, y0 = 1e9f, y1 = -1e9f;
		for (Quests.Quest q : chapter().quests()) {
			x0 = Math.min(x0, q.x() * STEP);
			x1 = Math.max(x1, q.x() * STEP);
			y0 = Math.min(y0, q.y() * STEP);
			y1 = Math.max(y1, q.y() * STEP);
		}
		goalZoom = MathHelper.clamp(Math.min((mapW() - 14) / (x1 - x0 + 84), (mapH() - 28) / (y1 - y0 + 66)), .62f, 1.35f);
		goalX = (x0 + x1) / 2;
		goalY = (y0 + y1) / 2 + 6 - 13 / goalZoom;                              // below the name of the chapter
		Quests.Quest q = quest();
		if (q != null && (x1 - x0 + 84) * goalZoom > mapW()) {                   // too wide: show the chosen quest instead of the middle
			float half = mapW() / 2 / goalZoom;
			goalX = MathHelper.clamp(q.x() * STEP, x0 - 42 + half, Math.max(x0 - 42 + half, x1 + 42 - half));
		}
		if (now) {
			camX = goalX;
			camY = goalY;
			zoom = goalZoom;
		}
	}

	private void turn(String to) {
		looked.clear();
		scroll = list = 0;
		if (to == null) guide = true;
		else {
			guide = false;
			chapter = to;
			Quests.Quest q = Quests.get(chosen);
			if (q == null || !q.chapter().equals(to)) {
				QuestLog l = log();
				chosen = narrow ? "" : chapter().quests().stream().filter(l::waiting).findFirst().or(() -> chapter().quests().stream().filter(x -> !l.done(x) && l.open(x)).findFirst()).map(Quests.Quest::id).orElse(chapter().quests().getFirst().id());
			}
			fit(true);
		}
		play(SoundEvents.ITEM_BOOK_PAGE_TURN, 1.1f);
	}

	private void look(Item item) {
		if (!looked.isEmpty() && looked.peek() == item) return;
		looked.push(item);
		ways = HowTo.of(item);
		page = 0;
		scroll = 0;
		play(ModSounds.UI_CLICK, 1f);
	}

	private void back() {
		looked.pop();
		if (!looked.isEmpty()) ways = HowTo.of(looked.peek());
		page = 0;
		scroll = 0;
	}

	// ------------------------------------------------------------------ input

	@Nullable
	private Quests.Quest nodeAt(double mx, double my) {
		if (guide || !mapShown() || mx < mapX() || my < mapY() || mx >= mapX() + mapW() || my >= mapY() + mapH()) return null;
		for (Quests.Quest q : chapter().quests()) {
			float r = (q.big() ? 21 : 14) * zoom;
			if (Math.abs(mx - sx(q)) < r && Math.abs(my - sy(q)) < r) return q;
		}
		return null;
	}

	private float sx(Quests.Quest q) {
		return mapX() + mapW() / 2 + (q.x() * STEP - camX) * zoom;
	}

	private float sy(Quests.Quest q) {
		return mapY() + mapH() / 2 + (q.y() * STEP - camY) * zoom;
	}

	private float row() {
		return Math.min(27, (h - HEAD - 6f) / (Quests.CHAPTERS.size() + 1));
	}

	private boolean overMap(double mx, double my) {
		return mapShown() && mx >= mapX() && my >= mapY() && mx < mapX() + mapW() && my < top + h;
	}

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		if (super.mouseClicked(mx, my, button)) return true;
		if (button != 0) return false;
		if (mx >= left && mx < left + side && my >= top + HEAD + 3) {
			int i = (int) ((my - top - HEAD - 3) / row());
			if (i < Quests.CHAPTERS.size()) turn(Quests.CHAPTERS.get(i).id());
			else if (i == Quests.CHAPTERS.size()) turn(null);
			return true;
		}
		for (Hot s : hot) if (s.at(mx, my)) {
			look(s.stack().getItem());
			return true;
		}
		pressed = overMap(mx, my) && !guide;
		dragged = false;
		return pressed;
	}

	@Override
	public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
		if (pressed && button == 0) {
			dragged |= Math.abs(dx) + Math.abs(dy) > 1.5;
			camX -= (float) dx / zoom;
			camY -= (float) dy / zoom;
			goalX = camX;
			goalY = camY;
			return true;
		}
		return super.mouseDragged(mx, my, button, dx, dy);
	}

	@Override
	public boolean mouseReleased(double mx, double my, int button) {
		if (pressed && button == 0) {
			pressed = false;
			Quests.Quest q = dragged ? null : nodeAt(mx, my);
			if (q != null) {
				looked.clear();
				chosen = q.id();
				scroll = 0;
				play(ModSounds.UI_CLICK, 1f);
			}
			return true;
		}
		return super.mouseReleased(mx, my, button);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double dx, double dy) {
		if (overMap(mx, my)) {
			if (guide) list = MathHelper.clamp(list - (float) dy * 20, 0, listMax);
			else {
				float to = MathHelper.clamp(goalZoom * (dy > 0 ? 1.18f : 1 / 1.18f), .5f, 2f), k = 1 / zoom - 1 / to;
				goalX = camX + (float) (mx - mapX() - mapW() / 2) * k;                  // the point below the mouse stays where it is
				goalY = camY + (float) (my - mapY() - mapH() / 2) * k;
				goalZoom = to;
			}
			return true;
		}
		if (detailShown() && mx >= left + w - det) {
			scroll = MathHelper.clamp(scroll - (float) dy * 14, 0, scrollMax);
			return true;
		}
		return super.mouseScrolled(mx, my, dx, dy);
	}

	@Override
	public boolean keyPressed(int key, int scan, int modifiers) {
		if (OwKeys.QUESTS.matchesKey(key, scan) || client.options.inventoryKey.matchesKey(key, scan)) {
			close();
			return true;
		}
		if (key == GLFW.GLFW_KEY_BACKSPACE && !looked.isEmpty()) {
			back();
			return true;
		}
		return super.keyPressed(key, scan, modifiers);
	}

	/** The server has to keep running to hand out rewards. */
	@Override
	public boolean shouldPause() {
		return false;
	}

	// ------------------------------------------------------------------ drawing

	@Override
	public void render(DrawContext ctx, int mx, int my, float delta) {
		if (client.player == null) return;
		for (Element e : children()) if (e instanceof OwButton b) b.update();
		super.render(ctx, mx, my, delta);
		ctx.draw();
		for (Hot s : hot) if (s.at(mx, my)) {
			List<Text> lines = new ArrayList<>(getTooltipFromItem(client, s.stack()));
			if (looked.isEmpty() || looked.peek() != s.stack().getItem()) lines.add(tr("click").formatted(Formatting.DARK_GRAY, Formatting.ITALIC));
			ctx.drawTooltip(textRenderer, lines, mx, my);
			return;
		}
		if (narrow && mx >= left && mx < left + side && my > top + HEAD + 3) {
			int i = (int) ((my - top - HEAD - 3) / row());
			if (i <= Quests.CHAPTERS.size()) ctx.drawTooltip(textRenderer, i == Quests.CHAPTERS.size() ? tr("recipes") : Quests.CHAPTERS.get(i).title(), mx, my);
		}
	}

	@Override
	public void renderBackground(DrawContext ctx, int mx, int my, float delta) {
		super.renderBackground(ctx, mx, my, delta);
		long now = System.nanoTime();
		float dt = last == 0 ? 0 : Math.min(.1f, (now - last) / 1e9f), k = 1 - (float) Math.exp(-14 * dt);
		last = now;
		camX += (goalX - camX) * k;
		camY += (goalY - camY) * k;
		zoom += (goalZoom - zoom) * k;
		hot.clear();
		QuestLog l = log();
		Ui.panel(ctx, left, top, w, h, 9, 0xF6050B13, 0xFF2F8FC0);
		Ui.gradient(ctx, left + 9, top + 1, w - 10, HEAD - 2, 0x90246E96, 0x10246E96);
		Ui.line(ctx, left + 1, top + HEAD - .5f, left + w - 1, top + HEAD - .5f, .6f, Ui.CYAN);
		icon(ctx, new ItemStack(ModItems.QUEST_BOOK), left + 9, top + 3.5f, 13);
		Ui.text(ctx, title, left + 26, top + 6.5f, Ui.PALE, 1);
		if (!narrow) {
			float px = left + 34 + textRenderer.getWidth(title), all = Quests.ALL.size();
			Ui.bar(ctx, px, top + 8, 70, 4, l.done().size() / all, 14, Ui.CYAN);
			Ui.text(ctx, tr("progress", l.done().size(), Quests.ALL.size()), px + 75, top + 6.8f, Ui.DIM, .75f);
		}
		sidebar(ctx, l, mx, my);
		if (mapShown()) {
			if (guide) items(ctx);
			else map(ctx, l, mx, my);
		}
		if (detailShown()) {
			float x = left + w - det;
			ctx.draw();
			Ui.rect(ctx, x, top + HEAD, det - .5f, h - HEAD - 9, 0xE0081320);
			Ui.rect(ctx, x, top + h - 9, det - 9, 8.5f, 0xE0081320);
			if (!narrow) Ui.line(ctx, x, top + HEAD, x, top + h - 1, .6f, 0x805FD8FF);
			if (!looked.isEmpty()) recipe(ctx, x + 8, det - 16);
			else if (quest() != null) detail(ctx, l, quest(), x + 8, det - 16);
			else Ui.wrap(ctx, tr(guide ? "recipes_about" : "select"), x + 10, top + HEAD + 12, det - 20, Ui.DIM, .85f);
		}
		ctx.draw();
	}

	private static void icon(DrawContext ctx, ItemStack s, float x, float y, float size) {
		MatrixStack m = ctx.getMatrices();
		m.push();
		m.translate(x, y, 0);
		m.scale(size / 16, size / 16, 1);
		ctx.drawItem(s, 0, 0);
		m.pop();
	}

	private void slot(DrawContext ctx, ItemStack s, float x, float y, int count, boolean accent) {
		Ui.slot(ctx, x, y, accent);
		if (s.isEmpty()) return;
		icon(ctx, s, x, y, 16);
		if (count > 1) {
			ctx.getMatrices().push();
			ctx.getMatrices().translate(.6f, .6f, 300);
			Text n = Text.literal(String.valueOf(count));
			Ui.right(ctx, n, x + 17, y + 9, 0xFF101820, 1);
			ctx.getMatrices().translate(-.6f, -.6f, 1);
			Ui.right(ctx, n, x + 17, y + 9, 0xFFFFFFFF, 1);
			ctx.draw();
			ctx.getMatrices().pop();
		}
	}

	private void sidebar(DrawContext ctx, QuestLog l, int mx, int my) {
		float y = top + HEAD + 3, r = row();
		Ui.rect(ctx, left + .5f, top + HEAD, side - .5f, h - HEAD - .5f, 0x50103040);
		Ui.line(ctx, left + side, top + HEAD, left + side, top + h - 1, .6f, 0x605FD8FF);
		for (int i = 0; i <= Quests.CHAPTERS.size(); i++, y += r) {
			Quests.Chapter c = i < Quests.CHAPTERS.size() ? Quests.CHAPTERS.get(i) : null;
			boolean on = c == null ? guide : !guide && c.id().equals(chapter), over = mx >= left && mx < left + side && my >= y && my < y + r;
			int color = c == null ? 0xFF9FE0FF : c.color();
			if (on || over) Ui.gradient(ctx, left + 1, y + .5f, side - 2, r - 1, Ui.fade(color, on ? .34f : .16f), Ui.fade(color, .03f));
			if (on) Ui.rect(ctx, left + 1, y + .5f, 1.6f, r - 1, color);
			float s = Math.min(16, r - 5);
			icon(ctx, new ItemStack(c == null ? net.minecraft.item.Items.CRAFTING_TABLE : c.icon()), left + 5, y + (r - s) / 2, s);
			int waiting = c == null ? 0 : (int) c.quests().stream().filter(l::waiting).count();
			if (!narrow) {
				Ui.fit(ctx, c == null ? tr("recipes") : c.title(), left + 25, y + (c == null ? r / 2 - 3 : r / 2 - 6.5f), side - 29 - (waiting > 0 ? 9 : 0), on ? 0xFFFFFFFF : TEXT, .8f);
				if (c != null) {
					int done = (int) c.quests().stream().filter(l::done).count(), all = c.quests().size();
					Ui.rect(ctx, left + 25, y + r / 2 + 4, side - 56, 2, 0x40607C8C);
					Ui.rect(ctx, left + 25, y + r / 2 + 4, (side - 56) * done / (float) all, 2, color);
					Ui.right(ctx, Text.literal(done + "/" + all), left + side - 5, y + r / 2 + 2.4f, done == all ? color : GREY, .6f);
				}
			}
			if (waiting > 0) badge(ctx, left + side - 8, y + (narrow ? 6 : r / 2 - 3.5f), 1);
		}
	}

	/** A small golden mark: here is something to collect. */
	private void badge(DrawContext ctx, float x, float y, float s) {
		float p = .75f + .25f * MathHelper.sin((System.nanoTime() - opened) / 1e9f * 5);
		ctx.getMatrices().push();
		ctx.getMatrices().translate(0, 0, 320);
		Ui.arc(ctx, x, y, 2 * s, 4 * s, 0, 360, Ui.mix(0xFFB07010, Ui.GOLD, p));
		Ui.centred(ctx, "!", x + .3f * s, y - 3 * s, 0xFF201000, .75f * s);
		ctx.draw();
		ctx.getMatrices().pop();
	}

	private void hexagon(DrawContext ctx, float x, float y, float r, int fill, int edge, float width) {
		float a = r * .5f, b = r * .866f;
		if (fill != 0) {
			Ui.quad(ctx, x - a, y - b, fill, x - r, y, fill, x + r, y, fill, x + a, y - b, fill);
			Ui.quad(ctx, x - r, y, fill, x - a, y + b, fill, x + a, y + b, fill, x + r, y, fill);
		}
		float[] p = {x - r, y, x - a, y - b, x + a, y - b, x + r, y, x + a, y + b, x - a, y + b};
		for (int i = 0; i < 6; i++) Ui.line(ctx, p[i * 2], p[i * 2 + 1], p[(i * 2 + 2) % 12], p[(i * 2 + 3) % 12], width, edge);
	}

	private void map(DrawContext ctx, QuestLog l, int mx, int my) {
		Quests.Chapter c = chapter();
		float x0 = mapX(), y0 = mapY(), mw = mapW(), mh = mapH(), t = (System.nanoTime() - opened) / 1e9f;
		ctx.draw();
		ctx.enableScissor((int) x0 + 1, (int) y0, (int) (x0 + mw), (int) (y0 + mh) - 1);
		Ui.quad(ctx, x0, y0, 0xFF08121E, x0, y0 + mh, 0xFF04080F, x0 + mw, y0 + mh, 0xFF04080F, x0 + mw, y0, 0xFF0A1826);
		Ui.quad(ctx, x0, y0, Ui.fade(c.color(), .10f), x0, y0 + mh, 0, x0 + mw, y0 + mh, 0, x0 + mw, y0, Ui.fade(c.color(), .02f));
		for (int i = 0; i < 90; i++) {                                         // a few stars, further away than the quests
			float d = .25f + (i * 37 % 100) / 260f, sx = MathHelper.floorMod(i * 97.31f * 7 - camX * d * zoom, mw), sy = MathHelper.floorMod(i * 61.7f * 5 - camY * d * zoom, mh);
			Ui.rect(ctx, x0 + sx, y0 + sy, .7f, .7f, Ui.fade(0xFFBFE8FF, .18f + .32f * d + .1f * MathHelper.sin(t * 1.3f + i)));
		}
		float grid = STEP * zoom, ox = MathHelper.floorMod(x0 + mw / 2 - camX * zoom - x0, grid), oy = MathHelper.floorMod(y0 + mh / 2 - camY * zoom - y0, grid);
		for (float x = ox; x < mw; x += grid) Ui.rect(ctx, x0 + x, y0, .5f, mh, 0x0E8FD0F0);
		for (float y = oy; y < mh; y += grid) Ui.rect(ctx, x0, y0 + y, mw, .5f, 0x0E8FD0F0);
		for (Quests.Quest q : c.quests()) for (String n : q.needs()) {
			Quests.Quest from = Quests.get(n);
			if (from == null || !from.chapter().equals(c.id())) continue;
			boolean done = l.done(from);
			float ax = sx(from), ay = sy(from), bx = sx(q), by = sy(q);
			Ui.line(ctx, ax, ay, bx, by, (done ? 1.6f : 1.1f) * zoom, done ? Ui.fade(c.color(), l.done(q) ? .75f : .5f) : 0x90587488);
			if (done && !l.done(q)) {                                               // a light runs towards what comes next
				float f = (t * .55f + q.x() * .3f) % 1;
				Ui.arc(ctx, MathHelper.lerp(f, ax, bx), MathHelper.lerp(f, ay, by), .8f * zoom, 1.6f * zoom, 0, 360, Ui.fade(0xFFFFFFFF, .85f * MathHelper.sin(f * MathHelper.PI)));
			}
		}
		Quests.Quest over = nodeAt(mx, my);
		for (Quests.Quest q : c.quests()) node(ctx, l, q, c.color(), q == over, t);
		ctx.draw();
		Ui.text(ctx, c.title(), x0 + 8, y0 + 7, 0xFFFFFFFF, 1);
		Ui.fit(ctx, c.about(), x0 + 8, y0 + 17.5f, mw - 14, Ui.mix(c.color(), 0xFFFFFFFF, .25f), .7f);
		ctx.draw();
		ctx.disableScissor();
	}

	private void node(DrawContext ctx, QuestLog l, Quests.Quest q, int color, boolean over, float t) {
		boolean done = l.done(q), waits = l.waiting(q), open = l.open(q);
		float x = sx(q), y = sy(q), z = zoom, pulse = .5f + .5f * MathHelper.sin(t * 3.4f);
		int edge = waits ? Ui.mix(0xFFB98020, Ui.GOLD, pulse) : done ? color : open ? Ui.mix(Ui.fade(color, .8f), 0xFFFFFFFF, .25f + .3f * pulse) : 0xFF4E6A7E;
		int fill = waits ? 0xFF3A2A0C : done ? 0xFF000000 | Ui.mix(0xFF07101A, color, .26f) : open ? 0xFF0C1C2A : 0xFF0A131C;
		if (over && !done) fill = 0xFF000000 | Ui.mix(fill, color, .2f);
		float r = q.big() ? 20 : 13;
		if (q.id().equals(chosen)) {
			if (q.big()) hexagon(ctx, x, y, (r + 4) * z, 0, 0xE0FFFFFF, 1 * z);
			else Ui.panel(ctx, x - (r + 3) * z, y - (r + 3) * z, (r + 3) * 2 * z, (r + 3) * 2 * z, 7 * z, 0, 0xE0FFFFFF);
		}
		if (q.big()) hexagon(ctx, x, y, r * z, fill, edge, 1.3f * z);
		else Ui.panel(ctx, x - r * z, y - r * z, r * 2 * z, r * 2 * z, 5 * z, fill, edge);
		float s = (q.big() ? 21 : 16) * z;
		icon(ctx, new ItemStack(q.icon()), x - s / 2, y - s / 2, s);
		MatrixStack m = ctx.getMatrices();
		m.push();
		m.translate(0, 0, 300);
		if (!done && !open) Ui.rect(ctx, x - r * .75f * z, y - r * .75f * z, r * 1.5f * z, r * 1.5f * z, 0x580A131C);
		if (done && !waits) {
			float cx = x + r * .72f * z, cy = y + r * .72f * z;
			Ui.arc(ctx, cx, cy, 2.4f * z, 4.8f * z, 0, 360, 0xFF07101A);
			Ui.line(ctx, cx - 2.6f * z, cy, cx - .7f * z, cy + 2 * z, 1.3f * z, 0xFF8CFFB0);
			Ui.line(ctx, cx - .7f * z, cy + 2 * z, cx + 2.8f * z, cy - 2.2f * z, 1.3f * z, 0xFF8CFFB0);
		}
		if (waits) badge(ctx, x + r * .75f * z, y - r * .75f * z, 1.25f * z);
		float ts = .62f * Math.min(1.25f, z), ty = y + ((q.big() ? r * .866f : r) + 4) * z;
		int tc = waits ? Ui.GOLD : done ? Ui.mix(color, 0xFFFFFFFF, .45f) : open ? 0xFFFFFFFF : 0xFF9DB6C4;
		for (var line : textRenderer.wrapLines(q.title(), (int) (66 * z / ts))) {
			m.push();
			m.translate(x - textRenderer.getWidth(line) * ts / 2, ty, 0);
			m.scale(ts, ts, 1);
			ctx.drawText(textRenderer, line, 0, 0, tc, true);
			m.pop();
			ty += 9.5f * ts;
		}
		ctx.draw();
		m.pop();
	}

	// ------------------------------------------------------------------ the right side

	private float body(DrawContext ctx, float y) {
		ctx.draw();
		ctx.enableScissor(left + w - det + 1, (int) y, left + w - 1, top + h - 25);
		return y - scroll + 2;
	}

	private void endBody(DrawContext ctx, float from, float to) {
		ctx.draw();
		ctx.disableScissor();
		float room = top + h - 25 - from, need = to + scroll - from + 4;
		scrollMax = Math.max(0, need - room);
		scroll = Math.min(scroll, scrollMax);
		if (scrollMax > 0) {
			float len = Math.max(12, room * room / need), x = left + w - 3.5f;
			Ui.rect(ctx, x, from, 1.4f, room, 0x30608090);
			Ui.rect(ctx, x, from + (room - len) * scroll / scrollMax, 1.4f, len, 0xB05FD8FF);
		}
		hot.removeIf(s -> s.x() >= left + w - det && (s.y() + s.h() < from + 4 || s.y() > top + h - 29));
	}

	private float heading(DrawContext ctx, String key, float x, float y, float width) {
		Text t = tr(key);
		Ui.text(ctx, t, x, y, Ui.CYAN, .65f);
		Ui.line(ctx, x + textRenderer.getWidth(t) * .65f + 4, y + 2.6f, x + width, y + 2.6f, .4f, 0x505FD8FF);
		return y + 9;
	}

	private void detail(DrawContext ctx, QuestLog l, Quests.Quest q, float x, float width) {
		int color = Quests.CHAPTERS.stream().filter(c -> c.id().equals(q.chapter())).findFirst().orElseThrow().color();
		float y = top + HEAD + 7, inset = narrow ? 14 : 0;
		Ui.panel(ctx, x + inset, y, 24, 24, 5, 0xFF0C1C2A, color);
		icon(ctx, new ItemStack(q.icon()), x + inset + 3, y + 3, 18);
		hot.add(new Hot(x + inset, y, 24, 24, new ItemStack(q.icon())));
		float ty = y + (textRenderer.getWidth(q.title()) > width - 30 - inset ? 0 : 4);
		ty = Ui.wrap(ctx, q.title(), x + inset + 30, ty, width - 30 - inset, 0xFFFFFFFF, 1);
		Text sub = l.claimed(q) ? tr("claimed") : l.waiting(q) ? tr("done") : Quests.CHAPTERS.stream().filter(c -> c.id().equals(q.chapter())).findFirst().orElseThrow().title();
		Ui.fit(ctx, sub, x + inset + 30, ty + 1, width - 30 - inset, l.waiting(q) ? Ui.GOLD : color, .65f);
		float from = Math.max(y + 29, ty + 10);
		y = body(ctx, from);
		if (!l.done(q) && !l.open(q)) {
			MutableText names = Text.empty();
			for (String n : q.needs()) if (!l.done().contains(n)) names.append(names.getSiblings().isEmpty() ? Text.empty() : Text.literal(", ")).append(Objects.requireNonNull(Quests.get(n)).title());
			y = Ui.wrap(ctx, tr("later", names), x, y, width, 0xFFD9A860, .72f) + 3;
		}
		for (Text p : QuestText.read(q.text())) y = Ui.wrap(ctx, p, x, y, width, TEXT, .8f) + 3.5f;
		y = heading(ctx, "tasks", x, y + 2, width) + 1;
		for (int i = 0; i < q.tasks().size(); i++) {
			Quests.Task k = q.tasks().get(i);
			int have = l.progress(q, i), goal = k.item() == null ? 1 : k.count();
			boolean ok = have >= goal;
			if (k.item() != null) {
				ItemStack s = new ItemStack(k.item());
				slot(ctx, s, x + 1, y + 1, 1, ok);
				hot.add(new Hot(x, y, width, 18, s));
			} else {
				Ui.panel(ctx, x + 3, y + 3, 11, 11, 2.5f, ok ? 0x6040C070 : 0x40102838, ok ? 0xFF8CFFB0 : 0xFF46708A);
				if (ok) {
					Ui.line(ctx, x + 5.6f, y + 8.6f, x + 7.8f, y + 11, 1.2f, 0xFF8CFFB0);
					Ui.line(ctx, x + 7.8f, y + 11, x + 12, y + 5.6f, 1.2f, 0xFF8CFFB0);
				}
			}
			Ui.fit(ctx, k.title(), x + 22, y + (goal > 1 ? 1.5f : 5), width - 24, ok ? 0xFF8CFFB0 : 0xFFE8F6FF, .8f);
			if (goal > 1) {
				Ui.rect(ctx, x + 22, y + 11.5f, width - 62, 2.4f, 0x40607C8C);
				Ui.rect(ctx, x + 22, y + 11.5f, (width - 62) * have / goal, 2.4f, ok ? 0xFF6BFF9C : Ui.CYAN);
				Ui.right(ctx, Text.literal(have + " / " + goal), x + width - 2, y + 9.8f, ok ? 0xFF8CFFB0 : GREY, .7f);
			}
			y += 20;
		}
		y = heading(ctx, "rewards", x, y + 3, width) + 2;
		float rx = x + 1;
		for (ItemStack s : q.rewards()) {
			slot(ctx, s, rx, y, s.getCount(), l.waiting(q));
			hot.add(new Hot(rx, y, 16, 16, s.copyWithCount(1)));
			rx += 21;
		}
		Ui.text(ctx, tr("xp", q.xp()), rx + 3, y + 5, 0xFFA8FF70, .75f);
		if (l.claimed(q)) Ui.rect(ctx, x, y - 1, rx - x + 40, 19, 0x60081320);
		endBody(ctx, from, y + 20);
	}

	private void recipe(DrawContext ctx, float x, float width) {
		Item item = looked.peek();
		ItemStack stack = new ItemStack(item);
		float y = top + HEAD + 7;
		Ui.panel(ctx, x, y, 24, 24, 5, 0xFF0C1C2A, Ui.CYAN);
		icon(ctx, stack, x + 3, y + 3, 18);
		hot.add(new Hot(x, y, 24, 24, stack));
		float ty = Ui.wrap(ctx, stack.getName(), x + 30, y + (textRenderer.getWidth(stack.getName()) > width - 30 ? 0 : 8), width - 30, 0xFFFFFFFF, 1), from = Math.max(y + 29, ty + 5);
		y = body(ctx, from);
		if (!ways.isEmpty()) {
			HowTo r = ways.get(MathHelper.clamp(page, 0, ways.size() - 1));
			Ui.fit(ctx, r.where(), x, y, width - (ways.size() > 1 ? 24 : 0), Ui.CYAN, .7f);
			if (ways.size() > 1) Ui.right(ctx, tr("page", page + 1, ways.size()), x + width, y, GREY, .7f);
			y += 11;
			if (r.width() > 0) {
				int rows = Math.max(1, (r.in().size() + r.width() - 1) / r.width());
				float gy = y + 1 + (3 - rows) * 10, gx = x + 2 + (3 - r.width()) * 10;
				Ui.rect(ctx, x - 1, y - 2, 64, 64, 0x30205068);
				for (int i = 0; i < r.in().size(); i++) put(ctx, r.in().get(i), gx + i % r.width() * 20, gy + i / r.width() * 20);
				arrow(ctx, x + 70, y + 29);
				slot(ctx, r.out(), x + 93, y + 21, r.out().getCount(), true);
				y += 68;
			} else {
				int cols = Math.max(1, (int) (width / 21));
				for (int i = 0; i < r.in().size(); i++) put(ctx, r.in().get(i), x + 1 + i % cols * 21, y + 1 + i / cols * 21);
				y += (r.in().size() + cols - 1) / cols * 21 + 5;
				arrow(ctx, x + 4, y + 8);
				slot(ctx, r.out(), x + 27, y, r.out().getCount(), true);
				if (r.note() != null) Ui.text(ctx, r.note(), x + 52, y + 5, Ui.GOLD, .7f);
				y += 24;
			}
			if (r.width() > 0 && r.note() != null) {
				Ui.text(ctx, r.note(), x, y, GREY, .65f);
				y += 9;
			}
		}
		Text found = HowTo.found(item);
		if (ways.isEmpty() || found != null && !net.minecraft.registry.Registries.ITEM.getId(item).getNamespace().equals("minecraft")) {
			y = heading(ctx, "found", x, y + 2, width) + 1;
			y = Ui.wrap(ctx, found == null ? tr("no_recipe") : found, x, y, width, TEXT, .8f);
		}
		endBody(ctx, from, y + 4);
	}

	private void put(DrawContext ctx, HowTo.Part p, float x, float y) {
		ItemStack s = p.now();
		slot(ctx, s, x, y, p.count(), false);
		if (!s.isEmpty()) hot.add(new Hot(x, y, 16, 16, s));
	}

	private static void arrow(DrawContext ctx, float x, float y) {
		Ui.line(ctx, x, y, x + 16, y, 1.6f, Ui.CYAN);
		Ui.line(ctx, x + 11, y - 4, x + 16, y, 1.6f, Ui.CYAN);
		Ui.line(ctx, x + 11, y + 4, x + 16, y, 1.6f, Ui.CYAN);
	}

	/** Every item of the mod, for those who only want to look something up. */
	private void items(DrawContext ctx) {
		float x0 = mapX(), y0 = mapY(), mw = mapW(), mh = mapH();
		Ui.text(ctx, tr("recipes"), x0 + 8, y0 + 7, 0xFFFFFFFF, 1);
		Ui.text(ctx, tr("recipes_about"), x0 + 8, y0 + 17.5f, Ui.CYAN, .7f);
		float from = y0 + 28, room = mh - 32;
		int cols = Math.max(1, (int) ((mw - 16) / 21));
		float gx = x0 + (mw - cols * 21) / 2 + 2;
		List<Item> all = ModItems.all();
		listMax = Math.max(0, (all.size() + cols - 1) / cols * 21 - room);
		list = MathHelper.clamp(list, 0, listMax);
		ctx.draw();
		ctx.enableScissor((int) x0 + 1, (int) from - 2, (int) (x0 + mw), top + h - 3);
		for (int i = 0; i < all.size(); i++) {
			float x = gx + i % cols * 21, y = from + i / cols * 21 - list;
			if (y < from - 20 || y > from + room) continue;
			ItemStack s = new ItemStack(all.get(i));
			slot(ctx, s, x, y, 1, !looked.isEmpty() && looked.peek() == all.get(i));
			if (y > from - 14 && y < from + room - 4) hot.add(new Hot(x, y, 16, 16, s));
		}
		ctx.draw();
		ctx.disableScissor();
		if (listMax > 0) {
			float len = Math.max(12, room * room / (room + listMax));
			Ui.rect(ctx, x0 + mw - 3.5f, from + (room - len) * list / listMax, 1.4f, len, 0xB05FD8FF);
		}
	}
}
