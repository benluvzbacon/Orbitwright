package dev.orbitwright.client.cinema;

import dev.orbitwright.block.GantryBlock;
import dev.orbitwright.block.SuitcaseBlock;
import dev.orbitwright.block.entity.GantryBlockEntity;
import dev.orbitwright.cinema.Deployment;
import dev.orbitwright.cinema.Sequence;
import dev.orbitwright.cinema.Track;
import dev.orbitwright.client.fx.Fx;
import dev.orbitwright.client.mesh.Mesh;
import dev.orbitwright.client.mesh.MeshPose;
import dev.orbitwright.client.mesh.Coil;
import dev.orbitwright.client.mesh.MeshRenderer;
import dev.orbitwright.client.mesh.Meshes;
import dev.orbitwright.client.suit.Mech;
import dev.orbitwright.client.suit.SuitAnim;
import dev.orbitwright.client.suit.SuitRig;
import dev.orbitwright.registry.ModParticles;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Arrays;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * One running suit-up as everybody sees it: the wearer's posture, where each component is, the suitcase in their hands, the machine
 * they climb into. All of it is a function of the time since the start, so every client shows the same without further messages.
 */
public final class Cinema {
	private static final Map<PlayerEntity, Cinema> ALL = new WeakHashMap<>();
	private static final Sequence CASE = Sequence.of(Deployment.Kind.CASE, SuitType.MK_5), CALL = Sequence.of(Deployment.Kind.PREHENSILE, SuitType.MK_3), SHELL = Sequence.of(Deployment.Kind.CANOPY, SuitType.MK_3);
	/** the wearer is drawn at this fraction of block size */
	public static final float BODY = .9375f;
	/** first gantry suit hoist: how far the finished suit is lifted out of the way, in model pixels */
	private static final float HOIST_UP = 20.5f;
	public static final float HOIST_BACK = 12.5f;
	/** blocks in front of the Mammoth where its pilot turns around */
	private static final double FRONT = 1.5;

	public final Deployment d;
	public final Sequence seq;
	/** the components of this sequence, wherever they are */
	public final SuitRig rig = new SuitRig();
	/** the sequence whose timetable applies; some are played backwards or start in the middle */
	private final Sequence book;
	private final Choreo.Script script;
	private final float[] v = new float[Choreo.SIZE], mv = new float[Choreo.SIZE], cam = new float[Choreo.CAMERA], prop = new float[Prop.SIZE];
	private final Vec3d from;
	private final float fromYaw;
	private float caseTurn;
	private int time;
	/** where the parts of a called suit come from, model units from the wearer */
	private Vector3f[] start = {};
	private final Matrix4f a = new Matrix4f(), b = new Matrix4f();

	private Cinema(PlayerEntity p, Deployment d) {
		this.d = d;
		seq = d.sequence();
		book = d.kind().isCase() ? CASE : d.kind() == Deployment.Kind.RETURN ? CALL : d.kind().isShell() ? SHELL : seq;
		script = Choreo.of(seq);
		from = p.getPos();
		fromYaw = p.bodyYaw;
		time = (int) MathHelper.clamp(p.getWorld().getTime() - d.start(), 0, seq.end);
		BlockState s = p.getWorld().getBlockState(d.site());
		if (d.kind() == Deployment.Kind.CASE && s.contains(SuitcaseBlock.FACING)) caseTurn = caseTurn(s, d.yaw());
		if (!book.flights.isEmpty()) course(p);
	}

	/** Angle of a case on the ground as seen by somebody facing {@code yaw}; both sides look alike, so at most a quarter turn. */
	private static float caseTurn(BlockState s, float yaw) {
		float t = MathHelper.wrapDegrees(s.get(SuitcaseBlock.FACING).asRotation() - yaw);
		return (t > 90 ? t - 180 : t < -90 ? t + 180 : t) * MathHelper.RADIANS_PER_DEGREE;
	}

	@Nullable
	public static Cinema of(@Nullable PlayerEntity p) {
		if (p == null) return null;
		Deployment d = Deployment.of(p);
		if (d == null) return null;
		Cinema c = ALL.get(p);
		if (c == null || c.d.start() != d.start() || c.d.kind() != d.kind()) ALL.put(p, c = new Cinema(p, d));
		return c;
	}

	/** Who is being suited up in the gantry at this place. */
	@Nullable
	public static AbstractClientPlayerEntity at(World world, BlockPos site) {
		if (ALL.isEmpty()) return null;
		for (PlayerEntity p : world.getPlayers()) {
			Deployment d = Deployment.of(p);
			if (d != null && !d.kind().isShell() && d.kind() != Deployment.Kind.PREHENSILE && d.kind() != Deployment.Kind.RETURN && d.site().equals(site) && p instanceof AbstractClientPlayerEntity c) return c;
		}
		return null;
	}

	public float time(float delta) {
		return Math.min(seq.end, time + delta);
	}

	/** Suitcase sequences share one timetable: that of a case standing on the ground. A suit that leaves does so in reverse. */
	private float reel(float t) {
		return switch (d.kind()) {
			case HAND_CASE -> t + Sequence.GRAB;
			case FOLD -> Math.max(Sequence.GRAB, Sequence.GRAB + 144 - t * Sequence.FOLD_RATE);
			case RETURN -> Math.max(0, Sequence.BACK_FROM - t * Sequence.BACK_RATE);
			case STEP_IN -> Sequence.inTime(t);
			case STEP_OUT -> Sequence.outTime(t);
			default -> t;
		};
	}

	/** Going away instead of coming. */
	private boolean backwards() {
		return d.kind().isLeaving();
	}

	private boolean heavy() {
		return d.kind() == Deployment.Kind.HEAVY;
	}

	private boolean flying() {
		return d.kind() == Deployment.Kind.PREHENSILE || d.kind() == Deployment.Kind.RETURN;
	}

	public boolean first() {
		return time <= 1;
	}

	private Vec3d ahead() {
		float yaw = d.yaw() * MathHelper.RADIANS_PER_DEGREE;
		return new Vec3d(-MathHelper.sin(yaw), 0, MathHelper.cos(yaw));
	}

	// ------------------------------------------------------------------ once per tick

	public static void tickAll(World world) {
		ALL.keySet().removeIf(p -> p.getWorld() != world || Deployment.of(p) == null);
		for (PlayerEntity p : world.getPlayers()) {
			Cinema c = of(p);
			if (c != null) c.tick(p);
		}
	}

	/** Where the wearer should be. */
	private Vec3d way(float t) {
		return switch (d.kind()) {
			case HEAVY -> {
				Vec3d front = d.anchor().add(ahead().multiply(FRONT));
				yield t < Sequence.HOP ? from.lerp(front, Track.smooth(0, Sequence.TURN - 3, t)) : front.lerp(d.anchor(), Track.smooth(Sequence.HOP, Sequence.SEATED - 3, t));
			}
			case HEAVY_OUT, HEAVY_STAY -> d.anchor().add(ahead().multiply(1.75 * Track.smooth(20, 35, t)));
			case STEP_OUT -> behind(1 - Track.smooth(Sequence.OPENED - 4, Sequence.INSIDE - 5, reel(t)));
			case STEP_IN -> {
				float r = reel(t), q = Track.smooth(1, Sequence.inTick(Sequence.OPENED - 4), t);
				if (r > Sequence.OPENED - 4) yield behind(1 - Track.smooth(Sequence.OPENED - 4, Sequence.INSIDE - 5, r));
				Vec3d back = behind(1), f = ahead(), side = new Vec3d(-f.z, 0, f.x), rel = from.subtract(d.anchor());
				// whoever stands in front of it walks round it
				double front = MathHelper.clamp(rel.dotProduct(f) + .6, 0, 1), s = rel.dotProduct(side) < 0 ? -1 : 1;
				Vec3d by = from.lerp(back, .5).lerp(d.anchor().add(side.multiply(s * 2.3)).add(f.multiply(-.3)), front);
				yield from.lerp(by, q).lerp(by.lerp(back, q), q);
			}
			case CANOPY -> from.lerp(d.anchor(), Track.smooth(Sequence.OPENED - 4, seq.ready - 1, t));
			default -> from.lerp(d.anchor(), Track.smooth(0, Math.max(4, seq.ready - (seq.ready > 12 ? 7 : 1)), t));
		};
	}

	/** Behind the suit, where its wearer walks in and out. */
	private Vec3d behind(float k) {
		return d.anchor().add(ahead().multiply(-dev.orbitwright.cinema.Deployments.BEHIND * k));
	}

	/** How much of the turn towards the direction of the suit-up is done. */
	float turning(float t) {
		return Track.smooth(0, d.kind() == Deployment.Kind.CANOPY ? 12 : d.kind() == Deployment.Kind.STEP_IN ? 18 : Math.max(6, seq.ready - 6), t);
	}

	/** Which way the wearer's body points. Their own view turns with it, see {@link Director}. */
	float facing(float t) {
		if (heavy()) return t < Sequence.TURN ? fromYaw + MathHelper.wrapDegrees(d.yaw() + 180 - fromYaw) * Track.smooth(0, 9, t) : d.yaw() + 180 * (1 - Track.smooth(Sequence.TURN - 1, Sequence.HOP - 2, t));
		float to = fromYaw + MathHelper.wrapDegrees(d.yaw() - fromYaw) * turning(t);
		return d.kind().isOut() ? to + 180 * Track.smooth(Sequence.OUT - 6, Sequence.OUT + 7, t) : to;       // turns round to see it leave
	}

	/** How far down the wearer looks when they get their eyes back. */
	float gaze(float t) {
		return d.kind() == Deployment.Kind.HEAVY_OUT ? -48 * Track.smooth(dev.orbitwright.entity.OrbitalPodEntity.TAKE_OFF - 4, dev.orbitwright.entity.OrbitalPodEntity.TAKE_OFF + 16, t) : 0;
	}

	private void tick(PlayerEntity p) {
		if (time < seq.end) time++;
		effects(p);
		p.bodyYaw = facing(time);                                               // everybody sees the wearer turn towards the machine
		if (!(p instanceof ClientPlayerEntity self)) return;
		Vec3d to = way(time + 1).subtract(p.getPos());
		double limit = .42, len = Math.sqrt(to.x * to.x + to.z * to.z), k = len > limit ? limit / len : 1;
		boolean level = Math.abs(d.anchor().y - p.getY()) < .7;
		self.setVelocity(to.x * k, level && !p.isOnGround() && time > seq.ready ? MathHelper.clamp(d.anchor().y - p.getY(), -.2, .2) : p.getVelocity().y, to.z * k);
	}

	/** Dust, sparks and shaking that belong to things only the client knows about. */
	private void effects(PlayerEntity p) {
		World w = p.getWorld();
		Random r = w.getRandom();
		float t = reel(time);
		if (heavy()) {
			if (time == Sequence.RISE + 18 || time == 159) {
				Director.shake(d.anchor(), time == 159 ? .55f : .7f, 24);
				if (time != 159) dust(w, d.anchor(), 34, 1.1);
				else {
					Vec3d at = d.anchor().add(ahead().multiply(1)).add(0, 2, 0);
					for (int i = 0; i < 16; i++) w.addParticle(ModParticles.SPARK, at.x, at.y, at.z, r.nextGaussian() * .16, r.nextGaussian() * .16, r.nextGaussian() * .16);
				}
			}
			if (time == Sequence.SEATED) Director.shake(d.anchor(), .3f, 12);
		} else if (d.kind() == Deployment.Kind.STEP_IN || d.kind() == Deployment.Kind.STEP_OUT) {
			boolean opens = d.kind() == Deployment.Kind.STEP_IN ? t > Sequence.STAND + 2 && t < Sequence.STAND + 9 : t > 110 && t < 118;
			if (opens) {
				Vec3d at = d.anchor().add(ahead().multiply(-.3)).add(0, 1.2, 0), out = ahead().multiply(-.07);
				for (int i = 0; i < 5; i++) breath(w, r, at, out);
			}
		} else if (d.kind() == Deployment.Kind.CANOPY) {
			if (time == Sequence.TOUCH) {
				Director.shake(d.anchor(), .75f, 30);
				dust(w, d.anchor(), 60, 1.5);
			}
			if (time < Sequence.TOUCH && time > 1) {
				Vec3d at = d.anchor().add(sky(time)).add(0, .2, 0);
				for (int i = 0; i < 2; i++) w.addParticle(ModParticles.THRUSTER, true, at.x + r.nextGaussian() * .1, at.y, at.z + r.nextGaussian() * .1, r.nextGaussian() * .02, -.18, r.nextGaussian() * .02);
				if (time > Sequence.TOUCH - 12) dust(w, d.anchor(), 5, .8);
			}
			if (time > Sequence.STAND + 2 && time < Sequence.STAND + 8) {
				Vec3d at = d.anchor().add(ahead().multiply(-.3)).add(0, 1.2, 0), out = ahead().multiply(-.07);
				for (int i = 0; i < 5; i++) breath(w, r, at, out);
			}
		} else if (flying()) {
			for (int n = 0; n < start.length; n++) {
				Sequence.Flight f = book.flights.get(n);
				if (t <= f.depart() || t > f.arrive() + 1.8f) continue;
				Vec3d at = world(place(f, n, t));
				if (t < f.arrive() - 1) {
					if (r.nextInt(2) == 0) w.addParticle(ModParticles.THRUSTER, true, at.x, at.y, at.z, r.nextGaussian() * .015, r.nextGaussian() * .015, r.nextGaussian() * .015);
				} else if (d.kind() == Deployment.Kind.PREHENSILE && time == f.arrive()) {
					Director.shake(at, f.slot() == SuitSlot.CHEST ? .62f : .34f, 9);
					for (int i = 0; i < (f.slot() == SuitSlot.CHEST ? 22 : 10); i++) w.addParticle(ModParticles.SPARK, at.x, at.y, at.z, r.nextGaussian() * .13, r.nextGaussian() * .13 + .05, r.nextGaussian() * .13);
				}
			}
		}
	}

	/** What comes out of a suit as it opens: steam, or drops of what it is made of. */
	private void breath(World w, Random r, Vec3d at, Vec3d out) {
		double x = at.x + r.nextGaussian() * .15, y = at.y + r.nextGaussian() * .3, z = at.z + r.nextGaussian() * .15;
		if (!d.suit().has(dev.orbitwright.suit.Ability.LIQUID_METAL)) w.addParticle(ModParticles.STEAM, x, y, z, out.x, .01, out.z);
		else if (r.nextInt(4) == 0) dev.orbitwright.client.fx.Flake.add(w, x, y, z, out.x + r.nextGaussian() * .03, .03, out.z + r.nextGaussian() * .03, 0xC9CFE2, dev.orbitwright.client.fx.Flake.DROP);
	}

	private static void dust(World w, Vec3d at, int n, double force) {
		Random r = w.getRandom();
		BlockState ground = w.getBlockState(BlockPos.ofFloored(at.x, at.y - .4, at.z));
		for (int i = 0; i < n; i++) {
			double g = r.nextDouble() * MathHelper.TAU, x = Math.cos(g), z = Math.sin(g), s = (.25 + .75 * r.nextDouble()) * force;
			if (i % 2 == 0 && !ground.isAir()) w.addParticle(new BlockStateParticleEffect(ParticleTypes.BLOCK, ground), at.x + x * .5, at.y + .1, at.z + z * .5, x * s * 5, 2 + r.nextDouble() * 3 * force, z * s * 5);
			else w.addParticle(ModParticles.HAZE, at.x + x * .5, at.y + .12, at.z + z * .5, x * s * .28, .02 + r.nextDouble() * .04, z * s * .28);
		}
	}

	// ------------------------------------------------------------------ components

	/** 0 while a machine holds it, 1 when it is locked to the body. */
	public float settle(SuitSlot s, float t) {
		return d.has(s) && !d.kind().isOut() ? book.settle(s, reel(t)) : 0;
	}

	/** The same for one half of a component that flies in two. */
	private float half(SuitSlot s, int half, float t) {
		float r = reel(t);
		for (Sequence.Flight f : book.flights) if (f.slot() == s && f.half() == half) return Track.ramp(f.arrive(), f.lock(), r);
		return 1;
	}

	/** Does this sequence decide what is on that limb? Before a plate has touched it, whatever was worn there stays. */
	public boolean owns(SuitSlot s) {
		return d.has(s) && (backwards() || settle(s, time + 1) > (heavy() ? .6f : 0));
	}

	/** Has it begun to close there, so that everything that sticks out of the skin has to go? */
	public boolean touches(SuitSlot s) {
		if (heavy() || d.kind().isOut()) return covers(s);
		return d.has(s) && (settle(s, time + 1) > 0 || d.kind().isShell() && reel(time) > Sequence.INSIDE - 6);
	}

	public boolean covers(SuitSlot s) {
		if (heavy()) {                                                          // everything above the hips sits behind the chest
			SuitSlot by = s.isArm() ? SuitSlot.CHEST : s;
			return d.has(by) && settle(by, time) >= .97f && (s != SuitSlot.HELMET || faceplate(time) < .02f);
		}
		if (d.kind().isOut()) return time < 5;
		if (!owns(s)) return false;
		float need = d.kind().isShell() ? .92f : s.isArm() && line() ? Coil.CLOSED : MeshRenderer.SETTLED_BASE + .02f;
		if (flying()) return Math.min(Math.min(half(s, 0, time), half(s, 0, time + 1)), Math.min(half(s, 1, time), half(s, 1, time + 1))) >= (s == SuitSlot.HELMET ? .97f : need);
		return Math.min(settle(s, time), settle(s, time + 1)) >= need && (s != SuitSlot.HELMET || faceplate(time) < .02f);
	}

	/** 1 = up. The mask closes last, just before the reactor comes on. */
	public float faceplate(float t) {
		if (d.kind().isOut()) return 1;
		if (d.kind().isShell()) {
			if (d.suit().has(dev.orbitwright.suit.Ability.LIQUID_METAL)) return 0;      // it lets them in through its back, the hood has no part in it
			float up = 1 - Track.smooth(book.finale - 8, book.finale - 3, reel(t));
			// a suit that stands by itself has its mask down
			if (d.kind() == Deployment.Kind.STEP_IN) return up * Track.smooth(1, 6, t);
			return d.kind() == Deployment.Kind.STEP_OUT ? up * (1 - Track.smooth(Sequence.outTick(Sequence.STAND + 8), Sequence.outTick(Sequence.STAND) + 2, t)) : up;
		}
		if (flying()) return 1 - half(SuitSlot.HELMET, 1, t);
		if (d.kind().isCase()) return 1 - Track.smooth(146, 151, reel(t));
		if (t < seq.ready) return hoisted(t);                                   // it opens on the way up
		int f = seq.finale - (seq.style == Sequence.Style.INDUSTRIAL ? 9 : 7);
		return 1 - (seq.style == Sequence.Style.INDUSTRIAL ? Track.Ease.IN.at(Track.ramp(f - 1, f + 3, t)) : Track.smooth(f - 1, f + 4, t));
	}

	/** Ticks since the reactor came on. */
	private float lit(float t) {
		return d.kind().isCase() ? reel(t) - 156 : d.kind().isShell() ? reel(t) - book.finale : t - seq.finale;
	}

	/** Brightness of the lights: dead, then each generation wakes up in its own way. */
	public float power(float t) {
		if (d.kind() == Deployment.Kind.RETURN) return .05f + .95f * (1 - Track.smooth(0, 9, t));
		if (d.kind() == Deployment.Kind.STEP_OUT) return Math.max(1 - Track.smooth(0, 8, t), .3f + .7f * (1 - Track.smooth(Sequence.STAND, Sequence.OPENED, reel(t))));
		float u = lit(t);
		if (u <= 0) return d.kind().isShell() ? .3f + .7f * (1 - Track.smooth(Sequence.STAND, Sequence.OPENED, reel(t))) : d.kind() == Deployment.Kind.PREHENSILE ? .55f : .04f;
		return switch (seq.style) {
			case INDUSTRIAL -> u < 16 ? (MathHelper.sin(u * 2.4f) > .1f ? .25f + u * .03f : .06f) : Math.min(1, .7f + (u - 16) * .04f);
			case PRECISE -> u < 5 ? (MathHelper.sin(u * 3) > 0 ? .75f : .35f) : Math.min(1.15f, .7f + (u - 5) * .09f);
			case HEAVY -> Math.min(1.2f, .5f + u * .07f);
			default -> 1 + .7f * MathHelper.clamp(1 - u / 9, 0, 1) - MathHelper.clamp(1 - u / 2, 0, 1);
		};
	}

	/** Blocks between the ground and the wearer's feet; more than nothing only in the seat of the Mammoth. In units of their own size. */
	public float lift(float t) {
		if (heavy()) {
			if (!d.has(SuitSlot.LEFT_LEG) || !d.has(SuitSlot.RIGHT_LEG)) return 0;
			script.machine().get(t, mv);
			float seat = Mech.SEAT - mv[Choreo.SQUAT] * BODY / 16 * Mech.SIZE, q = Track.ramp(Sequence.HOP, Sequence.SEATED - 3, t);
			return seat * Track.Ease.OUT.at(q) + .34f * MathHelper.sin(q * MathHelper.PI);
		}
		if (d.kind().isOut()) {
			Choreo.LEAVING.get(t, mv);
			float seat = Mech.SEAT - mv[Choreo.SQUAT] * BODY / 16 * Mech.SIZE, q = Track.ramp(21, 34, t);
			return seat * (1 - q * q) + .30f * MathHelper.sin(q * MathHelper.PI);
		}
		return 0;
	}

	/** Puts the components where they are at this moment. Runs after the wearer's limbs have been posed; {@code worn} is their own armour. */
	public void dress(PlayerEntityModel<?> m, PlayerEntity p, SuitRig worn, float delta) {
		float t = time(delta), r = reel(t), w = weight(t), u = lit(t);
		rig.settled();
		rig.copy(m);
		rig.faceplate = faceplate(t);
		rig.power = power(t);
		rig.wave = !backwards() && u > 0 && u < 13 && seq.style != Sequence.Style.INDUSTRIAL ? u * 2.9f : -1;
		rig.flaps = seq.style == Sequence.Style.POWERED || seq.style == Sequence.Style.SLEEK || d.kind().isCall() || d.kind() == Deployment.Kind.STEP_IN ? MathHelper.sin(Track.ramp(2, 20, u) * MathHelper.PI) * .9f : 0;
		rig.calves = 0;
		for (SuitSlot s : SuitSlot.VALUES) {
			int i = s.ordinal();
			rig.type[i] = d.has(s) && visible(t, r) ? d.suit() : null;
			rig.reveal[i] = 1;
		}
		switch (d.kind()) {
			case HEAVY -> machine(p, worn, t, delta);
			case HEAVY_OUT, HEAVY_STAY -> { }                                  // the machine is an entity of its own by now
			case CANOPY, STEP_IN, STEP_OUT -> canopy(p, r, delta);
			case PREHENSILE, RETURN -> pieces(r);
			default -> {
				if (d.kind().isCase()) Prop.at(r, caseTurn, prop);
				for (SuitSlot s : SuitSlot.VALUES) {
					int i = s.ordinal();
					float k = Math.min(MeshRenderer.TAIL, book.raw(s, r));
					rig.settle[i] = k;
					if (rig.type[i] == null || k >= MeshRenderer.TAIL) continue;
					rig.carry[i] = new Matrix4f();
					if (d.kind() != Deployment.Kind.GANTRY) packed(s, r);
					else if (line()) line(s, t);
					else gantry(s, t);
				}
				if (d.kind() == Deployment.Kind.GANTRY && t < seq.ready + 8) {   // the suit is in the machine, whoever is walking towards it
					Vec3d at = d.anchor().subtract(p.getLerpedPos(delta));
					float own = Mech.own(p);
					rig.base = SuitRig.stand(0, 0, 0, MathHelper.lerpAngleDegrees(delta, p.prevBodyYaw, p.bodyYaw), own).invert().mul(SuitRig.stand(at.x, at.y, at.z, d.yaw(), own)).lerp(new Matrix4f(), Track.smooth(seq.ready - 2, seq.ready + 8, t));
				}
			}
		}
		if (heavy()) return;
		for (int i = 0; i < 2; i++) {                                           // joints bend where no straight arm of the player shows
			SuitSlot arm = i == 0 ? SuitSlot.RIGHT_ARM : SuitSlot.LEFT_ARM, leg = i == 0 ? SuitSlot.RIGHT_LEG : SuitSlot.LEFT_LEG;
			rig.elbow[i] += v[Choreo.ELBOW + i] * w * flex(arm, t);
			rig.knee[i] += v[Choreo.KNEE + i] * w * flex(leg, t);
			rig.ankle[i] -= v[Choreo.KNEE + i] * w * flex(leg, t) * .3f;
		}
	}

	/** 0 while the skin of that limb can still be seen. */
	private float flex(SuitSlot s, float t) {
		if (!covers(s)) return 0;
		float k = flying() ? Math.min(half(s, 0, t), half(s, 1, t)) : settle(s, t);
		return d.kind().isShell() ? Track.smooth(.92f, 1, k) : line() && s.isArm() ? Track.smooth(.97f, 1, k) : Track.smooth(MeshRenderer.SETTLED_BASE + .04f, .75f, k);
	}

	private boolean visible(float t, float r) {
		return switch (d.kind()) {
			case GANTRY, HEAVY, PREHENSILE, STEP_IN, STEP_OUT -> true;
			case RETURN -> t < seq.end - 1;
			case CANOPY -> t > 1;
			case HEAVY_OUT, HEAVY_STAY -> false;
			default -> r > Sequence.OPEN - 1;
		};
	}

	/** Centre of a component in the rest pose, model pixels. */
	public static Vector3f centre(SuitSlot s, SuitType t) {
		boolean heavy = t == SuitType.MK_44;
		return switch (s) {
			case HELMET -> new Vector3f(0, -4.2f, 0);
			case CHEST -> new Vector3f(0, 5.5f, 0);
			case LEFT_ARM -> new Vector3f(heavy ? 9.6f : 6, 6, 0);
			case RIGHT_ARM -> new Vector3f(heavy ? -9.6f : -6, 6, 0);
			case LEFT_LEG -> new Vector3f(heavy ? 3.6f : 2, 18, 0);
			case RIGHT_LEG -> new Vector3f(heavy ? -3.6f : -2, 18, 0);
		};
	}

	/** How far the finished suit is out of the way, 0..1. */
	public float hoisted(float t) {
		return (line() ? Track.Ease.SMOOTH : Track.Ease.JERK).at(Track.ramp(3, seq.ready - 2, t));
	}

	/** How high the suit is lifted; on the assembly line the camera can look under it from behind. */
	public float height() {
		return line() ? 26 : HOIST_UP;
	}

	/** Is this an assembly line with cuffs, clamps and a back frame, or a hoist in a cave? */
	public boolean line() {
		return seq.frame >= 0;
	}

	// ---- the assembly line

	/** Smooth way through points, each {@code t, values...}; it comes to rest where a value does not change. */
	private static void flow(float t, float[][] k, float[] out) {
		int n = k.length, i = 0;
		while (i < n - 2 && t > k[i + 1][0]) i++;
		float h = k[i + 1][0] - k[i][0], u = Track.clamp((t - k[i][0]) / h), u2 = u * u, u3 = u2 * u;
		for (int c = 0; c < out.length; c++) {
			float a = slope(k, i, c), b = slope(k, i + 1, c);
			out[c] = (2 * u3 - 3 * u2 + 1) * k[i][c + 1] + (u3 - 2 * u2 + u) * h * a + (3 * u2 - 2 * u3) * k[i + 1][c + 1] + (u3 - u2) * h * b;
		}
	}

	private static float slope(float[][] k, int i, int c) {
		if (i == 0 || i == k.length - 1) return 0;
		float a = (k[i][c + 1] - k[i - 1][c + 1]) / (k[i][0] - k[i - 1][0]), b = (k[i + 1][c + 1] - k[i][c + 1]) / (k[i + 1][0] - k[i][0]);
		return a * b <= 0 ? 0 : 2 * a * b / (a + b);
	}

	private final float[] step = new float[4];

	/** A half of a component on its way: {@code k} are offsets from the limb it belongs on, and how it is turned. */
	private Matrix4f half(SuitSlot s, float t, float[][] k, Matrix4f out) {
		flow(t, k, step);
		Sequence.Step p = seq.step(s);
		Vector3f c = centre(s, d.suit());
		rig.limb(s, b);
		out.identity().lerp(b, Track.smooth(p.arrive() - 14, p.arrive() - 2, t)).translateLocal(step[0], step[1], step[2]).translate(c);
		if (s == SuitSlot.HELMET) out.rotateX(step[3]);
		else out.rotateY(step[3]);
		return out.translate(-c.x, -c.y, -c.z);
	}

	/** Legs and chest come in two halves, one from the front and one from the back, the helmet from above, and cuffs wind the arms on. */
	private void line(SuitSlot s, float t) {
		int i = s.ordinal();
		Sequence.Step p = seq.step(s);
		float side = s == SuitSlot.LEFT_ARM || s == SuitSlot.LEFT_LEG ? 1 : -1, up = hoisted(t), k = rig.settle[i], y = -height() * up, z = HOIST_BACK * up, from = p.lift(), T = p.arrive() - from, in = p.arrive();
		if (s.isArm()) {
			Coil c = rig.coil[i] = coils[i];
			c.side = side;
			c.off = t < p.lift();
			c.room = c.off ? 1 : Track.smooth(.5f, 1.1f, Math.abs(rig.part[i][5]));
			c.at = Coil.at(c.off ? Track.ramp(p.fetch(), p.lift(), t) : k);
			if (c.off) hanging(s, t, rig.carry[i]);
			else rig.carry[i] = null;
			return;
		}
		if (s == SuitSlot.HELMET) {                                            // hangs there, comes closer, waits above the head, comes down
			half(s, t, new float[][]{{from, 0, y, z, 0}, {from + 12, 0, -17.5f, 9, .12f}, {in - 17, 0, -17.5f, 9, .12f}, {in - 9, 0, -13.5f, .3f, 0}, {in, 0, 0, 0, 0}}, rig.carry[i]);
			rig.back[i] = rig.carry[i];
			rig.open[i] = 1 - Track.smooth(0, .2f, k);
			return;
		}
		rig.back[i] = new Matrix4f();
		if (s.isLeg()) {                                                       // they stand where they are, open up, let the wearer in, and close
			float wait = Math.min(20, in - 15), go = Math.max(wait + 2, in - 15);
			half(s, t, new float[][]{{6, 0, 0, 0, 0}, {9, 0, 0, -4, 0}, {14, side * 8, -.6f, -8, side * .25f}, {wait, side * 12.5f, -1.2f, -7, side * .5f}, {go, side * 12.5f, -1.2f, -7, side * .5f}, {in - 8, side * 4.5f, -.4f, -12.5f, side * .15f}, {in - 4, 0, 0, -8, 0}, {in, 0, 0, 0, 0}}, rig.carry[i]);
			half(s, t, new float[][]{{6, 0, 0, 0, 0}, {9, 0, 0, 4, 0}, {14, side * 6, -.6f, 9, side * -.25f}, {wait, side * 9, -1.2f, 11, side * -.5f}, {go, side * 9, -1.2f, 11, side * -.5f}, {in - 8, side * 3, -.4f, 12, side * -.1f}, {in - 4, 0, 0, 8, 0}, {in, 0, 0, 0, 0}}, rig.back[i]);
		} else if (t < from) {
			rig.carry[i].translation(0, y, z);
			rig.back[i].set(rig.carry[i]);
		} else {                                                               // the breast plate goes over the wearer's head, both wait until the frame is on
			half(s, t, new float[][]{{from, 0, y, z, 0}, {from + .18f * T, 0, y - 1, 4, 0}, {from + .36f * T, 2, y + 5, -10, .1f}, {from + .60f * T, 11, -4, -15, .5f}, {from + .70f * T, 11, -3.4f, -15, .5f}, {from + .87f * T, 0, -.5f, -11, 0}, {in, 0, 0, 0, 0}}, rig.carry[i]);
			half(s, t, new float[][]{{from, 0, y, z, 0}, {from + .16f * T, 0, y, 17, 0}, {from + .40f * T, -13, -10, 16, .4f}, {from + .58f * T, -14, -1, 14, .5f}, {from + .70f * T, -14, -.6f, 14, .5f}, {from + .87f * T, 0, 0, 10, 0}, {in, 0, 0, 0, 0}}, rig.back[i]);
		}
		rig.open[i] = 1 - Track.smooth(0, .2f, k);                              // the lining closes at once
		rig.way[i] = s == SuitSlot.CHEST ? 0 : 3;
	}

	private final Coil[] coils = {null, null, new Coil(), new Coil(), null, null};

	/** An arm of the hoisted suit: spread, so that a cuff can get at it. */
	private Matrix4f hanging(SuitSlot s, float t, Matrix4f out) {
		float up = hoisted(t), side = s == SuitSlot.LEFT_ARM ? 1 : -1;
		return out.translation(side * (5 + 1.2f * up), 2 + 1.5f * up - height() * up, HOIST_BACK * up).rotateZ(side * -1.45f * Track.smooth(.25f, 1, up)).translate(side * -5, -2, 0);
	}

	/** Place and direction of a cuff in pixels of the gantry, {@code axis} towards the hand. */
	public record Cuff(Vector3f at, Vector3f axis, boolean running) { }

	/** where a cuff waits: middle, in front of the back wall */
	public static final float[] REST = {21.5f, 36.6f, -14.7f};

	private static Vector3f direction(Matrix4f m, float x, float y, float z) {
		Vector3f v = m.transformDirection(new Vector3f(x, y, z));
		return v.set(v.x, -v.y, -v.z).normalize();
	}

	/** It strips the arm of the hoisted suit, changes over to that of the wearer, winds the plates on, and withdraws over the hand. */
	public Cuff cuff(SuitSlot s, float t) {
		Sequence.Step p = seq.step(s);
		float side = s == SuitSlot.LEFT_ARM ? 1 : -1, x = side * 6, gap = p.arrive() - p.lift();
		Matrix4f here = hanging(s, t, new Matrix4f()), there = rig.limb(s, new Matrix4f());
		float a = t < p.fetch() ? 24 + (16.5f - 24) * Track.smooth(p.fetch() - 6, p.fetch(), t) : Coil.ring(Track.ramp(p.fetch(), p.lift(), t)) + (22 - Coil.STOP) * Track.smooth(p.lift(), p.lift() + .4f * gap, t);
		float b = t < p.arrive() ? 22 + (16.5f - 22) * Track.smooth(p.arrive() - .25f * gap, p.arrive(), t) : Coil.ring(Track.ramp(p.arrive(), p.lock(), t)) + (22 - Coil.STOP) * Track.smooth(p.lock() + 1, p.lock() + 14, t);
		float up = Track.smooth(p.fetch() - 16, p.fetch() - 4, t), over = Track.smooth(p.lift() + .28f * gap, p.lift() + .8f * gap, t), home = Track.smooth(p.lock() + 12, p.lock() + 32, t);
		Vector3f rest = new Vector3f(side * REST[0], REST[1], REST[2]), front = new Vector3f(0, 0, 1);
		Vector3f at = new Vector3f(rest).lerp(pixels(here.transformPosition(new Vector3f(x, a, 0))), up).lerp(pixels(there.transformPosition(new Vector3f(x, b, 0))), over).lerp(rest, home);
		Vector3f axis = new Vector3f(front).lerp(direction(here, 0, 1, 0), up).lerp(direction(there, 0, 1, 0), over).lerp(front, home);
		at.x += side * 5 * (up * (1 - up) + over * (1 - over) + home * (1 - home)) * 4 * .5f;
		return new Cuff(at, axis.normalize(), t > p.fetch() - 6 && t < p.lift() + 2 || t > p.arrive() - 5 && t < p.lock() + 3);
	}

	/** Matrix of the wearer's model space as one of the gantry, in pixels of the gantry. */
	private static Matrix4f machine(Matrix4f m) {
		Matrix4f c = new Matrix4f().translation(0, 7.4f + BODY * 24.016f, 0).scale(BODY, -BODY, -BODY);
		return new Matrix4f(c).mul(m).mul(c.invert());
	}

	/** Where the back frame is, seen from the base of the wearer's neck; null when it is not in the machine. */
	@Nullable
	public Matrix4f frame(float t) {
		if (!line() || t < seq.frameFrom) return null;
		float up = 44 * (1 - Track.smooth(seq.frameFrom, seq.frame - 5, t)), back = 4.6f * (1 - Track.smooth(seq.frame - 6, seq.frame, t));
		return machine(rig.limb(SuitSlot.CHEST, new Matrix4f()).translateLocal(0, -up, back)).translate(0, 7.4f + BODY * 24.016f, 0);
	}

	/** Matrix of a component, or of the back half of one, whoever holds it. */
	public Matrix4f part(SuitSlot s, boolean rear) {
		int i = s.ordinal();
		Matrix4f m = rear && rig.back[i] != null ? rig.back[i] : rig.carry[i];
		return m == null || rig.settle[i] > .3f ? rig.limb(s, new Matrix4f()) : new Matrix4f(m);
	}

	/** Direction in the space of a component to one of the gantry. */
	public static Vector3f direction(Matrix4f m, Vector3f v) {
		return direction(m, v.x, v.y, v.z);
	}

	// ---- the hoist

	/** Hoist, arm, body. The way is shared with the renderer of the gantry, whose claws follow the component. */
	private void gantry(SuitSlot s, float t) {
		int i = s.ordinal();
		Sequence.Step p = seq.step(s);
		boolean crude = seq.style == Sequence.Style.INDUSTRIAL;
		float u = Track.ramp(p.lift(), p.arrive(), t), e = (crude ? Track.Ease.JERK : Track.Ease.SMOOTH).at(Track.ramp(0, .74f, u)), in = (crude ? Track.Ease.IN : Track.Ease.SMOOTH).at(Track.ramp(.70f, 1, u));
		float side = s == SuitSlot.LEFT_ARM || s == SuitSlot.LEFT_LEG ? 1 : s.isArm() || s.isLeg() ? -1 : 0, away = 1 - in;
		// it stops in front of the limb, wide open at the back, and is pushed on from there; the helmet comes down from above
		rig.limb(s, b);
		float aside = Track.smooth(.62f, 1, away);                              // straight on for the last bit, or its sides would go through the limb
		if (s.isArm()) b.translate(side * 1.5f * aside, 1.5f * aside, -9 * away);
		else if (s.isLeg()) b.translateLocal(side * 2.5f * aside, 0, -9.5f * away);
		else if (s == SuitSlot.HELMET) b.translate(0, -10.5f * away, -3.5f * away);
		else b.translate(0, -.5f * away, -10.5f * away);
		float sway = MathHelper.sin(t * .13f + i * 1.7f) * (crude ? .05f : .015f) * (1 - e);
		float up = hoisted(t);
		a.translation(sway * 14 * up, -height() * up, HOIST_BACK * up).rotateZ(sway * up);
		a.lerp(b, e, rig.carry[i]);
		float arc = 4 * e * (1 - e), swing = arc * (crude ? .18f * MathHelper.sin(t * .55f) : .07f);
		Vector3f c = centre(s, d.suit());
		if (s.isLeg()) {                                                       // down behind the wearer first, then round the side below their hands
			Vector3f way = a.transformPosition(new Vector3f(c)), q = b.transformPosition(new Vector3f(c)), now = rig.carry[i].transformPosition(new Vector3f(c));
			float down = Track.smooth(0, .55f, e), round = Track.smooth(.42f, 1, e);
			way.set(way.x + (q.x - way.x) * round + side * 15 * Track.bump(.30f, 1, e), way.y + (q.y - way.y) * down + 1.5f * Track.bump(.3f, 1, e), way.z + (q.z - way.z) * round).sub(now);
			rig.carry[i].translateLocal(way.x, way.y, way.z);
		} else rig.carry[i].translateLocal(side * 14 * arc, s == SuitSlot.CHEST ? -9 * arc : s == SuitSlot.HELMET ? -5 * arc : 0, (s == SuitSlot.CHEST ? -7 : side == 0 ? 0 : -8) * arc);
		rig.carry[i].translate(c).rotateY(side * .9f * arc).rotateZ(swing).translate(-c.x, -c.y, -c.z);
		float k = rig.settle[i];
		rig.open[i] = Track.smooth(.34f, .68f, u) * (1 - Track.smooth(crude ? .25f : .12f, crude ? .85f : .62f, k));
		if (s == SuitSlot.CHEST) {                                             // its front half passes over the head, the back half waits behind the wearer
			rig.clamp = true;
			rig.splitZ = Math.max(0, -2 * rig.limb(s, new Matrix4f()).invert().mul(rig.carry[i]).transformPosition(new Vector3f(c)).z);
		}
		rig.way[i] = crude ? 1 : s == SuitSlot.CHEST || s == SuitSlot.HELMET ? 0 : 3;
	}

	/** The Mammoth around its pilot-to-be: it stands where it stands, whatever they do. */
	private void machine(PlayerEntity p, SuitRig worn, float t, float delta) {
		float own = Mech.own(p), blend = 1 - Track.smooth(seq.end - 9, seq.end, t);
		script.machine().get(t, mv);
		float jolt = jolt(t, false), knock = jolt(t, true);
		mv[Choreo.LEAN] += jolt * .03f;
		mv[Choreo.SWAY] += knock * .03f;
		mv[Choreo.SQUAT] += Math.abs(jolt) * .3f * Track.ramp(0, 1, mv[Choreo.SQUAT]);
		for (int i = 0; i < 6; i++) System.arraycopy(worn.part[i], 0, rig.part[i], 0, 6);
		posture(rig, SuitType.MK_44, mv, blend);
		Vec3d pos = p.getLerpedPos(delta), at = d.anchor().subtract(pos).multiply(blend);
		float yaw = MathHelper.lerpAngleDegrees(delta, p.prevBodyYaw, p.bodyYaw);
		rig.base = SuitRig.stand(0, lift(t) * own, 0, yaw, own).invert().mul(SuitRig.stand(at.x, at.y, at.z, yaw + MathHelper.wrapDegrees(d.yaw() - yaw) * blend, Mech.SIZE * own));
		float ajar = ajar(t);
		rig.face = -1;
		for (SuitSlot s : SuitSlot.VALUES) rig.open[s.ordinal()] = s.isArm() ? 0 : ajar * (1 - Track.Ease.SMOOTH.at(settle(s, t)));
		Mech.hinge(rig, rig.open[0]);
		rig.open[0] = 0;
	}

	/** On a gantry the machine opens while the pilot walks up; one from orbit already is open. */
	private float ajar(float t) {
		return MinecraftClient.getInstance().world != null && MinecraftClient.getInstance().world.getBlockState(d.site()).getBlock() instanceof GantryBlock ? Track.smooth(1, 18, t) : 1;
	}

	/** A Mammoth with nobody in it, waiting ({@code t} negative) or on its way out. */
	public static void alone(SuitRig rig, float open, float t) {
		float[] v = new float[Choreo.SIZE];
		(t < 0 ? Choreo.WAITING : Choreo.LEAVING).get(t, v);
		rig.settled();
		rig.relax(SuitType.MK_44);
		posture(rig, SuitType.MK_44, v, 1);
		Mech.open(rig, open);
		rig.faceplate = open;
	}

	/** A suit nobody is in: upright, a little apart, just as it stands when its wearer has stepped out. */
	public static void standing(SuitRig rig, SuitType suit, float headPitch, float headYaw, float breath) {
		float[] v = new float[Choreo.SIZE];
		Choreo.of(SHELL).machine().get(Sequence.STAND, v);
		v[Choreo.HEAD] = headPitch;
		v[Choreo.HEAD + 1] = headYaw;
		v[Choreo.LEAN] += breath * .004f;
		v[Choreo.RIGHT + 2] += breath * .008f;
		v[Choreo.LEFT + 2] -= breath * .008f;
		rig.settled();
		rig.relax(suit);
		posture(rig, suit, v, 1);
	}

	/** The Mammoth beside its pilot. @param t ticks since they began to climb out, negative: long ago */
	public static void parked(SuitRig rig, float open, float t, float headPitch, float headYaw) {
		float[] v = new float[Choreo.SIZE];
		if (t < 0) Choreo.WAITING.get(t, v);
		else Choreo.STAYING.get(t, v);
		v[Choreo.HEAD] += headPitch * (1 - open);
		v[Choreo.HEAD + 1] += headYaw * (1 - open);
		rig.settled();
		rig.relax(SuitType.MK_44);
		posture(rig, SuitType.MK_44, v, 1);
		Mech.open(rig, open);
		rig.faceplate = open;
	}

	/** The suit that has come on its own: in the air, on one knee, on its feet, open - and from then on around its wearer. */
	private void canopy(PlayerEntity p, float t, float delta) {                // t: moment of the canopy timetable
		float in = Track.smooth(Sequence.INSIDE - 1, Sequence.INSIDE + 6, t), own = Mech.own(p);
		if (in < 1) {
			script.machine().get(t, mv);
			posture(rig, d.suit(), mv, 1 - in);
			Vec3d at = d.anchor().subtract(p.getLerpedPos(delta)).add(sky(t));
			float s = 1 - Track.ramp(0, Sequence.TOUCH, t), tilt = 1.35f * Track.smooth(.16f, .62f, s) - .28f * Track.bump(Sequence.TOUCH - 15, Sequence.TOUCH + 1, t);
			Matrix4f stand = SuitRig.stand(at.x, at.y, at.z, d.yaw(), own).translate(0, .75f, 0).rotateX(tilt).translate(0, -.75f, 0);
			rig.base = SuitRig.stand(0, 0, 0, MathHelper.lerpAngleDegrees(delta, p.prevBodyYaw, p.bodyYaw), own).invert().mul(stand);
			if (in > 0) rig.base.lerp(new Matrix4f(), in);
		}
		rig.calves = canopyThrust(t);
		if (t < Sequence.TOUCH + 4) rig.flaps = 1 - Track.smooth(Sequence.TOUCH, Sequence.TOUCH + 4, t);
		for (SuitSlot s : SuitSlot.VALUES) {
			float late = s == SuitSlot.CHEST ? 0 : s == SuitSlot.HELMET ? 5 : s.isArm() ? 3 : 2;
			rig.open[s.ordinal()] = Track.Ease.BACK.at(Track.ramp(Sequence.STAND + 2 + late, Sequence.STAND + 12 + late, t)) * (1 - Track.Ease.SMOOTH.at(book.settle(s, t)));
		}
	}

	/** Where the called suit is in the air, blocks from its landing place. */
	private Vec3d sky(float t) {
		float s = 1 - Track.ramp(0, Sequence.TOUCH, t);
		return ahead().multiply(-66 * s * s).add(0, 30 * s * (.42 + .58 * s), 0);
	}

	private static float canopyThrust(float t) {
		return t > Sequence.TOUCH + 1 ? 0 : .75f + .5f * Track.smooth(Sequence.TOUCH - 16, Sequence.TOUCH - 9, t) - 1.25f * Track.smooth(Sequence.TOUCH - 1, Sequence.TOUCH + 1, t);
	}

	// ------------------------------------------------------------------ parts that fly on their own

	private static final float[] BEARING = {-48, 52, -82, -34, 8, 78, -66, 38, 104, 168, 14}, RISE = {16, 20, 12, 26, 22, 30, 34, 10, 18, 42, 24};

	/** Chooses for each part a direction from which nothing is in its way; the bay it was stored in, if that is near. */
	private void course(PlayerEntity p) {
		start = new Vector3f[book.flights.size()];
		Vec3d eye = d.anchor().add(0, 1.2, 0), home = Vec3d.ofCenter(d.site()).subtract(eye);
		float base = home.horizontalLength() < 5 ? 0 : MathHelper.wrapDegrees((float) Math.toDegrees(MathHelper.atan2(-home.x, home.z)) - d.yaw());
		for (int n = 0; n < start.length; n++) {
			double best = 0;
			for (int j = 0; j < 7 && best < 27; j++) {
				SuitSlot s = book.flights.get(n).slot();                      // nothing has to cross the body on its way: a left part comes from the left
				float bearing = s == SuitSlot.HELMET || s == SuitSlot.CHEST ? BEARING[n % 11] : Math.abs(BEARING[n % 11]) * side(s);
				float az = base + bearing * (base == 0 ? 1 : .5f) + (j % 2 == 0 ? 1 : -1) * (j + 1) / 2 * 34, up = Math.min(80, RISE[n % 11] + j * 9);
				Vec3d dir = Vec3d.fromPolar(-up, d.yaw() + az);
				HitResult hit = p.getWorld().raycast(new RaycastContext(eye, eye.add(dir.multiply(30)), RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, p));
				double far = Math.max(1.5, hit.getPos().distanceTo(eye) - .8);
				if (far < best + 1) continue;
				best = far;
				float x = az * MathHelper.RADIANS_PER_DEGREE, y = up * MathHelper.RADIANS_PER_DEGREE, k = (float) far * 16 / BODY;
				start[n] = new Vector3f(-MathHelper.sin(x) * MathHelper.cos(y) * k, -MathHelper.sin(y) * k, -MathHelper.cos(x) * MathHelper.cos(y) * k);
			}
		}
	}

	private static Vector3f middle(Sequence.Flight f) {
		boolean left = f.slot() == SuitSlot.LEFT_ARM || f.slot() == SuitSlot.LEFT_LEG;
		float s = left ? 1 : -1;
		return switch (f.slot()) {
			case HELMET -> f.half() == 0 ? new Vector3f(0, -4.2f, 0) : new Vector3f(0, -3.6f, -4);
			case CHEST -> new Vector3f(0, 5.5f, 0);
			case LEFT_ARM, RIGHT_ARM -> new Vector3f(s * 6, f.half() == 0 ? 2.8f : 9, 0);
			default -> new Vector3f(s * 2, f.half() == 0 ? 15 : 21, 0);
		};
	}

	/** How far a part still is from its limb, model units: a wide curve that ends in a straight run from the outside. */
	private Vector3f course(Sequence.Flight f, int n, float r) {
		float q = Track.ramp(f.depart(), f.arrive(), r);
		if (q >= 1) return new Vector3f();
		if (f.slot() == SuitSlot.HELMET && f.half() == 1) {                    // the mask stops in front of the face, looks at its owner, then comes home
			float near = Track.Ease.OUT.at(Track.ramp(0, .52f, q)), dash = Track.Ease.IN.at(Track.ramp(.86f, 1, q)), hold = Track.bump(.5f, .9f, q);
			Vector3f wait = new Vector3f(1.5f * MathHelper.sin(r * .16f) * hold, -1 + 1.2f * MathHelper.sin(r * .21f) * hold, -21 - 3 * hold);
			return new Vector3f(start[n]).lerp(wait, near).mul(1 - dash);
		}
		float side = f.slot() == SuitSlot.LEFT_ARM || f.slot() == SuitSlot.LEFT_LEG ? 1 : -1, e = (float) Math.pow(q, 1.15), o = 1 - e;
		Vector3f in = switch (f.slot()) {
			case CHEST -> new Vector3f(0, -4, -62);
			case HELMET -> new Vector3f(6, -30, 34);
			case LEFT_ARM, RIGHT_ARM -> f.half() == 1 ? new Vector3f(side * 24, 6, -46) : new Vector3f(side * 50, -12, 8);
			default -> f.half() == 1 ? new Vector3f(side * 34, 1, -34) : new Vector3f(side * 16, 7, -46);   // below the hands
		};
		Vector3f bow = new Vector3f(start[n]).mul(.42f).add(MathHelper.sin(n * 2.4f) * 60, -46 - 20 * MathHelper.cos(n * 1.7f), MathHelper.cos(n * 2.4f) * 60);
		if (f.slot().isArm() || f.slot().isLeg()) bow.x = side * Math.max(58, Math.abs(bow.x));      // and stays there
		float low = f.slot().isLeg() ? 12 : 4;
		Vector3f out = new Vector3f(start[n]).mul(o * o * o).add(bow.mul(3 * o * o * e)).add(in.mul(3 * o * e * e));
		out.y = Math.min(out.y, low);                                          // not through the floor
		return out;
	}

	/** Middle of a part right now, model units. */
	private Vector3f place(Sequence.Flight f, int n, float r) {
		return rig.limb(f.slot(), new Matrix4f()).transformPosition(middle(f)).add(course(f, n, r));
	}

	private void pieces(float r) {
		Arrays.fill(rig.hide, true);
		Arrays.fill(rig.hide2, true);
		for (int n = 0; n < start.length; n++) {
			Sequence.Flight f = book.flights.get(n);
			int i = f.slot().ordinal();
			boolean main = f.half() == 0;
			(main ? rig.hide : rig.hide2)[i] = r < f.depart();
			float raw = Math.min(MeshRenderer.TAIL, Math.max(0, (r - f.arrive()) / (f.lock() - f.arrive()))), q = Track.ramp(f.depart(), f.arrive(), r), spin = 1 - Track.smooth(.42f, .93f, q);
			if (f.slot() == SuitSlot.HELMET && !main) spin = 1 - Track.smooth(.2f, .5f, q);
			Vector3f c = middle(f), o = course(f, n, r);
			Matrix4f m = new Matrix4f().translation(o).mul(rig.limb(f.slot(), b)).translate(c).rotateXYZ(spin * (4.5f + n % 3), spin * (3.5f - n % 4), spin * (n % 2 == 0 ? 5 : -5)).translate(-c.x, -c.y, -c.z);
			float open = f.slot() == SuitSlot.HELMET && !main ? 0 : Track.smooth(.45f, .8f, q) * (1 - Track.smooth(.05f, f.slot() == SuitSlot.CHEST ? .6f : .5f, raw));
			if (main) {
				rig.carry[i] = m;
				rig.settle[i] = raw;
				rig.open[i] = open;
			} else {
				rig.carry2[i] = m;
				rig.settle2[i] = raw;
				rig.open2[i] = open;
			}
			if (f.slot() == SuitSlot.CHEST) {                                  // splits in the air, the back plate goes on over the wearer's head
				float apart = Track.smooth(.34f, .74f, q);
				rig.hide2[i] = rig.hide[i];
				rig.clamp = true;
				rig.splitZ = Math.max(0, -2 * o.z) * apart;
				rig.splitY = -26 * Track.bump(.34f, .8f, q);
			}
			rig.way[i] = f.slot() == SuitSlot.CHEST ? 0 : f.slot().isArm() ? 1 : 3;
		}
		rig.faceplate = 0;
	}

	/** Folded up inside the suitcase, each part in the half it comes out of. */
	private void packed(SuitSlot s, float r) {
		int i = s.ordinal();
		Matrix4f m = rig.carry[i];
		Vector3f c = centre(s, d.suit());
		float side = c.x > 0 ? 1 : -1, gap = prop[Prop.GAP];
		switch (s) {
			case CHEST -> {
				m.translation(prop[0], prop[1], prop[2] + 1).scale(.30f).translate(-c.x, -c.y, -c.z);
				rig.spreadX[i] = (3.6f + gap) / .30f;
			}
			case LEFT_ARM, RIGHT_ARM -> {
				m.translation(prop[0] + side * (3.9f + gap), prop[1], prop[2]).scale(.34f).translate(-c.x, -c.y, -c.z);
				rig.way[i] = 1;                                              // it runs up from the hand to the shoulder
			}
			// under the breast plate, once that is on; runs down to the soles
			case LEFT_LEG, RIGHT_LEG -> {
				rig.way[i] = 2;
				m.translation(side * 1.6f, prop[1] + 3.2f + 4 * Track.smooth(80, 94, r), prop[2] + 1 + Track.smooth(66, 86, r) * 3).scale(.28f).translate(-c.x, -c.y, -c.z);
			}
			case HELMET -> {
				rig.way[i] = 1;
				m.translation(0, prop[1] - 1 - 3 * Track.smooth(84, 120, r), prop[2] + 1 + Track.smooth(66, 90, r) * 7).scale(.32f).translate(-c.x, -c.y, -c.z);
			}
		}
	}

	// ------------------------------------------------------------------ the wearer

	private float weight(float t) {
		float out = 1 - Track.smooth(seq.end - 9, seq.end, t);
		return switch (d.kind()) {
			case FOLD -> Track.smooth(0, 6, t);
			case HAND_CASE, RETURN, STEP_OUT -> Track.smooth(0, 6, t) * out;
			case HEAVY_OUT, HEAVY_STAY -> out;
			case STEP_IN -> Track.smooth(0, 8, t) * out;
			case CANOPY, PREHENSILE -> Track.smooth(0, 8, t) * out;
			default -> Track.smooth(Math.max(0, seq.ready - 9), seq.ready, t) * out;
		};
	}

	/** Every component that locks can be felt. {@code sided}: which side it is on */
	private float jolt(float t, boolean sided) {
		float sum = 0;
		if (backwards()) return 0;
		if (flying()) {
			for (Sequence.Flight f : book.flights) {
				float u = t - f.lock();
				if (u >= 0 && u <= 14) sum += (float) Math.exp(-u * .42f) * MathHelper.sin(u * 1.5f) * .8f * (sided ? side(f.slot()) : 1);
			}
			return sum;
		}
		for (Sequence.Step s : book.steps) {
			float u = t - s.lock();
			if (u < 0 || u > 14) continue;
			sum += (float) Math.exp(-u * .38f) * MathHelper.sin(u * 1.5f) * (seq.style == Sequence.Style.INDUSTRIAL ? 1.7f : 1) * (sided ? side(s.slot()) : 1);
		}
		return sum;
	}

	private static float side(SuitSlot s) {
		return s == SuitSlot.LEFT_ARM || s == SuitSlot.LEFT_LEG ? -1 : s.isArm() || s.isLeg() ? 1 : 0;
	}

	/** Turns an armour that stands by itself into the posture {@code v}. */
	private static void posture(SuitRig r, SuitType suit, float[] v, float w) {
		Matrix3f turn = new Matrix3f().rotationZYX(v[Choreo.SWAY], v[Choreo.TWIST], v[Choreo.LEAN]);
		Vector3f hips = new Vector3f(0, 12 + v[Choreo.DROP], v[Choreo.SHIFT]), neck = turn.transform(new Vector3f(0, -12, 0)).add(hips), left = turn.transform(new Vector3f(5, -10, 0)).add(hips), right = turn.transform(new Vector3f(-5, -10, 0)).add(hips);
		r.put(SuitSlot.HELMET, neck.x, neck.y, neck.z, v[Choreo.HEAD], v[Choreo.HEAD + 1], v[Choreo.HEAD + 2], w);
		r.put(SuitSlot.CHEST, neck.x, neck.y, neck.z, v[Choreo.LEAN], v[Choreo.TWIST], v[Choreo.SWAY], w);
		r.put(SuitSlot.RIGHT_ARM, right.x, right.y, right.z, v[Choreo.RIGHT], v[Choreo.RIGHT + 1], v[Choreo.RIGHT + 2], w);
		r.put(SuitSlot.LEFT_ARM, left.x, left.y, left.z, v[Choreo.LEFT], v[Choreo.LEFT + 1], v[Choreo.LEFT + 2], w);
		r.put(SuitSlot.RIGHT_LEG, -1.9f, hips.y, hips.z, v[Choreo.RIGHT_LEG], v[Choreo.RIGHT_LEG + 1], v[Choreo.RIGHT_LEG + 2], w);
		r.put(SuitSlot.LEFT_LEG, 1.9f, hips.y, hips.z, v[Choreo.LEFT_LEG], v[Choreo.LEFT_LEG + 1], v[Choreo.LEFT_LEG + 2], w);
		for (int i = 0; i < 2; i++) {
			r.elbow[i] = v[Choreo.ELBOW + i] * w;
			r.knee[i] = v[Choreo.KNEE + i] * w;
			r.ankle[i] = 0;
		}
		r.squat(suit, v[Choreo.SQUAT] * w);
	}

	/** Bends the player model. Called after everything else has had its say about the limbs. */
	public void pose(PlayerEntityModel<?> m, float delta, float age, float headYaw, float headPitch) {
		float t = time(delta), r = reel(t), w = weight(t);
		script.body().get(d.kind().isCase() ? r : t, v);
		float jolt = heavy() ? 0 : jolt(t, false), knock = heavy() ? 0 : jolt(t, true);
		float lean = v[Choreo.LEAN] + jolt * .035f, twist = v[Choreo.TWIST] + knock * .05f, sway = v[Choreo.SWAY] + knock * .045f, drop = v[Choreo.DROP] + Math.abs(jolt) * .35f, breath = MathHelper.sin(age * .09f) * .012f;
		Matrix3f turn = new Matrix3f().rotationZYX(sway * w, twist * w, lean * w);
		Vector3f hips = new Vector3f(0, 12 + drop * w, v[Choreo.SHIFT] * w), neck = turn.transform(new Vector3f(0, -12, 0)).add(hips);
		Vector3f left = turn.transform(new Vector3f(5, -10, 0)).add(hips), right = turn.transform(new Vector3f(-5, -10, 0)).add(hips);
		if (line()) {                                                           // arms stretched out to the sides: the shoulders drop, or their plates would be in the cheeks
			float raise = Track.smooth(.8f, 1.35f, v[Choreo.RIGHT + 2]);
			right.add(-1.2f * raise, 1.9f * raise, 0);
			raise = Track.smooth(.8f, 1.35f, -v[Choreo.LEFT + 2]);
			left.add(1.2f * raise, 1.9f * raise, 0);
		}
		body(m.body, neck, lean, twist, sway, w);
		float look = v[Choreo.LOOK], yaw = MathHelper.clamp(MathHelper.wrapDegrees(headYaw), -72, 72) * MathHelper.RADIANS_PER_DEGREE, pitch = headPitch * MathHelper.RADIANS_PER_DEGREE;
		body(m.head, neck, v[Choreo.HEAD] + pitch * look - jolt * .05f, v[Choreo.HEAD + 1] + yaw * look, v[Choreo.HEAD + 2], w);
		if (w < 1) m.head.yaw = MathHelper.clamp(m.head.yaw, -1.3f, 1.3f);
		body(m.rightArm, right, v[Choreo.RIGHT] - jolt * .04f, v[Choreo.RIGHT + 1], v[Choreo.RIGHT + 2] + breath + Math.abs(jolt) * .05f, w);
		body(m.leftArm, left, v[Choreo.LEFT] - jolt * .04f, v[Choreo.LEFT + 1], v[Choreo.LEFT + 2] - breath - Math.abs(jolt) * .05f, w);
		if (!backwards() && !heavy()) {
			if (d.has(SuitSlot.CHEST) && !d.kind().isShell()) {   // chin up, the breast plate reaches up to it
				float arrive = seq.step(SuitSlot.CHEST).arrive(), k = w * Track.smooth(arrive - 8, arrive - 1, d.kind().isCase() ? r : t);
				m.head.pitch -= k * Math.max(0, m.head.pitch - .22f);
			}
			m.rightArm.roll = below(m, m.rightArm, SuitSlot.RIGHT_ARM, t);
			m.leftArm.roll = below(m, m.leftArm, SuitSlot.LEFT_ARM, t);
		}
		// walking into the open suit is done by the ordinary walk cycle
		float step = !d.kind().isShell() ? w : w * (1 - (d.kind() == Deployment.Kind.STEP_IN ? 1 : Track.smooth(Sequence.OPENED - 4, Sequence.OPENED, r)) * (1 - Track.smooth(book.ready - 3, book.ready + 2, r)));
		body(m.rightLeg, new Vector3f(-1.9f, hips.y, hips.z), v[Choreo.RIGHT_LEG], v[Choreo.RIGHT_LEG + 1], v[Choreo.RIGHT_LEG + 2], step);
		body(m.leftLeg, new Vector3f(1.9f, hips.y, hips.z), v[Choreo.LEFT_LEG], v[Choreo.LEFT_LEG + 1], v[Choreo.LEFT_LEG + 2], step);
		if (Director.headless && Deployment.of(MinecraftClient.getInstance().player) == d) {   // seen from inside: hold the hand up while it is being armoured
			present(m.rightArm, SuitSlot.RIGHT_ARM, right, t, pitch, 1);
			present(m.leftArm, SuitSlot.LEFT_ARM, left, t, pitch, -1);
		}
		if (d.kind().isCase()) {
			Prop.at(r, caseTurn, prop);
			reach(m.rightArm, Prop.hand(prop, false, r), Prop.grip(false, r) * w);
			reach(m.leftArm, Prop.hand(prop, true, r), Prop.grip(true, r) * w);
		}
	}

	private static final float PAD = .95f;

	/** An arm in armour cannot be raised as far as a bare one: the shoulder plate would go through the cheek. */
	private float below(PlayerEntityModel<?> m, ModelPart arm, SuitSlot s, float t) {
		if (!d.has(s) || d.kind().isShell()) return arm.roll;
		float arrive = seq.step(s).arrive();
		for (Sequence.Flight f : seq.flights) if (f.slot() == s && f.half() == 0) arrive = f.arrive();
		float k = Track.smooth(arrive - 9, arrive - 1, d.kind().isCase() ? reel(t) : t) * weight(t) * Track.smooth(-1.7f, -1.1f, arm.pitch);   // not when the hand is held up before the face
		if (k <= 0 || pad(m.head, arm, s, 1) <= PAD) return arm.roll;
		float low = 0, high = 1;
		for (int i = 0; i < 7; i++) {
			float mid = (low + high) / 2;
			if (pad(m.head, arm, s, mid) > PAD) high = mid;
			else low = mid;
		}
		return arm.roll * (1 - k + k * low);
	}

	/** How deep the top of a shoulder plate would be in the head, pixels, with {@code roll} times the roll of the arm. */
	private static float pad(ModelPart head, ModelPart arm, SuitSlot s, float roll) {
		Matrix4f m = new Matrix4f().rotationZYX(head.roll, head.yaw, head.pitch).invert().translate(arm.pivotX - head.pivotX, arm.pivotY - head.pivotY, arm.pivotZ - head.pivotZ).rotateZYX(arm.roll * roll, arm.yaw, arm.pitch);
		float side = s == SuitSlot.LEFT_ARM ? 1 : -1, most = 0;
		Vector3f p = new Vector3f();
		for (int i = -4; i <= 8; i++) for (int j = 0; j <= 4; j++) {               // its top and, before that, its inner side
			m.transformPosition(p.set(side * (-1.9f + 5.8f * Math.max(i, 0) / 8), -2.5f - Math.min(i, 0) * .8f, -2.9f + 5.8f * j / 4));
			most = Math.max(most, Math.min(4 - Math.abs(p.x), Math.min(4 - Math.abs(p.y + 4), 4 - Math.abs(p.z))));
		}
		return most;
	}

	private void present(ModelPart arm, SuitSlot s, Vector3f at, float t, float pitch, float side) {
		if (!d.has(s) || backwards() || heavy() || d.kind().isShell()) return;
		float arrive = seq.step(s).arrive(), lock = seq.step(s).lock();
		for (Sequence.Flight f : seq.flights) if (f.slot() == s && f.half() == 1) {
			arrive = f.arrive() - 6;
			lock = f.lock();
		}
		float k = Track.smooth(arrive + (d.kind().isCase() ? 8 : -2), arrive + (d.kind().isCase() ? 17 : 7), t) * (1 - Track.smooth(lock + 5, lock + 15, t));
		body(arm, at, MathHelper.clamp(pitch, -.5f, 1) - 1.24f, side * (line() ? .42f : -.16f), 0, k);
	}

	private static void body(ModelPart p, Vector3f at, float pitch, float yaw, float roll, float w) {
		p.pivotX += (at.x - p.pivotX) * w;
		p.pivotY += (at.y - p.pivotY) * w;
		p.pivotZ += (at.z - p.pivotZ) * w;
		p.pitch += (pitch - p.pitch) * w;
		p.yaw += (yaw - p.yaw) * w;
		p.roll += (roll - p.roll) * w;
	}

	/** Turns an arm so that the hand points at a place. */
	private static void reach(ModelPart arm, Vector3f to, float w) {
		if (w <= .001f) return;
		Vector3f dir = new Vector3f(to).sub(arm.pivotX, arm.pivotY, arm.pivotZ).normalize();
		float pitch = -(float) Math.acos(MathHelper.clamp(dir.y, -1, 1)), yaw = (float) Math.atan2(-dir.x, -dir.z);
		if (yaw > 2.4f) yaw -= MathHelper.TAU;
		// via a matrix, because near the vertical yaw and roll are the same thing
		Matrix3f from = new Matrix3f().rotationZYX(arm.roll, arm.yaw, arm.pitch), goal = new Matrix3f().rotationZYX(0, yaw, pitch);
		org.joml.Quaternionf q = from.getNormalizedRotation(new org.joml.Quaternionf()).slerp(goal.getNormalizedRotation(new org.joml.Quaternionf()), w);
		Vector3f e = q.getEulerAnglesZYX(new Vector3f());
		arm.pitch = e.x;
		arm.yaw = e.y;
		arm.roll = e.z;
	}

	/** Where the pilot's eyes are, for the view from inside: leaning over moves them. */
	public Vec3d eyes(PlayerEntity p, float delta) {
		float t = time(delta), w = weight(t), own = Mech.own(p);
		script.body().get(d.kind().isCase() ? reel(t) : t, v);
		float lean = v[Choreo.LEAN] * w, drop = v[Choreo.DROP] * w, size = own * BODY / 16, up = (24 - 12 - drop + 12 * MathHelper.cos(lean) + 4.4f) * size + lift(t) * own, ahead = (12 * MathHelper.sin(lean) + 3.4f) * size;
		float yaw = MathHelper.lerpAngleDegrees(delta, p.prevBodyYaw, p.bodyYaw) * MathHelper.RADIANS_PER_DEGREE;
		return p.getLerpedPos(delta).add(-MathHelper.sin(yaw) * ahead, up, MathHelper.cos(yaw) * ahead);
	}

	float[] camera(float delta) {
		script.camera().get(d.kind().isCase() ? reel(time(delta)) : time(delta), cam);
		return cam;
	}

	// ------------------------------------------------------------------ drawing

	/** Model units of the wearer, standing upright, to the world. */
	private Vec3d world(Vector3f m) {
		double k = BODY / 16;
		Vec3d f = ahead();
		return d.anchor().add(f.multiply(-m.z * k)).add(new Vec3d(-f.z, 0, f.x).multiply(-m.x * k)).add(0, (24.016 - m.y) * k, 0);
	}

	/** Components, suitcase and lights, in the space of the player model. */
	public void draw(MatrixStack matrices, VertexConsumerProvider buffers, int light, float delta, float age, MeshRenderer.View view, boolean headless) {
		float t = time(delta), r = reel(t);
		SuitType mask = rig.type[0];
		if (headless && (heavy() || rig.settle[0] > 0 && !flying() || flying() && half(SuitSlot.HELMET, 0, t) > 0)) rig.type[0] = null;
		if (flying() && view == MeshRenderer.View.WORLD) for (int n = 0; n < start.length; n++) if (inFace(matrices, book.flights.get(n), n, r)) (book.flights.get(n).half() == 0 ? rig.hide : rig.hide2)[book.flights.get(n).slot().ordinal()] = true;
		rig.draw(matrices, buffers, light, OverlayTexture.DEFAULT_UV, view);
		rig.type[0] = mask;
		if (d.kind().isCase() && r >= Sequence.GRAB && r < 104) Prop.draw(prop, r, matrices, buffers, light, view);
		if (view != MeshRenderer.View.WORLD) return;
		Matrix4f body = rig.type[1] == null || rig.hide[1] ? null : rig.bone(matrices, SuitSlot.CHEST, "body");
		float glow = rig.power, burst = backwards() ? -1 : lit(t);
		SuitType s = d.suit();
		if (body != null && glow > .05f) {
			float flash = burst >= 0 ? (float) Math.exp(-burst * .16f) : 0, big = s == SuitType.MK_44 ? .65f : .32f;
			Fx.halo(buffers, body, 0, SuitRig.reactorY(s), SuitRig.reactorZ(s), big * (1 + flash * 2.6f), s.thrusterColor, Math.min(1, glow * (.45f + flash)));
			if (flash > .05f) Fx.halo(buffers, body, 0, SuitRig.reactorY(s), SuitRig.reactorZ(s), .16f + flash * .3f, 0xFFFFFF, flash);
		}
		if (d.kind() == Deployment.Kind.CANOPY && t < Sequence.TOUCH + 1) jets(rig, matrices, buffers, s, canopyThrust(t), age);
		if (flying()) trails(matrices, buffers, r, age);
	}

	/** Flames under both boots and both palms of an armour that flies by itself. */
	public static void jets(SuitRig rig, MatrixStack matrices, VertexConsumerProvider buffers, SuitType s, float thrust, float age) {
		if (thrust < .03f) return;
		boolean big = s == SuitType.MK_44;
		for (int i = 0; i < 2; i++) {
			boolean left = i == 0;
			Matrix4f shin = rig.bone(matrices, left ? SuitSlot.LEFT_LEG : SuitSlot.RIGHT_LEG, left ? "left_shin" : "right_shin"), hand = rig.bone(matrices, left ? SuitSlot.LEFT_ARM : SuitSlot.RIGHT_ARM, left ? "left_forearm" : "right_forearm");
			if (shin != null) {
				Fx.flame(buffers, shin, SuitRig.bootX(s, left), SuitRig.bootY(s), 0, big ? 1.9f : 1.05f, (big ? 19 : 14) * Math.min(1.2f, thrust), s.thrusterColor, Math.min(1, thrust), age + i * 7);
				Fx.halo(buffers, shin, SuitRig.bootX(s, left), SuitRig.bootY(s) + .6f, 0, big ? .6f : .4f, s.thrusterColor, Math.min(1, thrust) * .8f);
			}
			if (hand != null) {
				Fx.flame(buffers, hand, SuitRig.palmX(s, left), SuitRig.palmY(s), 0, big ? 1.3f : .62f, (big ? 11 : 7) * thrust, s.thrusterColor, Math.min(1, thrust) * .8f, age + 3 + i * 8);
				Fx.halo(buffers, hand, SuitRig.palmX(s, left), SuitRig.palmY(s) + .5f, 0, big ? .34f : .2f, s.thrusterColor, Math.min(1, thrust) * .6f);
			}
		}
	}

	/** A part that passes right in front of the lens would be all there is to see. */
	private boolean inFace(MatrixStack matrices, Sequence.Flight f, int n, float r) {
		return r > f.depart() && r < f.arrive() && matrices.peek().getPositionMatrix().transformPosition(place(f, n, r).div(16)).lengthSquared() < 1.05f;
	}

	private void trails(MatrixStack matrices, VertexConsumerProvider buffers, float r, float age) {
		Matrix4f at = matrices.peek().getPositionMatrix();
		int rgb = d.suit().thrusterColor;
		for (int n = 0; n < start.length; n++) {
			Sequence.Flight f = book.flights.get(n);
			if (r <= f.depart() || r >= f.arrive() + 5 || inFace(matrices, f, n, r)) continue;
			float q = Track.ramp(f.depart(), f.arrive(), r), on = Track.smooth(0, .12f, q) * (1 - Track.smooth(f.arrive() - 1, f.arrive() + 5, r)), big = f.slot() == SuitSlot.CHEST ? 1.6f : 1;
			Vector3f here = place(f, n, r), before = place(f, n, r - 1), back = new Vector3f(before).sub(here);
			boolean hover = f.slot() == SuitSlot.HELMET && f.half() == 1 && back.length() < 2;
			int k = 10;
			Vec3d[] p = new Vec3d[k];
			float[] width = new float[k], alpha = new float[k];
			for (int j = 0; j < k; j++) {
				Vector3f c = place(f, n, Math.max(f.depart(), r - (k - 1 - j) * .9f)).div(16);
				at.transformPosition(c);
				p[j] = new Vec3d(c.x, c.y, c.z);
				float u = j / (k - 1f);
				width[j] = (.03f + .10f * u) * big;
				alpha[j] = on * u * u * .8f;
			}
			if (!hover) Fx.trail(buffers, p, width, alpha, rgb);
			if (r < f.arrive()) {
				Matrix4f m = new Matrix4f(at).scale(1 / 16f).translate(here);
				if (hover || back.lengthSquared() < 1e-4f) back.set(0, 1, 0);
				m.rotate(new Quaternionf().rotationTo(new Vector3f(0, 1, 0), back.normalize()));
				Fx.flame(buffers, m, 0, 1.6f * big, 0, .8f * big, (hover ? 4 : 9) * big, rgb, on, age + n * 5);
				Fx.halo(buffers, m, 0, 2 * big, 0, .30f * big, rgb, on * .85f);
			}
		}
	}

	/** Where a component of a gantry suit-up is right now, in pixels of the gantry model; for the arm that carries it. */
	public Vector3f held(SuitSlot s) {
		Vector3f c = centre(s, d.suit());
		Matrix4f m = rig.carry[s.ordinal()];
		if (m != null && rig.settle[s.ordinal()] < .3f) m.transformPosition(c);
		else rig.limb(s, new Matrix4f()).transformPosition(c);
		return pixels(c);
	}

	/** Model pixels of the wearer to pixels of the gantry they stand on. */
	public static Vector3f pixels(Vector3f c) {
		return c.set(c.x * BODY, 7.4f + BODY * (24.016f - c.y), -c.z * BODY);
	}

	/** Suitcase in the wearer's hands: centre x y z, half the distance between its halves, turn, tilt, size, how far the halves face outwards. */
	static final class Prop {
		static final int SIZE = 9, GAP = 3, YAW = 4, TILT = 5, SCALE = 6, FAN = 7, HANDLE = 8;
		/** half width and height in model pixels */
		private static final float W = 7 / BODY, H = 5.3f / BODY;
		private static final Track PATH = new Track()
				.key(Sequence.GRAB, Track.Ease.LINEAR, 0, 24 - H, -10.6f, 0, 1, 0, 1, 0, 0)
				.key(27, Track.Ease.IN, -.6f, 23 - H, -10.4f, 0, .85f, 0, 1, 0, 0)
				.key(34, Track.Ease.OUT, -5.4f, 16.5f, -6.2f, 0, .1f, .12f, 1, 0, 0)
				.key(44, Track.Ease.SMOOTH, 0, 6.4f, -8.2f, 0, 0, 0, 1, 0, 0)
				.key(Sequence.OPEN - 1, Track.Ease.SMOOTH, 0, 6.2f, -7.6f, 0, 0, 0, 1, 0, 1)
				.key(Sequence.OPEN + 4, Track.Ease.BACK, 0, 5.4f, -7.2f, 1.4f, 0, 0, 1, .08f, 1)
				.key(64, Track.Ease.SMOOTH, 0, 4.2f, -4.8f, 6.6f, 0, 0, 1, .5f, 1)
				.key(84, Track.Ease.LINEAR, 0, 4.2f, -4.6f, 6.6f, 0, 0, .92f, .55f, 1)
				.key(103, Track.Ease.SMOOTH, 0, 5, 0, .4f, 0, 0, .05f, 0, 1);

		static void at(float r, float turn, float[] out) {
			PATH.get(Math.max(Sequence.GRAB, r), out);
			out[YAW] *= turn;
		}

		static float grip(boolean left, float r) {
			return left ? Track.smooth(35, 44, r) * (1 - Track.smooth(88, 104, r)) : Track.smooth(10, 21, r) * (1 - Track.smooth(88, 104, r));
		}

		/** Handle first, later the outer edges of the two halves. */
		static Vector3f hand(float[] p, boolean left, float r) {
			float edge = left ? 1 : Track.smooth(35, 43, r), side = left ? 1 : -1;
			Vector3f top = new Vector3f(p[0], p[1] - H - 1.2f, p[2]), rim = new Vector3f(p[0] + side * (W + p[GAP] - .4f), p[1] + .4f, p[2] + 1.2f);
			return top.lerp(rim, edge);
		}

		static void draw(float[] p, float r, MatrixStack matrices, VertexConsumerProvider buffers, int light, MeshRenderer.View view) {
			matrices.push();
			matrices.translate(p[0] / 16, p[1] / 16, p[2] / 16);
			matrices.multiply(RotationAxis.POSITIVE_Y.rotation(p[YAW]));
			matrices.multiply(RotationAxis.POSITIVE_X.rotation(MathHelper.PI + p[TILT]));
			matrices.scale(1 / BODY, 1 / BODY, 1 / BODY);
			matrices.translate(0, -5.3f / 16, 0);
			suitcase(matrices, buffers, light, view, p[GAP] * BODY, p[FAN], p[HANDLE], p[SCALE], Track.smooth(46, 50, r), 1 - Track.smooth(66, 80, r));
			matrices.pop();
		}
	}

	/**
	 * The case itself, standing on its base with the front towards +z.
	 *
	 * @param gap    distance of each half from the middle, pixels
	 * @param fan    halves turn their insides forward
	 * @param handle folded away
	 */
	public static void suitcase(MatrixStack matrices, VertexConsumerProvider buffers, int light, MeshRenderer.View view, float gap, float fan, float handle, float size, float latch, float core) {
		Mesh mesh = Meshes.get("mk_5_case");
		if (mesh == null) return;
		MeshPose p = mesh.pose();
		p.offset("half_left", gap, 0, 0).rotate("half_left", 0, fan, 0).scale("half_left", size, size, size);
		p.offset("half_right", -gap, 0, 0).rotate("half_right", 0, -fan, 0).scale("half_right", size, size, size);
		p.rotate("latch_left", 0, 0, -1.9f * latch).rotate("latch_right", 0, 0, 1.9f * latch);
		p.rotate("handle", -1.45f * handle, 0, 0).show("handle", size > .4f && handle < .98f);
		p.scale("strut_left", Math.max(.05f, gap), 1, 1).show("strut_left", gap > .05f && size > .5f).scale("strut_right", Math.max(.05f, gap), 1, 1).show("strut_right", gap > .05f && size > .5f);
		p.scale("core", Math.max(.02f, core), Math.max(.02f, core), Math.max(.02f, core)).show("core", core > .02f);
		MeshRenderer.draw(mesh, p, matrices, buffers, light, OverlayTexture.DEFAULT_UV, view, 1);
	}

	/** Is this the view out of the wearer's own eyes? */
	public static boolean inside() {
		MinecraftClient mc = MinecraftClient.getInstance();
		return mc.options.getPerspective() == Perspective.FIRST_PERSON;
	}
}
