package dev.orbitwright.client.ship;

import dev.orbitwright.client.cinema.Director;
import dev.orbitwright.entity.StarshipEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Camera and crew of the shuttle: everything that leans with it. */
public final class ShipView {
	private static float far;

	public static boolean aboard() {
		return StarshipEntity.of(MinecraftClient.getInstance().player) != null;
	}

	private static Vec3d lean(StarshipEntity s, Vec3d p, float delta) {
		Vec3d c = s.getLerpedPos(delta).add(0, StarshipEntity.PIVOT, 0);
		Vector3f d = s.lie(delta).transform(p.subtract(c).toVector3f());
		return c.add(d.x, d.y, d.z);
	}

	public static void frame(Director.Rig rig, Entity focus, float yaw, float pitch, float delta) {
		StarshipEntity s = StarshipEntity.of(focus);
		if (s == null) {
			far = 0;
			return;
		}
		Perspective view = MinecraftClient.getInstance().options.getPerspective();
		float roll = MathHelper.lerp(delta, s.prevRoll, s.roll);
		if (view.isFirstPerson()) {
			// eyes a little in front of the headrest, own lap and hands in view
			Vec3d eye = lean(s, focus.getLerpedPos(delta).add(0, focus.getStandingEyeHeight(), 0).add(Vec3d.fromPolar(0, s.getYaw(delta)).multiply(.06)).add(0, .14, 0), delta);
			rig.orbitwright$place(eye, yaw, pitch, true);
			rig.orbitwright$roll(-roll * .7f);
			Director.headless = focus == MinecraftClient.getInstance().player;
			return;
		}
		far += ((s.boosting() ? 18.5f : 15f) - far) * (far == 0 ? 1 : .06f);
		Vec3d target = s.getLerpedPos(delta).add(0, 5.9, 0), back = Vec3d.fromPolar(pitch, yaw).multiply(-far);
		double k = 1;
		for (int i = 0; i < 5; i++) {                                       // the middle and four corners
			Vec3d from = target.add(i == 1 ? .4 : i == 2 ? -.4 : 0, i == 3 ? .4 : i == 4 ? -.4 : 0, i == 1 ? .4 : i == 2 ? -.4 : 0);
			HitResult hit = s.getWorld().raycast(new RaycastContext(from, from.add(back), RaycastContext.ShapeType.VISUAL, RaycastContext.FluidHandling.NONE, focus));
			if (hit.getType() != HitResult.Type.MISS) k = Math.min(k, Math.max(.12, hit.getPos().distanceTo(from) / far - .03));
		}
		rig.orbitwright$place(target.add(back.multiply(k)), yaw, pitch, true);
		rig.orbitwright$roll(-roll * .22f);
	}

	/** Whoever sits in the ship leans with it. Called before the body is turned, in world axes around its feet. */
	public static void seat(AbstractClientPlayerEntity p, MatrixStack matrices, float delta, float scale) {
		StarshipEntity s = StarshipEntity.of(p);
		if (s == null) return;
		Vec3d c = s.getLerpedPos(delta).add(0, StarshipEntity.PIVOT, 0).subtract(p.getLerpedPos(delta)).multiply(1 / scale);
		Quaternionf q = s.lie(delta);
		matrices.translate(c.x, c.y, c.z);
		matrices.multiply(q);
		matrices.translate(-c.x, -c.y, -c.z);
	}

	/** Hands on the wheel, or on the armrests. */
	public static void pose(PlayerEntityModel<?> m, AbstractClientPlayerEntity p) {
		StarshipEntity s = StarshipEntity.of(p);
		if (s == null) return;
		boolean pilot = s.pilot() == p;
		float bank = s.roll * MathHelper.RADIANS_PER_DEGREE;
		m.rightArm.pitch = pilot ? -1.22f + bank * .35f : -.62f;
		m.leftArm.pitch = pilot ? -1.22f - bank * .35f : -.62f;
		m.rightArm.yaw = pilot ? -.20f : 0;
		m.leftArm.yaw = pilot ? .20f : 0;
		m.rightArm.roll = pilot ? 0 : .10f;
		m.leftArm.roll = pilot ? 0 : -.10f;
		m.rightLeg.pitch = m.leftLeg.pitch = -1.44f;
		m.rightLeg.yaw = .13f;
		m.leftLeg.yaw = -.13f;
		m.rightLeg.roll = m.leftLeg.roll = 0;
	}

	private ShipView() {}
}
