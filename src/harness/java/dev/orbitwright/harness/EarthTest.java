package dev.orbitwright.harness;

import dev.orbitwright.client.space.SpaceProbe;
import dev.orbitwright.moon.LunarScanner;
import dev.orbitwright.space.Voyage;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.world.GameMode;
import org.joml.Matrix4d;
import org.joml.Vector3f;
import org.joml.Vector4d;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL11;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Looks at the Earth from the Moon and compares in every frame where it is on the screen with where it has to be. */
final class EarthTest extends Script {
	private static final Matrix4d VIEW = new Matrix4d();
	private static volatile List<double[]> frames;
	private static volatile float turn;
	private static boolean hooked;

	private static void hook() {
		if (hooked) return;
		hooked = true;
		WorldRenderEvents.START.register(ctx -> VIEW.set(new Matrix4d(ctx.projectionMatrix()).mul(new Matrix4d(ctx.positionMatrix()))));
		HudRenderCallback.EVENT.register((ctx, counter) -> measure());
	}

	/** Centre of all the light of the Earth, and its true middle; pixels. */
	private static void measure() {
		List<double[]> list = frames;
		if (list == null) return;
		var mc = net.minecraft.client.MinecraftClient.getInstance();
		Framebuffer fb = mc.getFramebuffer();
		int w = fb.textureWidth, h = fb.textureHeight;
		Vector3f e = SpaceProbe.earth();
		Vector4d c = VIEW.transform(new Vector4d(-e.x, -e.y, -e.z, 0));
		double x = (c.x / c.w + 1) / 2 * w, y = (c.y / c.w + 1) / 2 * h, r = Math.asin(1 / e.length()) / Math.toRadians(mc.options.getFov().getValue()) * h * 1.25;
		int x0 = (int) Math.max(0, x - r), y0 = (int) Math.max(0, y - r), x1 = (int) Math.min(w, x + r), y1 = (int) Math.min(h, y + r);
		if (x1 - x0 < 8 || y1 - y0 < 8) return;
		ByteBuffer b = MemoryUtil.memAlloc((x1 - x0) * (y1 - y0) * 4);
		GL11.glReadPixels(x0, y0, x1 - x0, y1 - y0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, b);
		double sum = 0, sx = 0, sy = 0;
		for (int j = 0, n = 0; j < y1 - y0; j++) for (int i = 0; i < x1 - x0; i++, n += 4) {
			double l = Math.max(0, (b.get(n) & 255) + (b.get(n + 1) & 255) + (b.get(n + 2) & 255) - 60);
			if (Math.hypot(x0 + i + .5 - x, y0 + j + .5 - y) > r * .86) continue;
			sum += l;
			sx += l * (x0 + i + .5);
			sy += l * (y0 + j + .5);
		}
		MemoryUtil.memFree(b);
		if (sum > 0) list.add(new double[]{sx / sum, sy / sum, x, y});
		if (turn != 0 && mc.player != null) mc.player.changeLookDirection(turn / .15 * (1 + .5 * Math.sin(list.size() * .7)), turn / .15 * .3 * Math.cos(list.size() * .31));
	}

	/** How much the picture trembles: by how far a frame is off the line between the one before and the one after it, pixels. The camera is taken into account. */
	private double watch(String name, int n, float by, StringBuilder log) {
		ticks(10);
		turn = by;
		frames = new ArrayList<>();
		until(400, () -> frames.size() >= n);
		List<double[]> f = frames;
		frames = null;
		turn = 0;
		double worst = 0, all = 0;
		for (int i = 1; i < Math.min(n, f.size()) - 1; i++) {
			double[] a = f.get(i - 1), b = f.get(i), c = f.get(i + 1);
			double d = Math.hypot(b[0] - b[2] - (a[0] - a[2] + c[0] - c[2]) / 2, b[1] - b[3] - (a[1] - a[3] + c[1] - c[3]) / 2);
			worst = Math.max(worst, d);
			all += d;
			log.append(String.format(Locale.ROOT, "%s %d %.3f %.3f %.3f %.3f %.3f%n", name, i, b[0], b[1], b[2], b[3], d));
		}
		log.append(String.format(Locale.ROOT, "%s: worst %.3f, mean %.3f%n", name, worst, all / Math.max(1, f.size() - 1)));
		return worst;
	}

	@Override
	void play() throws Exception {
		create("earth_still", false, GameMode.CREATIVE, true);
		run(EarthTest::hook);
		cmd("time set 4000");
		run(() -> {
			mc.options.getFov().setValue(70);
			mc.options.getBobView().setValue(true);
		});
		cmd("execute in orbitwright:moon run tp @s 0.5 400 0.5 0 0");
		ticks(30);
		int y = server(s -> (int) LunarScanner.terrain(s.getWorld(Voyage.MOON)).height(0, 0)) + 2;
		cmd("execute in orbitwright:moon run tp @s 0.5 " + y + " 0.5 0 0");
		ticks(20);
		until(600, () -> mc.worldRenderer.isTerrainRenderComplete() && mc.player.isOnGround());
		until(900, () -> SpaceProbe.charted() && SpaceProbe.ready());             // until then it shows a made-up surface, and the real one blends in over 1.6 s
		ticks(40);
		float[] at = call(() -> {
			Vector3f d = new Vector3f(SpaceProbe.earth()).negate().normalize();
			return new float[]{(float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) -Math.toDegrees(Math.asin(d.y))};
		});
		look(at[0] + 14, at[1] + 4);
		StringBuilder log = new StringBuilder();
		double still = watch("still", 120, 0, log);
		shot("still");
		look(at[0] - 12, at[1] + 4);
		double slow = watch("slow", 200, .012f, log);
		look(at[0] - 16, at[1] + 4);
		double turning = watch("turning", 160, .12f, log);
		look(at[0] + 14, at[1] + 4);
		key(GLFW.GLFW_KEY_W, true);
		double walking = watch("walking", 160, 0, log);
		key(GLFW.GLFW_KEY_W, false);
		Files.writeString(out.resolve(scenario + "_series.txt"), log.toString());
		check("the Earth stands still for somebody who stands still", still < .1, still);
		check("it stays in its place while the eyes move a little", slow < .15, slow);
		check("it stays in its place while looking around", turning < .15, turning);
		check("it stays in its place while walking", walking < .15, walking);
	}
}
