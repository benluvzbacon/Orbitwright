package dev.orbitwright.client.suit;

import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

/** The pilot's own arms. */
public final class FirstPerson {
	/** true while vanilla computes the pose of its first-person arm, which must stay vanilla */
	public static boolean posing;
	private static final ModelPart REST = new ModelPart(java.util.List.of(), java.util.Map.of());

	/** Replaces the skin arm; returns true when the plates cover it completely. */
	public static boolean vanillaArm(MatrixStack matrices, VertexConsumerProvider buffers, int light, AbstractClientPlayerEntity player, ModelPart arm, boolean left) {
		SuitAnim anim = SuitAnim.of(player);
		SuitSlot slot = left ? SuitSlot.LEFT_ARM : SuitSlot.RIGHT_ARM;
		if (anim.type(slot) == null) return false;
		SuitRenderer.firstPersonArm(matrices, buffers, light, player, arm, left, 0);
		return anim.covers(slot);
	}

	/** Arm stretched out with the palm towards the target while a pulsar charges, fires or a held special runs. */
	public static boolean hand(AbstractClientPlayerEntity player, float delta, Hand hand, float swing, ItemStack stack, float equip, MatrixStack matrices, VertexConsumerProvider buffers, int light) {
		if (player.isUsingSpyglass() || player.isInvisible()) return false;
		boolean left = (hand == Hand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite()) == Arm.LEFT;
		SuitAnim anim = SuitAnim.of(player);
		SuitSlot slot = left ? SuitSlot.LEFT_ARM : SuitSlot.RIGHT_ARM;
		SuitType type = anim.type(slot);
		if (type == null || !anim.wears(slot)) return false;
		SuitType chest = anim.type(SuitSlot.CHEST);
		float shield = left && chest != null && chest.has(dev.orbitwright.suit.Ability.NANO_SHIELD) ? anim.special.get(delta) : 0;
		float blade = !left && chest != null && chest.has(dev.orbitwright.suit.Ability.ENERGY_BLADE) ? anim.special.get(delta) : 0;
		float aim = (left ? anim.aimLeft : anim.aimRight).get(delta), charge = (left ? anim.chargeLeft : anim.chargeRight).get(delta);
		float show = Math.max(aim, Math.max(shield, stack.isEmpty() ? blade : 0));
		if (show < .02f) return false;
		if (!stack.isEmpty() && show < .5f) return false;                // the held item stays until the arm is up
		float f = left ? -1 : 1, e = SuitAnim.ease(show), age = player.age + delta, shake = charge > .95f ? .004f : 0;
		boolean heavy = type == SuitType.MK_44;
		matrices.push();
		float sw = MathHelper.sin(MathHelper.sqrt(swing) * MathHelper.PI);
		if (shield > aim) {
			matrices.translate(-.34f + MathHelper.sin(age * .07f) * .006f, -.30f - (1 - e) * .8f, -.62f);
			matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-58));
			matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-8));
		} else if (blade > aim) {
			matrices.translate(.46f - sw * .35f, -.46f - (1 - e) * .8f + sw * .2f, -.38f - sw * .2f);
			matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(16 + sw * 65));
			matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(38 - sw * 40));
		} else {
			float kick = (left ? anim.recoilLeft : anim.recoilRight).get(delta);
			matrices.translate(f * (.52f + MathHelper.sin(age * 2.9f) * shake), -.50f - (1 - e) * .75f + MathHelper.cos(age * 3.3f) * shake + MathHelper.sin(age * .08f) * .005f + .05f * kick, -.36f + (1 - e) * .3f + .30f * kick);
			matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(f * 14));
			matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(15 - (1 - e) * 40 + 14 * kick));
		}
		if (heavy) matrices.scale(.62f, .62f, .62f);
		matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(180));
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-90));
		matrices.translate((left ? -5.4f : 5.4f) / 16f, -4.5f / 16f, 0);
		REST.pitch = REST.yaw = REST.roll = 0;
		SuitRenderer.firstPersonArm(matrices, buffers, light, player, REST, left, aim);
		matrices.pop();
		return true;
	}
}
