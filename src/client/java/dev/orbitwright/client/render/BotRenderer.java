package dev.orbitwright.client.render;

import dev.orbitwright.client.suit.SuitAnim.Blend;
import dev.orbitwright.client.fx.Fx;
import dev.orbitwright.client.mesh.Mesh;
import dev.orbitwright.client.mesh.MeshPose;
import dev.orbitwright.client.mesh.MeshRenderer;
import dev.orbitwright.client.mesh.Meshes;
import dev.orbitwright.entity.WorkshopBotEntity;
import dev.orbitwright.entity.WorkshopBotEntity.Job;
import dev.orbitwright.registry.ModParticles;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import org.joml.Matrix4f;

/** The workshop robot: its arm finds its own way to whatever it works on, and says with a few gestures how it feels about it. */
public final class BotRenderer extends EntityRenderer<WorkshopBotEntity> {
	/** The same numbers as in tools/robots.py, in sixteenths of a block. */
	private static final float SHOULDER = 13, BACK = -1.5f, UPPER = 13, LOWER = 11.5f, PALM = 3.5f, TIP = 8.6f, RADIUS = 2.7f / 16;
	private static final int TURN = 0, A = 1, B = 2, C = 3, CLAW = 4, EYE = 5;

	private static final class State {
		final float[] now = {0, -.5f, 1.9f, .6f, .1f, 1};
		final Blend[] joint = new Blend[now.length];
		float left, right, lastLeft, lastRight;
		int age = -1;
		/** where the tip of the tool is, for sparks and light */
		float weld, lastWeld;

		State() {
			for (int i = 0; i < now.length; i++) (joint[i] = new Blend()).set(now[i]);
		}
	}

	public BotRenderer(EntityRendererFactory.Context ctx) {
		super(ctx);
		shadowRadius = .6f;
	}

	@Override
	public Identifier getTexture(WorkshopBotEntity e) {
		return net.minecraft.client.texture.SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE;
	}

	@Override
	public boolean shouldRender(WorkshopBotEntity e, net.minecraft.client.render.Frustum frustum, double x, double y, double z) {
		return e.shouldRender(x, y, z) && frustum.isVisible(e.getBoundingBox().expand(1.5));
	}

	/** How it is packed for its picture. */
	static void folded(MeshPose p) {
		pose(p, new float[]{0, -.55f, 1.95f, .25f, .35f, 1});
	}

	private static void pose(MeshPose p, float[] v) {
		p.rotate("turret", 0, v[TURN], 0).rotate("upper", v[A], 0, 0).rotate("lower", v[B], 0, 0).rotate("wrist", v[C], 0, 0);
		for (int i = 0; i < 3; i++) {                                         // each finger opens away from the middle
			float a = i * MathHelper.TAU / 3;
			p.rotate("claw_" + (char) ('a' + i), MathHelper.cos(a) * v[CLAW], 0, -MathHelper.sin(a) * v[CLAW]);
		}
	}

	/** Angles that bring the tip to r forward and u up from the shoulder, pointing along angle (0 up, a quarter turn ahead). */
	private static void reach(float[] out, float r, float u, float angle, float tool) {
		float wx = r - MathHelper.sin(angle) * tool, wy = u - MathHelper.cos(angle) * tool, d = (float) Math.hypot(wx, wy), most = UPPER + LOWER - .15f;
		if (d > most) {
			wx *= most / d;
			wy *= most / d;
			d = most;
		}
		d = Math.max(d, 4);
		float to = (float) MathHelper.atan2(wx, wy), open = (float) Math.acos(MathHelper.clamp((UPPER * UPPER + d * d - LOWER * LOWER) / (2 * UPPER * d), -1, 1)), a = to - open;
		float ex = MathHelper.sin(a) * UPPER, ey = MathHelper.cos(a) * UPPER, b = (float) MathHelper.atan2(wx - ex, wy - ey);
		out[A] = MathHelper.clamp(a, -1.5f, 1.7f);
		out[B] = MathHelper.wrapDegrees((b - a) * MathHelper.DEGREES_PER_RADIAN) * MathHelper.RADIANS_PER_DEGREE;
		out[C] = MathHelper.clamp(MathHelper.wrapDegrees((angle - b) * MathHelper.DEGREES_PER_RADIAN) * MathHelper.RADIANS_PER_DEGREE, -2.2f, 2.2f);
	}

	/** Where a point of the tool is, relative to the feet, in blocks, not turned with the robot yet. */
	private static Vec3d tip(float[] v, float tool) {
		float a = v[A], b = a + v[B], c = b + v[C], r = MathHelper.sin(a) * UPPER + MathHelper.sin(b) * LOWER + MathHelper.sin(c) * tool, u = MathHelper.cos(a) * UPPER + MathHelper.cos(b) * LOWER + MathHelper.cos(c) * tool;
		return new Vec3d(MathHelper.sin(v[TURN]) * r / 16, (SHOULDER + u) / 16, (BACK + MathHelper.cos(v[TURN]) * r) / 16);
	}

	private static Vec3d turned(Vec3d v, float yaw) {
		return v.rotateY(-yaw * MathHelper.RADIANS_PER_DEGREE);
	}

	private static void tick(WorkshopBotEntity e, State s) {
		if (s.age == e.age) return;
		s.age = e.age;
		s.lastLeft = s.left;
		s.lastRight = s.right;
		s.lastWeld = s.weld;
		float yaw = e.getYaw(), t = e.age, turn = MathHelper.wrapDegrees(e.getYaw() - e.prevYaw) * MathHelper.RADIANS_PER_DEGREE;
		Vec3d by = e.getPos().subtract(e.prevX, e.prevY, e.prevZ);
		float ahead = (float) by.dotProduct(Vec3d.fromPolar(0, yaw));
		s.left += (ahead + turn * .42f) / RADIUS;
		s.right += (ahead - turn * .42f) / RADIUS;
		float[] want = new float[6];
		want[EYE] = 1;
		want[CLAW] = .12f;
		float quick = .2f;
		Job job = e.job();
		Vec3d aim = e.aim(1);
		int proud = e.age - e.proudAt, sad = e.age - e.sadAt, curious = e.age - e.curiousAt;
		if (job == Job.FLAT) {
			reach(want, 14, -5, 2.9f, PALM);
			want[EYE] = 0;
			want[CLAW] = .5f;
			quick = .06f;
		} else if (sad >= 0 && sad < 46) {
			reach(want, 15, -4, 2.8f, PALM);
			want[TURN] = .35f * MathHelper.sin(sad * .28f) * (1 - sad / 46f);
			want[CLAW] = .4f;
			want[EYE] = .45f;
		} else if (aim != null) {
			Vec3d d = turned(aim.subtract(e.getPos()), -yaw).multiply(16);
			float r = (float) Math.hypot(d.x, d.z - BACK), u = (float) d.y - SHOULDER;
			want[TURN] = (float) MathHelper.atan2(d.x, d.z - BACK);
			quick = .28f;
			if (e.sprays()) {
				float far = Math.min(r * .5f, 20);
				reach(want, far, u * .6f + 2, (float) MathHelper.atan2(r - far, u - (u * .6f + 2)), TIP);
				want[TURN] += MathHelper.sin(t * .6f) * .14f;
				want[CLAW] = .3f;
			} else {
				float gap = Math.max(4, r - 4.2f), jx = MathHelper.sin(t * .31f) * 1.5f + MathHelper.sin(t * .83f) * .5f, jy = MathHelper.cos(t * .23f) * 1.8f + MathHelper.sin(t * .97f) * .4f;
				float face = (float) MathHelper.atan2(r - 1, u) * .35f + MathHelper.HALF_PI * .65f;
				reach(want, Math.min(gap, 31), u + jy, MathHelper.clamp(face, .9f, 2.5f), TIP);
				want[TURN] += jx * .045f;
				want[CLAW] = -.10f;
			}
		} else if (proud >= 0 && proud < 44) {
			reach(want, 9 + 3 * MathHelper.sin(proud * .5f), 17, 1.1f, PALM);
			want[TURN] = .5f * MathHelper.sin(proud * .32f);
			want[CLAW] = .25f + .4f * MathHelper.sin(proud * .9f);
		} else if (job == Job.DOCKED && e.charge() < 100) {
			reach(want, 12, -1.5f + .5f * MathHelper.sin(t * .05f), 2.35f, PALM);      // asleep
			want[CLAW] = .02f;
			want[EYE] = .18f + .12f * MathHelper.sin(t * .08f);
			quick = .08f;
		} else {
			Entity look = watch(e);
			float sway = MathHelper.sin(t * .06f);
			boolean drives = job == Job.DRIVE;
			float r = drives ? 11 : 13.5f, u = drives ? 8 : 7.5f + sway * .5f;
			if (look != null) {
				Vec3d d = turned(look.getEyePos().subtract(0, .1, 0).subtract(e.getPos()), -yaw).multiply(16);
				float away = (float) Math.hypot(d.x, d.z - BACK);
				want[TURN] = (float) MathHelper.atan2(d.x, d.z - BACK);
				reach(want, r, u, (float) MathHelper.atan2(Math.max(2, away - r), d.y - SHOULDER - u), PALM);
			} else {
				reach(want, r, u, 1.7f + sway * .04f, PALM);
				want[TURN] = drives ? turn * 2.5f : .5f * MathHelper.sin(t * .013f);
			}
			if (curious >= 0 && curious < 40) {
				want[C] += .35f * MathHelper.sin(curious * .3f);
				want[CLAW] = .2f + .25f * MathHelper.sin(curious * .8f);
			}
			if (drives) want[A] += .05f * MathHelper.sin(t * .9f);
		}
		for (int i = 0; i < want.length; i++) {
			float d = want[i] - s.now[i];
			if (i == TURN) d = MathHelper.wrapDegrees(d * MathHelper.DEGREES_PER_RADIAN) * MathHelper.RADIANS_PER_DEGREE;
			s.joint[i].to(s.now[i] + MathHelper.clamp(d, -1.2f, 1.2f), quick);          // never faster than its motors
			s.now[i] = s.joint[i].now();
		}
		work(e, s, aim, yaw);
	}

	/** Sparks where the tool touches, foam from the extinguisher. */
	private static void work(WorkshopBotEntity e, State s, @org.jetbrains.annotations.Nullable Vec3d aim, float yaw) {
		World w = e.getWorld();
		Random r = w.random;
		Vec3d at = e.getPos().add(turned(tip(s.now, TIP), yaw));
		s.weld = 0;
		if (aim == null) return;
		if (e.sprays()) {
			if (at.squaredDistanceTo(aim) > 30) return;
			Vec3d to = aim.subtract(at).normalize();
			for (int i = 0; i < 5; i++) w.addParticle(ModParticles.STEAM, at.x, at.y, at.z, to.x * .42 + r.nextGaussian() * .05, to.y * .42 + r.nextGaussian() * .05, to.z * .42 + r.nextGaussian() * .05);
			return;
		}
		if (at.squaredDistanceTo(aim) > .9) return;
		s.weld = e.age % 22 < 17 ? .55f + .45f * r.nextFloat() : 0;
		if (s.weld == 0) return;
		Vec3d back = at.subtract(aim).normalize();
		for (int i = 0; i < 2; i++) w.addParticle(ModParticles.SPARK, at.x, at.y, at.z, back.x * .08 + r.nextGaussian() * .09, .05 + r.nextFloat() * .1, back.z * .08 + r.nextGaussian() * .09);
		if (r.nextInt(9) == 0) w.addParticle(ModParticles.STEAM, at.x, at.y, at.z, 0, .03, 0);
	}

	/** Whom it looks at: its owner first, otherwise whoever is close. */
	private static Entity watch(WorkshopBotEntity e) {
		PlayerEntity p = e.master();
		if (p != null && !p.isSpectator() && p.squaredDistanceTo(e) < 100 && !p.isInvisible()) return p;
		Entity best = null;
		double near = 36;
		for (LivingEntity l : e.getWorld().getEntitiesByClass(LivingEntity.class, e.getBoundingBox().expand(6), l -> l != e && !l.isInvisible() && !l.isSpectator())) {
			double d = l.squaredDistanceTo(e);
			if (d >= near) continue;
			near = d;
			best = l;
		}
		return best;
	}

	@Override
	public void render(WorkshopBotEntity e, float entityYaw, float delta, MatrixStack matrices, VertexConsumerProvider buffers, int light) {
		super.render(e, entityYaw, delta, matrices, buffers, light);
		Mesh mesh = Meshes.get("workshop_bot");
		if (mesh == null) return;
		if (!(e.clientState instanceof State)) e.clientState = new State();
		State s = (State) e.clientState;
		tick(e, s);
		float yaw = MathHelper.lerpAngleDegrees(delta, e.prevYaw, e.getYaw());
		float[] v = new float[s.now.length];
		for (int i = 0; i < v.length; i++) v[i] = s.joint[i].get(delta);
		matrices.push();
		matrices.multiply(RotationAxis.NEGATIVE_Y.rotationDegrees(yaw));
		MeshPose p = mesh.pose();
		pose(p, v);
		float l = MathHelper.lerp(delta, s.lastLeft, s.left), r = MathHelper.lerp(delta, s.lastRight, s.right);
		p.rotate("wheel_fl", l, 0, 0).rotate("wheel_bl", l, 0, 0).rotate("wheel_fr", r, 0, 0).rotate("wheel_br", r, 0, 0);
		int charge = e.charge();
		p.tint("status", charge > 50 ? 0x7CFF9A : charge > 15 ? 0xFFC24A : 0xFF4A3A);
		float glow = e.job() == Job.FLAT ? .05f : charge <= 15 ? .55f + .45f * MathHelper.sin((e.age + delta) * .4f) : 1;
		p.tint("eye", v[EYE] > .6f ? 0xFFFFFF : 0xA08060).show("eye", v[EYE] > .04f);
		MeshRenderer.draw(mesh, p, matrices, buffers, light, OverlayTexture.DEFAULT_UV, MeshRenderer.View.WORLD, glow);
		Matrix4f m = matrices.peek().getPositionMatrix();
		if (v[EYE] > .05f) {
			Vec3d eye = tip(v, PALM + .9f);
			Fx.halo(buffers, m, (float) eye.x, (float) eye.y, (float) eye.z, .16f, 0xFFD27A, .55f * v[EYE]);
		}
		float weld = MathHelper.lerp(delta, s.lastWeld, s.weld);
		if (weld > .05f) {
			Vec3d at = tip(v, TIP);
			Fx.halo(buffers, m, (float) at.x, (float) at.y, (float) at.z, .16f + .10f * weld, 0xFFFFFF, weld);
			Fx.halo(buffers, m, (float) at.x, (float) at.y, (float) at.z, .75f * weld, 0x7FC8FF, .7f * weld);
		}
		matrices.pop();
		if (dispatcher.targetedEntity == e && !MinecraftClient.getInstance().options.hudHidden) label(e, matrices, buffers);
	}

	/** What it is called, how full it is, what it does and what can be done with it. */
	private void label(WorkshopBotEntity e, MatrixStack m, VertexConsumerProvider buffers) {
		PlayerEntity self = MinecraftClient.getInstance().player;
		if (self == null || self.squaredDistanceTo(e) > 36 || dev.orbitwright.client.cinema.Director.busy()) return;
		TextRenderer text = getTextRenderer();
		var keys = MinecraftClient.getInstance().options;
		Text state = Text.translatable("entity.orbitwright.workshop_bot.job." + e.job().name().toLowerCase(java.util.Locale.ROOT));
		Text[] lines = e.belongsTo(self) ? new Text[]{e.getDisplayName(), Text.translatable("entity.orbitwright.workshop_bot.state", e.charge(), state),
				Text.translatable("entity.orbitwright.workshop_bot." + (e.follows() ? "stay" : "come"), keys.useKey.getBoundKeyLocalizedText()),
				Text.translatable("entity.orbitwright.workshop_bot.pack", keys.sneakKey.getBoundKeyLocalizedText(), keys.useKey.getBoundKeyLocalizedText())}
				: new Text[]{e.getDisplayName(), Text.translatable("entity.orbitwright.workshop_bot.state", e.charge(), state)};
		float wide = 0;
		for (int i = 0; i < lines.length; i++) wide = Math.max(wide, text.getWidth(lines[i]) * (i == 0 ? 1.4f : 1));
		float far = self.distanceTo(e), k = MathHelper.clamp(far / 4, .5f, 1.2f) * .0095f, y = 0;
		m.push();
		m.translate(0, 1.15f, 0);
		m.multiply(dispatcher.getRotation());
		m.translate(.75f, 0, Math.min(.6f, far * .3f));
		m.scale(k, -k, k);
		Matrix4f mat = m.peek().getPositionMatrix();
		Holo.backing(buffers, mat, -7, -7, wide + 14, 10 * lines.length + 20);
		Holo.bar(buffers, mat, 0, 10 * lines.length + 5, wide, 3, e.charge() / 100f, e.charge() < 16 ? 0xFF7A50 : 0x7FE8FF);
		for (int i = 0; i < lines.length; i++) {
			m.push();
			float big = i == 0 ? 1.4f : 1;
			m.translate(0, y, 1.5f);
			m.scale(big, big, 1);
			text.draw(lines[i], 0, 0, i == 0 ? 0xFFFFC890 : i == 1 ? 0xFF9FE8FF : 0xFFE8F4FA, false, m.peek().getPositionMatrix(), buffers, TextRenderer.TextLayerType.POLYGON_OFFSET, 0, MeshRenderer.FULL_BRIGHT);
			m.pop();
			y += i == 0 ? 14 : 10;
		}
		m.pop();
	}

	/** Its picture on the screen of the dock. */
	public static void picture(net.minecraft.client.gui.DrawContext ctx, float x, float y, float size, float yaw, float time, int charge, boolean there) {
		Mesh mesh = Meshes.get("workshop_bot");
		if (mesh == null) return;
		ctx.draw();
		MatrixStack m = ctx.getMatrices();
		m.push();
		m.translate(x, y, 120);
		m.scale(size, -size, size);
		m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(14));
		m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(yaw));
		MeshPose p = mesh.pose();
		float[] v = new float[6];
		reach(v, 13.5f, 7 + MathHelper.sin(time * 1.4f), 1.65f + .1f * MathHelper.sin(time * .9f), PALM);
		v[TURN] = .5f * MathHelper.sin(time * .6f);
		v[CLAW] = .16f + .1f * MathHelper.sin(time * 2.1f);
		pose(p, v);
		p.tint("status", charge > 50 ? 0x7CFF9A : charge > 15 ? 0xFFC24A : 0xFF4A3A);
		net.minecraft.client.render.DiffuseLighting.method_34742();
		MeshRenderer.draw(mesh, p, m, ctx.getVertexConsumers(), MeshRenderer.FULL_BRIGHT, OverlayTexture.DEFAULT_UV, MeshRenderer.View.GUI, there ? 1 : .35f);
		ctx.draw();
		net.minecraft.client.render.DiffuseLighting.enableGuiDepthLighting();
		m.pop();
	}
}
