package dev.orbitwright.client.screen;

import dev.orbitwright.client.control.OwKeys;
import dev.orbitwright.registry.ModAttachments;
import dev.orbitwright.screen.SuitBayScreenHandler;
import dev.orbitwright.suit.*;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class SuitBayScreen extends OwScreen<SuitBayScreenHandler> {
	public SuitBayScreen(SuitBayScreenHandler handler, PlayerInventory inv, Text title) {
		super(handler, inv, title, 316, 222);
	}

	@Override
	protected void init() {
		super.init();
		button(238, 2, 72, 12, () -> tr("settings"), Ui.CYAN, () -> true, () -> true, () -> client.setScreen(new ConfigScreen(null)));
		button(162, 2, 72, 12, () -> tr("step_out"), Ui.GOLD, () -> !SuitLoadout.of(client.player).isEmpty(), () -> true, () -> {
			dev.orbitwright.client.control.Controls.send(dev.orbitwright.suit.SuitAction.STEP_OUT, true, 0);
			close();
		});
	}

	@Override
	protected void draw(DrawContext ctx, float mx, float my, float delta) {
		SuitLoadout l = SuitLoadout.of(client.player);
		SuitType suit = l.suit();
		box(ctx, 5, 19, 136, 116, null);
		for (SuitSlot s : SuitSlot.VALUES) {
			int[] p = SuitBayScreenHandler.SLOTS[s.ordinal()];
			boolean left = p[0] < 60, on = !l.get(s).isEmpty();
			float[] to = switch (s) {
				case HELMET -> new float[]{66, 38};
				case CHEST -> new float[]{66, 58};
				case LEFT_ARM -> new float[]{82, 66};
				case RIGHT_ARM -> new float[]{82, 50};
				case LEFT_LEG -> new float[]{78, 98};
				default -> new float[]{68, 98};
			};
			Ui.line(ctx, left ? p[0] + 18 : p[0] - 2, p[1] + 8, to[0], to[1], .6f, on ? 0x905FD8FF : 0x30467C98);
			Ui.centred(ctx, s.title(), p[0] + 8, p[1] + 17.5f, on ? Ui.CYAN : Ui.DIM, .5f);
		}
		ctx.draw();
		float turn = MathHelper.clamp((mx - 73) / 60, -1, 1) * 40, scale = client.player.getScale();
		Quaternionf rot = new Quaternionf().rotateZ(MathHelper.PI), pitch = new Quaternionf().rotateX(-MathHelper.clamp((my - 70) / 80, -1, 1) * 14 * MathHelper.RADIANS_PER_DEGREE);
		rot.mul(pitch);
		var p = client.player;
		float by = p.bodyYaw, yw = p.getYaw(), pt = p.getPitch(), hy = p.headYaw, ph = p.prevHeadYaw;
		p.bodyYaw = 180 + turn * .6f;
		p.setYaw(180 + turn);
		p.setPitch(MathHelper.clamp((my - 40) / 80, -1, 1) * 14);
		p.headYaw = p.prevHeadYaw = p.getYaw();
		InventoryScreen.drawEntity(ctx, 73, 114, 42 / Math.max(1, scale * .82f), new Vector3f(), rot, pitch, p);
		p.bodyYaw = by;
		p.setYaw(yw);
		p.setPitch(pt);
		p.headYaw = hy;
		p.prevHeadYaw = ph;

		box(ctx, 5, 139, 136, 78, tr("controls"));
		KeyBinding[] keys = {OwKeys.PULSAR_RIGHT, OwKeys.PULSAR_LEFT, OwKeys.COREBEAM, OwKeys.SPECIAL, OwKeys.FLIGHT, OwKeys.HOVER, OwKeys.TARGET, OwKeys.FACEPLATE, OwKeys.RECALL, OwKeys.STEP_OUT};
		for (int i = 0; i < keys.length; i++) {
			float y = 151 + i * 6.5f;
			Ui.fit(ctx, keys[i].getBoundKeyLocalizedText(), 10, y, 20, Ui.GOLD, .6f);
			Ui.fit(ctx, Text.translatable(keys[i].getTranslationKey()), 33, y, 104, Ui.PALE, .6f);
		}

		box(ctx, 145, 19, 166, 111, suit == null ? null : suit.title());
		if (suit == null) {
			Ui.text(ctx, tr("no_suit"), 151, 24, Ui.DIM, .85f);
			return;
		}
		int cap = SuitManager.capacity(p), energy = p.getAttachedOrElse(ModAttachments.ENERGY, 0);
		Ui.text(ctx, tr("energy"), 151, 33, Ui.DIM, .8f);
		Ui.right(ctx, Text.literal(String.format("%,d / %,d SE", energy, cap)), 305, 33, Ui.PALE, .8f);
		Ui.bar(ctx, 151, 42, 154, 4, cap == 0 ? 0 : energy / (float) cap, 32, energy < cap * .15 ? Ui.RED : Ui.CYAN);
		SuitUpgrades u = SuitManager.upgrades(p);
		String[][] rows = {
				{"armor", String.valueOf((int) p.getAttributeValue(EntityAttributes.GENERIC_ARMOR))},
				{"speed", suit.has(Ability.FLIGHT) ? Math.round(suit.flight.boost() * 20) + " m/s" : "-"},
				{"damage", suit.has(Ability.PULSARS) ? String.valueOf((int) (suit.weapons.pulsar() * (1 + .2 * u.pulsars()))) : "-"},
				{"recharge", Math.round(suit.reactor.recharge() * (1 + .25 * u.reactor())) + " SE/t"},
				{"levels", "R" + u.reactor() + " T" + u.thrusters() + " W" + u.pulsars() + " P" + u.plating()}};
		for (int i = 0; i < rows.length; i++) {
			Ui.text(ctx, tr(rows[i][0]), 151, 51 + i * 9, Ui.DIM, .78f);
			Ui.right(ctx, Text.literal(rows[i][1]), 305, 51 + i * 9, Ui.PALE, .78f);
		}
		Ui.text(ctx, tr("special"), 151, 96, Ui.DIM, .78f);
		Ui.right(ctx, Text.translatable(suit.special().key()), 305, 96, Ui.GOLD, .78f);
		Ui.wrap(ctx, Text.translatable("suit.orbitwright." + suit.key + ".info"), 151, 107, 154, Ui.DIM, .7f);
		box(ctx, 143, 134, 168, 83, null);
	}
}
