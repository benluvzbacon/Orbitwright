package dev.orbitwright.harness;

import dev.orbitwright.config.OwConfig;
import dev.orbitwright.net.OwNetworking;
import dev.orbitwright.suit.*;
import net.minecraft.entity.LivingEntity;
import net.minecraft.world.GameMode;
import org.lwjgl.glfw.GLFW;

/** Suit quirks (icing, lightning) and whether every gameplay setting really changes the game. */
final class RulesTest extends Script {
	private final boolean quirks;

	RulesTest(boolean quirks) {
		this.quirks = quirks;
	}

	private int energy() {
		return pilot(SuitManager::energy);
	}

	private void config(java.util.function.Consumer<OwConfig> c) {
		server(s -> {
			c.accept(OwConfig.get());
			OwNetworking.syncConfig(s);
			return null;
		});
		ticks(5);
	}

	/** Boost speed in blocks per second after a second and a half of flying from standstill. */
	private double fly() {
		cmd("tp @s 0.5 0 0.5 0 0");
		if (!SuitFlag.FLYING.on(me())) tap(GLFW.GLFW_KEY_Z);
		ticks(12);
		look(0, 0);
		key(GLFW.GLFW_KEY_W, true);
		ticks(50);
		double v = call(() -> me().getVelocity().horizontalLength() * 20);
		key(GLFW.GLFW_KEY_W, false);
		ticks(25);
		return v;
	}

	private float shot() {
		cmd("tp @s 0.5 -60 0.5 0 0");
		if (SuitFlag.FLYING.on(me())) tap(GLFW.GLFW_KEY_Z);
		world(w -> {
			java.util.List<net.minecraft.entity.Entity> l = new java.util.ArrayList<>();
			w.iterateEntities().forEach(l::add);
			for (var e : l) if (!(e instanceof net.minecraft.entity.player.PlayerEntity)) e.discard();
			return null;
		});
		cmd("summon iron_golem 0.5 -60 8.5 {NoAI:1b,Tags:[\"dummy\"],attributes:[{id:\"generic.max_health\",base:1000}],Health:1000f}");
		ticks(15);
		lookAt(.5, -58.7, 8.5);
		tap(GLFW.GLFW_KEY_R);
		ticks(25);
		return world(w -> {
			for (var e : w.iterateEntities()) if (e.getCommandTags().contains("dummy") && e instanceof LivingEntity l) return 1000 - l.getHealth();
			return -1f;
		});
	}

	@Override
	void play() {
		create(quirks ? "quirks" : "rules", true, GameMode.SURVIVAL);
		cmd("time set 6000");
		if (quirks) quirks();
		else settings();
	}

	private void settings() {
		cmd("orbitwright suit @s mk_3");
		ticks(20);
		double v1 = fly();
		config(c -> c.flightSpeed = .5);
		double v2 = fly();
		config(c -> c.flightSpeed = 1);
		check("setting: flight speed", v2 < v1 * .65 && v2 > 1, v1 + " > " + v2);
		float d1 = shot();
		config(c -> c.pulsarDamage = 2);
		float d2 = shot();
		config(c -> c.pulsarDamage = 1);
		check("setting: weapon damage", d1 > 0 && d2 > d1 * 1.7, d1 + " > " + d2);
		int c1 = pilot(SuitManager::capacity);
		config(c -> c.reactorCapacity = 2);
		int c2 = pilot(SuitManager::capacity);
		config(c -> c.reactorCapacity = 1);
		check("setting: reactor capacity", c2 == 2 * c1, c1 + " > " + c2);
		config(c -> c.reactorRecharge = 0);
		int used1 = pilot(p -> {
			int e = SuitManager.energy(p);
			SuitManager.consume(p, 1000);
			return e - SuitManager.energy(p);
		});
		config(c -> c.energyConsumption = .5);
		int used2 = pilot(p -> {
			int e = SuitManager.energy(p);
			SuitManager.consume(p, 1000);
			return e - SuitManager.energy(p);
		});
		int e0 = energy();
		ticks(100);
		int e1 = energy();
		config(c -> {
			c.energyConsumption = 1;
			c.reactorRecharge = 1;
		});
		ticks(80);
		check("setting: energy consumption", used1 == 1000 && used2 == 500, used1 + " > " + used2);
		check("setting: reactor recharge", e1 == e0 && energy() > e1, e0 + " > " + e1 + " > " + energy());

	}

	private void quirks() {
		ticks(80);                                                         // the game refuses all damage in the first three seconds after joining
		cmd("orbitwright suit @s mk_85");
		cmd("tp @s 0.5 -60 0.5");
		pilot(p -> {
			SuitManager.consume(p, 400_000);
			p.setHealth(20);
			return null;
		});
		ticks(5);
		int low = energy();
		cmd("summon lightning_bolt 0.5 -60 0.5");
		ticks(60);
		int high = energy();
		check("MK 85 absorbs lightning", high > low + 60_000 && pilot(LivingEntity::getHealth) == 20f, low + " > " + high + ", health " + pilot(LivingEntity::getHealth));

		// MK 2 freezes at height, MK 3 does not
		server(s -> dev.orbitwright.config.OwConfig.get().weather.icing = 9);
		for (String suit : new String[]{"mk_3", "mk_2"}) {
			cmd("orbitwright suit @s " + suit);
			cmd("tp @s 0.5 250 0.5 0 0");
			ticks(4);
			if (!SuitFlag.FLYING.on(me())) tap(GLFW.GLFW_KEY_Z);
			ticks(140);
			boolean icing = pilot(SuitFlag.ICING::on);
			shot("height_" + suit);
			boolean fell = until(240, () -> !SuitFlag.FLYING.on(me()));
			if (suit.equals("mk_3")) check("gold-titanium suit does not freeze", !icing && !fell, "");
			else {
				check("MK 2 ices up and its thrusters fail", icing && fell, "icing " + icing + ", fell " + fell);
				boolean saved = until(600, () -> SuitFlag.FLYING.on(me()) || me().isOnGround());
				check("MK 2 restarts once it has thawed", saved && pilot(LivingEntity::isAlive), "y " + me().getY() + ", health " + pilot(LivingEntity::getHealth));
			}
		}
	}
}
