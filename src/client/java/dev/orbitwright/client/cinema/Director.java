package dev.orbitwright.client.cinema;

import dev.orbitwright.cinema.Deployment;
import dev.orbitwright.cinema.Track;
import dev.orbitwright.client.screen.Ui;
import dev.orbitwright.client.suit.SuitAnim;
import dev.orbitwright.config.OwConfig;
import dev.orbitwright.net.SuitActionPayload;
import dev.orbitwright.suit.SuitAction;
import dev.orbitwright.suit.SuitLoadout;
import dev.orbitwright.suit.SuitSlot;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.Input;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.Perspective;
import net.minecraft.entity.Entity;
import net.minecraft.text.Text;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.jetbrains.annotations.Nullable;

/** Camera, controls and overlay of the local player's own suit-up, and camera shake in general. */
public final class Director {
	/** What the camera offers to move it. */
	public interface Rig {
		void orbitwright$place(Vec3d pos, float yaw, float pitch, boolean thirdPerson);

		/** Tilts the picture, degrees; undone by the next frame. */
		void orbitwright$roll(float by);
	}

	private static final int HOLD = 11;
	private static float weight, lastWeight, shake, lastShake;
	private static Vec3d place = Vec3d.ZERO;
	private static float yaw, pitch;
	private static boolean directing, active, inside;
	private static Perspective perspective;
	private static int skip, abort;
	/** ticks since the picture began to go black at the end, 0 when it does not; at {@link #CUT} the player has their own eyes back */
	private static int cut;
	private static final int CUT = 4, OPENED = 13;
	private static boolean helmet;
	private static float turned = Float.NaN, swing;
	/** the local player is drawn from the inside, without a head */
	public static boolean headless;

	/** Is this the player whose eyes we look through? Nothing on that head may be drawn. */
	public static boolean headless(net.minecraft.entity.Entity p) {
		return headless && p == MinecraftClient.getInstance().player && !dev.orbitwright.client.suit.SuitRenderer.gui;
	}

	public static void tick(MinecraftClient mc) {
		lastWeight = weight;
		lastShake = shake;
		shake = shake < .01f ? 0 : shake * .88f;
		Cinema c = Cinema.of(mc.player);
		if (c != null && !active) {
			active = true;
			perspective = mc.options.getPerspective();
			directing = OwConfig.get().hud.cinematicCamera;
			skip = abort = 0;
		}
		if (c == null) active = directing = false;
		if (active && mc.options.getPerspective() != perspective) {              // F5: the player wants to look for themself
			perspective = mc.options.getPerspective();
			directing = false;
		}
		float t = c == null ? 0 : c.time(0);
		boolean on = directing && c != null && t < c.seq.end - 8;
		if (cut > 0 && ++cut > OPENED) cut = 0;
		else if (cut == 0 && !on && weight > .6f && mc.player != null && Math.abs(MathHelper.wrapDegrees(yaw - mc.player.getYaw())) > 75) {
			cut = 1;                                                              // the camera looks back at the player: no flight through their head
			helmet = false;
		}
		if (cut == CUT) {
			weight = lastWeight = 0;
			helmet = mc.player != null && mc.options.getPerspective().isFirstPerson() && !SuitLoadout.of(mc.player).get(SuitSlot.HELMET).isEmpty();
			perspective = mc.options.getPerspective();
			directing = false;
		}
		if (cut == 0) weight += MathHelper.clamp((on ? 1 : 0) - weight, -.1f, .075f);
		if (weight < .001f) weight = 0;
	}

	public static boolean busy() {
		return Cinema.of(MinecraftClient.getInstance().player) != null;
	}

	/** @param strength 1 = a machine of many tons landing next to you */
	public static void shake(float strength) {
		shake = Math.max(shake, Math.min(1.4f, strength));
	}

	public static void shake(Vec3d from, float strength, float reach) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.player != null) shake((float) (strength * Math.max(0, 1 - mc.player.getPos().distanceTo(from) / reach)));
	}

	// ------------------------------------------------------------------ camera

	public static void frame(Rig rig, Entity focus, Vec3d pos, float camYaw, float camPitch, boolean third, float delta) {
		MinecraftClient mc = MinecraftClient.getInstance();
		headless = inside = false;
		if (focus != mc.player || mc.player == null) return;
		ClientPlayerEntity p = mc.player;
		Cinema c = Cinema.of(p);
		float w = Track.Ease.SMOOTH.at(MathHelper.clamp(MathHelper.lerp(delta, lastWeight, weight), 0, 1));
		if (c == null) turned = Float.NaN;
		else {                                                                  // the view turns with the body; once the camera has taken over it settles straight ahead
			float now = c.facing(c.time(delta)), done = c.turning(c.time(delta));
			if (Float.isNaN(turned)) {
				turned = done;
				swing = MathHelper.wrapDegrees(c.d.yaw() - p.getYaw());           // eyes and body may start in different directions
			}
			float by = swing * (done - turned);
			turned = done;
			float to = p.getYaw() + by, tilt = p.getPitch();
			if (w > .9f) {
				to = now + MathHelper.wrapDegrees(to - now) * .9f;
				tilt += (c.gaze(c.time(delta)) - tilt) * .1f;
			}
			float d = to - p.getYaw();
			p.setYaw(to);
			p.prevYaw += d;
			p.setPitch(tilt);
			p.prevPitch = tilt;
			camYaw += by;
		}
		if (c != null && !third) {                                              // own body instead of floating arms
			pos = c.eyes(p, delta);
			third = inside = true;
		}
		if (w > 0) {
			if (c != null) {
				float[] v = c.camera(delta);
				float a = (c.d.yaw() + v[Choreo.ANGLE]) * MathHelper.RADIANS_PER_DEGREE, tilt = v[Choreo.PITCH] * MathHelper.RADIANS_PER_DEGREE;
				Vec3d target = c.d.anchor().add(MathHelper.cos(a) * v[Choreo.SIDE], v[Choreo.HEIGHT], MathHelper.sin(a) * v[Choreo.SIDE]), dir = new Vec3d(-MathHelper.sin(a) * MathHelper.cos(tilt), MathHelper.sin(tilt), MathHelper.cos(a) * MathHelper.cos(tilt));
				Vec3d goal = target.add(dir.multiply(v[Choreo.DISTANCE]));
				HitResult hit = p.getWorld().raycast(new RaycastContext(target, goal, c.d.kind().isCall() ? RaycastContext.ShapeType.COLLIDER : RaycastContext.ShapeType.VISUAL, RaycastContext.FluidHandling.NONE, p));
				if (hit.getType() != HitResult.Type.MISS) goal = target.add(dir.multiply(Math.max(.9, hit.getPos().distanceTo(target) - .25)));
				place = goal;
				yaw = c.d.yaw() + v[Choreo.ANGLE] + 180;
				pitch = v[Choreo.PITCH];
			}
			camYaw = MathHelper.lerpAngleDegrees(w, camYaw, yaw);
			camPitch = MathHelper.lerp(w, camPitch, pitch);
			pos = pos.lerp(place, w);
			headless = !(w > .45f) && mc.options.getPerspective().isFirstPerson();
			third |= w > .12f;
		} else headless = inside;
		float s = MathHelper.lerp(delta, lastShake, shake);
		if (s > 0 && OwConfig.get().hud.cameraShake) {
			float t = p.age + delta, k = s * s;
			camYaw += (MathHelper.sin(t * 2.9f) + MathHelper.sin(t * 5.3f + 1)) * 1.3f * k;
			camPitch += (MathHelper.sin(t * 3.7f + 2) + MathHelper.sin(t * 6.1f)) * 1.3f * k;
			pos = pos.add(0, MathHelper.sin(t * 4.3f) * .05f * k, 0);
		} else if (c == null && w == 0) return;
		rig.orbitwright$place(pos, camYaw, camPitch, third);
	}

	// ------------------------------------------------------------------ controls

	/** Legs are busy. Holding jump finishes at once, holding sneak stops where that is possible. */
	public static void steer(Input in) {
		if (!busy()) {
			skip = abort = 0;
			return;
		}
		skip = in.jumping ? skip + 1 : 0;
		abort = in.sneaking ? abort + 1 : 0;
		if (skip == HOLD) ClientPlayNetworking.send(new SuitActionPayload(SuitAction.DEPLOY_SKIP, true, -1));
		if (abort == HOLD) ClientPlayNetworking.send(new SuitActionPayload(SuitAction.DEPLOY_ABORT, true, -1));
		in.movementForward = in.movementSideways = 0;
		in.pressingForward = in.pressingBack = in.pressingLeft = in.pressingRight = in.jumping = in.sneaking = false;
	}

	/** Hot bar and hearts make room for the picture. */
	public static boolean clean() {
		return weight > .5f || cut > 0 && cut < CUT + 4;
	}

	/** Suit display comes on with the reactor, not with the helmet. */
	public static boolean dark(@Nullable ClientPlayerEntity p) {
		Cinema c = Cinema.of(p);
		return c != null && (c.d.kind() == Deployment.Kind.FOLD || c.time(0) < (c.d.kind().isCase() ? c.seq.finale : c.seq.finale) + 4);
	}

	// ------------------------------------------------------------------ overlay

	public static void render(DrawContext ctx, float delta) {
		MinecraftClient mc = MinecraftClient.getInstance();
		Cinema c = Cinema.of(mc.player);
		int w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight();
		float k = Track.Ease.SMOOTH.at(MathHelper.clamp(MathHelper.lerp(delta, lastWeight, weight), 0, 1));
		if (inside && c != null && k < .15f) visor(ctx, c, w, h, delta);
		if (mc.options.hudHidden) return;
		int bar = Math.round(h * .105f * k);
		if (bar > 0) {
			ctx.fill(0, 0, w, bar, 0xFF000000);
			ctx.fill(0, h - bar, w, h, 0xFF000000);
		}
		if (cut > 0) curtain(ctx, w, h, delta);
		if (c == null || mc.currentScreen != null) return;
		float t = c.time(delta), a = Track.smooth(8, 20, t) * (1 - Track.smooth(c.seq.finale, c.seq.finale + 8, t));
		if (a < .05f) return;
		boolean stop = c.d.kind() == Deployment.Kind.GANTRY || (c.d.kind().isCall() || c.d.kind() == Deployment.Kind.STEP_IN) && t < c.seq.steps.stream().mapToInt(dev.orbitwright.cinema.Sequence.Step::lock).min().orElse(0) || c.d.kind() == Deployment.Kind.HEAVY && mc.world.getBlockEntity(c.d.site()) != null || c.d.kind() == Deployment.Kind.CASE && t < dev.orbitwright.cinema.Sequence.GRAB;
		Text hint = Text.translatable(stop ? "cinema.orbitwright.hint" : "cinema.orbitwright.hint_skip", mc.options.jumpKey.getBoundKeyLocalizedText(), mc.options.sneakKey.getBoundKeyLocalizedText());
		float y = k > .5f ? h - bar / 2f - 4 : h - 58;
		int alpha = (int) (a * 190) << 24;
		Ui.text(ctx, hint, w / 2f - mc.textRenderer.getWidth(hint) * .8f / 2, y, alpha | 0xC8E8F4, .8f);
		int held = Math.max(skip, abort);
		if (held > 0) ctx.fill(w / 2 - 40, (int) y + 10, w / 2 - 40 + 80 * Math.min(held, HOLD) / HOLD, (int) y + 11, 0xFF7FE3FF);
	}

	/** From the camera to the player's own eyes: black, then light, in a helmet as its display starting up. */
	private static void curtain(DrawContext ctx, int w, int h, float delta) {
		float t = cut + delta;
		if (t < CUT + 1) {
			ctx.fill(0, 0, w, h, (int) (255 * MathHelper.clamp(t / CUT, 0, 1)) << 24);
			return;
		}
		float k = MathHelper.clamp((t - CUT - 1) / (OPENED - CUT - 1), 0, 1);
		if (!helmet) {
			ctx.fill(0, 0, w, h, (int) (255 * (1 - k)) << 24);
			return;
		}
		dev.orbitwright.suit.SuitType type = SuitLoadout.of(MinecraftClient.getInstance().player).type(SuitSlot.HELMET);
		int gap = Math.round(h / 2f * Track.Ease.SMOOTH.at(k)), color = 0xFF000000 | (type == null ? 0x7FE3FF : type.hudColor);
		ctx.fill(0, 0, w, h / 2 - gap, 0xFF030406);
		ctx.fill(0, h / 2 + gap, w, h, 0xFF030406);
		ctx.fill(0, h / 2 - gap - 1, w, h / 2 - gap, color);
		ctx.fill(0, h / 2 + gap, w, h / 2 + gap + 1, color);
		int glow = color & 0xFFFFFF | (int) (90 * (1 - k)) << 24;
		ctx.fillGradient(0, h / 2 - gap, w, h / 2, glow, 0);
		ctx.fillGradient(0, h / 2, w, h / 2 + gap, 0, glow);
	}

	/** The helmet closes around the pilot's eyes: dark first, then the display lights up. */
	private static void visor(DrawContext ctx, Cinema c, int w, int h, float delta) {
		float t = c.time(delta), on = c.settle(SuitSlot.HELMET, t);
		if (on <= .2f || !c.d.has(SuitSlot.HELMET)) return;
		boolean fold = c.d.kind() == Deployment.Kind.FOLD;
		float rim = Track.smooth(.2f, .8f, on), shut = 1 - c.faceplate(t), open = fold ? 0 : Track.smooth(c.seq.finale + 1, c.seq.finale + 9, t), dark = shut * (1 - open);
		if (fold) dark = 0;
		// the edge of the helmet, then the mask sliding down in front
		int side = Math.round(w * .13f * rim * (1 - open)), top = Math.round(h * .12f * rim * (1 - open)), mask = Math.round(h * shut * (1 - open));
		ctx.fillGradient(0, 0, w, top + 1, 0xFF07080A, 0x0007080A);
		ctx.fillGradient(0, h - top, w, h, 0x0007080A, 0xFF07080A);
		for (int i = 0; i < 12; i++) {
			int a = (int) (255 * (1 - i / 12f) * (1 - i / 12f)) << 24, x0 = side * i / 12, x1 = side * (i + 1) / 12;
			ctx.fill(x0, 0, x1, h, a | 0x07080A);
			ctx.fill(w - x1, 0, w - x0, h, a | 0x07080A);
		}
		if (mask > 0 && !fold) {
			ctx.fill(0, 0, w, mask, (int) (Math.min(1, dark * 1.05f) * 250) << 24 | 0x050608);
			if (mask < h) ctx.fill(0, mask, w, mask + 2, 0xFF2A2E34);
		}
		if (open > 0 && open < 1) {                                             // a line of light that opens into the picture
			int gap = Math.round(h / 2f * open), color = SuitAnim.of(MinecraftClient.getInstance().player).type(SuitSlot.HELMET) == null ? 0x7FE3FF : c.d.suit().hudColor & 0xFFFFFF;
			ctx.fill(0, 0, w, h / 2 - gap, 0xFF050608);
			ctx.fill(0, h / 2 + gap, w, h, 0xFF050608);
			ctx.fill(0, h / 2 - gap - 1, w, h / 2 - gap, 0xFF000000 | color);
			ctx.fill(0, h / 2 + gap, w, h / 2 + gap + 1, 0xFF000000 | color);
		}
	}

	public static void clear() {
		weight = lastWeight = shake = lastShake = 0;
		active = directing = false;
		cut = 0;
		turned = Float.NaN;
	}
}
