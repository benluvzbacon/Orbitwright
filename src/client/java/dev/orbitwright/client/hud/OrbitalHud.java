package dev.orbitwright.client.hud;

import dev.orbitwright.client.cinema.Director;
import dev.orbitwright.client.render.PodRenderer;
import dev.orbitwright.client.screen.Ui;
import dev.orbitwright.entity.OrbitalPodEntity;
import dev.orbitwright.orbital.Descent;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.Camera;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** Points at the pilot's own delivery: where to look in the sky, how high it is and how long it still takes. */
public final class OrbitalHud {
	public static void render(DrawContext ctx, float delta) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.player == null || mc.options.hudHidden || Director.clean() || mc.currentScreen != null) return;
		for (OrbitalPodEntity e : PodRenderer.PODS) {
			if (e.ownerId() != mc.player.getId() || e.isRemoved()) continue;
			OrbitalPodEntity.Phase phase = e.phase();
			if (phase != OrbitalPodEntity.Phase.APPROACH && phase != OrbitalPodEntity.Phase.OPENING && phase != OrbitalPodEntity.Phase.READY) continue;
			boolean falling = phase == OrbitalPodEntity.Phase.APPROACH;
			float t = e.clock(delta);
			Vec3d p = e.getLerpedPos(delta).add(e.offset(delta)).add(0, 2.4, 0);
			int w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight(), c = falling ? t > Descent.RETRO ? 0xFFFF7A50 : Ui.GOLD : Ui.GREEN;
			float in = falling ? MathHelper.clamp(t / 12, 0, 1) : 1;
			float[] s = Projection.screen(p);
			boolean on = s != null && s[0] > 26 && s[1] > 20 && s[0] < w - 26 && s[1] < h - 46;
			Camera cam = mc.gameRenderer.getCamera();
			Vec3d d = p.subtract(cam.getPos());
			Text name = Text.translatable("hud.orbitwright.package"), line = falling ? Text.translatable("hud.orbitwright.package_eta", Math.max(0, (int) e.offset(delta).y), String.format("%.0f", Math.ceil((Descent.TIME - t) / 20)))
					: Text.translatable(phase == OrbitalPodEntity.Phase.READY ? "hud.orbitwright.package_enter" : "hud.orbitwright.package_opening", (int) d.length());
			float x, y;
			if (on) {
				x = s[0];
				y = s[1];
				if (!falling && d.length() < 3.5) return;
				float r = 7 + 14 * (1 - in);
				for (int i = 0; i < 4; i++) {
					float ax = i < 2 ? -1 : 1, ay = i % 2 == 0 ? -1 : 1;
					Ui.line(ctx, x + ax * r, y + ay * r, x + ax * r * .45f, y + ay * r, .9f, Ui.fade(c, in));
					Ui.line(ctx, x + ax * r, y + ay * r, x + ax * r, y + ay * r * .45f, .9f, Ui.fade(c, in));
				}
				y += 12;
			} else {
				// left/up in the picture, also for what is behind
				double sx = -d.dotProduct(new Vec3d(cam.getDiagonalPlane())), sy = -d.dotProduct(new Vec3d(cam.getVerticalPlane())), l = Math.max(1e-3, Math.hypot(sx, sy));
				float ux = (float) (sx / l), uy = (float) (sy / l), r = Math.min(w, h) * .34f, push = 2 * MathHelper.sin(t * .4f);
				x = w / 2f + ux * r;
				y = h / 2f + uy * r;
				Ui.line(ctx, x + ux * (9 + push) - uy * 6, y + uy * (9 + push) + ux * 6, x + ux * (15 + push), y + uy * (15 + push), 1.2f, Ui.fade(c, in));
				Ui.line(ctx, x + ux * (9 + push) + uy * 6, y + uy * (9 + push) - ux * 6, x + ux * (15 + push), y + uy * (15 + push), 1.2f, Ui.fade(c, in));
				y -= 6;
			}
			Ui.centred(ctx, name, x, y, Ui.fade(c, in), .8f);
			Ui.centred(ctx, line, x, y + 9, Ui.fade(Ui.PALE, in), .7f);
			ctx.draw();
			return;
		}
	}
}
