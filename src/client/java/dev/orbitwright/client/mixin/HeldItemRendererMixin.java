package dev.orbitwright.client.mixin;

import dev.orbitwright.client.suit.FirstPerson;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HeldItemRenderer.class)
abstract class HeldItemRendererMixin {
	/** During a suit-up, and in the cockpit, the pilot sees their own body. */
	@Inject(method = "renderItem(FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider$Immediate;Lnet/minecraft/client/network/ClientPlayerEntity;I)V", at = @At("HEAD"), cancellable = true)
	private void orbitwright$ownBody(float delta, MatrixStack matrices, VertexConsumerProvider.Immediate buffers, net.minecraft.client.network.ClientPlayerEntity player, int light, CallbackInfo ci) {
		if (dev.orbitwright.client.cinema.Director.busy() || dev.orbitwright.client.cinema.Director.clean() || dev.orbitwright.client.ship.ShipView.aboard()) ci.cancel();
	}

	@Inject(method = "renderFirstPersonItem", at = @At("HEAD"), cancellable = true)
	private void orbitwright$aim(AbstractClientPlayerEntity player, float delta, float pitch, Hand hand, float swing, ItemStack stack, float equip, MatrixStack matrices, VertexConsumerProvider buffers, int light, CallbackInfo ci) {
		if (FirstPerson.hand(player, delta, hand, swing, stack, equip, matrices, buffers, light)) ci.cancel();
	}
}
