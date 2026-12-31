package dev.orbitwright.harness;

import dev.orbitwright.cinema.Deployment;
import dev.orbitwright.cinema.Sequence;
import dev.orbitwright.client.cinema.Cinema;
import dev.orbitwright.registry.ModAttachments;
import dev.orbitwright.suit.SuitType;
import net.minecraft.client.option.Perspective;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;

import java.lang.reflect.Field;
import java.util.List;

/** A gantry suit-up photographed every few ticks at exactly known moments, in a dark hall with lamps: only pictures, for looking at. */
final class ReelTest extends Script {
	private static final BlockPos AT = new BlockPos(0, -60, 0);
	private final SuitType suit;
	private final int every;
	private final boolean inside;

	ReelTest(SuitType suit, int every, boolean inside) {
		this.suit = suit;
		this.every = every;
		this.inside = inside;
	}

	@Override
	void play() throws Exception {
		create("reel", true, GameMode.CREATIVE);
		cmd("time set 18000");
		cmd("fill -13 -61 -9 13 -52 17 minecraft:gray_concrete hollow");
		cmd("fill -12 -61 -8 12 -61 16 minecraft:polished_deepslate");
		for (int x = -12; x <= 12; x += 3) {
			cmd("fill " + x + " -57 -9 " + (x + 1) + " -56 -9 minecraft:sea_lantern");
			cmd("fill " + x + " -57 17 " + (x + 1) + " -56 17 minecraft:sea_lantern");
		}
		for (int z = -6; z <= 14; z += 4) cmd("fill -13 -57 " + z + " -13 -56 " + (z + 1) + " minecraft:sea_lantern");
		for (int z = -6; z <= 14; z += 4) cmd("fill 13 -57 " + z + " 13 -56 " + (z + 1) + " minecraft:sea_lantern");
		cmd("tp @s 0.5 -60 5.5 180 0");
		DressTest.fill(this, AT, suit);
		cmd("tp @s 0.5 -60 3.6 180 0");
		view(Perspective.FIRST_PERSON);
		if (inside) run(() -> dev.orbitwright.config.OwConfig.get().hud.cinematicCamera = false);
		ticks(20);
		Sequence s = Sequence.of(Deployment.Kind.GANTRY, suit);
		Field time = Cinema.class.getDeclaredField("time");
		time.setAccessible(true);
		run(() -> me().setAttached(ModAttachments.DEPLOYMENT, new Deployment(Deployment.Kind.GANTRY, suit, me().getWorld().getTime(), 63, AT, new Vec3d(.5, -59.5375, .5), 0, List.of())));
		ticks(1);
		int now = 1;
		for (int at = every; at < s.end - 1; at += every) {
			while (now < at) {
				int t = now;
				run(() -> {
					try {
						time.setInt(Cinema.of(me()), t);
					} catch (IllegalAccessException e) {
						throw new RuntimeException(e);
					}
				});
				ticks(1);
				now++;
			}
			shot(String.format("%03d", at));
		}
		run(() -> me().removeAttached(ModAttachments.DEPLOYMENT));
		ticks(3);
		check("photographed", true, s.end);
	}
}
