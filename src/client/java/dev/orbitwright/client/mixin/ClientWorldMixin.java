package dev.orbitwright.client.mixin;

import dev.orbitwright.client.space.SpaceView;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientWorld.class)
abstract class ClientWorldMixin {
	/** Above the air it is day wherever the Earth does not stand before the sun. */
	@Inject(method = "getSkyBrightness", at = @At("RETURN"), cancellable = true)
	private void orbitwright$sunlight(float delta, CallbackInfoReturnable<Float> cir) {
		float dark = SpaceView.dark();
		if (dark > 0) cir.setReturnValue(cir.getReturnValue() + (SpaceView.sunlight() - cir.getReturnValue()) * dark);
	}
}
