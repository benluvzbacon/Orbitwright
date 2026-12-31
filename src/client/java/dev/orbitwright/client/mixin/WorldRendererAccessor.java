package dev.orbitwright.client.mixin;

import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.render.BuiltChunkStorage;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.chunk.ChunkBuilder;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.Set;

@Mixin(WorldRenderer.class)
public interface WorldRendererAccessor {
	@Accessor("chunks")
	BuiltChunkStorage orbitwright$chunks();

	@Accessor("chunkBuilder")
	ChunkBuilder orbitwright$builder();

	/** Machines and other things too large to be left out when their block is not in view. */
	@Accessor("noCullingBlockEntities")
	Set<BlockEntity> orbitwright$tall();

	@Invoker("renderLayer")
	void orbitwright$renderLayer(RenderLayer layer, double x, double y, double z, Matrix4f view, Matrix4f projection);
}
