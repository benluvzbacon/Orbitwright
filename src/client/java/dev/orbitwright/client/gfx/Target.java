package dev.orbitwright.client.gfx;

import com.mojang.blaze3d.platform.GlStateManager;
import dev.orbitwright.Orbitwright;
import org.lwjgl.opengl.*;

import java.nio.ByteBuffer;

/** A picture in the memory of the graphics card to draw into, with any number of colours and maybe a depth. */
public final class Target {
	private final int[] formats;
	private final boolean depth, linear;
	public int depthFormat = GL30.GL_DEPTH_COMPONENT32F;
	private int fbo;
	public final int[] color;
	public int depthTexture;
	public int width, height;

	public Target(boolean depth, boolean linear, int... formats) {
		this.depth = depth;
		this.linear = linear;
		this.formats = formats;
		color = new int[formats.length];
	}

	public int color() {
		return color[0];
	}

	public boolean exists() {
		return fbo != 0;
	}

	static int texture(int internal, int w, int h, int filter, int wrap) {
		int t = GL11.glGenTextures();
		Gl.edit(GL11.GL_TEXTURE_2D, t);
		boolean deep = internal == GL30.GL_DEPTH_COMPONENT32F || internal == GL14.GL_DEPTH_COMPONENT24 || internal == GL11.GL_DEPTH_COMPONENT;
		boolean whole = internal == GL30.GL_R8UI || internal == GL30.GL_R16I;
		GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, internal, w, h, 0, deep ? GL11.GL_DEPTH_COMPONENT : whole ? GL30.GL_RED_INTEGER : GL11.GL_RGBA, deep ? GL11.GL_FLOAT : GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, filter);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, filter);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, wrap);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, wrap);
		return t;
	}

	/** Makes it this large. @return true when it was made anew and holds nothing yet */
	public boolean size(int w, int h) {
		w = Math.max(1, w);
		h = Math.max(1, h);
		if (fbo != 0 && w == width && h == height) return false;
		close();
		width = w;
		height = h;
		fbo = GL30.glGenFramebuffers();
		GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, fbo);
		int[] use = new int[formats.length];
		for (int i = 0; i < formats.length; i++) {
			color[i] = texture(formats[i], w, h, linear ? GL11.GL_LINEAR : GL11.GL_NEAREST, GL12.GL_CLAMP_TO_EDGE);
			GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0 + i, GL11.GL_TEXTURE_2D, color[i], 0);
			use[i] = GL30.GL_COLOR_ATTACHMENT0 + i;
		}
		if (depth) {
			depthTexture = texture(depthFormat, w, h, GL11.GL_NEAREST, GL12.GL_CLAMP_TO_EDGE);
			GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT, GL11.GL_TEXTURE_2D, depthTexture, 0);
		}
		if (use.length == 0) {
			GL11.glDrawBuffer(GL11.GL_NONE);
			GL11.glReadBuffer(GL11.GL_NONE);
		} else GL20.glDrawBuffers(use);
		int state = GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER);
		if (state != GL30.GL_FRAMEBUFFER_COMPLETE) Orbitwright.LOGGER.error("Picture of {}x{} cannot be drawn into: {}", w, h, state);
		Gl.doneEditing();
		clear();
		return true;
	}

	/** Everything drawn from now on lands here. */
	public void bind() {
		GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, fbo);
		GlStateManager._viewport(0, 0, width, height);
	}

	public void clear() {
		GlStateManager._colorMask(true, true, true, true);
		GlStateManager._depthMask(true);
		GL11.glClearColor(0, 0, 0, 0);
		GL11.glClearDepth(1);
		GL11.glClear((formats.length > 0 ? GL11.GL_COLOR_BUFFER_BIT : 0) | (depth ? GL11.GL_DEPTH_BUFFER_BIT : 0));
	}

	/** Copies a part of the picture of the game. */
	public void copy(int from, int fromWidth, int fromHeight, int mask) {
		GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, from);
		GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, fbo);
		GL30.glBlitFramebuffer(0, 0, fromWidth, fromHeight, 0, 0, width, height, mask, GL11.GL_NEAREST);
		GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, 0);
	}

	public void close() {
		if (fbo == 0) return;
		for (int i = 0; i < color.length; i++) {
			GL11.glDeleteTextures(color[i]);
			color[i] = 0;
		}
		if (depthTexture != 0) GL11.glDeleteTextures(depthTexture);
		depthTexture = 0;
		GL30.glDeleteFramebuffers(fbo);
		fbo = 0;
	}
}
