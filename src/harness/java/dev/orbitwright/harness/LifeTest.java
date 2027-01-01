package dev.orbitwright.harness;

import dev.orbitwright.item.SuitPieceItem;
import dev.orbitwright.registry.ModAttachments;
import dev.orbitwright.suit.*;
import net.minecraft.block.Blocks;
import net.minecraft.client.gui.screen.DeathScreen;
import net.minecraft.client.option.Perspective;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameMode;
import org.lwjgl.glfw.GLFW;

/** What the suit means for its pilot: protection, strength, nanotech housing, saving, dying, losing sections. */
final class LifeTest extends Script {
	private int energy() {
		return pilot(p -> p.getAttachedOrElse(ModAttachments.ENERGY, 0));
	}

	private float hit(float amount) {
		return pilot(p -> {
			p.setHealth(20);
			p.timeUntilRegen = 0;
			p.damage(p.getDamageSources().cactus(), amount);
			return 20 - p.getHealth();
		});
	}

	private int breaking(BlockPos pos) {
		return pilot(p -> (int) Math.ceil(1 / p.getWorld().getBlockState(pos).calcBlockBreakingDelta(p, p.getWorld(), pos)));
	}

	@Override
	void play() {
		create("life", true, GameMode.SURVIVAL);
		cmd("time set 6000");
		cmd("setblock 0 -60 3 minecraft:stone");
		BlockPos stone = new BlockPos(0, -60, 3);
		ticks(70);                                                         // vanilla protects a player who just joined
		float bare = hit(8);
		double melee = pilot(p -> p.getAttributeValue(EntityAttributes.GENERIC_ATTACK_DAMAGE)), walk = pilot(p -> p.getAttributeValue(EntityAttributes.GENERIC_MOVEMENT_SPEED));
		int slow = breaking(stone);
		cmd("orbitwright suit @s mk_43");
		ticks(30);
		float armored = hit(8);
		check("armor protects", armored < bare * .6, bare + " > " + armored);
		check("components wear down", pilot(p -> SuitLoadout.of(p).pieces().stream().anyMatch(s -> s.getDamage() > 0)), "");
		check("enhanced strength: melee, speed, mining", pilot(p -> p.getAttributeValue(EntityAttributes.GENERIC_ATTACK_DAMAGE)) > melee + 4 && pilot(p -> p.getAttributeValue(EntityAttributes.GENERIC_MOVEMENT_SPEED)) > walk && breaking(stone) < slow,
				"melee " + melee + " > " + pilot(p -> p.getAttributeValue(EntityAttributes.GENERIC_ATTACK_DAMAGE)) + ", stone " + slow + " > " + breaking(stone) + " ticks");

		// saving
		pilot(p -> SuitManager.consume(p, 60_000));
		ticks(5);
		int e0 = energy();
		quitToTitle();
		load("life");
		check("worn suit and reactor charge survive a reload", worn() == 6 && energy() >= e0 && energy() < e0 + 20_000, e0 + " > " + energy());
		check("client knows the suit after a reload", call(() -> SuitLoadout.of(me()).suit()) == SuitType.MK_43, "");

		// nanotech housing
		cmd("orbitwright suit @s mk_85");
		cmd("clear @s");
		view(Perspective.THIRD_PERSON_FRONT);
		hud(false);
		ticks(40);
		double full = pilot(p -> p.getAttributeValue(EntityAttributes.GENERIC_ARMOR));
		tap(GLFW.GLFW_KEY_N);
		ticks(7);
		shot("nano_closing");
		ticks(40);
		shot("nano_stored");
		double stored = pilot(p -> p.getAttributeValue(EntityAttributes.GENERIC_ARMOR));
		boolean in = pilot(SuitFlag.RETRACTED::on);
		tap(GLFW.GLFW_KEY_N);
		ticks(7);
		shot("nano_opening");
		ticks(40);
		check("nanotech retracts into the housing and returns", in && !pilot(SuitFlag.RETRACTED::on) && stored < full && pilot(p -> p.getAttributeValue(EntityAttributes.GENERIC_ARMOR)) == full, "armor " + full + " > " + stored);

		// MK 42 falls apart on command and comes back
		cmd("orbitwright suit @s mk_42");
		cmd("clear @s");
		ticks(30);
		tap(GLFW.GLFW_KEY_Y);
		ticks(6);
		shot("dispatch");
		int gone = worn();
		ticks(60);
		String lying = world(w -> {
			StringBuilder b = new StringBuilder();
			for (var e : w.iterateEntities()) b.append(e.getType().getUntranslatedName()).append(' ');
			return b.toString();
		}) + "| inventory " + pilot(p -> (int) p.getInventory().main.stream().filter(s -> s.getItem() instanceof SuitPieceItem).count());
		tap(GLFW.GLFW_KEY_J);
		ticks(20);
		shot("recall");
		boolean back = until(240, () -> SuitLoadout.of(me()).pieces().stream().noneMatch(ItemStack::isEmpty));
		check("dispatched sections come back on recall", gone == 0 && back, "worn " + gone + ", then " + lying + ", then worn " + worn());

		// a broken component stops working instead of vanishing
		pilot(p -> {
			SuitLoadout l = SuitLoadout.of(p);
			ItemStack arm = l.get(SuitSlot.RIGHT_ARM).copy();
			arm.setDamage(arm.getMaxDamage() - 1);
			SuitManager.setLoadout(p, l.with(SuitSlot.RIGHT_ARM, arm));
			for (int i = 0; i < 12; i++) dev.orbitwright.suit.SuitWear.hit(p, p.getDamageSources().generic(), 8);
			return null;
		});
		ticks(5);
		check("broken arm stays on but cannot fire", worn() == 6 && !pilot(p -> SuitLoadout.of(p).canFire(false)) && pilot(p -> SuitLoadout.of(p).canFire(true)), "");

		// dying
		tap(GLFW.GLFW_KEY_Z);
		ticks(5);
		pilot(p -> p.damage(p.getDamageSources().outOfWorld(), 1000));
		until(40, () -> mc.currentScreen instanceof DeathScreen);
		int drops = world(w -> {
			int n = 0;
			for (var e : w.iterateEntities()) if (e instanceof net.minecraft.entity.ItemEntity i && i.getStack().getItem() instanceof SuitPieceItem) n++;
			return n;
		});
		run(() -> {
			me().requestRespawn();
			mc.setScreen(null);
		});
		ticks(30);
		check("death drops the suit and clears its systems", drops == 6 && worn() == 0 && !pilot(SuitFlag.FLYING::on) && pilot(p -> p.getAttributeValue(EntityAttributes.GENERIC_ARMOR)) == 0, drops + " dropped, " + worn() + " worn");
	}
}
