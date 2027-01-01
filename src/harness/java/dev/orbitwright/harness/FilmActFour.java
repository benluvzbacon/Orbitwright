package dev.orbitwright.harness;

import dev.orbitwright.block.MachineBlock;
import dev.orbitwright.block.entity.MachineBlockEntity;
import dev.orbitwright.client.horizon.Horizon;
import dev.orbitwright.client.multiverse.Other;
import dev.orbitwright.client.space.SpaceProbe;
import dev.orbitwright.entity.WorkshopBotEntity;
import dev.orbitwright.multiverse.Earth;
import dev.orbitwright.multiverse.Homes;
import dev.orbitwright.multiverse.Incursion;
import dev.orbitwright.multiverse.Multiverse;
import dev.orbitwright.multiverse.Outcome;
import dev.orbitwright.multiverse.Phase;
import dev.orbitwright.registry.ModBlocks;
import dev.orbitwright.registry.ModItems;
import dev.orbitwright.space.Voyage;
import dev.orbitwright.suit.SuitFlag;
import dev.orbitwright.suit.SuitLoadout;
import dev.orbitwright.suit.SuitType;
import dev.orbitwright.weather.Skies;
import net.minecraft.client.option.Perspective;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import net.minecraft.world.Heightmap;
import org.joml.Vector3f;

import java.lang.reflect.Field;
import java.util.Locale;

/** Scratches and the robot that mends them, worlds that are cubes, and the end of one of them. */
final class FilmActFour extends FilmTest {
	private static final int Z = 90;
	/** The other Earth comes over the far end of the valley. */
	private static final long SEED = 45711L << 8 | 0x5B;
	private final String part;

	FilmActFour(String part) {
		this.part = part;
	}

	@Override
	void play() {
		switch (part) {
			case "scars" -> scars();
			case "robot" -> robot();
			case "cube" -> cube();
			case "earths" -> earths();
			case "omen" -> omen();
			case "cover" -> cover();
			case "lift" -> lift();
			case "flee" -> flee();
			default -> end();
		}
	}

	private void wear(SuitType t) {
		cmd("orbitwright suit @s " + t.key);
		until(60, () -> SuitLoadout.of(me()).isComplete(t));
		cmd("orbitwright charge @s");
		ticks(50);
	}

	private void hover(String to, float yaw, float pitch) {
		cmd("tp @s " + to + " " + yaw + " " + pitch);
		look(yaw, pitch);
		ticks(5);
		if (!pilot(SuitFlag.FLYING::on)) tap(Z);
		ticks(5);
		cmd("tp @s " + to + " " + yaw + " " + pitch);
		ticks(3);
		if (!pilot(SuitFlag.HOVER::on)) tap(72);
	}

	// ------------------------------------------------------------------ scratches

	private void scars() {
		stage("film_scars", false, GameMode.CREATIVE, true, 14);
		cmd("time set 12400");
		cmd("tp @s 1354.5 126 1446.5 180 0");
		cmd("gamemode survival");
		cmd("gamerule naturalRegeneration true");
		cmd("effect give @s minecraft:instant_health infinite 2 true");
		settle(900);
		int x = 1354, z = 1446, y = world(w -> w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z));
		meadow(x, y, z, 15);
		for (Object[] s : new Object[][]{{SuitType.MK_3, "marks"}, {SuitType.MK_85, "crumble"}}) {
			cmd("kill @e[type=!player]");
			cmd("tp @s " + (x + .5) + " " + y + " " + (z + .5) + " 200 0");
			wear((SuitType) s[0]);
			view(Perspective.THIRD_PERSON_BACK);
			Vec3d base = v(x + .5, y, z + .5);
			world(w -> {
				for (int i = 0; i < 2; i++) {                                       // from behind, so that they stay out of the picture
					MobEntity m = EntityType.ZOMBIE.spawn(w, new BlockPos(x - 3 + 5 * i, y, z + 4), SpawnReason.COMMAND);
					m.setBaby(false);
					m.equipStack(net.minecraft.entity.EquipmentSlot.HEAD, new ItemStack(net.minecraft.item.Items.IRON_HELMET));
					m.setTarget(w.getPlayers().getFirst());
				}
				return null;
			});
			ready();
			head(t -> new float[]{200, 4});
			roll((String) s[1], (t, d, v) -> {
				double a = lerp(ease(t / 6), 28, -34), far = lerp(ease(t / 6), 3.4, 2.5);
				Vec3d p = me(d).multiply(1, 0, 1).add(0, base.y, 0);
				v.pos = beside(p, 200, Math.sin(Math.toRadians(a)) * far, lerp(ease(t / 6), 1.1, 1.55), Math.cos(Math.toRadians(a)) * far);
				v.look = p.add(0, 1.18, 0);
				v.fov = 50;
			});
			for (double t : new double[]{1.3, 2.8, 4.1}) {
				at(t);
				double side = t == 2.8 ? 1.6 : -1.4;
				world(w -> w.createExplosion(null, base.x + side, base.y + .9, base.z - 2.6, 2.1f, net.minecraft.world.World.ExplosionSourceType.NONE));
				if (t > 2) cmd("orbitwright wear @s " + (t > 4 ? 82 : 55));
				if (t == 2.8) cmd("kill @e[type=zombie]");                             // the blast takes them, and the view of the suit is free
			}
			cut(6.5);
		}
	}

	// ------------------------------------------------------------------ the robot

	private WorkshopBotEntity bot() {
		return world(w -> w.getEntitiesByClass(WorkshopBotEntity.class, new net.minecraft.util.math.Box(-20, -62, -20, 20, -40, 30), e -> true).getFirst());
	}

	private void robot() {
		stage("film_robot", true, GameMode.CREATIVE, false, 6);
		cmd("time set 18000");
		FilmActOne.hall(this);
		for (String[] m : new String[][]{{"-9", "2", "flux_core_generator", "east"}, {"-9", "5", "energy_storage", "east"}, {"-9", "8", "component_fabricator", "east"}, {"9", "8", "research_computer", "west"}, {"9", "11", "assembly_table", "west"}}) cmd("setblock " + m[0] + " -60 " + m[1] + " orbitwright:" + m[2] + "[facing=" + m[3] + "]");
		for (int i = -2; i <= 2; i++) {
			int x = i * 2;
			world(w -> {
				for (int k = 0; k < 3; k++) w.setBlockState(new BlockPos(x, -60 + k, -6), ModBlocks.ARMOR_BAY.getDefaultState().with(dev.orbitwright.block.ArmorBayBlock.FACING, Direction.SOUTH).with(dev.orbitwright.block.ArmorBayBlock.PART, k), 2);
				return null;
			});
			SuitType t = new SuitType[]{SuitType.MK_2, SuitType.MK_4, SuitType.MK_42, SuitType.MK_43, SuitType.MK_85}[i + 2];
			pilot(p -> {
				var b = (dev.orbitwright.block.entity.ArmorBayBlockEntity) p.getWorld().getBlockEntity(new BlockPos(x, -60, -6));
				b.claim(p);
				b.insert(50_000);
				for (var s : dev.orbitwright.suit.SuitSlot.VALUES) b.putPiece(s, new ItemStack(ModItems.piece(t, s)));
				return null;
			});
		}
		BlockPos dock = new BlockPos(6, -60, 2);
		world(w -> {
			w.setBlockState(dock, ModBlocks.ROBOT_DOCK.getDefaultState().with(MachineBlock.FACING, Direction.WEST));
			((MachineBlockEntity) w.getBlockEntity(dock)).insert(200_000);
			return null;
		});
		cmd("gamemode survival");
		cmd("tp @s 0.5 -60 3.5 0 0");
		wear(SuitType.MK_3);
		cmd("orbitwright wear @s 72");
		view(Perspective.THIRD_PERSON_BACK);
		pilot(p -> {
			p.getServerWorld().spawnEntity(new WorkshopBotEntity(p.getServerWorld(), p, new Vec3d(3.2, -60, 7.5), 130, new ItemStack(ModItems.WORKSHOP_BOT)));
			return null;
		});
		head(t -> new float[]{0, 0});
		ticks(12);
		roll("bot_comes", (t, d, v) -> {
			v.pos = v(lerp(ease(t / 5), -3.0, -2.2), lerp(ease(t / 5), -59.2, -58.7), lerp(ease(t / 5), 7.4, 6.2));
			v.look = v(lerp(ease(t / 3), 2.0, .9), -59.0, lerp(ease(t / 3), 5.6, 4.0));
			v.fov = 56;
		});
		cut(5);
		until(200, () -> bot().job() == WorkshopBotEntity.Job.REPAIR);
		cmd("orbitwright wear @s 72");
		ticks(24);
		Vec3d b = world(w -> bot().getPos());
		System.out.println("BOT works at " + b);
		roll("bot_weld", (t, d, v) -> {
			double a = lerp(ease(t / 7), -62, -24);
			v.pos = beside(v(.5, -60, 3.5), 0, Math.sin(Math.toRadians(a)) * 3.0, lerp(ease(t / 7), 1.3, 1.75), Math.cos(Math.toRadians(a)) * 3.0);
			v.look = v(.5, -58.75, 3.5).lerp(b.add(0, 1.0, 0), .28);
			v.fov = 50;
		});
		cut(7);
		pilot(p -> {
			for (var s : dev.orbitwright.suit.SuitSlot.VALUES) dev.orbitwright.suit.SuitManager.mend(p, s, 9999);
			return null;
		});
		ticks(3);
		Vec3d c = world(w -> bot().getPos());
		roll("bot_proud", (t, d, v) -> {
			v.pos = c.add(lerp(ease(t / 4), -2.3, -1.9), lerp(ease(t / 4), 1.0, 1.35), lerp(ease(t / 4), 1.9, 2.3));
			v.look = c.add(0, .9, 0);
			v.fov = 48;
		});
		cut(4);
		cmd("tp @s -3.5 -60 -1.5 -60 0");
		pilot(p -> {
			bot().sendHome();
			return null;
		});
		ticks(4);
		roll("bot_dock", (t, d, v) -> {
			v.pos = v(lerp(ease(t / 7), 1.0, 2.6), lerp(ease(t / 7), -58.4, -58.9), lerp(ease(t / 7), 6.0, 5.2));
			v.look = v(5.6, -59.4, 2.5);
			v.fov = 52;
		});
		cut(7);
	}

	// ------------------------------------------------------------------ cubes

	private void cube() {
		stage("film_cube", false, GameMode.CREATIVE, true, 8);
		cmd("time set 3000");
		cmd("tp @s 1354 700 1400 180 0");
		cmd("gamemode survival");
		cmd("effect give @s minecraft:resistance infinite 4 true");
		wear(SuitType.MK_85);
		view(Perspective.THIRD_PERSON_BACK);
		hover("1354 700 1400", 180, 0);
		until(900, () -> SpaceProbe.charted() && SpaceProbe.ready() && Horizon.complete() > .97f);
		hover("1354 1500 1400", 180, 0);
		ticks(60);
		float[] e = call(() -> towards(SpaceProbe.earth().negate()));
		// the whole cube behind the pilot
		cmd("tp @s 1354 2300 1400 " + (e[0] + 180) + " 0");
		ticks(40);
		float[] q = call(() -> towards(SpaceProbe.earth().negate()));
		head(t -> new float[]{q[0] + 205, 6});
		roll("cube", (t, d, v) -> {
			Vec3d p = me(d), to = Vec3d.fromPolar(q[1], q[0]), side = to.crossProduct(new Vec3d(0, 1, 0)).normalize(), up = side.crossProduct(to).normalize();
			double a = lerp(ease(t / 7), -.55, .38);
			v.pos = p.add(0, 1, 0).add(to.multiply(-4.0 * Math.cos(a))).add(side.multiply(4.0 * Math.sin(a))).add(up.multiply(.5));
			v.look = p.add(0, 1, 0).add(to.multiply(6)).add(side.multiply(lerp(ease(t / 7), 1.3, -1.0)));
			v.fov = 62;
		});
		cut(7);
		// and the Moon
		cmd("gamemode spectator");
		cmd("effect clear @s");
		for (Object[] k : new Object[][]{{.72, "moon_cube", 6.0}}) {
			double s = (double) k[0];
			Vec3d at = Voyage.point(s), to = Voyage.heading(s);
			float[] h = towards(new Vector3f((float) to.x, (float) to.y, (float) to.z));
			cmd(String.format(Locale.ROOT, "execute in orbitwright:deep_space run tp @s %.2f %.2f %.2f %.1f %.1f", at.x, at.y, at.z, h[0], h[1]));
			look(h[0], h[1]);
			ticks(20);
			until(300, SpaceProbe::land);
			ticks(40);
			double length = (double) k[2];
			roll((String) k[1], (t, d, v) -> {
				double x = lerp(t / length, s, s + .12);
				Vec3d p = Voyage.point(x), g = Voyage.heading(x);
				float[] r = towards(new Vector3f((float) g.x, (float) g.y, (float) g.z));
				v.pos = p;
				v.yaw = r[0] + (float) lerp(t / length, -9, 3);
				v.pitch = r[1] + 2;
				v.fov = 58;
			});
			cut(length);
		}
		// a last look: morning over the edge
		cmd("execute in minecraft:overworld run tp @s 1354 1500 1400 -90 12");
		until(300, () -> Homes.is(mc.world) && SpaceProbe.charted());
		cmd("time set 21700");
		ticks(80);
		head(t -> new float[]{-90, 12});
		roll("edge_dawn", (t, d, v) -> {
			v.pos = me(d).add(0, 1.6, 0);
			v.yaw = (float) lerp(t / 12, -98, -84);
			v.pitch = (float) lerp(t / 12, 4.5, 0);
			v.fov = 64;
			mc.world.setTimeOfDay((long) lerp(t / 12, 21500, 22900));
		});
		cut(12);
	}

	/** Four of the others: where the camera starts, where it looks. */
	private void earths() {
		stage("film_earths", false, GameMode.CREATIVE, true, 16);
		cmd("gamemode spectator");
		cmd("time set 2600");
		for (Object[] e : new Object[][]{{"viridia", 0, 0, 78}, {"rime", 0, 0, 192}, {"prisma", 0, 0, 42}, {"cinder", 0, 0, 84}}) {
			String n = (String) e[0];
			int x = (int) e[1], z = (int) e[2], yaw = (int) e[3];
			cmd("execute in orbitwright:earth_" + n + " run tp @s " + x + " 170 " + z + " " + yaw + " 8");
			until(300, () -> mc.world.getRegistryKey().getValue().getPath().equals("earth_" + n));
			settle(700);
			int ground = server(s -> {
				var w = s.getPlayerManager().getPlayerList().getFirst().getServerWorld();
				return Math.max(w.getSeaLevel(), w.getTopY(Heightmap.Type.MOTION_BLOCKING, x, z));
			});
			System.out.println("GROUND " + n + " " + ground);
			if (DRAFT) {
				roll("turn_" + n, (t, d, v) -> {
					v.pos = v(x, ground + 22, z);
					v.yaw = (int) t * 60;
					v.pitch = 6;
					v.fov = 70;
				});
				cut(6);
			} else {
				roll("earth_" + n, (t, d, v) -> {
					Vec3d to = Vec3d.fromPolar(0, yaw);
					v.pos = v(x, ground + lerp(ease(t / 3.5), 17, 23), z).add(to.multiply(t * 9));
					v.yaw = yaw + (float) lerp(t / 3.5, -5, 5);
					v.pitch = (float) lerp(ease(t / 3.5), 4, 7);
					v.fov = 72;
				});
				cut(3.5);
			}
		}
	}

	private static float[] towards(Vector3f d) {
		return new float[]{(float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)))};
	}

	// ------------------------------------------------------------------ the other Earth

	private static Field field(Class<?> c, String n) {
		try {
			Field f = c.getDeclaredField(n);
			f.setAccessible(true);
			return f;
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private static final Field PHASE = field(Incursion.class, "phase"), TICKS = field(Incursion.class, "ticks"), SEEDS = field(Incursion.class, "seed"), FORCE = field(Incursion.class, "violence"), SINCE = field(Incursion.class, "outcomeTicks"), SYNC = field(Multiverse.class, "sync");

	/** An hour in a few seconds: puts an incursion at a step of its way. */
	private static void put(Incursion i, double step) {
		if (i == null || !i.running()) return;
		try {
			Phase p = Phase.ALL[Math.clamp((int) step, 0, 4)];
			if (i.phase() != p) PHASE.set(i, p);
			TICKS.setInt(i, (int) Math.round(Math.min(.995, step - p.ordinal()) * i.length()));
		} catch (IllegalAccessException e) {
			throw new IllegalStateException(e);
		}
	}

	/** Both sides of the game, so that neither puts the other back. */
	private void lead(double step) {
		put(Other.here(), step);
		var s = mc.getServer();
		if (s != null) put(Multiverse.get(s).incursion(Earth.HOME), step);
	}

	private void begin(String earth, double step) {
		cmd("incursion start anomalies " + earth);
		server(s -> {
			Multiverse m = Multiverse.get(s);
			Incursion i = m.incursion(Earth.HOME);
			try {
				SEEDS.setLong(i, SEED);
				FORCE.setFloat(i, 1);
				SYNC.setInt(m, 0);
			} catch (IllegalAccessException e) {
				throw new IllegalStateException(e);
			}
			put(i, step);
			return null;
		});
		ticks(30);
	}

	private void storm(String kind) {
		cmd("orbitwright weather " + kind);
		world(w -> {
			Skies s = Skies.get(w);
			for (int i = 0; i < 1400; i++) s.forward(w);
			return null;
		});
		ticks(120);
	}

	private void omen() {
		stage("film_omen", false, GameMode.CREATIVE, true, 16);
		cmd("time set 12300");
		cmd("tp @s 1354 200 1470 180 0");
		cmd("gamemode survival");
		cmd("effect give @s minecraft:resistance infinite 4 true");
		wear(SuitType.MK_85);
		view(Perspective.THIRD_PERSON_BACK);
		hover("1354 168 1470", 180, -14);
		settle(1100);
		begin("rime", .9);
		head(t -> new float[]{180, -12});
		ticks(40);
		// a spark, then a hole in the sky
		roll("omen", (t, d, v) -> {
			lead(lerp(Math.min(1, t / 8.3), .95, 2.25));
			Vec3d p = me(d);
			double a = ease(t / 8.3);
			v.pos = p.add(lerp(a, 2.6, 1.7), lerp(a, .6, .3), lerp(a, 6.4, 5.2));
			v.yaw = (float) lerp(a, 176, 180);
			v.pitch = (float) lerp(a, -19, -25);
			v.fov = 66;
		});
		cut(8.3);
		storm("overcast");
		roll("arrive", (t, d, v) -> {
			lead(lerp(Math.min(1, t / 8), 2.25, 3.35));
			double a = ease(t / 8);
			v.pos = v(1354, 150, 1480).add(lerp(a, -10, 8), lerp(a, 0, 6), 0);
			v.yaw = 180;
			v.pitch = (float) lerp(a, -30, -38);
			v.fov = 72;
		});
		cut(8);
		storm("storm");
		head(t -> new float[]{180, -12});
		roll("loom", (t, d, v) -> {
			lead(lerp(Math.min(1, t / 7), 3.35, 4.45));
			double a = ease(t / 7);
			v.pos = v(1352, 176, 1520).add(0, 0, lerp(a, 0, -26));
			v.yaw = (float) lerp(a, 190, 176);
			v.pitch = (float) lerp(a, -25, -37);
			v.fov = 78;
		});
		cut(7);
	}

	/** The picture for the front of it all: he looks at us, and has not seen what is behind him. */
	private void cover() {
		stage("film_cover", false, GameMode.CREATIVE, true, 16);
		cmd("time set 12300");
		cmd("tp @s 1354 200 1470 180 0");
		cmd("gamemode survival");
		cmd("effect give @s minecraft:resistance infinite 4 true");
		wear(SuitType.MK_85);
		view(Perspective.THIRD_PERSON_BACK);
		hover("1354 168 1470", 8, -4);
		settle(1100);
		head(t -> new float[]{8, -4});
		for (String e : new String[]{"cinder", "viridia", "prisma", "rime"}) {
			cmd("incursion stop");
			cmd("incursion reset");
			ticks(20);
			begin(e, 2.95);
			for (int i = 0; i < 2; i++) {
				double right = new double[]{1.35, 1.1}[i], back = new double[]{2.6, 2.3}[i], up = new double[]{-.1, -.3}[i], step = new double[]{2.95, 3.12}[i], pitch = new double[]{-30, -35}[i];
				roll("cover_" + e + i, (t, d, v) -> {
					lead(step);
					Vec3d p = me(d);
					v.pos = p.add(right, up, back);
					v.yaw = 180;
					v.pitch = (float) pitch;
					v.fov = 72;
				});
				cut(.5);
			}
		}
	}

	private void lift() {
		stage("film_lift", false, GameMode.CREATIVE, true, 12);
		cmd("time set 11800");
		BlockPos village = world(w -> w.locateStructure(net.minecraft.registry.tag.StructureTags.VILLAGE, new BlockPos(0, 64, 0), 80, false));
		System.out.println("VILLAGE " + village);
		cmd("gamemode spectator");
		cmd("tp @s " + village.getX() + " 110 " + village.getZ() + " 180 10");
		settle(900);
		int vx = village.getX(), vz = village.getZ(), y = world(w -> w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, vx, vz + 34));
		cmd("tp @s " + vx + " " + (y + 9) + " " + (vz + 34) + " 180 0");
		begin("cinder", 4.2);
		storm("storm");
		head(t -> new float[]{180, 0});
		until(260, () -> dev.orbitwright.client.multiverse.Floaters.count() > 60);
		ticks(160);
		roll("lift", (t, d, v) -> {
			lead(lerp(Math.min(1, t / 8), 4.2, 4.6));
			double a = ease(t / 8);
			v.pos = v(vx + lerp(a, -6, 5), y + lerp(a, 2.2, 8), vz + lerp(a, 40, 32));
			v.yaw = (float) lerp(a, 172, 185);
			v.pitch = (float) lerp(a, -2, -25);
			v.fov = 70;
		});
		cut(8);
		ticks(100);
		roll("islands", (t, d, v) -> {
			lead(4.6);
			double a = ease(t / 6);
			v.pos = v(vx + lerp(a, 16, 9), y + lerp(a, 16, 21), vz + lerp(a, 30, 24));
			v.yaw = (float) lerp(a, 150, 166);
			v.pitch = (float) lerp(a, -8, -20);
			v.fov = 74;
		});
		cut(6);
	}

	private void collapse(int since) {
		server(s -> {
			Multiverse m = Multiverse.get(s);
			Incursion i = m.incursion(Earth.HOME);
			if (i.running()) m.end(i, Outcome.COLLAPSE);
			try {
				SINCE.setInt(i, since);
				SYNC.setInt(m, 0);
			} catch (IllegalAccessException e) {
				throw new IllegalStateException(e);
			}
			return null;
		});
	}

	private void flee() {
		stage("film_flee", false, GameMode.CREATIVE, true, 14);
		cmd("time set 12100");
		cmd("tp @s 1354.5 126 1446.5 180 0");
		cmd("gamemode survival");
		cmd("effect give @s minecraft:resistance infinite 4 true");
		wear(SuitType.MK_85);
		settle(1000);
		int x = 1354, z = 1446, y = world(w -> w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z));
		meadow(x, y, z, 15);
		cmd("tp @s " + (x + .5) + " " + y + " " + (z + .5) + " 180 0");
		view(Perspective.THIRD_PERSON_BACK);
		begin("rime", 4.6);
		storm("storm");
		until(200, () -> dev.orbitwright.client.multiverse.Floaters.count() > 40);
		Vec3d base = v(x + .5, y, z + .5);
		head(t -> new float[]{180, (float) lerp(ease(t / 2), 0, -42)});
		// he looks up
		roll("stand", (t, d, v) -> {
			lead(lerp(Math.min(1, t / 5), 4.6, 4.9));
			double a = ease(t / 5);
			v.pos = base.add(lerp(a, -1.5, 1.2), lerp(a, .5, .9), lerp(a, 3.4, 4.4));
			v.look = base.add(0, lerp(a, 1.9, 3.3), 0);
			v.fov = 74;
		});
		cut(5);
		collapse(300);
		ticks(20);
		head(t -> new float[]{180, (float) lerp(ease((t - .4) / .6), -30, -82)});
		roll("flee", (t, d, v) -> {
			Vec3d p = me(d);
			double a = ease((t - .8) / 1.6);
			v.pos = new Vec3d(lerp(a, base.x + 2.2, p.x + 1.6), lerp(a, base.y + .6, p.y - 5.2), lerp(a, base.z + 4.0, p.z + 3.8));
			v.look = p.add(0, 1.4, 0);
			v.fov = 78;
		});
		at(.5);
		tap(Z);
		key(SPACE, true);
		at(.9);
		key(W, true);
		key(CTRL, true);
		cut(6);
		key(SPACE, false);
		key(W, false);
		key(CTRL, false);
	}

	/** Seen from space. */
	private void end() {
		stage("film_end", false, GameMode.CREATIVE, true, 8);
		cmd("time set 3600");
		cmd("tp @s 1354 700 1400 180 0");
		cmd("gamemode survival");
		cmd("effect give @s minecraft:resistance infinite 4 true");
		wear(SuitType.MK_85);
		view(Perspective.THIRD_PERSON_BACK);
		hover("1354 700 1400", 180, 0);
		until(900, () -> SpaceProbe.charted() && SpaceProbe.ready() && Horizon.complete() > .97f);
		hover("1354 1500 1400", 180, 0);
		begin("rime", 4.9);
		collapse(540);
		ticks(26);
		Film.Cam watch = (t, d, v) -> {
			Vector3f m = SpaceProbe.earth().negate().normalize().add(new Vector3f(dev.orbitwright.client.space.OtherEarths.now.dir)).normalize();
			Vec3d p = me(d).add(0, 1.0, 0), to = new Vec3d(m), side = to.crossProduct(new Vec3d(0, 1, 0)).normalize(), up = side.crossProduct(to).normalize();
			double a = lerp(t / 14, -.30, .30);
			v.pos = p.add(to.multiply(-5.2)).add(side.multiply(1.9 + a)).add(up.multiply(1.5));
			v.look = v.pos.add(to.multiply(20));
			v.fov = 72;
		};
		float[] h = call(() -> towards(SpaceProbe.earth().negate()));
		head(t -> new float[]{h[0], 30});
		roll("collide", watch);
		cut(18);
		until(600, () -> server(s -> Homes.get(s).now()) == 2);
		until(600, () -> Homes.number(mc.world.getRegistryKey()) == 2 && SpaceProbe.charted() && SpaceProbe.ready());
		ticks(130);
		cmd("tp @s ~ 1900 ~ 180 0");
		cmd("time set 2500");
		ticks(60);
		float[] e = call(() -> towards(SpaceProbe.earth().negate()));
		head(t -> new float[]{e[0] + (float) lerp(t / 8, 24, -14), 34});
		roll("new_earth", (t, d, v) -> {
			Vec3d p = me(d).add(0, 1.0, 0), to = Vec3d.fromPolar(e[1], e[0]), side = to.crossProduct(new Vec3d(0, 1, 0)).normalize(), up = side.crossProduct(to).normalize();
			double a = ease(t / 8);
			v.pos = p.add(to.multiply(lerp(a, -3.4, -5.4))).add(side.multiply(lerp(a, 1.0, 1.9))).add(up.multiply(lerp(a, .5, 1.3)));
			v.look = v.pos.add(to.multiply(20)).add(up.multiply(lerp(a, 1.5, 3.5)));
			v.fov = 68;
		});
		cut(8);
	}
}
