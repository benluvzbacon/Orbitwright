package dev.orbitwright.harness;

import dev.orbitwright.block.GantryBlock;
import dev.orbitwright.block.entity.GantryBlockEntity;
import dev.orbitwright.config.OwConfig;
import dev.orbitwright.recipe.CountedIngredient;
import dev.orbitwright.recipe.GantryRecipe;
import dev.orbitwright.registry.ModBlocks;
import dev.orbitwright.suit.*;
import net.minecraft.client.option.Perspective;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.GameMode;

/** Gantries build all eleven suits from exactly their recipe's materials, for a survival player. */
final class FleetTest extends Script {
	private static final SuitType[] SUITS = SuitType.values();

	private static BlockPos at(int i) {
		return new BlockPos((i % 5 - 2) * 7, -60, i < 5 ? 9 : i < 10 ? 20 : 31);
	}

	@Override
	void play() {
		create("fleet", true, GameMode.SURVIVAL);
		OwConfig.get().assemblyTime = .25;
		cmd("time set 6000");
		cmd("tp @s 0.5 -60 0.5 0 0");
		cmd("orbitwright lock @s");
		world(w -> {
			for (int i = 0; i < SUITS.length; i++) for (int[] p : GantryBlock.parts())
				w.setBlockState(GantryBlock.partPos(at(i), Direction.NORTH, p[0], p[1], p[2]), ModBlocks.GANTRY.getDefaultState().with(GantryBlock.FACING, Direction.NORTH).with(GantryBlock.X, p[0]).with(GantryBlock.Y, p[1]).with(GantryBlock.Z, p[2]), 2);
			return null;
		});
		String locked = pilot(p -> {
			StringBuilder b = new StringBuilder();
			for (int i = 1; i < SUITS.length; i++) {
				GantryBlockEntity g = (GantryBlockEntity) p.getWorld().getBlockEntity(at(i));
				g.onButton(p, i);
				g.onButton(p, GantryBlockEntity.BUTTON_START);
				if (g.refusal() != GantryBlockEntity.Refusal.LOCKED) b.append(SUITS[i]).append(' ');
			}
			return b.toString();
		});
		check("every suit after the MK 1 needs research first", locked.isEmpty(), locked);
		cmd("orbitwright unlock @s all");
		String started = pilot(p -> {
			StringBuilder b = new StringBuilder();
			for (int i = 0; i < SUITS.length; i++) {
				GantryBlockEntity g = (GantryBlockEntity) p.getWorld().getBlockEntity(at(i));
				g.insert(GantryBlockEntity.CAPACITY);
				g.onButton(p, i);
				if (SUITS[i] == SuitType.MK_1) {                               // forged by hand: without the six parts nothing happens, with them it is mounted at once
					g.onButton(p, GantryBlockEntity.BUTTON_START);
					if (g.refusal() != GantryBlockEntity.Refusal.FORGED) b.append("MK_1 was not refused; ");
					for (SuitSlot s : SuitSlot.VALUES) p.getInventory().offerOrDrop(dev.orbitwright.registry.ModItems.charged(dev.orbitwright.registry.ModItems.piece(SuitType.MK_1, s)));
					g.onButton(p, GantryBlockEntity.BUTTON_START);
					if (g.status() != GantryBlockEntity.Status.COMPLETE) b.append("MK_1 not mounted: ").append(g.refusal()).append("; ");
					continue;
				}
				int slot = 0;
				for (CountedIngredient c : GantryRecipe.find(p.getWorld(), SUITS[i]).total()) for (int left = c.count(); left > 0; slot++) {
					if (slot >= g.size()) return SUITS[i] + " does not fit into " + g.size() + " slots";
					ItemStack one = c.ingredient().getMatchingStacks()[0], s = one.copyWithCount(Math.min(left, one.getMaxCount()));
					left -= s.getCount();
					g.setStack(slot, s);
				}
				ItemStack last = g.getStack(slot - 1).copy();                    // one item short must be refused
				g.getStack(slot - 1).decrement(1);
				g.onButton(p, GantryBlockEntity.BUTTON_START);
				if (g.refusal() != GantryBlockEntity.Refusal.MATERIALS) b.append(SUITS[i]).append(" started one item short; ");
				g.setStack(slot - 1, last);
				g.onButton(p, GantryBlockEntity.BUTTON_START);
				if (g.status() != GantryBlockEntity.Status.RUNNING) b.append(SUITS[i]).append(" refused: ").append(g.refusal()).append("; ");
				else if (!g.isEmpty()) b.append(SUITS[i]).append(" left materials; ");
			}
			return b.toString();
		});
		check("nine accept exactly their recipe and refuse one item less, the MK 1 only its forged parts", started.isEmpty(), started);
		hud(false);
		cmd("fill -1 -56 -8 1 -56 -6 minecraft:barrier");
		cmd("tp @s 0.5 -55 -6.5 0 14");
		int[] frame = {0};
		long limit = System.currentTimeMillis() + 60_000;
		while (System.currentTimeMillis() < limit) {
			boolean busy = world(w -> {
				boolean any = false;
				for (int i = 0; i < SUITS.length; i++) {
					GantryBlockEntity g = (GantryBlockEntity) w.getBlockEntity(at(i));
					g.insert(GantryBlockEntity.CAPACITY);
					any |= g.active();
				}
				return any;
			});
			if (!busy) break;
			ticks(10);
			if (++frame[0] == 14) shot("building");
		}
		ticks(20);
		String bad = world(w -> {
			StringBuilder b = new StringBuilder();
			for (int i = 0; i < SUITS.length; i++) {
				GantryBlockEntity g = (GantryBlockEntity) w.getBlockEntity(at(i));
				int n = 0;
				for (SuitSlot s : SuitSlot.VALUES) if (g.heldPiece(s).getItem() == dev.orbitwright.registry.ModItems.piece(SUITS[i], s)) n++;
				if (g.status() != GantryBlockEntity.Status.COMPLETE || n != 6) b.append(SUITS[i]).append(' ').append(g.status()).append(' ').append(n).append("; ");
			}
			return b.toString();
		});
		shot("complete");
		check("all eleven suits are built with six components each", bad.isEmpty(), bad);
		view(Perspective.THIRD_PERSON_FRONT);
		cmd("tp @s 0.5 -60 0.5 0 0");
		String worn = "";
		for (int i = 0; i < SUITS.length; i++) {
			int k = i;
			cmd("tp @s " + (at(k).getX() + .5) + " " + at(k).getY() + " " + (at(k).getZ() - 1.8) + " 180 0");
			pilot(p -> ((GantryBlockEntity) p.getWorld().getBlockEntity(at(k))).onButton(p, GantryBlockEntity.BUTTON_SUIT_UP));
			ticks(50);
			if (dev.orbitwright.cinema.Sequence.mechanical(SUITS[i]) && !pilot(dev.orbitwright.cinema.Deployments::busy)) worn += SUITS[i] + " without a sequence, ";
			pilot(p -> {
				dev.orbitwright.cinema.Deployments.control(p, true);
				return null;
			});
			ticks(8);
			shot("worn_" + SUITS[i].key);
			if (call(() -> SuitLoadout.of(me()).suit()) != SUITS[i] || worn() != 6) worn += SUITS[i] + " ";
		}
		check("the pilot can wear each of them", worn.isEmpty(), worn);
	}
}
