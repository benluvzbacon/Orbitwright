package dev.orbitwright.harness;

import dev.orbitwright.registry.ModAttachments;
import dev.orbitwright.suit.*;
import net.minecraft.client.option.Perspective;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import org.lwjgl.glfw.GLFW;

final class FlightTest extends Script {
	private final int part;

	FlightTest(int part) {
		this.part = part;
	}

	private double speed() {
		return call(() -> new Vec3d(me().getX() - me().prevX, me().getY() - me().prevY, me().getZ() - me().prevZ).length() * 20);
	}

	private int energy() {
		return pilot(p -> p.getAttachedOrElse(ModAttachments.ENERGY, 0));
	}

	private boolean flying() {
		return pilot(SuitFlag.FLYING::on);
	}

	private void doubleTap() {
		tap(GLFW.GLFW_KEY_SPACE);
		tap(GLFW.GLFW_KEY_SPACE);
		ticks(4);
	}

	@Override
	void play() {
		if (part == 1) limits();
		else if (part == 2) speeds();
		else basics();
	}

	private void basics() {
		create("flight", true, GameMode.SURVIVAL);
		cmd("time set 6000");
		doubleTap();
		check("no suit, no flight", !flying(), "");
		cmd("orbitwright suit @s mk_3");
		ticks(30);
		cmd("tp @s 0 -60 0 0 0");
		hold(GLFW.GLFW_KEY_SPACE, 2);
		ticks(20);
		check("single jump does not start flight", !flying(), "");
		doubleTap();
		check("double-tap Space takes off in survival", flying(), "");
		int e0 = energy();
		double y0 = me().getY();
		hold(GLFW.GLFW_KEY_SPACE, 30);
		double y1 = me().getY();
		check("Space ascends", y1 - y0 > 5, y1 - y0);
		ticks(30);
		double y2 = me().getY();
		check("holds altitude without input", Math.abs(me().getY() - y2) < 1, me().getY() - y2);
		ticks(10);
		shot("hud_idle_flight");
		look(0, 0);
		key(GLFW.GLFW_KEY_W, true);
		ticks(3);
		double s1 = speed();
		ticks(40);
		double s2 = speed();
		check("W accelerates smoothly to cruise speed", s1 < s2 * .7 && s2 > 12, s1 + " > " + s2 + " m/s");
		shot("hud_cruise");
		view(Perspective.THIRD_PERSON_BACK);
		ticks(3);
		hud(false);
		shot("cruise_3rd");
		key(GLFW.GLFW_KEY_LEFT_CONTROL, true);
		ticks(40);
		double s3 = speed();
		check("sprint key boosts", s3 > s2 * 1.4, s3 + " m/s");
		shot("boost_3rd");
		view(Perspective.FIRST_PERSON);
		hud(true);
		shot("boost_1st");
		key(GLFW.GLFW_KEY_LEFT_CONTROL, false);
		key(GLFW.GLFW_KEY_W, false);
		ticks(2);
		double c1 = speed();
		ticks(6);
		double c2 = speed();
		ticks(40);
		double c3 = speed();
		check("momentum fades gradually", c1 > c2 && c2 > c3 && c2 > 1 && c3 < 1.5, c1 + " > " + c2 + " > " + c3);
		look(0, -45);
		double ya = me().getY();
		hold(GLFW.GLFW_KEY_W, 20);
		check("looking up while flying forward climbs", me().getY() - ya > 3, me().getY() - ya);
		look(0, 0);
		ticks(20);
		tap(GLFW.GLFW_KEY_H);
		ticks(5);
		check("hover mode toggles", pilot(SuitFlag.HOVER::on), "");
		double hx = me().getX();
		hold(GLFW.GLFW_KEY_A, 25);
		check("strafing works in hover", Math.abs(me().getX() - hx) > 1, me().getX() - hx);
		shot("hud_hover");
		tap(GLFW.GLFW_KEY_H);
		check("flight uses energy", energy() < e0, e0 + " > " + energy());
		cmd("tp @s 0 -48 0 0 20");
		ticks(5);
		float hp = me().getHealth();
		key(GLFW.GLFW_KEY_LEFT_SHIFT, true);
		boolean down = until(160, () -> me().isOnGround());
		key(GLFW.GLFW_KEY_LEFT_SHIFT, false);
		ticks(10);
		check("Shift descends to a controlled landing", down && !flying() && me().getHealth() >= hp, "flying " + flying() + ", health " + hp + " > " + me().getHealth());
		double bx = me().getZ();
		look(0, 0);
		hold(GLFW.GLFW_KEY_W, 20);
		check("normal walking after landing", Math.abs(me().getZ() - bx) > 2 && Math.abs(me().getY() + 60) < .1, me().getZ() - bx);

	}

	private void limits() {
		create("limits", true, GameMode.SURVIVAL);
		cmd("time set 6000");
		cmd("orbitwright suit @s mk_3");
		ticks(30);
		float hp = me().getHealth();
		// emergency flight and empty reactor
		cmd("tp @s 0 40 0 0 60");
		boolean saved = until(200, () -> me().isOnGround() || SuitFlag.EMERGENCY.on(me()));
		double fall = me().getVelocity().y;
		shot("emergency");
		ticks(40);
		saved &= Math.abs(me().getVelocity().y) < .5 && !me().isOnGround() && fall < -.6;
		check("emergency thrusters stop a fall", saved && me().getHealth() > 0 && me().getHealth() >= hp - 6, "y " + me().getY() + " health " + me().getHealth() + " flying " + flying());
		until(20, () -> !SuitFlag.EMERGENCY.on(me()));
		tap(GLFW.GLFW_KEY_Z);
		cmd("tp @s 0 40 0 0 60");
		boolean again = until(200, () -> me().isOnGround() || SuitFlag.EMERGENCY.on(me())) && !me().isOnGround();
		tap(GLFW.GLFW_KEY_Z);
		ticks(4);
		check("Z takes over from them instead of switching off", again && flying() && !pilot(SuitFlag.EMERGENCY::on), flying());
		tap(GLFW.GLFW_KEY_Z);
		until(120, () -> me().isOnGround());
		cmd("orbitwright suit @s mk_2");
		pilot(p -> {
			SuitManager.consume(p, SuitManager.energy(p) - 700);
			return null;
		});
		cmd("tp @s 0 -40 0 0 0");
		ticks(2);
		if (!flying()) doubleTap();
		key(GLFW.GLFW_KEY_SPACE, true);
		ticks(12);
		shot("low_power");
		boolean dead = until(200, () -> SuitFlag.OFFLINE.on(me()));
		key(GLFW.GLFW_KEY_SPACE, false);
		ticks(3);
		shot("offline");
		check("empty reactor shuts the suit down", dead && !flying(), "energy " + energy());
		cmd("effect give @s minecraft:resistance 10 4 true");
		until(120, () -> me().isOnGround());
		boolean back = until(400, () -> !SuitFlag.OFFLINE.on(me()));
		check("suit restarts after recharging", back, "energy " + energy());

	}

	private void speeds() {
		create("speeds", true, GameMode.CREATIVE);
		double[] top = new double[SuitType.values().length];
		StringBuilder all = new StringBuilder();
		for (SuitType t : SuitType.values()) {
			if (flying()) tap(GLFW.GLFW_KEY_Z);
			cmd("tp @s 0 40 0 0 0");                                       // high enough that the emergency thrusters stay out of it
			cmd("orbitwright suit @s " + t.key);
			cmd("orbitwright charge @s");
			ticks(16);
			run(() -> me().getAbilities().flying = false);
			tap(GLFW.GLFW_KEY_Z);
			boolean f = until(20, this::flying);
			key(GLFW.GLFW_KEY_W, true);
			key(GLFW.GLFW_KEY_LEFT_CONTROL, true);
			if (t == SuitType.MK_1) key(GLFW.GLFW_KEY_SPACE, true);
			ticks(26);
			top[t.ordinal()] = f ? speed() : 0;
			key(GLFW.GLFW_KEY_W, false);
			key(GLFW.GLFW_KEY_LEFT_CONTROL, false);
			key(GLFW.GLFW_KEY_SPACE, false);
			all.append(t.key).append(' ').append(Math.round(top[t.ordinal()] * 10) / 10.0).append("  ");
		}
		boolean ok = true;
		for (double v : top) ok &= v > 4;
		check("every suit flies in creative, with its own speed", ok && top[SuitType.MK_44.ordinal()] < top[SuitType.MK_3.ordinal()] && top[SuitType.MK_85.ordinal()] > top[SuitType.MK_3.ordinal()], all);
	}
}
