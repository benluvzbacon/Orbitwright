package dev.orbitwright.harness;

import dev.orbitwright.client.cinema.Director;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.sound.SoundInstanceListener;
import net.minecraft.client.sound.TickableSoundInstance;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL21;
import org.lwjgl.opengl.GL30;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.nio.ByteBuffer;
import java.nio.channels.Channels;
import java.nio.channels.WritableByteChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.locks.LockSupport;

/**
 * Records the real game picture by picture. While it rolls, the clock of the game advances by exactly one sixtieth of a second per picture,
 * however long that picture takes, so the result is smooth on any computer. Pictures are drawn large and made smaller, which gives clean edges.
 */
public final class Film {
	public static final int FPS = 60;

	/** Where the camera is and what it looks at. */
	public static final class View {
		public Vec3d pos = Vec3d.ZERO, look;
		public float yaw, pitch, fov = 60, roll;
		public boolean third = true;
	}

	public interface Cam {
		void at(double t, float delta, View v);
	}

	/** Turns the head of the pilot smoothly: {yaw, pitch} at a time. */
	public interface Head {
		float[] at(double t);
	}

	private static final MinecraftClient MC = MinecraftClient.getInstance();
	public static volatile boolean rolling;
	/** No messages, hearts and slots in the picture. */
	public static volatile boolean clean;
	private static long shift, start, now;
	private static int frame, ticks0;
	static Cam cam;
	static Head head;
	private static final View VIEW = new View();
	private static boolean placed;

	private static int width, height, fbo, tex, turn;
	private static int[] pbo;
	private static boolean[] full;
	private static Process ffmpeg;
	private static Thread writer;
	private static ArrayBlockingQueue<ByteBuffer> todo, free;
	private static final ByteBuffer END = ByteBuffer.allocate(0);
	private static volatile IOException broken;

	private Film() { }

	// ------------------------------------------------------------------ time

	/** The clock everything in the game looks at. */
	public static long nano() {
		return rolling ? now : System.nanoTime() + shift;
	}

	public static long millis() {
		return rolling || shift != 0 ? EPOCH + nano() / 1_000_000 : System.currentTimeMillis();
	}

	private static final long EPOCH = System.currentTimeMillis() - System.nanoTime() / 1_000_000;

	/** Seconds since the shot began. */
	static double time() {
		return frame / (double) FPS;
	}

	/** Takes over the clock and enlarges the picture. */
	static void prepare(int w, int h, int over) {
		width = w;
		height = h;
		clean = true;
		Util.nanoTimeSupplier = Film::nano;
		size(w * over, h * over);
		MC.getSoundManager().registerListener(EARS);
	}

	static void size(int w, int h) {
		MC.getWindow().setFramebufferWidth(w);
		MC.getWindow().setFramebufferHeight(h);
		MC.onResolutionChanged();
	}

	/** Before a picture is begun. */
	public static void before() {
		if (!rolling) return;
		now = start + ++frame * 1_000_000_000L / FPS;
		MinecraftServer s = MC.getServer();
		if (s != null && !s.isPaused()) {                                       // the world keeps step with the pictures
			int due = ticks0 + (int) ((now - start) / 50_000_000L) - 1;
			long limit = System.nanoTime() + 1_500_000_000L;
			while (s.getTicks() < due && System.nanoTime() < limit) LockSupport.parkNanos(100_000);
		}
		if (head != null && MC.player != null) {
			float[] a = head.at(time());
			if (a != null) {
				MC.player.setYaw(a[0]);
				MC.player.prevYaw = a[0];
				MC.player.setPitch(a[1]);
				MC.player.prevPitch = a[1];
			}
		}
	}

	// ------------------------------------------------------------------ camera

	public static void camera(Camera c, float delta) {
		placed = false;
		if (cam == null) return;
		VIEW.look = null;
		VIEW.roll = 0;
		VIEW.fov = 60;
		VIEW.third = true;
		cam.at(time(), delta, VIEW);
		if (VIEW.look != null) {
			Vec3d d = VIEW.look.subtract(VIEW.pos);
			VIEW.yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
			VIEW.pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
		}
		((Director.Rig) c).orbitwright$place(VIEW.pos, VIEW.yaw, VIEW.pitch, VIEW.third);
		((Director.Rig) c).orbitwright$roll(VIEW.roll);
		placed = true;
	}

	public static double fov(double own) {
		return placed ? VIEW.fov : own;
	}

	// ------------------------------------------------------------------ picture

	static void roll(Path to, Cam c) throws IOException {
		cam = c;
		String exe = System.getenv("OW_FFMPEG");
		if (exe == null) throw new IOException("OW_FFMPEG does not say where ffmpeg is");
		Files.createDirectories(to.getParent());
		ffmpeg = new ProcessBuilder(exe, "-y", "-hide_banner", "-loglevel", "error", "-f", "rawvideo", "-pix_fmt", "rgba", "-s", width + "x" + height, "-r", "" + FPS, "-i", "-",
				"-vf", "vflip,scale=out_color_matrix=bt709:out_range=tv,format=yuv420p", "-c:v", "h264_nvenc", "-preset", "p5", "-rc", "constqp", "-qp", "13", "-g", "30",
				"-colorspace", "bt709", "-color_primaries", "bt709", "-color_trc", "bt709", to + ".mp4").redirectErrorStream(true).redirectOutput(new File(to + ".txt")).start();
		int bytes = width * height * 4;
		if (fbo == 0) {
			tex = GL11.glGenTextures();
			GL11.glBindTexture(GL11.GL_TEXTURE_2D, tex);
			GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, width, height, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
			GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);
			fbo = GL30.glGenFramebuffers();
			GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, fbo);
			GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, tex, 0);
			GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, 0);
			pbo = new int[3];
			for (int i = 0; i < pbo.length; i++) {
				pbo[i] = GL15.glGenBuffers();
				GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, pbo[i]);
				GL15.glBufferData(GL21.GL_PIXEL_PACK_BUFFER, bytes, GL15.GL_STREAM_READ);
			}
			GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0);
		}
		full = new boolean[pbo.length];
		turn = 0;
		broken = null;
		todo = new ArrayBlockingQueue<>(8);
		free = new ArrayBlockingQueue<>(8);
		for (int i = 0; i < 6; i++) free.add(ByteBuffer.allocateDirect(bytes));
		writer = new Thread(() -> {
			try (OutputStream out = ffmpeg.getOutputStream(); WritableByteChannel ch = Channels.newChannel(out)) {
				for (ByteBuffer b; (b = todo.take()) != END; ) {
					if (broken == null) while (b.hasRemaining()) ch.write(b);
					free.add(b);
				}
			} catch (IOException e) {
				broken = e;
			} catch (InterruptedException ignored) { }
		}, "film");
		writer.setDaemon(true);
		writer.start();
		log = new PrintWriter(Files.newBufferedWriter(Path.of(to + ".snd")));
		HEARD.clear();
		start = nano();
		now = start;
		frame = -1;
		ticks0 = MC.getServer() == null ? 0 : MC.getServer().getTicks();
		rolling = true;
	}

	/** The picture is finished. */
	public static void after() {
		if (!rolling || frame < 0) return;
		if (broken != null) throw new IllegalStateException("the film tore", broken);
		Framebuffer main = MC.getFramebuffer();
		GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.fbo);
		GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, fbo);
		GL11.glDisable(GL11.GL_SCISSOR_TEST);
		GL30.glBlitFramebuffer(0, 0, main.textureWidth, main.textureHeight, 0, 0, width, height, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_LINEAR);
		GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, fbo);
		GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 1);
		GL11.glPixelStorei(GL11.GL_PACK_ROW_LENGTH, 0);
		GL11.glPixelStorei(GL11.GL_PACK_SKIP_PIXELS, 0);
		GL11.glPixelStorei(GL11.GL_PACK_SKIP_ROWS, 0);
		GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, pbo[turn]);
		GL11.glReadPixels(0, 0, width, height, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, 0L);
		full[turn] = true;
		turn = (turn + 1) % pbo.length;
		fetch(turn);
		GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0);
		GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, 0);
		if (frame % 3 == 0) listen();
	}

	private static void fetch(int i) {
		if (!full[i]) return;
		GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, pbo[i]);
		ByteBuffer from = GL15.glMapBuffer(GL21.GL_PIXEL_PACK_BUFFER, GL15.GL_READ_ONLY);
		try {
			ByteBuffer b = free.take();
			b.clear();
			b.put(from);
			b.flip();
			todo.put(b);
		} catch (InterruptedException e) {
			throw new IllegalStateException(e);
		}
		GL15.glUnmapBuffer(GL21.GL_PIXEL_PACK_BUFFER);
		full[i] = false;
	}

	static void cut() throws Exception {
		rolling = false;
		shift = now - System.nanoTime();
		for (int i = 0; i < pbo.length; i++) fetch((turn + i) % pbo.length);
		GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0);
		todo.put(END);
		writer.join(60_000);
		int code = ffmpeg.waitFor();
		log.close();
		log = null;
		cam = null;
		head = null;
		if (code != 0 || broken != null) throw new IOException("ffmpeg stopped with " + code, broken);
	}

	// ------------------------------------------------------------------ sound: what is heard, when, from which side

	private record Heard(int id, SoundInstance sound, float range, int since) { }

	private static final List<Heard> HEARD = new ArrayList<>();
	private static PrintWriter log;
	private static int ids;
	private static final SoundInstanceListener EARS = (sound, set, range) -> {
		if (!rolling || log == null || sound.getSound() == null) return;
		Heard h = new Heard(ids++, sound, range, frame);
		HEARD.add(h);
		log.printf(Locale.ROOT, "play %d %d %s %.4f %d%n", frame, h.id, sound.getSound().getLocation(), sound.getPitch(), sound.isRepeatable() ? 1 : 0);
		say(h);
	};

	private static void listen() {
		HEARD.removeIf(h -> {
			boolean over = h.sound instanceof TickableSoundInstance t && t.isDone() || h.sound.isRepeatable() && !MC.getSoundManager().isPlaying(h.sound) && frame - h.since > 12 || !h.sound.isRepeatable() && frame - h.since > FPS * 14;
			if (over) log.printf(Locale.ROOT, "stop %d %d%n", frame, h.id);
			else say(h);
			return over;
		});
	}

	private static void say(Heard h) {
		SoundInstance s = h.sound;
		Camera c = MC.gameRenderer.getCamera();
		float gain = s.getVolume(), pan = 0;
		if (!s.isRelative()) {
			Vec3d d = new Vec3d(s.getX(), s.getY(), s.getZ()).subtract(c.getPos());
			double far = d.length();
			if (s.getAttenuationType() == SoundInstance.AttenuationType.LINEAR) gain = (float) (MathHelper.clamp(s.getVolume(), 0, 1) * MathHelper.clamp(1 - far / h.range, 0, 1));
			if (far > .3) pan = (float) (d.normalize().dotProduct(new Vec3d(c.getDiagonalPlane()).negate()) * Math.min(1, far / 3));
		}
		log.printf(Locale.ROOT, "at %d %d %.4f %.4f %.3f%n", frame, h.id, gain, s.getPitch(), pan);
	}
}
