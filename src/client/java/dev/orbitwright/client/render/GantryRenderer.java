package dev.orbitwright.client.render;

import dev.orbitwright.client.suit.SuitAnim.Blend;
import dev.orbitwright.block.GantryBlock;
import dev.orbitwright.block.entity.GantryBlockEntity;
import dev.orbitwright.block.entity.GantryBlockEntity.Stage;
import dev.orbitwright.block.entity.GantryBlockEntity.Status;
import dev.orbitwright.cinema.Deployment;
import dev.orbitwright.cinema.Sequence;
import dev.orbitwright.cinema.Track;
import dev.orbitwright.client.cinema.Cinema;
import dev.orbitwright.client.fx.Fx;
import dev.orbitwright.client.mesh.Mesh;
import dev.orbitwright.client.mesh.MeshPose;
import dev.orbitwright.client.mesh.MeshRenderer;
import dev.orbitwright.client.mesh.Meshes;
import dev.orbitwright.client.suit.SuitRig;
import dev.orbitwright.item.SuitPieceItem;
import dev.orbitwright.registry.ModParticles;
import dev.orbitwright.registry.ModSounds;
import dev.orbitwright.suit.Ability;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The gantry: frame, seven articulated arms solved with inverse kinematics, two ring cuffs, a back frame, scanning ring, and the suit growing on the platform. */
public final class GantryRenderer implements BlockEntityRenderer<GantryBlockEntity> {
	private static final float UPPER = 22, LOWER = 21, TOOL = 6.4f;
	private static final int ARMS = 7, FLOOR = 5;
	/** shoulder joints in the model's space; the fifth hangs from the overhead carriage, the last two stand on the floor */
	static final float[][] MOUNTS = {{32, 28, -3}, {-32, 28, -3}, {32.5f, 54, -3}, {-32.5f, 54, -3}, {0, 64.5f, -1}, {25, 9, -11}, {-25, 9, -11}};
	private static final float[][] PARKED = {{21, 40, 12}, {-21, 40, 12}, {23, 58, 13}, {-23, 58, 13}, {0, 57, -13}, {21, 29, -9}, {-21, 29, -9}};
	/** places the arms fetch parts from */
	static final float[][] SUPPLY = {{21, 31, -18}, {-21, 31, -18}, {24, 31, -17}, {-31, 21, 16}, {0, 52, -17}};

	private static final class Arm {
		final Vector3f now = new Vector3f(), last = new Vector3f(), goal = new Vector3f(), speed = new Vector3f(), before = new Vector3f();
		boolean carrying, working;
		float grip, lastGrip, heat, lastHeat;

		/** Swings over to its goal: starts gently, arrives gently. */
		void swing(float rate) {
			float w = -2 * (float) Math.log(1 - rate), e = (float) Math.exp(-w);
			for (int i = 0; i < 3; i++) {
				float x = last.get(i) - goal.get(i), k = before.get(i) + w * x;
				now.setComponent(i, goal.get(i) + (x + k) * e);
				speed.setComponent(i, (before.get(i) - w * k) * e);
			}
		}

		/** Held to a path: it has the speed of the path. */
		void held(float how) {
			now.lerp(goal, how);
			speed.set(now).sub(last);
		}

		Vector3f at(float delta) {
			return new Vector3f(Blend.between(last.x, before.x, now.x, speed.x, delta), Blend.between(last.y, before.y, now.y, speed.y, delta), Blend.between(last.z, before.z, now.z, speed.z, delta));
		}
	}

	/** Per-machine animation state, advanced once per game tick. */
	private static final class Anim {
		final Arm[] arms = new Arm[ARMS];
		/** how far the rings of both cuffs have turned, and how fast they do */
		final float[] rings = new float[2], lastRings = new float[2], pace = new float[2];
		float carriage, lastCarriage, ring, lastRing, spin, lastSpin, power, lastPower;
		/** 0: the arms move at their leisure .. 1: exactly as planned */
		float follow, lastFollow;
		int age = -1;
		/** the suit-up running in this machine */
		@Nullable Cinema cinema;
	}

	private final TextRenderer text;

	public GantryRenderer(BlockEntityRendererFactory.Context ctx) {
		text = ctx.getTextRenderer();
	}

	@Override
	public boolean rendersOutsideBoundingBox(GantryBlockEntity be) {
		return true;
	}

	@Override
	public int getRenderDistance() {
		return 128;
	}

	private static Anim anim(GantryBlockEntity be) {
		if (be.clientState instanceof Anim a) return a;
		Anim a = new Anim();
		for (int i = 0; i < ARMS; i++) {
			a.arms[i] = new Arm();
			a.arms[i].now.set(PARKED[i]);
			a.arms[i].last.set(PARKED[i]);
			a.arms[i].goal.set(PARKED[i]);
		}
		be.clientState = a;
		return a;
	}

	static float suitScale(SuitType t) {
		return .9375f * t.frame.scale();
	}

	private static void tick(GantryBlockEntity be, Anim a) {
		World w = be.getWorld();
		if (w == null) return;
		Random rnd = w.getRandom();
		a.cinema = Cinema.of(Cinema.at(w, be.getPos()));
		if (a.cinema != null) {
			dress(be, a, a.cinema, w, rnd);
			return;
		}
		boolean run = be.status() == Status.RUNNING, active = be.active();
		SuitSlot focus = be.focus();
		GantryPlan plan = plan(be, 0);
		float t = plan == null ? 0 : be.built(focus, 0) * plan.ticks, p = active ? be.stageProgress(0) : 0;
		a.lastCarriage = a.carriage;
		a.lastRing = a.ring;
		a.lastSpin = a.spin;
		a.lastPower = a.power;
		a.lastFollow = a.follow;
		a.power += ((be.stored() > 0 || active ? 1 : .08f) - a.power) * .1f;
		a.spin += run ? 2.2f : be.status() == Status.COMPLETE ? .8f : .15f;
		a.follow = MathHelper.clamp(a.follow + (plan == null ? -.12f : run ? .1f : 0), 0, 1);
		boolean last = be.stage() == Stage.FINALIZING;
		float scan = be.stage() == Stage.CALIBRATION || last ? .5f - .5f * MathHelper.cos(p * MathHelper.TAU * (last ? 1 : 2)) : 0;
		if (run || !active) a.ring += ((active ? scan : 0) - a.ring) * .25f;
		cuffs(a, null, 0);
		for (int i = 0; i < ARMS; i++) {
			Arm m = a.arms[i];
			m.last.set(m.now);
			m.before.set(m.speed);
			m.lastGrip = m.grip;
			m.lastHeat = m.heat;
			m.carrying = m.working = false;
			float grip = 0, heat = 0;
			if (i >= FLOOR) {                                                  // those are only there to dress somebody
				m.goal.set(PARKED[i]).add(0, run ? MathHelper.sin(be.age * .05f + i * 2) * 1.5f : 0, 0);
				m.swing(.12f);
				m.grip *= .7f;
				m.heat = 0;
				continue;
			}
			if (plan != null) {
				m.goal.set(plan.tip(i, t, null));
				m.held(Track.Ease.SMOOTH.at(a.follow));
				grip = plan.grip(i, t);
				heat = run ? plan.torch(i, t) : 0;
			} else if (!active) {
				m.goal.set(PARKED[i]);
				m.swing(.10f);
			} else if (run) {
				float side = Math.signum(MOUNTS[i][0]), high = i < 2 ? 0 : 1;
				float[] home = GantryPlan.HOME[i];
				if (last) {                                                    // one last pass over everything, all together; back when the reactor lights up
					float r = 8 * suitScale(be.building()) + 9, w0 = p * MathHelper.TAU * 2;
					if (i == 4 || p > .42f) m.goal.set(PARKED[i]);
					else m.goal.set(side * (r + 1.5f * MathHelper.cos(w0)), 17 + 15 * high + 9 * MathHelper.sin(w0), 9 * MathHelper.cos(w0 + high * 2));
					heat = i < 4 && p > .08f && p < .40f ? .35f : 0;
				} else if (p < .62f) {                                         // every joint is tried out, one arm after the other
					float u = Track.bump(.08f + i * .09f, .30f + i * .09f, p);
					m.goal.set(PARKED[i]).add(-side * 7 * u, 8 * u * (high == 0 ? -1 : -.6f), 4 * u);
					grip = MathHelper.clamp(MathHelper.sin(Track.ramp(.08f + i * .09f, .30f + i * .09f, p) * MathHelper.TAU * 2), 0, 1);
				} else m.goal.set(home[0], home[1], home[2]);
				m.swing(.24f);
			}
			m.grip += (grip - m.grip) * .6f;
			m.heat += (heat - m.heat) * .5f;
		}
		float cx = plan != null ? MathHelper.clamp(a.arms[4].goal.x * .9f, -14, 14) : active && !last ? MathHelper.sin(p * MathHelper.TAU) * 10 : 0;
		if (run || !active) a.carriage += MathHelper.clamp(cx - a.carriage, -.9f, .9f);
	}

	/** What the arms are working from, null while no component is being built. */
	@Nullable
	private static GantryPlan plan(GantryBlockEntity be, float delta) {
		SuitSlot focus = be.focus(delta);
		return focus == null || Meshes.get(be.building()) == null ? null : GantryPlan.of(be.building(), focus, be.ticksFor(focus));
	}

	/** Once per tick of a running machine, in view or not: the noise and the sparks of this very moment. */
	public static void work(GantryBlockEntity be) {
		World w = be.getWorld();
		var player = MinecraftClient.getInstance().player;
		GantryPlan plan = plan(be, 0);
		if (w == null || player == null || player.squaredDistanceTo(be.getPos().toCenterPos()) > 48 * 48) return;
		Random rnd = w.getRandom();
		if (plan == null) {
			if (be.stage() == Stage.FINALIZING && crossed(be.stageProgress(0) * be.stageTicks(Stage.FINALIZING), .45f * be.stageTicks(Stage.FINALIZING))) sound(be, new Vector3f(0, 28, 6), ModSounds.POWER_UP, .8f, 1.2f);
			return;
		}
		float t = be.built(be.focus(), 0) * plan.ticks, step = plan.ticks / (float) be.ticksFor(plan.slot);
		if (plan.nano) {
			if (plan.suit.has(Ability.LIQUID_METAL)) {
				if (be.age % 19 == 0 && plan.torch(0, t) > 0) sound(be, plan.middle, ModSounds.LIQUID_OPEN, .35f, .7f + rnd.nextFloat() * .25f);
				return;
			}
			if (be.age % 13 == 0 && plan.torch(0, t) > 0) sound(be, plan.middle, ModSounds.NANO_SPRAY, .4f, .9f + rnd.nextFloat() * .25f);
			if (be.age % 2 == 0) {
				int i = be.age / 2 % 4;
				if (plan.torch(i, t) > 0) spark(be, w, rnd, plan.stream(i, t), new Vector3f(), .02f, 1);
			}
			return;
		}
		for (GantryPlan.Task p : plan.tasks) {
			if (crossed(t, p.grab())) sound(be, p.seat(), ModSounds.RIG_LATCH, .35f, 1.15f + rnd.nextFloat() * .2f);
			if (crossed(t, p.lift() + 1)) sound(be, p.seat(), ModSounds.GANTRY_SERVO, .45f, .95f + rnd.nextFloat() * .35f);
			if (crossed(t, p.touch())) {                                       // metal on metal
				sound(be, p.seat(), ModSounds.RIG_CLAMP, .65f, .85f + rnd.nextFloat() * .3f);
				spark(be, w, rnd, p.seat(), p.out(), .12f, 7);
			}
			if (crossed(t, p.touch() + 2)) sound(be, p.seat(), ModSounds.GANTRY_WELD, .4f, .9f + rnd.nextFloat() * .3f);
			if (t > p.touch() && t < p.end() && be.age % 2 == 0) spark(be, w, rnd, plan.tip(p.arm(), t, null), p.out(), .07f, 1);
		}
		Vector3f spot = plan.spot(t);
		if (spot != null && be.age % 3 == 0) spark(be, w, rnd, spot, new Vector3f(0, .5f, 0), .05f, 1);
	}

	private static boolean crossed(float t, float at) {
		return t >= at && t - 1.001f < at;
	}

	private static void sound(GantryBlockEntity be, Vector3f p, SoundEvent sound, float volume, float pitch) {
		Vec3d at = world(be, p);
		be.getWorld().playSound(at.x, at.y, at.z, sound, SoundCategory.BLOCKS, volume, pitch, false);
	}

	private static void spark(GantryBlockEntity be, World w, Random rnd, Vector3f p, Vector3f out, float speed, int n) {
		Vec3d at = world(be, p), o = world(be, new Vector3f(out).mul(16)).subtract(world(be, new Vector3f()));
		for (int i = 0; i < n; i++) w.addParticle(ModParticles.SPARK, at.x, at.y, at.z, o.x * speed + rnd.nextGaussian() * speed * .7, .02 + o.y * speed + rnd.nextDouble() * speed, o.z * speed + rnd.nextGaussian() * speed * .7);
	}

	// ------------------------------------------------------------------ putting a suit on somebody

	/** The component an arm is responsible for at this time. */
	@Nullable
	private static Sequence.Step job(Sequence s, int arm, float t) {
		Sequence.Step best = null;
		for (Sequence.Step p : s.steps) if ((p.arm() == arm || p.second() == arm) && t >= p.fetch() && t <= p.lock() + 5 && (best == null || p.fetch() > best.fetch())) best = p;
		return best;
	}

	/** Where the claw takes hold of a component. */
	private static Vector3f hold(Cinema c, Sequence.Step p, int arm) {
		Vector3f at = c.held(p.slot());
		float side = Math.signum(MOUNTS[arm][0]), open = c.rig.spreadZ[p.slot().ordinal()] * Cinema.BODY;
		return switch (p.slot()) {
			case HELMET -> at.add(0, 4.4f, 0);
			case CHEST -> at.add(side * 3.2f, 2, (p.arm() == arm ? 1 : -1) * (open + 2.4f));
			default -> at.add(side * 2.5f, 1, 0);
		};
	}

	/** What a claw holds: where, from which side, and how firmly. */
	private record Grip(Vector3f at, @Nullable Vector3f from, float on) { }

	private static SuitSlot side(int arm) {
		return arm % 2 == 0 ? SuitSlot.LEFT_ARM : SuitSlot.RIGHT_ARM;
	}

	/** The side of a cuff its arm holds on to: the one that points up and forward. */
	private static Vector3f lug(Vector3f axis, float side) {
		Vector3f up = new Vector3f(side * .35f, 1, .5f);
		return up.sub(new Vector3f(axis).mul(up.dot(axis))).normalize();
	}

	@Nullable
	private static Grip grip(Cinema c, int i, float t) {
		if (c.line() && (i == 2 || i == 3)) {
			SuitSlot s = side(i);
			Cinema.Cuff k = c.cuff(s, t);
			Vector3f lug = lug(k.axis(), i == 2 ? 1 : -1);
			return new Grip(new Vector3f(lug).mul(12.9f).add(k.at()), lug.negate(), Track.smooth(1, Math.max(6, c.seq.step(s).fetch() - 16), t) * (1 - Track.smooth(c.seq.end - 14, c.seq.end - 3, t)));
		}
		Sequence.Step p = job(c.seq, i, t);
		if (p == null) return null;
		float off = 1 - Track.smooth(p.arrive(), p.arrive() + 4, t);
		if (!c.line()) return new Grip(hold(c, p, i), null, Track.smooth(p.lift() - 4, p.lift(), t) * off);
		boolean rear = p.second() == i, chest = p.slot() == SuitSlot.CHEST;
		org.joml.Matrix4f m = c.part(p.slot(), rear);
		Vector3f at = Cinema.centre(p.slot(), c.d.suit()), in;
		float side = Math.signum(MOUNTS[i][0]);
		if (p.slot() == SuitSlot.HELMET) {
			at.add(0, -5.4f, 0);
			in = Cinema.direction(m, new Vector3f(0, 1, 0));
		} else {
			at.add(side * (chest ? 1.8f : .5f), chest ? -1.5f : -1, rear ? 4 : -4);
			in = Cinema.direction(m, new Vector3f(0, 0, rear ? -1 : 1)).add(-side * .4f, -.12f, 0).normalize();
		}
		return new Grip(Cinema.pixels(m.transformPosition(at)), in, Track.smooth(p.slot().isLeg() ? 2 : p.lift() - 5, p.slot().isLeg() ? 6 : p.lift(), t) * off);
	}

	/** Turns the rings of the cuffs, fast while they work. */
	private static void cuffs(Anim a, @Nullable Cinema c, float t) {
		for (int i = 0; i < 2; i++) {
			a.lastRings[i] = a.rings[i];
			boolean on = c != null && c.line() && c.cuff(side(i), t).running();
			a.pace[i] += ((on ? .46f : 0) - a.pace[i]) * (on ? .3f : .08f);
			a.rings[i] += a.pace[i];
		}
	}

	/** Once per tick: sparks where plates are wound on or bolted down, steam when the frame has docked. */
	private static void fireworks(GantryBlockEntity be, Cinema c, float t, World w, Random rnd) {
		for (int i = 0; i < 2; i++) {
			Cinema.Cuff k = c.cuff(side(i), t);
			Sequence.Step p = c.seq.step(side(i));
			if (!k.running() || t < p.arrive() || (int) t % 2 != i) continue;
			Vector3f x = lug(k.axis(), 1 - 2 * i), z = new Vector3f(x).cross(k.axis());
			float turn = rnd.nextFloat() * MathHelper.TAU;
			Vector3f out = x.mul(MathHelper.cos(turn)).add(z.mul(MathHelper.sin(turn)));
			spark(be, w, rnd, new Vector3f(out).mul(4.2f).add(k.at()), out, .05f, 1);
		}
		for (Sequence.Step p : c.seq.steps) {
			if (p.slot().isArm() || !crossed(t, p.arrive() + 1) && !crossed(t, p.lock())) continue;
			Vector3f at = c.held(p.slot());
			boolean big = p.slot() == SuitSlot.CHEST;
			for (int side = -1; side <= 1; side += 2) spark(be, w, rnd, new Vector3f(at).add(side * (big ? 5 : 2.8f), (rnd.nextFloat() - .5f) * 6, 0), new Vector3f(side, .2f, 0), .07f, crossed(t, p.lock()) ? 2 : big ? 6 : 4);
		}
		if (t >= c.seq.frame && t < c.seq.frame + 4) {
			Vec3d at = world(be, new Vector3f((rnd.nextFloat() - .5f) * 8, 27, -4)), out = world(be, new Vector3f(0, 0, -16)).subtract(world(be, new Vector3f()));
			for (int i = 0; i < 3; i++) w.addParticle(ModParticles.STEAM, at.x, at.y - rnd.nextFloat() * .6, at.z, out.x * .05 + rnd.nextGaussian() * .02, .01, out.z * .05 + rnd.nextGaussian() * .02);
		}
	}

	private static void dress(GantryBlockEntity be, Anim a, Cinema c, World w, Random rnd) {
		float t = c.time(0);
		boolean crude = c.seq.style == Sequence.Style.INDUSTRIAL;
		a.lastCarriage = a.carriage;
		a.lastRing = a.ring;
		a.lastSpin = a.spin;
		a.lastPower = a.power;
		a.power += (1 - a.power) * .15f;
		a.spin += crude ? .4f : 3;
		float sweep = crude ? 0 : Track.ramp(c.seq.finale + 5, Math.min(c.seq.finale + 36, c.seq.end), t);
		a.ring += (.5f - .5f * MathHelper.cos(sweep * MathHelper.TAU) - a.ring) * .4f;
		a.carriage += MathHelper.clamp(-a.carriage, -.9f, .9f);
		cuffs(a, c, t);
		if (c.line()) fireworks(be, c, t, w, rnd);
		for (int i = 0; i < ARMS; i++) {
			Arm m = a.arms[i];
			m.last.set(m.now);
			m.before.set(m.speed);
			m.lastGrip = m.grip;
			m.lastHeat = m.heat;
			Sequence.Step p = job(c.seq, i, t);
			m.working = m.carrying = false;
			Grip hold = c.line() ? grip(c, i, t) : null;
			if (hold != null && (p == null || i == 2 || i == 3 || t < p.arrive() + 2)) {
				m.goal.set(hold.at);
				m.carrying = hold.on > .5f;
			} else if (c.line() && p != null && t <= p.lock()) {              // bolts it down, another spot every few ticks
				int every = c.seq.style == Sequence.Style.SLEEK ? 3 : 5, n = (int) (t - p.arrive()) / every;
				float h = MathHelper.sin(n * 12.9f + i * 4.1f), v = MathHelper.sin(n * 7.7f + i * 2.3f), side = Math.signum(MOUNTS[i][0]);
				boolean chest = p.slot() == SuitSlot.CHEST, rear = p.second() == i;
				m.goal.set(c.held(p.slot()));
				if (i == 4) m.goal.add(h * 3, 5.2f, v * 2);
				else m.goal.add(side * (chest ? 2.2f + h * 1.6f : 1 + h * .8f), v * (chest ? 3.6f : 4.6f), (rear ? -1 : 1) * 3.6f);
				m.working = true;
			} else if (p == null) m.goal.set(PARKED[i]).add(0, t > 2 ? MathHelper.sin(t * .08f + i) * (crude ? .6f : 1.5f) : 0, 0);
			else if (t < p.arrive() + 2) {
				m.goal.set(hold(c, p, i));
				m.carrying = t > p.lift() - 3;
			} else if (t <= p.lock()) {                                      // fastening: another spot every few ticks
				int every = crude ? 7 : c.seq.style == Sequence.Style.SLEEK ? 3 : 5, n = (int) (t - p.arrive()) / every;
				float h = MathHelper.sin(n * 12.9f + i * 4.1f), v = MathHelper.sin(n * 7.7f + i * 2.3f), side = MOUNTS[i][0] == 0 ? (n % 2) * 2 - 1 : Math.signum(MOUNTS[i][0]);
				boolean chest = p.slot() == SuitSlot.CHEST, helmet = p.slot() == SuitSlot.HELMET;
				float wide = chest ? 5.2f : helmet ? 4.6f : 2.9f, tap = crude ? 1.8f * Math.max(0, MathHelper.sin((t - p.arrive()) * 1.25f)) : 0;
				Vector3f at = c.held(p.slot());
				if (helmet) m.goal.set(at).add(h * 3, 4.8f + tap, v * 2);
				else m.goal.set(at).add(side * (wide * (chest && i > 1 ? .5f : 1) + tap), v * (chest ? 4 : 4.4f), chest ? (p.arm() == i ? 1 : -1) * 3.4f : h * 2.6f);
				m.working = true;
			} else m.goal.set(PARKED[i]);
			boolean stuck = crude && (int) (t + i * 3) % 11 < 3 && !m.carrying;    // old bearings
			m.swing(stuck ? .02f : m.carrying ? .6f : m.working ? .5f : crude ? .20f : .27f);
			m.grip += ((m.carrying ? 1 : 0) - m.grip) * .5f;
			float heat = m.working ? c.seq.style == Sequence.Style.SLEEK ? .25f : crude ? rnd.nextInt(3) == 0 ? .3f : 1 : .55f : 0;
			m.heat += (heat - m.heat) * .55f;
		}
	}

	/** Tip of an arm. While it carries something, exactly where that is; otherwise eased from tick to tick. */
	private static Vector3f tip(GantryBlockEntity be, Anim a, int i, float delta, @Nullable Vector3f dir) {
		Arm arm = a.arms[i];
		Vector3f tip = arm.at(delta);
		if (a.cinema == null) {
			GantryPlan plan = plan(be, delta);
			float on = Track.Ease.SMOOTH.at(MathHelper.lerp(delta, a.lastFollow, a.follow));
			if (dir != null) dir.zero();
			if (plan == null || on <= 0 || i >= FLOOR) return tip;
			float t = be.built(be.focus(delta), delta) * plan.ticks;
			tip.lerp(plan.tip(i, t, dir), on);
			if (i == 4 && dir != null) dir.set(plan.aim(t)).sub(tip).normalize();
			else if (plan.nano && dir != null) dir.set(plan.stream(i, t)).sub(tip).normalize();
			if (dir != null) dir.mul(on);
			return tip;
		}
		Grip hold = grip(a.cinema, i, a.cinema.time(delta));
		if (dir != null) dir.zero();
		if (hold == null) return tip;
		if (dir != null && hold.from != null) dir.set(hold.from).mul(hold.on);
		return tip.lerp(hold.at, hold.on);
	}

	/** Model pixels to world coordinates. */
	private static Vec3d world(GantryBlockEntity be, Vector3f p) {
		Direction f = be.getCachedState().get(GantryBlock.FACING), r = GantryBlock.right(be.getCachedState());
		return Vec3d.ofBottomCenter(be.getPos()).add(Vec3d.of(r.getVector()).multiply(p.x / 16)).add(Vec3d.of(f.getVector()).multiply(p.z / 16)).add(0, p.y / 16, 0);
	}

	@Override
	public void render(GantryBlockEntity be, float delta, MatrixStack matrices, VertexConsumerProvider buffers, int light, int overlay) {
		Mesh frame = Meshes.get("gantry"), armMesh = Meshes.get("gantry_arm");
		if (frame == null || armMesh == null || be.getWorld() == null) return;
		Anim a = anim(be);
		if (a.age == -1) {
			a.age = be.age;
			if (be.focus() != null) a.follow = a.lastFollow = 1;                  // the job was already running when we came
		}
		int behind = Math.min(5, be.age - a.age);
		a.age = be.age;
		for (int i = 0; i < behind; i++) tick(be, a);
		light = WorldRenderer.getLightmapCoordinates(be.getWorld(), be.getPos().up(2));
		overlay = OverlayTexture.DEFAULT_UV;
		float time = be.age + delta, power = MathHelper.lerp(delta, a.lastPower, a.power);
		Status status = be.status();
		Cinema cinema = a.cinema;
		float show = cinema == null ? 0 : cinema.time(delta);
		int lamp = cinema != null ? show > cinema.seq.finale ? 0x40FF70 : MathHelper.sin(time * .45f) > 0 ? 0xFFB030 : 0x5A3808 : switch (status) {
			case IDLE -> 0x3FB8FF;
			case RUNNING -> 0xFFB030;
			case PAUSED -> MathHelper.sin(time * .2f) > 0 ? 0xFFD040 : 0x3A3010;
			case NO_POWER -> MathHelper.sin(time * .35f) > 0 ? 0xFF3020 : 0x401010;
			case COMPLETE -> 0x40FF70;
		};
		matrices.push();
		matrices.translate(.5, 0, .5);
		matrices.multiply(RotationAxis.NEGATIVE_Y.rotationDegrees(be.getCachedState().get(GantryBlock.FACING).asRotation()));

		SuitType type = be.active() || status == Status.COMPLETE ? be.building() : be.selected();
		float ring = MathHelper.lerp(delta, a.lastRing, a.ring), spin = MathHelper.lerp(delta, a.lastSpin, a.spin) * MathHelper.RADIANS_PER_DEGREE;
		float shrink = type == SuitType.MK_44 ? 1 : 1 - .2f * MathHelper.clamp(ring * 6, 0, 1), carriage = MathHelper.lerp(delta, a.lastCarriage, a.carriage);
		MeshPose pose = frame.pose();
		pose.offset("ring", 0, 5.8f + ring * 52 * Math.min(1.15f, suitScale(type)), 0).rotate("ring", 0, spin, 0).scale("ring", shrink, 1, shrink);
		pose.offset("carriage", carriage, 0, 0).tint("status", lamp);
		if (cinema != null && filmed(be)) pose.show("wall", false);
		MeshRenderer.draw(frame, pose, matrices, buffers, light, overlay, MeshRenderer.View.WORLD, power);

		Vector3f dir = new Vector3f();
		for (int i = 0; i < ARMS; i++) arm(armMesh, a.arms[i], tip(be, a, i, delta, dir), cinema == null || cinema.line() ? dir : null, cinema != null && cinema.line() && (i == 2 || i == 3), i, carriage, delta, matrices, buffers, light, overlay, power, time);
		drawCuffs(a, cinema, show, delta, matrices, buffers, light, overlay, power);
		if (cinema != null) {
			hoist(cinema, show, carriage, matrices, buffers, light);
			spine(cinema, show, matrices, buffers, light, overlay, power);
		} else {
			suit(be, type, status, delta, time, power, matrices, buffers, light, overlay);
			GantryPlan plan = plan(be, delta);
			if (plan != null) light(be, a, plan, delta, time, matrices, buffers, light);
		}
		panel(be, type, status, delta, power, matrices, buffers);
		if (power > .5f) {
			org.joml.Matrix4f m = matrices.peek().getPositionMatrix();
			// work lights: brighter on somebody who is being dressed, and unreliable on the oldest suit
			boolean crude = cinema != null && cinema.seq.style == Sequence.Style.INDUSTRIAL;
			float lights = cinema == null ? .22f : crude ? MathHelper.sin(time * 1.7f) * MathHelper.sin(time * .37f) > .82f ? .06f : .42f : .5f, size = cinema == null ? .7f : 1.15f;
			int warm = crude ? 0xFFD9A0 : 0xBFEFFF;
			Fx.halo(buffers, m, .78f, 4.2f, .69f, size, warm, lights * power);
			Fx.halo(buffers, m, -.78f, 4.2f, .69f, size, warm, lights * power);
		}
		matrices.pop();
	}

	/** Does the camera of the one who is being dressed look over their shoulder? The back wall would be in its way: as in any studio, it is taken out. */
	private static boolean filmed(GantryBlockEntity be) {
		var mc = MinecraftClient.getInstance();
		if (Cinema.at(be.getWorld(), be.getPos()) != mc.player) return false;
		Vec3d eye = mc.gameRenderer.getCamera().getPos().subtract(be.getPos().toCenterPos());
		return eye.dotProduct(Vec3d.of(be.getCachedState().get(GantryBlock.FACING).getVector())) < -.95;
	}

	// ------------------------------------------------------------------ cuffs and back frame

	private static void drawCuffs(Anim a, @Nullable Cinema c, float t, float delta, MatrixStack matrices, VertexConsumerProvider buffers, int light, int overlay, float power) {
		Mesh mesh = Meshes.get("gantry_cuff");
		if (mesh == null) return;
		for (int i = 0; i < 2; i++) {
			float side = 1 - 2 * i, turn = MathHelper.lerp(delta, a.lastRings[i], a.rings[i]), pace = a.pace[i] / .46f;
			Cinema.Cuff k = c != null && c.line() ? c.cuff(side(i), t) : null;
			Vector3f at = k != null ? k.at() : new Vector3f(side * Cinema.REST[0], Cinema.REST[1], Cinema.REST[2]), y = k != null ? k.axis() : new Vector3f(0, 0, 1), x = lug(y, side), z = new Vector3f(x).cross(y);
			matrices.push();
			matrices.translate(at.x / 16, at.y / 16, at.z / 16);
			matrices.multiply(new Matrix3f(x, y, z).getNormalizedRotation(new Quaternionf()));
			MeshPose pose = mesh.pose().rotate("ring_a", 0, turn, 0).rotate("ring_b", 0, -turn * 1.17f, 0);
			MeshRenderer.draw(mesh, pose, matrices, buffers, light, overlay, MeshRenderer.View.WORLD, power * (.6f + .4f * pace));
			if (pace > .1f) {                                                  // tools on the inside of both rings
				org.joml.Matrix4f m = matrices.peek().getPositionMatrix();
				for (int j = 0; j < 6; j++) {
					boolean front = j % 2 == 0;
					float g = (front ? turn : -turn * 1.17f) + j * MathHelper.TAU / 6, flash = pace * (.4f + .6f * MathHelper.abs(MathHelper.sin(t * 2.3f + j * 2.1f)));
					Fx.halo(buffers, m, MathHelper.cos(g) * 4.3f / 16, (front ? 2.65f : -2.65f) / 16, -MathHelper.sin(g) * 4.3f / 16, .11f + .12f * flash, j % 3 == 0 ? 0xFFC070 : 0xA8DCFF, flash);
				}
			}
			matrices.pop();
		}
	}

	/** The frame that goes on the back, on the rods of the overhead rail; the collar runs out of it once it sits. */
	private static void spine(Cinema c, float t, MatrixStack matrices, VertexConsumerProvider buffers, int light, int overlay, float power) {
		org.joml.Matrix4f f = c.frame(t);
		Mesh mesh = Meshes.get("gantry_spine");
		if (f == null || mesh == null) return;
		int dock = c.seq.frame;
		float chest = c.rig.settle[SuitSlot.CHEST.ordinal()], collar = Track.smooth(dock + 2, dock + 8, t), clasp = Track.smooth(dock + 7, dock + 11, t), free = 50 * Track.smooth(dock + 5, dock + 24, t), open = .6f * Track.smooth(dock + 1, dock + 5, t);
		boolean closed = c.rig.settle[SuitSlot.HELMET.ordinal()] > .25f;
		if (closed && chest > .7f) return;
		Vector3f at = f.transformPosition(new Vector3f());
		matrices.push();
		matrices.translate(at.x / 16, at.y / 16, at.z / 16);
		matrices.multiply(f.getNormalizedRotation(new Quaternionf()));
		MeshPose pose = mesh.pose().show("frame", chest < .7f).scale("frame", 1, 1, 1 - .6f * Track.smooth(0, .4f, chest));
		pose.show("collar", collar > 0 && !closed).scale("collar", 1, 1, Math.max(.03f, collar)).show("clasp", clasp > 0 && !closed).scale("clasp", Math.max(.03f, clasp), 1, 1);
		pose.offset("yoke", 0, free, 0).show("yoke", free < 49).show("hook_left", free < 49).show("hook_right", free < 49).rotate("hook_left", 0, 0, open).rotate("hook_right", 0, 0, -open);
		MeshRenderer.draw(mesh, pose, matrices, buffers, light, overlay, MeshRenderer.View.WORLD, power);
		matrices.pop();
		float y = at.y + 7 + free;
		if (y < 78 && free < 49) for (int side = -1; side <= 1; side += 2) Fx.rod(buffers, matrices.peek().getPositionMatrix(), side * 1.1f, 80, at.z - 4.4f, at.x + side * 1.1f, y, at.z - 4.4f, .7f, MeshRenderer.scale(0xB8C2CE, .25f + .75f * Math.max(light & 0xFFFF, light >> 16) / 240f), false);
	}

	// ------------------------------------------------------------------ arms

	private static void align(MatrixStack m, Vector3f at, Vector3f dir, Vector3f hinge) {
		Vector3f y = new Vector3f(dir).normalize(), z = new Vector3f(hinge).cross(y).normalize(), x = new Vector3f(y).cross(z).normalize();
		m.translate(at.x / 16, at.y / 16, at.z / 16);
		m.multiply(new Matrix3f(x, y, z).getNormalizedRotation(new Quaternionf()));
	}

	/** Direction the tool points to. */
	private static Vector3f point(int i, Vector3f base, Vector3f tip, @Nullable Vector3f dir) {
		// it comes in from outside and slightly above
		Vector3f in = i == 4 ? new Vector3f(0, -1, .12f) : new Vector3f(-Math.signum(base.x), -.12f, tip.z > 3 ? -.45f : tip.z < -3 ? .3f : -.1f);
		in.normalize();
		if (dir != null) in.mul(Math.max(0, 1 - dir.length())).add(dir).normalize();          // it presses straight on what it holds
		return in;
	}

	/** How far the tool stays away from where it should be, because the arm is not long enough or cannot fold up any further. */
	static float miss(Vector3f tip, @Nullable Vector3f dir, int i, Vector3f base) {
		float d = new Vector3f(point(i, base, tip, dir)).mul(-TOOL).add(tip).distance(base);
		return Math.max(0, Math.max(d - (UPPER + LOWER - .3f), 4 - d));
	}

	private void arm(Mesh mesh, Arm arm, Vector3f tip, @Nullable Vector3f dir, boolean raised, int i, float carriage, float delta, MatrixStack matrices, VertexConsumerProvider buffers, int light, int overlay, float power, float time) {
		Vector3f base = new Vector3f(MOUNTS[i]);
		if (i == 4) base.x += carriage;
		Vector3f in = point(i, base, tip, dir);                               // the wrist sits behind the tool
		Vector3f wrist = new Vector3f(in).mul(-TOOL).add(tip), reach = new Vector3f(wrist).sub(base);
		float d = reach.length(), max = UPPER + LOWER - .3f;
		if (d > max) {
			reach.mul(max / d);
			wrist.set(base).add(reach);
			d = max;
		}
		if (d < 4) d = 4;
		Vector3f n = new Vector3f(reach).normalize(), pole = i == 4 ? new Vector3f(0, .2f, -1) : i >= FLOOR ? new Vector3f(Math.signum(base.x) * .5f, 1, -.35f) : new Vector3f(Math.signum(base.x) * .25f, i < 2 ? -.5f : .9f, .75f);
		if (raised) pole.set(Math.signum(base.x) * .35f, .05f, 1);             // below the roof, in front of the towers
		pole.sub(new Vector3f(n).mul(pole.dot(n))).normalize();
		float along = (UPPER * UPPER - LOWER * LOWER + d * d) / (2 * d), out = MathHelper.sqrt(Math.max(0, UPPER * UPPER - along * along));
		Vector3f elbow = new Vector3f(n).mul(along).add(new Vector3f(pole).mul(out)).add(base), hinge = new Vector3f(n).cross(pole).normalize();
		if (d == 4) wrist = new Vector3f(n).mul(4).add(base);
		draw(mesh, matrices, buffers, light, overlay, power, base, i == 4 ? new Vector3f(0, -1, 0) : i >= FLOOR ? new Vector3f(0, 1, 0) : new Vector3f(-Math.signum(base.x), 0, 0), i >= 4 ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0), 0, "mount");
		draw(mesh, matrices, buffers, light, overlay, power, base, new Vector3f(elbow).sub(base), hinge, 0, "upper");
		draw(mesh, matrices, buffers, light, overlay, power, elbow, new Vector3f(wrist).sub(elbow), hinge, 0, "lower");
		float grip = MathHelper.lerp(delta, arm.lastGrip, arm.grip), heat = MathHelper.lerp(delta, arm.lastHeat, arm.heat);
		Vector3f side = Math.abs(in.y) > .9f ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0);
		draw(mesh, matrices, buffers, light, overlay, power, wrist, in, side, grip, "tool");
		if (heat > .05f) {
			Vector3f p = new Vector3f(in).mul(TOOL).add(wrist);
			float flash = heat * (.55f + .45f * MathHelper.sin(time * 9.3f + i * 5) * MathHelper.sin(time * 3.1f + i));
			org.joml.Matrix4f m = matrices.peek().getPositionMatrix();
			Fx.halo(buffers, m, p.x / 16, p.y / 16, p.z / 16, .16f + .3f * flash, 0x9FD8FF, .4f + flash);
			Fx.halo(buffers, m, p.x / 16, p.y / 16, p.z / 16, .09f, 0xFFFFFF, heat);
		}
	}

	static void draw(Mesh mesh, MatrixStack matrices, VertexConsumerProvider buffers, int light, int overlay, float power, Vector3f at, Vector3f dir, Vector3f hinge, float grip, String bone) {
		matrices.push();
		align(matrices, at, dir, hinge);
		MeshPose pose = mesh.pose();
		if (bone.equals("tool")) pose.only("tool", "claw_a", "claw_b").rotate("claw_a", .42f * (1 - grip), 0, 0).rotate("claw_b", -.42f * (1 - grip), 0, 0);
		else pose.only(bone);
		MeshRenderer.draw(mesh, pose, matrices, buffers, light, overlay, MeshRenderer.View.WORLD, power);
		matrices.pop();
	}

	// ------------------------------------------------------------------ suit

	/** The laser with the seam it leaves behind, or the streams that feed a swarm. */
	private static void light(GantryBlockEntity be, Anim a, GantryPlan plan, float delta, float time, MatrixStack matrices, VertexConsumerProvider buffers, int light) {
		float t = be.built(plan.slot, delta) * plan.ticks, on = MathHelper.lerp(delta, a.lastFollow, a.follow) * (be.status() == Status.RUNNING ? 1 : 0);
		if (on < .9f) return;
		org.joml.Matrix4f m = matrices.peek().getPositionMatrix();
		if (plan.nano) {
			for (int i = 0; i < 4; i++) {
				float k = plan.torch(i, t);
				if (k > 0 && plan.suit.has(Ability.LIQUID_METAL)) pour(buffers, m, plan.tip(i, t, null), plan.stream(i, t), k * 2, time + i * 5, light);
				else if (k > 0) ray(buffers, m, plan.tip(i, t, null), plan.stream(i, t), .012f, plan.suit.thrusterColor, k * .7f, time + i * 5);
			}
			return;
		}
		Vector3f spot = plan.spot(t);
		if (spot == null) return;
		boolean drawing = t < GantryPlan.DRAWN * plan.ticks;
		ray(buffers, m, tip(be, a, 4, delta, null), spot, .010f, drawing ? 0x5FC8FF : 0xFF7A2A, .9f, time);
		for (int i = 1; i <= 7; i++) {                                          // still glowing where it has just been
			Vector3f p = plan.spot(t - i * .55f);
			if (p == null) break;
			Fx.halo(buffers, m, p.x / 16, p.y / 16, p.z / 16, .055f, drawing ? 0x5FC8FF : 0xFF8A30, .8f * (1 - i / 8f));
		}
	}

	private static final float[] JET = new float[10 * 3];

	/** A jet of liquid metal: thick where it leaves the nozzle, sagging a little, with swellings that run along it. */
	private static void pour(VertexConsumerProvider buffers, org.joml.Matrix4f m, Vector3f from, Vector3f to, float strength, float time, int light) {
		dev.orbitwright.client.mesh.Mesh mesh = dev.orbitwright.client.mesh.Meshes.get(SuitType.MK_100);
		if (mesh == null) return;
		for (int i = 0; i < 10; i++) {
			float s = i / 9f, sag = MathHelper.sin(MathHelper.PI * s);
			JET[i * 3] = MathHelper.lerp(s, from.x, to.x) + sag * .5f * MathHelper.sin(time * .5f + s * 6);
			JET[i * 3 + 1] = MathHelper.lerp(s, from.y, to.y) - sag * .9f;
			JET[i * 3 + 2] = MathHelper.lerp(s, from.z, to.z) + sag * .5f * MathHelper.cos(time * .43f + s * 5);
		}
		org.joml.Matrix4f small = new org.joml.Matrix4f(m).scale(1 / 16f);
		boolean metal = dev.orbitwright.client.gfx.Pipeline.metal();
		var liquid = dev.orbitwright.client.mesh.Liquid.of(mesh);
		dev.orbitwright.client.mesh.Liquid.tube(dev.orbitwright.client.mesh.Liquid.layer(buffers, mesh, metal), small, small.normal(new org.joml.Matrix3f()), JET, 10, .55f * strength, .9f * strength, 0, 1, 0, dev.orbitwright.client.mesh.Liquid.mirror(metal), liquid.u, liquid.v, light, net.minecraft.client.render.OverlayTexture.DEFAULT_UV);
	}

	private static void ray(VertexConsumerProvider buffers, org.joml.Matrix4f m, Vector3f from, Vector3f to, float radius, int rgb, float strength, float time) {
		Vector3f a = m.transformPosition(new Vector3f(from).div(16)), b = m.transformPosition(new Vector3f(to).div(16));
		Fx.beam(buffers, new Vec3d(a), new Vec3d(b), radius, rgb, strength, time, true);
	}

	/** What the finished suit hangs on while it rises out of the way of its pilot and waits for the arms: chains, later rods. The suit itself is drawn by {@link Cinema}. */
	private static void hoist(Cinema c, float t, float carriage, MatrixStack matrices, VertexConsumerProvider buffers, int light) {
		if (c.d.kind() != Deployment.Kind.GANTRY) return;
		boolean crude = c.seq.style == Sequence.Style.INDUSTRIAL;
		float up = c.hoisted(t), k = Cinema.BODY;
		float z = -Cinema.HOIST_BACK * k * up, y = 7.4f + (24 + c.height() * up) * k, a = Track.smooth(1, 6, t);
		Sequence.Step chest = c.seq.step(SuitSlot.CHEST), helmet = c.seq.step(SuitSlot.HELMET);
		org.joml.Matrix4f m = matrices.peek().getPositionMatrix();
		float shade = .25f + .75f * Math.max(light & 0xFFFF, light >> 16) / 240f;
		int steel = MeshRenderer.scale(crude ? 0x4A4540 : 0x9AA6B2, shade);
		for (int side = -1; side <= 1; side += 2) {
			float bottom = t < chest.lift() ? y : MathHelper.lerp(Track.smooth(chest.lift(), chest.lift() + 14, t), y, 60);
			Fx.rod(buffers, m, side * 4.2f + carriage, 64, z * a - 1, side * 4.2f, bottom, z, crude ? .45f : .6f, steel, crude);
		}
		if (t < helmet.lift()) Fx.rod(buffers, m, carriage, 64, z * a - 1, 0, y + 7.6f, z, crude ? .35f : .5f, steel, crude);
	}

	private static void suit(GantryBlockEntity be, SuitType type, Status status, float delta, float time, float power, MatrixStack matrices, VertexConsumerProvider buffers, int light, int overlay) {
		SuitRig solid = SuitRig.stand(type), ghost = SuitRig.stand(type);
		boolean any = false;
		for (SuitSlot s : SuitSlot.VALUES) {
			int i = s.ordinal();
			float built = be.built(s, delta);
			ItemStack piece = be.displayPiece(s);
			solid.type[i] = built <= 0 ? null : piece.getItem() instanceof SuitPieceItem p ? p.suit : type;
			solid.reveal[i] = built;
			ghost.type[i] = built >= 1 || status == Status.COMPLETE ? null : type;
			any |= built > 0;
		}
		boolean done = status == Status.COMPLETE;
		GantryPlan plan = plan(be, delta);
		if (be.active()) {
			solid.plates = ghost.plates = GantryPlan.plates(be, type, delta);
			if (plan != null && plan.nano) solid.reveal[plan.slot.ordinal()] = MathHelper.lerp(be.built(plan.slot, delta), SuitRig.begin(type, plan.slot), 1);
			// the under-layer is drawn first, the plates come one by one
			if (plan != null && !plan.nano) solid.reveal[plan.slot.ordinal()] = Math.max(.001f, plan.drawn(be.built(plan.slot, delta) * plan.ticks)) * MeshRenderer.BASE_PHASE;
		}
		float p = be.active() ? be.stageProgress(delta) : 0, fin = be.stage() == Stage.FINALIZING ? p : 0, lit = Track.ramp(.45f, .85f, fin);
		// at the end the power runs from the reactor to the fingertips
		solid.wave = !done && lit > 0 && lit < 1 && type != SuitType.MK_1 ? lit * 42 : -1;
		solid.power = done ? 1 : lit > 0 ? type == SuitType.MK_1 && MathHelper.sin(time * 1.9f) < 1 - lit * 2.4f ? .1f : .35f + .65f * lit : .05f;
		solid.faceplate = done || !any || be.stage() == Stage.HELMET ? 0 : be.stage() == Stage.CHEST ? Track.smooth(.02f, .10f, p) : 1 - Track.smooth(.12f, .30f, fin);
		float lift = status == Status.COMPLETE ? .03f + MathHelper.sin(time * .05f) * .012f : 0, k = suitScale(type);
		matrices.push();
		matrices.translate(0, .4625f + lift, 0);
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180));
		matrices.scale(-k, -k, k);
		matrices.translate(0, -1.501f, 0);
		if (any) {
			solid.draw(matrices, buffers, light, overlay, MeshRenderer.View.WORLD);
			if (solid.type[1] != null && solid.power > .3f) {
				org.joml.Matrix4f body = solid.bone(matrices, SuitSlot.CHEST, "body");
				if (body != null) Fx.halo(buffers, body, 0, SuitRig.reactorY(type), SuitRig.reactorZ(type), .34f, type.thrusterColor, solid.power * .55f);
			}
		}
		if (power > .5f && !ghost.isEmpty()) {
			float flicker = .8f + .2f * MathHelper.sin(time * .7f) * MathHelper.sin(time * .23f);
			ghost.hologram(matrices, buffers, be.active() ? 0x4FC8FF : 0x2F9FE8, (be.active() ? be.stage() == Stage.CALIBRATION ? .75f : .45f : .6f) * flicker * power, MeshRenderer.View.WORLD);
		}
		matrices.pop();
	}

	// ------------------------------------------------------------------ floating read-out above the parts cart

	private void panel(GantryBlockEntity be, SuitType type, Status status, float delta, float power, MatrixStack matrices, VertexConsumerProvider buffers) {
		if (power < .5f || be.getPos().getSquaredDistance(MinecraftClient.getInstance().gameRenderer.getCamera().getPos()) > 24 * 24) return;
		matrices.push();
		matrices.translate(-32 / 16f, 38 / 16f, 15 / 16f);
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(22));
		matrices.scale(.0125f, -.0125f, .0125f);
		int c = 0xFF000000 | (status == Status.NO_POWER ? 0xFF6050 : status == Status.COMPLETE ? 0x70FFA0 : 0x8FE8FF);
		int full = MeshRenderer.FULL_BRIGHT;
		org.joml.Matrix4f m = matrices.peek().getPositionMatrix();
		Text name = Text.translatable("suit.orbitwright." + type.key);
		Text state = be.active() ? Text.translatable(be.stage().key()) : Text.translatable("gantry.orbitwright.status." + status.name().toLowerCase(java.util.Locale.ROOT));
		String percent = MathHelper.floor(be.totalProgress(delta) * 100) + "%";
		Holo.backing(buffers, m, -46, -34, 92, 66);
		Holo.panel(buffers, m, -46, -34, 92, 66, 0x2FA8E8, .30f);
		label(name, 0, -28, c, m, buffers, full);
		label(state, 0, -15, 0xFFBFEFFF, m, buffers, full);
		if (be.active() || status == Status.COMPLETE) {
			matrices.push();
			matrices.scale(2, 2, 2);
			label(Text.literal(percent), 0, 0, c, matrices.peek().getPositionMatrix(), buffers, full);
			matrices.pop();
			Holo.bar(buffers, m, -38, 22, 76, 4, be.totalProgress(delta), status == Status.NO_POWER ? 0xFF5040 : 0x5FD8FF);
		} else {
			label(Text.literal("MK " + type.number), 0, 4, 0xFF5FC8F0, m, buffers, full);
			Holo.bar(buffers, m, -38, 22, 76, 4, be.stored() / (float) be.capacity(), 0x5FD8FF);
		}
		matrices.pop();
	}

	private void label(Text t, float x, float y, int color, org.joml.Matrix4f m, VertexConsumerProvider buffers, int light) {
		float k = Math.min(1, 84f / Math.max(1, text.getWidth(t)));            // long names shrink to stay on the panel
		text.draw(t, x / k - text.getWidth(t) / 2f, y / k, color, false, new org.joml.Matrix4f(m).scale(k), buffers, TextRenderer.TextLayerType.POLYGON_OFFSET, 0, light);
	}
}
