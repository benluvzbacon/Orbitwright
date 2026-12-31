package dev.orbitwright.harness;

import dev.orbitwright.block.ArmorBayBlock;
import dev.orbitwright.block.entity.ArmorBayBlockEntity;
import dev.orbitwright.cinema.Deployment;
import dev.orbitwright.client.render.PodRenderer;
import dev.orbitwright.entity.OrbitalPodEntity;
import dev.orbitwright.jim.Jim;
import dev.orbitwright.orbital.Orbital;
import dev.orbitwright.registry.ModAttachments;
import dev.orbitwright.registry.ModBlocks;
import dev.orbitwright.registry.ModItems;
import dev.orbitwright.suit.SuitLoadout;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.option.Perspective;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import net.minecraft.world.Heightmap;

import java.util.ArrayList;
import java.util.List;

/** What the suits can do. */
final class FilmActTwo extends FilmTest {
	private static final int R = 82, V = 86, B = 66, Y = 89, Z = 90, N = 78, G = 71, U = 85;
	private final String part;

	FilmActTwo(String part) {
		this.part = part;
	}

	@Override
	void play() {
		switch (part) {
			case "flight" -> flight();
			case "fight" -> fight();
			case "suits" -> suits();
			case "bays" -> bays();
			case "jim" -> jim();
			case "heavy" -> heavy();
			default -> nano();
		}
	}

	private void wear(SuitType t) {
		pilot(p -> {
			dev.orbitwright.suit.SuitManager.setLoadout(p, SuitLoadout.EMPTY);
			return null;
		});
		cmd("clear @s");
		cmd("orbitwright suit @s " + t.key);
		until(60, () -> SuitLoadout.of(me()).isComplete(t));
		cmd("orbitwright charge @s");
		ticks(50);
	}

	/** The levellest place around there: x, y, z. */
	private int[] level(int cx, int cz, int around, int size) {
		return world(w -> {
			int[] best = null;
			double least = 1e9;
			for (int x = cx - around; x <= cx + around; x += 6) for (int z = cz - around; z <= cz + around; z += 6) {
				double sum = 0, sq = 0;
				int n = 0;
				boolean wet = false;
				for (int i = -size; i <= size; i += 4) for (int k = -size; k <= size; k += 4) {
					w.getChunk(x + i >> 4, z + k >> 4);
					int y = w.getTopY(Heightmap.Type.MOTION_BLOCKING, x + i, z + k);
					wet |= !w.getFluidState(new BlockPos(x + i, y - 1, z + k)).isEmpty();
					sum += y;
					sq += y * (double) y;
					n++;
				}
				double var = sq / n - sum / n * (sum / n);
				if (!wet && var < least) {
					least = var;
					best = new int[]{x, w.getTopY(Heightmap.Type.MOTION_BLOCKING, x, z), z};
				}
			}
			System.out.println("LEVEL " + best[0] + " " + best[1] + " " + best[2] + " off by " + Math.sqrt(least));
			return best;
		});
	}

	private static int height(net.minecraft.server.world.ServerWorld w, double x, double z) {
		w.getChunk(MathHelper.floor(x) >> 4, MathHelper.floor(z) >> 4);
		return w.getTopY(Heightmap.Type.MOTION_BLOCKING, MathHelper.floor(x), MathHelper.floor(z));
	}

	// ------------------------------------------------------------------ flight

	private void flight() {
		stage("film_flight", false, GameMode.CREATIVE, true, 20);
		cmd("time set 700");
		cmd("tp @s 1354.5 126 1446.5 180 0");
		cmd("gamemode survival");
		wear(SuitType.MK_3);
		view(Perspective.THIRD_PERSON_BACK);
		settle(1200);
		cmd("fill 1346 122 1438 1362 128 1456 air replace short_grass");
		cmd("fill 1346 122 1438 1362 128 1456 air replace tall_grass");
		ticks(20);
		// up and away
		Vec3d base = call(() -> me().getPos());
		head(t -> new float[]{180, (float) lerp(ease((t - .5) / .6), 0, -78)});
		roll("takeoff", (t, d, v) -> {
			Vec3d p = me(d);
			v.pos = base.add(1.5, .35, -3.6);
			v.look = p.add(0, 1.2 + lerp(ease((t - 1) / 1.2), 0, -.4), 0);
			v.fov = (float) MathHelper.clamp(Math.toDegrees(2 * Math.atan(4.6 / Math.max(.1, v.pos.distanceTo(v.look)))), 26, 62);
		});
		at(.45);
		tap(Z);
		key(SPACE, true);
		at(.75);
		key(W, true);
		key(CTRL, true);
		cut(3);
		key(SPACE, false);
		// low over the river
		cmd("tp @s 1352 168 1452 180 0");
		head(t -> new float[]{(float) (180 + 14 * Math.sin(t * .7 + 1.2)), (float) lerp(ease(t / 3.4), 17, -4)});
		run(() -> Film.cam = null);
		ticks(25);
		cmd("tp @s 1352 166 1452 180 0");
		ticks(12);
		roll("river", (t, d, v) -> {
			Vec3d p = me(d);
			double yaw = me().getYaw(), a = ease(t / 4.6);
			v.pos = beside(p, yaw, lerp(a, -4.6, 2.0), lerp(a, .3, 1.7) + 1.5 * Math.sin(Math.PI * a), lerp(a, 3.4, -4.4));
			v.look = beside(p, yaw, 0, .8, lerp(a, -1, 5));
			v.fov = 74;
			v.roll = (float) (-9 * Math.cos(t * .7 + 1.2));
		});
		cut(6.5);
		// with the pilot's own eyes
		view(Perspective.FIRST_PERSON);
		hud(true);
		cmd("tp @s 1352 150 1430 180 0");
		head(t -> new float[]{(float) (178 + 8 * Math.sin(t * .8)), (float) (5 - 6 * ease(t / 3))});
		ticks(20);
		roll("visor", null);
		cut(4);
		hud(false);
		// above the clouds in the evening
		view(Perspective.THIRD_PERSON_BACK);
		cmd("time set 12720");
		cmd("tp @s 1354 236 1300 90 0");
		head(t -> new float[]{(float) (92 + 6 * Math.sin(t)), (float) (4 * Math.sin(t * .9))});
		ticks(40);
		roll("clouds", (t, d, v) -> {
			Vec3d p = me(d);
			double yaw = me().getYaw(), a = ease(t / 5);
			v.pos = beside(p, yaw, lerp(a, 4.2, 2.4), lerp(a, 1.9, .4), lerp(a, -4.6, -2.6));
			v.look = beside(p, yaw, lerp(a, 0, -1), .8, 7);
			v.fov = 70;
			v.roll = (float) lerp(a, -7, 6);
		});
		cut(5);
		key(W, false);
		key(CTRL, false);
	}

	// ------------------------------------------------------------------ against the night

	private void clearMobs() {
		world(w -> {
			List<net.minecraft.entity.Entity> l = new ArrayList<>();
			w.iterateEntities().forEach(l::add);
			for (var e : l) if (!(e instanceof net.minecraft.entity.player.PlayerEntity)) e.discard();
			return null;
		});
		ticks(2);
	}

	/** A half circle of the undead in front of the pilot, who looks along +z. */
	private void horde(int[] c, int n, double near, double far, int health) {
		clearMobs();
		String[] kinds = {"zombie", "husk", "zombie", "skeleton", "zombie", "husk"};
		java.util.Random r = new java.util.Random(11);
		for (int i = 0; i < n; i++) {
			double a = lerp((i + .5) / n, -.75, .75), far_ = lerp(r.nextDouble(), near, far), x = c[0] + .5 + Math.sin(a) * far_, z = c[2] + .5 + Math.cos(a) * far_;
			int y = world(w -> height(w, x, z));
			cmd(String.format(java.util.Locale.ROOT, "summon %s %.2f %d %.2f {PersistenceRequired:1b,HandItems:[{},{}],ArmorItems:[{},{},{},{id:\"minecraft:%s\",count:1}],Health:%df}", kinds[i % kinds.length], x, y, z, i % 3 == 0 ? "iron_helmet" : "leather_helmet", health));
		}
	}

	private Vec3d nearest(float delta) {
		LivingEntity best = null;
		double least = 1e9;
		for (var e : mc.world.getEntities()) if (e instanceof LivingEntity l && l != me() && l.isAlive() && l.squaredDistanceTo(me()) < least) {
			least = l.squaredDistanceTo(me());
			best = l;
		}
		return best == null ? null : best.getLerpedPos(delta).add(0, best.getHeight() * .6, 0);
	}

	private float[] aim = {0, 0};

	private float[] towards(Vec3d t, double quick) {
		if (t != null) {
			Vec3d d = t.subtract(me().getEyePos());
			float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z)), pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
			aim = new float[]{aim[0] + MathHelper.wrapDegrees(yaw - aim[0]) * (float) quick, aim[1] + (pitch - aim[1]) * (float) quick};
		}
		return aim;
	}

	private void fight() {
		stage("film_fight", false, GameMode.CREATIVE, true, 14);
		cmd("time set 12560");
		cmd("tp @s 1216 130 -1056 0 0");
		ticks(40);
		int[] c = level(1216, -1056, 90, 14);
		meadow(c[0], c[1], c[2], 26);
		cmd("tp @s " + (c[0] + .5) + " " + c[1] + " " + (c[2] + .5) + " 0 0");
		cmd("gamemode survival");
		cmd("effect give @s minecraft:resistance infinite 4 true");
		cmd("attribute @s minecraft:generic.knockback_resistance base set 1");
		wear(SuitType.MK_3);
		view(Perspective.THIRD_PERSON_BACK);
		settle(700);
		Vec3d at = call(() -> me().getPos());
		// blow after blow
		dev.orbitwright.config.OwConfig.get().abilityCooldown = 0;
		horde(c, 14, 9, 16, 8);
		ticks(10);
		head(t -> towards(nearest(1), .16));
		roll("pulsars", (t, d, v) -> {
			v.pos = at.add(lerp(ease(t / 5), 2.3, -2.0), lerp(ease(t / 5), 1.0, 1.7), lerp(ease(t / 5), -2.3, -2.7));
			v.look = at.add(lerp(ease(t / 5), -.6, .6), 1.1, 5);
			v.fov = 62;
		});
		for (int i = 0; i < 9; i++) {
			at(.5 + i * .5);
			int k = i % 2 == 0 ? R : V;
			key(k, true);
			ticks(2);
			key(k, false);
		}
		cut(5.5);
		// everything at once
		cmd("orbitwright charge @s");
		cmd("tp @s " + at.x + " " + at.y + " " + at.z + " -42 4");
		horde(c, 18, 8, 13, 20);
		look(-42, 4);
		head(t -> new float[]{(float) lerp(ease((t - 1.2) / 2.4), -42, 42), 5});
		roll("corebeam", (t, d, v) -> {
			double a = ease(t / 4);
			v.pos = at.add(lerp(a, -3.2, -3.6), lerp(a, .7, 2.6), lerp(a, 2.6, -3.4));
			v.look = at.add(lerp(a, .3, 1.0), 1.25, lerp(a, .4, 4));
			v.fov = 60;
		});
		key(B, true);
		cut(4.5);
		key(B, false);
		// from above
		cmd("orbitwright charge @s");
		cmd("tp @s " + at.x + " " + at.y + " " + at.z + " 0 10");
		tap(Z);
		hold(SPACE, 26);
		ticks(10);
		horde(c, 18, 11, 18, 20);
		lookAt(at.x, at.y + 1, at.z + 13);
		tap(G);
		ticks(10);
		aim = new float[]{0, 25};
		head(t -> towards(at.add(0, .5, 12), .2));
		roll("missiles", (t, d, v) -> {
			Vec3d p = me(d);
			double a = ease(t / 3.5);
			v.pos = p.add(lerp(a, -2.6, -3.4), lerp(a, .2, 1.8), lerp(a, 1.9, -3.0));
			v.look = p.add(lerp(a, .4, 1.2), lerp(a, .9, -1.6), lerp(a, 0, 5));
			v.fov = 64;
		});
		at(.6);
		tap(Y);
		at(1.9);
		tap(Y);
		cut(4);
		tap(Z);
	}

	// ------------------------------------------------------------------ all of them

	/** A dark room with two bands of light behind whoever stands in the middle and looks along +z. */
	private void studio() {
		world(w -> {
			BlockState dark = Blocks.BLACK_CONCRETE.getDefaultState(), gray = Blocks.GRAY_CONCRETE.getDefaultState(), lamp = Blocks.SEA_LANTERN.getDefaultState();
			for (int x = -9; x <= 9; x++) for (int y = -61; y <= -51; y++) for (int z = -7; z <= 10; z++) {
				boolean shell = Math.abs(x) == 9 || y == -61 || y == -51 || z == -7 || z == 10;
				BlockState s = shell ? dark : Blocks.AIR.getDefaultState();
				if (y == -61) s = (Math.abs(x) + Math.abs(z)) % 2 == 0 ? Blocks.POLISHED_DEEPSLATE.getDefaultState() : Blocks.DEEPSLATE_TILES.getDefaultState();
				if (z == -7 && y > -60 && y < -53 && (Math.abs(x) == 3 || Math.abs(x) == 6)) s = lamp;
				if (z == -7 && Math.abs(x) < 3 && y > -61) s = gray;
				if (y == -51 && Math.abs(x) == 4 && z > -5 && z < 6) s = lamp;
				w.setBlockState(new BlockPos(x, y, z), s, 2);
			}
			for (int x : new int[]{-3, 3}) w.setBlockState(new BlockPos(x, -58, 4), Blocks.LIGHT.getDefaultState(), 2);
			return null;
		});
		ticks(10);
	}

	private void suits() {
		stage("film_suits", true, GameMode.CREATIVE, false, 5);
		cmd("time set 18000");
		studio();
		view(Perspective.THIRD_PERSON_BACK);
		int n = 0;
		for (SuitType t : SuitType.values()) {
			wear(t);
			cmd("tp @s 0.5 -60 0.5 0 0");
			boolean big = t == SuitType.MK_44;
			int side = n++ % 2 == 0 ? 1 : -1;
			head(s -> new float[]{(float) (side * lerp(ease(s / 1.6), 34, 8)), 0});
			run(() -> {
				me().bodyYaw = me().prevBodyYaw = side * 30;
			});
			ticks(12);
			roll("suit_" + t.key, (s, d, v) -> {
				double a = s / 1.6, k = big ? 1.55 : 1;
				v.pos = v(.5 + side * lerp(a, -.85, -.35) * k, -60 + lerp(a, .8, 1.15) * k, .5 + lerp(a, 2.75, 2.3) * k);
				v.look = v(.5, -60 + lerp(a, 1.05, 1.15) * k, .5);
				v.fov = 45;
			});
			cut(1.6);
		}
	}

	static void bay(Script s, BlockPos at, Direction front, SuitType suit) {
		s.pilot(p -> {
			for (int i = 0; i < 3; i++) p.getWorld().setBlockState(at.up(i), ModBlocks.ARMOR_BAY.getDefaultState().with(ArmorBayBlock.FACING, front).with(ArmorBayBlock.PART, i), 2);
			ArmorBayBlockEntity b = (ArmorBayBlockEntity) p.getWorld().getBlockEntity(at);
			b.claim(p);
			b.insert(ArmorBayBlockEntity.CAPACITY);
			if (suit != null) for (SuitSlot l : SuitSlot.VALUES) b.putPiece(l, ModItems.charged(ModItems.piece(suit, l)));
			return null;
		});
		s.ticks(3);
	}

	private void bays() {
		stage("film_bays", true, GameMode.CREATIVE, false, 6);
		cmd("time set 18000");
		FilmActOne.hall(this);
		SuitType[] row = {SuitType.MK_1, SuitType.MK_2, SuitType.MK_3, SuitType.MK_4, SuitType.MK_5, SuitType.MK_42, SuitType.MK_43, SuitType.MK_50, SuitType.MK_85};
		for (int i = 0; i < row.length; i++) bay(this, new BlockPos((i - 4) * 2, -60, -6), Direction.SOUTH, row[i]);
		cmd("tp @s 0.5 -60 1.5 180 0");
		view(Perspective.THIRD_PERSON_BACK);
		ticks(40);
		head(t -> new float[]{180, 0});
		roll("bays", keys(new double[]{0, -7.6, -58.9, -1.6, -6.4, -58.7, -6, 52}, new double[]{2.5, .2, -58.6, -.6, .9, -58.6, -6, 54}, new double[]{5, 1.5, -58.0, 5.4, .5, -58.6, -5, 60}));
		cut(5);
	}

	// ------------------------------------------------------------------ Jim

	private void earpiece() {
		pilot(p -> {
			p.getInventory().setStack(30, new ItemStack(ModItems.EARPIECE));
			return null;
		});
		until(40, () -> me().hasAttached(ModAttachments.EARPIECE));
	}

	private void say(String s) {
		run(() -> me().networkHandler.sendChatMessage(s));
	}

	private void jim() {
		stage("film_jim", false, GameMode.CREATIVE, true, 20);
		cmd("time set 900");
		cmd("tp @s 1354.5 126 1446.5 0 0");
		cmd("gamemode survival");
		cmd("effect give @s minecraft:resistance infinite 4 true");
		settle(1200);
		int[] c = level(1354, 1440, 30, 5);
		meadow(c[0], c[1], c[2], 13);
		cmd("tp @s " + (c[0] + .5) + " " + c[1] + " " + (c[2] + .5) + " 0 0");
		int by = world(w -> height(w, c[0] + .5, c[2] - 24));
		BlockPos home = new BlockPos(c[0], by, c[2] - 24);
		bay(this, home, Direction.SOUTH, SuitType.MK_42);
		earpiece();
		view(Perspective.THIRD_PERSON_BACK);
		ticks(20);
		// one part after the other
		for (int take = 0; take < 2; take++) {
			look(0, 0);
			pilot(p -> Jim.next = Deployment.Kind.PREHENSILE);
			say("Jim call MK 42");
			until(60, () -> Deployment.of(me()) != null);
			Vec3d p = call(() -> me().getPos());
			roll(take == 0 ? "parts_own" : "parts", take == 0 ? null : (t, d, v) -> {
				double a = t / 9, turn = lerp(a, 2.5, .15);
				v.pos = p.add(Math.sin(turn) * lerp(a, 3.6, 2.9), lerp(a, 1.7, 1.2), Math.cos(turn) * lerp(a, 3.6, 2.9));
				v.look = p.add(0, 1.15, 0);
				v.fov = 58;
			});
			cut(9);
			until(300, () -> Deployment.of(me()) == null);
			ticks(10);
			if (take == 0) {
				say("Jim send it back");
				until(60, () -> Deployment.of(me()) != null);
				until(300, () -> Deployment.of(me()) == null);
				ticks(40);
			}
		}
		say("Jim send it back");
		until(60, () -> Deployment.of(me()) != null);
		until(300, () -> Deployment.of(me()) == null);
		ticks(60);
		// caught while falling
		int g = world(w -> height(w, 1352, 1380));
		System.out.println("GROUND " + g);
		cmd("effect give @s minecraft:slow_falling 5 0 true");
		cmd("tp @s 1352.5 " + (g + 130) + " 1395.5 180 20");
		ticks(30);
		cmd("effect clear @s minecraft:slow_falling");
		cmd("tp @s 1352.5 " + (g + 130) + " 1395.5 180 20");
		head(t -> new float[]{180, (float) lerp(ease((t - 2.6) / .8), 35, -6)});
		roll("catch", (t, d, v) -> {
			Vec3d p = me(d);
			double a = ease(t / 5);
			v.pos = p.add(lerp(a, 3.4, -2.6), lerp(a, 2.6, .4), lerp(a, -2.6, -4.6));
			v.look = p.add(0, .9, 0);
			v.fov = 68;
			v.roll = (float) lerp(a, 9, -5);
		});
		at(.5);
		say("Jim call MK 42");
		until(80, () -> SuitLoadout.of(me()).isComplete(SuitType.MK_42));
		System.out.println("CAUGHT at " + Film.time());
		tap(Z);
		key(W, true);
		key(CTRL, true);
		cut(6.5);
		key(W, false);
		key(CTRL, false);
	}

	// ------------------------------------------------------------------ the heavy one

	private OrbitalPodEntity pod() {
		return call(() -> PodRenderer.PODS.stream().filter(e -> !e.isRemoved()).findFirst().orElse(null));
	}

	private float clock() {
		OrbitalPodEntity e = pod();
		return e == null ? -1 : call(() -> e.clock(0));
	}

	private void heavy() {
		stage("film_heavy", false, GameMode.CREATIVE, true, 14);
		cmd("time set 12400");
		cmd("tp @s 1216 130 -1056 0 0");
		ticks(40);
		int[] c = level(1216, -1056, 90, 14);
		meadow(c[0], c[1], c[2], 26);
		cmd("tp @s " + (c[0] + .5) + " " + c[1] + " " + (c[2] + .5) + " 0 0");
		cmd("gamemode survival");
		cmd("effect give @s minecraft:resistance infinite 4 true");
		cmd("orbitwright unlock @s all");
		cmd("item replace entity @s hotbar.8 with orbitwright:orbital_uplink");
		pilot(p -> {
			Orbital.link(p, p.getInventory().getStack(8));
			return null;
		});
		view(Perspective.THIRD_PERSON_BACK);
		settle(700);
		System.out.println("STATUS " + pilot(p -> Orbital.status(p, Orbital.findSite(p.getServerWorld(), p.getBlockPos(), p.getBlockPos().add(0, 0, 12)))));
		boolean sent = pilot(p -> Orbital.deploy(p, p.getBlockPos().add(0, 0, 12)));
		check("the heavy one is on its way", sent && until(60, () -> !PodRenderer.PODS.isEmpty()), "");
		Vec3d site = call(() -> pod().getPos());
		while (clock() < 215) ticks(1);
		run(() -> me().lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES, site.add(0, 30, 0)));
		roll("drop", (t, d, v) -> {
			OrbitalPodEntity e = PodRenderer.PODS.isEmpty() ? null : PodRenderer.PODS.iterator().next();
			Vec3d at = e == null ? site : e.getPos().add(e.offset(d));
			double a = ease((t - 5) / 2.2);
			v.pos = site.add(lerp(a, -8.5, -6.8), lerp(a, .8, 1.5), lerp(a, -15.5, -8.5));
			v.look = at.add(0, lerp(ease((t - 5.5) / 1.5), 3, 1.6), 0);
			if (at.y - site.y > 60) v.look = v.pos.add(at.subtract(v.pos).normalize().multiply(20));
			v.fov = 62;
		});
		cut(10.5);
		until(500, () -> pod() != null && pod().phase() == OrbitalPodEntity.Phase.READY);
		Vec3d front = call(() -> pod().getPos().add(Vec3d.fromPolar(0, pod().getYaw()).multiply(3.4)));
		cmd("tp @s " + front.x + " " + front.y + " " + front.z);
		run(() -> {
			Film.head = null;
			me().lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES, pod().getPos().add(0, 1.6, 0));
		});
		ticks(5);
		key(W, true);
		until(60, () -> Deployment.of(me()) != null);
		key(W, false);
		roll("board", null);
		cut(9);
		until(200, () -> Deployment.of(me()) == null);
		ticks(10);
		float yaw = call(() -> pod().getYaw());
		head(t -> new float[]{yaw, 6});
		hold(W, 30);
		clearMobsNear();
		roll("mammoth", (t, d, v) -> {
			Vec3d p = me(d);
			double a = ease(t / 4);
			v.pos = beside(p, yaw, lerp(a, 1.8, -2.4), lerp(a, .5, 1.0), lerp(a, 5.6, 5.0));
			v.look = p.add(0, lerp(a, 1.9, 1.5), 0);
			v.fov = 60;
		});
		key(W, true);
		at(2);
		key(W, false);
		at(2.3);
		tap(Y);
		cut(4.5);
	}

	private void clearMobsNear() {
		world(w -> {
			List<net.minecraft.entity.Entity> l = new ArrayList<>();
			w.iterateEntities().forEach(l::add);
			for (var e : l) if (e instanceof LivingEntity && !(e instanceof net.minecraft.entity.player.PlayerEntity)) e.discard();
			return null;
		});
	}

	// ------------------------------------------------------------------ a suit that flows

	private void nano() {
		stage("film_nano", true, GameMode.CREATIVE, false, 5);
		cmd("time set 18000");
		studio();
		view(Perspective.THIRD_PERSON_BACK);
		cmd("tp @s 0.5 -60 0.5 0 0");
		ticks(30);
		for (SuitType t : new SuitType[]{SuitType.MK_85, SuitType.MK_50}) {
			pilot(p -> {
				dev.orbitwright.suit.SuitManager.setLoadout(p, SuitLoadout.EMPTY);
				return null;
			});
			ticks(60);
			head(s -> new float[]{(float) lerp(ease(s / 3), 24, -6), 0});
			roll("nano_" + t.key, (s, d, v) -> {
				double a = ease(s / 3.2);
				v.pos = v(.5 + lerp(a, 1.5, -.7), -60 + lerp(a, .9, 1.55), .5 + lerp(a, 2.6, 1.9));
				v.look = v(.5, -60 + lerp(a, 1.0, 1.45), .5);
				v.fov = 46;
			});
			cmd("orbitwright suit @s " + t.key);
			cut(3.6);
			ticks(20);
			head(s -> new float[]{-20, 0});
			ticks(10);
			roll("tool_" + t.key, (s, d, v) -> {
				double a = ease(s / 2.4);
				v.pos = v(.5 + lerp(a, -1.6, 1.4), -60 + lerp(a, 1.0, 1.3), .5 + lerp(a, 2.7, 3.0));
				v.look = v(.5, -60 + 1.1, .5);
				v.fov = 50;
			});
			at(.3);
			key(Y, true);
			cut(2.6);
			key(Y, false);
			ticks(20);
		}
	}
}
