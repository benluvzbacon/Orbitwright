package dev.orbitwright.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.orbitwright.client.gfx.Pipeline;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While the world is drawn with the light of the mod, the game gets the mod's programs instead of its own. */
@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
	@Inject(method = "renderWorld", at = @At("TAIL"))
	private void orbitwright$finish(RenderTickCounter counter, CallbackInfo ci) {
		Pipeline.finish();
	}

	@ModifyReturnValue(method = "getRenderTypeSolidProgram", at = @At("RETURN"))
	private static ShaderProgram orbitwright$solid(ShaderProgram p) {
		return Pipeline.swap(Pipeline.Kind.SOLID, p);
	}

	@ModifyReturnValue(method = "getRenderTypeCutoutMippedProgram", at = @At("RETURN"))
	private static ShaderProgram orbitwright$mipped(ShaderProgram p) {
		return Pipeline.swap(Pipeline.Kind.MIPPED, p);
	}

	@ModifyReturnValue(method = "getRenderTypeCutoutProgram", at = @At("RETURN"))
	private static ShaderProgram orbitwright$cutout(ShaderProgram p) {
		return Pipeline.swap(Pipeline.Kind.CUTOUT, p);
	}

	@ModifyReturnValue(method = "getRenderTypeTranslucentProgram", at = @At("RETURN"))
	private static ShaderProgram orbitwright$water(ShaderProgram p) {
		return Pipeline.swap(Pipeline.Kind.WATER, p);
	}

	@ModifyReturnValue(method = {"getRenderTypeEntitySolidProgram", "getRenderTypeEntityCutoutProgram", "getRenderTypeEntityCutoutNoNullProgram", "getRenderTypeEntityCutoutNoNullZOffsetProgram",
			"getRenderTypeEntitySmoothCutoutProgram", "getRenderTypeEntityTranslucentProgram", "getRenderTypeEntityNoOutlineProgram"}, at = @At("RETURN"))
	private static ShaderProgram orbitwright$entity(ShaderProgram p) {
		return Pipeline.swap(Pipeline.Kind.ENTITY, p);
	}

	@ModifyReturnValue(method = {"getRenderTypeArmorCutoutNoCullProgram", "getRenderTypeEntityTranslucentCullProgram", "getRenderTypeItemEntityTranslucentCullProgram"}, at = @At("RETURN"))
	private static ShaderProgram orbitwright$plain(ShaderProgram p) {
		return Pipeline.swap(Pipeline.Kind.PLAIN, p);
	}

	@ModifyReturnValue(method = "getRenderTypeEyesProgram", at = @At("RETURN"))
	private static ShaderProgram orbitwright$eyes(ShaderProgram p) {
		return Pipeline.swap(Pipeline.Kind.GLOW, p);
	}

	@ModifyReturnValue(method = "getRenderTypeBeaconBeamProgram", at = @At("RETURN"))
	private static ShaderProgram orbitwright$beam(ShaderProgram p) {
		return Pipeline.swap(Pipeline.Kind.BEAM, p);
	}
}
