package dev.orbitwright.client.horizon;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.orbitwright.client.gfx.Frame;
import dev.orbitwright.client.gfx.Gl;
import dev.orbitwright.client.gfx.Program;
import dev.orbitwright.client.gfx.Target;
import dev.orbitwright.client.space.SpaceRenderer;
import dev.orbitwright.horizon.LandTile;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;
import org.joml.FrustumIntersection;
import org.joml.Matrix4f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.*;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.nio.ShortBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The distant land on the graphics card: one layer of a texture per level, wrapped around like a carpet that is rolled along with
 * the camera. Blocks are made from it in the vertex shader, so nothing has to be built when the camera moves.
 */
public final class Grid {
	private static final int LEVELS = LandTile.LEVELS, SIZE = LandTile.SIZE, WINDOW = LandTile.WINDOW, TEXELS = SIZE * WINDOW, PATCH = 32, BATCH = 128, MASK = 128, CALM = 8;
	/** From this level on the land is a smooth net instead of steps. */
	private static final int SMOOTH = 2;
	/** Squares of a level are used up to so many of their own widths away. */
	private static final double RANGE = 3.35;

	private static final Program LAND = new Program("land", "land"), OPEN_WATER = new Program("land", "land", "CALM"), SLOPES = new Program("land", "land", "SMOOTH"), SHADE = Program.screen("land_shade"), COMPOSE = Program.screen("land_compose");
	/** Colour and depth of the distant land in this frame; the clouds and the water look at it, too. */
	public static final Target PICTURE = new Target(true, false, GL30.GL_RGBA16F);

	private final Horizon.Made[][] tiles = new Horizon.Made[LEVELS][WINDOW * WINDOW];
	private int heights, colors, shade, mask, indices, few, slopes, shadeBuffer;
	/** Levels whose light has to be worked out again, one bit each; and whose turn it is otherwise. */
	private int dim, turn;
	private int levels;
	private Vec3d cam = Vec3d.ZERO;
	private boolean settled, stale = true;
	/** First square of the window of each level when it was swept last. */
	private final int[][] left = new int[LEVELS][];
	private float presence;
	private long clock;
	private final byte[] covered = new byte[MASK * MASK];
	private boolean uncovered = true;
	private int row;
	/** Is this frame's picture there to look at? */
	private boolean drawn;
	public int patches;
	/** For the test that measures the speed: milliseconds the graphics card needs for the land, averaged. */
	public static boolean timing;
	public static float spent;
	private int query;
	private boolean asked;

	private static int span(int level) {
		return LandTile.cell(level) * SIZE;
	}

	private int origin(int level, double at) {
		return MathHelper.floor(at / span(level) + .5) - WINDOW / 2;
	}

	private static int slot(int x, int z) {
		return Math.floorMod(z, WINDOW) * WINDOW + Math.floorMod(x, WINDOW);
	}

	@org.jetbrains.annotations.Nullable
	private Horizon.Made tile(int level, int x, int z) {
		Horizon.Made m = tiles[level][slot(x, z)];
		return m != null && m.x == x && m.z == z ? m : null;
	}

	/** The highest land known within some 20 blocks, or {@link Integer#MAX_VALUE} where nothing is known. */
	int top(double x, double z) {
		for (int l = 0; l < levels; l++) {
			int cell = LandTile.cell(l), reach = Math.max(1, 20 / cell), cx = MathHelper.floor(x / cell), cz = MathHelper.floor(z / cell), top = Integer.MIN_VALUE;
			boolean known = true;
			for (int k = -reach; k <= reach && known; k++) for (int i = -reach; i <= reach && known; i++) {
				Horizon.Made m = tile(l, Math.floorDiv(cx + i, SIZE), Math.floorDiv(cz + k, SIZE));
				short h = m == null ? Horizon.NOTHING : m.height[Math.floorMod(cz + k, SIZE) * SIZE + Math.floorMod(cx + i, SIZE)];
				if (h == Horizon.NOTHING) known = false;
				else top = Math.max(top, h);
			}
			if (known) return top;
		}
		return Integer.MAX_VALUE;
	}

	/** Writes "nothing known" over squares of the texture, so that no other place looks there for its neighbours. */
	private void wipe(int level, int slot, int squares) {
		SHORTS.clear();
		while (SHORTS.hasRemaining()) SHORTS.put(Horizon.NOTHING);
		SHORTS.flip();
		Gl.plainUnpacking();
		Gl.edit(GL30.GL_TEXTURE_2D_ARRAY, heights);
		for (int s = slot; s < slot + squares; s++) GL12.glTexSubImage3D(GL30.GL_TEXTURE_2D_ARRAY, 0, s % WINDOW * SIZE, s / WINDOW * SIZE, level, SIZE, SIZE, 1, GL30.GL_RED_INTEGER, GL11.GL_SHORT, SHORTS);
		Gl.doneEditing();
	}

	/** Forgets what the camera has left behind. */
	private void sweep() {
		if (heights == 0) return;
		if (stale) for (int l = 0; l < LEVELS; l++) wipe(l, 0, WINDOW * WINDOW);
		stale = false;
		for (int l = 0; l < levels; l++) {
			int ox = origin(l, cam.x), oz = origin(l, cam.z);
			if (left[l] != null && left[l][0] == ox && left[l][1] == oz) continue;
			left[l] = new int[]{ox, oz};
			for (int s = 0; s < WINDOW * WINDOW; s++) {
				Horizon.Made m = tiles[l][s];
				if (m == null || m.x >= ox && m.z >= oz && m.x < ox + WINDOW && m.z < oz + WINDOW) continue;
				tiles[l][s] = null;
				wipe(l, s, 1);
				dim |= 1 << l;
			}
		}
	}

	void clear() {
		stale = true;
		for (Horizon.Made[] l : tiles) Arrays.fill(l, null);
		Arrays.fill(covered, (byte) 0);
		uncovered = true;
		settled = false;
		presence = 0;
		drawn = false;
	}

	void follow(Vec3d cam, int levels) {
		this.cam = cam;
		this.levels = levels;
		long now = System.nanoTime();
		float step = Math.min(.1f, (now - clock) / 1e9f);
		clock = now;
		if (!settled) settled = missing(levels - 1).isEmpty() && (levels < 2 || missing(levels - 2).size() < 12);
		presence = settled ? Math.min(1, presence + step / 1.4f) : 0;
		sweep();
	}

	boolean ready() {
		return presence > 0;
	}

	/** 0..1: has it been there long enough to be shown? */
	public float presence() {
		return presence * presence * (3 - 2 * presence);
	}

	/** How far the land reaches, in blocks. */
	public float range() {
		return (float) (span(Math.max(0, levels - 1)) * RANGE);
	}

	float complete() {
		int all = 0, have = 0;
		for (int l = 0; l < levels; l++) {
			int ox = origin(l, cam.x), oz = origin(l, cam.z);
			for (int k = 0; k < WINDOW; k++) for (int i = 0; i < WINDOW; i++) if (distance(l, ox + i, oz + k) < RANGE * span(l)) {
				all++;
				if (tile(l, ox + i, oz + k) != null) have++;
			}
		}
		return all == 0 ? 0 : have / (float) all;
	}

	/** From the camera to the middle of a square. */
	private double distance(int level, int x, int z) {
		double s = span(level), dx = (x + .5) * s - cam.x, dz = (z + .5) * s - cam.z;
		return Math.sqrt(dx * dx + dz * dz);
	}

	/** Squares of this level that should be there and are not, near ones first. */
	List<long[]> missing(int level) {
		List<long[]> out = new ArrayList<>();
		if (level < 0) return out;
		int ox = origin(level, cam.x), oz = origin(level, cam.z);
		for (int k = 0; k < WINDOW; k++) for (int i = 0; i < WINDOW; i++) {
			int x = ox + i, z = oz + k;
			double d = distance(level, x, z);
			if (d < RANGE * span(level) && tile(level, x, z) == null) out.add(new long[]{x, z, (long) d});
		}
		out.sort(java.util.Comparator.comparingLong(a -> a[2]));
		return out;
	}

	// ------------------------------------------------------------------ to the graphics card

	private void create() {
		heights = GL11.glGenTextures();
		colors = GL11.glGenTextures();
		shade = GL11.glGenTextures();
		mask = GL11.glGenTextures();
		for (int t : new int[]{heights, colors, shade}) {
			Gl.edit(GL30.GL_TEXTURE_2D_ARRAY, t);
			if (t == heights) GL12.glTexImage3D(GL30.GL_TEXTURE_2D_ARRAY, 0, GL30.GL_R16I, TEXELS, TEXELS, LEVELS, 0, GL30.GL_RED_INTEGER, GL11.GL_SHORT, (ByteBuffer) null);
			else GL12.glTexImage3D(GL30.GL_TEXTURE_2D_ARRAY, 0, GL11.GL_RGBA8, TEXELS, TEXELS, LEVELS, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
			GL11.glTexParameteri(GL30.GL_TEXTURE_2D_ARRAY, GL11.GL_TEXTURE_MIN_FILTER, t == shade ? GL11.GL_LINEAR : GL11.GL_NEAREST);
			GL11.glTexParameteri(GL30.GL_TEXTURE_2D_ARRAY, GL11.GL_TEXTURE_MAG_FILTER, t == shade ? GL11.GL_LINEAR : GL11.GL_NEAREST);
			GL11.glTexParameteri(GL30.GL_TEXTURE_2D_ARRAY, GL12.GL_TEXTURE_MAX_LEVEL, 0);
			GL11.glBindTexture(GL30.GL_TEXTURE_2D_ARRAY, 0);
		}
		Gl.edit(GL11.GL_TEXTURE_2D, mask);
		GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_R8, MASK, MASK, 0, GL11.GL_RED, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 0);
		Gl.doneEditing();
		// every cell: top, one side along x, one along z; four corners each
		indices = quads(PATCH * PATCH * 3);
		few = quads(CALM * CALM);
		slopes = net();
		shadeBuffer = GL30.glGenFramebuffers();
	}

	private static final int NET = PATCH * (PATCH + 4) * 6;

	/** 33 × 33 points, and once more those along the four edges for the hem. */
	private static int net() {
		IntBuffer b = BufferUtils.createIntBuffer(NET);
		int w = PATCH + 1;
		for (int k = 0; k < PATCH; k++) for (int i = 0; i < PATCH; i++) for (int c : new int[]{0, 1, w + 1, w + 1, w, 0}) b.put(k * w + i + c);
		for (int s = 0; s < 4; s++) for (int i = 0; i < PATCH; i++) {
			int step = s < 2 ? 1 : w, edge = (s == 1 ? PATCH * w : s == 3 ? PATCH : 0) + i * step, hem = w * w + s * w + i;
			for (int c : new int[]{edge, edge + step, hem + 1, hem + 1, hem, edge}) b.put(c);
		}
		return indices(b);
	}

	private static int quads(int n) {
		IntBuffer b = BufferUtils.createIntBuffer(n * 6);
		for (int q = 0; q < n; q++) for (int c : new int[]{0, 1, 2, 2, 3, 0}) b.put(q * 4 + c);
		return indices(b);
	}

	private static int indices(IntBuffer b) {
		int of = GL30.glGenVertexArrays();
		GL30.glBindVertexArray(of);
		int buffer = GL15.glGenBuffers();
		GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, buffer);
		GL15.glBufferData(GL15.GL_ELEMENT_ARRAY_BUFFER, b.flip(), GL15.GL_STATIC_DRAW);
		GL30.glBindVertexArray(0);
		return of;
	}

	private static final ShortBuffer SHORTS = BufferUtils.createShortBuffer(SIZE * SIZE);
	private static final ByteBuffer BYTES = BufferUtils.createByteBuffer(SIZE * SIZE * 4), COVER = BufferUtils.createByteBuffer(MASK * MASK);

	void put(Horizon.Made m) {
		if (m.level >= levels) return;
		int ox = origin(m.level, cam.x), oz = origin(m.level, cam.z);
		if (m.x < ox || m.z < oz || m.x >= ox + WINDOW || m.z >= oz + WINDOW) return;             // passed by meanwhile
		if (heights == 0) create();
		if (stale) sweep();
		int px = Math.floorMod(m.x, WINDOW) * SIZE, pz = Math.floorMod(m.z, WINDOW) * SIZE;
		Gl.plainUnpacking();
		Gl.edit(GL30.GL_TEXTURE_2D_ARRAY, heights);
		GL12.glTexSubImage3D(GL30.GL_TEXTURE_2D_ARRAY, 0, px, pz, m.level, SIZE, SIZE, 1, GL30.GL_RED_INTEGER, GL11.GL_SHORT, SHORTS.clear().put(m.height).flip());
		BYTES.clear();
		for (int c : m.color) BYTES.put((byte) (c >> 16)).put((byte) (c >> 8)).put((byte) c).put((byte) (c >> 24));
		Gl.edit(GL30.GL_TEXTURE_2D_ARRAY, colors);
		GL12.glTexSubImage3D(GL30.GL_TEXTURE_2D_ARRAY, 0, px, pz, m.level, SIZE, SIZE, 1, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, BYTES.flip());
		Gl.doneEditing();
		Horizon.Made before = tile(m.level, m.x, m.z);
		m.since = before == null ? System.nanoTime() : before.since;
		tiles[m.level][slot(m.x, m.z)] = m;
		dim |= 1 << m.level;
	}

	/** Notes which columns of real chunks the game draws itself; there the distant land leaves a gap. */
	void mask(MinecraftClient mc, ClientWorld world, Vec3d cam) {
		if (heights == 0) create();
		int cx = MathHelper.floor(cam.x) >> 4, cz = MathHelper.floor(cam.z) >> 4, sections = mc.options.getClampedViewDistance(), camY = MathHelper.floor(cam.y) >> 4;
		boolean none = SpaceRenderer.skips(RenderLayer.getSolid());
		BlockPos.Mutable pos = new BlockPos.Mutable();
		for (int part = 0; part < MASK / 2; part++) {                            // half of it per frame
			int k = row = (row + 1) % MASK;
			if (Math.abs(Math.floorMod(k - cz + MASK / 2, MASK) - MASK / 2) > sections + 1) {      // no chunks there at all
				for (int i = k * MASK; i < (k + 1) * MASK; i++) if (covered[i] != 0) {
					covered[i] = 0;
					uncovered = true;
				}
				continue;
			}
			for (int i = 0; i < MASK; i++) {
				int x = cx + Math.floorMod(i - cx + MASK / 2, MASK) - MASK / 2, z = cz + Math.floorMod(k - cz + MASK / 2, MASK) - MASK / 2, at = k * MASK + i;
				boolean in = false;
				if (!none && net.minecraft.server.network.ChunkFilter.isWithinDistanceExcludingEdge(cx, cz, sections, x, z) && world.getChunkManager().getChunk(x, z, ChunkStatus.FULL, false) instanceof WorldChunk c) {
					int y = Math.max(world.getBottomY(), c.sampleHeightmap(Heightmap.Type.MOTION_BLOCKING, 8, 8));
					in = Math.abs((y >> 4) - camY) < sections && mc.worldRenderer.isRenderingReady(pos.set((x << 4) + 8, Math.min(y, world.getTopY() - 1), (z << 4) + 8));
				}
				if (in != (covered[at] != 0)) {
					covered[at] = (byte) (in ? 255 : 0);
					uncovered = true;
				}
			}
		}
		if (!uncovered) return;
		uncovered = false;
		Gl.plainUnpacking();
		Gl.edit(GL11.GL_TEXTURE_2D, mask);
		GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, MASK, MASK, GL11.GL_RED, GL11.GL_UNSIGNED_BYTE, COVER.clear().put(covered).flip());
		Gl.doneEditing();
	}

	// ------------------------------------------------------------------ drawing

	private final FloatBuffer batch = BufferUtils.createFloatBuffer(BATCH * 4);
	/** What is drawn in this frame: distance and number in one, so that sorting puts the near ones first; and the four numbers of each. */
	private long[] order = new long[1024];
	private float[] four = new float[4096];
	/** Which of the three ways to draw it. */
	private byte[] way = new byte[1024];
	private final FrustumIntersection frustum = new FrustumIntersection();
	/** Peaks and pits that a coarse square may not know about, in blocks. */
	private static final int MISSED = 96;
	/** Radius of the bent land in this frame, and the angle from below the camera to the edge of the world. */
	private float round, edge;
	/** First square of the window of each level in this frame. */
	private final int[] startX = new int[LEVELS], startZ = new int[LEVELS];

	/** Draws the land into its own picture. @param whole also where the game draws real chunks */
	public void draw(boolean whole) {
		if (!timing) {
			paint(whole);
			return;
		}
		if (query == 0) query = GL15.glGenQueries();
		if (asked) {
			float ms = GL33.glGetQueryObjecti64(query, GL15.GL_QUERY_RESULT) / 1e6f;
			spent = spent == 0 ? ms : spent + (ms - spent) * .05f;
		}
		GL15.glBeginQuery(GL33.GL_TIME_ELAPSED, query);
		paint(whole);
		GL15.glEndQuery(GL33.GL_TIME_ELAPSED);
		asked = true;
	}

	private void paint(boolean whole) {
		drawn = false;
		if (!ready() || heights == 0) return;
		MinecraftClient mc = MinecraftClient.getInstance();
		PICTURE.size(mc.getWindow().getFramebufferWidth(), mc.getWindow().getFramebufferHeight());
		light();
		PICTURE.bind();
		PICTURE.clear();
		RenderSystem.enableDepthTest();
		RenderSystem.depthFunc(GL11.GL_LEQUAL);
		RenderSystem.depthMask(true);
		RenderSystem.disableBlend();
		RenderSystem.disableCull();
		frustum.set(new Matrix4f(Frame.farBoth));
		patches = 0;
		if (Frame.bend > 0) {
			round = 1 / Frame.bend;
			edge = (float) Math.acos(round / (round + Math.max(1, (float) cam.y - Frame.sea)));
		}
		for (int l = 0; l < levels; l++) {
			startX[l] = origin(l, cam.x);
			startZ[l] = origin(l, cam.z);
		}
		int top = levels - 1, ox = startX[top] * 2, oz = startZ[top] * 2;
		for (int k = 0; k < WINDOW * 2; k++) for (int i = 0; i < WINDOW * 2; i++) visit(top, ox + i, oz + k);
		Arrays.sort(order, 0, patches);                                         // what is near hides what is far, which then costs nothing
		drawn = pass(LAND, whole, 0, indices, PATCH * PATCH * 18) && pass(SLOPES, whole, 1, slopes, NET) && pass(OPEN_WATER, whole, 2, few, CALM * CALM * 6);
		Gl.restore();
		Gl.main();
	}

	private boolean pass(Program program, boolean whole, int kind, int quads, int count) {
		if (!program.use()) return false;
		program.texture("Heights", GL30.GL_TEXTURE_2D_ARRAY, heights).texture("Colors", GL30.GL_TEXTURE_2D_ARRAY, colors).texture("Shade", GL30.GL_TEXTURE_2D_ARRAY, shade).texture("Mask", mask).texture("Lightmap", lightmap(MinecraftClient.getInstance())).texture("CloudShadow", dev.orbitwright.client.gfx.Clouds.shadows());
		program.set("Whole", whole ? 1 : 0).set("Chunk", MathHelper.floor(cam.x) >> 4, MathHelper.floor(cam.z) >> 4).set("Inside", (float) (cam.x - (MathHelper.floor(cam.x) >> 4) * 16), (float) (cam.z - (MathHelper.floor(cam.z) >> 4) * 16));
		GL30.glBindVertexArray(quads);
		batch.clear();
		int waiting = 0;
		for (int i = 0; i < patches; i++) {
			int n = (int) order[i];
			if (way[n] != kind) continue;
			batch.put(four, n * 4, 4);
			if (++waiting == BATCH) {
				flush(program, count, waiting);
				waiting = 0;
			}
		}
		flush(program, count, waiting);
		return true;
	}

	/** Works out the light on one level; the next frame does another one. What has just arrived goes first. */
	private void light() {
		if (Frame.place != Frame.Place.EARTH || levels == 0) return;
		int level = dim != 0 ? Integer.numberOfTrailingZeros(dim) : -1;
		if (level < 0) {
			if ((++turn & 3) != 0) return;                                         // the sun moves slowly
			level = (turn >> 2) % levels;
		}
		dim &= ~(1 << level);
		if (level >= levels || !SHADE.use()) return;
		com.mojang.blaze3d.platform.GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, shadeBuffer);
		GL30.glFramebufferTextureLayer(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, shade, 0, level);
		com.mojang.blaze3d.platform.GlStateManager._viewport(0, 0, TEXELS, TEXELS);
		Gl.flat(false);
		SHADE.texture("Heights", GL30.GL_TEXTURE_2D_ARRAY, heights).set("Level", level).set("Levels", levels);
		for (int l = 0; l < LEVELS; l++) {
			int cell = LandTile.cell(l), x = MathHelper.floor(cam.x / cell), z = MathHelper.floor(cam.z / cell);
			SHADE.set("Cell[" + l + "]", x, z).set("In[" + l + "]", (float) (cam.x - (double) x * cell), (float) (cam.z - (double) z * cell));
		}
		Gl.screen();
		Gl.restore();
	}

	private static int lightmap(MinecraftClient mc) {
		return ((dev.orbitwright.client.mixin.LightmapAccessor) mc.gameRenderer.getLightmapTextureManager()).orbitwright$texture().getGlId();
	}

	/** A patch is a quarter of a square, and as large as a whole square of the next finer level. */
	private void visit(int level, int px, int pz) {
		boolean finer = level > 0;
		Horizon.Made own = tile(level, Math.floorDiv(px, 2), Math.floorDiv(pz, 2));
		int wide = LandTile.cell(level) * PATCH;
		double x = (double) px * wide - cam.x, z = (double) pz * wide - cam.z;
		// what is behind the camera goes as a whole; finer squares know peaks that this one has missed
		if (finer && own != null && own.high >= own.low && !visible((float) x, (float) z, wide, own.low - MISSED, own.high + MISSED)) return;
		if (finer && tile(level - 1, px, pz) != null && distance(level - 1, px, pz) < RANGE * span(level - 1)) {
			for (int q = 0; q < 4; q++) visit(level - 1, px * 2 + (q & 1), pz * 2 + (q >> 1));
			return;
		}
		if (own == null) {
			// not there yet: what the finer level has instead, as far as it reaches
			if (finer && inside(level - 1, px, pz)) for (int q = 0; q < 4; q++) visit(level - 1, px * 2 + (q & 1), pz * 2 + (q >> 1));
			return;
		}
		if (own.high < own.low || !visible((float) x, (float) z, wide, own.low, own.high)) return;
		if (patches == order.length) {
			order = Arrays.copyOf(order, patches * 2);
			way = Arrays.copyOf(way, patches * 2);
			four = Arrays.copyOf(four, patches * 8);
		}
		double mx = x + wide * .5, mz = z + wide * .5;
		float there = level + 1 < levels ? Math.min(.98f, (System.nanoTime() - own.since) / 9e8f) : .98f;
		int n = patches++;
		order[n] = (long) (mx * mx + mz * mz) / 256 << 32 | n;
		way[n] = (byte) (level >= SMOOTH ? 1 : (own.calm >> (Math.floorMod(px, 2) + Math.floorMod(pz, 2) * 2) & 1) != 0 ? 2 : 0);
		int around = 0;
		if (way[n] == 1) for (int q = 0; q < 9; q++) if (tile(level, own.x + q % 3 - 1, own.z + q / 3 - 1) != null) around |= 1 << q;
		four[n * 4] = (float) x;
		four[n * 4 + 1] = (float) z;
		four[n * 4 + 2] = level + there;
		four[n * 4 + 3] = Math.floorMod(px, WINDOW * 2) * 16 + Math.floorMod(pz, WINDOW * 2) + (px >> 4 & 1) * 256 + (pz >> 4 & 1) * 512 + around * 1024;
	}

	/** Could there be a square of this level at all? Outside its window there never is. */
	private boolean inside(int level, int x, int z) {
		int dx = x - startX[level], dz = z - startZ[level];
		return dx >= 0 && dz >= 0 && dx < WINDOW && dz < WINDOW;
	}

	private boolean visible(float x, float z, float wide, int low, int high) {
		float mx = x + wide / 2, mz = z + wide / 2, my = (low + high) / 2f - (float) cam.y, half = (high - low) / 2f + 16, r = MathHelper.sqrt(wide * wide / 2 + half * half);
		if (Frame.bend > 0) {
			float d = MathHelper.sqrt(mx * mx + mz * mz), a = Math.max(0, d - Frame.flat) * Frame.bend;
			// beyond the edge of the world, unless it is a mountain: the root is a little more than the angle to its top, and much quicker
			if (a > edge + MathHelper.sqrt(2 * Math.max(1, high - Frame.sea) * Frame.bend) + (wide + 64) * Frame.bend) return false;
			if (d > 1) {
				float out = Math.min(d, Frame.flat) + round * MathHelper.sin(Math.min(a, 3)), drop = round * (1 - MathHelper.cos(Math.min(a, 3)));
				mx *= out / d;
				mz *= out / d;
				my -= drop;
			}
		}
		return frustum.testSphere(mx, my, mz, r);
	}

	private void flush(Program program, int count, int waiting) {
		if (waiting == 0) return;
		program.set("Patch", batch.flip());
		GL31.glDrawElementsInstanced(GL11.GL_TRIANGLES, count, GL11.GL_UNSIGNED_INT, 0, waiting);
		batch.clear();
	}

	/** Lays the picture over what has been drawn so far. */
	public void compose(float alpha) {
		if (!drawn || alpha <= 0 || !COMPOSE.use()) return;
		Gl.flat(true);
		Gl.over();
		COMPOSE.texture("Color", PICTURE.color()).texture("Depth", PICTURE.depthTexture).set("Alpha", alpha).set("Range", range());
		Gl.screen();
		Gl.restore();
	}

	/** The picture of the frame before is of no use any more. */
	public void forget() {
		drawn = false;
	}

	/** Is everything there that is needed to show it? */
	public boolean settled() {
		return presence >= 1;
	}

	public boolean drawn() {
		return drawn;
	}
}
