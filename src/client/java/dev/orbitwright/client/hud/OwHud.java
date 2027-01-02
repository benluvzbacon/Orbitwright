package dev.orbitwright.client.hud;

import dev.orbitwright.multiverse.Homes;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.orbitwright.Orbitwright;
import dev.orbitwright.client.control.Controls;
import dev.orbitwright.client.control.SuitFlight;
import dev.orbitwright.client.control.OwKeys;
import dev.orbitwright.client.screen.Ui;
import dev.orbitwright.client.suit.SuitAnim;
import dev.orbitwright.config.OwConfig;
import dev.orbitwright.registry.ModAttachments;
import dev.orbitwright.registry.ModSounds;
import dev.orbitwright.space.Space;
import dev.orbitwright.suit.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.ArrayDeque;
import java.util.Deque;

/** Helmet display. Exists only while a powered helmet is closed; MK 1 has a crude gauge, the Mammoth its own layout. */
public final class OwHud {
	private static final Identifier DIAL = Orbitwright.id("textures/gui/dial.png");
	private static final Identifier VIGNETTE = Orbitwright.id("textures/gui/vignette.png");

	private record Notice(String key, boolean warning, long at) { }

	private static final Deque<Notice> NOTICES = new ArrayDeque<>();
	private static float boot, lastBoot, energy, lastEnergy, health, lastHealth, speed, lastSpeed, hurt, lock, lastLock, impact, lastImpact;
	private static int alarm, alarms;
	private static SuitType helmet;

	public static void notice(String key, boolean warning) {
		NOTICES.removeIf(n -> n.key.equals(key));
		NOTICES.addLast(new Notice(key, warning, System.currentTimeMillis()));
		while (NOTICES.size() > 3) NOTICES.removeFirst();
	}

	/** The helmet is on, closed and not folded away. */
	public static boolean worn(ClientPlayerEntity p) {
		int f = SuitFlag.flags(p);
		return SuitLoadout.of(p).type(SuitSlot.HELMET) != null && !dev.orbitwright.client.cinema.Director.dark(p) && !SuitFlag.FACEPLATE_OPEN.in(f) && !SuitFlag.RETRACTED.in(f);
	}

	/** True when the suit draws its own crosshair instead of the vanilla one. */
	public static boolean replacesCrosshair() {
		MinecraftClient mc = MinecraftClient.getInstance();
		OwConfig.Hud c = OwConfig.get().hud;
		return mc.player != null && c.visible && c.customCrosshair && worn(mc.player) && boot > .6f && has(mc.player) && !SuitFlag.OFFLINE.on(mc.player) && !mc.getDebugHud().shouldShowDebugHud();
	}

	private static boolean has(ClientPlayerEntity p) {
		SuitType t = SuitLoadout.of(p).type(SuitSlot.HELMET);
		return t != null && t.has(Ability.HUD);
	}

	public static void tick(MinecraftClient mc) {
		ClientPlayerEntity p = mc.player;
		if (p == null) {
			boot = 0;
			NOTICES.clear();
			return;
		}
		VoyageHud.tick(p);
		boolean on = worn(p);
		if (on) helmet = SuitLoadout.of(p).type(SuitSlot.HELMET);
		lastBoot = boot;
		if (on && boot == 0 && has(p) && !SuitFlag.OFFLINE.on(p)) mc.getSoundManager().play(PositionedSoundInstance.master(ModSounds.HUD_BOOT, 1f, .5f));
		boot = MathHelper.clamp(boot + (on ? .045f : -.12f), 0, 1);
		int cap = SuitManager.capacity(p);
		lastEnergy = energy;
		energy += ((cap == 0 ? 0 : MathHelper.clamp(p.getAttachedOrElse(ModAttachments.ENERGY, 0) / (float) cap, 0, 1)) - energy) * .2f;
		lastHealth = health;
		health += (p.getHealth() / p.getMaxHealth() - health) * .3f;
		lastSpeed = speed;
		double v = Math.sqrt(MathHelper.square(p.getX() - p.prevX) + MathHelper.square(p.getY() - p.prevY) + MathHelper.square(p.getZ() - p.prevZ)) * 20;
		speed += (float) (v - speed) * .35f;
		hurt = p.hurtTime > 0 ? 1 : Math.max(0, hurt - .08f);
		lastLock = lock;
		lock += ((Controls.locked(p) != null || Controls.scanned() != null ? 1 : 0) - lock) * .3f;
		lastImpact = impact;
		impact += ((p.handSwinging ? 1 : MathHelper.clamp((float) v / 14, 0, .7f)) - impact) * .25f;
		boolean bad = on && (SuitFlag.LOW_POWER.on(p) || SuitFlag.OFFLINE.on(p)) && cap > 0;
		if (bad && --alarm <= 0) {
			alarm = Math.min(1200, 90 << alarms++);                          // the pilot has heard it
			mc.getSoundManager().play(PositionedSoundInstance.master(ModSounds.ALARM, 1f, .28f));
		}
		if (!bad) {
			alarm = 10;
			alarms = 0;
		}
	}

	public static void render(DrawContext ctx, float delta) {
		MinecraftClient mc = MinecraftClient.getInstance();
		ClientPlayerEntity p = mc.player;
		OwConfig.Hud c = OwConfig.get().hud;
		float on = MathHelper.lerp(delta, lastBoot, boot);
		if (p == null || on <= .01f || helmet == null || !c.visible || mc.options.hudHidden || p.isSpectator() || mc.options.getPerspective() != Perspective.FIRST_PERSON || dev.orbitwright.client.cinema.Director.clean()) return;
		float w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight(), a = (float) c.opacity * on, time = p.age + delta;
		boolean offline = SuitFlag.OFFLINE.on(p), heavy = helmet == SuitType.MK_44, crude = !helmet.has(Ability.HUD);
		int color = 0xFF000000 | helmet.hudColor;
		frost(ctx, w, h, on * Math.min(Icing.level(p), 1 - Icing.proof(helmet)));
		if (c.helmetFrame) frame(ctx, w, h, a, color, crude, heavy, time);
		if (!crude) {
			ctx.getMatrices().push();
			ctx.getMatrices().translate(.6f, .7f, 0);
			Ui.ink = true;
			try {
				display(ctx, mc, p, c, w, h, a, color, delta, time, on, offline, heavy, false);
				ctx.draw();
			} finally {
				Ui.ink = false;
				ctx.getMatrices().pop();
			}
		}
		display(ctx, mc, p, c, w, h, a, color, delta, time, on, offline, heavy, crude);
		ctx.draw();
	}

	private static void display(DrawContext ctx, MinecraftClient mc, ClientPlayerEntity p, OwConfig.Hud c, float w, float h, float a, int color, float delta, float time, float on, boolean offline, boolean heavy, boolean crude) {
		if (offline) {
			if (time % 24 < 15) {
				Ui.centred(ctx, tr("offline"), w / 2, h * .36f, Ui.fade(Ui.RED, a), 1.6f);
				Ui.arc(ctx, w / 2, h * .36f - 16, 7, 1.4f, 20, 340, Ui.fade(Ui.RED, a));
				Ui.line(ctx, w / 2, h * .36f - 25, w / 2, h * .36f - 16, 1.4f, Ui.fade(Ui.RED, a));
			}
			float e = MathHelper.lerp(delta, lastEnergy, energy);
			Ui.bar(ctx, w / 2 - 40, h * .36f + 17, 80, 4, e / .08f, 16, Ui.fade(Ui.RED, a));
			return;
		}
		if (on < 1 && !crude) boot(ctx, w, h, on, color);
		if (hurt > 0) Ui.rect(ctx, 0, h * (.2f + time * .37f % .6f), w, 1.2f, Ui.fade(0x60FF4030, hurt));
		SuitAnim anim = SuitAnim.of(p);
		if (crude) crude(ctx, p, w, h, a, delta, time);
		else {
			if (c.targetBoxes) targets(ctx, mc, p, a, color, delta, time, heavy);
			corners(ctx, p, c, w, h, a, color, delta, time, heavy, anim);
			compass(ctx, p, w, a, color, delta);
			if (anim.fly.get(delta) > .05f) flight(ctx, p, w, h, a * anim.fly.get(delta), color, delta, time);
			VoyageHud.render(ctx, p, w, h, a, color, delta, time);
			if (c.customCrosshair) crosshair(ctx, p, w, h, a, color, delta, time, heavy, anim);
		}
		notices(ctx, w, h, a, color);
	}

	private static Text tr(String key, Object... args) {
		return Text.translatable("hud.orbitwright." + key, args);
	}

	// ------------------------------------------------------------------ parts

	private static final Identifier[] FROST = {Orbitwright.id("textures/gui/frost_0.png"), Orbitwright.id("textures/gui/frost_1.png"), Orbitwright.id("textures/gui/frost_2.png")};

	/** Ice creeps over the eye slits from the edge. */
	private static void frost(DrawContext ctx, float w, float h, float ice) {
		if (ice < .05f) return;
		ctx.draw();
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		RenderSystem.disableDepthTest();
		float light = .35f + .65f * net.minecraft.client.MinecraftClient.getInstance().world.getSkyBrightness(1);
		for (int i = 0; i < 3; i++) {
			float k = MathHelper.clamp((ice - .06f - .28f * i) / .30f, 0, 1);
			if (k <= 0) break;
			float grow = .12f * (1 - k);                                     // comes in from outside
			ctx.setShaderColor(light, light, light, k * .9f);
			ctx.drawTexture(FROST[i], Math.round(-w * grow), Math.round(-h * grow), Math.round(w * (1 + 2 * grow)), Math.round(h * (1 + 2 * grow)), 0, 0, 256, 256, 256, 256);
		}
		ctx.setShaderColor(1, 1, 1, 1);
		RenderSystem.enableDepthTest();
	}

	private static void frame(DrawContext ctx, float w, float h, float a, int color, boolean crude, boolean heavy, float time) {
		ctx.draw();
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		RenderSystem.disableDepthTest();
		float r = (color >> 16 & 255) / 255f, g = (color >> 8 & 255) / 255f, b = (color & 255) / 255f, k = crude ? .02f : .10f;
		ctx.setShaderColor(r * k, g * k, b * k, a * (crude ? 1f : heavy ? .85f : .6f));
		ctx.drawTexture(VIGNETTE, 0, 0, (int) w, (int) h, 0, 0, 256, 256, 256, 256);
		ctx.setShaderColor(1, 1, 1, 1);
		RenderSystem.enableDepthTest();
		if (crude) {                                                      // welded eye slit
			Ui.quad(ctx, 0, 0, 0xFF0C0B0A, 0, h * .13f, 0xF0100E0C, w * .5f, h * .07f, 0xF0100E0C, w * .5f, 0, 0xFF0C0B0A);
			Ui.quad(ctx, w * .5f, 0, 0xFF0C0B0A, w * .5f, h * .07f, 0xF0100E0C, w, h * .13f, 0xF0100E0C, w, 0, 0xFF0C0B0A);
			Ui.quad(ctx, 0, h * .13f, 0xF0100E0C, 0, h, 0xF0100E0C, w * .035f, h * .9f, 0xE0100E0C, w * .035f, h * .2f, 0xE0100E0C);
			Ui.quad(ctx, w, h * .13f, 0xF0100E0C, w, h, 0xF0100E0C, w * .965f, h * .9f, 0xE0100E0C, w * .965f, h * .2f, 0xE0100E0C);
			return;
		}
		int line = Ui.fade(color, a * .45f), faint = Ui.fade(color, a * .16f);
		if (heavy) {
			for (int s = -1; s <= 1; s += 2) {
				float x = w / 2 + s * (w / 2 - 8);
				Ui.line(ctx, x, h * .22f, x, h * .60f, 2.4f, line);
				Ui.line(ctx, x, h * .22f, x - s * 26, h * .09f, 2.4f, line);
				Ui.line(ctx, x, h * .60f, x - s * 14, h * .68f, 2.4f, line);
				for (int i = 0; i < 9; i++) Ui.line(ctx, x - s * 4, h * .25f + i * h * .037f, x - s * (i % 4 == 0 ? 11 : 7), h * .25f + i * h * .037f, 1.2f, faint);
			}
		} else {
			for (int s = -1; s <= 1; s += 2) {
				float cx = w / 2 - s * h * .28f, r0 = w / 2 + h * .28f - 7, mid = s > 0 ? 90 : 270;
				Ui.arc(ctx, cx, h * .47f, r0, .9f, mid - 17, mid + 11, line);
				Ui.arc(ctx, cx, h * .47f, r0 - 4, .5f, mid - 12 + MathHelper.sin(time * .02f) * 3, mid + 6, faint);
				Ui.arc(ctx, cx, h * .47f, r0, 2.4f, mid - 2, mid + 2, line);
			}
		}
	}

	private static void boot(DrawContext ctx, float w, float h, float on, int color) {
		float y = h * on;
		Ui.quad(ctx, 0, y - 18, 0, 0, y, Ui.fade(color, .35f * (1 - on)), w, y, Ui.fade(color, .35f * (1 - on)), w, y - 18, 0);
		Ui.arc(ctx, w / 2, h / 2, 60 * (1.6f - on), 1.2f, on * 500, on * 500 + 200, Ui.fade(color, 1 - on));
		Ui.arc(ctx, w / 2, h / 2, 74 * (1.6f - on), .8f, -on * 300, -on * 300 + 130, Ui.fade(color, 1 - on));
	}

	private static void begin(DrawContext ctx, OwConfig.Hud c, float ax, float ay, float dx, float dy) {
		ctx.getMatrices().push();
		ctx.getMatrices().translate(ax + dx * c.offsetX, ay + dy * c.offsetY, 0);
		ctx.getMatrices().scale((float) c.scale, (float) c.scale, 1);
	}

	private static void dial(DrawContext ctx, float cx, float cy, float r, float turn, int color) {
		if (Ui.ink) return;
		ctx.draw();
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		ctx.getMatrices().push();
		ctx.getMatrices().translate(cx, cy, 0);
		ctx.getMatrices().multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Z.rotationDegrees(turn));
		ctx.getMatrices().scale(r / 64f, r / 64f, 1);
		ctx.setShaderColor((color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f, (color >>> 24) / 255f);
		ctx.drawTexture(DIAL, -64, -64, 128, 128, 0, 0, 256, 256, 256, 256);
		ctx.setShaderColor(1, 1, 1, 1);
		ctx.getMatrices().pop();
	}

	private static void corners(DrawContext ctx, ClientPlayerEntity p, OwConfig.Hud c, float w, float h, float a, int color, float delta, float time, boolean heavy, SuitAnim anim) {
		int flags = SuitFlag.flags(p);
		SuitLoadout l = SuitLoadout.of(p);
		SuitType suit = l.suit() == null ? helmet : l.suit();
		boolean low = SuitFlag.LOW_POWER.in(flags), blink = time % 16 < 9;
		float e = MathHelper.lerp(delta, lastEnergy, energy), hp = MathHelper.clamp(MathHelper.lerp(delta, lastHealth, health), 0, 1);
		int cap = SuitManager.capacity(p), main = Ui.fade(color, a), dim = Ui.fade(color, a * .55f), white = Ui.fade(0xFFFFFFFF, a);

		// ---- bottom left: reactor
		begin(ctx, c, 42, h - 48, 1, -1);
		int ec = low ? blink ? Ui.fade(Ui.RED, a) : Ui.fade(Ui.RED, a * .4f) : SuitFlag.SUPERCHARGED.in(flags) ? Ui.fade(0xFFFFFFFF, a) : main;
		ground(ctx, 1, a);
		dial(ctx, 0, 0, 36, time * .8f, Ui.fade(color, a * .32f));
		Ui.arc(ctx, 0, 0, 28, 4, -135, 135, Ui.fade(color, a * .16f));
		Ui.arc(ctx, 0, 0, 28, 4, -135, -135 + 270 * e, ec);
		Ui.arc(ctx, 0, 0, 22, .7f, -time * 1.6f, -time * 1.6f + 200, dim);
		Ui.centred(ctx, cap == 0 ? "--" : String.valueOf(MathHelper.ceil(e * 100)), 0, -8, white, 1.7f);
		Ui.centred(ctx, tr("energy"), 0, 7, dim, .6f);
		Ui.centred(ctx, Ui.number(Math.round(e * cap)) + " SE", 0, 24, dim, .6f);
		Ui.line(ctx, 30, -27, 44, -38, .8f, dim);
		Ui.line(ctx, 44, -38, 106, -38, .8f, dim);
		Ui.text(ctx, suit.title(), 44, -48, white, .85f);
		Text state = SuitFlag.EMERGENCY.in(flags) ? tr("emergency") : !SuitFlag.FLYING.in(flags) ? tr("grounded") : SuitFlag.HOVER.in(flags) ? tr("hover") : SuitFlag.BOOST.in(flags) ? tr("boost") : tr("flight");
		Ui.text(ctx, state, 44, -35, SuitFlag.EMERGENCY.in(flags) ? Ui.fade(Ui.RED, a) : main, .75f);
		special(ctx, p, suit, flags, 44, -25, a, color);
		cold(ctx, p, suit, 44, -13, a, dim, blink);
		ctx.getMatrices().pop();

		// ---- bottom right: vitals
		begin(ctx, c, w - 42, h - 48, -1, -1);
		ground(ctx, -1, a);
		dial(ctx, 0, 0, 36, -time * .6f, Ui.fade(color, a * .32f));
		int hc = hp < .3f ? blink ? Ui.fade(Ui.RED, a) : Ui.fade(Ui.RED, a * .4f) : Ui.fade(Ui.mix(Ui.RED, color, MathHelper.clamp(hp * 1.6f - .3f, 0, 1)), a);
		Ui.arc(ctx, 0, 0, 28, 4, -135, 135, Ui.fade(color, a * .16f));
		Ui.arc(ctx, 0, 0, 28, 4, -135, -135 + 270 * hp, hc);
		float absorb = MathHelper.clamp(p.getAbsorptionAmount() / p.getMaxHealth(), 0, 1);
		if (absorb > 0) Ui.arc(ctx, 0, 0, 32.5f, 1.5f, -135, -135 + 270 * absorb, Ui.fade(Ui.GOLD, a));
		if (hp > 0) for (int i = 0; i < 26; i++) {                          // heart trace
			float x0 = -13 + i, t0 = (i + time * .55f) % 13, y0 = pulse(t0), y1 = pulse(t0 + 1);
			Ui.line(ctx, x0, 14 - y0, x0 + 1, 14 - y1, .7f, Ui.fade(hc, .3f + .7f * i / 26));
		}
		Ui.centred(ctx, String.valueOf(MathHelper.ceil(p.getHealth())), 0, -11, white, 1.6f);
		Ui.centred(ctx, tr("vitals"), 0, 24, dim, .6f);
		Ui.line(ctx, -30, -27, -44, -38, .8f, dim);
		Ui.line(ctx, -44, -38, -106, -38, .8f, dim);
		Ui.right(ctx, Text.empty().append(tr("armor")).append(" " + (int) p.getAttributeValue(EntityAttributes.GENERIC_ARMOR)), -44, -48, white, .85f);
		for (SuitSlot s : SuitSlot.VALUES) {                                // component diagram with their condition
			ItemStack stack = l.get(s);
			float ok = stack.isEmpty() ? 0 : 1 - stack.getDamage() / (float) stack.getMaxDamage();
			int pc = stack.isEmpty() ? Ui.fade(color, a * .12f) : Ui.fade(ok < .02f ? blink ? Ui.RED : 0xFF501810 : ok < .3f ? Ui.GOLD : color, a * .85f);
			float x = -60, y = -33;
			switch (s) {
				case HELMET -> Ui.rect(ctx, x - 2, y, 4, 4, pc);
				case CHEST -> Ui.quad(ctx, x - 4, y + 5, pc, x - 2.5f, y + 14, pc, x + 2.5f, y + 14, pc, x + 4, y + 5, pc);
				case LEFT_ARM -> Ui.rect(ctx, x + 5, y + 5, 2, 9, pc);
				case RIGHT_ARM -> Ui.rect(ctx, x - 7, y + 5, 2, 9, pc);
				case LEFT_LEG -> Ui.rect(ctx, x + .5f, y + 15, 2.2f, 9, pc);
				case RIGHT_LEG -> Ui.rect(ctx, x - 2.7f, y + 15, 2.2f, 9, pc);
			}
		}
		Ui.right(ctx, tr("integrity"), -72, -33, dim, .6f);
		Ui.right(ctx, Text.literal(integrity(l) + "%"), -72, -26, main, .85f);
		ctx.getMatrices().pop();

		if (heavy) heavy(ctx, w, h, a, color, delta, anim);
	}

	/** Darker glass behind a corner, so that it can be read in front of the pilot's own arms as well. */
	private static void ground(DrawContext ctx, int side, float a) {
		if (Ui.ink) return;
		int dark = Ui.fade(0x6A050B12, a), none = 0x00050B12;
		Ui.arc(ctx, 0, 0, 16, 30, 0, 360, Ui.fade(0x62050B12, a));
		Ui.quad(ctx, side * 30, -37, dark, side * 30, -4, none, side * 118, -4, none, side * 118, -37, none);
		Ui.quad(ctx, side * 42, -51, dark, side * 42, -37, dark, side * 118, -37, none, side * 118, -51, none);
	}

	/** Temperature outside, and how much ice there is on the suit. */
	private static void cold(DrawContext ctx, ClientPlayerEntity p, SuitType suit, float x, float y, float a, int dim, boolean blink) {
		float ice = Math.min(Icing.level(p), 1 - Icing.proof(suit)), t = Icing.temperature(p);
		Icing.Stage stage = Icing.Stage.of(ice);
		if (!Space.airless(p)) Ui.text(ctx, tr("degrees", Math.round(t)), x, y, t < -2 ? Ui.fade(0xFFBFE8FF, a) : dim, .7f);
		if (stage == Icing.Stage.NONE) return;
		int c = stage.ordinal() >= 3 ? Ui.fade(Ui.RED, blink ? a : a * .5f) : Ui.fade(0xFFD8F2FF, a);
		Ui.text(ctx, tr("ice", Math.round(ice * 100)), x + 26, y, c, .7f);
		Ui.rect(ctx, x, y + 8, 62, 2, Ui.fade(0xFF102838, a * .6f));
		Ui.rect(ctx, x, y + 8, 62 * ice, 2, c);
	}

	private static float pulse(float t) {
		t %= 13;
		return t < 1 ? 1 : t < 2 ? -2 : t < 3 ? 6 : t < 4 ? -4 : t < 5 ? 1.5f : 0;
	}

	private static int integrity(SuitLoadout l) {
		float sum = 0;
		int n = 0;
		for (SuitSlot s : SuitSlot.VALUES) if (!l.get(s).isEmpty()) {
			sum += 1 - l.get(s).getDamage() / (float) l.get(s).getMaxDamage();
			n++;
		}
		return n == 0 ? 0 : Math.round(sum / n * 100);
	}

	private static void special(DrawContext ctx, ClientPlayerEntity p, SuitType suit, int flags, float x, float y, float a, int color) {
		boolean on = SuitFlag.SPECIAL.in(flags) || SuitFlag.SENTRY.in(flags);
		Ui.panel(ctx, x, y, 11, 9, 2, Ui.fade(on ? Ui.GOLD : 0xFF102838, a * .6f), Ui.fade(color, a * .6f));
		Ui.centred(ctx, OwKeys.SPECIAL.getBoundKeyLocalizedText(), x + 5.5f, y + 1.7f, Ui.fade(0xFFFFFFFF, a), .7f);
		Ui.text(ctx, Text.translatable(suit.special().key()), x + 14, y + 1.7f, Ui.fade(on ? Ui.GOLD : color, a * (on ? 1 : .7f)), .7f);
	}

	private static void heavy(DrawContext ctx, float w, float h, float a, int color, float delta, SuitAnim anim) {
		float im = MathHelper.lerp(delta, lastImpact, impact), x = w / 2, y = h * .80f;
		for (int s = -1; s <= 1; s += 2) {                                 // servo load on both sides
			float sx = w / 2 + s * (w / 2 - 24);
			for (int i = 0; i < 14; i++) {
				boolean on = i < im * 14;
				Ui.rect(ctx, sx - 4, h * .56f - i * h * .022f, 8, h * .016f, on ? Ui.fade(i > 10 ? Ui.RED : color, a * .9f) : Ui.fade(color, a * .13f));
			}
			Ui.centred(ctx, tr("load"), sx, h * .585f, Ui.fade(color, a * .6f), .5f);
		}
		Ui.centred(ctx, tr("impact"), x, y - 9, Ui.fade(color, a * .6f), .65f);
		Ui.bar(ctx, x - 50, y, 100, 3.5f, im, 20, Ui.fade(im > .8f ? Ui.RED : color, a));
		Ui.centred(ctx, tr("heavy"), x, 30, Ui.fade(color, a * .8f), .8f);
	}

	private static void compass(DrawContext ctx, ClientPlayerEntity p, float w, float a, int color, float delta) {
		float yaw = MathHelper.wrapDegrees(p.getYaw(delta)), half = Math.min(110, w * .2f);
		for (int d = 0; d < 360; d += 15) {
			float off = MathHelper.wrapDegrees(d - yaw) * 1.6f;
			if (Math.abs(off) > half) continue;
			float k = a * (1 - Math.abs(off) / half);
			boolean big = d % 45 == 0;
			Ui.line(ctx, w / 2 + off, 6, w / 2 + off, big ? 11 : 9, .8f, Ui.fade(color, k));
			if (big) Ui.centred(ctx, new String[]{"S", "SW", "W", "NW", "N", "NE", "E", "SE"}[d / 45], w / 2 + off, 13, Ui.fade(d % 90 == 0 ? 0xFFFFFFFF : color, k), .75f);
		}
		Ui.quad(ctx, w / 2 - 3, 2, Ui.fade(color, a), w / 2, 6, Ui.fade(color, a), w / 2, 6, Ui.fade(color, a), w / 2 + 3, 2, Ui.fade(color, a));
	}

	private static void flight(DrawContext ctx, ClientPlayerEntity p, float w, float h, float a, int color, float delta, float time) {
		float cx = w / 2, cy = h / 2, v = MathHelper.lerp(delta, lastSpeed, speed), alt = (float) MathHelper.lerp(delta, p.prevY, p.getY()), span = Math.min(62, h * .2f), dx = Math.min(112, w * .24f), ty = Math.min(cy, h - 104 - 50 * ((float) OwConfig.get().hud.scale - 1) - span);      // both tapes end above the corners
		int main = Ui.fade(color, a), dim = Ui.fade(color, a * .75f);
		tape(ctx, cx - dx, ty, span, v, 5, 2.4f, false, main, dim, a, MathHelper.floor(v) + "");
		Ui.right(ctx, tr("speed"), cx - dx, ty - span - 9, dim, .65f);
		tape(ctx, cx + dx, ty, span, alt, 10, 1.4f, true, main, dim, a, MathHelper.floor(alt) + "");
		Ui.text(ctx, tr("altitude"), cx + dx, ty - span - 9, dim, .65f);
		double edge = OwConfig.spaceAltitude();
		boolean space = Space.contains(p);
		if (Space.airless(p) || Homes.is(p.getWorld()) && alt > 320) {
			space = Space.airless(p);
			float top = IncursionHud.visible() ? ty + span + 3 : ty - span - 27;        // its corner is taken while another Earth comes
			Ui.text(ctx, space ? tr("space") : tr("upper"), cx + dx, top, main, .75f);
			Ui.text(ctx, !space ? tr("space_in", MathHelper.ceil(edge - alt)) : Space.sealed(p) ? tr("sealed") : tr("leaking"), cx + dx, top + 9, space && !Space.sealed(p) ? Ui.fade(Ui.RED, a) : dim, .6f);
		}
		float pitch = p.getPitch(delta);                                  // artificial horizon
		for (int d = -60; d <= 60; d += 20) {
			float y = cy + (pitch + d) * 1.25f;
			if (Math.abs(y - cy) > span) continue;
			float k = 1 - Math.abs(y - cy) / span, len = d == 0 ? 30 : 13;
			int c = Ui.fade(color, a * Math.min(1, k * 1.5f) * (d == 0 ? .85f : .6f));
			Ui.line(ctx, cx - 34 - len, y, cx - 34, y, .8f, c);
			Ui.line(ctx, cx + 34, y, cx + 34 + len, y, .8f, c);
			if (d != 0) Ui.text(ctx, String.valueOf(-d), cx + 36 + len, y - 2.5f, c, .55f);
		}
		Vec3d vel = p.getVelocity();                                      // where the pilot is really heading
		if (vel.length() > .25) {
			float[] s = Projection.screen(p.getCameraPosVec(delta).add(vel.normalize().multiply(40)));
			if (s != null && Math.abs(s[0] - cx) < w * .4f && Math.abs(s[1] - cy) < h * .4f) {
				Ui.arc(ctx, s[0], s[1], 3.4f, .9f, 0, 360, main);
				Ui.line(ctx, s[0] - 8, s[1], s[0] - 4, s[1], .9f, main);
				Ui.line(ctx, s[0] + 4, s[1], s[0] + 8, s[1], .9f, main);
				Ui.line(ctx, s[0], s[1] - 7, s[0], s[1] - 4, .9f, main);
			}
		}
		if (SuitFlight.landing()) Ui.centred(ctx, "▼ ▼ ▼", cx, cy + span + 4 + time % 10 * .4f, Ui.fade(Ui.GOLD, a), .8f);
	}

	private static void tape(DrawContext ctx, float x, float y, float span, float value, int step, float px, boolean right, int main, int dim, float a, String read) {
		float s = right ? 1 : -1;
		Ui.line(ctx, x, y - span, x, y + span, .7f, dim);
		for (int i = (int) Math.floor((value - span / px) / step); i <= (value + span / px) / step; i++) {
			float ty = y - (i * step - value) * px, k = Math.min(1, 1.6f * (1 - Math.abs(ty - y) / span));
			if (k <= 0 || !right && i < 0) continue;
			boolean big = i % 2 == 0;
			Ui.line(ctx, x, ty, x + s * (big ? 6 : 3), ty, .7f, Ui.fade(main, k));
			if (big && Math.abs(ty - y) > 9) {
				Text t = Text.literal(String.valueOf(i * step));
				if (right) Ui.text(ctx, t, x + 8, ty - 2.5f, Ui.fade(main, k * .8f), .6f);
				else Ui.right(ctx, t, x - 8, ty - 2.5f, Ui.fade(main, k * .8f), .6f);
			}
		}
		float bw = 26, bx = right ? x + 4 : x - 4 - bw;
		Ui.panel(ctx, bx, y - 6.5f, bw, 13, 3, Ui.fade(0xE0081824, a), main);
		Ui.centred(ctx, read, bx + bw / 2, y - 3.6f, Ui.fade(0xFFFFFFFF, a), .95f);
	}

	private static void crosshair(DrawContext ctx, ClientPlayerEntity p, float w, float h, float a, int color, float delta, float time, boolean heavy, SuitAnim anim) {
		float cx = w / 2, cy = h / 2, l = anim.chargeLeft.get(delta), r = anim.chargeRight.get(delta), u = Math.max(anim.corebeam.get(delta), anim.beam.get(delta)), lk = MathHelper.lerp(delta, lastLock, lock);
		boolean locked = Controls.locked(p) != null;
		int main = Ui.fade(Ui.mix(color, locked ? Ui.RED : Ui.GOLD, lk), a), soft = Ui.fade(main, .5f);
		float gap = heavy ? 11 : 8 - lk * 2 - Math.max(l, r) * 1.5f;
		Ui.rect(ctx, cx - .6f, cy - .6f, 1.2f, 1.2f, Ui.fade(0xFFFFFFFF, a));
		if (heavy) for (int i = 0; i < 4; i++) {
			float sx = i % 2 == 0 ? -1 : 1, sy = i < 2 ? -1 : 1;
			Ui.line(ctx, cx + sx * gap, cy + sy * gap, cx + sx * (gap - 5), cy + sy * gap, 1.5f, main);
			Ui.line(ctx, cx + sx * gap, cy + sy * gap, cx + sx * gap, cy + sy * (gap - 5), 1.5f, main);
		} else for (int i = 0; i < 3; i++) Ui.arc(ctx, cx, cy, gap, 1f, i * 120 + 25 + lk * 60, i * 120 + 95 + lk * 60, soft);
		float cool = p.getAttackCooldownProgress(delta);
		if (cool < 1) Ui.arc(ctx, cx, cy, gap + 3, 1, 180 - 40 * cool, 180 + 40 * cool, main);
		if (l > .01f) charge(ctx, cx, cy, l, -1, a, color, time);
		if (r > .01f) charge(ctx, cx, cy, r, 1, a, color, time);
		if (u > .01f) {
			int uc = Ui.fade(Ui.mix(color, 0xFFFFFFFF, u), a);
			Ui.arc(ctx, cx, cy, 27, 2, 0, 360 * u, uc);
			Ui.arc(ctx, cx, cy, 31, .8f, time * 9, time * 9 + 120 * u, uc);
			Ui.arc(ctx, cx, cy, 31, .8f, time * 9 + 180, time * 9 + 180 + 120 * u, uc);
			Ui.centred(ctx, tr("corebeam"), cx, cy + 35, uc, .75f);
		}
	}

	private static void charge(DrawContext ctx, float cx, float cy, float v, int side, float a, int color, float time) {
		int c = Ui.fade(v >= 1 ? time % 6 < 3 ? 0xFFFFFFFF : Ui.GOLD : color, a);
		float from = side > 0 ? 90 - 48 : 270 - 48;
		Ui.arc(ctx, cx, cy, 17, 2.6f, from, from + 96, Ui.fade(color, a * .15f));
		if (side > 0) Ui.arc(ctx, cx, cy, 17, 2.6f, 90 + 48 - 96 * v, 90 + 48, c);
		else Ui.arc(ctx, cx, cy, 17, 2.6f, 270 - 48, 270 - 48 + 96 * v, c);
		Ui.centred(ctx, tr(side > 0 ? "right" : "left"), cx + side * 24, cy - 3, c, .7f);
	}

	private static void targets(DrawContext ctx, MinecraftClient mc, ClientPlayerEntity p, float a, int color, float delta, float time, boolean heavy) {
		Entity locked = Controls.locked(p), scanned = Controls.scanned();
		if (scanned != null && scanned != locked) target(ctx, p, scanned, false, a, color, delta, time);
		if (locked != null) target(ctx, p, locked, true, a, Ui.RED, delta, time);
	}

	private static void target(DrawContext ctx, ClientPlayerEntity p, Entity e, boolean lock, float a, int color, float delta, float time) {
		Vec3d shift = e.getLerpedPos(delta).subtract(e.getPos());
		Box b = e.getBoundingBox().offset(shift);
		float x0 = 1e9f, y0 = 1e9f, x1 = -1e9f, y1 = -1e9f;
		for (int i = 0; i < 8; i++) {
			float[] s = Projection.screen(new Vec3d((i & 1) == 0 ? b.minX : b.maxX, (i & 2) == 0 ? b.minY : b.maxY, (i & 4) == 0 ? b.minZ : b.maxZ));
			if (s == null) return;
			x0 = Math.min(x0, s[0]);
			y0 = Math.min(y0, s[1]);
			x1 = Math.max(x1, s[0]);
			y1 = Math.max(y1, s[1]);
		}
		float pad = 3 + (lock ? 1.2f * MathHelper.sin(time * .5f) : 0), len = Math.min(10, (x1 - x0 + 6) * .3f);
		x0 -= pad;
		y0 -= pad;
		x1 += pad;
		y1 += pad;
		int c = Ui.fade(color, a), d = Ui.fade(color, a * .6f);
		for (int i = 0; i < 4; i++) {
			float x = i % 2 == 0 ? x0 : x1, y = i < 2 ? y0 : y1, sx = i % 2 == 0 ? 1 : -1, sy = i < 2 ? 1 : -1;
			Ui.line(ctx, x, y, x + sx * len, y, lock ? 1.3f : .9f, c);
			Ui.line(ctx, x, y, x, y + sy * len, lock ? 1.3f : .9f, c);
		}
		if (lock) {
			float mx = (x0 + x1) / 2, my = (y0 + y1) / 2, r = Math.max(x1 - x0, y1 - y0) * .5f + 5;
			for (int i = 0; i < 4; i++) Ui.arc(ctx, mx, my, r, 1, i * 90 + time * 3, i * 90 + 34 + time * 3, d);
		}
		float tx = x1 + 5, ty = Math.max(12, y0);
		Ui.line(ctx, x1, y0, tx + 2, ty - 3, .7f, d);
		Ui.text(ctx, e.getName(), tx + 4, ty - 6, Ui.fade(0xFFFFFFFF, a), .8f);
		Ui.text(ctx, tr("distance", String.format("%.0f", e.distanceTo(p))), tx + 4, ty + 3, d, .7f);
		if (e instanceof LivingEntity le) {
			float hp = MathHelper.clamp(le.getHealth() / le.getMaxHealth(), 0, 1);
			Ui.bar(ctx, tx + 4, ty + 11, 40, 2.5f, hp, 10, Ui.fade(hp > .5f ? Ui.GREEN : hp > .25f ? Ui.GOLD : Ui.RED, a));
			Ui.text(ctx, MathHelper.ceil(le.getHealth()) + " / " + MathHelper.ceil(le.getMaxHealth()), tx + 4, ty + 15.5f, d, .6f);
		}
		if (lock) Ui.text(ctx, tr("locked"), tx + 4, ty + 21, Ui.fade(Ui.RED, a * (time % 14 < 9 ? 1 : .4f)), .7f);
	}

	/** MK 1: a needle gauge bolted beside the eye slit. */
	private static void crude(DrawContext ctx, ClientPlayerEntity p, float w, float h, float a, float delta, float time) {
		OwConfig.Hud c = OwConfig.get().hud;
		float e = MathHelper.lerp(delta, lastEnergy, energy);
		begin(ctx, c, 40, h - 36, 1, -1);
		Ui.arc(ctx, 0, 0, 22, 14, -80, 80, Ui.fade(0xC0201A12, a));
		Ui.arc(ctx, 0, 0, 26, 1.6f, -80, -80 + 160 * .15f, Ui.fade(Ui.RED, a));
		Ui.arc(ctx, 0, 0, 26, 1.6f, -80 + 160 * .15f, 80, Ui.fade(0xFFFFB45A, a * .7f));
		for (int i = 0; i <= 8; i++) {
			float t = (-80 + i * 20) * MathHelper.RADIANS_PER_DEGREE;
			Ui.line(ctx, MathHelper.sin(t) * 20, -MathHelper.cos(t) * 20, MathHelper.sin(t) * 25, -MathHelper.cos(t) * 25, .9f, Ui.fade(0xFFFFB45A, a));
		}
		float n = (-80 + 160 * e + MathHelper.sin(time * 1.3f) * 1.6f) * MathHelper.RADIANS_PER_DEGREE;
		Ui.line(ctx, 0, 0, MathHelper.sin(n) * 22, -MathHelper.cos(n) * 22, 1.3f, Ui.fade(0xFFFFE0B0, a));
		Ui.arc(ctx, 0, 0, 2, 3, 0, 360, Ui.fade(0xFF806040, a));
		Ui.centred(ctx, tr("power"), 0, 5, Ui.fade(0xFFFFB45A, a), .65f);
		if (SuitFlag.FLYING.on(p)) Ui.centred(ctx, tr("flight"), 0, 13, Ui.fade(Ui.RED, a * (time % 10 < 6 ? 1 : .3f)), .7f);
		ctx.getMatrices().pop();
	}

	private static void notices(DrawContext ctx, float w, float h, float a, int color) {
		long now = System.currentTimeMillis();
		NOTICES.removeIf(n -> now - n.at > 3200);
		float y = 34;
		for (Notice n : NOTICES) {
			float t = (now - n.at) / 1000f, k = a * Math.min(1, Math.min(t * 6, (3.2f - t) * 2)), scale = 1 + .5f * Math.max(0, .25f - t);
			Text text = Text.translatable(n.key);
			int c = n.warning ? Ui.RED : color;
			float half = Ui.font().getWidth(text) * scale / 2 + 9;
			boolean show = !n.warning || t > 1 || t % .25f < .16f;
			Ui.panel(ctx, w / 2 - half, y - 3, half * 2, 14, 4, Ui.fade(0xB0081018, k), Ui.fade(c, k));
			if (show) Ui.centred(ctx, text, w / 2, y, Ui.fade(c, k), scale);
			y += 17;
		}
	}
}
