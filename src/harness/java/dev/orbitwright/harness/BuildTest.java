package dev.orbitwright.harness;

import dev.orbitwright.block.entity.GantryBlockEntity;
import dev.orbitwright.block.entity.GantryBlockEntity.Stage;
import dev.orbitwright.block.entity.GantryBlockEntity.Status;
import dev.orbitwright.client.render.GantryPlan;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameMode;

/** The gantry while it builds: what it looks like, and whether its arms can do what they are supposed to. */
final class BuildTest extends Script {
	private static final BlockPos C = new BlockPos(0, -60, 5);
	private final SuitType suit;
	private final boolean measure;

	BuildTest(SuitType suit, boolean measure) {
		this.suit = suit;
		this.measure = measure;
	}

	private GantryBlockEntity gantry() {
		return world(w -> (GantryBlockEntity) w.getBlockEntity(C));
	}

	/** Puts the machine into the middle of a job. */
	private void jump(Stage stage, float at) {
		world(w -> {
			GantryBlockEntity g = (GantryBlockEntity) w.getBlockEntity(C);
			NbtCompound n = g.createNbt(w.getRegistryManager());
			n.putString("building", suit.key);
			n.putString("status", "RUNNING");
			n.putString("stage", stage.name());
			n.putInt("total", 1200);
			n.putInt("energy_per_tick", 1);
			n.putInt("progress", Math.round(at * 1200 * stage.share));
			NbtCompound p = new NbtCompound();
			net.minecraft.util.collection.DefaultedList<net.minecraft.item.ItemStack> made = net.minecraft.util.collection.DefaultedList.ofSize(6, net.minecraft.item.ItemStack.EMPTY);
			for (Stage s : Stage.values()) if (s.ordinal() < stage.ordinal()) for (SuitSlot b : s.builds) made.set(b.ordinal(), new net.minecraft.item.ItemStack(dev.orbitwright.registry.ModItems.piece(suit, b)));
			net.minecraft.inventory.Inventories.writeNbt(p, made, true, w.getRegistryManager());
			n.put("pieces", p);
			g.read(n, w.getRegistryManager());
			g.insert(GantryBlockEntity.CAPACITY);
			g.markDirty();
			w.updateListeners(C, g.getCachedState(), g.getCachedState(), 3);
			return null;
		});
	}

	@Override
	void play() {
		create("build_" + suit.key, true, GameMode.CREATIVE);
		cmd("time set 6000");
		cmd("give @s orbitwright:assembly_gantry");
		cmd("tp @s 0.5 -60 0.5 0 0");
		lookAt(.5, -60, 4.5);
		use();
		ticks(5);
		if (measure) {
			for (SuitType t : SuitType.values()) for (int total : new int[]{900, 1500, 2600}) {
				float[] worst = new float[3];
				StringBuilder s = new StringBuilder();
				for (SuitSlot slot : SuitSlot.VALUES) {
					Stage st = slot == SuitSlot.HELMET ? Stage.HELMET : slot == SuitSlot.CHEST ? Stage.CHEST : slot.isArm() ? Stage.ARMS : Stage.LEGS;
					String line = call(() -> GantryPlan.inspect(t, slot, Math.round(total * st.share) / st.builds.length, worst));
					System.out.println("PLAN " + total + " " + line);
				}
				check(t + " " + total + ": every plate is brought, every arm reaches its place", worst[0] < 3 && worst[2] == 0, String.format(java.util.Locale.ROOT, "misses by %.2f px, fastest %.1f px a tick, %d plates without an arm", worst[0], worst[1], (int) worst[2]));
				check(t + " " + total + ": no arm jumps", worst[1] < 12, worst[1]);
			}
		}
		hud(false);
		cmd("tp @s 1.6 -59 2.0 0 -8");
		lookAt(.5, -58.3, 5.5);
		float[][] at = {{0, .25f}, {0, .7f}, {1, .06f}, {1, .35f}, {1, .8f}, {2, .10f}, {2, .3f}, {2, .5f}, {2, .7f}, {2, .88f}, {3, .15f}, {3, .3f}, {3, .75f}, {4, .2f}, {4, .4f}, {4, .8f}, {5, .2f}, {5, .6f}, {5, .75f}};
		int n = 0;
		for (float[] a : at) {
			jump(Stage.values()[(int) a[0]], a[1]);
			ticks(9);
			shot(String.format("%02d_%s", n++, Stage.values()[(int) a[0]].name().toLowerCase()));
		}
		// a stretch of the chest without a break, from close by
		cmd("tp @s 1.5 -59 3.0 0 -8");
		lookAt(.5, -58.2, 5.5);
		jump(Stage.CHEST, .3f);
		ticks(6);
		for (int i = 0; i < 12; i++) {
			shot(String.format("run_%02d", i));
			ticks(2);
		}
		world(w -> {
			GantryBlockEntity g = (GantryBlockEntity) w.getBlockEntity(C);
			return g.onButton(w.getPlayers().get(0), GantryBlockEntity.BUTTON_PAUSE);
		});
		ticks(5);
		float p0 = gantry().totalProgress(0);
		ticks(10);
		check("pause holds everything", gantry().status() == Status.PAUSED && gantry().totalProgress(0) == p0, p0);
		world(w -> ((GantryBlockEntity) w.getBlockEntity(C)).onButton(w.getPlayers().get(0), GantryBlockEntity.BUTTON_PAUSE));
		jump(Stage.FINALIZING, .9f);
		check("the job ends", until(200, () -> ((GantryBlockEntity) mc.world.getBlockEntity(C)).status() == Status.COMPLETE), gantry().status());
		ticks(10);
		shot("done");
	}
}
