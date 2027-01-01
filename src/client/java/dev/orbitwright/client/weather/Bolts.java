package dev.orbitwright.client.weather;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.orbitwright.client.gfx.Clouds;
import dev.orbitwright.client.gfx.Pipeline;
import dev.orbitwright.config.OwConfig;
import dev.orbitwright.net.BoltPayload;
import dev.orbitwright.registry.ModSounds;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/** Lightning: every bolt grows out of its seed, flickers, lights up sky, clouds and ground, and is heard when its sound has come all the way. */
public final class Bolts {
	/** Blocks that sound runs in a tick: 343 metres in a second. */
	private static final float SOUND = 17.15f;

	private static final class Bolt {
		final Vec3d from, to;
		final boolean ground;
		final int colour;
		final float power;
		final int life;
		/** When it flares up, in ticks. */
		final float[] strokes;
		/** Pairs of points relative to {@link #from}, and for each pair its width and when the spark gets there, 0..1. */
		final List<float[]> parts = new ArrayList<>();
		int age;

		Bolt(Vec3d from, Vec3d to, boolean ground, boolean visible, long seed, int colour, float power) {
			this.from = from;
			this.to = to;
			this.ground = ground;
			this.colour = colour;
			this.power = power;
			Random r = Random.create(seed);
			strokes = new float[1 + r.nextInt(4)];
			float t = 2;
			for (int i = 0; i < strokes.length; i++) {
				strokes[i] = t;
				t += 1.4f + r.nextFloat() * 3.6f;
			}
			life = (int) t + 9;
			int quality = OwConfig.get().graphics.lightning;
			if (!visible || quality <= 0) return;
			Vector3f end = to.subtract(from).toVector3f();
			path(r, new Vector3f(), end, .17f + .07f * r.nextFloat(), 6, (ground ? 1.15f : .8f) * (.7f + .4f * power), 0, 1, quality < 2 ? 0 : 2, quality);
			if (ground && quality > 1 && r.nextInt(3) == 0) {                         // some split and reach the ground twice
				Vector3f half = new Vector3f(end).mul(.35f + .3f * r.nextFloat()), other = new Vector3f(end.x + (r.nextFloat() - .5f) * end.y * .7f, end.y, end.z + (r.nextFloat() - .5f) * end.y * .7f);
				path(r, nearest(half), other, .2f, 5, .7f, .5f, 1, 1, quality);
			}
		}

		private Vector3f nearest(Vector3f p) {
			Vector3f best = new Vector3f(p);
			float d = Float.MAX_VALUE;
			for (float[] q : parts) {
				float e = p.distanceSquared(q[0], q[1], q[2]);
				if (e >= d) continue;
				d = e;
				best.set(q[0], q[1], q[2]);
			}
			return best;
		}

		/** A line that is bent in the middle again and again, with branches where it bends. */
		private void path(Random r, Vector3f a, Vector3f b, float rough, int depth, float wide, float t0, float t1, int branches, int quality) {
			float len = a.distance(b);
			if (depth == 0 || len < 3) {
				parts.add(new float[]{a.x, a.y, a.z, b.x, b.y, b.z, wide, t0});
				return;
			}
			float k = .4f + .2f * r.nextFloat(), tm = MathHelper.lerp(k, t0, t1);
			Vector3f m = new Vector3f(a).lerp(b, k).add((r.nextFloat() - .5f) * len * rough * 2, (r.nextFloat() - .5f) * len * rough * .8f, (r.nextFloat() - .5f) * len * rough * 2);
			path(r, a, m, rough, depth - 1, wide, t0, tm, branches, quality);
			path(r, m, b, rough, depth - 1, wide * .97f, tm, t1, branches, quality);
			if (branches > 0 && len > 14 && r.nextFloat() < (quality > 2 ? .62f : .42f)) {
				Vector3f d = new Vector3f(b).sub(a).normalize(), side = new Vector3f(r.nextFloat() - .5f, (r.nextFloat() - .6f) * .5f, r.nextFloat() - .5f).normalize();
				Vector3f e = new Vector3f(d).mul(.55f).add(side.mul(.85f)).normalize().mul(len * (.35f + .5f * r.nextFloat())).add(m);
				path(r, m, e, rough * 1.25f, Math.max(1, depth - 2), wide * .42f, tm, Math.min(1, tm + .4f), branches - 1, quality);
			}
		}

		/** 0..1 and more: how bright it is now. */
		float light(float t) {
			float sum = 0;
			for (int i = 0; i < strokes.length; i++) if (t > strokes[i]) sum = Math.max(sum, (i == 0 ? 1 : .75f) * (float) Math.exp(-(t - strokes[i]) * .55f));
			return sum;
		}
	}

	private record Thunder(Vec3d at, float power, long seed, int[] left) {}

	private static final List<Bolt> BOLTS = new ArrayList<>();
	private static final List<Thunder> SOUNDS = new ArrayList<>();
	/** For the tests: how many were seen and heard, and the wait of the last one. */
	public static int seen, heard, lastDelay;

	public static void accept(BoltPayload p) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.world == null) return;
		Random r = Random.create(p.seed() ^ 77);
		float base = Clouds.BASE + 18;
		Vec3d from, to;
		boolean ground = p.kind() == BoltPayload.Kind.GROUND;
		if (ground) {
			from = new Vec3d(p.x() + (r.nextFloat() - .5f) * 90, Math.max(base, p.y() + 70), p.z() + (r.nextFloat() - .5f) * 90);
			to = new Vec3d(p.x(), p.y(), p.z());
		} else {
			double a = r.nextDouble() * Math.PI * 2, len = 110 + 260 * r.nextDouble();
			from = new Vec3d(p.x() - Math.cos(a) * len / 2, Clouds.BASE - 4 - 10 * r.nextDouble(), p.z() - Math.sin(a) * len / 2);
			to = new Vec3d(p.x() + Math.cos(a) * len / 2, Clouds.BASE - 6 + 14 * r.nextDouble(), p.z() + Math.sin(a) * len / 2);
		}
		add(from, to, ground, ground || r.nextInt(5) > 1, p.seed(), p.colour(), p.power());
	}

	/** A real one that the game itself has sent. */
	public static void strike(Vec3d at, long seed) {
		Random r = Random.create(seed ^ 77);
		add(new Vec3d(at.x + (r.nextFloat() - .5f) * 80, Math.max(Clouds.BASE + 18, at.y + 70), at.z + (r.nextFloat() - .5f) * 80), at, true, true, seed, 0xC9D8FF, 1.1f);
	}

	private static void add(Vec3d from, Vec3d to, boolean ground, boolean visible, long seed, int colour, float power) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (BOLTS.size() > 12) BOLTS.removeFirst();
		BOLTS.add(new Bolt(from, to, ground, visible, seed, colour, power));
		seen++;
		Vec3d ear = mc.gameRenderer.getCamera().getPos(), near = ground ? nearest(from, to, ear) : nearest(from, to, ear);
		lastDelay = 2 + (int) (near.distanceTo(ear) / SOUND);
		SOUNDS.add(new Thunder(near, power, seed, new int[]{lastDelay}));
	}

	private static Vec3d nearest(Vec3d a, Vec3d b, Vec3d p) {
		Vec3d d = b.subtract(a);
		return a.add(d.multiply(MathHelper.clamp(p.subtract(a).dotProduct(d) / Math.max(1e-6, d.lengthSquared()), 0, 1)));
	}

	static void clear() {
		BOLTS.clear();
		SOUNDS.clear();
	}

	static void tick(ClientWorld w) {
		BOLTS.removeIf(b -> ++b.age > b.life);
		MinecraftClient mc = MinecraftClient.getInstance();
		SOUNDS.removeIf(t -> {
			if (--t.left[0] > 0) return false;
			Vec3d ear = mc.gameRenderer.getCamera().getPos(), to = t.at.subtract(ear);
			double d = to.length();
			boolean close = d < 190;
			float loud = (float) MathHelper.clamp((1.15 - d / 1150) * (.6 + .5 * t.power), 0, 1) * (mc.player == null ? 1 : .3f + .7f * Weather.outside(mc.player)) * (close ? 1 : .85f);
			heard++;
			if (loud < .03f) return true;
			SoundEvent s = close ? ModSounds.THUNDER_NEAR : ModSounds.THUNDER_FAR;
			Vec3d at = d > 10 ? ear.add(to.multiply(10 / d)) : t.at;
			mc.getSoundManager().play(new PositionedSoundInstance(s.getId(), SoundCategory.WEATHER, loud, (close ? 1.06f : .98f - (float) d / 6000) * (.92f + (t.seed & 31) / 190f), SoundInstance.createRandom(), false, 0, SoundInstance.AttenuationType.NONE, at.x, at.y, at.z, false));
			if (close && d < 70) dev.orbitwright.client.cinema.Director.shake(t.at, .5f * (float) (1 - d / 90), 90);
			return true;
		});
	}

	/** Brightness of the whole sky, colour and place of the brightest bolt for the shaders. @return power at the place */
	public static float flash(float delta, Vec3d cam, Vector3f place, Vector3f hue, float[] wide) {
		float best = 0, sum = 0, power = 0;
		for (Bolt b : BOLTS) {
			float l = b.light(b.age + delta) * b.power;
			if (l < .01f) continue;
			Vec3d mid = b.from.lerp(b.to, b.ground ? .12 : .5);
			float far = (float) mid.distanceTo(cam), w = l / (1 + far * far / 160000f);
			sum += w;
			if (l / (1 + far / 500) <= best) continue;
			best = l / (1 + far / 500);
			power = l;
			place.set((float) (mid.x - cam.x), (float) (mid.y + 20 - cam.y), (float) (mid.z - cam.z));
			hue.set((float) Math.pow((b.colour >> 16 & 255) / 255f, 2.2), (float) Math.pow((b.colour >> 8 & 255) / 255f, 2.2), (float) Math.pow((b.colour & 255) / 255f, 2.2));
		}
		wide[0] = Math.min(1.4f, sum);
		return power;
	}

	/** How bright the sky gets in the game's own light. */
	public static float glare(float delta) {
		float[] w = {0};
		flash(delta, MinecraftClient.getInstance().gameRenderer.getCamera().getPos(), new Vector3f(), new Vector3f(), w);
		return Math.min(1, w[0]);
	}

	public static void render(WorldRenderContext ctx) {
		if (BOLTS.isEmpty()) return;
		Vec3d cam = ctx.camera().getPos();
		float delta = ctx.tickCounter().getTickDelta(false), limit = Math.max(96, MinecraftClient.getInstance().gameRenderer.getViewDistance() * 2.6f);
		BufferBuilder out = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
		boolean any = false;
		for (Bolt b : BOLTS) {
			float t = b.age + delta, l = b.light(t), lead = MathHelper.clamp(t / 2, 0, 1);
			if (b.parts.isEmpty() || l < .02f && lead >= 1) continue;
			Vector3f o = b.from.subtract(cam).toVector3f();
			// what is farther than the picture reaches is drawn smaller and nearer: it looks the same
			float far = (float) b.from.lerp(b.to, .5).distanceTo(cam), k = far > limit ? limit / far : 1, strength = lead < 1 ? .35f : Math.min(1, l);
			for (float[] p : b.parts) {
				if (p[7] > lead) continue;
				any = true;
				float wide = p[6] * (.55f + .45f * strength) * Math.max(1, far * .0016f);
				ribbon(out, o.x + p[0], o.y + p[1], o.z + p[2], o.x + p[3], o.y + p[4], o.z + p[5], wide * 5.5f, k, b.colour, .16f * strength * Math.min(1, p[6] + .3f));
				ribbon(out, o.x + p[0], o.y + p[1], o.z + p[2], o.x + p[3], o.y + p[4], o.z + p[5], wide * 2, k, b.colour, .55f * strength * Math.min(1, p[6] + .3f));
				ribbon(out, o.x + p[0], o.y + p[1], o.z + p[2], o.x + p[3], o.y + p[4], o.z + p[5], wide * .62f, k, 0xFFFFFF, strength);
			}
		}
		if (!any) {
			out.endNullable();
			return;
		}
		RenderSystem.enableBlend();
		RenderSystem.blendFunc(org.lwjgl.opengl.GL11.GL_SRC_ALPHA, org.lwjgl.opengl.GL11.GL_ONE);
		RenderSystem.disableCull();
		RenderSystem.enableDepthTest();
		RenderSystem.depthMask(Pipeline.active());                              // the clouds behind it must know that it is in front of them
		RenderSystem.setShader(GameRenderer::getPositionColorProgram);
		float glow = Pipeline.active() ? 2.4f : 1;
		RenderSystem.setShaderColor(glow, glow, glow, 1);
		org.joml.Matrix4fStack mv = RenderSystem.getModelViewStack();
		mv.pushMatrix();
		mv.set(new Matrix4f(ctx.positionMatrix()));
		RenderSystem.applyModelViewMatrix();
		BufferRenderer.drawWithGlobalProgram(out.end());
		mv.popMatrix();
		RenderSystem.applyModelViewMatrix();
		RenderSystem.setShaderColor(1, 1, 1, 1);
		RenderSystem.depthMask(true);
		RenderSystem.enableCull();
		RenderSystem.defaultBlendFunc();
		RenderSystem.disableBlend();
	}

	/** A band between two points that always shows its broad side. */
	private static void ribbon(BufferBuilder out, float ax, float ay, float az, float bx, float by, float bz, float wide, float k, int rgb, float alpha) {
		float dx = bx - ax, dy = by - ay, dz = bz - az, mx = (ax + bx) / 2, my = (ay + by) / 2, mz = (az + bz) / 2;
		float cx = dy * mz - dz * my, cy = dz * mx - dx * mz, cz = dx * my - dy * mx, n = MathHelper.sqrt(cx * cx + cy * cy + cz * cz);
		if (n < 1e-4f) return;
		n = wide * .5f / n;
		cx *= n;
		cy *= n;
		cz *= n;
		float long_ = .12f * wide / Math.max(.01f, MathHelper.sqrt(dx * dx + dy * dy + dz * dz));                     // the ends overlap a little
		ax -= dx * long_;
		ay -= dy * long_;
		az -= dz * long_;
		bx += dx * long_;
		by += dy * long_;
		bz += dz * long_;
		int c = MathHelper.clamp((int) (alpha * 255), 0, 255) << 24 | rgb & 0xFFFFFF;
		out.vertex((ax - cx) * k, (ay - cy) * k, (az - cz) * k).color(c);
		out.vertex((bx - cx) * k, (by - cy) * k, (bz - cz) * k).color(c);
		out.vertex((bx + cx) * k, (by + cy) * k, (bz + cz) * k).color(c);
		out.vertex((ax + cx) * k, (ay + cy) * k, (az + cz) * k).color(c);
	}

	private Bolts() {}
}
