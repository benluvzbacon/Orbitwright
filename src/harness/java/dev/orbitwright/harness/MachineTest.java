package dev.orbitwright.harness;

import dev.orbitwright.block.BigMachineBlock;
import dev.orbitwright.block.entity.*;
import dev.orbitwright.client.multiverse.Other;
import dev.orbitwright.client.screen.*;
import dev.orbitwright.multiverse.Earth;
import dev.orbitwright.multiverse.Incursion;
import dev.orbitwright.multiverse.Multiverse;
import dev.orbitwright.recipe.CountedIngredient;
import net.minecraft.block.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameMode;
import org.lwjgl.glfw.GLFW;

/** The six machines between the Earths, placed by hand and operated through their screens. */
final class MachineTest extends Script {
	private final String part;

	MachineTest(String part) {
		this.part = part;
	}

	/** Places a machine like a player does; its front edge is at z 0, the player stands south of it. */
	private BlockPos place(String item, int x) {
		cmd("tp @s " + (x + .5) + " -60 3.5 180 45");
		cmd("item replace entity @s weapon.mainhand with orbitwright:" + item);
		ticks(4);
		lookAt(x + .5, -60, .5);
		ticks(3);
		use();
		ticks(6);
		cmd("item replace entity @s weapon.mainhand with air");
		BlockPos p = world(w -> {
			for (int z = 0; z > -4; z--) {
				BlockPos q = new BlockPos(x, -60, z);
				if (w.getBlockEntity(q) instanceof MachineBlockEntity) return q;
			}
			return null;
		});
		check("places " + item, p != null, p);
		return p == null ? new BlockPos(x, -60, 0) : p;
	}

	private void fill(BlockPos p) {
		world(w -> ((MachineBlockEntity) w.getBlockEntity(p)).insert(Integer.MAX_VALUE));
		ticks(3);
	}

	private <T> T at(BlockPos p) {
		return (T) mc.world.getBlockEntity(p);
	}

	private void open(BlockPos p, Class<?> screen) {
		lookAt(p.getX() + .5, -59.2, p.getZ() + .5);
		ticks(3);
		use();
		check("opens " + screen.getSimpleName(), until(40, () -> screen.isInstance(mc.currentScreen)), screen());
	}

	private void front(BlockPos p, double far, double up, double side) {
		cmd("tp @s " + (p.getX() + .5 + side) + " " + (-60 + up) + " " + (p.getZ() + .5 + far));
		ticks(3);
	}

	@Override
	void play() {
		create("machines_" + part, true, GameMode.CREATIVE);
		cmd("gamerule doDaylightCycle false");
		cmd("gamerule doMobSpawning false");
		cmd("time set 9000");
		ticks(20);
		switch (part) {
			case "look" -> looks();
			case "forge" -> forge();
			case "show" -> show();
			case "stab" -> stabilizer();
			case "breaker" -> breaker();
			default -> gate();
		}
	}

	private void looks() {
		cmd("incursion start emergence");
		String[] names = {"omega_forge", "reality_stabilizer", "earthbreaker", "multiverse_monitor", "dimensional_scanner", "spatial_anchor"};
		int[] x = {0, 10, 20, 27, 31, 35};
		BlockPos[] p = new BlockPos[6];
		for (int i = 0; i < 6; i++) p[i] = place(names[i], x[i]);
		cmd("time set 12600");
		hud(false);
		cmd("gamemode spectator");
		front(p[1], 15, 5, 4);
		lookAt(13, -57.5, -2);
		ticks(20);
		shot("all_off");
		for (BlockPos q : p) fill(q);
		front(p[1], 15, 5, 4);
		lookAt(13, -57.5, -2);
		ticks(60);
		shot("all_on");
		front(p[0], 8, 3.2, 4);
		lookAt(.5, -57.3, -1.5);
		ticks(20);
		shot("forge");
		front(p[1], 5.6, 2.5, 2);
		lookAt(10.5, -57.9, p[1].getZ() + .5);
		ticks(20);
		shot("stabilizer");
		front(p[2], 8.5, 2.5, -4);
		lookAt(20.5, -57.2, p[2].getZ() + .5);
		ticks(20);
		shot("earthbreaker");
		front(p[4], 4.2, 1.2, 0);
		lookAt(31.5, -59.4, .5);
		ticks(20);
		shot("small");
		front(p[3], 2.2, .3, 0);
		lookAt(27.5, -59.3, .5);
		ticks(10);
		shot("monitor");
		cmd("gamemode creative");
		hud(true);
		// every machine in the hand and in the inventory
		for (int i = 0; i < 6; i++) cmd("item replace entity @s hotbar." + i + " with orbitwright:" + names[i]);
		front(p[5], 6, 0, 3);
		look(200, 0);
		ticks(10);
		shot("items");
		close();
	}

	private void forge() {
		BlockPos p = place("omega_forge", 0);
		ticks(20);
		shot("made");
		fill(p);
		OmegaForgeBlockEntity be = at(p);
		check("the forge is offered " + OmegaForgeBlockEntity.recipes(mc.world).size() + " projects", OmegaForgeBlockEntity.recipes(mc.world).size() == 11, "");
		cmd("tp @s .5 -60 3.5 180 0");
		open(p, OmegaForgeScreen.class);
		clickIn(330, 236, 60, 40);
		until(100, () -> be.recipe() != null && be.status() == OmegaForgeBlockEntity.Status.MISSING);
		ticks(6);
		shot("empty");
		var r = be.recipe();
		check("choosing a project in the list", r != null && be.status() == OmegaForgeBlockEntity.Status.MISSING, be.status());
		clickIn(330, 236, 285, 94);
		ticks(5);
		check("does not start without materials", !be.busy(), be.status());
		pilot(pl -> {
			int i = 9;
			for (CountedIngredient c : r.value().ingredients()) pl.getInventory().setStack(i++, c.display().copyWithCount(c.count() * 2));
			return null;
		});
		ticks(4);
		for (int i = 0; i < r.value().ingredients().size(); i++) {              // shift click everything into the hoppers
			int slot = OmegaForgeBlockEntity.INPUTS + 1 + i;
			run(() -> mc.interactionManager.clickSlot(me().currentScreenHandler.syncId, slot, 0, net.minecraft.screen.slot.SlotActionType.QUICK_MOVE, me()));
			ticks(3);
		}
		check("shift click fills the hoppers", until(40, () -> be.status() == OmegaForgeBlockEntity.Status.READY), be.status());
		shot("ready");
		int before = be.stored();
		clickIn(330, 236, 285, 94);
		check("starts through the button", until(30, be::running), be.status());
		if (!be.running()) return;
		ticks(100);
		shot("running");
		close();
		hud(false);
		cmd("gamemode spectator");
		cmd("tp @s 5 -56.6 7");
		lookAt(.5, -57.6, -1.5);
		boolean done = until(1500, () -> !be.busy());
		ItemStack out = world(w -> ((OmegaForgeBlockEntity) w.getBlockEntity(p)).getStack(OmegaForgeBlockEntity.OUTPUT).copy());
		check("makes " + r.value().result(), done && ItemStack.areEqual(out, r.value().result()), out);
		check("uses the energy of the project", Math.abs(before - be.stored() - r.value().energy()) < r.value().energy() / 20, before - be.stored());
		check("uses the materials once", world(w -> {
			OmegaForgeBlockEntity f = (OmegaForgeBlockEntity) w.getBlockEntity(p);
			int n = 0;
			for (int i = 0; i < OmegaForgeBlockEntity.INPUTS; i++) n += f.getStack(i).getCount();
			return n;
		}) == r.value().ingredients().stream().mapToInt(CountedIngredient::count).sum(), "");
		// it goes on after the world was closed in the middle of the work
		world(w -> {
			OmegaForgeBlockEntity f = (OmegaForgeBlockEntity) w.getBlockEntity(p);
			f.setStack(OmegaForgeBlockEntity.OUTPUT, ItemStack.EMPTY);
			return f.onButton(w.getServer().getPlayerManager().getPlayerList().getFirst(), OmegaForgeBlockEntity.START);
		});
		ticks(140);
		float was = be.progress(0);
		quitToTitle();
		load("machines_forge");
		ticks(20);
		OmegaForgeBlockEntity again = at(p);
		check("goes on after loading the world", again.busy() && again.progress(0) >= was && again.finished().getOrDefault(r.id().toString(), 0) == r.value().result().getCount(), was + " -> " + again.progress(0) + " " + again.finished());
		// without energy it waits and loses nothing
		world(w -> ((MachineBlockEntity) w.getBlockEntity(p)).extract(Integer.MAX_VALUE));
		ticks(20);
		float stop = again.progress(0);
		ticks(40);
		check("waits without energy", again.busy() && again.status() == OmegaForgeBlockEntity.Status.NO_POWER && again.progress(0) == stop, again.status());
		// breaking any block takes the whole machine away and gives the item and the materials back
		cmd("gamemode survival");
		cmd("tp @s 0.5 -60 6.5");
		cmd("kill @e[type=item]");
		world(w -> w.breakBlock(new BlockPos(3, -60, 0), true));
		ticks(10);
		int[] left = world(w -> {
			int blocks = 0, items = 0;
			for (BlockPos q : BlockPos.iterate(-5, -60, -8, 5, -52, 3)) if (w.getBlockState(q).getBlock() instanceof BigMachineBlock) blocks++;
			for (var e : w.getEntitiesByType(net.minecraft.entity.EntityType.ITEM, e -> true)) if (e.getStack().isOf(dev.orbitwright.registry.ModItems.OMEGA_FORGE)) items += e.getStack().getCount();
			return new int[]{blocks, items};
		});
		int held = pilot(pl -> pl.getInventory().count(dev.orbitwright.registry.ModItems.OMEGA_FORGE));
		check("breaks as one machine", left[0] == 0 && left[1] + held == 1, left[0] + " blocks, " + left[1] + " items");
	}

	/** Pictures of all five stages of a longer project. */
	private void show() {
		BlockPos p = place("omega_forge", 0);
		fill(p);
		OmegaForgeBlockEntity be = at(p);
		hud(false);
		cmd("gamemode spectator");
		cmd("tp @s 3.6 -56.9 6.2");
		lookAt(.5, -57.9, -1.5);
		world(w -> {
			OmegaForgeBlockEntity f = (OmegaForgeBlockEntity) w.getBlockEntity(p);
			var all = OmegaForgeBlockEntity.recipes(w);
			int at = 0;
			while (!all.get(at).id().getPath().endsWith("dimensional_scanner")) at++;
			var pl = w.getServer().getPlayerManager().getPlayerList().getFirst();
			f.onButton(pl, at);
			int i = 0;
			for (CountedIngredient c : all.get(at).value().ingredients()) f.setStack(i++, c.display().copyWithCount(c.count()));
			return f.onButton(pl, OmegaForgeBlockEntity.START);
		});
		for (OmegaForgeBlockEntity.Stage s : OmegaForgeBlockEntity.Stage.ALL) {
			boolean there = until(700, () -> be.stage() == s && be.busy() && be.progress(0) > s.from() + s.part * .55f);
			check("reaches " + s, there, be.progress(0));
			shot("stage_" + s.ordinal());
			if (s.ordinal() > 0 && s.ordinal() < 4) {
				ticks(9);
				shot("stage_" + s.ordinal() + "b");
			}
			if (!there) return;
		}
		check("finishes", until(400, () -> !be.busy()) && !be.getStack(OmegaForgeBlockEntity.OUTPUT).isEmpty(), be.progress(0));
		ticks(20);
		shot("done");
	}

	private Incursion now() {
		return server(s -> Multiverse.get(s).incursion(Earth.HOME));
	}

	private void stabilizer() {
		BlockPos p = place("reality_stabilizer", 0);
		BlockPos anchor = place("spatial_anchor", 6);
		fill(p);
		fill(anchor);
		cmd("tp @s .5 -60 3.5 180 0");
		StabilizerBlockEntity be = at(p);
		open(p, StabilizerScreen.class);
		clickIn(300, 196, 141, 180);
		ticks(5);
		check("does nothing without an incursion", be.state() == StabilizerBlockEntity.State.IDLE, be.state());
		cmd("incursion start critical");
		ticks(10);
		AnchorBlockEntity an = at(anchor);
		check("the anchor holds and is counted", an.holding() && Other.anchors() == 1 && Other.hold(Earth.HOME) > 0, Other.anchors() + " " + Other.hold(Earth.HOME));
		clickIn(300, 196, 141, 180);
		check("starts through the button", until(20, () -> be.state() == StabilizerBlockEntity.State.RUNNING), be.state());
		long end = Harness.ticks + 2400;
		boolean seen = false, pictured = false;
		float top = 0;
		while (Harness.ticks < end && be.state() == StabilizerBlockEntity.State.RUNNING) {
			float s = be.swing(0), v = be.swing(1) - s;
			if (s + v * 22 > .2f) tap(GLFW.GLFW_KEY_A);
			else if (s + v * 22 < -.2f) tap(GLFW.GLFW_KEY_D);
			ticks(5);
			top = Math.max(top, be.lock());
			if (be.lock() > 30 && !seen) {
				seen = true;
				shot("screen");
			}
			if (be.lock() > 80 && !pictured) {
				pictured = true;
				shot("screen80");
			}
		}
		check("keeping it in the green completes the lock", be.state() == StabilizerBlockEntity.State.DONE, be.state() + " lock " + top);
		Incursion i = now();
		check("the incursion is stabilized", i != null && !i.running() && i.outcome() == dev.orbitwright.multiverse.Outcome.STABILIZED, i == null ? "none" : i.outcome());
		close();
		hud(false);
		cmd("gamemode spectator");
		cmd("tp @s 4 -58.5 9");
		lookAt(.5, -56, -1);
		ticks(10);
		shot("beam");
		cmd("gamemode creative");
		hud(true);
		check("and ends", until(900, () -> now() == null), now() == null ? "" : now().outcomeTicks());
		check("the Earth is still there", !Other.gone(Earth.CINDER) && !Other.gone(Earth.PRISMA) && !Other.gone(Earth.RIME) && !Other.gone(Earth.VIRIDIA), "");
		// nobody at the controls
		until(500, () -> be.state() == StabilizerBlockEntity.State.IDLE);
		fill(p);
		cmd("incursion start critical");
		ticks(10);
		float calm = now().stability();
		world(w -> ((StabilizerBlockEntity) w.getBlockEntity(p)).onButton(w.getServer().getPlayerManager().getPlayerList().getFirst(), StabilizerBlockEntity.TOGGLE));
		cmd("tick rate 100");
		boolean failed = until(6000, () -> be.state() != StabilizerBlockEntity.State.RUNNING) && be.state() == StabilizerBlockEntity.State.COOLING;
		cmd("tick rate 20");
		check("left alone it overheats and makes things worse", failed && now() != null && now().stability() < calm - 9, be.state() + " " + calm + " -> " + (now() == null ? "-" : now().stability()));
		front(p, 6, 2, 2);
		lookAt(.5, -58, -1);
		ticks(20);
		shot("failed");
	}

	private void breaker() {
		BlockPos sc = place("dimensional_scanner", -6), p = place("earthbreaker", 0), mon = place("multiverse_monitor", 6);
		for (BlockPos q : new BlockPos[]{sc, p, mon}) fill(q);
		cmd("incursion start emergence");
		cmd("tp @s -5.5 -60 3.5 180 0");
		ticks(10);
		Earth target = now().target;
		// emergence makes it known already; forget nothing, scan for the next one
		open(sc, ScannerScreen.class);
		clickIn(306, 184, 40, 170);
		ticks(70);
		shot("scan");
		ScannerBlockEntity s = at(sc);
		check("the scan finds another Earth", until(200, () -> s.found() != null) && Other.known(s.found()), s.found());
		ticks(10);
		shot("scanned");
		close();
		cmd("tp @s 6.5 -60 3.5 180 0");
		open(mon, MonitorScreen.class);
		ticks(20);
		shot("monitor");
		close();
		cmd("tp @s .5 -60 4.5 180 0");
		open(p, EarthbreakerScreen.class);
		EarthbreakerBlockEntity be = at(p);
		clickIn(316, 236, 237, 130);
		ticks(5);
		check("does not fire without a target and a lens", be.state() == EarthbreakerBlockEntity.State.IDLE, be.lack(false));
		int row = 0;
		for (Earth e : Earth.ALL) {
			if (e == target) break;
			if (e.alternate()) row++;
		}
		clickIn(316, 236, 60, 45 + row * 30);
		check("choosing the target", until(20, () -> be.target() == target), be.target());
		world(w -> {
			((MachineBlockEntity) w.getBlockEntity(p)).setStack(0, new ItemStack(dev.orbitwright.registry.ModItems.SINGULARITY_LENS));
			w.setBlockState(new BlockPos(0, -40, p.getZ()), Blocks.STONE.getDefaultState());
			return null;
		});
		ticks(5);
		check("needs the open sky", be.lack(false) == EarthbreakerBlockEntity.Lack.SKY, be.lack(false));
		cmd("setblock 0 -40 " + p.getZ() + " air");
		ticks(5);
		shot("ready");
		clickIn(316, 236, 237, 130);
		ticks(4);
		check("asks a second time", be.state() == EarthbreakerBlockEntity.State.IDLE, be.state());
		clickIn(316, 236, 237, 130);
		check("fires after the second click", until(20, () -> be.state() == EarthbreakerBlockEntity.State.CHARGING), be.state());
		ticks(60);
		shot("charging");
		close();
		hud(false);
		cmd("gamemode spectator");
		cmd("tp @s 9 -57.5 14");
		lookAt(0, -52, -2);
		ticks(150);
		shot("charge");
		check("fires", until(200, () -> be.state() == EarthbreakerBlockEntity.State.FIRING), be.state());
		ticks(14);
		shot("fire0");
		cmd("tp @s 0 -58 26");
		ticks(4);
		run(() -> {
			var d = be.aim();
			me().setYaw((float) Math.toDegrees(Math.atan2(-d.x, d.z)));
			me().setPitch((float) -Math.toDegrees(Math.asin(d.y)) + 14);
		});
		ticks(30);
		shot("fire1");
		ticks(260);
		shot("broken");
		check("its incursion ends as severed", now() == null || now().outcome() == dev.orbitwright.multiverse.Outcome.SEVERED, now() == null ? "over" : now().outcome());
		check("and is over in the end", until(1200, () -> now() == null), "");
		check("the target Earth is gone", Other.gone(target) && server(x -> Multiverse.get(x).gone(target)), target);
		check("the others are not", server(x -> java.util.Arrays.stream(Earth.ALL).filter(e -> Multiverse.get(x).gone(e)).count()) == 1, "");
		check("the lens is used up, the energy too", be.getStack(0).isEmpty() && be.stored() == 0, be.stored());
		check("that Earth cannot come any more", server(x -> Multiverse.get(x).start(Earth.HOME, dev.orbitwright.multiverse.Phase.ANOMALIES, target)) == null, "");
		cmd("incursion start emergence");
		check("another one can", now() != null && now().target != target, now() == null ? "-" : now().target);
		cmd("incursion stop");
		quitToTitle();
		load("machines_breaker");
		ticks(20);
		check("it stays gone after loading the world", Other.gone(target) && Other.log().size() >= 1, Other.log());
		cmd("incursion reset");
		ticks(5);
		check("until a reset brings it back", !Other.gone(target), "");
	}

	private void gate() {
		BlockPos sc = place("dimensional_scanner", 0);
		fill(sc);
		for (Earth e : Earth.ALL) if (e.alternate()) server(s -> {
			Multiverse.get(s).learn(e);
			return null;
		});
		ticks(5);
		int n = 0;
		for (Earth e : Earth.ALL) {
			if (!e.alternate()) continue;
			fill(sc);
			cmd("tp @s 1.9 -60 1.9 153 20");
			open(sc, ScannerScreen.class);
			clickIn(306, 184, 220, 41 + n++ * 24);
			ticks(4);
			if (e == Earth.CINDER) shot("screen");
			clickIn(306, 184, 111, 170);
			ScannerBlockEntity s = at(sc);
			check("opens a gate to " + e, until(20, s::gate) && s.target() == e, s.target());
			close();
			cmd("tp @s .5 -60 7.5 180 0");
			ticks(50);
			if (n < 3) shot("gate_" + e.key);
			key(GLFW.GLFW_KEY_W, true);
			boolean there = until(200, () -> mc.world != null && mc.world.getRegistryKey() == e.world());
			key(GLFW.GLFW_KEY_W, false);
			check("walking through it leads there", there, mc.world.getRegistryKey().getValue());
			ticks(60);
			check("and to a safe place", me().isAlive() && pilot(pl -> !pl.isInsideWall() && pl.getY() > -60), me().getPos());
			shot("arrived_" + e.key);
			// the way back
			var back = server(x -> x.getWorld(e.world()).getEntitiesByType(dev.orbitwright.registry.ModEntities.RIFT, r -> true).stream().map(net.minecraft.entity.Entity::getPos).findFirst().orElse(null));
			check("with a way back", back != null, back);
			if (back != null) {
				cmd("execute in " + e.world().getValue() + " run tp @s " + back.x + " " + (back.y + .2) + " " + back.z);
				check("that leads home", until(200, () -> mc.world != null && mc.world.getRegistryKey() == net.minecraft.world.World.OVERWORLD), mc.world.getRegistryKey().getValue());
				ticks(20);
				check("to the scanner", me().getPos().distanceTo(sc.toCenterPos()) < 14, me().getPos());
			}
			if (mc.world.getRegistryKey() != net.minecraft.world.World.OVERWORLD) cmd("execute in minecraft:overworld run tp @s 0 -60 4");
			world(w -> {
				ScannerBlockEntity b = (ScannerBlockEntity) w.getBlockEntity(sc);
				if (b.gate()) b.onButton(w.getServer().getPlayerManager().getPlayerList().getFirst(), ScannerBlockEntity.GATE);
				return null;
			});
			ticks(70);
		}
	}
}
