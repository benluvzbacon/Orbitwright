package dev.orbitwright.client.gfx;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.render.BufferRenderer;
import org.lwjgl.opengl.*;

/**
 * Drawing past the game's own renderer without confusing it: everything the game remembers about the state of the graphics card is
 * either changed through the game or put back by {@link #restore}.
 */
public final class Gl {
	/** The game keeps track of the first twelve texture units; the mod uses the ones above. */
	static final int UNITS = 16;
	private static final int[] targets = new int[16];
	private static int empty;

	static void used(int unit, int target) {
		targets[unit] = target;
	}

	/** After any number of own draws. */
	public static void restore() {
		for (int i = 0; i < targets.length; i++) if (targets[i] != 0) {
			GL13.glActiveTexture(GL13.GL_TEXTURE0 + UNITS + i);
			GL11.glBindTexture(targets[i], 0);
			targets[i] = 0;
		}
		GL13.glActiveTexture(GlStateManager._getActiveTexture());
		GL20.glUseProgram(0);
		BufferRenderer.reset();
		GlStateManager._glBindVertexArray(0);
		RenderSystem.enableCull();
		RenderSystem.enableDepthTest();
		RenderSystem.depthFunc(GL11.GL_LEQUAL);
		RenderSystem.depthMask(true);
		RenderSystem.colorMask(true, true, true, true);
		RenderSystem.disableBlend();
		RenderSystem.defaultBlendFunc();
	}

	/** Binds a texture to work on it (not to draw with it). */
	public static void edit(int target, int texture) {
		GL13.glActiveTexture(GL13.GL_TEXTURE0 + UNITS + 15);
		GL11.glBindTexture(target, texture);
		used(15, target);
	}

	public static void doneEditing() {
		GL11.glBindTexture(targets[15], 0);
		targets[15] = 0;
		GL13.glActiveTexture(GlStateManager._getActiveTexture());
	}

	/** The game leaves its own settings for reading pixels from memory behind. */
	public static void plainUnpacking() {
		GL15.glBindBuffer(GL21.GL_PIXEL_UNPACK_BUFFER, 0);
		GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
		GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
		GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);
		GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 1);
	}

	private static void bindEmpty() {
		if (empty == 0) empty = GL30.glGenVertexArrays();
		GlStateManager._glBindVertexArray(empty);
	}

	/** One triangle that covers the whole target. The program must be in use. */
	public static void screen() {
		bindEmpty();
		GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 3);
	}

	/** Settings for an effect that overwrites or blends over the whole target. */
	public static void flat(boolean blend) {
		RenderSystem.disableDepthTest();
		RenderSystem.depthMask(false);
		RenderSystem.disableCull();
		if (blend) RenderSystem.enableBlend();
		else RenderSystem.disableBlend();
	}

	/** Colours of the source are already multiplied with their opacity. */
	public static void over() {
		RenderSystem.enableBlend();
		RenderSystem.blendFuncSeparate(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ZERO, GL11.GL_ONE);
	}

	/** Draw into the picture of the game again. */
	public static void main() {
		Framebuffer f = MinecraftClient.getInstance().getFramebuffer();
		f.beginWrite(true);
	}

	private Gl() {}
}
