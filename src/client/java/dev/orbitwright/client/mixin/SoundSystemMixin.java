package dev.orbitwright.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.orbitwright.client.fx.Mixer;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.sound.SoundSystem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SoundSystem.class)
abstract class SoundSystemMixin {
	private static final String PLAY = "play(Lnet/minecraft/client/sound/SoundInstance;)V";

	@ModifyExpressionValue(method = PLAY, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/sound/SoundInstance;getVolume()F"))
	private float orbitwright$volume(float volume, @Local(argsOnly = true) SoundInstance sound) {
		return Mixer.volume(sound, volume);
	}

	@ModifyExpressionValue(method = PLAY, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/sound/SoundSystem;getAdjustedPitch(Lnet/minecraft/client/sound/SoundInstance;)F"))
	private float orbitwright$pitch(float pitch, @Local(argsOnly = true) SoundInstance sound) {
		return Mixer.pitch(sound, pitch);
	}
}
