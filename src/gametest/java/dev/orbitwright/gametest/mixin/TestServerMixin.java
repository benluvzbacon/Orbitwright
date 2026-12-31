package dev.orbitwright.gametest.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.SaveLoading;
import net.minecraft.test.TestServer;
import net.minecraft.world.dimension.DimensionOptions;
import net.minecraft.world.dimension.DimensionOptionsRegistryHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The test server leaves out the dimensions of data packs; a real server has them. */
@Mixin(TestServer.class)
abstract class TestServerMixin {
	@WrapOperation(method = "*", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/dimension/DimensionOptionsRegistryHolder;toConfig(Lnet/minecraft/registry/Registry;)Lnet/minecraft/world/dimension/DimensionOptionsRegistryHolder$DimensionsConfig;"))
	private static DimensionOptionsRegistryHolder.DimensionsConfig orbitwright$all(DimensionOptionsRegistryHolder holder, Registry<DimensionOptions> none, Operation<DimensionOptionsRegistryHolder.DimensionsConfig> original, @Local(argsOnly = true) SaveLoading.LoadContextSupplierContext context) {
		return original.call(holder, context.dimensionsRegistryManager().get(RegistryKeys.DIMENSION));
	}
}
