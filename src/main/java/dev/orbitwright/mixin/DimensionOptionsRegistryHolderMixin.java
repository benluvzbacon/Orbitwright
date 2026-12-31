package dev.orbitwright.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.serialization.Lifecycle;
import dev.orbitwright.Orbitwright;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.world.dimension.DimensionOptions;
import net.minecraft.world.dimension.DimensionOptionsRegistryHolder;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;
import java.util.stream.Stream;

/** The game calls every world with more than its own three dimensions experimental and asks before each start. Ours are not. */
@Mixin(DimensionOptionsRegistryHolder.class)
abstract class DimensionOptionsRegistryHolderMixin {
	@Shadow
	@Final
	private Map<RegistryKey<DimensionOptions>, DimensionOptions> dimensions;

	@Inject(method = "getLifecycle", at = @At("HEAD"), cancellable = true)
	private static void orbitwright$stable(RegistryKey<DimensionOptions> key, DimensionOptions options, CallbackInfoReturnable<Lifecycle> cir) {
		if (key.getValue().getNamespace().equals(Orbitwright.ID)) cir.setReturnValue(Lifecycle.stable());
	}

	@ModifyExpressionValue(method = "toConfig", at = @At(value = "INVOKE", target = "Ljava/util/List;size()I"))
	private int orbitwright$others(int all, Registry<DimensionOptions> existing) {
		return all - (int) Stream.concat(existing.getKeys().stream(), dimensions.keySet().stream()).distinct().filter(k -> k.getValue().getNamespace().equals(Orbitwright.ID)).count();
	}
}
