package dev.orbitwright.client.screen;

import dev.orbitwright.block.entity.ComputerBlockEntity;
import dev.orbitwright.client.ClientState;
import dev.orbitwright.client.suit.SuitRig;
import dev.orbitwright.registry.ModItems;
import dev.orbitwright.screen.MachineScreenHandlers;
import dev.orbitwright.suit.Ability;
import dev.orbitwright.suit.SuitType;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

public final class ComputerScreen extends OwScreen<MachineScreenHandlers.Computer> {
	private final ComputerBlockEntity be;
	private SuitType selected = SuitType.MK_2;

	public ComputerScreen(MachineScreenHandlers.Computer handler, PlayerInventory inv, Text title) {
		super(handler, inv, title, 320, 222);
		be = handler.machine;
		for (SuitType t : SuitType.values()) if (!ClientState.unlocked(t)) {
			selected = t;
			break;
		}
		if (be.researching() != null) selected = be.researching();
	}

	@Override
	protected void init() {
		super.init();
		button(228, 108, 60, 17, () -> tr("begin"), Ui.CYAN, () -> be.researching() == null && !ClientState.unlocked(selected), this::ready, () -> press(selected.ordinal()));
	}

	private boolean available(SuitType t) {
		return t.requires == null || ClientState.unlocked(t.requires);
	}

	private boolean ready() {
		return available(selected) && (client.player.isCreative() || be.getStack(0).isOf(ModItems.DATA_CHIP) && be.getStack(0).getCount() >= selected.researchChips);
	}

	@Override
	protected void draw(DrawContext ctx, float mx, float my, float delta) {
		box(ctx, 5, 19, 136, 124, tr("research"));
		for (SuitType t : SuitType.values()) {
			int i = t.ordinal();
			float bx = 9 + i % 2 * 65, by = 31 + i / 2 * 18.8f;
			boolean un = ClientState.unlocked(t), can = available(t), in = mx >= bx && my >= by && mx < bx + 62 && my < by + 18;
			int c = un ? Ui.GREEN : t == be.researching() ? Ui.GOLD : can ? Ui.CYAN : 0xFF56707E;
			Ui.panel(ctx, bx, by, 62, 18, 4, t == selected ? 0xB01C5A7C : in ? 0x80184258 : 0x50123040, Ui.fade(c, t == selected ? 1 : .6f));
			Ui.text(ctx, "MK " + t.number, bx + 5, by + 2, un || can ? Ui.PALE : 0xFF7F94A0, .9f);
			Ui.text(ctx, un ? tr("researched") : t == be.researching() ? tr("researching") : tr("chips", t.researchChips), bx + 5, by + 11, c, .6f);
			if (t == be.researching()) Ui.rect(ctx, bx + 1, by + 16.4f, 60 * be.progress(), 1.2f, Ui.GOLD);
		}
		box(ctx, 5, 146, 136, 71, tr("network"));
		if (be.generators + be.storages + be.consumers <= 1) Ui.text(ctx, tr("network_hint"), 11, 208, Ui.GOLD, .7f);
		row(ctx, 158, tr("generators"), be.generators + "  (" + Ui.number(be.networkOutput) + " SE/t)");
		row(ctx, 167, tr("storages"), String.valueOf(be.storages));
		row(ctx, 176, tr("consumers"), String.valueOf(be.consumers));
		row(ctx, 185, tr("gantry"), be.gantryPercent < 0 ? "-" : be.gantryPercent + "%");
		row(ctx, 194, tr("stored"), Ui.number(be.networkStored) + " / " + Ui.number(be.networkCapacity));
		Ui.bar(ctx, 11, 203, 124, 3, be.networkCapacity == 0 ? 0 : be.networkStored / (float) be.networkCapacity, 26, Ui.CYAN);

		box(ctx, 145, 19, 170, 111, selected.title());
		SuitRig rig = SuitRig.stand(selected);
		boolean un = ClientState.unlocked(selected);
		Ui.arc(ctx, 184, 74, 34, .7f, time() * 30, time() * 30 + 90, 0x505FD8FF);
		Ui.arc(ctx, 184, 74, 34, .7f, time() * 30 + 180, time() * 30 + 270, 0x505FD8FF);
		Ui.model(ctx, un ? rig : null, un ? null : rig, 184, 124, selected == SuitType.MK_44 ? 34 : 45, 200 + time() * 22, .85f, available(selected) ? 0x4FC8FF : 0xFF7A50);
		float y = Ui.wrap(ctx, Text.translatable("suit.orbitwright." + selected.key + ".info"), 226, 32, 86, Ui.PALE, .72f) + 3;
		MutableText list = Text.empty();
		for (Ability a : Ability.values()) if (selected.has(a) && a != Ability.HUD) list.append(list.getSiblings().isEmpty() ? "" : ", ").append(Text.translatable(a.key()));
		Ui.wrap(ctx, list, 226, y, 86, Ui.DIM, .6f);
		if (be.researching() != null) {
			Ui.text(ctx, tr("researching"), 226, 104, Ui.GOLD, .75f);
			Ui.bar(ctx, 226, 113, 60, 4, be.progress(), 14, Ui.GOLD);
			Ui.text(ctx, MathHelper.floor(be.progress() * 100) + "%", 226, 119, Ui.PALE, .75f);
		} else if (un) Ui.text(ctx, tr("researched"), 232, 113, Ui.GREEN, .85f);
		else {
			Text need = available(selected) ? Text.empty().append(tr("chips", selected.researchChips)).append(", " + Ui.number(selected.researchEnergy) + " SE") : tr("requires", "MK " + selected.requires.number);
			Ui.fit(ctx, need, 228, 100, 84, available(selected) ? Ui.GOLD : Ui.RED, .72f);
		}
		power(ctx, 149, 33, 5, 92, be.stored(), be.capacity(), mx, my);
		box(ctx, 147, 134, 168, 83, null);
	}

	private void row(DrawContext ctx, float y, Text name, String value) {
		Ui.text(ctx, name, 11, y, Ui.DIM, .78f);
		Ui.right(ctx, Text.literal(value), 135, y, Ui.PALE, .78f);
	}

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		if (button == 0) for (SuitType t : SuitType.values()) if (over(mx, my, 9 + t.ordinal() % 2 * 65, 31 + t.ordinal() / 2 * 18.8f, 62, 18)) {
			selected = t;
			click();
			return true;
		}
		return super.mouseClicked(mx, my, button);
	}
}
