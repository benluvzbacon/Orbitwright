package dev.orbitwright.client.render;

import dev.orbitwright.block.SuitcaseBlock;
import dev.orbitwright.block.entity.SuitcaseBlockEntity;
import dev.orbitwright.cinema.Sequence;
import dev.orbitwright.client.cinema.Cinema;
import dev.orbitwright.client.fx.Fx;
import dev.orbitwright.client.mesh.MeshRenderer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

/** The MK 5 waiting on the ground. */
public final class SuitcaseRenderer implements BlockEntityRenderer<SuitcaseBlockEntity> {
	public SuitcaseRenderer(BlockEntityRendererFactory.Context ctx) { }

	@Override
	public void render(SuitcaseBlockEntity be, float delta, MatrixStack matrices, VertexConsumerProvider buffers, int light, int overlay) {
		if (be.getWorld() == null) return;
		// from the moment it is grabbed the wearer draws it, whatever the server has got round to
		Cinema c = Cinema.of(Cinema.at(be.getWorld(), be.getPos()));
		if (c != null && c.d.kind().isCase() && c.time(delta) >= Sequence.GRAB) return;
		matrices.push();
		matrices.translate(.5, 0, .5);
		matrices.multiply(RotationAxis.NEGATIVE_Y.rotationDegrees(be.getCachedState().get(SuitcaseBlock.FACING).asRotation()));
		Cinema.suitcase(matrices, buffers, light, MeshRenderer.View.WORLD, 0, 0, 0, 1, 0, 1);
		float pulse = .35f + .15f * MathHelper.sin((be.getWorld().getTime() % 24000 + delta) * .08f);
		Fx.halo(buffers, matrices.peek().getPositionMatrix(), 0, 5.3f / 16, 2.9f / 16, .13f, 0x9FE8FF, pulse);
		matrices.pop();
	}
}
