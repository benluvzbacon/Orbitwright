package dev.orbitwright.client.mixin;

import dev.orbitwright.client.gfx.Pipeline;
import net.minecraft.client.gl.Framebuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Framebuffer.class)
abstract class FramebufferMixin {
	@Inject(method = "initFbo", at = @At("TAIL"))
	private void orbitwright$new(int width, int height, boolean getError, CallbackInfo ci) {
		Pipeline.stale();
	}
}
