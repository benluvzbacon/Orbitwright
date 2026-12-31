package dev.orbitwright.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.orbitwright.space.Voyage;
import net.minecraft.server.world.ServerChunkLoadingManager;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Queue;

/**
 * A chunk that was dropped but is needed again puts its unloading back into the queue which is just being worked off. While a world is
 * closed that queue is worked off until it is empty, on the very thread that would have to finish the chunk: the game hangs at "Saving
 * world" for ever. Whoever leaves in the middle of fast travel can run into it. Here each pass only does what was queued when it began.
 */
@Mixin(ServerChunkLoadingManager.class)
abstract class ServerChunkLoadingManagerMixin {
	@Unique
	private int orbitwright$left;
	@Shadow @Final ServerWorld world;

	/** Between Earth and Moon there is nothing to see but the sky, and whoever crosses it is fast: no more ground than the flight needs. */
	@ModifyVariable(method = "setViewDistance", at = @At("HEAD"), argsOnly = true)
	private int orbitwright$void(int distance) {
		return world.getRegistryKey() == Voyage.DEEP ? Math.min(distance, 6) : distance;
	}

	@WrapOperation(method = "unloadChunks", at = @At(value = "INVOKE", target = "Ljava/util/Queue;size()I"), require = 0)
	private int orbitwright$count(Queue<Runnable> queue, Operation<Integer> original) {
		return orbitwright$left = original.call(queue);
	}

	@WrapOperation(method = "unloadChunks", at = @At(value = "INVOKE", target = "Ljava/util/Queue;poll()Ljava/lang/Object;"), require = 0)
	private Object orbitwright$next(Queue<Runnable> queue, Operation<Object> original) {
		return orbitwright$left-- > 0 ? original.call(queue) : null;
	}
}
