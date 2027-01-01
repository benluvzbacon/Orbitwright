package dev.orbitwright.harness;

import dev.orbitwright.multiverse.Earth;
import dev.orbitwright.multiverse.Incursion;
import dev.orbitwright.multiverse.Multiverse;
import net.minecraft.world.GameMode;
import net.minecraft.util.math.BlockPos;
import org.joml.Vector3f;
import dev.orbitwright.client.multiverse.Floaters;

/** Pictures of every phase of an incursion and of the four alternate Earths. */
final class IncursionLook extends Script {
	private final String part;

	IncursionLook(String part) {
		this.part = part;
	}

	private void face(double up) {
		Vector3f d = server(s -> {
			Incursion i = Multiverse.get(s).incursion(Earth.HOME);
			return i == null ? new Vector3f(0, .3f, 1) : Incursion.direction(i.seed, i.step());
		});
		look(Math.toDegrees(Math.atan2(-d.x, d.z)), -Math.toDegrees(Math.asin(d.y)) + up);
	}

	/** Puts the running incursion at a part of its phase. */
	static void at(Script s, float part) {
		s.server(v -> {
			try {
				Multiverse m = Multiverse.get(v);
				Incursion i = m.incursion(Earth.HOME);
				var ticks = Incursion.class.getDeclaredField("ticks");
				ticks.setAccessible(true);
				ticks.setInt(i, (int) (i.length() * part));
				var sync = Multiverse.class.getDeclaredField("sync");
				sync.setAccessible(true);
				sync.setInt(m, 0);
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
			return null;
		});
		s.ticks(25);
	}

	@Override
	void play() {
		create("look_" + part, false, GameMode.CREATIVE);
		hud(true);
		cmd("gamemode spectator");
		cmd("time set 5000");
		switch (part) {
			case "phases" -> {
				cmd("tp @s 0 140 0");
				ticks(60);
				for (String p : new String[]{"anomalies", "instability", "emergence", "critical", "final"}) {
					cmd("incursion reset");
					cmd("incursion start " + p);
					ticks(90);
					face(8);
					ticks(30);
					shot(p);
					if (!p.equals("critical") && !p.equals("final")) check("no blocks float at " + p, Floaters.count() == 0, String.valueOf(Floaters.count()));
				}
				cmd("time set 18000");
				cmd("incursion reset");
				cmd("incursion start emergence");
				ticks(60);
				face(8);
				ticks(30);
				shot("night");
			}
			case "lift" -> {
				cmd("incursion start critical");
				BlockPos on = server(s -> {
					for (int r = 0; r < 60; r++) for (int a = 0; a < 8; a++) {
						int x = (int) (Math.cos(a * .785) * r * 24), z = (int) (Math.sin(a * .785) * r * 24);
						var w = s.getOverworld();
						w.getChunk(x >> 4, z >> 4);
						BlockPos p = w.getTopPosition(net.minecraft.world.Heightmap.Type.WORLD_SURFACE, new BlockPos(x, 0, z));
						if (w.getBlockState(p.down()).isOf(net.minecraft.block.Blocks.GRASS_BLOCK)) return p;
					}
					return new BlockPos(0, 100, 0);
				});
				cmd("tp @s " + on.getX() + " " + (on.getY() + 2) + " " + on.getZ());
				ticks(60);
				for (Object[] step : new Object[][]{{"critical", .3f}, {"critical", .8f}, {"final", .5f}}) {
					if (step[0].equals("final")) cmd("incursion advance");
					at(this, (float) step[1]);
					ticks(190);
					face(30);
					ticks(30);
					int n = Floaters.count();
					String name = step[0] + "" + (int) ((float) step[1] * 10);
					shot(name);
					hud(false);
					look(mc.player.getYaw() + 100, -6);
					ticks(4);
					shot(name + "_side");
					hud(true);
					check("blocks float at " + name, n > (step[0].equals("final") ? 50 : 8), String.valueOf(n));
					check("they rise", Floaters.highest(on.getY()) > 6, String.format("%.1f", Floaters.highest(on.getY())));
				}
				int fps = mc.getCurrentFps();
				check("frames per second with all of them", fps > 30, String.valueOf(fps));
				cmd("incursion resolve");
				ticks(20);
				shot("falling");
				until(400, () -> Floaters.count() == 0);
				check("they fall back and are gone", Floaters.count() == 0, String.valueOf(Floaters.count()));
			}
			case "through" -> {
				cmd("tp @s 0 140 0");
				Object[][] way = {{"instability", .5f}, {"emergence", .1f}, {"emergence", .5f}, {"emergence", .9f}, {"critical", .2f}, {"critical", .5f}, {"critical", .9f}, {"final", .6f}, {"final", .97f}};
				for (int k = 0; k < way.length; k++) {
					if (k == 0 || !way[k][0].equals(way[k - 1][0])) {
						cmd(k == 0 ? "incursion start instability" : "incursion advance");
						ticks(20);
					}
					at(this, (float) way[k][1]);
					face(4);
					ticks(40);
					shot("" + k);
				}
			}
			case "ends" -> {
				cmd("tp @s 0 140 0");
				cmd("incursion start critical");
				ticks(60);
				server(s -> {
					Multiverse m = Multiverse.get(s);
					m.destroy(s, m.incursion(Earth.HOME).target, Earth.HOME);
					return null;
				});
				for (int i = 0; i < 9; i++) {
					face(6);
					ticks(i == 0 ? 20 : 88);
					shot("severed" + i);
				}
				cmd("incursion reset");
				cmd("incursion start final");
				ticks(20);
				server(s -> {
					Multiverse m = Multiverse.get(s);
					m.end(m.incursion(Earth.HOME), dev.orbitwright.multiverse.Outcome.COLLAPSE);
					return null;
				});
				for (int i = 0; i < 8; i++) {
					face(10);
					ticks(180);
					shot("collapse" + i);
				}
			}
			default -> {
				Earth e = Earth.byKey(part);
				cmd("execute in orbitwright:earth_" + part + " run tp @s 0 150 0");
				ticks(200);
				for (int i = 0; i < 4; i++) {
					look(i * 90 + 30, 12);
					ticks(40);
					shot("" + i);
				}
				Vector3f d = switch (e) {
					case CINDER -> new Vector3f(-.35f, .62f, -.70f);
					case VIRIDIA -> new Vector3f(.62f, .44f, .38f);
					case RIME -> new Vector3f(.15f, .34f, -.93f);
					default -> new Vector3f(-.55f, .58f, .60f);
				};
				d.normalize();
				look(Math.toDegrees(Math.atan2(-d.x, d.z)), -Math.toDegrees(Math.asin(d.y)) + 12);
				ticks(10);
				shot("sky");
				cmd("time set 18000");
				ticks(40);
				shot("night");
			}
		}
		check("still connected", mc.world != null, "");
	}
}
