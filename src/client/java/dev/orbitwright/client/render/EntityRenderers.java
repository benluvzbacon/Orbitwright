package dev.orbitwright.client.render;

import dev.orbitwright.client.fx.Fx;
import dev.orbitwright.client.mesh.Mesh;
import dev.orbitwright.client.mesh.MeshRenderer;
import dev.orbitwright.client.mesh.Meshes;
import dev.orbitwright.entity.MicroMissileEntity;
import dev.orbitwright.entity.PulsarBoltEntity;
import dev.orbitwright.entity.SuitPieceEntity;
import dev.orbitwright.item.SuitPieceItem;
import dev.orbitwright.registry.ModEntities;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public final class EntityRenderers {
	public static void init() {
		EntityRendererRegistry.register(ModEntities.RIFT, RiftRenderer::new);
		EntityRendererRegistry.register(ModEntities.PULSAR_BOLT, Bolt::new);
		EntityRendererRegistry.register(ModEntities.MICRO_MISSILE, Missile::new);
		EntityRendererRegistry.register(ModEntities.SUIT_PIECE, Piece::new);
		EntityRendererRegistry.register(ModEntities.ORBITAL_POD, PodRenderer::new);
		EntityRendererRegistry.register(ModEntities.WORKSHOP_BOT, BotRenderer::new);
		EntityRendererRegistry.register(ModEntities.STANDING_SUIT, StandingSuitRenderer::new);
		PodRenderer.init();
		dev.orbitwright.client.ship.StarshipRenderer.init();
	}

	private abstract static class Base<T extends Entity> extends EntityRenderer<T> {
		Base(EntityRendererFactory.Context ctx) {
			super(ctx);
		}

		@Override
		public Identifier getTexture(T entity) {
			return net.minecraft.client.texture.SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE;
		}

		@Override
		protected int getBlockLight(T entity, BlockPos pos) {
			return 15;
		}
	}

	/** A short lance of plasma with a bright head. */
	private static final class Bolt extends Base<PulsarBoltEntity> {
		Bolt(EntityRendererFactory.Context ctx) {
			super(ctx);
		}

		@Override
		public void render(PulsarBoltEntity e, float yaw, float delta, MatrixStack matrices, VertexConsumerProvider buffers, int light) {
			Vec3d v = e.way();
			double speed = v.length();
			if (speed < .01) return;
			Matrix4f m = matrices.peek().getPositionMatrix();
			Vector3f head = m.transformPosition(0, e.getHeight() / 2, 0, new Vector3f());
			Vec3d at = new Vec3d(head.x, head.y, head.z), back = v.multiply(-1 / speed);
			float size = e.size(), time = e.age + delta, tail = Math.min(speed > 4 ? 8.5f : 2.2f + size, (float) speed * (e.age + delta));
			double near = Math.min(1, at.lengthSquared() / 9);                  // the pilot's own shots must not fill the view
			Fx.beam(buffers, at.add(back.multiply(tail * near)), at, .06f * size, e.color(), .7f, time, false);
			Fx.halo(buffers, head.x, head.y, head.z, .42f * size * (1 + .12f * MathHelper.sin(time * 3)), e.color(), 1);
			Fx.halo(buffers, head.x, head.y, head.z, .2f * size, 0xFFFFFF, 1);
		}
	}

	private static final class Missile extends Base<MicroMissileEntity> {
		Missile(EntityRendererFactory.Context ctx) {
			super(ctx);
		}

		@Override
		public void render(MicroMissileEntity e, float yaw, float delta, MatrixStack matrices, VertexConsumerProvider buffers, int light) {
			Mesh mesh = Meshes.get("micro_missile");
			if (mesh == null) return;
			Vec3d v = e.getVelocity();
			matrices.push();
			matrices.translate(0, e.getHeight() / 2, 0);
			matrices.multiply(RotationAxis.POSITIVE_Y.rotation((float) Math.atan2(v.x, v.z)));
			matrices.multiply(RotationAxis.NEGATIVE_X.rotation((float) Math.atan2(v.y, v.horizontalLength())));
			matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees((e.age + delta) * 22));
			matrices.push();
			matrices.scale(.9f, .9f, .9f);
			MeshRenderer.draw(mesh, mesh.pose(), matrices, buffers, light, OverlayTexture.DEFAULT_UV, MeshRenderer.View.WORLD);
			matrices.pop();
			matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-90));
			matrices.scale(1 / 16f, 1 / 16f, 1 / 16f);
			Fx.flame(buffers, matrices.peek().getPositionMatrix(), 0, 2.8f, 0, .7f, 11, 0xFFB050, 1, e.age + delta);
			Fx.halo(buffers, matrices.peek().getPositionMatrix(), 0, 3, 0, .28f, 0xFFA040, .9f);
			matrices.pop();
		}
	}

	/** A suit component on its way, held up by its own small jets. */
	private static final class Piece extends Base<SuitPieceEntity> {
		Piece(EntityRendererFactory.Context ctx) {
			super(ctx);
		}

		@Override
		public void render(SuitPieceEntity e, float yaw, float delta, MatrixStack matrices, VertexConsumerProvider buffers, int light) {
			if (!(e.stack().getItem() instanceof SuitPieceItem item)) return;
			float time = e.age + delta, size = (item.slot.isArm() || item.slot.isLeg() ? .82f : .62f) * item.suit.frame.scale();
			matrices.push();
			matrices.translate(0, .25f, 0);
			matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-e.getYaw(delta)));
			matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(MathHelper.sin(time * .5f) * 14));
			ItemRenderers.drawPiece(item, 1, size, matrices, buffers, light, OverlayTexture.DEFAULT_UV, MeshRenderer.View.WORLD);
			matrices.pop();
			matrices.push();
			matrices.translate(0, .25f - size * .45f, 0);
			matrices.scale(1 / 16f, -1 / 16f, 1 / 16f);
			Fx.flame(buffers, matrices.peek().getPositionMatrix(), 0, 0, 0, 1.1f, 9, item.suit.thrusterColor, 1, time);
			matrices.pop();
			Fx.halo(buffers, matrices.peek().getPositionMatrix(), 0, .2f, 0, .5f, item.suit.thrusterColor, .5f);
		}
	}
}
