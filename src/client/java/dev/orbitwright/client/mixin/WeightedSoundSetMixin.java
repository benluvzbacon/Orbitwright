package dev.orbitwright.client.mixin;

import dev.orbitwright.client.fx.Mixer;
import net.minecraft.client.sound.Sound;
import net.minecraft.client.sound.SoundContainer;
import net.minecraft.client.sound.WeightedSoundSet;
import net.minecraft.util.math.random.Random;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/** The same recording is never heard twice running. */
@Mixin(WeightedSoundSet.class)
abstract class WeightedSoundSetMixin {
	@Shadow @Final private List<SoundContainer<Sound>> sounds;
	@Unique private Sound orbitwright$last;

	@Inject(method = "getSound(Lnet/minecraft/util/math/random/Random;)Lnet/minecraft/client/sound/Sound;", at = @At("RETURN"), cancellable = true)
	private void orbitwright$vary(Random random, CallbackInfoReturnable<Sound> cir) {
		Sound pick = cir.getReturnValue();
		if (sounds.size() < 2 || !Mixer.ours(pick.getIdentifier())) return;
		if (pick == orbitwright$last) cir.setReturnValue(pick = Mixer.other(pick, orbitwright$last, () -> sounds.get(random.nextInt(sounds.size())).getSound(random)));
		orbitwright$last = pick;
	}
}
