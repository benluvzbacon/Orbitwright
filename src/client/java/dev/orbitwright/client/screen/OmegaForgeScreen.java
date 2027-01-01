package dev.orbitwright.client.screen;

import dev.orbitwright.block.entity.OmegaForgeBlockEntity;
import dev.orbitwright.block.entity.OmegaForgeBlockEntity.Stage;
import dev.orbitwright.block.entity.OmegaForgeBlockEntity.Status;
import dev.orbitwright.recipe.CountedIngredient;
import dev.orbitwright.recipe.StrategicRecipe;
import dev.orbitwright.screen.MachineScreenHandlers;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.recipe.RecipeEntry;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

import java.util.List;
import java.util.Locale;

/** Projects on the left; what the chosen one needs, where the work stands and the hoppers on the right. */
public final class OmegaForgeScreen extends OwScreen<MachineScreenHandlers.OmegaForge> {
	private static final int ROW = 19;
	private List<RecipeEntry<StrategicRecipe>> projects = List.of();

	public OmegaForgeScreen(MachineScreenHandlers.OmegaForge handler, PlayerInventory inv, Text title) {
		super(handler, inv, title, 330, 236);
	}

	@Override
	protected void init() {
		super.init();
		projects = OmegaForgeBlockEntity.recipes(client.world);
		OmegaForgeBlockEntity be = handler.machine;
		button(252, 87, 70, 15, () -> tr(be.busy() ? "omega.abort" : "omega.start"), 0x5FD8FF, () -> true, () -> be.busy() || be.status() == Status.READY, () -> press(be.busy() ? OmegaForgeBlockEntity.ABORT : OmegaForgeBlockEntity.START));
		button(262, 135, 60, 11, () -> tr(be.repeats() ? "omega.repeat_on" : "omega.repeat_off"), 0x6BFF9C, () -> true, () -> true, () -> press(OmegaForgeBlockEntity.REPEAT));
	}

	private static String key(Enum<?> e) {
		return e.name().toLowerCase(Locale.ROOT);
	}

	@Override
	protected void draw(DrawContext ctx, float mx, float my, float delta) {
		OmegaForgeBlockEntity be = handler.machine;
		RecipeEntry<StrategicRecipe> now = be.recipe();
		box(ctx, 5, 19, 138, 212, tr("omega.projects"));
		for (int i = 0; i < projects.size(); i++) {
			float y = 31 + i * ROW;
			ItemStack out = projects.get(i).value().result();
			boolean sel = now != null && now.id().equals(projects.get(i).id()), in = mx >= 8 && mx < 140 && my >= y && my < y + ROW - 1;
			Ui.panel(ctx, 8, y, 131, ROW - 1.5f, 4, sel ? 0xB01C5A7C : in && !be.busy() ? 0x90184258 : 0x50123040, sel ? Ui.CYAN : 0x503A8AB0);
			ctx.draw();
			ctx.drawItemWithoutEntity(out, 11, (int) y + 1);
			Ui.fit(ctx, out.getName(), 31, y + 2, 104, sel ? 0xFFFFFFFF : Ui.PALE, .82f);
			int made = be.finished().getOrDefault(projects.get(i).id().toString(), 0);
			Ui.text(ctx, tr("omega.cost", Ui.number(projects.get(i).value().energy())), 31, y + 10.5f, Ui.DIM, .62f);
			if (made > 0) Ui.right(ctx, tr("omega.made", made), 136, y + 10.5f, Ui.GREEN, .62f);
			else if (out.getCount() > 1) Ui.right(ctx, Text.literal("x" + out.getCount()), 136, y + 10.5f, Ui.DIM, .62f);
		}
		box(ctx, 147, 19, 178, 38, tr("materials"));
		if (now == null) Ui.text(ctx, tr("omega.select"), 153, 40, Ui.GOLD, .85f);
		else {
			int i = 0;
			for (CountedIngredient c : now.value().ingredients()) {
				int have = 0;
				for (int s = 0; s < OmegaForgeBlockEntity.INPUTS; s++) if (c.ingredient().test(be.getStack(s))) have += be.getStack(s).getCount();
				need(ctx, c.display(), be.busy() ? c.count() : have, c.count(), 151 + i++ * 21, 32, mx, my);
			}
			Ui.right(ctx, tr("needs", Ui.number(now.value().energy()), now.value().time() / 20), 321, 21.5f, Ui.DIM, .72f);
		}
		// ---- the five stages
		box(ctx, 147, 59, 178, 46, tr("omega.progress"));
		float p = be.progress(delta), x = 152;
		for (Stage s : Stage.ALL) {
			float w = 168 * s.part;
			boolean here = be.busy() && be.stage() == s;
			Ui.bar(ctx, x, 71, w - 2, 6, be.busy() ? MathHelper.clamp((p - s.from()) / s.part, 0, 1) : 0, Math.max(3, (int) (w / 5)), here ? 0xFF9FF0FF : 0xFF3FA0D0);
			if (here) Ui.rect(ctx, x, 79, w - 2, 1, Ui.CYAN);
			x += w;
		}
		Status st = be.status();
		int c = st == Status.NO_POWER || st == Status.BLOCKED ? Ui.RED : st == Status.MISSING ? Ui.GOLD : st == Status.READY ? Ui.GREEN : Ui.CYAN;
		Ui.fit(ctx, be.busy() && be.running() ? tr("omega.stage." + key(be.stage())) : tr("omega.status." + key(st)), 152, 82.5f, 96, c, .85f);
		if (be.busy()) {
			Ui.right(ctx, Text.literal(String.format(Locale.ROOT, "%.1f %%", p * 100)), 321, 61, Ui.PALE, .8f);
			Ui.text(ctx, tr("omega.draw", Ui.number(be.draw())), 152, 92, Ui.DIM, .7f);
			if (now != null) Ui.text(ctx, tr("omega.left", (int) (now.value().time() * (1 - p) / 20)), 152, 98.5f, Ui.DIM, .7f);
		} else Ui.text(ctx, tr("omega.power", Ui.number(be.stored()), Ui.number(be.capacity())), 152, 95, Ui.DIM, .7f);
		box(ctx, 147, 107, 178, 42, null);
		for (int i = 0; i < 3; i++) {
			int k = Ui.mix(0x50406878, Ui.CYAN, MathHelper.clamp(p * 3 - i, 0, 1));
			Ui.line(ctx, 264 + i * 7, 113, 269 + i * 7, 120, 1.3f, k);
			Ui.line(ctx, 269 + i * 7, 120, 264 + i * 7, 127, 1.3f, k);
		}
		box(ctx, 147, 151, 178, 80, null);
		power(ctx, 316, 154, 6, 74, be.stored(), be.capacity(), mx, my);
	}

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		if (button == 0 && !handler.machine.busy() && over(mx, my, 8, 31, 131, projects.size() * ROW)) {
			press((int) ((my - y - 31) / ROW));
			click();
			return true;
		}
		return super.mouseClicked(mx, my, button);
	}
}
