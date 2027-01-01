package dev.orbitwright.harness;

import dev.orbitwright.config.OwConfig;
import dev.orbitwright.suit.Icing;
import dev.orbitwright.suit.SuitFlag;
import net.minecraft.client.option.Perspective;
import net.minecraft.world.GameMode;
import org.lwjgl.glfw.GLFW;

/** Ice on the armour: how it looks in every stage, how it grows, what it does, how it melts, and who is safe from it. */
final class IceTest extends Script {
	private final String part;

	IceTest(String part) {
		this.part = part;
	}

	@Override
	void play() {
		create("ice_" + part, true, GameMode.CREATIVE);
		cmd("gamerule doDaylightCycle false");
		cmd("gamerule doMobSpawning false");
		cmd("gamerule doWeatherCycle false");
		cmd("time set 4000");
		ticks(5);
		if (part.equals("look")) looks();
		else rules();
	}

	private void looks() {
		server(s -> OwConfig.get().weather.icing = .0001);
		cmd("orbitwright suit @s mk_2");
		hud(false);
		cmd("tp @s 0 -60 0 200 6");
		ticks(40);
		view(Perspective.THIRD_PERSON_FRONT);
		int[] levels = {0, 18, 42, 68, 100};
		for (int i = 0; i < 5; i++) {
			cmd("orbitwright ice @s " + levels[i]);
			ticks(50);
			shot("stage_" + i);
		}
		view(Perspective.THIRD_PERSON_BACK);
		ticks(10);
		shot("back");
		view(Perspective.FIRST_PERSON);
		hud(true);
		ticks(10);
		for (int i = 1; i < 5; i++) {
			cmd("orbitwright ice @s " + levels[i]);
			ticks(40);
			shot("visor_" + i);
		}
		hud(false);
		cmd("orbitwright suit @s mk_3");
		view(Perspective.THIRD_PERSON_FRONT);
		cmd("orbitwright ice @s 100");
		ticks(50);
		shot("mk_3");
	}

	private float level() {
		return pilot(Icing::level);
	}

	private double cruise() {
		cmd("tp @s 0 300 0 0 0");
		ticks(4);
		if (!SuitFlag.FLYING.on(me())) tap(GLFW.GLFW_KEY_Z);
		ticks(6);
		key(GLFW.GLFW_KEY_W, true);
		ticks(50);
		double v = me().getVelocity().horizontalLength();
		key(GLFW.GLFW_KEY_W, false);
		ticks(20);
		return v;
	}

	private void rules() {
		// the real speed first: a quarter of a minute has to leave a little frost, not more
		cmd("orbitwright suit @s mk_2");
		cmd("orbitwright charge @s");
		cmd("tp @s 0 300 0 0 0");
		ticks(4);
		if (!SuitFlag.FLYING.on(me())) tap(GLFW.GLFW_KEY_Z);
		ticks(200);
		float slow = level();
		check("it builds up slowly", slow > .02f && slow < .35f, slow + " after ten seconds at " + pilot(Icing::temperature) + " degrees");
		shot("cold");
		server(s -> OwConfig.get().weather.icing = 12);
		int[] seen = new int[5];
		until(600, () -> {
			seen[Icing.Stage.of(level()).ordinal()]++;
			return level() > .93f || !SuitFlag.FLYING.on(me());
		});
		check("it goes through all stages", seen[1] > 0 && seen[2] > 0 && seen[3] > 0 && seen[4] > 0, java.util.Arrays.toString(seen));
		boolean failed = until(200, () -> !SuitFlag.FLYING.on(me()));
		check("frozen thrusters fail", failed, level());
		server(s -> OwConfig.get().weather.icing = .0001);
		cmd("orbitwright ice @s 0");
		double clean = cruise();
		cmd("orbitwright ice @s 75");
		ticks(5);
		double iced = cruise();
		check("ice makes it slower", iced < clean * .85 && iced > clean * .4, clean + " > " + iced);
		// down in the warmth it melts
		server(s -> OwConfig.get().weather.icing = 4);
		cmd("tp @s 0 -60 0 0 0");
		ticks(5);
		float before = level();
		ticks(40);
		shot("melting");
		boolean gone = until(900, () -> level() <= 0);
		check("it melts on warm ground", before > .5f && gone, before + " > " + level());
		check("no flag is left", !pilot(SuitFlag.ICING::on), "");
		// it is saved
		server(s -> OwConfig.get().weather.icing = .0001);
		cmd("orbitwright ice @s 50");
		ticks(5);
		quitToTitle();
		load("ice_rules");
		ticks(20);
		check("it is still there after loading the world", Math.abs(level() - .5f) < .03f, level());
		// other suits
		server(s -> OwConfig.get().weather.icing = 12);
		for (String suit : new String[]{"mk_1", "mk_3", "mk_43", "mk_85"}) {
			cmd("orbitwright ice @s 0");
			cmd("orbitwright suit @s " + suit);
			cmd("tp @s 0 300 0 0 0");
			ticks(4);
			cmd("effect give @s levitation 20 0 true");
			ticks(220);
			float l = level(), most = 1 - Icing.proof(dev.orbitwright.suit.SuitType.valueOf(suit.toUpperCase(java.util.Locale.ROOT)));
			check(suit + " only ices up as far as it can", l <= most + .01f && (most == 0 ? l == 0 : l > most * .5f), l + " of " + most);
		}
		server(s -> OwConfig.get().weather.icing = 1);
	}
}
