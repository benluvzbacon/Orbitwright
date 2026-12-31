package dev.orbitwright.mixin;

import net.minecraft.world.gen.densityfunction.DensityFunction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The switch of the generator between solid ground and caves. */
@Mixin(targets = "net.minecraft.world.gen.densityfunction.DensityFunctionTypes$RangeChoice")
public interface RangeChoiceAccessor {
	@Accessor("input")
	DensityFunction orbitwright$input();

	@Accessor("maxExclusive")
	double orbitwright$max();

	@Accessor("whenInRange")
	DensityFunction orbitwright$inRange();
}
