package dev.orbitwright.harness;

import dev.orbitwright.block.entity.SuitcaseBlockEntity;
import dev.orbitwright.cinema.Deployment;
import dev.orbitwright.client.cinema.Cinema;
import dev.orbitwright.item.SuitcaseItem;
import dev.orbitwright.registry.ModBlocks;
import dev.orbitwright.registry.ModComponents;
import dev.orbitwright.registry.ModItems;
import dev.orbitwright.suit.SuitLoadout;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
import net.minecraft.client.option.Perspective;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameMode;
import org.lwjgl.glfw.GLFW;

import java.util.Arrays;
import java.util.List;

/** The MK 5 suitcase as item, as block, as suit-up and back. */
final class CaseTest extends Script {
	private static final BlockPos AT = new BlockPos(0, -60, 0);
	private final int part;

	CaseTest(int part) {
		this.part = part;
	}

	private void give() {
		pilot(p -> {
			p.getInventory().clear();
			p.setStackInHand(Hand.MAIN_HAND, SuitcaseItem.pack(Arrays.stream(SuitSlot.VALUES).map(s -> ModItems.charged(ModItems.piece(SuitType.MK_5, s))).toList()));
			return null;
		});
		ticks(3);
	}

	private void place() {
		give();
		cmd("tp @s 0.5 -60 2.6 180 45");
		lookAt(.5, -60, .5);
		use();
	}

	private SuitcaseBlockEntity box() {
		return pilot(p -> p.getWorld().getBlockEntity(AT) instanceof SuitcaseBlockEntity b ? b : null);
	}

	private int time() {
		Cinema c = call(() -> Cinema.of(me()));
		return c == null ? 999 : (int) c.time(0);
	}

	private boolean done() {
		return until(260, () -> Deployment.of(me()) == null);
	}

	private void film(String name, int... at) {
		for (int t : at) {
			while (time() < t) ticks(1);
			if (time() == 999) return;
			shot(name + "_" + String.format("%03d", t));
		}
	}

	private int cases() {
		return pilot(p -> {
			int n = 0;
			for (int i = 0; i < p.getInventory().size(); i++) {
				ItemStack s = p.getInventory().getStack(i);
				List<ItemStack> l = s.get(ModComponents.PACKED);
				if (s.isOf(ModItems.SUITCASE) && l != null && l.stream().filter(x -> !x.isEmpty()).count() == 6) n++;
			}
			for (ItemEntity e : p.getWorld().getEntitiesByClass(ItemEntity.class, p.getBoundingBox().expand(8), e -> e.getStack().isOf(ModItems.SUITCASE) && e.getStack().get(ModComponents.PACKED) != null)) n++;
			return n;
		});
	}

	@Override
	void play() {
		create("case", true, GameMode.SURVIVAL);
		cmd("time set 6000");
		if (part == 2) {
			rules();
			return;
		}
		if (part == 1) run(() -> dev.orbitwright.config.OwConfig.get().hud.cinematicCamera = false);
		place();
		check("the case can be put on the ground", box() != null && box().isPacked() && pilot(p -> p.getMainHandStack().isEmpty()), box());
		cmd("tp @s 0.5 -60 1.9 180 40");
		ticks(6);
		shot("standing");
		lookAt(.5, -59.7, .5);
		use();
		check("using it starts the sequence", until(10, () -> Deployment.of(me()) != null), "");
		int[] at = {6, 12, 18, 23, 28, 34, 40, 46, 52, 57, 62, 67, 72, 77, 82, 87, 92, 97, 102, 107, 112, 117, 122, 128, 134, 140, 146, 152, 158, 164, 174};
		film("case", at);
		check("the case is gone from the ground", world(w -> w.getBlockState(AT).isAir()), "");
		check("sequence ends with a complete MK 5", done() && worn() == 6 && call(() -> SuitLoadout.of(me()).suit()) == SuitType.MK_5, worn());
		ticks(15);
		shot("suited");
		if (part == 0) view(Perspective.THIRD_PERSON_FRONT);
		tap(GLFW.GLFW_KEY_Y);
		check("folding starts", until(10, () -> Deployment.of(me()) != null), "");
		film("fold", 8, 20, 32, 44, 56, 68, 78);
		check("folding gives exactly one packed case back", done() && cases() == 1 && worn() == 0, cases() + " cases, " + worn() + " worn");
		view(Perspective.FIRST_PERSON);
		ticks(5);
		shot("folded");
		look(180, -20);
		use();
		check("it also opens straight out of the hand", until(10, () -> Deployment.of(me()) != null), "");
		film("hand", 6, 14, 22, 30, 45, 60, 80, 100, 116, 130);
		check("complete again", done() && worn() == 6 && cases() == 0, worn() + " worn, " + cases() + " cases");
	}

	private void rules() {
		place();
		cmd("tp @s 0.5 -60 2.2 180 40");
		lookAt(.5, -59.7, .5);
		key(GLFW.GLFW_KEY_LEFT_SHIFT, true);
		ticks(3);
		use();
		key(GLFW.GLFW_KEY_LEFT_SHIFT, false);
		check("sneak and use picks it up packed", cases() == 1 && box() == null, cases());
		place();
		lookAt(.5, -59.7, .5);
		mouse(0, true);
		until(80, () -> mc.world.getBlockState(AT).isAir());
		mouse(0, false);
		ticks(5);
		check("breaking it drops the packed case", cases() == 1 && box() == null, cases());

		cmd("kill @e[type=item]");
		place();
		quitToTitle();
		load("case");
		check("a standing case survives leaving the world", box() != null && box().isPacked(), box());
		cmd("tp @s 0.5 -60 1.9 180 40");
		lookAt(.5, -59.7, .5);
		use();
		while (time() < 8) ticks(1);
		hold(GLFW.GLFW_KEY_LEFT_SHIFT, 13);
		check("stopping before the grab leaves the case where it is", done() && box() != null && box().isPacked() && worn() == 0, worn());
		ticks(3);
		lookAt(.5, -59.7, .5);
		use();
		while (time() < 60) ticks(1);
		check("components in the air are not worn yet", worn() == 0, worn());
		quitToTitle();
		load("case");
		ticks(10);
		check("leaving in the middle loses nothing", worn() == 6, worn());

		cmd("orbitwright clear @s");
		pilot(p -> {
			dev.orbitwright.suit.SuitManager.setLoadout(p, SuitLoadout.EMPTY);
			return null;
		});
		place();
		cmd("tp @s 0.5 -60 1.9 180 40");
		lookAt(.5, -59.7, .5);
		use();
		while (time() < 40) ticks(1);
		cmd("summon minecraft:zombie 0.5 -60 3.2 {Silent:1b,PersistenceRequired:1b,ArmorItems:[{},{},{},{id:\"minecraft:iron_helmet\",count:1}]}");
		check("an attack puts the whole suit on at once", until(80, () -> Deployment.of(me()) == null) && time() == 999 && worn() == 6, worn());
		cmd("kill @e[type=zombie]");
		pilot(p -> {
			dev.orbitwright.suit.SuitManager.setLoadout(p, SuitLoadout.EMPTY);
			return null;
		});
		place();
		cmd("tp @s 0.5 -60 1.9 180 40");
		lookAt(.5, -59.7, .5);
		use();
		while (time() < 30) ticks(1);
		hold(GLFW.GLFW_KEY_SPACE, 14);
		check("holding jump skips to the finished suit", until(10, () -> Deployment.of(me()) == null) && worn() == 6, worn());
		pilot(p -> {
			dev.orbitwright.suit.SuitManager.setLoadout(p, SuitLoadout.EMPTY);
			return null;
		});
		place();
		cmd("tp @s 0.5 -60 1.9 180 40");
		lookAt(.5, -59.7, .5);
		use();
		while (time() < 70) ticks(1);
		cmd("kill @s");
		ticks(5);
		int found = pilot(p -> p.getWorld().getEntitiesByClass(ItemEntity.class, new net.minecraft.util.math.Box(AT).expand(10), e -> e.getStack().getItem() instanceof dev.orbitwright.item.SuitPieceItem || e.getStack().isOf(ModItems.SUITCASE)).size());
		check("dying in the middle drops the components", found == 6 || found == 1, found);
	}
}
