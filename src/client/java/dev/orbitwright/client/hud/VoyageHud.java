package dev.orbitwright.client.hud;

import dev.orbitwright.client.screen.Ui;
import dev.orbitwright.client.space.Luna;
import dev.orbitwright.config.OwConfig;
import dev.orbitwright.moon.LunarScanner;
import dev.orbitwright.net.MoonPayload;
import dev.orbitwright.space.Cosmos;
import dev.orbitwright.space.Journey;
import dev.orbitwright.space.Space;
import dev.orbitwright.space.Voyage;
import dev.orbitwright.suit.SuitFlag;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3d;
import org.joml.Vector3f;

/** Course to the Moon, the way there, and what the scanner finds on the ground. */
final class VoyageHud {
	private static int burn;

	private static Text tr(String key, Object... args) {
		return Text.translatable("hud.orbitwright." + key, args);
	}

	static void tick(ClientPlayerEntity p) {
		burn = Journey.burning(p) ? burn + 1 : 0;
	}

	static void render(DrawContext ctx, ClientPlayerEntity p, float w, float h, float a, int color, float delta, float time) {
		Vec3d eye = p.getCameraPosVec(delta);
		switch (Space.zone(p)) {
			case AIR -> { }
			case ORBIT -> orbit(ctx, p, eye, w, h, a, color, time);
			case DEEP -> deep(ctx, eye, w, h, a, color, time);
			case MOON -> moon(ctx, p, eye, w, h, a, color);
		}
	}

	private static float[] at(Vec3d eye, Vector3f d) {
		return Projection.screen(eye.add(d.x * 500, d.y * 500, d.z * 500));
	}

	/** Corners around something in the sky, with one or two lines below. */
	private static boolean bracket(DrawContext ctx, float[] s, float r, float w, float h, int color, Text name, Text more) {
		if (s == null || s[0] < 0 || s[0] > w || s[1] < 20 || s[1] > h) return false;
		for (int i = -1; i <= 1; i += 2) for (int k = -1; k <= 1; k += 2) {
			Ui.line(ctx, s[0] + i * r, s[1] + k * r, s[0] + i * (r - 5), s[1] + k * r, .9f, color);
			Ui.line(ctx, s[0] + i * r, s[1] + k * r, s[0] + i * r, s[1] + k * (r - 5), .9f, color);
		}
		Ui.centred(ctx, name, s[0], s[1] + r + 3, color, .75f);
		if (more != null) Ui.centred(ctx, more, s[0], s[1] + r + 11, color, .6f);
		return true;
	}

	/** Where to turn when the goal is out of sight. */
	private static void pointer(DrawContext ctx, ClientPlayerEntity p, Vec3d to, float w, float h, int color) {
		Vec3d look = p.getRotationVector(), up = p.getRotationVector(p.getPitch() - 90, p.getYaw()), side = look.crossProduct(up);
		double x = to.dotProduct(side), y = -to.dotProduct(up), l = Math.sqrt(x * x + y * y);
		if (l < 1e-4) return;
		float dx = (float) (x / l), dy = (float) (y / l), r = Math.min(w, h) * .27f, cx = w / 2 + dx * r, cy = h / 2 + dy * r;
		Ui.quad(ctx, cx + dx * 7, cy + dy * 7, color, cx - dy * 4, cy + dx * 4, color, cx - dx * 2, cy - dy * 2, color, cx + dy * 4, cy - dx * 4, color);
	}

	private static void orbit(DrawContext ctx, ClientPlayerEntity p, Vec3d eye, float w, float h, float a, int color, float time) {
		boolean ready = p.getY() >= OwConfig.spaceAltitude() + 60;
		if (!ready || !Journey.flying(p)) return;
		Vector3f d = Journey.moon(p.getY());
		int main = Ui.fade(color, a);
		boolean seen = bracket(ctx, at(eye, d), 13 + MathHelper.sin(time * .15f), w, h, main, tr("moon_course"), tr("to_moon", Ui.number(Math.round((Cosmos.DISTANCE - Cosmos.EARTH - Cosmos.MOON) * Cosmos.KM / 100) * 100)));
		if (!seen) pointer(ctx, p, new Vec3d(d), w, h, main);
		if (burn > 0) {
			Ui.centred(ctx, tr("injection", MathHelper.ceil(Math.max(0, Journey.burn(p) - burn) / 20f)), w / 2, h * .30f, Ui.fade(Ui.GOLD, a), 1.1f);
			Ui.bar(ctx, w / 2 - 60, h * .30f + 13, 120, 4, burn / (float) Journey.burn(p), 24, Ui.fade(Ui.GOLD, a));
		} else if (Space.sealed(p) || dev.orbitwright.entity.StarshipEntity.of(p) != null) Ui.centred(ctx, tr("moon_hint"), w / 2, h * .30f, Ui.fade(color, a * (.55f + .3f * MathHelper.sin(time * .12f))), .7f);
	}

	private static void deep(DrawContext ctx, Vec3d eye, float w, float h, float a, int color, float time) {
		double s = MathHelper.clamp(Voyage.progress(eye), 0, 1);
		int main = Ui.fade(color, a), dim = Ui.fade(color, a * .5f);
		Vector3d place = Voyage.place(s);
		Text earth = tr("to_earth", Ui.number(Math.round(Voyage.toEarth(s) / 10) * 10)), moon = tr("to_moon", Ui.number(Math.round(Voyage.toMoon(s) / 10) * 10));
		float x0 = w / 2 - 70, x1 = w / 2 + 70, y = 84, x = MathHelper.lerp((float) s, x0, x1);
		Ui.centred(ctx, tr("voyage"), w / 2, y - 12, main, .75f);
		Ui.line(ctx, x0, y, x1, y, .8f, dim);
		Ui.line(ctx, x0, y, x, y, 1.6f, main);
		Ui.arc(ctx, x0, y, 5, 1.2f, 0, 360, main);
		Ui.arc(ctx, x1, y, 3, 1.2f, 0, 360, main);
		Ui.quad(ctx, x + 4, y, main, x - 3, y - 3.4f, main, x - 1.5f, y, main, x - 3, y + 3.4f, main);
		Ui.right(ctx, earth, x0 + 14, y + 8, dim, .6f);
		Ui.text(ctx, moon, x1 - 14, y + 8, dim, .6f);
		// the course itself: rings to fly through
		for (int i = 1; i <= 4; i++) {
			double at = (Math.floor(s * 60) + i) / 60;
			if (at > 1) break;
			Vec3d ring = Voyage.point(at);
			float[] q = Projection.screen(ring);
			double far = ring.distanceTo(eye);
			if (q == null || far < 12) continue;
			Ui.arc(ctx, q[0], q[1], (float) MathHelper.clamp(9 * h / far / 1.4, 2, 60), .8f, 0, 360, Ui.fade(color, a * .5f * (float) MathHelper.clamp((far - 12) / 40, 0, 1)));
		}
		Vector3f toMoon = direction(new Vector3d(Voyage.moonCentre()).sub(place), s), toEarth = direction(new Vector3d(place).negate(), s);
		if (s < .72) bracket(ctx, at(eye, toMoon), 13, w, h, main, tr("moon_course"), moon);
		if (s > .30) bracket(ctx, at(eye, toEarth), 13, w, h, dim, tr("homeward"), earth);
	}

	private static Vector3f direction(Vector3d celestial, double s) {
		celestial.normalize();
		return Voyage.turn(s).transform(new Vector3f((float) celestial.x, (float) celestial.y, (float) celestial.z));
	}

	private static void moon(DrawContext ctx, ClientPlayerEntity p, Vec3d eye, float w, float h, float a, int color) {
		int main = Ui.fade(color, a), dim = Ui.fade(color, a * .6f);
		float y = dev.orbitwright.suit.SuitLoadout.of(p).suit() == dev.orbitwright.suit.SuitType.MK_44 ? 38 : 27;       // that one has its name up there
		Ui.centred(ctx, tr("lunar"), w / 2, y, main, .75f);
		Ui.centred(ctx, p.getY() > 330 ? tr("leave", Journey.LUNAR_EDGE) : tr("gravity"), w / 2, y + 9, dim, .6f);
		for (MoonPayload.Mark m : Luna.marks()) {
			Vec3d to = m.pos().toCenterPos().add(0, m.kind() == MoonPayload.CAVE ? 1 : 9, 0);
			double far = Math.sqrt(MathHelper.square(to.x - eye.x) + MathHelper.square(to.z - eye.z));
			if (far < 14 || far > LunarScanner.RANGE) continue;
			// far beyond the render distance it still points the right way
			Vec3d d = to.subtract(eye);
			float[] s = Projection.screen(eye.add(d.multiply(Math.min(1, 180 / d.length()))));
			if (s == null || s[0] < 8 || s[0] > w - 8 || s[1] < 48 || s[1] > h - 60) continue;
			float k = (float) MathHelper.clamp(1.15 - far / LunarScanner.RANGE, .35, 1);
			int c = Ui.fade(m.kind() == 2 ? Ui.GOLD : m.kind() == MoonPayload.CAVE ? 0xFF7FD8C8 : color, a * k);
			Ui.quad(ctx, s[0], s[1] - 3.2f, c, s[0] - 3.2f, s[1], c, s[0], s[1] + 3.2f, c, s[0] + 3.2f, s[1], c);
			Ui.centred(ctx, tr("site_" + m.kind()), s[0], s[1] + 5, c, .6f);
			Ui.centred(ctx, tr("distance", Math.round(far)), s[0], s[1] + 11.5f, c, .55f);
		}
	}

	private VoyageHud() {}
}
