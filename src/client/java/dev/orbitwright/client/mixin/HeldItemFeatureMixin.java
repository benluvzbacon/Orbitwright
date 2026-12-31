package dev.orbitwright.client.mixin;

import dev.orbitwright.client.cinema.Cinema;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.HeldItemFeatureRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Whoever is being suited up, or sits in the shuttle, has put away what they had in their hands. */
@Mixin(HeldItemFeatureRenderer.class)
abstract class HeldItemFeatureMixin {
	@Inject(method = "render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;ILnet/minecraft/entity/LivingEntity;FFFFFF)V", at = @At("HEAD"), cancellable = true)
	private void orbitwright$handsFree(MatrixStack matrices, VertexConsumerProvider buffers, int light, LivingEntity entity, float limb, float amount, float delta, float age, float headYaw, float headPitch, CallbackInfo ci) {
		if (entity instanceof PlayerEntity p && (Cinema.of(p) != null || dev.orbitwright.entity.StarshipEntity.of(p) != null)) ci.cancel();
	}
}
