package dev.orbitwright.client.screen;

import dev.orbitwright.block.entity.StabilizerBlockEntity;
import dev.orbitwright.block.entity.StabilizerBlockEntity.State;
import dev.orbitwright.client.multiverse.Other;
import dev.orbitwright.multiverse.Incursion;
import dev.orbitwright.screen.MachineScreenHandlers;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

/** Keep the needle in the green with the two buttons or the keys A and D, until the lock is complete. */
public final class StabilizerScreen extends OwScreen<MachineScreenHandlers.Panel> {
	private final StabilizerBlockEntity be;
	private float needle;
	private final float[] trace = new float[90];
	private int at;
	private long sampled;

	public StabilizerScreen(MachineScreenHandlers.Panel handler, PlayerInventory inv, Text title) {
		super(handler, inv, title, 300, 196);
		be = (StabilizerBlockEntity) handler.machine;
	}

	private boolean running() {
		return be.state() == State.RUNNING;
	}

	@Override
	protected void init() {
		super.init();
		button(10, 172, 60, 17, () -> Text.literal("◀  A"), 0x5FD8FF, this::running, () -> true, () -> press(StabilizerBlockEntity.LEFT));
		button(212, 172, 60, 17, () -> Text.literal("D  ▶"), 0x5FD8FF, this::running, () -> true, () -> press(StabilizerBlockEntity.RIGHT));
		button(86, 172, 110, 17, () -> tr(running() ? "stabilizer.stop" : "stabilizer.start"), 0xFFC860, () -> true, () -> running() || be.state() == State.IDLE && Other.here() != null && Other.here().running() && be.stored() >= StabilizerBlockEntity.CAPACITY / 4, () -> press(StabilizerBlockEntity.TOGGLE));
	}

	@Override
	public boolean keyPressed(int key, int scan, int mods) {
		if (running() && (key == GLFW.GLFW_KEY_A || key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_D || key == GLFW.GLFW_KEY_RIGHT)) {
			press(key == GLFW.GLFW_KEY_A || key == GLFW.GLFW_KEY_LEFT ? StabilizerBlockEntity.LEFT : StabilizerBlockEntity.RIGHT);
			return true;
		}
		return super.keyPressed(key, scan, mods);
	}

	@Override
	protected void draw(DrawContext ctx, float mx, float my, float delta) {
		box(ctx, 5, 19, 272, 102, tr("stabilizer.resonance"));
		float cx = 141, cy = 112, r = 74, good = StabilizerBlockEntity.GOOD, bad = StabilizerBlockEntity.BAD;
		needle += ((running() ? be.swing(delta) : 0) - needle) * .4f;
		// the scale covers 120 degrees around the top
		float[][] zones = {{-1.2f, -bad, 0}, {-bad, -good, 1}, {-good, good, 2}, {good, bad, 1}, {bad, 1.2f, 0}};
		for (float[] z : zones) Ui.arc(ctx, cx, cy, r, 6, z[0] * 50 + .6f, z[1] * 50 - .6f, Ui.fade(z[2] == 0 ? Ui.RED : z[2] == 1 ? Ui.GOLD : Ui.GREEN, running() ? .85f : .3f));
		for (int i = -6; i <= 6; i++) {
			double a = Math.toRadians(270 + i * 10);
			Ui.line(ctx, cx + (float) Math.cos(a) * (r - 9), cy + (float) Math.sin(a) * (r - 9), cx + (float) Math.cos(a) * (r - (i % 3 == 0 ? 15 : 12)), cy + (float) Math.sin(a) * (r - (i % 3 == 0 ? 15 : 12)), .8f, 0x905FD8FF);
		}
		double a = Math.toRadians(270 + needle * 50);
		int c = Math.abs(needle) < good ? Ui.GREEN : Math.abs(needle) < bad ? Ui.GOLD : Ui.RED;
		Ui.line(ctx, cx, cy, cx + (float) Math.cos(a) * (r - 4), cy + (float) Math.sin(a) * (r - 4), 1.8f, running() ? c : 0xFF406878);
		Ui.arc(ctx, cx, cy, 5, 2, 0, 360, Ui.PALE);
		// the last seconds
		if (System.nanoTime() - sampled > 50_000_000L) {
			sampled = System.nanoTime();
			trace[at = (at + 1) % trace.length] = running() ? be.swing(0) : 0;
		}
		for (int side = 0; side < 2; side++) for (int i = 1; i < 44; i++) {
			float x = side == 0 ? 12 + i * 1.1f : 222 + i * 1.1f, v0 = trace[Math.floorMod(at - 88 + i + side * 44, 90)], v1 = trace[Math.floorMod(at - 87 + i + side * 44, 90)];
			Ui.line(ctx, x, 70 - v0 * 30, x + 1.1f, 70 - v1 * 30, .9f, Ui.fade(Ui.CYAN, .35f + .55f * (i + side * 44) / 88f));
		}
		box(ctx, 5, 124, 272, 44, null);
		Ui.text(ctx, tr("stabilizer.lock"), 11, 129, Ui.DIM, .75f);
		Ui.bar(ctx, 52, 128.5f, 180, 6, be.lock() / 100, 36, Ui.GREEN);
		Ui.right(ctx, Text.literal(MathHelper.floor(be.lock()) + " %"), 271, 128.5f, Ui.GREEN, .8f);
		Ui.text(ctx, tr("stabilizer.heat"), 11, 140, Ui.DIM, .75f);
		Ui.bar(ctx, 52, 139.5f, 180, 6, be.heat() / 100, 36, be.heat() > 60 ? Ui.RED : Ui.GOLD);
		Ui.right(ctx, Text.literal(MathHelper.floor(be.heat()) + " %"), 271, 139.5f, be.heat() > 60 ? Ui.RED : Ui.GOLD, .8f);
		Incursion i = Other.here();
		Text say = be.state() == State.COOLING ? tr("stabilizer.cooling", (StabilizerBlockEntity.COOL - be.time()) / 20) : be.state() == State.DONE ? tr("stabilizer.done") : running() ? tr("stabilizer.help") : i == null || !i.running() ? tr("stabilizer.nothing") : be.stored() < StabilizerBlockEntity.CAPACITY / 4 ? tr("stabilizer.power", Ui.number(StabilizerBlockEntity.CAPACITY / 4)) : tr("stabilizer.ready", i.target.designation);
		Ui.fit(ctx, say, 11, 154, 260, be.state() == State.COOLING ? Ui.RED : Ui.PALE, .8f);
		power(ctx, 283, 21, 8, 168, be.stored(), be.capacity(), mx, my);
	}
}
