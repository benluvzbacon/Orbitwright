package dev.orbitwright.harness;

import dev.orbitwright.block.entity.GantryBlockEntity;
import dev.orbitwright.cinema.Deployment;
import dev.orbitwright.cinema.Sequence;
import dev.orbitwright.client.cinema.Cinema;
import dev.orbitwright.registry.ModItems;
import dev.orbitwright.suit.SuitLoadout;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
import net.minecraft.client.option.Perspective;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameMode;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/** Gantry suit-ups in the real game: every stage photographed and compared with what the server has put on the player. */
final class DressTest extends Script {
	private static final BlockPos AT = new BlockPos(0, -60, 0);
	private final SuitType suit;
	private final boolean inside;

	DressTest(SuitType suit, boolean inside) {
		this.suit = suit;
		this.inside = inside;
	}

	/** A finished suit on a gantry, as an assembly leaves it. */
	static void fill(Script s, BlockPos at, SuitType suit) {
		s.world(w -> {
			net.minecraft.util.math.Direction d = net.minecraft.util.math.Direction.SOUTH;
			for (int[] p : dev.orbitwright.block.GantryBlock.parts()) w.setBlockState(dev.orbitwright.block.GantryBlock.partPos(at, d, p[0], p[1], p[2]), dev.orbitwright.registry.ModBlocks.GANTRY.getDefaultState()
					.with(dev.orbitwright.block.GantryBlock.FACING, d).with(dev.orbitwright.block.GantryBlock.X, p[0]).with(dev.orbitwright.block.GantryBlock.Y, p[1]).with(dev.orbitwright.block.GantryBlock.Z, p[2]), 2);
			return null;
		});
		s.ticks(3);
		complete(s, at, suit);
	}

	static void complete(Script s, BlockPos at, SuitType suit) {
		s.pilot(p -> {
			GantryBlockEntity g = (GantryBlockEntity) p.getWorld().getBlockEntity(at);
			net.minecraft.nbt.NbtCompound n = g.createNbt(p.getRegistryManager());
			n.putString("status", "COMPLETE");
			n.putString("building", suit.key);
			n.putString("selected", suit.key);
			net.minecraft.util.collection.DefaultedList<ItemStack> l = net.minecraft.util.collection.DefaultedList.ofSize(6, ItemStack.EMPTY);
			for (SuitSlot slot : SuitSlot.VALUES) l.set(slot.ordinal(), ModItems.charged(ModItems.piece(suit, slot)));
			net.minecraft.nbt.NbtCompound pieces = new net.minecraft.nbt.NbtCompound();
			net.minecraft.inventory.Inventories.writeNbt(pieces, l, p.getRegistryManager());
			n.put("pieces", pieces);
			n.putInt("energy", 100000);
			g.read(n, p.getRegistryManager());
			g.markDirty();
			p.getServerWorld().getChunkManager().markForUpdate(at);
			return null;
		});
		s.ticks(4);
	}

	private int time() {
		Cinema c = call(() -> Cinema.of(me()));
		return c == null ? 999 : (int) c.time(0);
	}

	@Override
	void play() {
		create("dress", true, GameMode.CREATIVE);
		cmd("time set " + (suit == SuitType.MK_1 ? 13200 : 6000));
		cmd("tp @s 0.5 -60 5.5 180 0");
		fill(this, AT, suit);
		GantryBlockEntity g = pilot(p -> (GantryBlockEntity) p.getWorld().getBlockEntity(AT));
		check("gantry is ready", g != null && g.status() == GantryBlockEntity.Status.COMPLETE, g == null ? "none" : g.status());
		cmd("tp @s 0.5 -60 4.2 180 0");
		view(Perspective.FIRST_PERSON);
		if (inside) run(() -> dev.orbitwright.config.OwConfig.get().hud.cinematicCamera = false);
		ticks(5);
		pilot(p -> g.onButton(p, GantryBlockEntity.BUTTON_SUIT_UP));
		check("the sequence starts", until(100, () -> Deployment.of(me()) != null), "");
		check("nothing is worn at once", worn() == 0, worn());
		Sequence s = Sequence.of(Deployment.Kind.GANTRY, suit);
		TreeSet<Integer> stops = new TreeSet<>(List.of(4, 12, s.ready - 6, s.ready + 2, s.finale - 6, s.finale + 3, s.finale + 12, s.end - 12));
		for (Sequence.Step p : s.steps) for (float f : new float[]{0, .25f, .5f, .75f, 1.1f}) {
			stops.add((int) (p.arrive() + (p.lock() - p.arrive()) * f));
			if (f < 1) stops.add((int) (p.lift() + 2 + (p.arrive() - p.lift() - 2) * f));
		}
		List<String> wrong = new ArrayList<>();
		for (int at : stops) {
			while (time() < at) ticks(1);
			if (time() == 999) break;
			if (time() > at + 3) continue;                                    // taking a picture takes several ticks
			if (inside && at > s.ready) look(at < s.step(SuitSlot.CHEST).arrive() ? 0 : at < s.finale ? 25 : 0, at < s.step(SuitSlot.CHEST).arrive() ? 60 : at < s.finale ? 35 : 0);
			String off = null;
			for (int k = 0; k < 6; k++) {                                     // on a busy computer the clocks of client and server need a moment to agree again
				int due = (int) s.steps.stream().filter(x -> x.lock() < time() - 4).count(), late = (int) s.steps.stream().filter(x -> x.lock() < time() + 4).count(), n = worn();
				off = n < due || n > late ? at + ": " + n + " worn, expected " + due + ".." + late : null;
				if (off == null) break;
				ticks(2);
			}
			if (off != null) wrong.add(off);
			shot(String.format("%03d", time() + 1));
		}
		check("components go on one by one", wrong.isEmpty(), wrong);
		check("the sequence ends", until(120, () -> Deployment.of(me()) == null), time());
		ticks(20);
		check("complete suit", worn() == 6 && call(() -> SuitLoadout.of(me()).suit()) == suit, worn());
		check("gantry is free again", !g.occupied() && g.status() == GantryBlockEntity.Status.IDLE, g.status());
		shot("after");
		check("the view points out of the gantry", inside || Math.abs(net.minecraft.util.math.MathHelper.wrapDegrees(call(() -> me().getYaw()))) < 5, call(() -> me().getYaw()));
		check("the pilot can move again", moves(), "");
	}

	private boolean moves() {
		double z = call(() -> me().getZ());
		look(0, 0);
		hold(GLFW.GLFW_KEY_W, 15);
		return call(() -> me().getZ()) > z + .8;
	}
}
