package dev.orbitwright.harness;

import dev.orbitwright.item.SuitPieceItem;
import dev.orbitwright.suit.SuitLoadout;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitWear;
import net.minecraft.client.option.Perspective;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.projectile.ArrowEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameMode;

/** Marks that hits leave on armour: how they look, where they come from, and how they go away again. */
final class WearTest extends Script {
	private final String part;

	WearTest(String part) {
		this.part = part;
	}

	@Override
	void play() {
		create("wear_" + part, true, part.equals("rules") ? GameMode.SURVIVAL : GameMode.CREATIVE);
		for (String r : new String[]{"doDaylightCycle false", "doMobSpawning false", "doWeatherCycle false", "naturalRegeneration true"}) cmd("gamerule " + r);
		cmd("time set 4000");
		ticks(5);
		if (part.equals("rules")) rules();
		else looks(part.equals("nano") ? new String[]{"mk_85", "mk_50"} : new String[]{"mk_3", "mk_2", "mk_44", "mk_42", "mk_1"});
	}

	private void looks(String[] suits) {
		hud(false);
		for (String suit : suits) {
			cmd("tp @s 0 -60 0 200 6");
			cmd("orbitwright suit @s " + suit);
			ticks(70);
			view(Perspective.THIRD_PERSON_FRONT);
			for (int n : suit.equals("mk_3") || suit.equals("mk_85") ? new int[]{2, 20, 60, 97} : new int[]{45}) {
				cmd("orbitwright wear @s " + n);
				ticks(3);
				shot(suit + "_" + n + "_fresh");
				ticks(40);
				shot(suit + "_" + n);
			}
			view(Perspective.THIRD_PERSON_BACK);
			ticks(5);
			shot(suit + "_back");
			view(Perspective.FIRST_PERSON);
			ticks(10);
			shot(suit + "_first");
		}
	}

	private int damage(SuitSlot s) {
		return pilot(p -> SuitLoadout.of(p).get(s).getDamage());
	}

	private int all() {
		return pilot(p -> SuitLoadout.of(p).pieces().stream().mapToInt(ItemStack::getDamage).sum());
	}

	private int marks() {
		int n = 0;
		for (ItemStack s : SuitLoadout.of(me()).pieces()) n += SuitWear.marks(s).size();
		return n;
	}

	private void fresh(String suit) {
		cmd("kill @e[type=!player]");
		cmd("orbitwright suit @s " + suit);
		cmd("effect give @s instant_health 1 10 true");
		cmd("tp @s 0 -60 0 0 0");
		ticks(20);
	}

	private void rules() {
		view(Perspective.THIRD_PERSON_FRONT);
		fresh("mk_3");
		check("a new suit has no marks", marks() == 0 && all() == 0, marks());
		world(w -> {
			MobEntity z = EntityType.ZOMBIE.spawn(w, new BlockPos(0, -60, 2), SpawnReason.COMMAND);
			z.setBaby(false);
			z.equipStack(net.minecraft.entity.EquipmentSlot.HEAD, new ItemStack(net.minecraft.item.Items.LEATHER_HELMET));
			return null;
		});
		boolean hit = until(200, () -> marks() > 0);
		ticks(3);
		shot("zombie");
		check("a mob leaves scratches", hit && all() > 0, marks() + " marks, " + all() + " damage");
		fresh("mk_3");
		world(w -> {
			ArrowEntity a = new ArrowEntity(w, 0, -59.72, 4, new ItemStack(net.minecraft.item.Items.ARROW), null);
			a.setVelocity(0, .02, -1, 2.2f, 0);
			a.setDamage(4);
			w.spawnEntity(a);
			return null;
		});
		ticks(25);
		check("an arrow below the hip damages a leg only", damage(SuitSlot.LEFT_LEG) + damage(SuitSlot.RIGHT_LEG) > 0 && damage(SuitSlot.HELMET) + damage(SuitSlot.CHEST) == 0, all());
		fresh("mk_1");                                                          // later ones catch themselves with their thrusters
		cmd("tp @s 0 -46 0 0 0");
		until(80, () -> me().isOnGround());
		ticks(5);
		shot("fall");
		int legs = damage(SuitSlot.LEFT_LEG), other = damage(SuitSlot.RIGHT_LEG), head = damage(SuitSlot.HELMET);
		check("a fall is taken by the legs", legs > 5 && other > 5 && head == 0, legs + " " + other + " " + head);
		fresh("mk_3");
		world(w -> w.createExplosion(null, 0, -59, 3.2, 3, net.minecraft.world.World.ExplosionSourceType.NONE));
		ticks(5);
		int soot = 0;
		for (ItemStack s : SuitLoadout.of(me()).pieces()) for (int m : SuitWear.marks(s)) if (SuitWear.kind(m) == SuitWear.Kind.SCORCH) soot++;
		shot("blast");
		check("an explosion leaves soot", soot > 1, soot);
		// every repair takes marks away, the last one goes with the last point of damage
		fresh("mk_3");
		cmd("orbitwright wear @s 60");
		ticks(5);
		int before = marks(), last = before;
		boolean falls = true;
		for (int i = 0; i < 30; i++) {
			pilot(p -> {
				for (SuitSlot s : SuitSlot.VALUES) dev.orbitwright.suit.SuitManager.mend(p, s, 30);
				return null;
			});
			ticks(2);
			falls &= marks() <= last;
			last = marks();
		}
		check("repairs take the marks away", before > 40 && falls && last == 0 && all() == 0, before + " > " + last);
		fresh("mk_85");
		cmd("orbitwright charge @s");
		cmd("orbitwright wear @s 2");
		ticks(5);
		before = marks();
		int worn = all();
		boolean healed = until(600, () -> all() < worn * .6);
		check("nanites close their own holes", before > 0 && healed, worn + " > " + all());
		// damage from before there were marks
		pilot(p -> {
			SuitLoadout l = SuitLoadout.of(p);
			ItemStack arm = l.get(SuitSlot.LEFT_ARM).copy();
			arm.remove(dev.orbitwright.registry.ModComponents.SCARS);
			arm.setDamage(arm.getMaxDamage() / 2);
			dev.orbitwright.suit.SuitManager.setLoadout(p, l.with(SuitSlot.LEFT_ARM, arm));
			return null;
		});
		ticks(5);
		ItemStack arm = SuitLoadout.of(me()).get(SuitSlot.LEFT_ARM);
		check("damage from an older version shows, too", SuitWear.marks(arm).size() > 6 && SuitWear.marks(arm).equals(SuitWear.marks(arm)), SuitWear.marks(arm).size());
		cmd("gamemode creative");
		worn();
	}
}
