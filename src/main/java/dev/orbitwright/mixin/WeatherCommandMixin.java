package dev.orbitwright.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.orbitwright.multiverse.Homes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.command.WeatherCommand;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** /weather means the Earth one stands on. */
@Mixin(WeatherCommand.class)
abstract class WeatherCommandMixin {
	@WrapOperation(method = {"executeClear", "executeRain", "executeThunder"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;getOverworld()Lnet/minecraft/server/world/ServerWorld;"))
	private static ServerWorld orbitwright$here(MinecraftServer server, Operation<ServerWorld> original, @Local(argsOnly = true) ServerCommandSource source) {
		return Homes.is(source.getWorld()) ? source.getWorld() : Homes.world(server);
	}
}
