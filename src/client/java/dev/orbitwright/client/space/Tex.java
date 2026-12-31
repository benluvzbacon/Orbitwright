package dev.orbitwright.client.space;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.texture.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL30;

/** A smooth texture with all its smaller versions, made from pixels painted at run time. Render thread only. */
final class Tex {
	final int id;

	Tex(NativeImage pixels, boolean tiling) {
		id = TextureUtil.generateTextureId();
		int levels = 31 - Integer.numberOfLeadingZeros(pixels.getWidth());
		TextureUtil.prepareImage(id, levels, pixels.getWidth(), pixels.getHeight());
		pixels.upload(0, 0, 0, 0, 0, pixels.getWidth(), pixels.getHeight(), true, false, true, true);
		RenderSystem.bindTexture(id);
		GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
		int wrap = tiling ? GL11.GL_REPEAT : GL12.GL_CLAMP_TO_EDGE;
		GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, wrap);
		GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, wrap);
		GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR_MIPMAP_LINEAR);
		GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
	}

	void close() {
		TextureUtil.releaseTextureId(id);
	}
}
