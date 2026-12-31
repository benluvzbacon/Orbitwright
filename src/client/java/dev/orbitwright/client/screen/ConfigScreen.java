package dev.orbitwright.client.screen;

import dev.orbitwright.config.OwConfig;
import dev.orbitwright.net.ConfigPayload;
import dev.orbitwright.net.OwNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import org.jetbrains.annotations.Nullable;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;

/** Settings: HUD values belong to this client, gameplay values to the server (sent when the player may change them). */
public final class ConfigScreen extends Screen {
	@Nullable private final Screen parent;
	private int left, top;
	private final boolean may;
	/** Rules of the game, helmet display, picture and sound. */
	private int page;

	public ConfigScreen(@Nullable Screen parent) {
		super(Text.translatable("screen.orbitwright.settings"));
		this.parent = parent;
		net.minecraft.client.MinecraftClient mc = net.minecraft.client.MinecraftClient.getInstance();
		may = mc.player == null || mc.isInSingleplayer() || mc.player.hasPermissionLevel(2);
	}

	private static Text name(String key) {
		return Text.translatable("config.orbitwright." + key);
	}

	@Override
	protected void init() {
		left = width / 2 - 190;
		top = Math.max(4, height / 2 - 90);
		OwConfig c = OwConfig.get();
		OwConfig.Hud h = c.hud;
		OwConfig.Graphics g = c.graphics;
		String[] pages = {"gameplay", "hud", "picture"};
		for (int i = 0; i < 3; i++) {
			int to = i;
			addDrawableChild(new OwButton(left + 196 + i * 60, top + 2, 56, 12, () -> Text.translatable("screen.orbitwright." + pages[to]), Ui.CYAN, () -> true, () -> page != to, () -> {
				page = to;
				clearAndInit();
			}));
		}
		int y = top + 26, l = left + 8, r = left + 196;
		if (page == 0) {
			gameplay(l, y, "flightSpeed", .1, 3, () -> c.flightSpeed, v -> c.flightSpeed = v);
			gameplay(l, y + 17, "flightAcceleration", .1, 5, () -> c.flightAcceleration, v -> c.flightAcceleration = v);
			gameplay(l, y + 34, "pulsarDamage", 0, 5, () -> c.pulsarDamage, v -> c.pulsarDamage = v);
			gameplay(l, y + 51, "energyConsumption", 0, 5, () -> c.energyConsumption, v -> c.energyConsumption = v);
			gameplay(l, y + 68, "reactorCapacity", .1, 5, () -> c.reactorCapacity, v -> c.reactorCapacity = v);
			gameplay(l, y + 85, "reactorRecharge", 0, 5, () -> c.reactorRecharge, v -> c.reactorRecharge = v);
			gameplay(l, y + 102, "abilityCooldown", 0, 5, () -> c.abilityCooldown, v -> c.abilityCooldown = v);
			gameplay(r, y, "suitDurability", .1, 5, () -> c.suitDurability, v -> c.suitDurability = v);
			gameplay(r, y + 17, "assemblyTime", .05, 3, () -> c.assemblyTime, v -> c.assemblyTime = v);
			gameplay(r, y + 34, "spaceAltitude", 500, 5000, 50, () -> c.spaceAltitude, v -> c.spaceAltitude = v);
			toggle(r, y + 51, "vacuum", may, () -> c.vacuum, v -> c.vacuum = v);
			toggle(r, y + 68, "weaponsBreakBlocks", may, () -> c.weaponsBreakBlocks, v -> c.weaponsBreakBlocks = v);
			toggle(r, y + 85, "requireResearch", may, () -> c.requireResearch, v -> c.requireResearch = v);
			// decided by whoever runs the world, so only offered there
			toggle(r, y + 102, "distantLand", client.player == null || client.isInSingleplayer(), () -> c.distantLand, v -> c.distantLand = v);
		} else if (page == 1) {
			toggle(l, y, "visible", true, () -> h.visible, v -> h.visible = v);
			toggle(l, y + 17, "targetBoxes", true, () -> h.targetBoxes, v -> h.targetBoxes = v);
			toggle(l, y + 34, "customCrosshair", true, () -> h.customCrosshair, v -> h.customCrosshair = v);
			toggle(l, y + 51, "helmetFrame", true, () -> h.helmetFrame, v -> h.helmetFrame = v);
			addDrawableChild(new Slider(r, y, "scale", .5, 1.5, .05, true, () -> h.scale, v -> h.scale = v));
			addDrawableChild(new Slider(r, y + 17, "opacity", .1, 1, .05, true, () -> h.opacity, v -> h.opacity = v));
			addDrawableChild(new Slider(r, y + 34, "offsetX", -60, 200, 1, true, () -> h.offsetX, v -> h.offsetX = (int) v));
			addDrawableChild(new Slider(r, y + 51, "offsetY", -60, 200, 1, true, () -> h.offsetY, v -> h.offsetY = (int) v));
			toggle(l, y + 68, "questTracker", true, () -> h.questTracker, v -> h.questTracker = v);
			toggle(l, y + 85, "cinematicCamera", true, () -> h.cinematicCamera, v -> h.cinematicCamera = v);
			toggle(l, y + 102, "cameraShake", true, () -> h.cameraShake, v -> h.cameraShake = v);
			addDrawableChild(new Slider(r, y + 102, "hum", 0, 1, .05, true, () -> h.hum, v -> h.hum = v));
			toggle(r, y + 85, "jimVoice", true, () -> h.jimVoice, v -> h.jimVoice = v);
		} else {
			levels(l, y, "shaders", "level_", () -> g.shaders, v -> g.shaders = v);
			toggle(l, y + 17, "shadows", true, () -> g.shadows, v -> g.shadows = v);
			toggle(l, y + 34, "clouds", true, () -> g.clouds, v -> g.clouds = v);
			toggle(l, y + 51, "bloom", true, () -> g.bloom, v -> g.bloom = v);
			addDrawableChild(new Slider(l, y + 68, "exposure", .5, 1.8, .05, true, () -> g.exposure, v -> g.exposure = v));
			levels(r, y, "horizon", "horizon_", () -> g.horizon, v -> g.horizon = v);
			toggle(r, y + 17, "spaceView", true, () -> h.spaceView, v -> h.spaceView = v);
			toggle(r, y + 34, "metallicSheen", true, () -> h.metallicSheen, v -> h.metallicSheen = v);
		}
		addDrawableChild(new OwButton(r, top + 156, 86, 14, () -> Text.translatable("screen.orbitwright.reset"), Ui.GOLD, () -> true, () -> true, this::defaults));
		addDrawableChild(new OwButton(r + 90, top + 156, 86, 14, () -> Text.translatable("screen.orbitwright.done"), Ui.GREEN, () -> true, () -> true, this::close));
	}

	/** Goes through four settings: off and three qualities. */
	private void levels(int x, int y, String key, String names, java.util.function.IntSupplier get, java.util.function.IntConsumer set) {
		addDrawableChild(new OwButton(x, y, 176, 14, () -> name(key).copy().append(": ").append(name(get.getAsInt() == 0 ? "level_0" : names + get.getAsInt())), Ui.GOLD, () -> true, () -> true, () -> set.accept((get.getAsInt() + 1) % 4)));
	}

	private void gameplay(int x, int y, String key, double min, double max, DoubleSupplier get, DoubleConsumer set) {
		gameplay(x, y, key, min, max, .05, get, set);
	}

	private void gameplay(int x, int y, String key, double min, double max, double step, DoubleSupplier get, DoubleConsumer set) {
		addDrawableChild(new Slider(x, y, key, min, max, step, may, get, set));
	}

	private void toggle(int x, int y, String key, boolean allowed, BooleanSupplier get, Consumer<Boolean> set) {
		addDrawableChild(new OwButton(x, y, 176, 14, () -> name(key).copy().append(": ").append(name(get.getAsBoolean() ? "on" : "off")), Ui.CYAN, () -> true, () -> allowed, () -> set.accept(!get.getAsBoolean())));
	}

	private void defaults() {
		OwConfig d = new OwConfig(), c = OwConfig.get();
		c.hud = d.hud;
		c.graphics = d.graphics;
		if (may) {
			c.flightSpeed = d.flightSpeed;
			c.flightAcceleration = d.flightAcceleration;
			c.pulsarDamage = d.pulsarDamage;
			c.energyConsumption = d.energyConsumption;
			c.reactorCapacity = d.reactorCapacity;
			c.reactorRecharge = d.reactorRecharge;
			c.abilityCooldown = d.abilityCooldown;
			c.suitDurability = d.suitDurability;
			c.assemblyTime = d.assemblyTime;
			c.weaponsBreakBlocks = d.weaponsBreakBlocks;
			c.requireResearch = d.requireResearch;
			c.spaceAltitude = d.spaceAltitude;
			c.vacuum = d.vacuum;
			c.distantLand = d.distantLand;
		}
		clearAndInit();
	}

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		for (net.minecraft.client.gui.Element e : children()) if (e instanceof OwButton b) b.update();
		super.render(ctx, mouseX, mouseY, delta);
	}

	@Override
	public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
		super.renderBackground(ctx, mouseX, mouseY, delta);
		ctx.getMatrices().push();
		ctx.getMatrices().translate(left, top, 0);
		Ui.panel(ctx, 0, 0, 380, 176, 9, 0xF0060E18, 0xFF2F8FC0);
		Ui.gradient(ctx, 9, 1, 370, 14, 0x90246E96, 0x10246E96);
		Ui.line(ctx, 1, 15.5f, 379, 15.5f, .6f, Ui.CYAN);
		Ui.text(ctx, title, 12, 4, Ui.PALE, 1);
		if (!may && page == 0) Ui.text(ctx, Text.translatable("screen.orbitwright.server_only"), 8, 159, Ui.GOLD, .75f);
		ctx.draw();
		ctx.getMatrices().pop();
	}

	@Override
	public void close() {
		OwConfig.save();
		if (client.player != null && may && ClientPlayNetworking.canSend(ConfigPayload.ID)) ClientPlayNetworking.send(new ConfigPayload(OwNetworking.gameplayValues()));
		client.setScreen(parent);
	}

	private static final class Slider extends SliderWidget {
		private final String key;
		private final double min, max, step;
		private final DoubleConsumer set;

		Slider(int x, int y, String key, double min, double max, double step, boolean allowed, DoubleSupplier get, DoubleConsumer set) {
			super(x, y, 176, 14, Text.empty(), (get.getAsDouble() - min) / (max - min));
			this.key = key;
			this.min = min;
			this.max = max;
			this.step = step;
			this.set = set;
			active = allowed;
			value = MathHelper.clamp(value, 0, 1);
			updateMessage();
		}

		private double real() {
			return Math.round((min + value * (max - min)) / step) * step;
		}

		@Override
		protected void updateMessage() {
			setMessage(name(key).copy().append(": ").append(step >= 1 ? String.valueOf((int) real()) : String.format("%.2f", real())));
		}

		@Override
		protected void applyValue() {
			set.accept(real());
		}

		@Override
		public void renderWidget(DrawContext ctx, int mouseX, int mouseY, float delta) {
			int c = active ? isSelected() ? 0xFFBFF4FF : Ui.CYAN : 0xFF4A6472;
			Ui.panel(ctx, getX(), getY(), width, height, 3, 0xA0081824, Ui.fade(c, .5f));
			Ui.gradient(ctx, getX() + 1, getY() + 1, (float) ((width - 2) * value), height - 2, Ui.fade(c, .12f), Ui.fade(c, .42f));
			Ui.rect(ctx, (float) (getX() + 1 + (width - 4) * value), getY() + 1, 2, height - 2, c);
			Ui.centred(ctx, getMessage(), getX() + width / 2f, getY() + 3, active ? Ui.PALE : 0xFF607884, .9f);
		}
	}
}
