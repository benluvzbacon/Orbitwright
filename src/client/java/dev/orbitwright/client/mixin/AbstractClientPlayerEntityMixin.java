package dev.orbitwright.client.mixin;

import dev.orbitwright.client.suit.SuitAnim;
import dev.orbitwright.suit.SuitFlag;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayerEntity.class)
abstract class AbstractClientPlayerEntityMixin {
	/** The view widens under boost; follows the vanilla "FOV effects" accessibility slider. */
	@Inject(method = "getFovMultiplier", at = @At("RETURN"), cancellable = true)
	private void orbitwright$boostFov(CallbackInfoReturnable<Float> cir) {
		AbstractClientPlayerEntity self = (AbstractClientPlayerEntity) (Object) this;
		dev.orbitwright.entity.StarshipEntity ship = dev.orbitwright.entity.StarshipEntity.of(self);
		if (ship != null) {
			float fast = (float) Math.min(1, ship.speed() / 9) * .30f + (ship.boosting() ? .06f : 0);
			cir.setReturnValue(cir.getReturnValueF() * (1 + fast * MinecraftClient.getInstance().options.getFovEffectScale().getValue().floatValue()));
			return;
		}
		if (!SuitFlag.FLYING.on(self)) return;
		SuitAnim a = SuitAnim.of(self);
		float k = MinecraftClient.getInstance().options.getFovEffectScale().getValue().floatValue();
		cir.setReturnValue(cir.getReturnValueF() * (1 + (a.boost.now() * .22f + a.thrust.now() * .04f) * k));
	}
}
