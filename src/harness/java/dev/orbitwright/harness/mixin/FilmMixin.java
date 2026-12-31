package dev.orbitwright.harness.mixin;

import dev.orbitwright.harness.Film;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftClient.class)
abstract class FilmMixin {
	@Inject(method = "render(Z)V", at = @At("HEAD"))
	private void harness$before(boolean tick, CallbackInfo ci) {
		Film.before();
	}

	@Inject(method = "render(Z)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gl/Framebuffer;draw(II)V"))
	private void harness$after(boolean tick, CallbackInfo ci) {
		Film.after();
	}
}
