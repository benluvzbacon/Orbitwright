package dev.orbitwright.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.orbitwright.multiverse.Homes;
import net.minecraft.block.EndPortalBlock;
import net.minecraft.block.NetherPortalBlock;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Portals out of the Nether and the End lead to the Earth people live on now. */
@Mixin({NetherPortalBlock.class, EndPortalBlock.class})
abstract class PortalHomeMixin {
	@WrapOperation(method = "createTeleportTarget", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;getWorld(Lnet/minecraft/registry/RegistryKey;)Lnet/minecraft/server/world/ServerWorld;"))
	private ServerWorld orbitwright$home(MinecraftServer server, RegistryKey<World> key, Operation<ServerWorld> original) {
		return original.call(server, key == World.OVERWORLD ? Homes.key() : key);
	}
}
