package dev.orbitwright.client.screen;

import dev.orbitwright.client.mesh.MeshRenderer;
import dev.orbitwright.client.suit.SuitRig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.DiffuseLighting;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;

/** Vector drawing for screens and HUD: anti-aliased lines, arcs, cut-corner panels, segmented bars. */
public final class Ui {
	public static final int CYAN = 0xFF5FD8FF, PALE = 0xFFCFF4FF, DIM = 0xFF5B8FA8, GOLD = 0xFFFFC860, GREEN = 0xFF6BFF9C, RED = 0xFFFF6A55, INK = 0xE6060D16;

	public static int alpha(int rgb, float a) {
		return (int) (MathHelper.clamp(a, 0, 1) * 255) << 24 | rgb & 0xFFFFFF;
	}

	/** Multiplies the alpha a colour already has. */
	public static int fade(int argb, float k) {
		return (int) ((argb >>> 24) * MathHelper.clamp(k, 0, 1)) << 24 | argb & 0xFFFFFF;
	}

	public static int mix(int a, int b, float t) {
		int r = (int) MathHelper.lerp(t, a >> 16 & 255, b >> 16 & 255), g = (int) MathHelper.lerp(t, a >> 8 & 255, b >> 8 & 255), l = (int) MathHelper.lerp(t, a & 255, b & 255), h = (int) MathHelper.lerp(t, a >>> 24, b >>> 24);
		return h << 24 | r << 16 | g << 8 | l;
	}

	/** While set, everything is drawn as a soft dark shadow (keeps the helmet display readable against a bright sky). */
	public static boolean ink;

	private static int ink(int c) {
		return ink ? (int) ((c >>> 24) * .42f) << 24 : c;
	}

	/** Corners in either order; the face that points away is culled. */
	public static void quad(DrawContext ctx, float x0, float y0, int c0, float x1, float y1, int c1, float x2, float y2, int c2, float x3, float y3, int c3) {
		VertexConsumer out = ctx.getVertexConsumers().getBuffer(RenderLayer.getGui());
		if (ink) {
			c0 = ink(c0);
			c1 = ink(c1);
			c2 = ink(c2);
			c3 = ink(c3);
		}
		Matrix4f m = ctx.getMatrices().peek().getPositionMatrix();
		float area = (x1 - x0) * (y2 - y0) - (x2 - x0) * (y1 - y0) + (x2 - x0) * (y3 - y0) - (x3 - x0) * (y2 - y0);
		if (area < 0) {
			out.vertex(m, x0, y0, 0).color(c0);
			out.vertex(m, x1, y1, 0).color(c1);
			out.vertex(m, x2, y2, 0).color(c2);
			out.vertex(m, x3, y3, 0).color(c3);
		} else {
			out.vertex(m, x3, y3, 0).color(c3);
			out.vertex(m, x2, y2, 0).color(c2);
			out.vertex(m, x1, y1, 0).color(c1);
			out.vertex(m, x0, y0, 0).color(c0);
		}
	}

	public static void rect(DrawContext ctx, float x, float y, float w, float h, int c) {
		quad(ctx, x, y, c, x, y + h, c, x + w, y + h, c, x + w, y, c);
	}

	public static void gradient(DrawContext ctx, float x, float y, float w, float h, int left, int right) {
		quad(ctx, x, y, left, x, y + h, left, x + w, y + h, right, x + w, y, right);
	}

	public static void line(DrawContext ctx, float x0, float y0, float x1, float y1, float width, int c) {
		float dx = x1 - x0, dy = y1 - y0, l = MathHelper.sqrt(dx * dx + dy * dy);
		if (l < 1e-3f) return;
		float nx = -dy / l, ny = dx / l, a = width / 2, b = a + .5f;
		int z = c & 0xFFFFFF;
		quad(ctx, x0 - nx * a, y0 - ny * a, c, x0 + nx * a, y0 + ny * a, c, x1 + nx * a, y1 + ny * a, c, x1 - nx * a, y1 - ny * a, c);
		quad(ctx, x0 + nx * a, y0 + ny * a, c, x0 + nx * b, y0 + ny * b, z, x1 + nx * b, y1 + ny * b, z, x1 + nx * a, y1 + ny * a, c);
		quad(ctx, x0 - nx * a, y0 - ny * a, c, x0 - nx * b, y0 - ny * b, z, x1 - nx * b, y1 - ny * b, z, x1 - nx * a, y1 - ny * a, c);
	}

	/** Angles in degrees, 0 = up, clockwise. */
	public static void arc(DrawContext ctx, float cx, float cy, float r, float width, float from, float to, int c) {
		if (to - from < .2f) return;
		int n = Math.max(1, (int) Math.ceil((to - from) * Math.max(8, r) / 260));
		float a = r - width / 2, b = r + width / 2;
		int z = c & 0xFFFFFF;
		for (int i = 0; i < n; i++) {
			float t0 = (from + (to - from) * i / n) * MathHelper.RADIANS_PER_DEGREE, t1 = (from + (to - from) * (i + 1) / n) * MathHelper.RADIANS_PER_DEGREE;
			float x0 = MathHelper.sin(t0), y0 = -MathHelper.cos(t0), x1 = MathHelper.sin(t1), y1 = -MathHelper.cos(t1);
			ring(ctx, cx, cy, x0, y0, x1, y1, a, b, c, c);
			ring(ctx, cx, cy, x0, y0, x1, y1, b, b + .6f, c, z);
			ring(ctx, cx, cy, x0, y0, x1, y1, a - .6f, a, z, c);
		}
	}

	private static void ring(DrawContext ctx, float cx, float cy, float x0, float y0, float x1, float y1, float a, float b, int ca, int cb) {
		quad(ctx, cx + x0 * a, cy + y0 * a, ca, cx + x0 * b, cy + y0 * b, cb, cx + x1 * b, cy + y1 * b, cb, cx + x1 * a, cy + y1 * a, ca);
	}

	/** Dark plate with two cut corners and a glowing edge. */
	public static void panel(DrawContext ctx, float x, float y, float w, float h, float cut, int fill, int edge) {
		quad(ctx, x + cut, y, fill, x, y + cut, fill, x, y + h, fill, x + cut, y + h, fill);
		rect(ctx, x + cut, y, w - 2 * cut, h, fill);
		quad(ctx, x + w - cut, y, fill, x + w - cut, y + h, fill, x + w, y + h - cut, fill, x + w, y, fill);
		line(ctx, x + cut, y, x + w, y, .6f, edge);
		line(ctx, x + w, y, x + w, y + h - cut, .6f, edge);
		line(ctx, x + w, y + h - cut, x + w - cut, y + h, .6f, edge);
		line(ctx, x + w - cut, y + h, x, y + h, .6f, edge);
		line(ctx, x, y + h, x, y + cut, .6f, edge);
		line(ctx, x, y + cut, x + cut, y, .6f, edge);
	}

	public static void slot(DrawContext ctx, float x, float y, boolean accent) {
		int e = accent ? 0xC05FD8FF : 0x60467C98;
		rect(ctx, x, y, 16, 16, accent ? 0x60103A52 : 0x50102838);
		line(ctx, x - 1, y - 1, x + 5, y - 1, .5f, e);
		line(ctx, x - 1, y - 1, x - 1, y + 5, .5f, e);
		line(ctx, x + 17, y + 17, x + 11, y + 17, .5f, e);
		line(ctx, x + 17, y + 17, x + 17, y + 11, .5f, e);
		rect(ctx, x - 1, y + 16.5f, 18, .5f, 0x30467C98);
	}

	public static void bar(DrawContext ctx, float x, float y, float w, float h, float value, int segments, int c) {
		float sw = w / segments;
		for (int i = 0; i < segments; i++) {
			float on = MathHelper.clamp(value * segments - i, 0, 1);
			rect(ctx, x + i * sw, y, sw - 1, h, 0x30406878);
			if (on > 0) gradient(ctx, x + i * sw, y, (sw - 1) * on, h, fade(c, .75f), c);
		}
	}

	public static void text(DrawContext ctx, Text t, float x, float y, int c, float scale) {
		text(ctx, t.asOrderedText(), x, y, c, scale);
	}

	private static void text(DrawContext ctx, OrderedText t, float x, float y, int c, float scale) {
		c = ink(c);
		if ((c >>> 24) < 8) return;
		MatrixStack m = ctx.getMatrices();
		m.push();
		m.translate(x, y, 0);
		m.scale(scale, scale, 1);
		ctx.drawText(font(), t, 0, 0, c, false);
		m.pop();
	}

	public static void text(DrawContext ctx, String t, float x, float y, int c, float scale) {
		text(ctx, Text.literal(t), x, y, c, scale);
	}

	public static void centred(DrawContext ctx, Text t, float x, float y, int c, float scale) {
		text(ctx, t, x - font().getWidth(t) * scale / 2, y, c, scale);
	}

	public static void centred(DrawContext ctx, String t, float x, float y, int c, float scale) {
		centred(ctx, Text.literal(t), x, y, c, scale);
	}

	public static void right(DrawContext ctx, Text t, float x, float y, int c, float scale) {
		text(ctx, t, x - font().getWidth(t) * scale, y, c, scale);
	}

	/** Text that shrinks instead of leaving its box. */
	public static void fit(DrawContext ctx, Text t, float x, float y, float width, int c, float scale) {
		float w = font().getWidth(t) * scale;
		text(ctx, t, x, y, c, w > width ? scale * width / w : scale);
	}

	/** Wrapped text; returns the y below it. */
	public static float wrap(DrawContext ctx, Text t, float x, float y, float width, int c, float scale) {
		for (OrderedText o : font().wrapLines(t, (int) (width / scale))) {
			text(ctx, o, x, y, c, scale);
			y += 10 * scale;
		}
		return y;
	}

	public static TextRenderer font() {
		return MinecraftClient.getInstance().textRenderer;
	}

	public static String number(long v) {
		return v >= 10_000_000 ? String.format("%.1fM", v / 1e6) : v >= 1_000_000 ? String.format("%.2fM", v / 1e6) : v >= 10_000 ? String.format("%.0fk", v / 1e3) : v >= 1000 ? String.format("%.1fk", v / 1e3) : String.valueOf(v);
	}

	/** Prepares a biped-space model whose feet stand at (x, y); size = pixels per block. */
	public static void model(DrawContext ctx, SuitRig rig, SuitRig ghost, float x, float y, float size, float yaw, float strength, int rgb) {
		ctx.draw();
		MatrixStack m = ctx.getMatrices();
		m.push();
		m.translate(x, y, 120);
		m.scale(size, size, -size);
		m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(6));
		m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(yaw));
		m.translate(0, -1.501f, 0);
		DiffuseLighting.method_34742();
		if (rig != null) rig.draw(m, ctx.getVertexConsumers(), MeshRenderer.FULL_BRIGHT, OverlayTexture.DEFAULT_UV, MeshRenderer.View.GUI);
		if (ghost != null) ghost.hologram(m, ctx.getVertexConsumers(), rgb, strength, MeshRenderer.View.GUI);
		ctx.draw();
		DiffuseLighting.enableGuiDepthLighting();
		m.pop();
	}
}
