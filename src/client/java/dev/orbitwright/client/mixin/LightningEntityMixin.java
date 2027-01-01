package dev.orbitwright.client.mixin;

import dev.orbitwright.client.weather.Bolts;
import net.minecraft.entity.LightningEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** The game's lightning is drawn and heard like all the other bolts: with branches, and with thunder that needs time. */
@Mixin(LightningEntity.class)
abstract class LightningEntityMixin {
	@Redirect(method = "tick", at = @At(value = "INVOKE", ordinal = 0, target = "Lnet/minecraft/world/World;playSound(DDDLnet/minecraft/sound/SoundEvent;Lnet/minecraft/sound/SoundCategory;FFZ)V"))
	private void orbitwright$thunder(World w, double x, double y, double z, SoundEvent sound, SoundCategory category, float volume, float pitch, boolean delay) {
		LightningEntity e = (LightningEntity) (Object) this;
		Bolts.strike(e.getPos(), e.seed);
	}

	@Redirect(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;setLightningTicksLeft(I)V"))
	private void orbitwright$flash(World w, int ticks) {}
}
