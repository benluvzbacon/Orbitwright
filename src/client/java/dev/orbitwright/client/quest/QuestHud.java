package dev.orbitwright.client.quest;

import dev.orbitwright.client.cinema.Cinema;
import dev.orbitwright.client.control.OwKeys;
import dev.orbitwright.client.screen.Ui;
import dev.orbitwright.config.OwConfig;
import dev.orbitwright.quest.QuestLog;
import dev.orbitwright.quest.Quests;
import dev.orbitwright.registry.ModItems;
import dev.orbitwright.registry.ModSounds;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.toast.Toast;
import net.minecraft.client.toast.ToastManager;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** The next step in the corner of the screen, and the message when a quest is done. */
public final class QuestHud {
	private static final Set<String> KNOWN = new HashSet<>();
	private static QuestLog seen;
	private static Quests.Quest next;
	private static int waiting;
	private static float show, before, flash;

	public static void tick(MinecraftClient mc) {
		if (mc.player == null) {
			if (seen != null) QuestScreen.forget();
			seen = null;
			next = null;
			KNOWN.clear();
			return;
		}
		while (OwKeys.QUESTS.wasPressed()) if (mc.currentScreen == null) QuestScreen.open();
		QuestLog log = QuestLog.of(mc.player);
		if (log != seen) {
			Quests.Quest was = next;
			seen = log;
			next = log.next();
			waiting = (int) Quests.ALL.values().stream().filter(log::waiting).count();
			if (next != was) flash = 1;
			List<Quests.Quest> fresh = new ArrayList<>();
			for (String id : log.done()) if (KNOWN.add(id) && Quests.get(id) != null) fresh.add(Quests.get(id));
			if (mc.player.age > 60 && !fresh.isEmpty()) {
				if (mc.currentScreen instanceof QuestScreen) mc.getSoundManager().play(PositionedSoundInstance.master(ModSounds.QUEST_DONE, 1f, .8f));      // the book shows it already
				else mc.getToastManager().add(new Done(fresh));
			}
		}
		before = show;
		boolean on = OwConfig.get().hud.questTracker && (next != null || waiting > 0) && Cinema.of(mc.player) == null && !mc.player.isSpectator();
		show = MathHelper.clamp(show + (on ? .08f : -.15f), 0, 1);
		flash = Math.max(0, flash - .03f);
	}

	public static void render(DrawContext ctx, float delta) {
		MinecraftClient mc = MinecraftClient.getInstance();
		float a = MathHelper.lerp(delta, before, show);
		if (a < .02f || mc.player == null || seen == null || mc.options.hudHidden || mc.getDebugHud().shouldShowDebugHud() || mc.currentScreen instanceof QuestScreen) return;
		Quests.Quest q = next;
		int color = q == null ? Ui.GOLD : Quests.CHAPTERS.stream().filter(c -> c.id().equals(q.chapter())).findFirst().orElseThrow().color();
		List<Text> lines = new ArrayList<>();
		List<Integer> colors = new ArrayList<>();
		if (q != null) for (int i = 0; i < q.tasks().size(); i++) {
			Quests.Task t = q.tasks().get(i);
			int have = seen.progress(q, i), goal = t.item() == null ? 1 : t.count();
			lines.add(goal > 1 ? t.title().append("  " + have + " / " + goal) : t.title());
			colors.add(have >= goal ? 0xFF6BFF9C : 0xFFC4DCE6);
		}
		Text hint = waiting > 0 ? Text.translatable("screen.orbitwright.quests.reward_ready", OwKeys.QUESTS.getBoundKeyLocalizedText()) : Text.translatable("screen.orbitwright.quests.open", OwKeys.QUESTS.getBoundKeyLocalizedText());
		Text title = q == null ? Text.translatable("screen.orbitwright.quests.title") : q.title();
		float w = Math.max(Ui.font().getWidth(title) * .85f + 25, Ui.font().getWidth(hint) * .6f + 12);
		for (Text t : lines) w = Math.max(w, Ui.font().getWidth(t) * .7f + 29);
		float h = 22 + lines.size() * 8 + 8, x = 5 - (1 - a) * (w + 10), y = 5;
		Ui.gradient(ctx, x, y, w + 8, h, Ui.fade(0xFF060E18, .72f * a), Ui.fade(0xFF060E18, .28f * a));
		if (flash > 0) Ui.gradient(ctx, x, y, w + 8, h, Ui.fade(color, .5f * flash * a), 0);
		Ui.rect(ctx, x, y, 1.6f, h, Ui.fade(color, a));
		MatrixStack m = ctx.getMatrices();
		m.push();
		m.translate(x + 5, y + 4, 0);
		m.scale(.8f, .8f, 1);
		ctx.drawItem(new ItemStack(q == null ? ModItems.QUEST_BOOK : q.icon()), 0, 0);
		m.pop();
		Ui.text(ctx, title, x + 22, y + 7, Ui.fade(0xFFFFFFFF, a), .85f);
		float ty = y + 20;
		for (int i = 0; i < lines.size(); i++, ty += 8) {
			Ui.rect(ctx, x + 19, ty + 1.6f, 2.2f, 2.2f, Ui.fade(colors.get(i), a));
			Ui.text(ctx, lines.get(i), x + 24, ty, Ui.fade(colors.get(i), a), .7f);
		}
		Ui.text(ctx, hint, x + 6, ty + 2, Ui.fade(waiting > 0 ? Ui.GOLD : 0xFF7FA0B0, a), .6f);
		ctx.draw();
	}

	/** Slides in at the top right, like the messages of the game itself. */
	private static final class Done implements Toast {
		private final List<Quests.Quest> quests;
		private boolean heard;

		private Done(List<Quests.Quest> quests) {
			this.quests = quests;
		}

		@Override
		public Visibility draw(DrawContext ctx, ToastManager manager, long time) {
			@Nullable Quests.Quest one = quests.size() == 1 ? quests.getFirst() : null;
			int color = one == null ? Ui.GOLD : Quests.CHAPTERS.stream().filter(c -> c.id().equals(one.chapter())).findFirst().orElseThrow().color();
			float glow = MathHelper.clamp(1 - time / 900f, 0, 1);
			Ui.panel(ctx, 2, 1, getWidth() - 3, getHeight() - 2, 6, 0xF2060E18, Ui.mix(color, 0xFFFFFFFF, glow));
			Ui.gradient(ctx, 8, 2, getWidth() - 10, getHeight() - 4, Ui.fade(color, .30f + .5f * glow), 0);
			Text head = one == null ? Text.translatable("screen.orbitwright.quests.done_many", quests.size()) : Text.translatable("screen.orbitwright.quests.done");
			Ui.text(ctx, head, 31, 7, Ui.GOLD, .75f);
			Ui.fit(ctx, one == null ? Text.translatable("screen.orbitwright.quests.reward_ready", OwKeys.QUESTS.getBoundKeyLocalizedText()) : one.title(), 31, 17, getWidth() - 40, 0xFFFFFFFF, .95f);
			ctx.drawItem(new ItemStack(one == null ? ModItems.QUEST_BOOK : one.icon()), 9, 8);
			if (!heard && time > 0) {
				heard = true;
				manager.getClient().getSoundManager().play(PositionedSoundInstance.master(ModSounds.QUEST_DONE, 1f, .8f));
			}
			return time >= 4500 * manager.getNotificationDisplayTimeMultiplier() ? Visibility.HIDE : Visibility.SHOW;
		}
	}

	private QuestHud() {}
}
