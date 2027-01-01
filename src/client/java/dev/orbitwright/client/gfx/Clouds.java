package dev.orbitwright.client.gfx;

import dev.orbitwright.client.space.SpaceView;
import dev.orbitwright.config.OwConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.opengl.*;

import java.nio.ByteBuffer;

/** Clouds with a volume: a block of noise, a chart of where they gather, and the shadow they throw on the land. */
public final class Clouds {
	/** Lower and upper edge of the layer. */
	public static final float BASE = 208, TOP = 408;
	/** Everything about the clouds repeats after so many blocks. */
	public static final int PERIOD = 8192;
	private static final int NOISE = 128, CHART = 512;

	private static final Program SLICE = Program.screen("cloud_noise"), WEATHER = Program.screen("cloud_weather"), SHADOW = Program.screen("cloud_shadow");
	private static int noise, fbo, done;
	private static final Target weather = new Target(false, true, GL11.GL_RGBA8), shade = new Target(false, true, GL11.GL_RGBA8);
	private static int since;
	private static boolean painted;

	/** Does the mod draw the clouds of this world? */
	public static boolean on() {
		MinecraftClient mc = MinecraftClient.getInstance();
		return Pipeline.active() && Frame.place == Frame.Place.EARTH && OwConfig.get().graphics.clouds && mc.options.getCloudRenderModeValue() != CloudRenderMode.OFF;
	}

	/** Upper edge: thunderheads tower far above the other clouds. */
	public static float top() {
		return TOP + 300 * Frame.storm;
	}

	/** 0..1: from high above, the clouds of the globe take over. */
	public static float amount() {
		return on() && done >= NOISE ? 1 - SpaceView.globe() : 0;
	}

	public static Vec3d drift(ClientWorld w, float delta) {
		double t = (w.getTime() + (double) delta) * .055;
		return new Vec3d(t % PERIOD, 0, t * .31 % PERIOD);
	}

	public static void reload() {
		done = 0;
		painted = false;
	}

	/** Prepares what is missing, a little per frame, and moves the shadows along. */
	static void prepare() {
		if (!on()) return;
		if (noise == 0) {
			noise = GL11.glGenTextures();
			Gl.edit(GL12.GL_TEXTURE_3D, noise);
			GL12.glTexImage3D(GL12.GL_TEXTURE_3D, 0, GL11.GL_RGBA8, NOISE, NOISE, NOISE, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
			GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
			GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
			GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL12.GL_TEXTURE_MAX_LEVEL, 0);
			Gl.doneEditing();
			fbo = GL30.glGenFramebuffers();
			done = 0;
		}
		if (done < NOISE) {
			Gl.flat(false);
			if (done == 0) {
				weather.size(CHART, CHART);
				repeat(weather.color());
				shade.size(CHART, CHART);
				repeat(shade.color());
				weather.bind();
				if (WEATHER.use()) Gl.screen();
			}
			com.mojang.blaze3d.platform.GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, fbo);
			com.mojang.blaze3d.platform.GlStateManager._viewport(0, 0, NOISE, NOISE);
			if (SLICE.use()) for (int i = 0; i < 16 && done < NOISE; i++, done++) {
				GL30.glFramebufferTextureLayer(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, noise, 0, done);
				SLICE.set("Slice", (done + .5f) / NOISE);
				Gl.screen();
			}
			else done = NOISE;
			if (done >= NOISE) mips();
			Gl.restore();
			Gl.main();
			painted = false;
			return;
		}
		if (painted && since++ < 12) return;
		since = 0;
		painted = true;
		Gl.flat(false);
		shade.bind();
		if (SHADOW.use()) {
			textures(SHADOW);
			Gl.screen();
		}
		Gl.restore();
		Gl.main();
	}

	private static void mips() {
		Gl.edit(GL12.GL_TEXTURE_3D, noise);
		GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL12.GL_TEXTURE_MAX_LEVEL, 4);
		GL30.glGenerateMipmap(GL12.GL_TEXTURE_3D);
		GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR_MIPMAP_LINEAR);
		Gl.doneEditing();
	}

	private static void repeat(int texture) {
		Gl.edit(GL11.GL_TEXTURE_2D, texture);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL11.GL_REPEAT);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL11.GL_REPEAT);
		Gl.doneEditing();
	}

	static void textures(Program p) {
		p.texture("CloudNoise", GL12.GL_TEXTURE_3D, noise).texture("CloudWeather", weather.color());
	}

	static int shadow() {
		return shade.exists() ? shade.color() : 0;
	}

	/** Where the clouds take the sunlight away; black where they never do. */
	public static int shadows() {
		return amount() > 0 && shadow() != 0 ? shadow() : Materials.black();
	}

	private Clouds() {}
}
