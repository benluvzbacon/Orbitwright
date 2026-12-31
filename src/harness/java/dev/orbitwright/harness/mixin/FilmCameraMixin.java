package dev.orbitwright.harness.mixin;

import dev.orbitwright.harness.Film;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.world.BlockView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** After the mod has had its say about the camera. */
@Mixin(value = Camera.class, priority = 2000)
abstract class FilmCameraMixin {
	@Inject(method = "update", at = @At("TAIL"))
	private void harness$place(BlockView area, Entity focus, boolean third, boolean inverse, float delta, CallbackInfo ci) {
		Film.camera((Camera) (Object) this, delta);
	}
}
