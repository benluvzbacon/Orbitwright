package dev.orbitwright.harness;

import dev.orbitwright.Orbitwright;
import dev.orbitwright.block.GantryBlock;
import dev.orbitwright.block.entity.ForgeBlockEntity;
import dev.orbitwright.block.entity.GantryBlockEntity;
import dev.orbitwright.cinema.Deployments;
import dev.orbitwright.client.screen.GantryScreen;
import dev.orbitwright.recipe.CountedIngredient;
import dev.orbitwright.registry.ModAttachments;
import dev.orbitwright.registry.ModBlocks;
import dev.orbitwright.registry.ModItems;
import dev.orbitwright.suit.*;
import net.minecraft.client.option.Perspective;
import net.minecraft.entity.EntityType;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import org.lwjgl.glfw.GLFW;

/** Survival: turn an anvil into a forge and make the MK 1 on it with real mouse clicks, blow by blow. */
final class ForgeTest extends Script {
	private final boolean all;

	ForgeTest(boolean all) {
		this.all = all;
	}

	private static final BlockPos A = new BlockPos(0, -60, 3), G = new BlockPos(6, -60, 5);

	private ForgeBlockEntity forge() {
		return world(w -> w.getBlockEntity(A) instanceof ForgeBlockEntity f ? f : null);
	}

	private int count(Item i) {
		return pilot(p -> p.getInventory().count(i));
	}

	/** Aim where the bright spot is, or somewhere beside it. */
	private void aim(double right, double front) {
		Vec3d v = world(w -> {
			ForgeBlockEntity f = (ForgeBlockEntity) w.getBlockEntity(A);
			float[] s = f.spot();
			return f.at((float) (s[0] + right), f.top(), (float) (s[1] + front));
		});
		lookAt(v.x, v.y, v.z);
	}

	private void swing() {
		mouse(0, true);
		ticks(1);
		mouse(0, false);
		ticks(10);
	}

	private void bellows() {
		boolean hot = forge().heat() >= ForgeBlockEntity.COLD;                 // hot metal: sneaking keeps the hammer off it
		if (hot) key(GLFW.GLFW_KEY_LEFT_SHIFT, true);
		if (hot) ticks(2);
		mouse(1, true);
		ticks(1);
		mouse(1, false);
		if (hot) key(GLFW.GLFW_KEY_LEFT_SHIFT, false);
		ticks(9);
	}

	private void give(SuitSlot slot) {
		pilot(p -> {
			for (CountedIngredient c : ForgeBlockEntity.needs(p.getWorld(), slot)) p.getInventory().offerOrDrop(c.display().copyWithCount(c.count()));
			return null;
		});
		ticks(3);
	}

	private boolean achieved() {
		return pilot(p -> p.getAdvancementTracker().getProgress(p.server.getAdvancementLoader().get(Orbitwright.id("mk_1"))).isDone());
	}

	@Override
	void play() {
		create(scenario, true, GameMode.SURVIVAL);
		cmd("time set 13500");
		cmd("fill -3 -61 0 3 -61 6 minecraft:cobblestone");
		cmd("fill -4 -60 7 4 -57 7 minecraft:stone");
		cmd("setblock -2 -60 5 minecraft:lantern");
		cmd("setblock 0 -60 3 minecraft:chipped_anvil");
		cmd("tp @s 0.5 -60 1.9 0 40");
		cmd("give @s orbitwright:forging_hammer");
		ticks(10);
		lookAt(.5, -59.4, 3.4);
		use();
		check("the hammer turns any anvil into a forge", world(w -> w.getBlockState(A).isOf(ModBlocks.FORGE_ANVIL)), world(w -> w.getBlockState(A)));
		ticks(12);
		shot("empty");
		if (all) {
			six();
			return;
		}
		use();
		check("without scrap nothing starts", !forge().loaded(), "");

		// ---- the helmet, step by step
		give(SuitSlot.HELMET);
		cmd("give @s orbitwright:scrap_metal 3");
		ticks(8);
		shot("needs");
		use();
		ticks(8);
		check("the scrap goes onto the anvil", forge().loaded() && count(ModItems.SCRAP_METAL) == 3 && count(Items.LEATHER) == 0, count(ModItems.SCRAP_METAL) + " scraps left over");
		shot("heap_cold");
		aim(0, 0);
		swing();
		check("cold iron does not give way", forge().progress() == 0 && forge().blows() == 0, forge().progress());
		check("the hammer never breaks the anvil", world(w -> w.getBlockState(A).isOf(ModBlocks.FORGE_ANVIL)), "");
		bellows();
		bellows();
		bellows();
		float hot = forge().heat();
		check("the bellows make it glow", hot > .8, hot);
		shot("heap_hot");
		aim(0, 0);
		swing();
		float exact = forge().progress();
		check("a blow right on the spot counts in full", Math.abs(exact - 1 / 9f) < .005, exact);
		aim(.45, .2);
		swing();
		float beside = forge().progress() - exact;
		check("a blow beside it counts less", beside > 0 && beside < exact * .6, beside);
		int worn = pilot(p -> p.getMainHandStack().getDamage());
		check("the hammer wears off a little", worn == 2, worn);
		ticks(20);
		float cooler = forge().heat();
		check("the metal cools down", cooler < hot - .05, hot + " > " + cooler);

		// ---- leaving in the middle
		var before = forge();
		float p0 = before.progress();
		int b0 = before.blows();
		quitToTitle();
		load(scenario);
		check("half a helmet survives leaving the world", forge().loaded() && forge().slot() == SuitSlot.HELMET && forge().blows() == b0 && Math.abs(forge().progress() - p0) < .001, forge().progress());
		ticks(20);
		check("and is shown again", call(() -> mc.world.getBlockEntity(A) instanceof ForgeBlockEntity f && f.loaded() && Math.abs(f.progress() - p0) < .001), "");
		hud(false);
		for (int i = 0; i < 12 && forge().cooling() == 0 && forge().loaded(); i++) {
			while (forge().heat() < .75) bellows();
			aim(0, 0);
			ticks(6);
			if (i % 2 == 0) shot("helmet_" + i);
			swing();
		}
		shot("quench");
		hud(true);
		check("the helmet is finished", until(60, () -> count(ModItems.piece(SuitType.MK_1, SuitSlot.HELMET)) == 1), "");
		check("one of six", pilot(p -> p.getAttachedOrElse(ModAttachments.FORGED, 0)) == 1 && !achieved(), "");
		check("the chest is next", forge().slot() == SuitSlot.CHEST && !forge().loaded(), forge().slot());
		pilot(p -> p.changeGameMode(GameMode.SURVIVAL));

		// ---- choosing and taking back
		give(SuitSlot.LEFT_ARM);
		lookAt(.5, -59.45, 3.4);
		sneakUse();
		check("sneaking picks another component", forge().slot() == SuitSlot.LEFT_ARM, forge().slot());
		int had = count(ModItems.SCRAP_METAL);
		use();
		ticks(10);
		boolean on = forge().loaded();
		sneakUse();
		ticks(10);
		check("metal that was not worked yet comes back", on && !forge().loaded() && count(ModItems.SCRAP_METAL) == had, count(ModItems.SCRAP_METAL) + " of " + had);

		broken();
	}

	private void sneakUse() {
		key(GLFW.GLFW_KEY_LEFT_SHIFT, true);
		ticks(3);
		mouse(1, true);
		ticks(1);
		mouse(1, false);
		ticks(3);
		key(GLFW.GLFW_KEY_LEFT_SHIFT, false);
		ticks(3);
	}

	/** All six, right on the spot. */
	private void six() {
		for (int n = 0; n < 6; n++) {
			SuitSlot s = forge().slot();
			give(s);
			lookAt(.5, -59.45, 3.4);
			ticks(10);
			use();
			ticks(10);
			check(s.key + " is loaded", forge().loaded(), "");
			hud(false);
			int blows = 0;
			for (; blows < 24 && forge().loaded() && forge().cooling() == 0; blows++) {
				while (forge().heat() < .72) bellows();
				aim(0, 0);
				if (blows == 0 || blows == 5 || blows == 8 || blows == 12) {
					ticks(5);
					shot(s.key + "_" + blows);
				}
				if (n == 5 && forge().progress() > .85) break;
				swing();
			}
			if (n == 5) {
				hud(true);
				shot("last_blow");
				swing();
			} else shot(s.key + "_done");
			hud(true);
			check(s.key + " is made with a dozen or so blows", until(60, () -> count(ModItems.piece(SuitType.MK_1, s)) == 1) && blows >= 9 && blows <= 16, blows);
		}
		check("the achievement is earned", until(20, this::achieved), "");
		ticks(14);
		shot("title_1");
		ticks(55);
		shot("title_2");
		check("the next suit starts from the beginning", pilot(p -> p.getAttachedOrElse(ModAttachments.FORGED, 0)) == 0, "");
		ticks(80);
		run(() -> mc.setScreen(new net.minecraft.client.gui.screen.advancement.AdvancementsScreen(mc.player.networkHandler.getAdvancementHandler())));
		ticks(10);
		double w0 = call(() -> mc.getWindow().getScaledWidth() / 2.0), h0 = call(() -> mc.getWindow().getScaledHeight() / 2.0);
		shot("advancements");
		hoverAt(w0 * 1.008, h0 * .805);                                      // the game puts it above or below the gantry
		ticks(10);
		shot("advancement");
		hoverAt(w0 * 1.008, h0 * 1.24);
		ticks(10);
		shot("advancement_low");
		close();

		mount();
	}

	/** Broken in the middle of the work: nothing is lost. */
	private void broken() {
		give(SuitSlot.HELMET);
		int scraps = count(ModItems.SCRAP_METAL);
		for (int i = 0; i < 6 && forge().slot() != SuitSlot.HELMET; i++) {
			pilot(p -> {
				forgeAt(p.getServerWorld()).turn(p);
				return null;
			});
			ticks(2);
		}
		lookAt(.5, -59.45, 3.4);
		use();
		ticks(10);
		boolean loaded = forge().loaded();
		world(w -> w.breakBlock(A, true));
		ticks(5);
		int dropped = world(w -> w.getEntitiesByType(EntityType.ITEM, e -> e.getStack().isOf(ModItems.SCRAP_METAL)).stream().mapToInt(e -> e.getStack().getCount()).sum()) + count(ModItems.SCRAP_METAL);
		boolean itself = world(w -> !w.getEntitiesByType(EntityType.ITEM, e -> e.getStack().isOf(ModItems.FORGE_ANVIL)).isEmpty()) || count(ModItems.FORGE_ANVIL) > 0;
		check("a broken forge drops itself and the scrap", loaded && dropped == scraps && itself, dropped + " of " + scraps);

	}

	/** The gantry does not make it, but it can put it on. */
	private void mount() {
		world(w -> {
			for (int[] p : GantryBlock.parts()) w.setBlockState(GantryBlock.partPos(G, Direction.NORTH, p[0], p[1], p[2]), ModBlocks.GANTRY.getDefaultState().with(GantryBlock.FACING, Direction.NORTH).with(GantryBlock.X, p[0]).with(GantryBlock.Y, p[1]).with(GantryBlock.Z, p[2]), 2);
			return null;
		});
		ticks(5);
		cmd("tp @s 6.5 -60 0.5 0 12");
		pilot(p -> {
			// one of the parts is missing
			p.getInventory().remove(s -> s.isOf(ModItems.piece(SuitType.MK_1, SuitSlot.HELMET)), 1, p.playerScreenHandler.getCraftingInput());
			return null;
		});
		openGantry();
		clickIn(394, 228, 50, 40);
		ticks(6);
		shot("gantry_missing");
		clickIn(394, 228, 150, 211);
		ticks(6);
		check("the gantry does not make an MK 1", gantry().status() == GantryBlockEntity.Status.IDLE, gantry().refusal());
		close();
		pilot(p -> {
			p.getInventory().offerOrDrop(ModItems.charged(ModItems.piece(SuitType.MK_1, SuitSlot.HELMET)));
			return null;
		});
		ticks(5);
		openGantry();
		ticks(6);
		shot("gantry_ready");
		clickIn(394, 228, 150, 211);
		ticks(8);
		check("six forged parts can be mounted there", gantry().status() == GantryBlockEntity.Status.COMPLETE && count(ModItems.piece(SuitType.MK_1, SuitSlot.CHEST)) == 0, gantry().status());
		shot("gantry_mounted");
		clickIn(394, 228, 126, 211);
		ticks(10);
		close();
		check("and the arms put them on", until(900, () -> SuitLoadout.of(me()).suit() == SuitType.MK_1 && !Deployments.busy(me())) && worn() == 6, worn());
		view(Perspective.THIRD_PERSON_FRONT);
		ticks(20);
		shot("worn");
		view(Perspective.FIRST_PERSON);
	}

	private static ForgeBlockEntity forgeAt(net.minecraft.server.world.ServerWorld w) {
		return (ForgeBlockEntity) w.getBlockEntity(A);
	}

	private GantryBlockEntity gantry() {
		return world(w -> (GantryBlockEntity) w.getBlockEntity(G));
	}

	private void openGantry() {
		cmd("tp @s 6.5 -60 0.5 0 12");
		lookAt(6.5, -59.7, 4.05);
		use();
		until(20, () -> mc.currentScreen instanceof GantryScreen);
	}
}
