package dev.orbitwright.client.mixin;

import dev.orbitwright.client.gfx.Clouds;
import dev.orbitwright.client.gfx.Pipeline;
import dev.orbitwright.client.space.SpaceRenderer;
import dev.orbitwright.client.space.SpaceView;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Space is drawn over the sky; terrain and weather far below give way to the planet. */
@Mixin(WorldRenderer.class)
abstract class WorldRendererMixin {
	@Inject(method = "renderSky(Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;FLnet/minecraft/client/render/Camera;ZLjava/lang/Runnable;)V", at = @At("TAIL"))
	private void orbitwright$space(Matrix4f view, Matrix4f projection, float delta, Camera camera, boolean thickFog, Runnable fog, CallbackInfo ci) {
		SpaceRenderer.sky(view, projection, delta);
	}

	/** After the plain colours of the sky, before sun, moon and stars. */
	@Inject(method = "renderSky(Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;FLnet/minecraft/client/render/Camera;ZLjava/lang/Runnable;)V", at = @At(value = "INVOKE", ordinal = 0, remap = false,
			target = "Lcom/mojang/blaze3d/systems/RenderSystem;blendFuncSeparate(Lcom/mojang/blaze3d/platform/GlStateManager$SrcFactor;Lcom/mojang/blaze3d/platform/GlStateManager$DstFactor;Lcom/mojang/blaze3d/platform/GlStateManager$SrcFactor;Lcom/mojang/blaze3d/platform/GlStateManager$DstFactor;)V"))
	private void orbitwright$sky(Matrix4f view, Matrix4f projection, float delta, Camera camera, boolean thickFog, Runnable fog, CallbackInfo ci) {
		Pipeline.sky();
	}

	/** Shadows need a sun that does not pass straight overhead: its path is tilted, and sun, moon and stars with it. */
	@ModifyArg(method = "renderSky(Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;FLnet/minecraft/client/render/Camera;ZLjava/lang/Runnable;)V", at = @At(value = "INVOKE", ordinal = 3, target = "Lnet/minecraft/client/util/math/MatrixStack;multiply(Lorg/joml/Quaternionf;)V"))
	private Quaternionf orbitwright$tilt(Quaternionf turn) {
		float t = SpaceView.tilt();
		return t == 0 ? turn : new Quaternionf().rotationX(t).mul(turn);
	}

	/** An entity above land that is still being built is not drawn at all. In fast flight that would be the pilot, or the ship around them. */
	@com.llamalad7.mixinextras.injector.ModifyExpressionValue(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/WorldRenderer;isRenderingReady(Lnet/minecraft/util/math/BlockPos;)Z"), require = 0)
	private boolean orbitwright$always(boolean ready, @com.llamalad7.mixinextras.sugar.Local(ordinal = 0) net.minecraft.entity.Entity entity) {
		return ready || entity instanceof dev.orbitwright.entity.StarshipEntity || entity instanceof net.minecraft.entity.player.PlayerEntity;
	}

	@Inject(method = "renderLayer", at = @At("HEAD"), cancellable = true, require = 0)
	private void orbitwright$terrain(RenderLayer layer, double x, double y, double z, Matrix4f view, Matrix4f projection, CallbackInfo ci) {
		if (SpaceRenderer.skips(layer)) ci.cancel();
		else if (layer == RenderLayer.getTranslucent()) Pipeline.beforeWater();
	}

	@Inject(method = "renderClouds(Lnet/minecraft/client/util/math/MatrixStack;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;FDDD)V", at = @At("HEAD"), cancellable = true, require = 0)
	private void orbitwright$clouds(MatrixStack matrices, Matrix4f view, Matrix4f projection, float delta, double x, double y, double z, CallbackInfo ci) {
		if (SpaceRenderer.skipsClouds() || Clouds.on()) ci.cancel();
	}

	@Inject(method = "renderWeather", at = @At("HEAD"), cancellable = true, require = 0)
	private void orbitwright$weather(LightmapTextureManager light, float delta, double x, double y, double z, CallbackInfo ci) {
		if (SpaceRenderer.skipsWeather()) ci.cancel();
		else if (Pipeline.lights()) com.mojang.blaze3d.systems.RenderSystem.setShaderColor(2.1f, 1.75f, 1.15f, .5f);        // rain is not blue in this light
	}

	@Inject(method = "renderWeather", at = @At("TAIL"), require = 0)
	private void orbitwright$weatherDone(LightmapTextureManager light, float delta, double x, double y, double z, CallbackInfo ci) {
		com.mojang.blaze3d.systems.RenderSystem.setShaderColor(1, 1, 1, 1);
	}
}
