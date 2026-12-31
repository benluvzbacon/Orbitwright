package dev.orbitwright.harness.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.orbitwright.harness.Film;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = GameRenderer.class, priority = 2000)
abstract class FilmLensMixin {
	@ModifyReturnValue(method = "getFov", at = @At("RETURN"))
	private double harness$fov(double own) {
		return Film.fov(own);
	}
}
