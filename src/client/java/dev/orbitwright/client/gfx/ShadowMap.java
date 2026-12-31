package dev.orbitwright.client.gfx;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.VertexSorter;
import dev.orbitwright.client.mixin.WorldRendererAccessor;
import dev.orbitwright.config.OwConfig;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.GlUniform;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.gl.VertexBuffer;
import net.minecraft.client.render.*;
import net.minecraft.client.render.chunk.ChunkBuilder;
import net.minecraft.client.render.chunk.ChunkRendererRegionBuilder;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** The world as the sun (or the moon) sees it. What the sun does not see lies in the shadow. */
public final class ShadowMap {
	/** Distance up to which there are shadows, and how deep the map looks. */
	public static float REACH = 112;
	public static final float DEPTH = 560;
	private static final Target MAP = new Target(true, false);
	private static final Matrix4f clip = new Matrix4f(), look = new Matrix4f(), lens = new Matrix4f();
	private static Vec3d center = Vec3d.ZERO;
	private static boolean ready, drawing;
	private static int wait;
	private static BufferAllocator memory;
	private static VertexConsumerProvider.Immediate buffers;
	private static final Map<RenderLayer, Boolean> CASTS = new IdentityHashMap<>();

	/** Swallows the vertices of everything that throws no shadow. */
	private static final VertexConsumer NOTHING = new VertexConsumer() {
		@Override public VertexConsumer vertex(float x, float y, float z) { return this; }
		@Override public VertexConsumer color(int red, int green, int blue, int alpha) { return this; }
		@Override public VertexConsumer texture(float u, float v) { return this; }
		@Override public VertexConsumer overlay(int u, int v) { return this; }
		@Override public VertexConsumer light(int u, int v) { return this; }
		@Override public VertexConsumer normal(float x, float y, float z) { return this; }
	};

	public static boolean ready() {
		return ready;
	}

	public static int size() {
		return MAP.width;
	}

	static int texture() {
		return MAP.depthTexture;
	}

	/** Is the map being drawn right now? */
	public static boolean drawing() {
		return drawing;
	}

	private static boolean casts(RenderLayer layer) {
		return CASTS.computeIfAbsent(layer, l -> {
			String s = l.toString();
			int from = s.indexOf('[') + 1, to = s.indexOf(':', from);
			String name = to < 0 ? s : s.substring(from, to);
			return switch (name) {
				case "solid", "cutout_mipped", "cutout", "entity_solid", "entity_cutout", "entity_cutout_no_cull", "entity_cutout_no_cull_z_offset", "entity_translucent", "entity_translucent_cull",
						"item_entity_translucent_cull", "entity_smooth_cutout", "armor_cutout_no_cull", "entity_decal", "entity_no_outline", "ow_metal" -> true;
				default -> false;
			};
		});
	}

	static void drop() {
		ready = false;
	}

	/** Brings the map up to date before the picture is drawn. */
	static void update(ClientWorld world, Camera camera, float delta) {
		int quality = OwConfig.get().graphics.shaders;
		Vec3d cam = camera.getPos();
		if (!OwConfig.get().graphics.shadows || Frame.shadows <= 0 || cam.y > 900 && Frame.place == Frame.Place.EARTH) {
			ready = false;
			return;
		}
		int size = quality >= 3 ? 3072 : quality == 2 ? 2048 : 1536;
		boolean fresh = MAP.size(size, size) || !ready;
		if (fresh || ++wait >= (quality >= 3 ? 1 : 2)) {
			wait = 0;
			draw(world, camera, delta, quality);
			ready = true;
		}
		Frame.shadow.set(clip).translate((float) (cam.x - center.x), (float) (cam.y - center.y), (float) (cam.z - center.z));
	}

	private static double step(double x) {
		return Math.floor(x / 2) * 2;
	}

	private static void draw(ClientWorld world, Camera camera, float delta, int quality) {
		MinecraftClient mc = MinecraftClient.getInstance();
		Vec3d cam = camera.getPos();
		REACH = quality >= 3 ? 144 : quality == 2 ? 112 : 80;
		center = new Vec3d(step(cam.x), step(cam.y), step(cam.z));               // moves in steps, so that edges do not crawl
		Vector3f l = Frame.light, up = Math.abs(l.z) > .9f ? new Vector3f(0, 1, 0) : new Vector3f(0, 0, 1);
		lens.setOrtho(-REACH, REACH, -REACH, REACH, 0, DEPTH);
		look.setLookAt(l.x * DEPTH / 2, l.y * DEPTH / 2, l.z * DEPTH / 2, 0, 0, 0, up.x, up.y, up.z);
		clip.set(lens).mul(look);

		MAP.bind();
		MAP.clear();
		drawing = true;
		Matrix4fStack stack = RenderSystem.getModelViewStack();
		RenderSystem.backupProjectionMatrix();
		RenderSystem.setProjectionMatrix(lens, VertexSorter.BY_DISTANCE);
		stack.pushMatrix();
		stack.identity().mul(look);
		RenderSystem.applyModelViewMatrix();
		try {
			terrain(mc, world, cam);
			things(mc, world, camera, delta, quality);
		} finally {
			drawing = false;
			stack.popMatrix();
			RenderSystem.applyModelViewMatrix();
			RenderSystem.restoreProjectionMatrix();
			Gl.restore();
			Gl.main();
		}
	}

	private static final List<ChunkBuilder.BuiltChunk> SECTIONS = new ArrayList<>();

	private static void terrain(MinecraftClient mc, ClientWorld world, Vec3d cam) {
		WorldRendererAccessor renderer = (WorldRendererAccessor) mc.worldRenderer;
		BuiltChunkStorage storage = renderer.orbitwright$chunks();
		if (storage == null || storage.chunks.length == 0) return;
		int tall = world.countVerticalSections(), side = (int) Math.round(Math.sqrt(storage.chunks.length / (double) tall)), bottom = world.getBottomSectionCoord();
		int cx = MathHelper.floor(center.x) >> 4, cz = MathHelper.floor(center.z) >> 4, r = Math.min((side - 1) / 2, MathHelper.ceil(REACH / 16) + 2);
		SECTIONS.clear();
		int build = 3;
		ChunkRendererRegionBuilder regions = null;
		Vector3f at = new Vector3f();
		float wide = 14.5f / REACH;
		for (int z = cz - r; z <= cz + r; z++) for (int x = cx - r; x <= cx + r; x++) {
			// nothing below the lowest open ground of a column can be reached by the light
			if (!world.getChunkManager().isChunkLoaded(x, z)) continue;
			int bx = x << 4, bz = z << 4, low = Integer.MAX_VALUE;
			for (int i = 0; i < 5; i++) low = Math.min(low, world.getTopY(Heightmap.Type.WORLD_SURFACE, bx + (i == 0 ? 8 : (i & 1) * 15), bz + (i == 0 ? 8 : (i >> 1 & 1) * 15)));
			int from = Math.max(0, (low - 14 >> 4) - bottom);
			for (int y = from; y < tall; y++) {
				int by = (y + bottom) << 4;
				clip.transformPosition(at.set((float) (bx + 8 - center.x), (float) (by + 8 - center.y), (float) (bz + 8 - center.z)));
				if (Math.abs(at.x) > 1 + wide || Math.abs(at.y) > 1 + wide || Math.abs(at.z) > 1) continue;
				ChunkBuilder.BuiltChunk c = storage.chunks[(Math.floorMod(z, side) * tall + y) * side + Math.floorMod(x, side)];
				if (c.getOrigin().getX() != bx || c.getOrigin().getZ() != bz) continue;
				if (c.getData() == ChunkBuilder.ChunkData.EMPTY) {                   // behind the camera nothing has been built yet
					if (build > 0 && c.needsRebuild() && c.shouldBuild() && world.getLightingProvider().isLightingEnabled(ChunkSectionPos.from(c.getOrigin()))) {
						if (regions == null) regions = new ChunkRendererRegionBuilder();
						c.scheduleRebuild(renderer.orbitwright$builder(), regions);
						c.cancelRebuild();
						build--;
					}
					continue;
				}
				SECTIONS.add(c);
			}
		}
		for (RenderLayer layer : new RenderLayer[]{RenderLayer.getSolid(), RenderLayer.getCutoutMipped(), RenderLayer.getCutout()}) {
			layer.startDrawing();
			ShaderProgram p = RenderSystem.getShader();
			if (p == null) {
				layer.endDrawing();
				continue;
			}
			p.initializeUniforms(VertexFormat.DrawMode.QUADS, look, lens, mc.getWindow());
			p.bind();
			GlUniform offset = p.chunkOffset;
			for (ChunkBuilder.BuiltChunk c : SECTIONS) if (!c.getData().isEmpty(layer)) {
				BlockPos o = c.getOrigin();
				if (offset != null) {
					offset.set((float) (o.getX() - center.x), (float) (o.getY() - center.y), (float) (o.getZ() - center.z));
					offset.upload();
				}
				VertexBuffer b = c.getBuffer(layer);
				b.bind();
				b.draw();
			}
			if (offset != null) offset.set(0f, 0f, 0f);
			p.unbind();
			VertexBuffer.unbind();
			layer.endDrawing();
		}
	}

	/** Creatures, players and machines close by. */
	private static void things(MinecraftClient mc, ClientWorld world, Camera camera, float delta, int quality) {
		if (memory == null) {
			memory = new BufferAllocator(1 << 20);
			buffers = VertexConsumerProvider.immediate(memory);
		}
		VertexConsumerProvider casters = layer -> casts(layer) ? buffers.getBuffer(layer) : NOTHING;
		EntityRenderDispatcher dispatcher = mc.getEntityRenderDispatcher();
		dispatcher.configure(world, camera, mc.targetedEntity);
		dispatcher.setRenderShadows(false);
		MatrixStack matrices = new MatrixStack();
		Vec3d cam = camera.getPos();
		double far = quality >= 3 ? 64 : quality == 2 ? 44 : 28;
		int left = quality >= 3 ? 90 : 48;
		for (Entity e : world.getEntities()) {
			if (e.squaredDistanceTo(cam) > far * far || e.isInvisible() || e.isSpectator()) continue;
			if (left-- <= 0) break;
			float d = mc.getRenderTickCounter().getTickDelta(!world.getTickManager().shouldSkipTick(e));
			double x = MathHelper.lerp((double) d, e.lastRenderX, e.getX()), y = MathHelper.lerp((double) d, e.lastRenderY, e.getY()), z = MathHelper.lerp((double) d, e.lastRenderZ, e.getZ());
			dispatcher.render(e, x - center.x, y - center.y, z - center.z, MathHelper.lerp(d, e.prevYaw, e.getYaw()), d, matrices, casters, 0xF000F0);
		}
		buffers.draw();
		mc.getBlockEntityRenderDispatcher().configure(world, camera, mc.crosshairTarget);
		double near = Math.min(far, 32);
		for (ChunkBuilder.BuiltChunk c : SECTIONS) for (BlockEntity b : c.getData().getBlockEntities()) block(mc, b, cam, near, delta, matrices, casters);
		var tall = ((WorldRendererAccessor) mc.worldRenderer).orbitwright$tall();
		synchronized (tall) {                                                // the threads that build chunks add to it at any time
			for (BlockEntity b : tall) block(mc, b, cam, near, delta, matrices, casters);
		}
		buffers.draw();
	}

	private static void block(MinecraftClient mc, BlockEntity b, Vec3d cam, double near, float delta, MatrixStack matrices, VertexConsumerProvider casters) {
		BlockPos at = b.getPos();
		if (at.getSquaredDistance(cam) > near * near) return;
		matrices.push();
		matrices.translate(at.getX() - center.x, at.getY() - center.y, at.getZ() - center.z);
		mc.getBlockEntityRenderDispatcher().render(b, delta, matrices, casters);
		matrices.pop();
	}

	private ShadowMap() {}
}
