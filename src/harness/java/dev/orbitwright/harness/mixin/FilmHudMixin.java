package dev.orbitwright.harness.mixin;

import dev.orbitwright.harness.Film;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hearts, hunger, slots and chat have no business in the film. */
@Mixin(InGameHud.class)
abstract class FilmHudMixin {
	@Inject(method = {"renderMainHud", "renderChat", "renderExperienceLevel"}, at = @At("HEAD"), cancellable = true)
	private void harness$quiet(DrawContext context, RenderTickCounter counter, CallbackInfo ci) {
		if (Film.clean) ci.cancel();
	}
}
