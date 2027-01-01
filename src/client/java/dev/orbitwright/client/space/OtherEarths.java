package dev.orbitwright.client.space;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.orbitwright.client.gfx.Frame;
import dev.orbitwright.client.multiverse.Other;
import dev.orbitwright.config.OwConfig;
import dev.orbitwright.multiverse.Earth;
import dev.orbitwright.multiverse.Incursion;
import dev.orbitwright.multiverse.Multiverse;
import dev.orbitwright.multiverse.Outcome;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.MathHelper;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Quaternionf;
import dev.orbitwright.space.Cosmos;
import dev.orbitwright.space.Voyage;

/** Everything in the sky that comes from other Earths: the gate one of them comes through, the cube itself, what is left of it, and the moons of alternate Earths. */
public final class OtherEarths {
	/** What the sky has to show of a cube in this moment. Lengths are halves of its edge, seen from the camera. */
	public static final class Body {
		public Earth earth = Earth.HOME;
		/** Direction to it, and its middle. */
		public final Vector3f dir = new Vector3f(0, 1, 0), at = new Vector3f(0, 9, 0);
		/** Axes of the world -> axes of the cube. */
		final Quaternionf spin = new Quaternionf();
		/** Half the angle it fills, how solid it is, how far it is broken, cracked, heated. */
		public float size, alpha, broken, cracks, heat, ring, hides = .9f, seed, turn;
		/** The gate: its middle from that of the cube, the side one sees, radius, how far open, half the angle it fills. */
		final Vector3f gate = new Vector3f(), front = new Vector3f(0, -1, 0);
		public float radius, open, wide, anger;
		/** Where its face points in the end. */
		final Vector3f goal = new Vector3f(0, -1, 0);
	}

	private static final Body BODY = new Body();
	/** The approaching Earth of this frame, for the clouds and the light; its size is 0 when there is none. */
	public static final Body now = BODY;
	/** 0..1: seen from outside, where both Earths have a place in space; and the same as a yes or no. */
	private static float away;
	/** What becomes of our own Earth: how much of the picture is drawn here, cracks, heat, how far apart. */
	static float homeShown, homeCracks, homeHeat, homeBroken;

	private static float smooth(float a, float b, float x) {
		return dev.orbitwright.space.Cosmos.smooth(a, b, x);
	}

	/** Is the camera off the Earth, so that what happens to it is seen from outside? */
	public static boolean outside() {
		return away > .5f;
	}

	/** 0..1: how far the collision has driven those in orbit away from the Earth. From there they see both planets. */
	static float flee(float delta) {
		Incursion i = Other.here();
		return i == null || i.outcome() != Outcome.COLLAPSE ? 0 : smooth(20, Outcome.GLOW + 60, i.outcomeTicks() + delta);
	}

	/** Is there a picture of the Earth below? */
	public static boolean ready() {
		return Planet.now != null && SkyTextures.ready();
	}

	/** How far our own Earth has come apart, 0 while it is whole. */
	public static float homeBroken() {
		return homeBroken;
	}

	/** Half the angle the gate fills in the sky, for a step between 0 and 5. */
	private static float gate(float s) {
		float[] at = {.006f, .022f, .125f, .30f, .66f, .95f};
		int i = MathHelper.clamp((int) s, 0, 4);
		return MathHelper.lerp(smooth(0, 1, s - i), at[i], at[i + 1]);
	}

	/** Where the cube stands on its way through the gate: -1 just behind it, 1 just in front of it. */
	private static float past(float s) {
		return -1.5f + .5f * smooth(1.5f, 2.6f, s) + 2 * smooth(2.6f, 3.6f, s) + .6f * smooth(3.6f, 5, s);
	}

	private static Quaternionf tumble(float turn, float seed) {
		return new Quaternionf().rotateY(turn).rotateX(.4f + seed).rotateZ(seed * .7f);
	}

	/** Lets it turn one of its faces to where it is going. It is always the same face, so that nothing ever jumps. */
	private static void aim(Body b, Vector3f toward, float amount) {
		b.spin.set(tumble(b.turn, b.seed));
		Vector3f v = b.spin.transform(new Vector3f(toward)), last = tumble(3, b.seed).transform(new Vector3f(b.goal)), axis = new Vector3f();
		axis.setComponent(last.maxComponent(), Math.signum(last.get(last.maxComponent())));
		if (v.dot(axis) < -.95f) axis.negate();
		b.spin.slerp(new Quaternionf().rotationTo(v, axis).mul(b.spin), amount);
	}

	/** Works out where the approaching Earth stands and what it looks like. */
	public static void update(@Nullable ClientWorld w, float delta) {
		BODY.size = BODY.alpha = BODY.broken = BODY.cracks = BODY.heat = BODY.ring = BODY.radius = BODY.open = BODY.wide = BODY.anger = 0;
		homeShown = homeCracks = homeHeat = homeBroken = away = 0;
		if (w == null) return;
		Earth here = Earth.of(w.getRegistryKey());
		boolean far = SpaceView.mode == SpaceView.Mode.DEEP || SpaceView.mode == SpaceView.Mode.MOON;
		if (here == null && !far) return;
		if (here == Earth.HOME && SpaceView.mode == SpaceView.Mode.ORBIT) away = smooth(.11f, 1.2f, SpaceView.height / Cosmos.EARTH) * SpaceView.open;
		if (far) away = 1;
		Incursion i = Other.here();
		Multiverse.Aftermath a = Other.after();
		float time = (w.getTime() % 240_000 + delta) / 20f;
		if (i != null) {
			float s = Other.step(i, delta), t = i.outcomeTicks() + delta, q = past(s), wide = gate(s), open = smooth(.05f, 1, s), face = .86f * smooth(2.4f, 5, s), near = s;
			BODY.earth = i.target;
			BODY.seed = (i.seed & 1023) / 37f;
			BODY.turn = .6f * s + .14f * MathHelper.sin(time * .021f);
			BODY.dir.set(Incursion.direction(i.seed, s));
			BODY.goal.set(Incursion.direction(i.seed, 5)).negate();
			BODY.size = Incursion.size(s);
			// at first there is only a spark now and then
			float flicker = MathHelper.clamp(.5f + 1.3f * dev.orbitwright.space.Noise.at(time * .35f, .5f, .5f, (int) (i.seed & 255)) + .5f * dev.orbitwright.space.Noise.at(time * 3.1f, 1.5f, .5f, 9), 0, 1);
			open *= MathHelper.lerp(smooth(.8f, 1.3f, s), flicker, 1);
			BODY.alpha = smooth(1.2f, 2, s);
			BODY.hides = MathHelper.lerp(smooth(1.4f, 3, s), .6f, .95f);
			BODY.heat = .45f * smooth(4.2f, 5, s);
			BODY.cracks = .20f * smooth(4.2f, 5, s);
			BODY.anger = smooth(2, 5, s);
			float gap = MathHelper.lerp(MathHelper.clamp(s / 5, 0, 1), 11, 3.1f);                       // between the two cubes, as seen from space
			if (i.outcome() == Outcome.PREVENTED || i.outcome() == Outcome.STABILIZED) {
				// back to where it came from, and the gate shuts behind it
				float x = MathHelper.clamp(t / i.outcome().ticks, 0, 1);
				BODY.size = Math.max(.0015f, BODY.size * (float) Math.pow(1 - x, 2.3));
				BODY.alpha *= 1 - smooth(.50f, .62f, x);
				BODY.heat *= 1 - x;
				BODY.cracks *= 1 - x;
				q = MathHelper.lerp(smooth(0, .52f, x), q, -1.6f);
				wide = Math.min(wide, MathHelper.lerp(smooth(0, .5f, x), wide, .20f)) * (1 - smooth(.58f, .74f, x));
				open *= 1 - smooth(.66f, .76f, x);
				gap = MathHelper.lerp(smooth(0, .6f, x), gap, 12);
				face *= 1 - x;
			} else if (i.outcome() == Outcome.SEVERED) {
				float start = smooth(0, Outcome.STRIKE, t), shown = Math.max(BODY.size, .16f);
				BODY.size = MathHelper.lerp(start, BODY.size, shown);                                 // far away ones are shown as through a telescope
				BODY.alpha = Math.max(BODY.alpha, start);
				BODY.hides = .95f;
				float hit = MathHelper.clamp((t - Outcome.STRIKE) / (Outcome.BREAK - Outcome.STRIKE), 0, 1);
				BODY.cracks = Math.max(BODY.cracks, smooth(0, 1, hit));
				BODY.heat = Math.max(BODY.heat, hit * hit * .8f);
				if (t > Outcome.BREAK) {
					float x = (t - Outcome.BREAK) / 20f;
					BODY.broken = .002f + .55f * (1 - (float) Math.exp(-x * .30f)) + .055f * x;
					BODY.ring = 1;
				}
				BODY.alpha *= 1 - smooth(Outcome.GONE - 60, i.outcome().ticks, t) * .55f;
				float shut = smooth(Outcome.BREAK + 20, Outcome.BREAK + 110, t);
				q = MathHelper.lerp(start, q, Math.max(q, 1.1f));
				wide = MathHelper.lerp(start, wide, Math.max(wide, .33f)) * (1 - shut);
				open = Math.max(open, start) * (1 - smooth(Outcome.BREAK + 70, Outcome.BREAK + 110, t));
				BODY.anger = Math.max(BODY.anger, hit);
			} else if (i.outcome() == Outcome.COLLAPSE) {
				float x = MathHelper.clamp(t / Outcome.WHITE, 0, 1), y = MathHelper.clamp(t / Outcome.TOUCH, 0, 1);
				BODY.size = MathHelper.lerp(x * x, BODY.size, 1.50f);
				BODY.dir.lerp(new Vector3f(0, 1, 0), x * .6f).normalize();
				BODY.alpha = away < .5f && t > Outcome.WHITE ? 0 : 1;
				BODY.heat = MathHelper.lerp(x, BODY.heat, 1.5f);
				BODY.cracks = MathHelper.lerp(x, BODY.cracks, 1);
				BODY.hides = 1;
				face = MathHelper.lerp(1 - (1 - y) * (1 - y), face, 1);
				wide *= 1 - smooth(.35f, .8f, y);
				open *= 1 - smooth(.6f, .8f, y);
				gap = MathHelper.lerp((float) Math.pow(y, 2.4), gap, 2.02f);
				if (away > .5f) {
					homeShown = smooth(Outcome.GLOW, Outcome.GLOW + 40, t);
					homeCracks = smooth(Outcome.GLOW + 20, Outcome.TOUCH, t);
					homeHeat = .9f * smooth(Outcome.GLOW + 60, Outcome.TOUCH, t);
					if (t > Outcome.TOUCH) {
						float u = (t - Outcome.TOUCH) / 20f;
						homeBroken = BODY.broken = .002f + .50f * (1 - (float) Math.exp(-u * .34f)) + .050f * u;
						BODY.ring = 1;
					}
				} else if (t > Outcome.WHITE + 20) wreck(1);
			}
			place(near, q, wide, open, gap, face);
			return;
		}
		if (a == null || here == null) return;
		BODY.earth = a.target();
		BODY.seed = (a.seed() & 1023) / 37f;
		BODY.turn = time * .002f;
		BODY.dir.set(Incursion.direction(a.seed(), 4.2f));
		if (a.outcome() == Outcome.COLLAPSE) wreck(a.amount());
		else if (a.outcome() == Outcome.SEVERED) {
			BODY.size = .16f;
			BODY.broken = 1.75f;
			BODY.alpha = .45f * a.amount();
		}
		place(0, 0, 0, 0, 7, 0);
	}

	/** Distance at which a cube fills that much of the sky; it never reaches the eye. */
	private static float distance(float size) {
		return 1 + 1.15f / (float) Math.tan(size);
	}

	/** Puts cube and gate where they belong: in the sky over the ground, or beside our Earth for those who look at both from space. */
	private static void place(float s, float q, float wide, float open, float gap, float face) {
		float d = distance(Math.min(1.5f, Math.max(.0012f, BODY.size))), plane = Math.max(.6f, d + 1.8f * q);
		BODY.at.set(BODY.dir).mul(d);
		Vector3f side = new Vector3f(0, 1, 0).cross(BODY.dir).normalize(), toward = new Vector3f(BODY.dir).negate();
		BODY.front.set(toward).fma(.24f, side).add(0, .10f, 0).normalize();
		BODY.gate.set(BODY.dir).mul(plane);
		float radius = (float) Math.tan(wide) * plane;
		if (away > 0) {
			// from space our Earth has a place, too: the other one comes at it from the side, across the line to the Moon
			Vector3f way = new Vector3f(Voyage.DIRECTION).cross(0, 1, 0).normalize().add(0, .28f, 0).normalize();
			SpaceView.turning.transform(way);
			Vector3f there = new Vector3f(way).mul(gap).sub(SpaceView.earth), ring = new Vector3f(way).mul(gap + 1.8f * q).sub(SpaceView.earth);
			BODY.at.lerp(there, away);
			BODY.gate.lerp(ring, away);
			toward.lerp(way.negate(new Vector3f()), away).normalize();
			BODY.front.lerp(toward, away).normalize();
			radius = MathHelper.lerp(away, radius, 2.5f * smooth(.6f, 2.2f, s) * (wide <= 0 ? 0 : Math.min(1, wide / Math.max(.01f, gate(s)))));
			BODY.size = (float) Math.atan(1.15f / Math.max(.1f, BODY.at.length() - 1));
			if (BODY.front.dot(BODY.gate) > 0) BODY.front.negate();
		}
		BODY.dir.set(BODY.at).normalize();
		BODY.wide = (float) Math.atan(radius / BODY.gate.length());
		BODY.gate.sub(BODY.at);
		BODY.radius = radius;
		BODY.open = open * Other.vividness();
		aim(BODY, toward, face);
	}

	/** Pieces of it that stay in the sky for a while. */
	private static void wreck(float amount) {
		BODY.size = .30f;
		BODY.broken = .95f;
		BODY.alpha = amount;
		BODY.cracks = BODY.heat = 0;
		BODY.hides = .9f;
	}

	/** Is it further away than our own Earth? Only seen from space there is an answer. */
	static boolean beyond() {
		return away > 0 && BODY.at.lengthSquared() > SpaceView.earth.lengthSquared();
	}

	static void draw(ClientWorld w, Matrix4f view, Matrix4f projection, float delta) {
		if (w == null || SpaceShaders.second == null || SpaceShaders.breach == null || MinecraftClient.getInstance().gameRenderer.getCamera().getSubmersionType() != net.minecraft.block.enums.CameraSubmersionType.NONE) return;
		Earth here = Earth.of(w.getRegistryKey());
		if (here == null && away <= 0) return;
		float flash = Other.flash(delta);
		boolean moons = here != null && here.alternate();
		if (!moons && BODY.alpha <= 0 && BODY.open <= 0 && flash <= 0) return;
		SpaceRenderer.begin();
		RenderSystem.disableDepthTest();
		Matrix4f inverse = SpaceRenderer.rays(projection, view);
		if (moons) neighbours(here, w, inverse, delta);
		if (BODY.open > .002f || flash > 0) gate(w, inverse, delta, flash);
		if (BODY.alpha > .004f) body(BODY, inverse);
		SpaceRenderer.end();
	}

	/** The moons an alternate Earth has instead of ours. */
	private static void neighbours(Earth here, ClientWorld w, Matrix4f inverse, float delta) {
		float time = (w.getTime() % 2_400_000 + delta) / 20f;
		Body b = new Body();
		switch (here) {
			case CINDER -> {                                                 // a moon that is coming apart
				b.earth = Earth.CINDER;
				b.seed = 31;
				b.size = .085f;
				b.broken = .34f;
				b.dir.set(-.35f, .62f, -.70f);
			}
			case VIRIDIA -> {                                                // a green giant and a small one
				b.earth = Earth.VIRIDIA;
				b.seed = 7;
				b.size = .16f;
				b.dir.set(.62f, .44f, .38f);
			}
			case RIME -> {
				b.earth = Earth.RIME;
				b.seed = 4;
				b.size = .24f;
				b.dir.set(.15f, .34f, -.93f);
			}
			case PRISMA -> {
				b.earth = Earth.PRISMA;
				b.seed = 12;
				b.size = .13f;
				b.broken = .72f;
				b.dir.set(-.55f, .58f, .60f);
			}
			default -> {
				return;
			}
		}
		b.dir.normalize();
		b.alpha = 1;
		b.hides = .55f;
		b.turn = time * .003f;
		moon(b, inverse);
		if (here == Earth.VIRIDIA || here == Earth.RIME) {
			b.earth = here == Earth.VIRIDIA ? Earth.PRISMA : Earth.HOME;
			b.size = .032f;
			b.seed = 51;
			float a = time * .0011f;
			b.dir.set(MathHelper.cos(a) * .8f, .55f, MathHelper.sin(a) * .8f).normalize();
			moon(b, inverse);
		}
	}

	private static void moon(Body b, Matrix4f inverse) {
		b.at.set(b.dir).mul(distance(b.size));
		b.spin.set(tumble(b.turn, b.seed));
		body(b, inverse);
	}

	/** Our own Earth while it comes apart, as it is seen from space. */
	static void home(Matrix4f inverse) {
		if (homeShown <= 0 || SpaceShaders.second == null || Planet.now == null) return;
		Body b = new Body();
		b.at.set(SpaceView.earth).negate();
		b.spin.setFromNormalized(SpaceView.spin);
		b.alpha = homeShown * SpaceView.open;
		b.cracks = homeCracks;
		b.heat = homeHeat;
		b.broken = homeBroken;
		b.ring = 1;
		b.hides = 1;
		b.size = .5f;
		body(b, inverse);
	}

	private static void rgb(ShaderProgram p, String name, int c) {
		p.getUniformOrDefault(name).set(linear(c >> 16), linear(c >> 8), linear(c));
	}

	private static float linear(int v) {
		return (float) Math.pow((v & 255) / 255f, 2.2);
	}

	private static void body(Body b, Matrix4f inverse) {
		ShaderProgram p = SpaceShaders.second;
		boolean own = b != BODY && b.size == .5f;
		SpaceRenderer.eye(p, new Vector3f(b.at).negate());
		p.getUniformOrDefault("Spin").set(new Matrix4f().rotation(b.spin));
		// light of its own universe, always a little from the side, so that it is never just a dark square; in space there is one sun for all
		Vector3f dir = new Vector3f(b.at).normalize(), side = new Vector3f(0, 1, 0).cross(dir).normalize(), up = new Vector3f(dir).cross(side);
		float way = b.seed * 2.4f + b.turn * .5f, out = b == BODY ? away : own ? 1 : 0;
		Vector3f light = new Vector3f(dir).mul(-.62f).add(side.mul(.66f * MathHelper.cos(way))).add(up.mul(.34f + .22f * MathHelper.sin(way))).normalize();
		SpaceRenderer.set(p, "Sun", out > 0 ? light.lerp(SpaceView.sun, out).normalize() : light);
		rgb(p, "Land", b.earth.land);
		rgb(p, "High", b.earth.high);
		rgb(p, "Sea", b.earth.sea);
		rgb(p, "Cloud", b.earth.cloud);
		rgb(p, "Air", b.earth.air);
		rgb(p, "Rift", b.earth.rift);
		SpaceRenderer.set(p, "Look", b.earth.water, b.earth.clouds, b.earth.glow, b.earth.ordinal() * 17.3f + b.seed * .1f);
		float time = MinecraftClient.getInstance().world == null ? 0 : (MinecraftClient.getInstance().world.getTime() % 240_000) / 20f;
		SpaceRenderer.set(p, "Fade", b.alpha, SpaceRenderer.pixel(), time, b.hides);
		SpaceRenderer.set(p, "Harm", b.broken, b.cracks, b.heat, b.ring);
		float[] fog = RenderSystem.getShaderFogColor();
		SpaceRenderer.set(p, "Sky", fog[0], fog[1], fog[2], .20f * Frame.dayness * (1 - MathHelper.clamp(b.size * 2, 0, 1) * .8f) * (1 - out));
		SpaceRenderer.set(p, "Extra", OwConfig.get().graphics.celestial, b.earth == Earth.HOME ? 1 : .0f, b.earth == Earth.RIME ? .60f : b.earth == Earth.CINDER || b.earth == Earth.PRISMA ? 2f : .90f, own ? 1 : 0);
		SpaceRenderer.set(p, "Gate", b.gate.x, b.gate.y, b.gate.z, b.open > 0 ? b.radius : 0);
		SpaceRenderer.set(p, "Front", b.front);
		if (own) SpaceRenderer.screen(p, inverse, Planet.now.globe.id);
		else SpaceRenderer.screen(p, inverse);
	}

	/** 0..1: the gate flares up. */
	private static float surge(float delta) {
		float out = 0;
		for (Other.Strange s : Other.STRANGE) if (s.what.kind() == dev.orbitwright.net.AnomalyPayload.Kind.PULSE) out = Math.max(out, s.strength(delta) * Math.min(1, s.what.power() * 1.2f));
		return out * Other.vividness();
	}

	private static void gate(ClientWorld w, Matrix4f inverse, float delta, float flash) {
		ShaderProgram p = SpaceShaders.breach;
		Earth e = Other.colour() == null ? Earth.PRISMA : Other.colour();
		rgb(p, "Rift", e.rift);
		rgb(p, "Air", e.air);
		SpaceRenderer.set(p, "Gate", BODY.at.x + BODY.gate.x, BODY.at.y + BODY.gate.y, BODY.at.z + BODY.gate.z, BODY.open > .002f ? BODY.radius : 0);
		SpaceRenderer.set(p, "Front", BODY.front);
		SpaceRenderer.set(p, "Look", flash > 0 ? Math.max(BODY.open, .999f) : BODY.open, BODY.anger, BODY.seed, OwConfig.get().graphics.celestial);
		SpaceRenderer.set(p, "Time", (w.getTime() % 240_000 + delta) / 20f, surge(delta), flash * (1 - away), SpaceRenderer.pixel());
		float[] fog = RenderSystem.getShaderFogColor();
		SpaceRenderer.set(p, "Sky", fog[0], fog[1], fog[2], .12f * Frame.dayness * (1 - away));
		SpaceRenderer.screen(p, inverse);
	}

	private OtherEarths() {}
}
