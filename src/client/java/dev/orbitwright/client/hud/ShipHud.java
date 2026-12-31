package dev.orbitwright.client.hud;

import dev.orbitwright.client.control.OwKeys;
import dev.orbitwright.client.screen.Ui;
import dev.orbitwright.client.ship.ShipFlight;
import dev.orbitwright.config.OwConfig;
import dev.orbitwright.entity.StarshipEntity;
import dev.orbitwright.space.Journey;
import dev.orbitwright.space.Space;
import dev.orbitwright.space.Voyage;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** Projected onto the windscreen of the shuttle; with a helmet on, only what the helmet does not show already. */
public final class ShipHud {
	private static float on, lastOn, speed, lastSpeed;
	private static int aboard;

	private static Text tr(String key, Object... args) {
		return Text.translatable("ship.orbitwright." + key, args);
	}

	public static void tick(MinecraftClient mc) {
		StarshipEntity s = StarshipEntity.of(mc.player);
		lastOn = on;
		lastSpeed = speed;
		on = MathHelper.clamp(on + (s != null ? .06f : -.2f), 0, 1);
		aboard = s == null ? 0 : aboard + 1;
		if (aboard == 1) mc.inGameHud.setOverlayMessage(Text.empty(), false);           // "Press Shift to dismount" is not true in the air
		if (s != null) speed += ((float) s.speed() * 20 - speed) * .3f;
		else speed = 0;
	}

	public static void render(DrawContext ctx, float delta) {
		MinecraftClient mc = MinecraftClient.getInstance();
		ClientPlayerEntity p = mc.player;
		StarshipEntity s = StarshipEntity.of(p);
		float in = MathHelper.lerp(delta, lastOn, on);
		if (p != null && s == null && mc.targetedEntity instanceof StarshipEntity near && !mc.options.hudHidden && near.landed() && near.getPassengerList().size() < 5)
			Ui.centred(ctx, tr("board", key(mc.options.useKey)), ctx.getScaledWindowWidth() / 2f, ctx.getScaledWindowHeight() / 2f + 14, Ui.fade(Ui.PALE, .85f), .75f);
		if (s == null || in < .02f || mc.options.hudHidden || !OwConfig.get().hud.visible) return;
		float w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight(), a = in * .92f;
		boolean helmet = mc.options.getPerspective().isFirstPerson() && OwHud.worn(p);
		ctx.getMatrices().push();
		ctx.getMatrices().translate(.6f, .7f, 0);
		Ui.ink = true;
		try {
			draw(ctx, p, s, w, h, a, delta, helmet);
			ctx.draw();
		} finally {
			Ui.ink = false;
			ctx.getMatrices().pop();
		}
		draw(ctx, p, s, w, h, a, delta, helmet);
		ctx.draw();
	}

	private static void draw(DrawContext ctx, ClientPlayerEntity p, StarshipEntity s, float w, float h, float a, float delta, boolean helmet) {
		int main = Ui.fade(Ui.CYAN, a), dim = Ui.fade(Ui.CYAN, a * .45f), gold = Ui.fade(Ui.GOLD, a);
		Space.Zone zone = Space.zone(s);
		boolean loose = zone == Space.Zone.ORBIT || zone == Space.Zone.DEEP, landed = !loose && s.landed(), pilot = s.pilot() == p;
		float v = MathHelper.lerp(delta, lastSpeed, speed);
		String mode = landed ? "landed" : zone == Space.Zone.DEEP && v > 110 ? "warp" : s.boosting() ? "boost" : v > 8 ? "cruise" : "hover";
		Text state = zone == Space.Zone.DEEP && pilot && ShipFlight.guided() && v <= 110 ? tr("guide") : pilot ? tr(mode) : tr("passenger");
		int accent = s.boosting() || mode.equals("warp") ? gold : main;
		if (helmet) {                                                        // its own gauges are in the corners already
			Ui.centred(ctx, state, w / 2, h - 98, accent, .85f);
			Ui.centred(ctx, zone == Space.Zone.DEEP ? tr("speed", Math.round(v)) : tr("speed", Math.round(v)).copy().append("     ").append(tr("altitude", Math.round(s.getY()))), w / 2, h - 87, main, .8f);
		} else {                                                             // speed on the left, height on the right of the hot bar
			float x = w / 2 - 132, y = h - 40, top = zone == Space.Zone.DEEP ? 200 : 110;
			dial(ctx, x, y, Math.min(1, v / top), accent, dim);
			for (int i = 0; i <= 6; i++) {
				float t = (225 + i * 45) * MathHelper.RADIANS_PER_DEGREE;
				Ui.line(ctx, x + MathHelper.sin(t) * 16, y - MathHelper.cos(t) * 16, x + MathHelper.sin(t) * 18.5f, y - MathHelper.cos(t) * 18.5f, .8f, dim);
			}
			Ui.centred(ctx, Text.literal(Integer.toString(Math.round(v))), x, y - 6, main, 1.1f);
			Ui.centred(ctx, tr("speed", ""), x, y + 5, dim, .55f);
			Ui.centred(ctx, state, x, y + 20, accent, .7f);
			x = w / 2 + 132;
			boolean way = zone == Space.Zone.DEEP, out = way && p.getRotationVector().dotProduct(Voyage.heading(Voyage.progress(s.getPos()))) >= 0;
			double roof = zone == Space.Zone.MOON ? Journey.LUNAR_EDGE : StarshipEntity.top() + 60, at = way ? out ? Voyage.progress(s.getPos()) : 1 - Voyage.progress(s.getPos()) : s.getY() / roof;
			dial(ctx, x, y, (float) MathHelper.clamp(at, 0, 1), main, dim);
			Ui.centred(ctx, Text.literal(way ? Math.round(MathHelper.clamp(at, 0, 1) * 100) + "%" : Integer.toString((int) Math.round(s.getY()))), x, y - 6, main, way ? .95f : 1.1f);
			Ui.centred(ctx, way ? Text.translatable("place.orbitwright." + (out ? "moon" : "overworld")) : tr("altitude", ""), x, y + 5, dim, .55f);
		}
		// artificial horizon
		if (!landed && !loose && !helmet) {
			float roll = -MathHelper.lerp(delta, s.prevRoll, s.roll) * MathHelper.RADIANS_PER_DEGREE, cx = w / 2, cy = h * .42f, c = MathHelper.cos(roll), q = MathHelper.sin(roll);
			for (int i = -1; i <= 1; i += 2) {
				Ui.line(ctx, cx + i * 26 * c, cy + i * 26 * q, cx + i * 48 * c, cy + i * 48 * q, 1, dim);
				Ui.line(ctx, cx + i * 26 * c, cy + i * 26 * q, cx + i * 26 * c - q * 4, cy + i * 26 * q + c * 4, 1, dim);
			}
		}
		// where the ship really goes
		Vec3d move = new Vec3d(s.getX() - s.prevX, s.getY() - s.prevY, s.getZ() - s.prevZ);
		if (move.length() > .3 && pilot) {
			float[] at = Projection.screen(p.getCameraPosVec(delta).add(move.normalize().multiply(200)));
			if (at != null && at[0] > 10 && at[0] < w - 10 && at[1] > 10 && at[1] < h - 80) {
				Ui.arc(ctx, at[0], at[1], 4, 1, 0, 360, main);
				Ui.line(ctx, at[0] - 9, at[1], at[0] - 4, at[1], 1, main);
				Ui.line(ctx, at[0] + 4, at[1], at[0] + 9, at[1], 1, main);
				Ui.line(ctx, at[0], at[1] - 8, at[0], at[1] - 4, 1, main);
			}
		}
		if (!helmet) VoyageHud.render(ctx, p, w, h, a, Ui.CYAN, delta, p.age + delta);
		// what to press, as long as it is new
		float hint = MathHelper.clamp(landed ? 1 : loose ? 0 : (260 - aboard) / 30f, 0, 1) * a;
		if (hint > .03f && pilot) {
			var o = MinecraftClient.getInstance().options;
			float by = helmet ? h * .24f : zone == Space.Zone.MOON ? 52 : 26;
			Ui.centred(ctx, tr("keys_move", key(o.forwardKey), key(o.jumpKey), key(o.sneakKey)), w / 2, by, Ui.fade(Ui.PALE, hint), .75f);
			Ui.centred(ctx, tr("keys_boost", key(o.sprintKey), key(o.attackKey)).copy().append("     ").append(landed ? tr("keys_out", key(o.sneakKey)) : tr("keys_eject", key(OwKeys.FLIGHT))), w / 2, by + 10, Ui.fade(Ui.PALE, hint), .75f);
			if (zone == Space.Zone.AIR && p.getWorld().getRegistryKey() == net.minecraft.world.World.OVERWORLD) Ui.centred(ctx, tr("space", Math.round(StarshipEntity.top())), w / 2, by + 20, Ui.fade(Ui.CYAN, hint * .8f), .7f);
		}
	}

	/** Open at the bottom, filled clockwise. */
	private static void dial(DrawContext ctx, float x, float y, float part, int bright, int dim) {
		Ui.arc(ctx, x, y, 21, 1.2f, 225, 495, dim);
		if (part > .004f) Ui.arc(ctx, x, y, 21, 2.4f, 225, 225 + 270 * part, bright);
	}

	private static Text key(KeyBinding k) {
		return k.getBoundKeyLocalizedText();
	}

	private ShipHud() {}
}
