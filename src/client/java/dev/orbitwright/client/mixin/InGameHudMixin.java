package dev.orbitwright.client.mixin;

import dev.orbitwright.client.cinema.Director;
import dev.orbitwright.client.hud.OwHud;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InGameHud.class)
abstract class InGameHudMixin {
	@Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
	private void orbitwright$ownCrosshair(DrawContext context, RenderTickCounter counter, CallbackInfo ci) {
		if (OwHud.replacesCrosshair() || Director.busy() || Director.clean()) ci.cancel();
	}

	@Inject(method = {"renderMainHud", "renderExperienceLevel", "renderStatusEffectOverlay"}, at = @At("HEAD"), cancellable = true)
	private void orbitwright$clean(DrawContext context, RenderTickCounter counter, CallbackInfo ci) {
		if (Director.clean()) ci.cancel();
	}
}
