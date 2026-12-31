package dev.orbitwright.client.screen;

import dev.orbitwright.block.entity.FabricatorBlockEntity;
import dev.orbitwright.recipe.CountedIngredient;
import dev.orbitwright.recipe.FabricatingRecipe;
import dev.orbitwright.screen.MachineScreenHandlers;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.recipe.RecipeEntry;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

import java.util.List;

public final class FabricatorScreen extends OwScreen<MachineScreenHandlers.Fabricator> {
	private static final int ROW = 18, ROWS = 10;
	private float scroll, goal;
	private List<RecipeEntry<FabricatingRecipe>> recipes = List.of();

	public FabricatorScreen(MachineScreenHandlers.Fabricator handler, PlayerInventory inv, Text title) {
		super(handler, inv, title, 300, 222);
	}

	@Override
	protected void init() {
		super.init();
		recipes = FabricatorBlockEntity.recipes(client.world);
	}

	private float max() {
		return Math.max(0, recipes.size() * ROW - ROWS * ROW);
	}

	@Override
	protected void draw(DrawContext ctx, float mx, float my, float delta) {
		FabricatorBlockEntity be = handler.machine;
		RecipeEntry<FabricatingRecipe> current = be.recipe();
		scroll += (goal - scroll) * .35f;
		box(ctx, 5, 19, 118, 198, tr("blueprints"));
		ctx.draw();
		ctx.enableScissor(x + 6, y + 31, x + 122, y + 31 + ROWS * ROW);
		for (int i = 0; i < recipes.size(); i++) {
			float ry = 31 + i * ROW - scroll;
			if (ry < 31 - ROW || ry > 31 + ROWS * ROW) continue;
			ItemStack out = recipes.get(i).value().result();
			boolean sel = current != null && current.id().equals(recipes.get(i).id()), in = mx >= 8 && mx < 116 && my >= ry && my < ry + ROW - 1 && my > 31 && my < 31 + ROWS * ROW;
			Ui.panel(ctx, 8, ry, 107, ROW - 1.5f, 3, sel ? 0xB01C5A7C : in ? 0x90184258 : 0x50123040, sel ? Ui.CYAN : in ? 0xB03A8AB0 : 0x503A8AB0);
			ctx.draw();
			ctx.drawItemWithoutEntity(out, 10, (int) ry);
			Ui.fit(ctx, out.getName(), 29, ry + 4.5f, out.getCount() > 1 ? 70 : 83, sel ? 0xFFFFFFFF : Ui.PALE, .82f);
			if (out.getCount() > 1) Ui.right(ctx, Text.literal("x" + out.getCount()), 113, ry + 4.5f, Ui.DIM, .82f);
		}
		ctx.draw();
		ctx.disableScissor();
		if (max() > 0) {
			float h = ROWS * ROW, bar = h * h / (recipes.size() * ROW);
			Ui.rect(ctx, 118, 31, 2, h, 0x30406878);
			Ui.rect(ctx, 118, 31 + (h - bar) * scroll / max(), 2, bar, Ui.CYAN);
		}
		box(ctx, 127, 19, 168, 38, tr("materials"));
		if (current == null) Ui.text(ctx, tr("select_blueprint"), 133, 38, Ui.GOLD, .85f);
		else {
			int i = 0;
			for (CountedIngredient c : current.value().ingredients()) need(ctx, c.display(), c.countIn(be) - (c.ingredient().test(be.getStack(FabricatorBlockEntity.OUTPUT)) ? be.getStack(FabricatorBlockEntity.OUTPUT).getCount() : 0), c.count(), 131 + i++ * 18, 31, mx, my);
			Ui.right(ctx, tr("needs", Ui.number(current.value().energy()), current.value().time() / 20), 291, 21.5f, Ui.DIM, .72f);
		}
		box(ctx, 127, 59, 168, 72, null);
		float p = be.progress(delta);
		for (int i = 0; i < 6; i++) {                                     // printing progress runs towards the output
			float on = MathHelper.clamp(p * 6 - i, 0, 1), ax = 201 + i * 8;
			int c = Ui.mix(0x50406878, Ui.CYAN, on);
			Ui.line(ctx, ax, 80, ax + 6, 88, 1.4f, c);
			Ui.line(ctx, ax + 6, 88, ax, 96, 1.4f, c);
		}
		Ui.centred(ctx, be.running() ? Text.literal(MathHelper.floor(p * 100) + "%") : tr("output"), 266, 102, be.running() ? Ui.CYAN : Ui.DIM, .8f);
		if (be.running()) Ui.arc(ctx, 266, 88, 14.5f, 1.2f, 0, 360 * p, Ui.CYAN);
		power(ctx, 284, 63, 6, 64, be.stored(), be.capacity(), mx, my);
		box(ctx, 127, 134, 168, 83, null);
	}

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		if (button == 0 && over(mx, my, 8, 31, 107, ROWS * ROW)) {
			int i = (int) ((my - y - 31 + scroll) / ROW);
			if (i >= 0 && i < recipes.size()) {
				press(i);
				click();
				return true;
			}
		}
		return super.mouseClicked(mx, my, button);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double h, double v) {
		if (over(mx, my, 5, 19, 118, 198)) {
			goal = MathHelper.clamp(goal - (float) v * ROW * 1.5f, 0, max());
			return true;
		}
		return super.mouseScrolled(mx, my, h, v);
	}
}
