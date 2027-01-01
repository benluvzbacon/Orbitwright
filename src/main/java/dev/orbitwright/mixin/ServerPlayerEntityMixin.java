package dev.orbitwright.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.orbitwright.multiverse.Homes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Without a bed one wakes up on the Earth people live on now. */
@Mixin(ServerPlayerEntity.class)
abstract class ServerPlayerEntityMixin {
	@WrapOperation(method = "getRespawnTarget", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;getOverworld()Lnet/minecraft/server/world/ServerWorld;"))
	private ServerWorld orbitwright$home(MinecraftServer server, Operation<ServerWorld> original) {
		return Homes.world(server);
	}
}
