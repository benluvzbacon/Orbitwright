package dev.orbitwright.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.orbitwright.multiverse.Homes;
import net.minecraft.block.AbstractFireBlock;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Portals to the Nether can be lit on every Earth like ours. */
@Mixin(AbstractFireBlock.class)
abstract class AbstractFireBlockMixin {
	@ModifyReturnValue(method = "isOverworldOrNether", at = @At("RETURN"))
	private static boolean orbitwright$everyHome(boolean was, World world) {
		return was || Homes.is(world);
	}
}
