package dev.orbitwright.client.space;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.orbitwright.moon.LunarTerrain;
import dev.orbitwright.space.Cosmos;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.gl.VertexBuffer;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.concurrent.CompletableFuture;

/**
 * The Moon beyond the render distance: grids around the pilot, each twice as coarse and twice as wide as the one before, made from the
 * same function as the blocks and bent around the globe. A grid is made anew on a worker thread when the pilot nears its edge.
 */
final class LunarLand {
	private static final int CELLS = 128, SNAP = 8;
	/** Height of the land that the face of the Moon belongs to. */
	static final float DATUM = 80;

	private static final class Level {
		final int cell, detail;
		int x, z;
		LunarTerrain of;
		VertexBuffer buffer;
		CompletableFuture<Built> job;

		Level(int cell, int detail) {
			this.cell = cell;
			this.detail = detail;
		}
	}

	private record Built(int x, int z, LunarTerrain of, BufferAllocator memory, BuiltBuffer data) { }

	private static final Level[] LEVELS = {new Level(2, 0), new Level(4, 0), new Level(8, 1), new Level(16, 1), new Level(32, 2), new Level(64, 2)};
	/** The grids before this one are only wanted from high up; near the ground the blocks cover them. */
	private static final int ALWAYS = 2;

	static boolean ready() {
		return Luna.land != null && first() <= ALWAYS;
	}

	/** The finest grid from which on all are there. */
	private static int first() {
		int i = LEVELS.length;
		while (i > 0 && LEVELS[i - 1].buffer != null && LEVELS[i - 1].of == Luna.land) i--;
		return i;
	}

	static void clear() {
		for (Level l : LEVELS) {
			if (l.buffer != null) l.buffer.close();
			l.buffer = null;
			l.of = null;
		}
	}

	/** Keeps the grids around this place. */
	static void follow(double x, double z, boolean close) {
		LunarTerrain land = Luna.land;
		if (land == null) return;
		for (Level l : LEVELS) {
			if (l.job != null && l.job.isDone()) {
				Built b = l.job.isCompletedExceptionally() ? null : l.job.join();
				l.job = null;
				if (b != null) {
					if (b.of == land) {
						if (l.buffer == null) l.buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
						l.buffer.bind();
						l.buffer.upload(b.data);
						VertexBuffer.unbind();
						l.x = b.x;
						l.z = b.z;
						l.of = b.of;
					} else b.data.close();
					b.memory.close();
				}
			}
			int grid = l.cell * SNAP, cx = MathHelper.floor(x / grid + .5) * grid, cz = MathHelper.floor(z / grid + .5) * grid;
			if (l.job != null || !close && l.cell < LEVELS[ALWAYS].cell || l.of == land && l.x == cx && l.z == cz) continue;
			l.job = CompletableFuture.supplyAsync(() -> build(land, l.cell, l.detail, cx, cz), Util.getMainWorkerExecutor());
		}
	}

	private static Built build(LunarTerrain land, int cell, int detail, int cx, int cz) {
		int n = CELLS + 1, half = CELLS / 2;
		float[] height = new float[n * n];
		int[] color = new int[n * n];
		for (int i = 0; i < n; i++) for (int k = 0; k < n; k++) {
			float x = cx + (i - half) * cell, z = cz + (k - half) * cell, h = land.height(x, z, detail), steep = Math.abs(land.height(x + cell * .5f, z, detail) - land.height(x - cell * .5f, z, detail)) / cell;
			height[i * n + k] = h - .3f;
			color[i * n + k] = 0xFF000000 | Luna.tone(land.shade(x, z, Math.max(3, cell * .5f), detail), land.mare(x, z), .765f - .10f * MathHelper.clamp(steep * 2 - 1, 0, 1));
		}
		BufferAllocator memory = new BufferAllocator(CELLS * CELLS * 4 * 16);
		BufferBuilder b = new BufferBuilder(memory, VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
		for (int i = 0; i < CELLS; i++) for (int k = 0; k < CELLS; k++) {
			int[] at = {i * n + k, i * n + k + 1, (i + 1) * n + k + 1, (i + 1) * n + k};
			for (int q : at) b.vertex((q / n - half) * cell, height[q], (q % n - half) * cell).color(color[q]);
		}
		return new Built(cx, cz, land, memory, b.end());
	}

	/**
	 * @param view   camera, applied to the axes of the Moon
	 * @param x      a column (in blocks of the Moon)
	 * @param eye    camera relative to the point of that column at height 0
	 * @param midX   middle of the face of the cube, relative to the column
	 * @param half   half the edge of that face
	 * @param alpha  how much of it is there yet
	 */
	static void draw(Matrix4f view, Matrix4f projection, double x, double z, Vector3f eye, float midX, float midZ, float half, float alpha) {
		if (!ready() || alpha <= 0) return;
		ShaderProgram p = SpaceShaders.lunar;
		// the depth of the game ends at the render distance; the land gets a range of its own and is wiped from it afterwards
		Matrix4f far = new Matrix4f(projection);
		float near = 1, end = 14_000;
		far.m22(-(end + near) / (end - near)).m32(-2 * end * near / (end - near));
		RenderSystem.enableDepthTest();
		RenderSystem.depthMask(true);
		if (alpha < 1) {
			RenderSystem.enableBlend();
			RenderSystem.defaultBlendFunc();
		} else RenderSystem.disableBlend();
		RenderSystem.enableCull();
		RenderSystem.setShaderTexture(0, SkyTextures.noise.id);
		RenderSystem.setShader(() -> p);
		int first = first();
		for (int i = first; i < LEVELS.length; i++) {
			Level l = LEVELS[i], in = i == first ? null : LEVELS[i - 1];
			p.getUniformOrDefault("Place").set((float) (l.x - x), (float) (l.z - z), midX, midZ);
			p.getUniformOrDefault("Eye").set(eye.x, eye.y, eye.z, half);
			p.getUniformOrDefault("Hole").set(in == null ? 0 : in.x - l.x, in == null ? 0 : in.z - l.z, in == null ? -1 : in.cell * (CELLS / 2 - 1), alpha);
			p.getUniformOrDefault("Origin").set((float) Math.floorMod(l.x, 4096), (float) Math.floorMod(l.z, 4096));
			l.buffer.bind();
			l.buffer.draw(view, far, p);
		}
		VertexBuffer.unbind();
		RenderSystem.clear(org.lwjgl.opengl.GL11.GL_DEPTH_BUFFER_BIT, net.minecraft.client.MinecraftClient.IS_SYSTEM_MAC);
	}


	private LunarLand() {}
}
