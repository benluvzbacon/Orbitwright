package dev.orbitwright.mixin;

import dev.orbitwright.suit.SuitHooks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayNetworkHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayNetworkHandler.class)
abstract class ServerPlayNetworkHandlerMixin {
	@org.spongepowered.asm.mixin.Shadow public net.minecraft.server.network.ServerPlayerEntity player;

	/** The shuttle is faster than anything the server expects of a vehicle; leaps across the map it still refuses. */
	@com.llamalad7.mixinextras.injector.ModifyExpressionValue(method = "onVehicleMove", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/ServerPlayNetworkHandler;isHost()Z"))
	private boolean orbitwright$fast(boolean host, net.minecraft.network.packet.c2s.play.VehicleMoveC2SPacket packet) {
		Entity ship = dev.orbitwright.entity.StarshipEntity.of(player);
		return host || ship != null && ship.squaredDistanceTo(packet.getX(), packet.getY(), packet.getZ()) < 40 * 40;
	}

	/** Servers kick floating players; a powered suit is allowed to hover. */
	@Inject(method = "getMaxAllowedFloatingTicks", at = @At("HEAD"), cancellable = true)
	private void orbitwright$allowHover(Entity entity, CallbackInfoReturnable<Integer> cir) {
		if (entity instanceof PlayerEntity p && SuitHooks.flying(p)) cir.setReturnValue(Integer.MAX_VALUE);
	}
}
