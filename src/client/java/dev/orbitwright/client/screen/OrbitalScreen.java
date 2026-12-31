package dev.orbitwright.client.screen;

import dev.orbitwright.Orbitwright;
import dev.orbitwright.client.suit.SuitRig;
import dev.orbitwright.net.OrbitalRequestPayload;
import dev.orbitwright.net.OrbitalStatusPayload;
import dev.orbitwright.orbital.Orbital;
import dev.orbitwright.registry.ModSounds;
import dev.orbitwright.suit.SuitType;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.block.BlockState;
import net.minecraft.block.MapColor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.Heightmap;

/** Targeting interface of the orbital uplink: finds the pilot, shows the ground around them and where the machine will land. */
public final class OrbitalScreen extends Screen {
	private static final Identifier MAP = Orbitwright.id("orbital_map");
	private static final int W = 340, H = 212, SIZE = 160, SPAN = Orbital.RANGE * 2 + 8, MX = 10, MY = 40;
	private OrbitalStatusPayload state;
	private final BlockPos centre;
	private final SuitRig rig = SuitRig.stand(SuitType.MK_44);
	private final long opened = System.nanoTime();
	private long locked = opened, sent;
	private float fromX, fromZ;
	private int left, top;
	private NativeImageBackedTexture map;

	private OrbitalScreen(OrbitalStatusPayload state) {
		super(tr("title"));
		this.state = state;
		centre = MinecraftClient.getInstance().player.getBlockPos();
		fromX = centre.getX();
		fromZ = centre.getZ();
		rig.power = 1.1f;
	}

	public static void open(OrbitalStatusPayload state) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.player == null) return;
		if (mc.currentScreen instanceof OrbitalScreen s) s.accept(state);
		else if (mc.currentScreen == null) mc.setScreen(new OrbitalScreen(state));
	}

	private void accept(OrbitalStatusPayload next) {
		float k = settle();
		fromX = MathHelper.lerp(k, fromX, state.site().getX());
		fromZ = MathHelper.lerp(k, fromZ, state.site().getZ());
		if (!next.site().equals(state.site())) locked = System.nanoTime();
		sent = 0;
		state = next;
	}

	private static net.minecraft.text.MutableText tr(String key, Object... args) {
		return Text.translatable("screen.orbitwright.orbital." + key, args);
	}

	private float time() {
		return (System.nanoTime() - opened) / 1e9f;
	}

	/** The search for the pilot takes a moment, then the reticle travels to the landing site. */
	private float settle() {
		float t = Math.min((System.nanoTime() - locked) / 1e9f, locked == opened ? time() - 1.1f : 99);
		return MathHelper.clamp(t / .5f, 0, 1);
	}

	private boolean ready() {
		return state.status() == Orbital.Status.READY && settle() >= 1 && sent == 0;
	}

	@Override
	protected void init() {
		left = (width - W) / 2;
		top = (height - H) / 2;
		if (map == null) scan();
		addDrawableChild(new OwButton(left + 182, top + 162, 148, 20, () -> tr("deploy"), Ui.GOLD, () -> !state.canReturn(), this::ready, () -> {
			ClientPlayNetworking.send(new OrbitalRequestPayload(OrbitalRequestPayload.Request.DEPLOY, state.site()));
			sent = System.nanoTime();
		}));
		addDrawableChild(new OwButton(left + 182, top + 162, 148, 20, () -> tr("return"), Ui.CYAN, state::canReturn, () -> sent == 0, () -> {
			ClientPlayNetworking.send(new OrbitalRequestPayload(OrbitalRequestPayload.Request.RETURN, state.site()));
			sent = System.nanoTime();
		}));
	}

	/** Picture of the ground from above, out of what the client has loaded. */
	private void scan() {
		ClientWorld w = client.world;
		NativeImage img = new NativeImage(SPAN, SPAN, false);
		BlockPos.Mutable p = new BlockPos.Mutable();
		for (int x = 0; x < SPAN; x++) {
			int last = Integer.MIN_VALUE;
			for (int z = 0; z < SPAN; z++) {
				int bx = centre.getX() + x - SPAN / 2, bz = centre.getZ() + z - SPAN / 2, rgb = 0x07131C;
				if (w.getChunkManager().isChunkLoaded(bx >> 4, bz >> 4)) {
					int y = w.getTopY(Heightmap.Type.MOTION_BLOCKING, bx, bz);
					BlockState s = w.getBlockState(p.set(bx, y - 1, bz));
					MapColor c = s.getMapColor(w, p);
					int raw = c == MapColor.CLEAR ? 0x203040 : c.color;
					float light = last == Integer.MIN_VALUE || y == last ? .82f : y > last ? 1 : .64f, grey = ((raw >> 16 & 255) * .35f + (raw >> 8 & 255) * .5f + (raw & 255) * .15f) / 255;
					int holo = (int) (24 + 60 * grey) << 16 | (int) (62 + 170 * grey) << 8 | (int) (86 + 169 * grey);
					rgb = Ui.mix(0xFF000000 | raw, 0xFF000000 | holo, .55f);
					rgb = (int) ((rgb >> 16 & 255) * light) << 16 | (int) ((rgb >> 8 & 255) * light) << 8 | (int) ((rgb & 255) * light);
					last = y;
				} else last = Integer.MIN_VALUE;
				img.setColor(x, z, 0xFF000000 | (rgb & 255) << 16 | rgb & 0xFF00 | rgb >> 16 & 255);
			}
		}
		map = new NativeImageBackedTexture(img);
		client.getTextureManager().registerTexture(MAP, map);
	}

	private float px(double x) {
		return MX + (float) (x - centre.getX() + SPAN / 2.0 + .5) * SIZE / SPAN;
	}

	private float py(double z) {
		return MY + (float) (z - centre.getZ() + SPAN / 2.0 + .5) * SIZE / SPAN;
	}

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		double x = mx - left - MX, y = my - top - MY;
		if (button == 0 && x >= 0 && y >= 0 && x < SIZE && y < SIZE && time() > 1.1f && sent == 0) {
			int bx = centre.getX() + (int) Math.floor(x * SPAN / SIZE) - SPAN / 2, bz = centre.getZ() + (int) Math.floor(y * SPAN / SIZE) - SPAN / 2;
			ClientPlayNetworking.send(new OrbitalRequestPayload(OrbitalRequestPayload.Request.SCAN, new BlockPos(bx, centre.getY(), bz)));
			client.getSoundManager().play(PositionedSoundInstance.master(ModSounds.UI_CLICK, 1f));
			return true;
		}
		return super.mouseClicked(mx, my, button);
	}

	@Override
	public void tick() {
		if (sent != 0 && System.nanoTime() - sent > 900_000_000L) close();
		if (client.player == null || !client.player.isAlive()) close();
	}

	@Override
	public boolean shouldPause() {
		return false;
	}

	@Override
	public void removed() {
		if (map != null) client.getTextureManager().destroyTexture(MAP);
		map = null;
	}

	@Override
	public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
		ctx.fill(0, 0, width, height, 0x70020810);
	}

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		for (Element e : children()) if (e instanceof OwButton b) b.update();
		renderBackground(ctx, mouseX, mouseY, delta);
		float t = time(), in = MathHelper.clamp(t * 4, 0, 1);
		ctx.getMatrices().push();
		ctx.getMatrices().translate(left, top, 0);
		Ui.panel(ctx, 0, 0, W, H, 9, 0xF0060E18, 0xFF2F8FC0);
		Ui.gradient(ctx, 9, 1, W - 10, 14, 0x90246E96, 0x10246E96);
		Ui.line(ctx, 1, 15.5f, W * in, 15.5f, .6f, Ui.CYAN);
		Ui.arc(ctx, 14, 8, 3.6f, 1.1f, t * 90 % 360, t * 90 % 360 + 250, Ui.CYAN);
		Ui.text(ctx, title, 23, 4, Ui.PALE, 1);
		map(ctx, t, mouseX - left, mouseY - top);
		data(ctx, t);
		ctx.draw();
		ctx.getMatrices().pop();
		for (net.minecraft.client.gui.Drawable d : drawables()) d.render(ctx, mouseX, mouseY, delta);
	}

	private java.util.List<net.minecraft.client.gui.Drawable> drawables() {
		return children().stream().filter(e -> e instanceof net.minecraft.client.gui.Drawable).map(e -> (net.minecraft.client.gui.Drawable) e).toList();
	}

	private void map(DrawContext ctx, float t, float mx, float my) {
		boolean found = t > 1.1f;
		String at = client.player.getBlockX() + "  " + client.player.getBlockY() + "  " + client.player.getBlockZ();
		Ui.text(ctx, found ? tr("pilot", at) : tr("search"), MX, 20, found ? Ui.CYAN : t * 5 % 1 > .4f ? Ui.GOLD : Ui.DIM, .8f);
		Ui.text(ctx, tr("site", state.site().getX(), state.site().getY(), state.site().getZ()), MX, 30, settle() >= 1 && state.status() != Orbital.Status.NO_SITE ? Ui.PALE : Ui.DIM, .8f);
		ctx.draw();
		if (map != null) ctx.drawTexture(MAP, MX, MY, SIZE, SIZE, 0, 0, SPAN, SPAN, SPAN, SPAN);
		ctx.enableScissor(left + MX, top + MY, left + MX + SIZE, top + MY + SIZE);
		for (int i = 1; i < 8; i++) {
			Ui.rect(ctx, MX + i * SIZE / 8f, MY, .4f, SIZE, 0x305FD8FF);
			Ui.rect(ctx, MX, MY + i * SIZE / 8f, SIZE, .4f, 0x305FD8FF);
		}
		float sweep = MY + SIZE * (t * .45f % 1);
		Ui.quad(ctx, MX, sweep - 14, 0, MX, sweep, 0x405FD8FF, MX + SIZE, sweep, 0x405FD8FF, MX + SIZE, sweep - 14, 0);
		float px = px(client.player.getX() - .5), py = py(client.player.getZ() - .5), find = MathHelper.clamp(t / 1.1f, 0, 1), r = 90 * (1 - find) * (1 - find) + 7;
		int c = found ? Ui.CYAN : Ui.GOLD;
		Ui.arc(ctx, px, py, r, .8f, t * 120 % 360, t * 120 % 360 + 300, Ui.fade(c, .8f));
		if (!found) {
			Ui.line(ctx, MX, py, px - r, py, .5f, Ui.fade(c, .6f));
			Ui.line(ctx, px + r, py, MX + SIZE, py, .5f, Ui.fade(c, .6f));
			Ui.line(ctx, px, MY, px, py - r, .5f, Ui.fade(c, .6f));
			Ui.line(ctx, px, py + r, px, MY + SIZE, .5f, Ui.fade(c, .6f));
		}
		float yaw = client.player.getYaw() * MathHelper.RADIANS_PER_DEGREE, dx = -MathHelper.sin(yaw), dy = MathHelper.cos(yaw);
		Ui.quad(ctx, px + dx * 5, py + dy * 5, 0xFFFFFFFF, px - dx * 3 - dy * 3, py - dy * 3 + dx * 3, 0xFFFFFFFF, px - dx * 1.2f, py - dy * 1.2f, 0xFFFFFFFF, px - dx * 3 + dy * 3, py - dy * 3 - dx * 3, 0xFFFFFFFF);
		if (found && state.status() != Orbital.Status.NO_SITE && state.status() != Orbital.Status.NO_SKY) {
			float k = settle(), e = k * k * (3 - 2 * k), x = px(MathHelper.lerp(e, fromX, state.site().getX())), y = py(MathHelper.lerp(e, fromZ, state.site().getZ())), size = 6 + 26 * (1 - e);
			int red = sent != 0 ? Ui.GREEN : k >= 1 ? 0xFFFF5A40 : Ui.GOLD;
			for (int i = 0; i < 4; i++) Ui.arc(ctx, x, y, size, 1.2f, i * 90 + t * 60 % 90 + 12, i * 90 + t * 60 % 90 + 78, red);
			Ui.rect(ctx, x - 1, y - 1, 2, 2, red);
			Ui.line(ctx, x - size - 5, y, x - size - 1, y, .8f, red);
			Ui.line(ctx, x + size + 1, y, x + size + 5, y, .8f, red);
			Ui.line(ctx, x, y - size - 5, x, y - size - 1, .8f, red);
			Ui.line(ctx, x, y + size + 1, x, y + size + 5, .8f, red);
			if (k >= 1) Ui.text(ctx, String.format("%.0f m", Math.sqrt(client.player.getBlockPos().getSquaredDistance(state.site()))), x + 9, y + 5, red, .6f);
		}
		if (found && mx >= MX && my >= MY && mx < MX + SIZE && my < MY + SIZE) {
			Ui.rect(ctx, mx - 6, my, 12, .5f, 0xA0FFFFFF);
			Ui.rect(ctx, mx, my - 6, .5f, 12, 0xA0FFFFFF);
		}
		ctx.draw();
		ctx.disableScissor();
		Ui.line(ctx, MX, MY, MX + SIZE, MY, .5f, 0xA02F8FC0);
		Ui.line(ctx, MX, MY + SIZE, MX + SIZE, MY + SIZE, .5f, 0xA02F8FC0);
		Ui.line(ctx, MX, MY, MX, MY + SIZE, .5f, 0xA02F8FC0);
		Ui.line(ctx, MX + SIZE, MY, MX + SIZE, MY + SIZE, .5f, 0xA02F8FC0);
	}

	private void data(DrawContext ctx, float t) {
		Ui.panel(ctx, 182, 20, 148, 138, 5, 0x700A1C2A, 0x702F8FC0);
		Ui.text(ctx, SuitType.MK_44.title(), 188, 24, Ui.PALE, .9f);
		Ui.text(ctx, tr("carrier"), 188, 34, Ui.DIM, .65f);
		boolean there = state.status() != Orbital.Status.EMPTY && state.status() != Orbital.Status.LOCKED && !state.canReturn() || state.status() == Orbital.Status.INBOUND;
		Ui.model(ctx, there ? rig : null, there ? null : rig, 256, 128, 36, t * 28 % 360, 1, 0x3A6A80);
		for (int i = 0; i < 3; i++) Ui.arc(ctx, 256, 126, 26 + i * 3, .5f, 100 + i * 6, 260 - i * 6, Ui.fade(Ui.CYAN, .5f));
		gauge(ctx, 188, 134, tr("energy"), state.energy());
		gauge(ctx, 188, 145, tr("integrity"), state.integrity());
		Orbital.Status s = state.status();
		boolean good = s == Orbital.Status.READY || state.canReturn();
		Text line = sent != 0 ? tr("confirmed") : state.canReturn() ? tr("status.worn") : settle() < 1 ? tr("search") : tr("status." + s.name().toLowerCase(java.util.Locale.ROOT));
		Ui.wrap(ctx, line, 182, 188, 148, sent != 0 || good ? Ui.GREEN : s == Orbital.Status.INBOUND || s == Orbital.Status.SERVICING ? Ui.GOLD : Ui.RED, .8f);
	}

	private static void gauge(DrawContext ctx, float x, float y, Text name, int value) {
		Ui.text(ctx, name, x, y, Ui.DIM, .7f);
		Ui.bar(ctx, x + 46, y + 1, 64, 4, value / 100f, 16, value > 40 ? Ui.CYAN : value > 15 ? Ui.GOLD : Ui.RED);
		Ui.right(ctx, Text.literal(value + "%"), x + 136, y, Ui.PALE, .7f);
	}
}
