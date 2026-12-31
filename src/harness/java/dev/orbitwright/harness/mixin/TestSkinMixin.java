package dev.orbitwright.harness.mixin;

import dev.orbitwright.harness.TestSkin;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.util.SkinTextures;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayerEntity.class)
abstract class TestSkinMixin {
	@Inject(method = "getSkinTextures", at = @At("HEAD"), cancellable = true)
	private void harness$skin(CallbackInfoReturnable<SkinTextures> cir) {
		if (TestSkin.active != null) cir.setReturnValue(TestSkin.active);
	}
}
