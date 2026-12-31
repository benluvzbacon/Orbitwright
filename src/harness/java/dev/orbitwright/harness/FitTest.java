package dev.orbitwright.harness;

import dev.orbitwright.client.suit.SuitAnim;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
import net.minecraft.client.option.Perspective;
import net.minecraft.world.GameMode;
import org.lwjgl.glfw.GLFW;

/** Does the armour enclose the player's own model: while it closes, when standing, moving, crouching, flying and under ordinary armour? */
final class FitTest extends Script {
	private final int from, to;

	FitTest(int from, int to) {
		this.from = from;
		this.to = to;
	}

	private int skin() {
		ticks(1);
		return call(() -> TestSkin.visible(mc));
	}

	private boolean closed() {
		return call(() -> {
			for (SuitSlot s : SuitSlot.VALUES) if (!SuitAnim.of(me()).covers(s)) return false;
			return true;
		});
	}

	@Override
	void play() {
		create("fit", true, GameMode.CREATIVE);
		cmd("time set 6000");
		hud(false);
		run(() -> mc.options.getFov().setValue(35));
		for (int i = from; i < to; i++) {
			SuitType t = SuitType.values()[i];
			boolean slim = i % 2 == 1;
			run(() -> TestSkin.use(mc, slim));
			pilot(p -> {
				dev.orbitwright.suit.SuitManager.setLoadout(p, dev.orbitwright.suit.SuitLoadout.EMPTY);
				return null;
			});
			cmd("clear @s");
			cmd("tp @s 0 -60 0 0 0");
			view(Perspective.THIRD_PERSON_FRONT);
			until(60, () -> !SuitAnim.of(me()).touches(SuitSlot.HELMET) && !SuitAnim.of(me()).touches(SuitSlot.LEFT_LEG) && !SuitAnim.of(me()).touches(SuitSlot.CHEST));
			int bare = skin();
			for (int k = 0; k < 40 && bare < 2000; k++) bare = skin();          // on a busy computer the first picture can still be empty
			cmd("item replace entity @s armor.chest with diamond_chestplate");
			cmd("item replace entity @s armor.head with diamond_helmet");
			server(s -> {
				var p = s.getPlayerManager().getPlayerList().getFirst();
				s.getCommandManager().executeWithPrefix(p.getCommandSource().withLevel(4).withSilent(), "orbitwright suit @s " + t.key);
				return null;
			});
			until(40, () -> SuitAnim.of(me()).touches(SuitSlot.CHEST));
			StringBuilder seen = new StringBuilder();
			int closedAfter = -1, late = 0;
			for (int k = 0; k < 16; k++) {
				if (k < 10 ? k % 2 == 0 : k % 6 == 0) shot(t.key + "_up" + (k < 10 ? "0" : "") + k);
				boolean closed = closed();                                    // asked first: the frame is at least as far along
				int n = skin();
				seen.append(n).append(' ');
				if (closed) {
					if (closedAfter < 0) closedAfter = k;
					late = Math.max(late, n);
				}
			}
			check(t.key + ": skin is gone once the under-layer has closed", closedAfter >= 0 && late == 0 && bare > 2000, "bare " + bare + ", closed after sample " + closedAfter + ", skin pixels " + seen);
			ticks(8);
			int worst = 0;
			shot(t.key + "_front");
			for (int yaw = 0; yaw < 360; yaw += 90) {
				look(yaw, yaw % 180 == 0 ? 25 : -25);
				ticks(2);
				worst = Math.max(worst, skin());
			}
			look(0, 0);
			key(GLFW.GLFW_KEY_LEFT_SHIFT, true);
			ticks(6);
			worst = Math.max(worst, skin());
			shot(t.key + "_sneak");
			key(GLFW.GLFW_KEY_LEFT_SHIFT, false);
			key(GLFW.GLFW_KEY_W, true);
			key(GLFW.GLFW_KEY_LEFT_CONTROL, true);
			for (int k = 0; k < 6; k++) {
				ticks(2);
				worst = Math.max(worst, skin());
				if (k == 5) shot(t.key + "_run");
			}
			key(GLFW.GLFW_KEY_LEFT_CONTROL, false);
			key(GLFW.GLFW_KEY_W, false);
			view(Perspective.THIRD_PERSON_BACK);
			ticks(12);
			worst = Math.max(worst, skin());
			shot(t.key + "_back");
			tap(GLFW.GLFW_KEY_SPACE);
			tap(GLFW.GLFW_KEY_SPACE);
			hold(GLFW.GLFW_KEY_SPACE, 12);
			worst = Math.max(worst, skin());
			key(GLFW.GLFW_KEY_W, true);
			ticks(16);
			worst = Math.max(worst, skin());
			shot(t.key + "_fly");
			key(GLFW.GLFW_KEY_W, false);
			check(t.key + ": no skin or armour pokes through in any pose", worst == 0, "most skin pixels " + worst + (slim ? ", slim arms" : ", wide arms"));
			view(Perspective.FIRST_PERSON);
			run(() -> mc.options.getFov().setValue(70));
			cmd("clear @s");
			hud(true);
			ticks(12);
			check(t.key + ": own arm is fully armoured", skin() == 0, "");
			shot(t.key + "_fp");
			if (t.has(dev.orbitwright.suit.Ability.PULSARS)) {
				key(GLFW.GLFW_KEY_R, true);
				ticks(14);
				shot(t.key + "_aim");
				key(GLFW.GLFW_KEY_R, false);
			}
			hud(false);
			run(() -> mc.options.getFov().setValue(35));
			view(Perspective.THIRD_PERSON_FRONT);
			cmd("tp @s 0 -60 0 0 0");
			ticks(8);
			run(() -> TestSkin.active = null);
			tap(GLFW.GLFW_KEY_N);
			ticks(10);
			shot(t.key + "_mask");
		}
		run(() -> TestSkin.active = null);
	}
}
