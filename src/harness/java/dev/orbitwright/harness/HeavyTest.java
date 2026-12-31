package dev.orbitwright.harness;

import dev.orbitwright.cinema.Deployment;
import dev.orbitwright.client.cinema.Cinema;
import dev.orbitwright.client.render.PodRenderer;
import dev.orbitwright.client.screen.OrbitalScreen;
import dev.orbitwright.entity.OrbitalPodEntity;
import dev.orbitwright.orbital.Descent;
import dev.orbitwright.orbital.Orbital;
import dev.orbitwright.orbital.OrbitalState;
import dev.orbitwright.registry.ModItems;
import dev.orbitwright.suit.SuitLoadout;
import dev.orbitwright.suit.SuitType;
import net.minecraft.client.option.Perspective;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import org.lwjgl.glfw.GLFW;

/** The Mammoth from orbit. */
final class HeavyTest extends Script {
	private final int part;

	HeavyTest(int part) {
		this.part = part;
	}

	private OrbitalPodEntity pod() {
		return call(() -> PodRenderer.PODS.stream().filter(e -> !e.isRemoved()).findFirst().orElse(null));
	}

	private float clock() {
		OrbitalPodEntity e = pod();
		return e == null ? -1 : call(() -> e.clock(0));
	}

	private OrbitalPodEntity.Phase phase() {
		OrbitalPodEntity e = pod();
		return e == null ? null : call(e::phase);
	}

	private void watch() {
		OrbitalPodEntity e = pod();
		if (e == null) return;
		Vec3d p = call(() -> e.getPos().add(e.offset(0)).add(0, 2, 0));
		lookAt(p.x, p.y, p.z);
	}

	private void uplink() {
		pilot(p -> {
			p.setStackInHand(Hand.MAIN_HAND, new ItemStack(ModItems.UPLINK));
			return null;
		});
		until(40, () -> me().getMainHandStack().isOf(ModItems.UPLINK));
		ticks(2);
		look(0, -20);
		use();
	}

	private void deploy() {
		until(60, () -> mc.currentScreen instanceof OrbitalScreen);
		ticks(36);
		click((mc.getWindow().getScaledWidth() - 340) / 2.0 + 256, (mc.getWindow().getScaledHeight() - 212) / 2.0 + 172, 0);
	}

	private Orbital.Status status() {
		return pilot(p -> Orbital.status(p, Orbital.findSite(p.getServerWorld(), p.getBlockPos(), p.getBlockPos())));
	}

	private int checksum(BlockPos at) {
		return pilot(p -> {
			int h = 0;
			for (BlockPos b : BlockPos.iterate(at.add(-7, -4, -7), at.add(7, 6, 7))) h = h * 31 + net.minecraft.block.Block.getRawIdFromState(p.getWorld().getBlockState(b));
			return h;
		});
	}

	@Override
	void play() {
		if (part == 1 || part == 4) {
			rules();
			return;
		}
		if (part == 5) {
			back();
			return;
		}
		create("heavy", part != 2, part != 2 ? GameMode.SURVIVAL : GameMode.CREATIVE);
		cmd("time set " + (part == 2 ? 13400 : 5000));
		if (part == 0) {
			cmd("tp @s 0.5 -60 0.5 0 0");
			uplink();
			check("the uplink opens its interface", until(20, () -> mc.currentScreen instanceof OrbitalScreen), mc.currentScreen);
			ticks(8);
			shot("screen_search");
			ticks(40);
			shot("screen_locked");
			check("without the blueprint there is no delivery", status() == Orbital.Status.LOCKED, status());
			close();
			cmd("orbitwright unlock @s all");
			uplink();
			until(20, () -> mc.currentScreen instanceof OrbitalScreen);
			ticks(38);
			shot("screen_ready");
			check("the first use registers a Mammoth in orbit", status() == Orbital.Status.READY, status());
			double sx = (mc.getWindow().getScaledWidth() - 340) / 2.0, sy = (mc.getWindow().getScaledHeight() - 212) / 2.0;
			click(sx + 10 + 160 * (44 + 9.5) / 88, sy + 40 + 160 * (44 + 12.5) / 88, 0);
			ticks(16);
			shot("screen_site");
			click(sx + 256, sy + 172, 0);
		} else if (part == 3) {
			cmd("tp @s 0.5 -60 0.5 0 0");
			cmd("orbitwright unlock @s all");
			uplink();
			deploy();
		} else {
			cmd("locate biome minecraft:plains");
			cmd("spreadplayers 200 200 0 40 false @s");
			ticks(40);
			uplink();
			deploy();
		}
		check("a pod is on its way", until(40, () -> !PodRenderer.PODS.isEmpty()), phase());
		until(40, () -> mc.currentScreen == null);
		BlockPos site = call(() -> pod().getBlockPos());
		int before = checksum(site);
		if (part == 0) check("it comes down where the map was clicked", site.isWithinDistance(new BlockPos(9, -60, 12), 1.5), site);
		check("nothing is worn while it falls", worn() == 0, worn());
		if (part == 3) {
			board();
			return;
		}
		if (part == 0) {
			look(180, 0);
			ticks(4);
			shot("arrow");
		}
		double last = 1e9;
		boolean down = true;
		for (int t : new int[]{34, 60, 85, 110, 140, 170, 200, 215, 230, 250, 270, 290, 305, 320, 332, 342, 350, 356}) {
			while (clock() < t && phase() == OrbitalPodEntity.Phase.APPROACH) ticks(1);
			watch();
			double h = call(() -> pod().offset(0).y);
			down &= h <= last;
			last = h;
			shot("fall_" + String.format("%03d", t));
			if (t == 110 || t == 200) {                                         // the same through binoculars
				run(() -> mc.options.getFov().setValue(30));
				ticks(3);
				watch();
				shot("fall_" + t + "_zoom");
				run(() -> mc.options.getFov().setValue(70));
			}
		}
		check("the height falls steadily", down, last);
		check("it lands", until(60, () -> pod().phase() == OrbitalPodEntity.Phase.OPENING), phase());
		watch();
		for (int t : new int[]{1, 4, 8, 14, 20, 26, 32, 38, 44}) {
			while (clock() < t && phase() == OrbitalPodEntity.Phase.OPENING) ticks(1);
			shot("open_" + String.format("%03d", t));
		}
		check("it waits open", until(60, () -> pod().phase() == OrbitalPodEntity.Phase.READY), phase());
		ticks(10);
		shot("ready");
		check("no block has changed at the landing site", checksum(site) == before, site);
	}

	private void board() {
		check("it waits open", until(500, () -> pod() != null && pod().phase() == OrbitalPodEntity.Phase.READY), phase());
		Vec3d front = call(() -> pod().getPos().add(Vec3d.fromPolar(0, pod().getYaw()).multiply(3.4)));
		cmd("tp @s " + front.x + " " + front.y + " " + front.z);
		watch();
		look(call(() -> me().getYaw()), 5);
		ticks(3);
		shot("before");
		key(GLFW.GLFW_KEY_W, true);
		check("walking into it starts the boarding", until(60, () -> Deployment.of(me()) != null), "");
		key(GLFW.GLFW_KEY_W, false);
		for (int t : new int[]{4, 10, 16, 22, 27, 32, 36, 40, 44, 48, 53, 58, 63, 68, 74, 80, 86, 92, 98, 104, 110, 116, 120, 124, 128, 134, 140, 147, 153, 159, 165, 171}) {
			while (time() < t) ticks(1);
			if (time() == 999) break;
			shot("board_" + String.format("%03d", t));
		}
		check("a complete Mammoth is worn at the end", until(80, () -> Deployment.of(me()) == null) && worn() == 6 && call(() -> SuitLoadout.of(me()).suit()) == SuitType.MK_44, worn());
		ticks(10);
		shot("inside");
		check("the view points out of the capsule", Math.abs(net.minecraft.util.math.MathHelper.wrapDegrees(call(() -> me().getYaw()) - call(() -> pod().getYaw()))) < 5, call(() -> me().getYaw()));
		hold(GLFW.GLFW_KEY_W, 26);
		view(Perspective.THIRD_PERSON_FRONT);
		ticks(5);
		shot("worn");
		tap(GLFW.GLFW_KEY_N);
		ticks(5);
		shot("worn_opening");
		ticks(14);
		shot("worn_open");
		tap(GLFW.GLFW_KEY_N);
		ticks(20);
		key(GLFW.GLFW_KEY_W, true);
		ticks(9);
		shot("worn_walk");
		ticks(5);
		shot("worn_walk2");
		key(GLFW.GLFW_KEY_W, false);
		look(call(() -> pod().getYaw()), 0);
		hold(GLFW.GLFW_KEY_W, 60);
		view(Perspective.FIRST_PERSON);
		watch();
		check("the empty shell leaves", until(60, () -> pod() == null || pod().phase() == OrbitalPodEntity.Phase.DEPARTING), phase());
		for (int t : new int[]{12, 26, 40, 60, 84}) {
			while (clock() >= 0 && clock() < t) ticks(1);
			watch();
			shot("leave_" + String.format("%03d", t));
		}
		view(Perspective.THIRD_PERSON_BACK);
		look(0, 0);
		tap(GLFW.GLFW_KEY_Z);
		hold(GLFW.GLFW_KEY_SPACE, 30);
		check("it flies", call(() -> me().getY()) > -58, call(() -> me().getY()));
	}

	private void back() {
		create("heavy", true, GameMode.SURVIVAL);
		cmd("orbitwright unlock @s all");
		cmd("orbitwright suit @s mk_44");
		ticks(30);
		pilot(p -> {
			dev.orbitwright.suit.SuitManager.stopFlight(p);
			SuitLoadout.of(p).pieces().forEach(s -> s.set(dev.orbitwright.registry.ModComponents.ENERGY, 100));
			return null;
		});
		ticks(20);
		pilot(p -> {
			ItemStack u = new ItemStack(ModItems.UPLINK);
			u.set(dev.orbitwright.registry.ModComponents.LINKED, p.getUuid());
			p.setStackInHand(Hand.MAIN_HAND, u);
			return null;
		});
		until(40, () -> me().getMainHandStack().isOf(ModItems.UPLINK));
		ticks(2);
		use();
		until(20, () -> mc.currentScreen instanceof OrbitalScreen);
		ticks(20);
		shot("screen_return");
		click((mc.getWindow().getScaledWidth() - 340) / 2.0 + 256, (mc.getWindow().getScaledHeight() - 212) / 2.0 + 172, 0);
		check("it can be sent back", until(40, () -> SuitLoadout.of(me()).isEmpty()) && pilot(p -> OrbitalState.get(p.server).peek(p.getUuid()) != null), worn());
		check("it is charged up there", pilot(p -> OrbitalState.get(p.server).peek(p.getUuid()).stream().allMatch(s -> dev.orbitwright.item.SuitPieceItem.energy(s) == dev.orbitwright.item.SuitPieceItem.capacity(s))), "");
		for (int t : new int[]{2, 8, 14, 20, 26, 32, 38, 44, 50, 58, 66, 74, 79, 83, 88, 94, 100, 107, 115}) {
			while (clock() >= 0 && clock() < t) ticks(1);
			shot("sent_back_" + String.format("%03d", t));
		}
	}

	private int time() {
		Cinema c = call(() -> Cinema.of(me()));
		return c == null ? 999 : (int) c.time(0);
	}

	/** What must not happen: landings indoors or in the Nether, lost suits, broken houses. */
	private void rules() {
		create("heavy_rules", true, GameMode.CREATIVE);
		cmd("tp @s 0.5 -60 0.5 0 0");
		pilot(p -> {
			p.setStackInHand(Hand.MAIN_HAND, new ItemStack(ModItems.UPLINK));
			Orbital.link(p, p.getMainHandStack());
			return null;
		});
		if (part == 4) {
			pilot(p -> Orbital.deploy(p, new BlockPos(0, -60, 8)));
			reload();
			return;
		}
		cmd("fill -60 -40 -60 0 -40 0 stone");
		cmd("fill -60 -40 0 0 -40 60 stone");
		cmd("fill 0 -40 -60 60 -40 0 stone");
		cmd("fill 0 -40 0 60 -40 60 stone");
		ticks(5);
		BlockPos s = pilot(p -> Orbital.findSite(p.getServerWorld(), p.getBlockPos(), p.getBlockPos()));
		check("under a roof the site is on the roof, never inside", s != null && s.getY() == -39, s);
		for (int x = -60; x < 60; x += 40) for (int z = -60; z < 60; z += 40) cmd("fill " + x + " -39 " + z + " " + (x + 39) + " -39 " + (z + 39) + " minecraft:water");
		check("no site on water", status() == Orbital.Status.NO_SITE, status());
		cmd("fill -20 -40 -20 20 -39 20 air");
		cmd("setblock 3 -60 0 minecraft:oak_fence");
		cmd("fill 5 -60 -3 8 -57 3 minecraft:oak_planks hollow");
		s = pilot(p -> Orbital.findSite(p.getServerWorld(), p.getBlockPos(), new BlockPos(6, -60, 0)));
		BlockPos f = s;
		check("it keeps clear of houses", s != null && world(w -> {
			for (BlockPos b : BlockPos.iterate(f.add(-2, 1, -2), f.add(2, 6, 2))) if (!w.getBlockState(b).isAir()) return false;
			return true;
		}), s);
		pilot(p -> Orbital.deploy(p, new BlockPos(0, -60, 8)));
		ticks(60);
		check("one at a time", !pilot(p -> Orbital.deploy(p, new BlockPos(0, -60, -8))), status());
		cmd("execute in minecraft:the_nether run tp @s 0 100 0");
		ticks(30);
		check("no delivery to the Nether", !pilot(p -> Orbital.deploy(p, p.getBlockPos().add(5, 0, 5))) && pilot(p -> Orbital.findSite(p.getServerWorld(), p.getBlockPos(), p.getBlockPos()) == null || p.getWorld().getDimension().hasCeiling()), status());
	}

	private void reload() {
		ticks(40);
		quitToTitle();
		load("heavy_rules");
		check("a delivery goes on after leaving the world", until(60, () -> !PodRenderer.PODS.isEmpty()), phase());
		until(400, () -> !PodRenderer.PODS.isEmpty() && pod() != null && pod().phase() == OrbitalPodEntity.Phase.READY);
		check("and still lands", phase() == OrbitalPodEntity.Phase.READY, phase());
		Vec3d at = call(() -> pod().getPos());
		pilot(p -> {
			p.getServerWorld().getEntitiesByClass(OrbitalPodEntity.class, new net.minecraft.util.math.Box(BlockPos.ofFloored(at)).expand(3), e -> true).forEach(net.minecraft.entity.Entity::discard);
			return null;
		});
		check("a pod that is removed returns its suit to orbit", pilot(p -> OrbitalState.get(p.server).peek(p.getUuid()) != null), "");
		pilot(p -> Orbital.deploy(p, new BlockPos(0, -60, 8)));
		until(500, () -> pod() != null && pod().phase() == OrbitalPodEntity.Phase.READY);
		Vec3d b = call(() -> pod().getPos());
		cmd("tp @s " + b.x + " " + b.y + " " + b.z);
		until(20, () -> Deployment.of(me()) != null);
		while (time() < 50) ticks(1);
		quitToTitle();
		load("heavy_rules");
		ticks(15);
		check("leaving while boarding still ends in the suit", worn() == 6, worn());
		pilot(p -> {
			dev.orbitwright.suit.SuitManager.setLoadout(p, SuitLoadout.EMPTY);
			return null;
		});
	}
}
