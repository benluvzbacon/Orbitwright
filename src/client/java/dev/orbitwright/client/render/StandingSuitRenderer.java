package dev.orbitwright.client.render;

import dev.orbitwright.cinema.Deployment;
import dev.orbitwright.cinema.Track;
import dev.orbitwright.client.cinema.Cinema;
import dev.orbitwright.client.fx.Fx;
import dev.orbitwright.client.mesh.MeshRenderer;
import dev.orbitwright.client.suit.Mech;
import dev.orbitwright.client.suit.SuitRig;
import dev.orbitwright.entity.StandingSuitEntity;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.joml.Matrix4f;

/** An empty suit on guard: dimmed until its owner comes near, then it wakes up and looks at them. */
public final class StandingSuitRenderer extends EntityRenderer<StandingSuitEntity> {
	private static final float NEAR = 7;

	/** What one of them is doing on this client. */
	private static final class State {
		final SuitRig rig = SuitRig.stand(null);
		float awake, yaw, pitch, open, lastAwake, lastYaw, lastPitch, lastOpen;
		int age = -1;
		/** How it leaves: up into the open sky, or level towards wherever there is most room. */
		boolean chosen, up;
		float room, heading;
	}

	public StandingSuitRenderer(EntityRendererFactory.Context ctx) {
		super(ctx);
		shadowRadius = .45f;
	}

	@Override
	public Identifier getTexture(StandingSuitEntity e) {
		return net.minecraft.client.texture.SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE;
	}

	/** The machine reaches out of its box when it bends or takes off. */
	@Override
	public boolean shouldRender(StandingSuitEntity e, net.minecraft.client.render.Frustum frustum, double x, double y, double z) {
		return e.phase() == StandingSuitEntity.Phase.LEAVING || frustum.isVisible(e.getBoundingBox().expand(1));
	}

	private static State state(StandingSuitEntity e) {
		if (e.clientState instanceof State s) return s;
		State s = new State();
		e.clientState = s;
		return s;
	}

	private static void tick(StandingSuitEntity e, State s, boolean busy) {
		if (s.age == e.age) return;
		s.age = e.age;
		s.lastAwake = s.awake;
		s.lastYaw = s.yaw;
		s.lastPitch = s.pitch;
		s.lastOpen = s.open;
		PlayerEntity owner = null;
		for (PlayerEntity p : e.getWorld().getPlayers()) if (e.belongsTo(p) && !p.isSpectator()) owner = p;
		double d = owner == null ? 999 : owner.distanceTo(e);
		boolean near = d < (e.heavy() ? NEAR + 2 : NEAR) && !busy;
		s.awake += ((near ? 1 : 0) - s.awake) * .12f;
		float yaw = 0, pitch = 0;
		if (near) {
			Vec3d to = owner.getEyePos().subtract(e.getX(), e.getY() + (e.heavy() ? 3.2 : 1.6), e.getZ());
			yaw = MathHelper.wrapDegrees((float) Math.toDegrees(MathHelper.atan2(-to.x, to.z)) - e.getYaw());
			pitch = MathHelper.clamp((float) -Math.toDegrees(MathHelper.atan2(to.y, to.horizontalLength())), -25, 25);
			if (Math.abs(yaw) > 110) yaw = pitch = 0;                            // whoever stands behind it is not stared at with a broken neck
			yaw = MathHelper.clamp(yaw, -62, 62);
		}
		s.yaw += (yaw - s.yaw) * .14f;
		s.pitch += (pitch - s.pitch) * .14f;
		// the Mammoth opens for its pilot
		s.open += MathHelper.clamp((e.heavy() && (busy || d < 6) && e.phase() == StandingSuitEntity.Phase.STANDING ? 1 : 0) - s.open, -.055f, .055f);
	}

	@Override
	public void render(StandingSuitEntity e, float yaw, float delta, MatrixStack matrices, VertexConsumerProvider buffers, int light) {
		State s = state(e);
		Deployment out = e.leaving();
		tick(e, s, out != null);
		if (out != null && out.kind() == Deployment.Kind.STEP_OUT) return;       // drawn around whoever is climbing out
		SuitType suit = e.suit();
		boolean heavy = e.heavy(), leaving = e.phase() == StandingSuitEntity.Phase.LEAVING;
		float t = e.clock(delta), time = e.age + delta, awake = MathHelper.lerp(delta, s.lastAwake, s.awake), breathe = MathHelper.sin(time * .07f);
		SuitRig rig = s.rig;
		for (SuitSlot slot : SuitSlot.VALUES) {
			rig.type[slot.ordinal()] = e.type(slot);
			dev.orbitwright.client.mesh.Wear.put(rig.wear, slot, e.type(slot), e.worn(slot), e.worn(slot) > 0 ? e.marks(slot) : java.util.List.of());
		}
		float look = MathHelper.lerp(delta, s.lastYaw, s.yaw) * MathHelper.RADIANS_PER_DEGREE, tilt = MathHelper.lerp(delta, s.lastPitch, s.pitch) * MathHelper.RADIANS_PER_DEGREE;
		if (heavy) {
			float open = MathHelper.lerp(delta, s.lastOpen, s.open);
			if (out != null) open = 1;
			Cinema.parked(rig, Track.Ease.SMOOTH.at(open), out != null ? out.start() == 0 ? -1 : e.getWorld().getTime() - out.start() + delta : -1, tilt, look);
		} else Cinema.standing(rig, suit, tilt + .06f * (1 - awake), look, breathe * (1 - awake * .4f));
		float dead = e.charge() < 2 ? .12f : 1;
		rig.power = dead * (leaving ? 1 : MathHelper.lerp(Track.smooth(40, 110, t), 1, .42f + .08f * breathe + .5f * awake));
		matrices.push();
		float thrust = 0;
		if (leaving) {
			choose(e, s);
			float boost = Math.max(0, t - 21), away = boost * boost * .055f;
			if (away > s.room) {                                                // it has gone round a corner
				matrices.pop();
				return;
			}
			thrust = Track.smooth(StandingSuitEntity.IGNITE - 3, StandingSuitEntity.IGNITE + 5, t) * (1 + .3f * Track.smooth(20, 26, t));
			float spread = Track.smooth(4, 16, t), lift = Track.smooth(StandingSuitEntity.IGNITE, 21, t) * (s.up ? .35f : .28f), bend = Track.bump(0, StandingSuitEntity.IGNITE + 3, t);
			rig.limb(SuitSlot.LEFT_ARM, .10f * spread, 0, -.16f - .26f * spread);
			rig.limb(SuitSlot.RIGHT_ARM, .10f * spread, 0, .16f + .26f * spread);
			rig.knee[0] = rig.knee[1] = .25f * bend;
			matrices.translate(0, lift + (s.up ? away : away * .06f), 0);
			if (!s.up) {
				Vec3d f = Vec3d.fromPolar(0, s.heading);
				matrices.translate(f.x * away, 0, f.z * away);
				yaw = MathHelper.lerpAngleDegrees(Track.smooth(8, 20, t), e.getYaw(), s.heading);
				matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-yaw));
				matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(64 * Track.smooth(20, 30, t)), 0, 1, 0);
				matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(yaw));
			}
		} else yaw = e.getYaw();
		matrices.push();
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180 - yaw));
		float size = Cinema.BODY * (heavy ? Mech.SIZE : 1);
		matrices.scale(-size, -size, size);
		matrices.translate(0, -1.501f, 0);
		rig.draw(matrices, buffers, light, OverlayTexture.DEFAULT_UV, MeshRenderer.View.WORLD);
		Matrix4f body = rig.type[SuitSlot.CHEST.ordinal()] == null ? null : rig.bone(matrices, SuitSlot.CHEST, "body");
		if (body != null) Fx.halo(buffers, body, 0, SuitRig.reactorY(suit), SuitRig.reactorZ(suit), heavy ? .6f : .28f, suit.thrusterColor, .5f * rig.power);
		Cinema.jets(rig, matrices, buffers, suit, thrust, time);
		matrices.pop();
		matrices.pop();
		if (!leaving && dispatcher.targetedEntity == e && !MinecraftClient.getInstance().options.hudHidden) label(e, matrices, buffers, heavy ? 2.3f : 1.65f);
	}

	private static void choose(StandingSuitEntity e, State s) {
		if (s.chosen) return;
		s.chosen = true;
		BlockPos top = BlockPos.ofFloored(e.getX(), e.getY() + (e.heavy() ? 4 : 2.2), e.getZ());
		s.up = e.getWorld().isSkyVisible(top);
		s.room = 99;
		if (s.up) return;
		s.room = 0;
		Vec3d from = e.getPos().add(0, 1.4, 0);
		for (int i = 0; i < 24; i++) {
			float to = e.getYaw() + (i % 2 == 0 ? -1 : 1) * ((i + 1) / 2) * 15;
			HitResult hit = e.getWorld().raycast(new RaycastContext(from, from.add(Vec3d.fromPolar(0, to).multiply(40)), RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, e));
			float far = (float) hit.getPos().distanceTo(from) - .4f;
			if (far > s.room + 2) {
				s.room = far;
				s.heading = to;
			}
		}
	}

	/** What it is, how much charge is left, and what can be done with it. */
	private void label(StandingSuitEntity e, MatrixStack m, VertexConsumerProvider buffers, float height) {
		PlayerEntity self = MinecraftClient.getInstance().player;
		if (self == null || self.squaredDistanceTo(e) > 49 || dev.orbitwright.client.cinema.Director.busy()) return;
		TextRenderer text = getTextRenderer();
		boolean mine = e.belongsTo(self);
		var keys = MinecraftClient.getInstance().options;
		Text[] lines = mine ? new Text[]{e.suit().title(), Text.translatable("entity.orbitwright.standing_suit.state", e.charge(), e.integrity()),
				Text.translatable("entity.orbitwright.standing_suit.use", keys.useKey.getBoundKeyLocalizedText()),
				Text.translatable("entity.orbitwright.standing_suit.pack", keys.sneakKey.getBoundKeyLocalizedText(), keys.useKey.getBoundKeyLocalizedText()), Text.translatable("entity.orbitwright.standing_suit.no_charge")}
				: new Text[]{e.suit().title(), Text.translatable("message.orbitwright.not_your_suit")};
		int[] color = {0xFFFFE2A0, e.charge() < 20 ? 0xFFFF8A60 : 0xFF9FE8FF, 0xFFE8F4FA, 0xFFE8F4FA, 0xFFA8B4BC};
		float wide = 0;
		for (int i = 0; i < lines.length; i++) wide = Math.max(wide, text.getWidth(lines[i]) * (i == 0 ? 1.5f : 1));
		// beside it at the height of the chest, where it can be read from close by
		float far = self.distanceTo(e), ahead = e.heavy() ? 1.1f : MathHelper.clamp(.3f + (2.4f - far) * .3f, .3f, .55f), y = 0;
		var window = MinecraftClient.getInstance().getWindow();
		// half the width that can be seen at this distance: the panel has to end within it
		float seen = Math.max(.3f, far - ahead) * (float) Math.tan(Math.toRadians(keys.getFov().getValue()) / 2) * window.getFramebufferWidth() / Math.max(1, window.getFramebufferHeight()) * .92f;
		float side = Math.min(e.heavy() ? 1.8f : e.getWidth() / 2 + .28f, seen * (e.heavy() ? .55f : .4f));
		float k = Math.min(MathHelper.clamp(far / 4, .55f, 1.3f) * .0105f, (seen - side) / (wide + 14));
		m.push();
		m.translate(0, height, 0);
		m.multiply(dispatcher.getRotation());
		m.translate(side, 0, ahead);
		m.scale(k, -k, k);
		Matrix4f mat = m.peek().getPositionMatrix();
		Holo.backing(buffers, mat, -7, -7, wide + 14, 10 * lines.length + (mine ? 20 : 14));
		if (mine) Holo.bar(buffers, mat, 0, 10 * lines.length + 5, wide, 3, e.charge() / 100f, e.charge() < 20 ? 0xFF7A50 : 0x7FE8FF);
		for (int i = 0; i < lines.length; i++) {
			m.push();
			float big = i == 0 ? 1.5f : 1;
			m.translate(0, y, 1.5f);
			m.scale(big, big, 1);
			text.draw(lines[i], 0, 0, color[i], false, m.peek().getPositionMatrix(), buffers, TextRenderer.TextLayerType.POLYGON_OFFSET, 0, MeshRenderer.FULL_BRIGHT);
			m.pop();
			y += i == 0 ? 15 : 10;
		}
		m.pop();
	}
}
