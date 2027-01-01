package dev.orbitwright.harness;

import com.google.gson.GsonBuilder;
import dev.orbitwright.harness.mixin.MouseInvoker;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.resource.DataConfiguration;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.Difficulty;
import net.minecraft.world.GameMode;
import net.minecraft.world.GameRules;
import net.minecraft.world.gen.GeneratorOptions;
import net.minecraft.world.gen.WorldPresets;
import net.minecraft.world.level.LevelInfo;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Supplier;

/** Blocking test language on top of the real client: key events, mouse clicks, commands, screenshots, checks. */
abstract class Script {
	final MinecraftClient mc = Harness.mc();
	final Path out = Path.of(System.getProperty("ow.out", "."));
	private final List<Map<String, Object>> results = new ArrayList<>();
	String scenario;

	abstract void play() throws Exception;

	void execute(String name) {
		scenario = name;
		String error = null;
		try {
			dev.orbitwright.client.jim.JimVoice.mute = true;      // nobody wants the computer to talk during a test
		} catch (NoClassDefFoundError older) {
			// a version of the mod from before JIM
		}
		try {
			play();
		} catch (Throwable t) {
			t.printStackTrace();
			error = t.toString();
			try {
				shot("error");
			} catch (Throwable ignored) { }
		}
		try {
			Map<String, Object> report = new LinkedHashMap<>();
			report.put("scenario", name);
			report.put("passed", results.stream().filter(r -> (boolean) r.get("ok")).count());
			report.put("failed", results.stream().filter(r -> !(boolean) r.get("ok")).count());
			report.put("error", error);
			report.put("checks", results);
			Files.writeString(out.resolve(name + ".json"), new GsonBuilder().setPrettyPrinting().serializeNulls().create().toJson(report));
		} catch (Exception e) {
			e.printStackTrace();
		}
		mc.execute(() -> {
			if (mc.world != null) {
				mc.world.disconnect();
				mc.disconnect();
			}
			mc.scheduleStop();
		});
	}

	// ---- threads and time
	<T> T call(Supplier<T> s) {
		if (mc.isOnThread()) return s.get();
		CompletableFuture<T> f = new CompletableFuture<>();
		mc.execute(() -> {
			try {
				f.complete(s.get());
			} catch (Throwable t) {
				f.completeExceptionally(t);
			}
		});
		try {
			return f.get(60, TimeUnit.SECONDS);
		} catch (Exception e) {
			throw new RuntimeException(e);
		}
	}

	void run(Runnable r) {
		call(() -> {
			r.run();
			return null;
		});
	}

	<T> T server(Function<MinecraftServer, T> f) {
		MinecraftServer s = mc.getServer();
		return s.isOnThread() ? f.apply(s) : s.submit(() -> f.apply(s)).join();
	}

	<T> T pilot(Function<ServerPlayerEntity, T> f) {
		return server(s -> f.apply(s.getPlayerManager().getPlayerList().getFirst()));
	}

	<T> T world(Function<ServerWorld, T> f) {
		return server(s -> f.apply(s.getOverworld()));
	}

	void ticks(int n) {
		long end = Harness.ticks + n, limit = System.currentTimeMillis() + n * 200L + 20_000;
		while (Harness.ticks < end) {
			sleep(5);
			if (System.currentTimeMillis() > limit) throw new IllegalStateException("client stopped ticking");
		}
	}

	static void sleep(long ms) {
		try {
			Thread.sleep(ms);
		} catch (InterruptedException e) {
			throw new RuntimeException(e);
		}
	}

	boolean until(int max, BooleanSupplier c) {
		for (int i = 0; i < max; i++) {
			if (call(c::getAsBoolean)) return true;
			ticks(1);
		}
		return false;
	}

	// ---- results
	void check(String what, boolean ok, Object detail) {
		Map<String, Object> m = new LinkedHashMap<>();
		m.put("check", what);
		m.put("ok", ok);
		m.put("detail", String.valueOf(detail));
		results.add(m);
		System.out.println("[harness] " + (ok ? "PASS " : "FAIL ") + what + " | " + detail);
	}

	void shot(String name) {
		ticks(1);
		run(() -> {
			try (NativeImage img = ScreenshotRecorder.takeScreenshot(mc.getFramebuffer())) {
				img.writeTo(out.resolve(scenario + "_" + name + ".png"));
			} catch (Exception e) {
				throw new RuntimeException(e);
			}
		});
	}

	// ---- worlds
	void create(String name, boolean flat, GameMode mode) {
		create(name, flat, mode, false);
	}

	void create(String name, boolean flat, GameMode mode, boolean structures) {
		mc.execute(() -> {
			GameRules rules = new GameRules();
			rules.get(GameRules.DO_DAYLIGHT_CYCLE).set(false, null);
			rules.get(GameRules.DO_WEATHER_CYCLE).set(false, null);
			rules.get(GameRules.DO_MOB_SPAWNING).set(false, null);
			mc.createIntegratedServerLoader().createAndStart(name, new LevelInfo(name, mode, false, Difficulty.NORMAL, true, rules, DataConfiguration.SAFE_MODE), new GeneratorOptions(20081102L, structures, false),
					r -> r.get(RegistryKeys.WORLD_PRESET).getOrThrow(flat ? WorldPresets.FLAT : WorldPresets.DEFAULT).createDimensionsRegistryHolder(), new TitleScreen());
		});
		joined();
	}

	void joined() {
		long limit = System.currentTimeMillis() + 90_000;
		while (!call(() -> mc.player != null && mc.world != null && mc.currentScreen == null && mc.player.age > 10)) {
			sleep(100);
			if (System.currentTimeMillis() > limit) throw new IllegalStateException("world did not load, screen " + mc.currentScreen);
		}
		ticks(20);
	}

	void quitToTitle() {
		mc.execute(() -> {
			mc.world.disconnect();
			mc.disconnect(new TitleScreen());
		});
		sleep(4000);                                                        // disconnecting drops tasks that are queued meanwhile
		long limit = System.currentTimeMillis() + 30_000;
		while (!call(() -> mc.world == null && mc.getServer() == null && mc.currentScreen instanceof TitleScreen)) {
			sleep(100);
			if (System.currentTimeMillis() > limit) throw new IllegalStateException("did not return to the title screen");
		}
	}

	void load(String name) {
		mc.execute(() -> mc.createIntegratedServerLoader().start(name, () -> mc.setScreen(new TitleScreen())));
		joined();
	}

	ClientPlayerEntity me() {
		return mc.player;
	}

	void cmd(String command) {
		server(s -> {
			ServerPlayerEntity p = s.getPlayerManager().getPlayerList().getFirst();
			s.getCommandManager().executeWithPrefix(p.getCommandSource().withLevel(4).withSilent(), command);
			return null;
		});
		ticks(2);
		if (command.startsWith("tp ") || command.contains(" run tp ")) {                                   // the server ignores clicks until the client has confirmed a teleport
			long limit = System.currentTimeMillis() + 5000;
			while (server(s -> s.getPlayerManager().getPlayerList().stream().anyMatch(p -> ((dev.orbitwright.harness.mixin.TeleportAccessor) p.networkHandler).harness$pending() != null)) && System.currentTimeMillis() < limit) ticks(1);
			ticks(1);
		}
	}

	void look(double yaw, double pitch) {
		run(() -> {
			me().setYaw((float) yaw);
			me().prevYaw = (float) yaw;
			me().setPitch((float) pitch);
			me().prevPitch = (float) pitch;
		});
	}

	void lookAt(double x, double y, double z) {
		run(() -> me().lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES, new net.minecraft.util.math.Vec3d(x, y, z)));
		ticks(1);
	}

	void view(Perspective p) {
		run(() -> mc.options.setPerspective(p));
	}

	void hud(boolean on) {
		run(() -> mc.options.hudHidden = !on);
	}

	/** Number of components really worn, as the server sees it. */
	int worn() {
		return pilot(p -> (int) dev.orbitwright.suit.SuitLoadout.of(p).pieces().stream().filter(s -> !s.isEmpty()).count());
	}

	// ---- input, through the same callbacks GLFW uses
	void key(int code, boolean down) {
		run(() -> mc.keyboard.onKey(mc.getWindow().getHandle(), code, GLFW.glfwGetKeyScancode(code), down ? GLFW.GLFW_PRESS : GLFW.GLFW_RELEASE, 0));
	}

	void tap(int code) {
		key(code, true);
		ticks(2);
		key(code, false);
		ticks(1);
	}

	void hold(int code, int ticks) {
		key(code, true);
		ticks(ticks);
		key(code, false);
	}

	void mouse(int button, boolean down) {
		run(() -> {
			if (mc.currentScreen == null) ((MouseInvoker) mc.mouse).harness$locked(true);
			((MouseInvoker) mc.mouse).harness$button(mc.getWindow().getHandle(), button, down ? GLFW.GLFW_PRESS : GLFW.GLFW_RELEASE, 0);
		});
	}

	void use() {
		mouse(1, true);
		ticks(2);
		mouse(1, false);
		ticks(3);
	}

	/** Left click at scaled GUI coordinates. */
	void click(double x, double y, int button) {
		run(() -> cursor(x, y));
		mouse(button, true);
		ticks(1);
		mouse(button, false);
		ticks(1);
	}

	void hoverAt(double x, double y) {
		run(() -> cursor(x, y));
		ticks(3);
	}

	private void cursor(double x, double y) {
		double k = mc.getWindow().getScaleFactor();
		((MouseInvoker) mc.mouse).harness$x(x * k);
		((MouseInvoker) mc.mouse).harness$y(y * k);
	}

	/** Click relative to the window of a machine screen. */
	void clickIn(int w, int h, double x, double y) {
		click((mc.getWindow().getScaledWidth() - w) / 2 + x, (mc.getWindow().getScaledHeight() - h) / 2 + y, 0);
	}

	Screen screen() {
		return mc.currentScreen;
	}

	void close() {
		run(() -> {
			if (mc.currentScreen != null) mc.currentScreen.close();
		});
		ticks(3);
	}
}
