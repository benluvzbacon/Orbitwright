package dev.orbitwright.harness.mixin;

import dev.orbitwright.harness.Film;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.toast.ToastManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ToastManager.class, priority = 500)
abstract class FilmToastMixin {
	@Inject(method = "draw", at = @At("HEAD"), cancellable = true)
	private void harness$quiet(DrawContext context, CallbackInfo ci) {
		if (Film.clean) ci.cancel();
	}
}
