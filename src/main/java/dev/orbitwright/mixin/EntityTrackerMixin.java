package dev.orbitwright.mixin;

import dev.orbitwright.entity.StarshipEntity;
import net.minecraft.entity.Entity;
import net.minecraft.server.network.EntityTrackerEntry;
import net.minecraft.server.network.PlayerAssociatedNetworkHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Set;

/**
 * An entity vanishes for a player as soon as it stands in a chunk that is still on its way to them, or is too far away, even when they
 * sit in it. Both happen in a fast ship: the land is not there yet, and a server that has been standing still for a while moves the ship
 * all the way at once, but whoever sits in it only with the next tick. Whoever is aboard keeps the ship.
 */
@Mixin(targets = "net.minecraft.server.world.ServerChunkLoadingManager$EntityTracker")
abstract class EntityTrackerMixin {
	@Shadow @Final Entity entity;
	@Shadow @Final EntityTrackerEntry entry;
	@Shadow @Final private Set<PlayerAssociatedNetworkHandler> listeners;

	@Inject(method = "updateTrackedStatus(Lnet/minecraft/server/network/ServerPlayerEntity;)V", at = @At("HEAD"), cancellable = true)
	private void orbitwright$aboard(ServerPlayerEntity player, CallbackInfo ci) {
		if (!(entity instanceof StarshipEntity) || player.getVehicle() != entity) return;
		if (listeners.add(player.networkHandler)) entry.startTracking(player);
		ci.cancel();
	}
}
