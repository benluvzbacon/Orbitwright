package dev.orbitwright.client.gfx;

import dev.orbitwright.client.suit.SuitAnim;
import dev.orbitwright.config.OwConfig;
import dev.orbitwright.entity.MicroMissileEntity;
import dev.orbitwright.entity.PulsarBoltEntity;
import dev.orbitwright.entity.RiftEntity;
import dev.orbitwright.entity.StarshipEntity;
import dev.orbitwright.suit.SuitAbilities;
import dev.orbitwright.suit.SuitFlag;
import dev.orbitwright.suit.SuitLoadout;
import dev.orbitwright.suit.SuitType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Lights that move: reactors, thrusters, shots, machines at work. The brightest and nearest ones light up what is around them, on the graphics card only. */
public final class Lamps {
	public static final int MOST = 12;

	public record Lamp(float x, float y, float z, float reach, float r, float g, float b, float weight) {}

	/** Light of something that is drawn: known only once it is, so it shines in the next picture. */
	private record Glow(Vec3d at, float reach, int rgb, float power) {}

	private static final List<Lamp> NOW = new ArrayList<>();
	private static final List<Glow> GLOWS = new ArrayList<>();
	private static Vec3d cam = Vec3d.ZERO;

	/** @param power how bright, 1 is like a torch held in the hand */
	public static void add(Vec3d at, float reach, int rgb, float power) {
		if (power < .01f || reach < .5f) return;
		Vec3d p = at.subtract(cam);
		double d = p.length();
		if (d > 72 + reach) return;
		float r = (rgb >> 16 & 255) / 255f, g = (rgb >> 8 & 255) / 255f, b = (rgb & 255) / 255f;
		NOW.add(new Lamp((float) p.x, (float) p.y, (float) p.z, reach, r * r * power, g * g * power, b * b * power, (float) (power * reach / (4 + d))));
	}

	/** For renderers. @param at relative to the camera */
	public static void glow(Vec3d at, float reach, int rgb, float power) {
		if (power > .01f && GLOWS.size() < 64 && !Pipeline.casting()) GLOWS.add(new Glow(at.add(MinecraftClient.getInstance().gameRenderer.getCamera().getPos()), reach, rgb, power));
	}

	/** What shines right now. */
	public static List<Lamp> now() {
		return List.copyOf(NOW);
	}

	static List<Lamp> gather(ClientWorld w, Vec3d camera, float delta) {
		NOW.clear();
		cam = camera;
		int most = switch (OwConfig.get().graphics.lighting) {
			case 0 -> 0;
			case 1 -> 4;
			case 2 -> 8;
			default -> MOST;
		};
		if (most == 0 || !Pipeline.lights()) {
			GLOWS.clear();
			return NOW;
		}
		for (PlayerEntity p : w.getPlayers()) if (!p.isSpectator() && !p.isInvisible() && p.squaredDistanceTo(camera) < 80 * 80) suit(p, delta);
		for (Entity e : w.getEntities()) {
			if (e.squaredDistanceTo(camera) > 90 * 90) continue;
			Vec3d at = e.getLerpedPos(delta).add(0, e.getHeight() / 2, 0);
			if (e instanceof PulsarBoltEntity b) add(at, 7 + 5 * b.size(), b.color(), 2.4f);
			else if (e instanceof MicroMissileEntity) add(at, 6, 0xFFA850, 1.6f);
			else if (e instanceof RiftEntity r) add(at.add(0, .2, 0), 9, r.behind().rift, 1.3f * (r.closing() > 0 ? 2 : 1));
			else if (e instanceof StarshipEntity s && s.hasPassengers()) {
				Vec3d back = s.getRotationVec(delta).multiply(-6.5);
				add(at.add(back), 13, 0x7FC8FF, .8f + (s.boosting() ? 2.2f : 0) + (float) Math.min(1.4, s.speed()));
			}
		}
		for (Glow g : GLOWS) add(g.at, g.reach, g.rgb, g.power);
		GLOWS.clear();
		NOW.sort(Comparator.comparingDouble(l -> -l.weight));
		while (NOW.size() > most) NOW.removeLast();
		return NOW;
	}

	private static void suit(PlayerEntity p, float delta) {
		SuitLoadout l = SuitLoadout.of(p);
		SuitType t = l.suit();
		if (t == null || SuitFlag.OFFLINE.on(p)) return;
		SuitAnim a = SuitAnim.of(p);
		Vec3d shift = p.getLerpedPos(delta).subtract(p.getPos()), chest = SuitAbilities.chest(p).add(shift), look = Vec3d.fromPolar(0, MathHelper.lerpAngleDegrees(delta, p.prevBodyYaw, p.bodyYaw));
		float on = MathHelper.clamp(a.power.get(delta), 0, 1), flicker = .94f + .06f * MathHelper.sin((p.age + delta) * 2.3f);
		add(chest.add(look.multiply(.45)), 6.5f, t.thrusterColor, .6f * on);
		float push = Math.max(a.fly.get(delta) * .35f, a.thrust.get(delta)) + 1.2f * a.boost.get(delta);
		if (push > .05f) {
			Vec3d way = p.getVelocity(), feet = p.getLerpedPos(delta).add(0, .05, 0);
			if (way.lengthSquared() > .3) feet = p.getLerpedPos(delta).add(0, .8, 0).subtract(way.normalize().multiply(1.1));
			add(feet, 9 + 7 * Math.min(1, push), t.thrusterColor, 3.2f * push * flicker);
		}
		for (int i = 0; i < 2; i++) {
			float c = (i == 0 ? a.chargeLeft : a.chargeRight).get(delta);
			if (c > .03f) add(SuitAbilities.palm(p, i == 0).add(shift), 9, t.thrusterColor, 4.2f * c * flicker);
		}
		if (SuitFlag.COREBEAM_FIRE.on(p)) {
			Vec3d end = SuitAbilities.beamEnd(p, SuitAbilities.COREBEAM_RANGE), way = end.subtract(chest);
			double n = way.length();
			add(chest.add(look.multiply(.9)), 12, t.thrusterColor, 4 * flicker);
			if (n > 1) add(end.subtract(way.multiply(.6 / n)), 12, t.thrusterColor, 4 * flicker);
			if (n > 14) add(chest.add(way.multiply(.5)), 10, t.thrusterColor, 2.6f);
		} else if (a.corebeam.get(delta) > .05f) add(chest.add(look.multiply(.7)), 9, t.thrusterColor, 2.6f * a.corebeam.get(delta));
	}

	private Lamps() {}
}
