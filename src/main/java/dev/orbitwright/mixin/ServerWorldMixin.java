package dev.orbitwright.mixin;

import org.spongepowered.asm.mixin.injection.ModifyArg;
import net.minecraft.server.PlayerManager;
import net.minecraft.network.packet.Packet;
import dev.orbitwright.multiverse.HomeWorld;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.orbitwright.multiverse.Earth;
import dev.orbitwright.weather.Skies;
import net.minecraft.network.packet.s2c.play.GameStateChangeS2CPacket;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Alternate Earths do not share the weather of the home world, and nowhere does it change from one second to the next. */
@Mixin(ServerWorld.class)
abstract class ServerWorldMixin {
	@Inject(method = "tickWeather", at = @At("HEAD"), cancellable = true)
	private void orbitwright$ownWeather(CallbackInfo ci) {
		ServerWorld w = (ServerWorld) (Object) this;
		Earth e = Earth.of(w.getRegistryKey());
		if (e == null) return;
		if (e.alternate()) {
			ci.cancel();
			boolean wet = w.isRaining();
			float rain = w.getRainGradient(1), thunder = w.getThunderGradient(1);
			Skies.tick(w);
			var players = w.getServer().getPlayerManager();
			if (w.getRainGradient(1) != rain) players.sendToDimension(new GameStateChangeS2CPacket(GameStateChangeS2CPacket.RAIN_GRADIENT_CHANGED, w.getRainGradient(1)), w.getRegistryKey());
			if (w.getThunderGradient(1) != thunder) players.sendToDimension(new GameStateChangeS2CPacket(GameStateChangeS2CPacket.THUNDER_GRADIENT_CHANGED, w.getThunderGradient(1)), w.getRegistryKey());
			if (wet != w.isRaining()) players.sendToDimension(new GameStateChangeS2CPacket(wet ? GameStateChangeS2CPacket.RAIN_STOPPED : GameStateChangeS2CPacket.RAIN_STARTED, 0), w.getRegistryKey());
		} else Skies.tick(w);
	}

	/** The one that finds structures asks the save for its seed, which is that of the first Earth. */
	@ModifyArg(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/StructureLocator;<init>(Lnet/minecraft/world/storage/NbtScannable;Lnet/minecraft/registry/DynamicRegistryManager;Lnet/minecraft/structure/StructureTemplateManager;Lnet/minecraft/registry/RegistryKey;Lnet/minecraft/world/gen/chunk/ChunkGenerator;Lnet/minecraft/world/gen/noise/NoiseConfig;Lnet/minecraft/world/HeightLimitView;Lnet/minecraft/world/biome/source/BiomeSource;JLcom/mojang/datafixers/DataFixer;)V"), index = 8)
	private long orbitwright$ownSeed(long seed) {
		return (Object) this instanceof HomeWorld w ? w.getSeed() : seed;
	}

	/** Rain on one Earth is no business of somebody on another one. */
	@WrapOperation(method = "tickWeather", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/PlayerManager;sendToAll(Lnet/minecraft/network/packet/Packet;)V"))
	private void orbitwright$onlyHere(PlayerManager players, Packet<?> packet, Operation<Void> original) {
		players.sendToDimension(packet, ((ServerWorld) (Object) this).getRegistryKey());
	}

	@ModifyConstant(method = "tickWeather", constant = @Constant(floatValue = .01f))
	private float orbitwright$slowly(float step) {
		return .0035f;
	}
}
