package dev.orbitwright.client.screen;

import dev.orbitwright.block.entity.GantryBlockEntity;
import dev.orbitwright.block.entity.GantryBlockEntity.Refusal;
import dev.orbitwright.block.entity.GantryBlockEntity.Stage;
import dev.orbitwright.block.entity.GantryBlockEntity.Status;
import dev.orbitwright.client.ClientState;
import dev.orbitwright.client.suit.SuitRig;
import dev.orbitwright.recipe.CountedIngredient;
import dev.orbitwright.recipe.GantryRecipe;
import dev.orbitwright.screen.MachineScreenHandlers;
import dev.orbitwright.suit.Ability;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Control panel of the gantry. */
public final class GantryScreen extends OwScreen<MachineScreenHandlers.Gantry> {
	private final GantryBlockEntity be;
	private float yaw = 205, spin = .5f;
	/** the list of suits: height of a line, and from one to the next, so that all of them fit */
	public static final float STEP = Math.min(19, 191f / SuitType.values().length), LINE = STEP - 1;
	private final float[] hover = new float[SuitType.values().length];

	public GantryScreen(MachineScreenHandlers.Gantry handler, PlayerInventory inv, Text title) {
		super(handler, inv, title, 394, 228);
		be = handler.machine;
	}

	@Override
	protected void init() {
		super.init();
		int y = 202;
		button(98, y, 60, 18, () -> tr(byHand() ? "mount" : "start"), Ui.CYAN, () -> be.status() == Status.IDLE, this::ready, () -> press(GantryBlockEntity.BUTTON_START)).setWidth(120);
		button(98, y, 58, 18, () -> tr(be.status() == Status.PAUSED ? "resume" : "pause"), Ui.GOLD, be::active, () -> true, () -> press(GantryBlockEntity.BUTTON_PAUSE));
		button(160, y, 58, 18, () -> tr("cancel"), Ui.RED, be::active, () -> true, () -> press(GantryBlockEntity.BUTTON_CANCEL));
		button(98, y, 58, 18, () -> tr("suit_up"), Ui.GREEN, () -> be.status() == Status.COMPLETE, () -> true, () -> press(GantryBlockEntity.BUTTON_SUIT_UP));
		button(160, y, 58, 18, () -> tr("collect"), Ui.CYAN, () -> be.status() == Status.COMPLETE, () -> true, () -> press(GantryBlockEntity.BUTTON_COLLECT));
	}

	private GantryRecipe recipe() {
		return GantryRecipe.find(client.world, shown());
	}

	private SuitType shown() {
		return be.active() || be.status() == Status.COMPLETE ? be.building() : be.selected();
	}

	/** The one suit no machine makes: the gantry only holds it and puts it on. */
	private boolean byHand() {
		return be.status() == Status.IDLE && be.selected() == SuitType.MK_1;
	}

	private static int perTick(GantryRecipe r) {
		return Math.max(1, r.energy() / r.time());
	}

	private boolean materials(GantryRecipe r) {
		if (client.player.isCreative()) return true;
		for (CountedIngredient c : r.total()) if (c.countIn(be) < c.count()) return false;
		return true;
	}

	/** Mirrors the server's checks, so the button shows whether pressing it will work. */
	private boolean ready() {
		if (byHand()) return client.player.isCreative() || GantryBlockEntity.complete(client.player.getInventory(), SuitType.MK_1);
		GantryRecipe r = recipe();
		return r != null && ClientState.unlocked(be.selected()) && materials(r) && be.stored() >= Math.min(GantryBlockEntity.CAPACITY / 4, perTick(r) * 100);
	}

	@Override
	protected void draw(DrawContext ctx, float mx, float my, float delta) {
		SuitType[] suits = SuitType.values();
		Status status = be.status();
		Text state = Text.translatable("gantry.orbitwright.status." + status.name().toLowerCase(Locale.ROOT));
		int sc = switch (status) {
			case IDLE -> Ui.CYAN;
			case RUNNING, PAUSED -> Ui.GOLD;
			case NO_POWER -> Ui.RED;
			case COMPLETE -> Ui.GREEN;
		};
		Ui.right(ctx, state, 384, 4, Ui.fade(sc, status == Status.RUNNING ? .75f + .25f * MathHelper.sin(time() * 5) : 1), 1);

		box(ctx, 5, 19, 90, 204, tr("suits"));
		for (int i = 0; i < suits.length; i++) {
			SuitType s = suits[i];
			float ry = 31 + i * STEP;
			boolean sel = shown() == s, un = ClientState.unlocked(s), in = mx >= 8 && mx < 92 && my >= ry && my < ry + LINE;
			hover[i] += ((in ? 1 : 0) - hover[i]) * .3f;
			Ui.panel(ctx, 8, ry, 84, LINE, 3, sel ? 0xB01C5A7C : Ui.alpha(0x123040, .5f + .3f * hover[i]), sel ? Ui.CYAN : Ui.alpha(0x3A8AB0, .35f + .5f * hover[i]));
			if (sel) Ui.rect(ctx, 8.5f, ry + 4, 1.6f, LINE - 8, Ui.PALE);
			Ui.text(ctx, "MK " + s.number, 13, ry + LINE * .5f - 6.7f, un ? sel ? 0xFFFFFFFF : Ui.PALE : 0xFF6F8592, .9f);
			Ui.fit(ctx, un ? Text.translatable("suit.orbitwright." + s.key + ".role") : tr("locked"), 13, ry + LINE * .5f + 1.5f, 70, un ? Ui.DIM : 0xFF8A5A50, .62f);
			if (in) {
				List<Text> l = new ArrayList<>();
				l.add(s.title());
				l.add(Text.translatable("suit.orbitwright." + s.key + ".info").withColor(0x9FC4D4));
				if (!un && s.requires != null) l.add(tr("requires", "MK " + s.requires.number).withColor(0xFF8A70));
				hint(l);
			}
		}

		box(ctx, 98, 19, 120, 180, shown().title());
		preview(ctx, delta);
		progress(ctx, status, sc);

		GantryRecipe r = recipe();
		boolean hand = shown() == SuitType.MK_1 && !be.active();
		box(ctx, 222, 19, 166, 74, tr(hand ? "by_hand" : "materials"));
		if (hand) {
			for (SuitSlot s : SuitSlot.VALUES) {
				ItemStack part = new ItemStack(dev.orbitwright.registry.ModItems.piece(SuitType.MK_1, s));
				int have = be.status() == Status.COMPLETE ? be.displayPiece(s).isEmpty() ? 0 : 1 : Math.min(1, client.player.getInventory().count(part.getItem()));
				need(ctx, part, have, 1, 225 + s.ordinal() * 18, 31, mx, my);
			}
			float y = Ui.wrap(ctx, tr("by_hand_1"), 227, 58, 158, Ui.DIM, .72f);
			Ui.wrap(ctx, tr("by_hand_2"), 227, y + 2, 158, Ui.PALE, .72f);
		} else if (r != null) {
			int i = 0;
			for (CountedIngredient c : r.total()) {
				need(ctx, c.display(), c.countIn(be), c.count(), 225 + i % 9 * 18, 31 + i / 9 * 24, mx, my);
				i++;
			}
			int total = Math.max(60, (int) (r.time() * dev.orbitwright.config.OwConfig.get().assemblyTime));
			Ui.text(ctx, tr("job", Ui.number(r.energy()), clock(total)), 227, 82.5f, Ui.DIM, .8f);
		}
		box(ctx, 222, 95, 166, 40, null);
		box(ctx, 222, 142, 166, 80, null);
		power(ctx, 210, 32, 5, 116, be.stored(), be.capacity(), mx, my);
	}

	private void preview(DrawContext ctx, float delta) {
		SuitType t = shown();
		yaw += spin;
		spin += (.5f - spin) * .02f;
		boolean active = be.active(), un = ClientState.unlocked(t) || active || be.status() == Status.COMPLETE;
		float size = t == SuitType.MK_44 ? 39 : 52, x = 154, y = 143;
		for (int i = 0; i < 3; i++) Ui.arc(ctx, x, y - 1, 12 + i * 11, .5f, 0, 360, Ui.alpha(0x3FA8D8, .18f - i * .04f));
		Ui.arc(ctx, x, 90, 50, .7f, time() * 24, time() * 24 + 70, 0x405FD8FF);
		Ui.arc(ctx, x, 90, 50, .7f, time() * 24 + 180, time() * 24 + 250, 0x405FD8FF);
		SuitRig solid = SuitRig.stand(t), ghost = SuitRig.stand(t);
		for (SuitSlot s : SuitSlot.VALUES) {
			float built = active ? be.built(s, delta) : be.status() == Status.COMPLETE ? be.displayPiece(s).isEmpty() ? 0 : 1 : un ? 1 : 0;
			solid.reveal[s.ordinal()] = built;
			if (built >= 1) ghost.type[s.ordinal()] = null;
		}
		solid.power = active ? be.stage() == Stage.FINALIZING ? be.stageProgress(delta) : .05f : 1;
		if (be.status() == Status.COMPLETE) ghost = null;
		Ui.model(ctx, solid, ghost, x, y, size, yaw, active ? .55f : .8f, un ? 0x4FC8FF : 0xFF7A50);
		if (!un) Ui.centred(ctx, tr("locked"), x, 86, Ui.RED, 1);
		if (be.focus() != null && be.status() == Status.RUNNING) {
			float fy = switch (be.focus()) {
				case HELMET -> 50;
				case CHEST -> 78;
				case LEFT_ARM, RIGHT_ARM -> 85;
				default -> 122;
			};
			float w = 20 + 4 * MathHelper.sin(time() * 6);
			Ui.line(ctx, x - w - 6, fy, x - w, fy, .8f, Ui.GOLD);
			Ui.line(ctx, x + w, fy, x + w + 6, fy, .8f, Ui.GOLD);
		}
	}

	private void progress(DrawContext ctx, Status status, int color) {
		float px = 102, w = 104, total = be.totalProgress(0);
		if (be.active() || status == Status.COMPLETE) {
			Text s = status == Status.COMPLETE ? Text.translatable("gantry.orbitwright.status.complete") : Text.translatable(be.stage().key());
			Ui.fit(ctx, s, px, 154, 82, Ui.PALE, .9f);
			Ui.right(ctx, Text.literal(MathHelper.floor(total * 100) + "%"), px + w, 154, color, .9f);
			float x = px;
			for (Stage st : Stage.values()) {                             // one cell per manufacturing stage
				float sw = w * st.share, on = status == Status.COMPLETE || st.ordinal() < be.stage().ordinal() ? 1 : st == be.stage() ? be.stageProgress(0) : 0;
				Ui.rect(ctx, x, 165, sw - 1.2f, 6, 0x40406878);
				if (on > 0) Ui.gradient(ctx, x, 165, (sw - 1.2f) * on, 6, Ui.fade(color, .65f), color);
				x += sw;
			}
			if (status != Status.COMPLETE) {
				int left = 0;
				for (Stage st : Stage.values()) if (st.ordinal() >= be.stage().ordinal()) left += st == be.stage() ? (int) (be.stageTicks(st) * (1 - be.stageProgress(0))) : be.stageTicks(st);
				Ui.text(ctx, tr("time_left", clock(left)), px, 175, Ui.DIM, .8f);
				Ui.right(ctx, tr("draw", be.energyPerTick()), px + w, 175, Ui.DIM, .8f);
			}
		} else {
			SuitType t = be.selected();
			stat(ctx, tr("armor"), String.valueOf(total(t)), px, 153, total(t) / 40f);
			stat(ctx, tr("speed"), Math.round(t.flight.boost() * 20) + " m/s", px, 161, t.flight.boost() / 2.9f);
			stat(ctx, tr("capacity"), Ui.number(t.reactor.capacity()), px, 169, t.reactor.capacity() / 600_000f);
			stat(ctx, tr("damage"), t.has(Ability.PULSARS) ? String.valueOf((int) t.weapons.pulsar()) : "-", px, 177, t.weapons.pulsar() / 20f);
		}
		Text line = status == Status.IDLE && be.refusal() != Refusal.NONE ? Text.translatable("gantry.orbitwright.refusal." + be.refusal().name().toLowerCase(Locale.ROOT)) : null;
		if (line == null && status == Status.IDLE) {
			GantryRecipe r = recipe();
			Refusal why = byHand() ? ready() ? Refusal.NONE : Refusal.FORGED : r == null ? Refusal.UNKNOWN_SUIT : !ClientState.unlocked(be.selected()) ? Refusal.LOCKED : !materials(r) ? Refusal.MATERIALS : !ready() ? Refusal.POWER : Refusal.NONE;
			if (why != Refusal.NONE) line = Text.translatable("gantry.orbitwright.refusal." + why.name().toLowerCase(Locale.ROOT));
		}
		if (line != null) Ui.fit(ctx, line, px, 189, 112, Ui.GOLD, .72f);
	}

	private static int total(SuitType t) {
		int a = 0;
		for (SuitSlot s : SuitSlot.VALUES) a += t.armor(s);
		return a;
	}

	private static void stat(DrawContext ctx, Text name, String value, float x, float y, float k) {
		Ui.text(ctx, name, x, y, Ui.DIM, .72f);
		Ui.bar(ctx, x + 40, y + 1.5f, 34, 3, Math.min(1, k), 12, Ui.CYAN);
		Ui.right(ctx, Text.literal(value), x + 104, y, Ui.PALE, .72f);
	}

	static String clock(int ticks) {
		int s = ticks / 20;
		return s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60;
	}

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		if (button == 0) for (int i = 0; i < SuitType.values().length; i++) if (over(mx, my, 8, 31 + i * STEP, 84, LINE)) {
			press(i);
			click();
			return true;
		}
		return super.mouseClicked(mx, my, button);
	}

	@Override
	public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
		if (over(mx, my, 98, 30, 110, 118) && handler.getCursorStack().isEmpty()) {
			yaw += (float) dx * 1.4f;
			spin = (float) dx * .4f;
			return true;
		}
		return super.mouseDragged(mx, my, button, dx, dy);
	}
}
