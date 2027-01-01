package dev.orbitwright.client.gfx;

import dev.orbitwright.multiverse.Homes;
import dev.orbitwright.client.space.OtherEarths;
import dev.orbitwright.client.space.SpaceView;
import dev.orbitwright.client.weather.Bolts;
import dev.orbitwright.client.weather.Weather;
import dev.orbitwright.space.Voyage;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.LightType;
import net.minecraft.world.World;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL31;

import java.nio.FloatBuffer;

import static dev.orbitwright.space.Cosmos.smooth;

/** What every shader of the mod wants to know about this frame, in one block of memory they all read (see frame.glsl). */
public final class Frame {
	private static final int BINDING = 5, FLOATS = 7 * 16 + (19 + 5 + 4 + 24 + 2) * 4;
	private static final FloatBuffer DATA = BufferUtils.createFloatBuffer(FLOATS);
	private static int buffer;

	/** Where this is: open sky over ground, the Moon, or anywhere else. */
	public enum Place { EARTH, MOON, OTHER }

	public static Place place = Place.OTHER;
	public static final Matrix4f view = new Matrix4f(), projection = new Matrix4f(), both = new Matrix4f(), shadow = new Matrix4f(), far = new Matrix4f(), farBoth = new Matrix4f();
	private static final Matrix4f last = new Matrix4f();
	private static Vec3d lastCam = Vec3d.ZERO;
	public static Vec3d cam = Vec3d.ZERO;
	/** Direction to the sun, and to whatever casts the shadows. */
	public static final Vector3f sun = new Vector3f(0, 1, 0), light = new Vector3f(0, 1, 0);
	/** Strength of the shadows, 0 when no light comes from above. */
	public static float shadows;
	public static float time, rain, cover, dayness, delta, storm;
	/** Middle of the face of the cube one is on, relative to the camera, and half its edge; endless near the ground. */
	public static float edgeX, edgeZ, edgeHalf = Float.MAX_VALUE;
	public static float sea = 63;
	private static float wet, eyeLight = 1, coverNow = .4f;
	private static long clock;
	private static Sprite still, flow;

	/** Range of the depth of the distant land. */
	public static final float NEAR = 4, FAR = 60_000;

	public static void edge(float x, float z, float half) {
		edgeX = x;
		edgeZ = z;
		edgeHalf = half;
	}

	static void attach(int program) {
		int block = GL31.glGetUniformBlockIndex(program, "Frame");
		if (block != GL31.GL_INVALID_INDEX) GL31.glUniformBlockBinding(program, block, BINDING);
	}

	public static void reload() {
		still = flow = null;
	}

	private static void put(float x, float y, float z, float w) {
		DATA.put(x).put(y).put(z).put(w);
	}

	private static void put(Vector3f v, float w) {
		put(v.x, v.y, v.z, w);
	}

	private static void put(Matrix4f m) {
		m.get(DATA);
		DATA.position(DATA.position() + 16);
	}

	private static Vector3f mix(Vector3f a, Vector3f b, float t) {
		return new Vector3f(a).lerp(b, t);
	}

	private static float place(ClientWorld w) {
		boolean open = w.getDimension().hasSkyLight() && !w.getDimension().hasCeiling() && w.getDimensionEffects().getSkyType() == net.minecraft.client.render.DimensionEffects.SkyType.NORMAL;
		place = w.getRegistryKey() == Voyage.MOON || w.getRegistryKey() == Voyage.DEEP ? Place.MOON : open ? Place.EARTH : Place.OTHER;
		return place.ordinal();
	}

	/** How used to daylight the eye is, 0 in a cave. */
	static float eye() {
		return eyeLight;
	}

	/** Where the light comes from; the shadows are drawn after this and before the rest is known. */
	static void aim(ClientWorld w, float tickDelta) {
		place(w);
		rain = w.getRainGradient(tickDelta);
		float angle = w.getSkyAngleRadians(tickDelta), tilt = SpaceView.tilt();
		sun.set(-MathHelper.sin(angle), MathHelper.cos(angle) * MathHelper.cos(tilt), MathHelper.cos(angle) * MathHelper.sin(tilt));
		if (w.getRegistryKey() == Voyage.MOON) sun.set(dev.orbitwright.moon.LunarTerrain.SUN);
		else if (place == Place.MOON) sun.set(SpaceView.sun());
		sun.normalize();
		dayness = smooth(-.10f, .16f, sun.y);
		light.set(sun);
		if (night()) light.negate();
		shadows = place == Place.OTHER ? 0 : place == Place.MOON ? 1 : smooth(.02f, .10f, Math.max(0, light.y)) * (1 - .92f * rain);
		// the shadow map cannot follow a sun that touches the horizon
		if (place == Place.EARTH && light.y < .09f) light.set(light.x, .09f, light.z).normalize();
	}

	private static boolean night() {
		return sun.y < -.035f && place != Place.MOON;
	}

	/** Once per frame, before anything is drawn. */
	public static void update(Camera camera, Matrix4f viewNow, Matrix4f projectionNow, float tickDelta) {
		MinecraftClient mc = MinecraftClient.getInstance();
		ClientWorld w = mc.world;
		if (w == null) return;
		delta = tickDelta;
		long now = System.nanoTime();
		float step = Math.min(.25f, (now - clock) / 1e9f);
		clock = now;
		cam = camera.getPos();
		float kind = place(w);
		view.set(viewNow);
		projection.set(projectionNow);
		both.set(projection).mul(view);
		far.set(projection);
		far.m22(-(FAR + NEAR) / (FAR - NEAR)).m32(-2 * FAR * NEAR / (FAR - NEAR));
		// the bobbing of the view is part of the projection, which keeps its depth terms in the last row only
		farBoth.set(far).mul(view);
		time = (w.getTime() % 240_000 + tickDelta) / 20f;
		float thunder = w.getThunderGradient(tickDelta);
		wet += (rain - wet) * Math.min(1, step * .12f);
		sea = place == Place.MOON ? 80 : (float) Math.max(w.getLevelProperties().getSkyDarknessHeight(w), w.getBottomY() + 3) ;

		boolean night = night();
		float up = Math.max(0, light.y);

		// ---- colours, all of them linear
		float air = 1 / (up + .10f), dark = SpaceView.dark();
		Vector3f direct, ambient, zenith, horizon, glow;
		if (place == Place.MOON) {
			direct = new Vector3f(3.1f, 3.0f, 2.85f);
			ambient = new Vector3f(.05f, .055f, .07f);
			zenith = new Vector3f();
			horizon = new Vector3f();
			glow = new Vector3f();
		} else {
			direct = night ? new Vector3f(.070f, .098f, .165f) : new Vector3f((float) Math.exp(-.045 * air), (float) Math.exp(-.120 * air), (float) Math.exp(-.270 * air)).mul(3.0f);
			float dusk = smooth(-.22f, -.02f, sun.y) * (1 - smooth(.06f, .34f, sun.y));
			zenith = mix(new Vector3f(.0022f, .0042f, .0120f), new Vector3f(.085f, .230f, .620f), dayness);
			horizon = mix(new Vector3f(.0075f, .0125f, .0300f), new Vector3f(.47f, .67f, .94f), dayness);
			zenith.lerp(new Vector3f(.060f, .095f, .245f), dusk * .75f);
			horizon.lerp(new Vector3f(.66f, .31f, .20f), dusk * .72f);
			glow = mix(new Vector3f(1.0f, .86f, .62f), new Vector3f(1.9f, .62f, .16f), dusk).mul(.55f * smooth(-.20f, .05f, sun.y) * (1 - .9f * rain));
			float grey = .055f + .32f * dayness;
			Vector3f cloudy = new Vector3f(grey * .92f, grey * .98f, grey * 1.08f).mul(.12f + .88f * dayness).mul(1 - Math.max(.45f * thunder, .55f * storm));
			zenith.lerp(cloudy, rain * .92f);
			horizon.lerp(new Vector3f(cloudy).mul(1.12f), rain * .92f);
			ambient = mix(new Vector3f(.050f, .074f, .135f), new Vector3f(.52f, .64f, .84f), dayness).add(new Vector3f(.10f, .05f, .03f).mul(dusk));
			ambient.lerp(new Vector3f(ambient).mul(.82f, .80f, .78f), rain);
		}
		if (place == Place.EARTH) dev.orbitwright.client.multiverse.Air.tint(w, tickDelta, dayness, rain, direct, ambient, zenith, horizon, glow);
		if (place == Place.EARTH && dark > 0) {                                      // above the air: hard light, no sky
			direct.lerp(new Vector3f(3.1f, 3.0f, 2.85f).mul(SpaceView.sunlight()), dark);
			ambient.lerp(new Vector3f(.13f, .15f, .19f), dark);
		}
		// the eye gets used to a cave
		int seen = w.getLightLevel(LightType.SKY, camera.getBlockPos());
		eyeLight += ((place == Place.OTHER ? 1 : seen / 15f) - eyeLight) * Math.min(1, step * 1.6f);

		// clouds: slow weather of their own, more of them when it rains
		double days = (w.getTimeOfDay() + tickDelta) / 24000.0;
		float want = MathHelper.clamp((float) (.50 + .13 * Math.sin(days * 5.1) + .09 * Math.sin(days * 13.7 + 2)) + rain * .42f, .22f, .95f);
		if (Weather.known()) want = .22f + .76f * Weather.cover();
		storm = Weather.known() ? Weather.storm(tickDelta) : thunder * .7f;
		coverNow += (want - coverNow) * Math.min(1, step * .5f);
		cover = coverNow;

		if (still == null) {
			SpriteAtlasTexture atlas = mc.getBakedModelManager().getAtlas(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE);
			still = atlas.getSprite(Identifier.ofVanilla("block/water_still"));
			flow = atlas.getSprite(Identifier.ofVanilla("block/water_flow"));
		}
		int width = mc.getWindow().getFramebufferWidth(), height = mc.getWindow().getFramebufferHeight();
		float reach = mc.gameRenderer.getViewDistance();
		boolean under = camera.getSubmersionType() == CameraSubmersionType.WATER;
		DATA.clear();
		put(view);
		put(both);
		put(new Matrix4f(new org.joml.Matrix4d(both).invert()));
		// where something that is here now was on the last picture
		put(new Matrix4f(last).translate((float) (cam.x - lastCam.x), (float) (cam.y - lastCam.y), (float) (cam.z - lastCam.z)));
		put(shadow);
		put(farBoth);
		put(new Matrix4f(new org.joml.Matrix4d(farBoth).invert()));
		put((float) floorMod(cam.x, 4096), (float) cam.y, (float) floorMod(cam.z, 4096), time);
		put(sun, dayness);
		put(light, shadows);
		put(direct, night ? 1 : 0);
		put(ambient, eyeLight);
		Vector3f soil = soil(w);
		put(zenith, soil.x);
		put(horizon, soil.y);
		put(glow, soil.z);
		put(width, height, 1f / width, 1f / height);
		put(rain, thunder, cover, wet);
		put(Clouds.BASE, Clouds.top(), dark, Clouds.amount());
		put(0, 0, sea, reach);
		float[] fog = com.mojang.blaze3d.systems.RenderSystem.getShaderFogColor();
		put(fog[0], fog[1], fog[2], fog[3]);
		put(haze(), 230, under ? 1 : 0, kind);
		put(still.getMinU(), still.getMinV(), still.getMaxU(), still.getMaxV());
		put(flow.getMinU(), flow.getMinV(), flow.getMaxU(), flow.getMaxV());
		put(Pipeline.lights() ? 1 : 0, w.getSkyBrightness(tickDelta), (float) Math.random(), Pipeline.frames % 4096);
		Vec3d drift = Clouds.drift(w, tickDelta);
		put((float) drift.x, (float) drift.z, (float) floorMod(cam.x, Clouds.PERIOD), (float) floorMod(cam.z, Clouds.PERIOD));
		put(ShadowMap.REACH, ShadowMap.size(), ShadowMap.ready() ? 1 : 0, ShadowMap.DEPTH);
		sky(w, tickDelta);
		while (DATA.position() < FLOATS) DATA.put(0);
		DATA.flip();
		if (buffer == 0) buffer = GL15.glGenBuffers();
		GL15.glBindBuffer(GL31.GL_UNIFORM_BUFFER, buffer);
		GL15.glBufferData(GL31.GL_UNIFORM_BUFFER, DATA, GL15.GL_STREAM_DRAW);
		GL15.glBindBuffer(GL31.GL_UNIFORM_BUFFER, 0);
		GL30.glBindBufferBase(GL31.GL_UNIFORM_BUFFER, BINDING, buffer);
		last.set(both);
		lastCam = cam;
	}

	private static Vector3f linear(int rgb) {
		return new Vector3f((float) Math.pow((rgb >> 16 & 255) / 255f, 2.2), (float) Math.pow((rgb >> 8 & 255) / 255f, 2.2), (float) Math.pow((rgb & 255) / 255f, 2.2));
	}

	private static final Vector3f bolt = new Vector3f(), boltHue = new Vector3f();
	private static final float[] wide = new float[1];

	/** The ground of another Earth as one sees it from far above; black where the mod draws the distant land itself. */
	private static Vector3f soil(ClientWorld w) {
		dev.orbitwright.multiverse.Earth e = dev.orbitwright.multiverse.Earth.of(w.getRegistryKey());
		if (e == null || !e.alternate()) return new Vector3f();
		return new Vector3f((float) Math.pow((e.land >> 16 & 255) / 255f, 2.2), (float) Math.pow((e.land >> 8 & 255) / 255f, 2.2), (float) Math.pow((e.land & 255) / 255f, 2.2));
	}

	/** Storm, the gap another Earth makes, lightning, tornadoes and lamps. */
	private static void sky(ClientWorld w, float d) {
		dev.orbitwright.config.OwConfig.Graphics g = dev.orbitwright.config.OwConfig.get().graphics;
		boolean open = place == Place.EARTH;
		put(open ? storm : 0, open ? Weather.high(w.getTime()) * (1 - .6f * rain) : 0, Weather.wind(), 0);
		OtherEarths.Body b = OtherEarths.now;
		float gap = open && Math.max(b.alpha, b.open) > .05f && b.dir.y > .05f && Math.max(b.size, b.wide) > .01f ? MathHelper.clamp(Math.max(b.size * 1.5f, b.wide * 1.25f) + .10f, .10f, 1.6f) * smooth(.05f, .30f, b.dir.y) * Math.min(1, Math.max(b.alpha, b.open) * 2) : 0;
		Vector3f hue = linear(b.earth.rift);
		put(b.dir, gap);
		put(new Vector3f(hue).mul(gap > 0 ? .35f + .5f * (float) g.incursion : 0), (float) g.incursion);
		float flash = g.lightning >= 0 && open ? Bolts.flash(d, cam, bolt, boltHue, wide) : 0;
		put(bolt, flash);
		put(boltHue, flash > 0 ? wide[0] : 0);
		java.util.List<Weather.Seen> t = open && g.tornado > 0 ? Weather.nearest(cam, 2) : java.util.List.of();
		for (int i = 0; i < 2; i++) {
			if (i >= t.size()) {
				put(0, 0, 0, 1);
				put(0, 0, 0, 1);
				continue;
			}
			Weather.Seen s = t.get(i);
			Vec3d at = s.at(d);
			put((float) (at.x - cam.x), (float) (at.y - cam.y), (float) (at.z - cam.z), s.radius(d));
			put(s.down(d), Math.min(1, s.strength(d)), s.phase(), (float) Math.max(30, Clouds.BASE + 14 - at.y));
		}
		java.util.List<Lamps.Lamp> l = Lamps.gather(w, cam, d);
		for (int i = 0; i < Lamps.MOST; i++) {
			if (i >= l.size()) {
				put(0, 0, 0, 1);
				put(0, 0, 0, 0);
				continue;
			}
			Lamps.Lamp a = l.get(i);
			put(a.x(), a.y(), a.z(), a.reach());
			put(a.r(), a.g(), a.b(), 0);
		}
		put(l.size(), t.size(), !Pipeline.lights() || !Pipeline.mirrors() ? 0 : g.lighting >= 3 ? 26 : g.lighting == 2 ? 15 : 0, g.cloudQuality > 0 ? 1 : 0);
		put(edgeX, edgeZ, Math.min(edgeHalf, 1e6f), 0);
	}

	/** Thickness of the air at the ground, per block. */
	private static float haze() {
		return place != Place.EARTH ? 0 : .000165f * (1 + 5 * rain + 5 * storm * rain) * (1 + .5f * (1 - dayness)) * (1 - SpaceView.dark()) * dev.orbitwright.client.multiverse.Air.haze(MinecraftClient.getInstance().world);
	}

	private static double floorMod(double x, double m) {
		return x - Math.floor(x / m) * m;
	}

	public static boolean overworld() {
		MinecraftClient mc = MinecraftClient.getInstance();
		return mc.world != null && Homes.is(mc.world);
	}

	private Frame() {}
}
