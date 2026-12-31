package dev.orbitwright.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.orbitwright.client.gfx.Pipeline;
import dev.orbitwright.client.space.Passage;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.DownloadingTerrainScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.sound.SoundManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Between orbit and the Moon the flight goes on while the next world arrives: no screen that lets go of the controls, no silence, no black frame. */
@Mixin(MinecraftClient.class)
abstract class MinecraftClientMixin {
	/** The layered way of drawing glass and water cannot be combined with the light of the mod, which does it better anyway. */
	@ModifyReturnValue(method = "isFabulousGraphicsOrBetter", at = @At("RETURN"))
	private static boolean orbitwright$simple(boolean fabulous) {
		return fabulous && !Pipeline.wanted();
	}

	@Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
	private void orbitwright$open(Screen screen, CallbackInfo ci) {
		if (screen instanceof DownloadingTerrainScreen && Passage.seamless()) ci.cancel();
	}

	@WrapWithCondition(method = "reset", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/sound/SoundManager;stopAll()V"))
	private boolean orbitwright$sound(SoundManager sounds, Screen screen) {
		return !(screen instanceof DownloadingTerrainScreen) || !Passage.seamless();
	}

	@WrapWithCondition(method = "reset", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/MinecraftClient;render(Z)V"))
	private boolean orbitwright$frame(MinecraftClient client, boolean tick, Screen screen) {
		return !(screen instanceof DownloadingTerrainScreen) || !Passage.seamless();
	}
}
