package dev.orbitwright.client.mixin;

import dev.orbitwright.client.cinema.Director;
import dev.orbitwright.client.suit.FirstPerson;
import dev.orbitwright.client.suit.SuitAnim;
import dev.orbitwright.suit.Ability;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerEntityRenderer.class)
abstract class PlayerEntityRendererMixin {
	/** The second skin layer goes as soon as the suit starts to close, the limb itself once it is enclosed. */
	@Inject(method = "setModelPose", at = @At("TAIL"))
	private void orbitwright$hideCovered(AbstractClientPlayerEntity player, CallbackInfo ci) {
		if (player.isSpectator() || player.isInvisible()) return;
		SuitAnim a = SuitAnim.of(player);
		PlayerEntityModel<?> m = ((PlayerEntityRenderer) (Object) this).getModel();
		// liquid metal runs over the hair as well, and comes off it again when the hood opens
		SuitType hood = a.type(SuitSlot.HELMET);
		boolean liquid = hood != null && hood.has(Ability.LIQUID_METAL);
		if (a.touches(SuitSlot.HELMET) && (!liquid || a.covers(SuitSlot.HELMET) && a.mask() < .02f)) m.hat.visible = false;
		if (a.covers(SuitSlot.HELMET) && a.mask() < .02f) m.head.visible = false;
		if (Director.headless(player)) m.head.visible = m.hat.visible = false;
		if (a.touches(SuitSlot.CHEST)) m.jacket.visible = false;
		if (a.touches(SuitSlot.LEFT_ARM)) m.leftSleeve.visible = false;
		if (a.touches(SuitSlot.RIGHT_ARM)) m.rightSleeve.visible = false;
		if (a.touches(SuitSlot.LEFT_LEG)) m.leftPants.visible = false;
		if (a.touches(SuitSlot.RIGHT_LEG)) m.rightPants.visible = false;
		if (a.covers(SuitSlot.CHEST)) m.body.visible = false;
		if (a.covers(SuitSlot.LEFT_ARM)) m.leftArm.visible = false;
		if (a.covers(SuitSlot.RIGHT_ARM)) m.rightArm.visible = false;
		if (a.covers(SuitSlot.LEFT_LEG)) m.leftLeg.visible = false;
		if (a.covers(SuitSlot.RIGHT_LEG)) m.rightLeg.visible = false;
	}

	/** The whole body sinks along with the bow, not in one step. */
	@Inject(method = "getPositionOffset(Lnet/minecraft/client/network/AbstractClientPlayerEntity;F)Lnet/minecraft/util/math/Vec3d;", at = @At("HEAD"), cancellable = true)
	private void orbitwright$duck(AbstractClientPlayerEntity player, float delta, org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<net.minecraft.util.math.Vec3d> ci) {
		float k = SuitAnim.of(player).ducked(delta);
		if (k >= 0) ci.setReturnValue(new net.minecraft.util.math.Vec3d(0, player.getScale() * -2 / 16 * k, 0));
	}

	@Inject(method = "renderArm", at = @At("HEAD"))
	private void orbitwright$armStart(MatrixStack matrices, VertexConsumerProvider buffers, int light, AbstractClientPlayerEntity player, ModelPart arm, ModelPart sleeve, CallbackInfo ci) {
		FirstPerson.posing = true;
	}

	@Inject(method = "renderArm", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/VertexConsumerProvider;getBuffer(Lnet/minecraft/client/render/RenderLayer;)Lnet/minecraft/client/render/VertexConsumer;", ordinal = 0), cancellable = true)
	private void orbitwright$suitArm(MatrixStack matrices, VertexConsumerProvider buffers, int light, AbstractClientPlayerEntity player, ModelPart arm, ModelPart sleeve, CallbackInfo ci) {
		FirstPerson.posing = false;
		boolean left = arm == ((PlayerEntityRenderer) (Object) this).getModel().leftArm;
		if (FirstPerson.vanillaArm(matrices, buffers, light, player, arm, left)) ci.cancel();
	}

	@Inject(method = "setupTransforms(Lnet/minecraft/client/network/AbstractClientPlayerEntity;Lnet/minecraft/client/util/math/MatrixStack;FFFF)V", at = @At("HEAD"))
	private void orbitwright$seat(AbstractClientPlayerEntity player, MatrixStack matrices, float progress, float bodyYaw, float delta, float scale, CallbackInfo ci) {
		dev.orbitwright.client.ship.ShipView.seat(player, matrices, delta, scale);
	}

	/** The whole body leans into the flight direction. */
	@Inject(method = "setupTransforms(Lnet/minecraft/client/network/AbstractClientPlayerEntity;Lnet/minecraft/client/util/math/MatrixStack;FFFF)V", at = @At("TAIL"))
	private void orbitwright$lean(AbstractClientPlayerEntity player, MatrixStack matrices, float progress, float bodyYaw, float delta, float scale, CallbackInfo ci) {
		SuitAnim a = SuitAnim.of(player);
		orbitwright$tilt(a, player, matrices, delta);
		// a Mammoth does not make its pilot any bigger: they keep their size and sit up there inside it
		float own = dev.orbitwright.client.suit.Mech.own(player), lift = a.lift(player, delta);
		if (own == scale && lift == 0) return;
		matrices.translate(0, lift / scale, 0);
		matrices.scale(own / scale, own / scale, own / scale);
	}

	@org.spongepowered.asm.mixin.Unique
	private static void orbitwright$tilt(SuitAnim a, AbstractClientPlayerEntity player, MatrixStack matrices, float delta) {
		float fly = a.fly.get(delta);
		if (fly < .01f) return;
		matrices.translate(0, 1, 0);
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-a.tilt.get(delta) * fly));
		matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees((a.side.get(delta) + a.steer.get(delta)) * fly));
		matrices.translate(0, -1 + MathHelper.sin((player.age + delta) * .11f) * .03f * fly, 0);
	}
}
