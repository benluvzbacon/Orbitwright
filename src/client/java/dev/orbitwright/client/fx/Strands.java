package dev.orbitwright.client.fx;

import dev.orbitwright.client.gfx.Pipeline;
import dev.orbitwright.client.mesh.Liquid;
import dev.orbitwright.client.mesh.Mesh;
import dev.orbitwright.client.mesh.Meshes;
import dev.orbitwright.registry.ModAttachments;
import dev.orbitwright.suit.Ability;
import dev.orbitwright.suit.SuitType;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** The strands of an MK 100 that reach into the world: out of the shoulder blades, in an arch, and around whoever they have seized. */
public final class Strands {
	/** one that is out */
	private static final class Arm {
		final int target;
		Vec3d at, was;
		float wide, tall;
		/** 0 inside the suit, 1 wound around the target */
		float out, before;
		boolean holds = true;

		Arm(Entity e) {
			target = e.getId();
			follow(e);
			was = at;
		}

		void follow(Entity e) {
			was = at;
			at = e.getPos();
			wide = e.getWidth() * .5f;
			tall = e.getHeight();
		}
	}

	private static final Map<PlayerEntity, List<Arm>> ALL = new WeakHashMap<>();
	private static final int JOINTS = 30;
	private static final float[] WAY = new float[JOINTS * 3];
	private static final Matrix4f M = new Matrix4f();
	private static final Matrix3f N = new Matrix3f();

	public static void tick(PlayerEntity p, SuitType chest) {
		List<Integer> held = p.getAttached(ModAttachments.STRANDS);
		List<Arm> arms = ALL.get(p);
		if (held == null && arms == null) return;
		if (arms == null) ALL.put(p, arms = new ArrayList<>());
		for (Arm a : arms) a.holds = false;
		if (held != null && chest != null && chest.has(Ability.STRANDS)) for (int id : held) {
			Entity e = p.getWorld().getEntityById(id);
			if (e == null) continue;
			Arm arm = null;
			for (Arm a : arms) if (a.target == id) arm = a;
			if (arm == null) arms.add(arm = new Arm(e));
			else arm.follow(e);
			arm.holds = true;
		}
		for (Arm a : arms) {
			if (!a.holds) a.was = a.at;
			a.before = a.out;
			a.out = MathHelper.clamp(a.out + (a.holds ? .19f : -.13f), 0, 1);
		}
		arms.removeIf(a -> !a.holds && a.out <= 0 && a.before <= 0);
		if (arms.isEmpty()) ALL.remove(p);
	}

	static void render(VertexConsumerProvider buffers, PlayerEntity p, Vec3d cam, float delta, boolean own) {
		List<Arm> arms = ALL.get(p);
		if (arms == null) return;
		Mesh mesh = Meshes.get(SuitType.MK_100);
		if (mesh == null) return;
		boolean metal = Pipeline.metal();
		VertexConsumer out = Liquid.layer(buffers, mesh, metal);
		Vec3d at = p.getLerpedPos(delta);
		float yaw = (own ? p.getYaw(delta) : MathHelper.lerpAngleDegrees(delta, p.prevBodyYaw, p.bodyYaw)) * MathHelper.RADIANS_PER_DEGREE, time = p.age + delta;
		Vec3d front = new Vec3d(-MathHelper.sin(yaw), 0, MathHelper.cos(yaw)), right = new Vec3d(-front.z, 0, front.x);
		int light = WorldRenderer.getLightmapCoordinates(p.getWorld(), BlockPos.ofFloored(p.getEyePos()));
		for (Arm a : arms) {
			float k = MathHelper.lerp(delta, a.before, a.out), reach = k * k * (3 - 2 * k);
			if (reach <= .01f) continue;
			Vec3d aim = a.was.lerp(a.at, delta).subtract(cam);
			for (int i = -1; i <= 1; i += 2) {
				// in the pilot's own view they come past the shoulders instead of through the eye
				Vec3d from = at.subtract(cam).add(right.multiply(i * (own ? .62 : .17))).add(0, p.getHeight() * (own ? .66 : .74), 0).add(front.multiply(own ? -.25 : -.20));
				Vec3d far = aim.add(0, a.tall * .55, 0), way = far.subtract(from);
				double len = way.length(), swing = Math.min(2.4, .5 + len * .22);
				Vec3d b = from.add(right.multiply(i * swing * (own ? .5 : .75))).add(0, swing * (own ? .25 : .8), 0).add(front.multiply(own ? .2 : -swing * .45)), c = far.add(right.multiply(i * swing * .55)).add(0, swing * .45, 0).subtract(way.multiply(.30));
				wind(a, aim, from, b, c, far, i, reach, time, right, front);
				Liquid.tube(out, M, N, WAY, JOINTS, own ? .034f : .046f, .018f, 0, 1, 0, Liquid.mirror(metal), Liquid.of(mesh).u, Liquid.of(mesh).v, light, OverlayTexture.DEFAULT_UV);
			}
		}
	}

	/** First an arch, then one and a half turns around the body of the target; only the first part of it while it is still on its way. */
	private static void wind(Arm a, Vec3d foot, Vec3d from, Vec3d b, Vec3d c, Vec3d far, int side, float reach, float time, Vec3d right, Vec3d front) {
		final float arch = .66f;
		float r = a.wide * 1.12f + .05f, turn0 = side > 0 ? 0 : MathHelper.PI, shiver = .05f + .10f * (1 - reach);
		for (int j = 0; j < JOINTS; j++) {
			float s = j / (JOINTS - 1f) * reach, x, y, z;
			// where the arch meets the coil
			float turn = turn0 + side * Math.max(0, s - arch) / (1 - arch) * 9.2f, high = a.tall * (.62f - side * .05f - Math.max(0, s - arch) / (1 - arch) * .38f);
			double cos = MathHelper.cos(turn) * r, sin = MathHelper.sin(turn) * r;
			Vec3d ring = foot.add(right.multiply(cos)).subtract(front.multiply(sin)).add(0, high, 0);
			if (s < arch) {
				float t = s / arch, q = 1 - t;
				x = (float) (q * q * q * from.x + 3 * q * q * t * b.x + 3 * q * t * t * c.x + t * t * t * ring.x);
				y = (float) (q * q * q * from.y + 3 * q * q * t * b.y + 3 * q * t * t * c.y + t * t * t * ring.y);
				z = (float) (q * q * q * from.z + 3 * q * q * t * b.z + 3 * q * t * t * c.z + t * t * t * ring.z);
				float w = MathHelper.sin(MathHelper.PI * t) * (shiver + .05f);
				x += w * MathHelper.sin(t * 11 - time * .55f + side) * (float) right.x;
				y += w * MathHelper.sin(t * 9 - time * .47f + side * 2);
				z += w * MathHelper.sin(t * 11 - time * .55f + side) * (float) right.z;
			} else {
				x = (float) ring.x;
				y = (float) ring.y;
				z = (float) ring.z;
			}
			WAY[j * 3] = x;
			WAY[j * 3 + 1] = y;
			WAY[j * 3 + 2] = z;
		}
	}

	private Strands() { }
}
