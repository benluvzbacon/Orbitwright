package dev.orbitwright.client.mixin;

import dev.orbitwright.client.suit.FirstPerson;
import dev.orbitwright.client.suit.SuitAnim;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Arm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerEntityModel.class)
abstract class PlayerEntityModelMixin<T extends LivingEntity> extends BipedEntityModel<T> {
	@Unique
	private SuitAnim orbitwright$anim;

	private PlayerEntityModelMixin(ModelPart root) {
		super(root);
	}

	@Inject(method = "setAngles(Lnet/minecraft/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void orbitwright$pose(T entity, float limb, float amount, float age, float headYaw, float headPitch, CallbackInfo ci) {
		if (FirstPerson.posing || !(entity instanceof AbstractClientPlayerEntity player)) return;
		PlayerEntityModel<?> self = (PlayerEntityModel<?>) (Object) this;
		dev.orbitwright.client.ship.ShipView.pose(self, player);
		SuitAnim anim = SuitAnim.of(player);
		anim.pose(self, player, limb, amount, age, headYaw, headPitch);
		orbitwright$anim = anim;
		self.hat.copyTransform(head);
		self.leftPants.copyTransform(leftLeg);
		self.rightPants.copyTransform(rightLeg);
		self.leftSleeve.copyTransform(leftArm);
		self.rightSleeve.copyTransform(rightArm);
		self.jacket.copyTransform(body);
	}

	/** Held items sit in the fist of the armour: at the end of a bent arm, or in that of the Mammoth around its pilot. */
	@Inject(method = "setArmAngle", at = @At("HEAD"), cancellable = true)
	private void orbitwright$fist(Arm arm, MatrixStack matrices, CallbackInfo ci) {
		dev.orbitwright.client.suit.SuitRig fist = orbitwright$anim == null ? null : orbitwright$anim.fist(arm == Arm.LEFT);
		if (fist == null) return;
		fist.hand(matrices, arm == Arm.LEFT);
		ci.cancel();
	}
}
