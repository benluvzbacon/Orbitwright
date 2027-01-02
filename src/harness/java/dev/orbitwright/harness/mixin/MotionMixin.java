package dev.orbitwright.harness.mixin;

import dev.orbitwright.client.suit.SuitAnim;
import dev.orbitwright.harness.Motion;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = SuitAnim.class, remap = false)
abstract class MotionMixin {
	@Inject(method = "pose", at = @At("TAIL"), remap = false)
	private void harness$picture(PlayerEntityModel<?> m, AbstractClientPlayerEntity p, float limb, float amount, float age, float headYaw, float headPitch, CallbackInfo ci) {
		if (p == MinecraftClient.getInstance().player) Motion.picture((SuitAnim) (Object) this, m, p.age, Math.clamp(age - p.age, 0f, 1f));
	}
}
