package dev.orbitwright.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.orbitwright.entity.StarshipEntity;
import net.minecraft.entity.Entity;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * An entity vanishes for a player as soon as it stands in a chunk that is still on its way to them, even when they sit in it: they would
 * drop out of a fast ship and back in. Whoever is aboard the shuttle keeps it.
 */
@Mixin(targets = "net.minecraft.server.world.ServerChunkLoadingManager$EntityTracker")
abstract class EntityTrackerMixin {
	@Shadow @Final Entity entity;

	@ModifyExpressionValue(method = "updateTrackedStatus(Lnet/minecraft/server/network/ServerPlayerEntity;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/world/ServerChunkLoadingManager;isTracked(Lnet/minecraft/server/network/ServerPlayerEntity;II)Z"))
	private boolean orbitwright$aboard(boolean tracked, ServerPlayerEntity player) {
		return tracked || entity instanceof StarshipEntity && player.getVehicle() == entity;
	}
}
