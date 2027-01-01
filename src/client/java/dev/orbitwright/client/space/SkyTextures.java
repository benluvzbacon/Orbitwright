package dev.orbitwright.client.space;

import dev.orbitwright.space.Cosmos;
import dev.orbitwright.space.Noise;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import org.joml.Vector3f;

import java.util.Random;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/** Clouds, noise, the galaxy and the Moon, computed once on worker threads the first time a world is entered. */
final class SkyTextures {
	static Tex noise, clouds, galaxy, moon;
	private static final int N = 1024, ROWS = 32;
	private static boolean asked;

	static boolean ready() {
		return noise != null && clouds != null && galaxy != null && moon != null;
	}

	static void prepare() {
		if (asked) return;
		asked = true;
		bake(256, SkyTextures::noises, img -> noise = new Tex(img, true));
		bake(N, SkyTextures::clouds, img -> clouds = new Tex(img, false));
		bake(N, SkyTextures::galaxy, img -> galaxy = new Tex(img, false));
		bake(N, SkyTextures::moon, img -> moon = new Tex(img, false));
	}

	private interface Painter {
		/** Returns what paints the rows from..to; called on several threads. */
		Rows start(int size);
	}

	private interface Rows {
		void paint(int[] out, int from, int to);
	}

	private static void bake(int size, Painter painter, Consumer<NativeImage> done) {
		var pool = Util.getMainWorkerExecutor();
		CompletableFuture.supplyAsync(() -> painter.start(size), pool).thenCompose(rows -> {
			int[] out = new int[size * size];
			CompletableFuture<?>[] parts = new CompletableFuture[(size + ROWS - 1) / ROWS];
			for (int i = 0; i < parts.length; i++) {
				int from = i * ROWS;
				parts[i] = CompletableFuture.runAsync(() -> rows.paint(out, from, Math.min(size, from + ROWS)), pool);
			}
			return CompletableFuture.allOf(parts).thenApply(all -> out);
		}).thenApplyAsync(out -> image(out, size), pool).thenAcceptAsync(done, MinecraftClient.getInstance());
	}

	/** From 0xAARRGGBB. */
	static NativeImage image(int[] argb, int size) {
		NativeImage img = new NativeImage(size, size, false);
		for (int i = 0; i < argb.length; i++) {
			int c = argb[i];
			img.setColor(i % size, i / size, c & 0xFF00FF00 | (c & 255) << 16 | c >> 16 & 255);
		}
		return img;
	}

	static int argb(float a, float r, float g, float b) {
		return byteOf(a) << 24 | byteOf(r) << 16 | byteOf(g) << 8 | byteOf(b);
	}

	private static int byteOf(float v) {
		return MathHelper.clamp(Math.round(v * 255), 0, 255);
	}

	// ------------------------------------------------------------------ noise

	/** Gradient noise that repeats after {@code period} cells; several octaves, about 0..1. */
	private static float tiled(float x, float y, int period, int octaves, int seed) {
		float sum = 0, amp = 1, all = 0;
		for (int o = 0; o < octaves; o++) {
			sum += amp * cell(x * period, y * period, period, seed + o);
			all += amp;
			amp *= .54f;
			period *= 2;
		}
		return MathHelper.clamp(.5f + sum / all * 1.05f, 0, 1);
	}

	private static float cell(float x, float y, int period, int seed) {
		int ix = MathHelper.floor(x), iy = MathHelper.floor(y);
		float fx = x - ix, fy = y - iy, u = fx * fx * fx * (fx * (fx * 6 - 15) + 10), v = fy * fy * fy * (fy * (fy * 6 - 15) + 10);
		return MathHelper.lerp(v, MathHelper.lerp(u, slope(ix, iy, period, seed, fx, fy), slope(ix + 1, iy, period, seed, fx - 1, fy)),
				MathHelper.lerp(u, slope(ix, iy + 1, period, seed, fx, fy - 1), slope(ix + 1, iy + 1, period, seed, fx - 1, fy - 1))) * 1.4f;
	}

	private static float slope(int x, int y, int period, int seed, float dx, float dy) {
		float a = Noise.unit(Math.floorMod(x, period), Math.floorMod(y, period), seed) * MathHelper.TAU;
		return MathHelper.cos(a) * dx + MathHelper.sin(a) * dy;
	}

	private static Rows noises(int n) {
		return (out, from, to) -> {
			for (int y = from; y < to; y++) for (int x = 0; x < n; x++) {
				float u = (x + .5f) / n, v = (y + .5f) / n, ridge = 1 - Math.abs(tiled(u, v, 4, 5, 220) - .5f) * 3.2f;
				float town = Math.max(0, tiled(u, v, 16, 3, 260) - .60f) * 7, spark = Noise.unit(x, y, 271);
				out[y * n + x] = argb(MathHelper.clamp(town, 0, 1) * (spark > .72f ? spark : .22f), tiled(u, v, 4, 6, 200), MathHelper.clamp(ridge, 0, 1), tiled(u, v, 9, 5, 240));
			}
		};
	}

	// ------------------------------------------------------------------ clouds

	private static Rows clouds(int n) {
		Random rnd = new Random(7);
		int storms = 15;
		Vector3f[] eye = new Vector3f[storms];
		float[] size = new float[storms], turn = new float[storms];
		for (int i = 0; i < storms; i++) {
			// the poles of the globe are at +z and -z; storms live at middle latitudes and turn the other way in the south
			float lat = (float) Math.toRadians(18 + 38 * rnd.nextFloat()) * (i % 2 == 0 ? 1 : -1), lon = rnd.nextFloat() * MathHelper.TAU;
			eye[i] = new Vector3f(MathHelper.cos(lat) * MathHelper.cos(lon), MathHelper.cos(lat) * MathHelper.sin(lon), MathHelper.sin(lat));
			size[i] = .10f + .15f * rnd.nextFloat();
			turn[i] = (3.2f + 2.4f * rnd.nextFloat()) * Math.signum(lat);
		}
		return (out, from, to) -> {
			Vector3f d = new Vector3f(), w = new Vector3f();
			for (int y = from; y < to; y++) for (int x = 0; x < n; x++) {
				Cosmos.direction((x + .5f) / n, (y + .5f) / n, d);
				w.set(d);
				float swirl = 0;
				for (int i = 0; i < storms; i++) {
					float far = d.distance(eye[i]) / size[i];
					if (far > 3) continue;
					float k = (float) Math.exp(-far * far * 1.2f);
					w.rotateAxis(turn[i] * k, eye[i].x, eye[i].y, eye[i].z);
					swirl += k * MathHelper.clamp(far * 5, 0, 1) * .13f;            // a clear eye in the middle
				}
				float qx = Noise.fbm(w.x * 2.1f, w.y * 2.1f, w.z * 2.1f, 4, 300), qy = Noise.fbm(w.x * 2.1f, w.y * 2.1f, w.z * 2.1f, 4, 310), qz = Noise.fbm(w.x * 2.1f, w.y * 2.1f, w.z * 2.1f, 4, 320);
				float v = Noise.fbm(w.x * 3.1f + qx * .9f, w.y * 3.1f + qy * .9f, w.z * 4.6f + qz * .9f, 7, 330), lat = Math.abs(w.z);
				float belt = .07f * (float) Math.exp(-lat * lat * 70) - .10f * (float) Math.exp(-(lat - .40f) * (lat - .40f) * 55) + .08f * (float) Math.exp(-(lat - .78f) * (lat - .78f) * 30);
				out[y * n + x] = argb(1, .50f + v * .60f + belt + swirl, 0, 0);
			}
		};
	}

	// ------------------------------------------------------------------ galaxy

	/** Axis the band of the galaxy turns around, and the direction of its centre. */
	static final Vector3f POLE = new Vector3f(.45f, .35f, .82f).normalize(), CENTRE = new Vector3f(.62f, -.78f, 0).sub(new Vector3f(POLE).mul(new Vector3f(.62f, -.78f, 0).dot(POLE))).normalize();
	private static final float[][] NEBULAE = {                              // direction, size, colour
			{.55f, .62f, -.56f, .20f, .055f, .012f, .040f}, {-.72f, .40f, .56f, .17f, .010f, .034f, .050f}, {-.30f, -.55f, -.78f, .24f, .030f, .014f, .050f},
			{.85f, -.12f, .50f, .13f, .055f, .022f, .010f}, {-.90f, -.35f, -.25f, .15f, .012f, .042f, .030f}, {.10f, .93f, .35f, .16f, .016f, .022f, .048f}};
	private static final float[][] GALAXIES = {{.20f, .35f, -.91f, .020f, .5f, .3f}, {-.55f, .78f, -.30f, .011f, .8f, 1.9f}, {.70f, .20f, .68f, .009f, .35f, 1.1f}, {-.15f, -.88f, .45f, .013f, .4f, 2.6f}};

	private static Rows galaxy(int n) {
		return (out, from, to) -> {
			Vector3f d = new Vector3f(), t = new Vector3f(), b = new Vector3f();
			for (int y = from; y < to; y++) for (int x = 0; x < n; x++) {
				Cosmos.direction((x + .5f) / n, (y + .5f) / n, d);
				float lat = d.dot(POLE), mid = d.dot(CENTRE), core = Cosmos.smooth(-.2f, 1, mid);
				float cloudy = .5f + .5f * Noise.fbm(d.x * 4.2f, d.y * 4.2f, d.z * 4.2f, 6, 400), wide = .105f + .075f * core;
				float band = (float) Math.exp(-lat * lat / (wide * wide)) * (.25f + .85f * cloudy) * (.50f + .72f * core * core);
				float lane = Noise.fbm(d.x * 6.5f + 9, d.y * 6.5f, d.z * 6.5f, 6, 420), dust = Cosmos.smooth(-.12f, .42f, lane + .30f - Math.abs(lat - .018f) * 5.5f);
				band *= 1 - .72f * dust;
				float r = band * .30f, g = band * (.262f - .020f * core), l = band * (.275f - .085f * core);
				for (float[] e : NEBULAE) {
					float far = t.set(e[0], e[1], e[2]).normalize().distance(d) / e[3];
					if (far > 2.4f) continue;
					float gas = .5f + .5f * Noise.fbm(d.x * 7 + e[0] * 9, d.y * 7, d.z * 7, 6, 440), thread = 1 - Math.abs(Noise.fbm(d.x * 11, d.y * 11 + e[1] * 7, d.z * 11, 5, 460));
					float k = (float) Math.exp(-far * far * 1.3f) * Cosmos.smooth(.30f, .85f, gas) * (.45f + .75f * thread * thread);
					r += e[4] * k * 3.2f;
					g += e[5] * k * 3.2f;
					l += e[6] * k * 3.2f;
				}
				for (float[] e : GALAXIES) {
					t.set(e[0], e[1], e[2]).normalize();
					b.set(d).sub(t);
					float len = b.length();
					if (len > e[3] * 4) continue;
					Vector3f side = new Vector3f(t).cross(0, 1, 0).normalize().rotateAxis(e[5], t.x, t.y, t.z), up = new Vector3f(t).cross(side);
					float px = b.dot(side) / e[3], py = b.dot(up) / e[3] / e[4], q = (float) Math.sqrt(px * px + py * py), arm = .75f + .25f * MathHelper.cos((float) MathHelper.atan2(py, px) * 2 + q * 4);
					float k = (float) (.42 * Math.exp(-q * 6) + .085 * Math.exp(-q * 1.9) * arm);
					r += k;
					g += k * .93f;
					l += k * .92f;
				}
				float s = (Noise.unit(x, y, 477) - .5f) / 255;                       // no bands in the darkest tones
				out[y * n + x] = argb(1, MathHelper.sqrt(r) + s, MathHelper.sqrt(g) + s, MathHelper.sqrt(l) + s);
			}
		};
	}

	// ------------------------------------------------------------------ the Moon

	private static final float[][] CRATERS = {{2.6f, .60f, .060f}, {5.8f, .72f, .075f}, {12.5f, .80f, .085f}, {27, .85f, .09f}, {58, .9f, .09f}};

	/** Direction of the Earth, seen from the Moon: that side has the dark seas. */
	private static final Vector3f HOME = dev.orbitwright.space.Voyage.turn(1).transform(new Vector3f(dev.orbitwright.space.Voyage.DIRECTION).negate());

	private static float size(Vector3f v) {
		return Math.max(Math.abs(v.x), Math.max(Math.abs(v.y), Math.abs(v.z)));
	}

	/** Height of the ground on a point of the cube (half an edge = 1) and its brightness. */
	private static float lunar(Vector3f d, float[] light) {
		float near = Cosmos.smooth(-.35f, .75f, d.dot(HOME) / d.length()), basin = Noise.fbm(d.x * 1.55f + 4, d.y * 1.55f, d.z * 1.55f, 6, 510) + .42f * near - .30f;
		float sea = Cosmos.smooth(.02f, .20f, basin), rough = Noise.fbm(d.x * 6, d.y * 6, d.z * 6, 6, 520);
		float h = rough * .0055f * (1 - .86f * sea) - sea * .004f, bright = .80f + .10f * Noise.fbm(d.x * 9, d.y * 9, d.z * 9, 5, 530) - sea * (.36f + .07f * rough);
		Vector3f c = new Vector3f();
		for (int s = 0; s < CRATERS.length; s++) {
			float f = CRATERS[s][0], x = d.x * f, y = d.y * f, z = d.z * f;
			int ix = MathHelper.floor(x), iy = MathHelper.floor(y), iz = MathHelper.floor(z);
			for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) for (int e = -1; e <= 1; e++) {
				int cx = ix + a, cy = iy + b, cz = iz + e, seed = 540 + s * 10;
				if (Noise.unit(cx, cy, cz * 31 + seed) > CRATERS[s][1] * (1 - .62f * sea)) continue;
				c.set(cx + Noise.unit(cx, cy, cz * 31 + seed + 1), cy + Noise.unit(cx, cy, cz * 31 + seed + 2), cz + Noise.unit(cx, cy, cz * 31 + seed + 3));
				float len = size(c);
				if (Math.abs(len - f) > .5f) continue;
				c.mul(f / len);
				float u = Noise.unit(cx, cy, cz * 31 + seed + 4), r = .13f + .36f * u * u, t = c.distance(x, y, z) / r;
				boolean young = Noise.unit(cx, cy, cz * 31 + seed + 5) > .90f && s > 0 && s < 4;
				float reach = young ? 1 / r : 1.75f;
				if (t > reach) continue;
				float deep = CRATERS[s][2] * r / f * (.6f + .6f * Noise.unit(cx, cy, cz * 31 + seed + 6)) * 1.6f;
				if (t < 1) {
					h += deep * (Math.max(t * t, .22f) * 1.55f - 1.10f);
					if (s < 2) h += deep * .35f * Math.max(0, 1 - t * 5);               // central peak
					bright += young ? .16f * (1 - t * .5f) : -.03f;
				} else if (t < 1.75f) h += deep * .45f * MathHelper.square((1.75f - t) / .75f);
				if (young && t > .8f) {
					Vector3f east = new Vector3f(c).cross(.3f, .2f, .9f).normalize(), north = new Vector3f(c).cross(east).normalize(), v = new Vector3f(x, y, z).sub(c);
					float turn = (float) MathHelper.atan2(v.dot(north), v.dot(east)), ray = Noise.at(MathHelper.cos(turn) * 3.6f, MathHelper.sin(turn) * 3.6f, u * 50, 590) + .45f * Noise.at(MathHelper.cos(turn) * 9, MathHelper.sin(turn) * 9, u * 50, 591);
					bright += .30f * Math.max(0, ray + .05f) * MathHelper.square(1 - Math.min(1, t / reach));
				}
			}
		}
		light[0] = MathHelper.clamp(bright, .16f, 1);
		return h;
	}

	/** Direction the face looks that this point is on. */
	private static void face(Vector3f p) {
		float x = Math.abs(p.x), y = Math.abs(p.y), z = Math.abs(p.z);
		if (y >= x && y >= z) p.set(0, Math.signum(p.y), 0);
		else if (x >= z) p.set(Math.signum(p.x), 0, 0);
		else p.set(0, 0, Math.signum(p.z));
	}

	private static Vector3f place(int px, int py, int n, Vector3f face, float height, Vector3f out) {
		return Cosmos.cube(Cosmos.direction(edge(px, n), edge(py, n), out)).fma(height, face);
	}

	private static Rows moon(int n) {
		return (out, from, to) -> {
			int rows = to - from + 2;
			float[][] h = new float[rows][n + 2], l = new float[rows][n + 2];
			float[] light = new float[1];
			Vector3f d = new Vector3f(), a = new Vector3f(), b = new Vector3f(), c = new Vector3f();
			for (int y = 0; y < rows; y++) for (int x = 0; x < n + 2; x++) {
				h[y][x] = lunar(Cosmos.cube(Cosmos.direction(edge(x - 1, n), edge(y + from - 1, n), d)), light);
				l[y][x] = light[0];
			}
			for (int y = 1; y < rows - 1; y++) for (int x = 1; x <= n; x++) {
				int px = x - 1, py = y + from - 1;
				Cosmos.cube(Cosmos.direction(edge(px, n), edge(py, n), c));
				face(c);
				place(px + 1, py, n, c, h[y][x + 1], a).sub(place(px - 1, py, n, c, h[y][x - 1], d));
				place(px, py + 1, n, c, h[y + 1][x], b).sub(place(px, py - 1, n, c, h[y - 1][x], d));
				b.cross(a);
				if (b.dot(c) < 0) b.negate();
				b.normalize();
				if (b.dot(c) < .6f) b.set(c);                                     // a neighbour around the edge is no slope
				else b.lerp(c, -.9f).normalize();                                 // relief a little stronger than real
				out[py * n + px] = argb(l[y][x], b.x * .5f + .5f, b.y * .5f + .5f, b.z * .5f + .5f);
			}
		};
	}

	private static float edge(int p, int n) {
		return MathHelper.clamp((p + .5f) / n, 0, 1);
	}

	private SkyTextures() {}
}
