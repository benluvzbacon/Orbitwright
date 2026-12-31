package dev.orbitwright.client.mixin;

import dev.orbitwright.client.space.SpaceRenderer;
import net.minecraft.client.render.BackgroundRenderer;
import net.minecraft.client.render.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BackgroundRenderer.class)
abstract class BackgroundRendererMixin {
	@Inject(method = "applyFog", at = @At("TAIL"))
	private static void orbitwright$open(Camera camera, BackgroundRenderer.FogType type, float distance, boolean thick, float delta, CallbackInfo ci) {
		if (type == BackgroundRenderer.FogType.FOG_TERRAIN) SpaceRenderer.openFog();
	}
}
