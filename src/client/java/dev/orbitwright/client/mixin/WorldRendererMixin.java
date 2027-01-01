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

	@org.spongepowered.asm.mixin.Unique private boolean orbitwright$leaning;

	@Inject(method = "renderWeather", at = @At("HEAD"), cancellable = true, require = 0)
	private void orbitwright$weather(LightmapTextureManager light, float delta, double x, double y, double z, CallbackInfo ci) {
		// it falls out of the clouds, not on top of them
		orbitwright$fall = !Clouds.on() ? 1 : 1 - net.minecraft.util.math.MathHelper.clamp((float) (y - Clouds.BASE - 20) / 70, 0, 1);
		if (SpaceRenderer.skipsWeather() || orbitwright$fall <= 0) {
			ci.cancel();
			return;
		}
		float wind = dev.orbitwright.client.weather.Weather.wind() * .55f, a = dev.orbitwright.client.weather.Weather.windAngle();
		org.joml.Matrix4fStack m = com.mojang.blaze3d.systems.RenderSystem.getModelViewStack();         // the wind blows the rain aside
		m.pushMatrix();
		orbitwright$leaning = true;
		m.mul(new Matrix4f().m10(-net.minecraft.util.math.MathHelper.cos(a) * wind).m12(-net.minecraft.util.math.MathHelper.sin(a) * wind));
		com.mojang.blaze3d.systems.RenderSystem.applyModelViewMatrix();
		orbitwright$tone(1, 1, 1, 1);
	}

	@org.spongepowered.asm.mixin.Unique private float orbitwright$fall = 1;

	@org.spongepowered.asm.mixin.Unique
	private void orbitwright$tone(float r, float g, float b, float a) {
		com.mojang.blaze3d.systems.RenderSystem.setShaderColor(r, g, b, a * orbitwright$fall);
	}

	/** Rain is not as blue in this light, and not bright at night. */
	@Inject(method = "renderWeather", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;setShaderTexture(ILnet/minecraft/util/Identifier;)V", ordinal = 0, shift = At.Shift.AFTER), require = 0)
	private void orbitwright$rain(LightmapTextureManager light, float delta, double x, double y, double z, CallbackInfo ci) {
		float k = .35f + .65f * dev.orbitwright.client.gfx.Frame.dayness;
		if (Pipeline.lights()) orbitwright$tone(2.1f * k, 1.75f * k, 1.15f * k, .5f);
	}

	@Inject(method = "renderWeather", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;setShaderTexture(ILnet/minecraft/util/Identifier;)V", ordinal = 1, shift = At.Shift.AFTER), require = 0)
	private void orbitwright$snow(LightmapTextureManager light, float delta, double x, double y, double z, CallbackInfo ci) {
		float k = .4f + .6f * dev.orbitwright.client.gfx.Frame.dayness;
		if (Pipeline.lights()) orbitwright$tone(k, k, k, .9f);
	}

	/** At every way out: without rain the game leaves early. */
	@Inject(method = "renderWeather", at = @At("RETURN"), require = 0)
	private void orbitwright$weatherDone(LightmapTextureManager light, float delta, double x, double y, double z, CallbackInfo ci) {
		if (!orbitwright$leaning) return;
		orbitwright$leaning = false;
		com.mojang.blaze3d.systems.RenderSystem.getModelViewStack().popMatrix();
		com.mojang.blaze3d.systems.RenderSystem.applyModelViewMatrix();
		com.mojang.blaze3d.systems.RenderSystem.setShaderColor(1, 1, 1, 1);
	}
}
