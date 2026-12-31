package dev.orbitwright.harness;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.util.Identifier;

/** A signal-coloured skin (magenta body, blue second layer): every pixel of it on screen is skin that shows. */
public final class TestSkin {
	public static SkinTextures active;
	private static final Identifier ID = Identifier.of("harness", "skin");

	static void use(MinecraftClient mc, boolean slim) {
		NativeImage img = new NativeImage(64, 64, true);
		for (int x = 0; x < 64; x++) for (int y = 0; y < 64; y++) {
			boolean second = y < 16 ? x >= 32 : y >= 32 && y < 48 || y >= 48 && (x < 16 || x >= 48);
			img.setColor(x, y, second ? 0xFFFF0000 : 0xFFFF00FF);            // ABGR
		}
		mc.getTextureManager().registerTexture(ID, new NativeImageBackedTexture(img));
		active = new SkinTextures(ID, null, ID, ID, slim ? SkinTextures.Model.SLIM : SkinTextures.Model.WIDE, true);
	}

	/** Number of skin pixels in the current frame. */
	static int visible(MinecraftClient mc) {
		int n = 0;
		try (NativeImage img = ScreenshotRecorder.takeScreenshot(mc.getFramebuffer())) {
			for (int y = 0; y < img.getHeight(); y++) for (int x = 0; x < img.getWidth(); x++) {
				int c = img.getColor(x, y), r = c & 255, g = c >> 8 & 255, b = c >> 16 & 255;
				if (b > 45 && b > g * 2.6 && (r > b * .75 || r < b * .35)) n++;
			}
		}
		return n;
	}
}
