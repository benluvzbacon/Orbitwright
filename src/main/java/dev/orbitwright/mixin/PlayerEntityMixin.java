package dev.orbitwright.mixin;

import dev.orbitwright.suit.SuitHooks;
import dev.orbitwright.suit.SuitWear;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerEntity.class)
abstract class PlayerEntityMixin {
	/** Suit flight replaces walking and falling. The pilot's client simulates it, the server only follows. */
	@Inject(method = "travel", at = @At("HEAD"), cancellable = true)
	private void orbitwright$fly(Vec3d input, CallbackInfo ci) {
		PlayerEntity self = (PlayerEntity) (Object) this;
		if (!SuitHooks.flying(self) || self.hasVehicle()) return;
		if (!self.getWorld().isClient) {
			self.fallDistance = 0;
			ci.cancel();
		} else if (SuitHooks.clientTravel.travel(self)) ci.cancel();
	}

	@Inject(method = "damageArmor", at = @At("TAIL"))
	private void orbitwright$damageSuit(DamageSource source, float amount, CallbackInfo ci) {
		if ((Object) this instanceof ServerPlayerEntity p) SuitWear.hit(p, source, amount);
	}

	/** Also where powered legs have caught the fall. */
	@Inject(method = "handleFallDamage", at = @At("HEAD"))
	private void orbitwright$land(float fallDistance, float damageMultiplier, DamageSource source, org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
		if ((Object) this instanceof ServerPlayerEntity p) SuitWear.land(p, fallDistance, damageMultiplier);
	}

	/** In a flying shuttle the same key means "down". */
	@Inject(method = "shouldDismount", at = @At("HEAD"), cancellable = true)
	private void orbitwright$stay(org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
		PlayerEntity self = (PlayerEntity) (Object) this;
		dev.orbitwright.entity.StarshipEntity ship = dev.orbitwright.entity.StarshipEntity.of(self);
		if (ship != null && !ship.lets(self)) cir.setReturnValue(false);
	}

	/** Shift means "descend" in the air, so it must not make the pilot crouch. */
	@Inject(method = "updatePose", at = @At("HEAD"), cancellable = true)
	private void orbitwright$pose(CallbackInfo ci) {
		PlayerEntity self = (PlayerEntity) (Object) this;
		if (SuitHooks.flying(self) && !self.isSleeping() && !self.hasVehicle() && self.getWorld().isSpaceEmpty(self, self.getDimensions(EntityPose.STANDING).getBoxAt(self.getPos()).contract(1.0E-7))) {
			self.setPose(EntityPose.STANDING);
			ci.cancel();
		}
	}
}
