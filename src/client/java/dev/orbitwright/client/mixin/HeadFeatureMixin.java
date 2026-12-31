package dev.orbitwright.client.mixin;

import dev.orbitwright.client.cinema.Director;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.HeadFeatureRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A pumpkin on the own head must not fill the cockpit. */
@Mixin(HeadFeatureRenderer.class)
abstract class HeadFeatureMixin {
	@Inject(method = "render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;ILnet/minecraft/entity/LivingEntity;FFFFFF)V", at = @At("HEAD"), cancellable = true)
	private void orbitwright$inside(MatrixStack matrices, VertexConsumerProvider buffers, int light, LivingEntity entity, float limb, float amount, float delta, float age, float headYaw, float headPitch, CallbackInfo ci) {
		if (Director.headless(entity)) ci.cancel();
	}
}
