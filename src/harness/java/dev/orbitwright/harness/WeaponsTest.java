package dev.orbitwright.harness;

import dev.orbitwright.client.hud.OwHud;
import dev.orbitwright.entity.PulsarBoltEntity;
import dev.orbitwright.registry.ModAttachments;
import dev.orbitwright.registry.ModBlocks;
import dev.orbitwright.registry.ModItems;
import dev.orbitwright.suit.*;
import net.minecraft.block.Blocks;
import net.minecraft.client.option.Perspective;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameMode;
import org.lwjgl.glfw.GLFW;

final class WeaponsTest extends Script {
	private final int part;

	WeaponsTest(int part) {
		this.part = part;
	}

	private int energy() {
		return pilot(p -> p.getAttachedOrElse(ModAttachments.ENERGY, 0));
	}

	private void wear(SuitType t) {
		cmd("clear @s");
		cmd("orbitwright suit @s " + t.key);
		ticks(4);
		cmd("orbitwright charge @s");
		ticks(26);
	}

	/** A strong dummy that stays where it is. */
	private void dummy(double x, double z, String type) {
		clearMobs();
		cmd("summon " + type + " " + x + " -60 " + z + " {NoAI:1b,PersistenceRequired:1b,Rotation:[180f,0f],Tags:[\"dummy\"],attributes:[{id:\"minecraft:generic.max_health\",base:1000}],Health:1000f}");
		ticks(4);
	}

	private void clearMobs() {
		world(w -> {
			java.util.List<net.minecraft.entity.Entity> l = new java.util.ArrayList<>();
			w.iterateEntities().forEach(l::add);
			for (var e : l) if (!(e instanceof net.minecraft.entity.player.PlayerEntity)) e.discard();
			return null;
		});
		ticks(2);
	}

	private float dummyHealth() {
		return world(w -> {
			for (var e : w.iterateEntities()) if (e.getCommandTags().contains("dummy") && e instanceof LivingEntity l && l.isAlive()) return l.getHealth();
			return -1f;
		});
	}

	private int bolts() {
		return call(() -> {
			int n = 0;
			for (var e : mc.world.getEntities()) if (e instanceof PulsarBoltEntity) n++;
			return n;
		});
	}

	@Override
	void play() {
		create("weapons", true, GameMode.SURVIVAL);
		cmd("time set 6000");
		cmd("tp @s 0.5 -60 0.5 0 0");
		if (part == 0) weapons();
		else if (part == 3) extras();
		else specials(part == 1 ? 0 : 5, part == 1 ? 5 : 10);
	}

	private void weapons() {
		tap(GLFW.GLFW_KEY_R);
		check("no suit, no pulsar", bolts() == 0, "");
		wear(SuitType.MK_3);
		check("helmet switches the HUD on", call(() -> OwHud.worn(me())), "");
		dummy(.5, 12.5, "minecraft:iron_golem");
		lookAt(.5, -58.6, 12.5);
		ticks(6);
		shot("hud_target");
		tap(GLFW.GLFW_KEY_G);
		ticks(6);
		check("target lock", pilot(p -> p.getAttachedOrElse(ModAttachments.TARGET, -1)) >= 0, "");
		shot("hud_locked");
		int e0 = energy();
		float h0 = dummyHealth();
		key(GLFW.GLFW_KEY_R, true);
		ticks(2);
		key(GLFW.GLFW_KEY_R, false);
		int seen = 0;                                          // it is in the air for a few ticks only: look at each of them
		for (int i = 0; i < 8 && seen == 0; i++) {
			ticks(1);
			seen = bolts();
		}
		shot("shot_right");
		ticks(12);
		float h1 = dummyHealth();
		check("right pulsar: visible bolt, damage, energy", seen > 0 && h1 < h0 && energy() < e0, "bolts " + seen + ", health " + h0 + " > " + h1 + ", energy " + e0 + " > " + energy());
		key(GLFW.GLFW_KEY_V, true);
		ticks(34);
		check("holding charges the left hand", pilot(SuitFlag.CHARGE_LEFT::on), "");
		shot("charge_left");
		key(GLFW.GLFW_KEY_V, false);
		ticks(14);
		float h2 = dummyHealth();
		check("charged shot hits harder", h1 - h2 > (h0 - h1) * 1.8, (h0 - h1) + " vs " + (h1 - h2));
		key(GLFW.GLFW_KEY_R, true);
		key(GLFW.GLFW_KEY_V, true);
		ticks(20);
		shot("charge_both");
		view(Perspective.THIRD_PERSON_FRONT);
		hud(false);
		ticks(2);
		shot("charge_both_3rd");
		view(Perspective.FIRST_PERSON);
		hud(true);
		key(GLFW.GLFW_KEY_R, false);
		key(GLFW.GLFW_KEY_V, false);
		ticks(20);

		cmd("orbitwright charge @s");
		float u0 = dummyHealth();
		int ue = energy();
		key(GLFW.GLFW_KEY_B, true);
		ticks(20);
		shot("corebeam_charge");
		ticks(28);
		check("corebeam fires after charging", pilot(SuitFlag.COREBEAM_FIRE::on), "");
		shot("corebeam_1st");
		view(Perspective.THIRD_PERSON_BACK);
		hud(false);
		run(() -> me().setYaw(20));
		ticks(3);
		shot("corebeam_3rd");
		run(() -> me().setYaw(0));
		view(Perspective.FIRST_PERSON);
		hud(true);
		ticks(20);
		key(GLFW.GLFW_KEY_B, false);
		ticks(5);
		check("corebeam damage and heavy energy use", dummyHealth() < u0 - 20 && energy() < ue - 5000, u0 + " > " + dummyHealth() + ", energy " + ue + " > " + energy());

		// environment
		clearMobs();
		cmd("fill -3 -60 10 3 -56 10 minecraft:glass");
		ticks(3);
		lookAt(.5, -58.4, 10);
		hold(GLFW.GLFW_KEY_R, 34);
		ticks(12);
		int holes = world(w -> {
			int n = 0;
			for (BlockPos b : BlockPos.iterate(-3, -60, 10, 3, -56, 10)) if (w.getBlockState(b).isAir()) n++;
			return n;
		});
		check("pulsars break blocks in the world", holes > 0, holes + " blocks");
		cmd("fill -3 -60 10 3 -56 10 minecraft:air");

	}

	private void specials(int from, int to) {
		dev.orbitwright.config.OwConfig.get().abilityCooldown = 0;
		for (int n = from; n < to; n++) {
			SuitType t = SuitType.values()[n];
			wear(t);
			dummy(.5, t.special() == Ability.GROUND_SLAM ? 4.5 : t.special() == Ability.DISPATCH ? 3.5 : t.special() == Ability.FLAMETHROWER ? 4.5 : 9.5, t.special() == Ability.MISSILES || t.special() == Ability.SENTRY ? "minecraft:husk" : "minecraft:iron_golem");
			lookAt(.5, -58.8, 9.5);
			float a = dummyHealth();
			int en = energy();
			String detail = t.special().name();
			boolean ok;
			switch (t.special()) {
				case FLAMETHROWER, WRIST_LASER -> {
					key(GLFW.GLFW_KEY_Y, true);
					ticks(25);
					shot("special_" + t.key);
					key(GLFW.GLFW_KEY_Y, false);
					ok = dummyHealth() < a;
				}
				case AFTERBURNER -> {
					tap(GLFW.GLFW_KEY_Z);
					ticks(3);
					look(0, -20);
					double z = me().getZ();
					tap(GLFW.GLFW_KEY_Y);
					ticks(8);
					shot("special_" + t.key);
					ok = me().getZ() - z > 8;
					detail += " moved " + (me().getZ() - z);
					ticks(8);
					tap(GLFW.GLFW_KEY_Z);
					cmd("effect give @s minecraft:slow_falling 3 0 true");
					cmd("tp @s 0.5 -60 0.5 0 0");
				}
				case SUITCASE -> {
					tap(GLFW.GLFW_KEY_Y);
					until(400, () -> !dev.orbitwright.cinema.Deployments.busy(me()) && SuitLoadout.of(me()).isEmpty());
					ticks(3);
					boolean folded = pilot(p -> SuitLoadout.of(p).isEmpty() && p.getInventory().containsAny(s -> s.isOf(ModItems.SUITCASE)));
					shot("special_" + t.key);
					view(Perspective.THIRD_PERSON_FRONT);
					ticks(3);
					shot("special_" + t.key + "_case");
					view(Perspective.FIRST_PERSON);
					run(() -> {
						for (int i = 0; i < 9; i++) if (me().getInventory().getStack(i).isOf(ModItems.SUITCASE)) me().getInventory().selectedSlot = i;
					});
					ticks(3);
					look(0, -30);
					use();
					until(600, () -> SuitLoadout.of(me()).suit() == SuitType.MK_5 && !dev.orbitwright.cinema.Deployments.busy(me()));
					boolean back = pilot(p -> SuitLoadout.of(p).suit() == SuitType.MK_5);
					ok = folded && back;
					detail += " folded " + folded + " unfolded " + back;
				}
				case DISPATCH -> {
					tap(GLFW.GLFW_KEY_Y);
					ticks(12);
					shot("special_" + t.key);
					int worn = worn();
					ok = dummyHealth() < a;
					ticks(40);                                                    // sections fall to the ground, then come back on the recall key
					tap(GLFW.GLFW_KEY_J);
					until(200, () -> SuitLoadout.of(me()).pieces().stream().noneMatch(net.minecraft.item.ItemStack::isEmpty));
					int again = worn();
					ok = (ok || dummyHealth() < a) && again == 6;
					ok &= worn == 0;
					detail += " worn " + worn + " then " + again;
				}
				case NANO_SHIELD -> {
					tap(GLFW.GLFW_KEY_Y);
					ticks(12);
					shot("special_" + t.key);
					float hp = pilot(p -> p.getHealth());
					pilot(p -> p.damage(p.getDamageSources().mobAttack(w(p)), 8));
					ticks(3);
					ok = pilot(p -> p.getHealth()) >= hp;
					detail += " health " + hp + " > " + pilot(p -> p.getHealth());
					tap(GLFW.GLFW_KEY_Y);
				}
				case ENERGY_BLADE -> {
					double d0 = pilot(p -> p.getAttributeValue(EntityAttributes.GENERIC_ATTACK_DAMAGE));
					tap(GLFW.GLFW_KEY_Y);
					ticks(14);
					shot("special_" + t.key);
					double d1 = pilot(p -> p.getAttributeValue(EntityAttributes.GENERIC_ATTACK_DAMAGE));
					ok = d1 > d0;
					detail += " melee " + d0 + " > " + d1;
					tap(GLFW.GLFW_KEY_Y);
				}
				default -> {
					tap(GLFW.GLFW_KEY_Y);
					ticks(6);
					shot("special_" + t.key);
					ticks(34);
					ok = dummyHealth() < a;
					if (t.special() == Ability.SENTRY) tap(GLFW.GLFW_KEY_Y);
				}
			}
			check("special " + t.key, ok, detail + ", dummy " + a + " > " + dummyHealth() + ", energy " + en + " > " + energy());
			ticks(5);
			cmd("tp @s 0.5 -60 0.5 0 0");
		}

	}

	private void extras() {
		wear(SuitType.MK_43);
		tap(GLFW.GLFW_KEY_N);
		ticks(20);
		check("open faceplate hides the HUD", call(() -> !OwHud.worn(me())), "");
		shot("faceplate_1st");
		view(Perspective.THIRD_PERSON_FRONT);
		hud(false);
		ticks(3);
		shot("faceplate_3rd");
		view(Perspective.FIRST_PERSON);
		hud(true);
		tap(GLFW.GLFW_KEY_N);
		cmd("setblock 6 -60 3 orbitwright:charging_station[facing=north]");
		ticks(3);
		cmd("tp @s 6.5 -60 1 0 0");
		lookAt(6.5, -59.9, 3.3);
		use();
		ticks(20);
		int left = worn();
		shot("station_holds_suit");
		cmd("tp @s -10 -60 -14 0 0");
		ticks(10);
		view(Perspective.THIRD_PERSON_BACK);
		tap(GLFW.GLFW_KEY_J);
		ticks(14);
		shot("recall_flying");
		until(200, () -> SuitLoadout.of(me()).pieces().stream().noneMatch(net.minecraft.item.ItemStack::isEmpty));
		ticks(20);
		view(Perspective.FIRST_PERSON);
		check("recall brings the suit from the station", left == 0 && worn() == 6, left + " worn while parked, " + worn() + " after recall");

		wear(SuitType.MK_44);
		cmd("tp @s 0.5 -60 0.5 0 0");
		double scale = pilot(p -> (double) p.getScale());
		dummy(.5, 4.2, "minecraft:iron_golem");
		lookAt(.5, -58.4, 4.2);
		ticks(20);
		shot("mammoth_hud");
		float b0 = dummyHealth();
		mouse(0, true);
		ticks(3);
		mouse(0, false);
		ticks(6);
		shot("mammoth_punch");
		check("Mammoth is larger and hits hard", scale > 1.4 && b0 - dummyHealth() > 14, "scale " + scale + ", punch " + (b0 - dummyHealth()));
		pilot(p -> {
			SuitManager.setLoadout(p, SuitLoadout.EMPTY);
			return null;
		});
		ticks(5);
		check("removing the suit restores the player", pilot(p -> (double) p.getScale()) == 1.0 && call(() -> !OwHud.worn(me())), "scale " + pilot(p -> (double) p.getScale()) + ", worn " + worn());
	}

	private static LivingEntity w(net.minecraft.server.network.ServerPlayerEntity p) {
		for (var e : p.getServerWorld().iterateEntities()) if (e instanceof LivingEntity l && l.getCommandTags().contains("dummy")) return l;
		throw new IllegalStateException("no attacker");
	}
}
