package dev.orbitwright.client.suit;

import dev.orbitwright.client.cinema.Director;
import dev.orbitwright.client.fx.Fx;
import dev.orbitwright.client.mesh.MeshRenderer;
import dev.orbitwright.client.mesh.Nanites;
import dev.orbitwright.suit.Ability;
import dev.orbitwright.suit.SuitFlag;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix4f;

/** Draws the worn suit and its light effects on a player. */
public final class SuitRenderer extends FeatureRenderer<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> {
	/** Set by screens while they draw a player, because their matrices are not camera-relative. */
	public static boolean gui;

	public SuitRenderer(FeatureRendererContext<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> context) {
		super(context);
	}

	@Override
	public void render(MatrixStack matrices, VertexConsumerProvider buffers, int light, AbstractClientPlayerEntity player, float limb, float amount, float delta, float age, float headYaw, float headPitch) {
		if (player.isInvisible() || player.isSpectator()) return;
		SuitAnim anim = SuitAnim.of(player);
		SuitRig rig = anim.rig;
		if (anim.cinema != null) anim.cinema.draw(matrices, buffers, light, delta, age, gui ? MeshRenderer.View.GUI : MeshRenderer.View.WORLD, Director.headless(player));
		int overlay = LivingEntityRenderer.getOverlay(player, 0);
		if (!anim.under.isEmpty()) anim.under.draw(matrices, buffers, light, overlay, gui ? MeshRenderer.View.GUI : MeshRenderer.View.WORLD);
		if (rig.isEmpty()) return;
		SuitType helmet = rig.type[0];
		if (Director.headless(player)) rig.type[0] = null;                      // the inside of the own helmet would be all one sees
		rig.draw(matrices, buffers, light, overlay, gui ? MeshRenderer.View.GUI : MeshRenderer.View.WORLD);
		rig.type[0] = helmet;
		if (!gui) effects(rig, anim, player, matrices, buffers, delta, age, light);
	}

	private static void effects(SuitRig rig, SuitAnim anim, AbstractClientPlayerEntity player, MatrixStack matrices, VertexConsumerProvider buffers, float delta, float age, int light) {
		SuitType chest = anim.type(SuitSlot.CHEST), boots = anim.type(SuitSlot.LEFT_LEG);
		float power = Math.min(1, anim.power.get(delta)), thrust = anim.thrust.get(delta) * power, scale = player.getScale();
		if (chest != null) {
			Matrix4f body = rig.bone(matrices, SuitSlot.CHEST, "body");
			if (body != null) {
				float charge = anim.corebeam.get(delta), y = SuitRig.reactorY(chest), z = SuitRig.reactorZ(chest);
				Fx.halo(buffers, body, 0, y, z, (chest == SuitType.MK_44 ? .42f : .30f) * scale * (1 + charge * 1.6f), chest.thrusterColor, power * (.42f + charge * .55f));
			}
		}
		for (int i = 0; i < 2; i++) {
			boolean left = i == 0;
			SuitSlot leg = left ? SuitSlot.LEFT_LEG : SuitSlot.RIGHT_LEG, arm = left ? SuitSlot.LEFT_ARM : SuitSlot.RIGHT_ARM;
			if (thrust > .02f && boots != null && anim.type(leg) != null) {
				Matrix4f shin = rig.bone(matrices, leg, left ? "left_shin" : "right_shin");
				boolean heavy = boots == SuitType.MK_44;
				if (shin != null) {
					Fx.flame(buffers, shin, SuitRig.bootX(boots, left), SuitRig.bootY(boots), 0, heavy ? 1.9f : 1.05f, heavy ? 17 : 13, boots.thrusterColor, thrust, age + i * 7);
					Fx.halo(buffers, shin, SuitRig.bootX(boots, left), SuitRig.bootY(boots) + .6f, 0, .34f * scale, boots.thrusterColor, thrust * .7f);
				}
			}
			SuitType a = anim.type(arm);
			if (a == null || !a.has(Ability.PULSARS)) continue;
			float charge = (left ? anim.chargeLeft : anim.chargeRight).get(delta), aim = (left ? anim.aimLeft : anim.aimRight).get(delta), jet = thrust * (1 - aim) * .8f;
			if (charge < .01f && jet < .02f && aim < .02f) continue;
			Matrix4f hand = rig.bone(matrices, arm, left ? "left_forearm" : "right_forearm");
			if (hand != null) palm(buffers, hand, a, left, charge, aim, jet, power, scale, age);
		}
		special(rig, anim, chest, matrices, buffers, delta, age, light);
	}

	private static void palm(VertexConsumerProvider buffers, Matrix4f hand, SuitType type, boolean left, float charge, float aim, float jet, float power, float scale, float age) {
		boolean heavy = type == SuitType.MK_44;
		float x = SuitRig.palmX(type, left), y = SuitRig.palmY(type);
		if (jet > .02f) Fx.flame(buffers, hand, x, y, 0, heavy ? 1.3f : .62f, heavy ? 10 : 7, type.thrusterColor, jet, age + (left ? 3 : 11));
		Fx.halo(buffers, hand, x, y + .5f, 0, (heavy ? .34f : .16f) * scale * (1 + charge * 1.7f), type.thrusterColor, power * (aim * .35f + charge * .75f + jet * .4f));
		if (charge > .05f) for (int i = 0; i < 3; i++) {               // energy drawn into the palm
			float t = (age * .07f + i / 3f) % 1, r = (1 - t) * (heavy ? 5 : 2.6f), a = age * .35f + i * 2.1f;
			Fx.halo(buffers, hand, x + MathHelper.cos(a) * r, y + 1.5f + (1 - t) * 2, MathHelper.sin(a) * r, .045f * scale, 0xFFFFFF, charge * t);
		}
	}

	/** Nano shield and energy blade are part of the arm, so they follow it in every view. */
	private static void special(SuitRig rig, SuitAnim anim, SuitType chest, MatrixStack matrices, VertexConsumerProvider buffers, float delta, float age, int light) {
		float s = anim.special.get(delta);
		if (chest == null || s < .02f) return;
		if (chest.has(Ability.NANO_SHIELD)) {
			Matrix4f arm = rig.bone(matrices, SuitSlot.LEFT_ARM, "left_forearm");
			if (arm != null) Nanites.shield(buffers, arm, 3.2f, 2.5f, 0, s, light, 0xB0182A, 0xDDA84A, 0x7FE3FF, age);
		} else if (chest.has(Ability.ENERGY_BLADE)) {
			Matrix4f arm = rig.bone(matrices, SuitSlot.RIGHT_ARM, "right_forearm");
			if (arm != null) blade(buffers, arm, s, age, light);
		}
	}

	private static void blade(VertexConsumerProvider buffers, Matrix4f m, float s, float age, int light) {
		Nanites.hilt(buffers, m, -3f, 3.5f, 17, s, light, 0xE6B450, 0xA81420);
		VertexConsumer out = buffers.getBuffer(RenderLayer.getDragonRays());
		float len = 17 * s, y0 = 3.5f, x = -3f;
		int core = 0xF0FFFFFF, body = 0xB070DCFF, edge = 0x004FC8FF;
		float w = 1.5f, flick = 1 + .05f * MathHelper.sin(age * 1.9f);
		float[][] ring = {{0, w}, {.38f, 0}, {0, -w}, {-.38f, 0}};
		for (int i = 0; i < 4; i++) {
			float[] a = ring[i], b = ring[(i + 1) % 4];
			face(out, m, x, y0, a, b, .45f, len * .97f, core, core);
			face(out, m, x, y0, a, b, 1f, len, body, body);
			face(out, m, x, y0, a, b, 1.9f * flick, len * 1.03f, 0x5070DCFF, edge);
		}
		Fx.halo(buffers, m, x, y0 + len * .5f, 0, .5f * s, 0x4FC8FF, .5f * s);
	}

	private static void face(VertexConsumer out, Matrix4f m, float x, float y, float[] a, float[] b, float k, float len, int c0, int c1) {
		float mid = y + len * .72f, tip = y + len;
		float[][] v = {{x + a[0] * k, y, a[1] * k}, {x + b[0] * k, y, b[1] * k}, {x + b[0] * k * .8f, mid, b[1] * k * .8f}, {x + a[0] * k * .8f, mid, a[1] * k * .8f}, {x, tip, 0}};
		int[][] t = {{0, 1, 2}, {0, 2, 3}, {3, 2, 4}};
		for (int[] q : t) for (int side = 0; side < 2; side++) for (int j = 0; j < 3; j++) {
			int i = q[side == 0 ? j : 2 - j];
			out.vertex(m, v[i][0], v[i][1], v[i][2]).color(i < 2 ? c0 : c1);
		}
	}

	// ------------------------------------------------------------------ first person

	/** Suit arm in the pilot's own view, drawn with the transform of the vanilla arm. */
	public static void firstPersonArm(MatrixStack matrices, VertexConsumerProvider buffers, int light, AbstractClientPlayerEntity player, net.minecraft.client.model.ModelPart arm, boolean left, float aim) {
		SuitAnim anim = SuitAnim.of(player);
		SuitSlot slot = left ? SuitSlot.LEFT_ARM : SuitSlot.RIGHT_ARM;
		SuitType type = anim.type(slot);
		if (type == null) return;
		float delta = net.minecraft.client.MinecraftClient.getInstance().getRenderTickCounter().getTickDelta(true);
		SuitRig rig = anim.rig;
		SuitType[] keep = rig.type.clone();
		float[] saved = rig.part[slot.ordinal()].clone(), reveal = rig.reveal.clone();
		org.joml.Matrix4f base = rig.base;
		float bend = rig.elbow[left ? 1 : 0];
		rig.base = null;
		rig.elbow[left ? 1 : 0] = 0;
		for (int i = 0; i < 6; i++) rig.type[i] = i == slot.ordinal() ? type : null;
		rig.reveal[slot.ordinal()] = Math.max(.02f, anim.reveal(slot, delta));
		rig.power = anim.power.get(delta);
		float[] p = rig.part[slot.ordinal()];
		p[0] = p[2] = 0;
		p[1] = 0;
		p[3] = arm.pitch;
		p[4] = arm.yaw;
		p[5] = arm.roll;
		if (type == SuitType.MK_44) p[0] = left ? -2.6f : 2.6f;
		rig.near = true;
		rig.draw(matrices, buffers, light, net.minecraft.client.render.OverlayTexture.DEFAULT_UV, MeshRenderer.View.WORLD);
		rig.near = false;
		float charge = (left ? anim.chargeLeft : anim.chargeRight).get(delta), power = Math.min(1, rig.power);
		Matrix4f hand = rig.bone(matrices, slot, left ? "left_forearm" : "right_forearm");
		if (hand != null && type.has(Ability.PULSARS) && (charge > .01f || aim > .02f)) palm(buffers, hand, type, left, charge, aim, 0, power, .36f, player.age + delta);
		SuitType chest = anim.type(SuitSlot.CHEST);
		float s = anim.special.get(delta);
		if (hand != null && chest != null && s > .02f) {
			if (left && chest.has(Ability.NANO_SHIELD)) Nanites.shield(buffers, hand, 3.2f, 2.5f, 0, s, light, 0xB0182A, 0xDDA84A, 0x7FE3FF, player.age + delta);
			if (!left && chest.has(Ability.ENERGY_BLADE)) blade(buffers, hand, s, player.age + delta, light);
		}
		System.arraycopy(keep, 0, rig.type, 0, 6);
		System.arraycopy(saved, 0, p, 0, 6);
		System.arraycopy(reveal, 0, rig.reveal, 0, 6);
		rig.base = base;
		rig.elbow[left ? 1 : 0] = bend;
	}

	public static boolean flying(AbstractClientPlayerEntity p) {
		return SuitFlag.FLYING.on(p);
	}
}
