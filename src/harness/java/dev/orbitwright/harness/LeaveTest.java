package dev.orbitwright.harness;

import dev.orbitwright.space.Voyage;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Leaves the game in the middle of fast travel, while chunks are dropped, wanted again and still being made. Closing the world must never take long. */
final class LeaveTest extends Script {
	private final int seed;

	LeaveTest(int seed) {
		this.seed = seed;
	}

	private void jump(RegistryKey<World> to, Vec3d at) {
		server(s -> {
			ServerWorld w = s.getWorld(to);
			s.getPlayerManager().getPlayerList().getFirst().teleport(w, at.x, at.y, at.z, 0, 20);
			return null;
		});
	}

	@Override
	void play() {
		Random random = new Random(seed);
		create(scenario, false, GameMode.SPECTATOR, true);
		List<Long> took = new ArrayList<>();
		for (int round = 0; round < 7; round++) {
			if (round > 0) load(scenario);
			ticks(5);
			Vec3d a = new Vec3d(random.nextInt(8000) - 4000, 300, random.nextInt(8000) - 4000), b = a.add(random.nextInt(300) + 160, 0, random.nextInt(300));
			for (int i = 0; i < 10; i++) {
				switch ((round + seed) % 4) {
					case 0 -> jump(Voyage.MOON, i % 2 == 0 ? a : b);
					case 1 -> jump(World.OVERWORLD, i % 2 == 0 ? a : b);
					case 2 -> jump(Voyage.DEEP, Voyage.point(i % 2 == 0 ? .5 : .985));
					default -> jump(i % 2 == 0 ? Voyage.MOON : World.OVERWORLD, a);
				}
				ticks(1 + random.nextInt(9));
			}
			long from = System.currentTimeMillis();
			mc.execute(() -> {
				mc.world.disconnect();
				mc.disconnect(new TitleScreen());
			});
			sleep(1500);
			while (!call(() -> mc.world == null && mc.getServer() == null && mc.currentScreen instanceof TitleScreen)) sleep(50);
			took.add((System.currentTimeMillis() - from) / 1000);
		}
		check("leaving in the middle of fast travel, seven times", took.stream().allMatch(t -> t < 20), took + " s");
	}
}
