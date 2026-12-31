package dev.orbitwright.client.render;

import dev.orbitwright.client.mesh.Mesh;
import dev.orbitwright.client.mesh.MeshRenderer;
import dev.orbitwright.client.mesh.Meshes;
import dev.orbitwright.cinema.Deployments;
import dev.orbitwright.registry.ModAttachments;
import dev.orbitwright.suit.SuitLoadout;
import dev.orbitwright.suit.SuitSlot;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EquipmentSlot;

/** JIM in the right ear of whoever carries him. */
public final class EarpieceFeature extends FeatureRenderer<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> {
	public EarpieceFeature(FeatureRendererContext<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> context) {
		super(context);
	}

	@Override
	public void render(MatrixStack m, VertexConsumerProvider buffers, int light, AbstractClientPlayerEntity p, float limb, float amount, float delta, float age, float headYaw, float headPitch) {
		if (!p.hasAttached(ModAttachments.EARPIECE) || p.isInvisible() || p.isSpectator() || !p.getEquippedStack(EquipmentSlot.HEAD).isEmpty()) return;
		if (!SuitLoadout.of(p).get(SuitSlot.HELMET).isEmpty() || Deployments.busy(p)) return;       // under a helmet there is no room for it
		Mesh mesh = Meshes.get("earpiece");
		if (mesh == null) return;
		m.push();
		getContextModel().head.rotate(m);
		m.translate(-4.45f / 16, -3.4f / 16, 0);
		m.scale(-1, -1, -1);                                                   // mesh: +x away from the head, +y up, +z to the face
		m.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_X.rotationDegrees(180));
		m.scale(1, -1, 1);
		MeshRenderer.draw(mesh, mesh.pose(), m, buffers, light, OverlayTexture.DEFAULT_UV, MeshRenderer.View.WORLD, 1);
		m.pop();
	}
}
