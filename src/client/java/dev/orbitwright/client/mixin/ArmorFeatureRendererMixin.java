package dev.orbitwright.client.mixin;

import dev.orbitwright.client.suit.SuitAnim;
import dev.orbitwright.suit.SuitSlot;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.ArmorFeatureRenderer;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Ordinary armour is bulkier than the suit's under-layer, so what the suit covers is not drawn. It still protects. */
@Mixin(ArmorFeatureRenderer.class)
abstract class ArmorFeatureRendererMixin {
	@Inject(method = "renderArmor", at = @At("HEAD"), cancellable = true)
	private void orbitwright$underSuit(MatrixStack matrices, VertexConsumerProvider buffers, LivingEntity entity, EquipmentSlot slot, int light, BipedEntityModel<?> model, CallbackInfo ci) {
		if (!(entity instanceof AbstractClientPlayerEntity p)) return;
		SuitAnim a = SuitAnim.of(p);
		boolean hidden = switch (slot) {
			case HEAD -> a.touches(SuitSlot.HELMET) || dev.orbitwright.client.cinema.Director.headless(p);
			case CHEST -> a.touches(SuitSlot.CHEST) || a.touches(SuitSlot.LEFT_ARM) || a.touches(SuitSlot.RIGHT_ARM);
			default -> a.touches(SuitSlot.LEFT_LEG) || a.touches(SuitSlot.RIGHT_LEG);
		};
		if (hidden) ci.cancel();
	}
}
