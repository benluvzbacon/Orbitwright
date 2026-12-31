package dev.orbitwright.client.mixin;

import dev.orbitwright.client.suit.SuitAnim;
import dev.orbitwright.suit.SuitSlot;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.CapeFeatureRenderer;
import net.minecraft.client.render.entity.feature.ElytraFeatureRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Capes and folded wings are under the back plate, not sticking through it. */
@Mixin({CapeFeatureRenderer.class, ElytraFeatureRenderer.class})
abstract class GearFeaturesMixin {
	@Inject(method = "render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;ILnet/minecraft/entity/Entity;FFFFFF)V", at = @At("HEAD"), cancellable = true)
	private void orbitwright$underSuit(MatrixStack matrices, VertexConsumerProvider buffers, int light, Entity entity, float limb, float amount, float delta, float age, float headYaw, float headPitch, CallbackInfo ci) {
		if (entity instanceof AbstractClientPlayerEntity p && (!p.isFallFlying() && SuitAnim.of(p).cramped() || dev.orbitwright.entity.StarshipEntity.of(p) != null)) ci.cancel();
	}
}
