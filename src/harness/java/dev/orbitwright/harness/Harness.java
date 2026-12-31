package dev.orbitwright.harness;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;

import java.util.Map;
import java.util.function.Supplier;

/** Runs the scenario named by -Dow.scenario in the live client, writes a report and quits. */
public class Harness implements ClientModInitializer {
	static volatile long ticks;
	private static boolean started;
	private static final Map<String, Supplier<Script>> SCENARIOS = Scenarios.all();

	@Override
	public void onInitializeClient() {
		String name = System.getProperty("ow.scenario", "");
		// the book would lie in the way of every other scenario
		dev.orbitwright.config.OwConfig.get().giveQuestBook = dev.orbitwright.config.OwConfig.get().hud.questTracker = name.startsWith("quest");
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			ticks++;
			if (started || mc.getOverlay() != null || mc.currentScreen == null || ticks < 20) return;
			started = true;
			Script s = SCENARIOS.get(name).get();
			Thread t = new Thread(() -> s.execute(name), "scenario-" + name);
			t.setDaemon(true);
			t.start();
		});
	}

	static MinecraftClient mc() {
		return MinecraftClient.getInstance();
	}
}
