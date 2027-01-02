package dev.orbitwright.client.suit;

import dev.orbitwright.client.cinema.Cinema;
import dev.orbitwright.registry.ModParticles;
import dev.orbitwright.registry.ModSounds;
import dev.orbitwright.suit.*;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;

/** Client animation state of one suited player: smooth blends driven by the synchronised loadout and flags. */
public final class SuitAnim {
	private static final Map<PlayerEntity, SuitAnim> ALL = new WeakHashMap<>();

	/**
	 * A value that follows its goal like something with weight on a well damped spring. It is worked out once per tick, and because its
	 * speed is known as well the pictures in between run through without a kink.
	 */
	public static final class Blend {
		private float now, last, speed, before;

		/** rate: the part of the way that is covered in one tick */
		public void to(float goal, float rate) {
			last = now;
			before = speed;
			float w = -2 * (float) Math.log(1 - rate), e = (float) Math.exp(-w), x = now - goal, k = speed + w * x;
			now = goal + (x + k) * e;
			speed = (speed - w * k) * e;
			if (Math.abs(goal - now) < .002f && Math.abs(speed) < .002f) {
				now = goal;
				speed = 0;
			}
		}

		public void step(float goal, float step) {
			last = now;
			now = now < goal ? Math.min(goal, now + step) : Math.max(goal, now - step);
			speed = before = now - last;
		}

		/** There at once, and standing still. */
		public void set(float value) {
			now = last = value;
			speed = before = 0;
		}

		/** A push: {@link #to} brings it back from there. */
		void kick(float by) {
			speed += by;
		}

		public float get(float delta) {
			return between(last, before, now, speed, delta);
		}

		/** The way from one place to the next that leaves with one speed and arrives with the other. */
		public static float between(float from, float leaving, float to, float arriving, float delta) {
			float e = delta * delta, f = e * delta;
			return from * (2 * f - 3 * e + 1) + leaving * (f - 2 * e + delta) + to * (3 * e - 2 * f) + arriving * (f - e);
		}

		public float now() {
			return now;
		}
	}

	/** what is worn; {@code under}: other armour that the pilot of a Mammoth wears inside it */
	public final SuitRig rig = new SuitRig(), under = new SuitRig();
	private final SuitType[] type = new SuitType[6];
	private final Blend[] reveal = {new Blend(), new Blend(), new Blend(), new Blend(), new Blend(), new Blend()};
	public final Blend fly = new Blend(), thrust = new Blend(), boost = new Blend(), tilt = new Blend(), side = new Blend(), aimLeft = new Blend(), aimRight = new Blend(), chargeLeft = new Blend(), chargeRight = new Blend(),
			corebeam = new Blend(), beam = new Blend(), faceplate = new Blend(), power = new Blend(), special = new Blend(), land = new Blend(), steer = new Blend();
	/** ice on the plates; how fast it melts */
	public final Blend ice = new Blend(), melt = new Blend();
	private float iceBefore;
	/** nanites: at rest, and the gesture that goes with putting them on */
	private final Blend still = new Blend(), gesture = new Blend(), pulse = new Blend(), playing = new Blend(), low = new Blend();
	/** how far armour makes use of its joints: not before it hides the limb in it, and no longer once it begins to open */
	private final Blend[] bend = {new Blend(), new Blend(), new Blend(), new Blend(), new Blend(), new Blend()};
	private final dev.orbitwright.client.mesh.Wear[] wear = new dev.orbitwright.client.mesh.Wear[6];
	/** the kick of a shot in the arm that fired it */
	public final Blend recoilLeft = new Blend(), recoilRight = new Blend();
	private static final int WAKE = 15;
	/** where the soles were in the last ticks, and how fast they were */
	private final Vec3d[][] wake = new Vec3d[2][WAKE];
	private final float[] rush = new float[WAKE];
	private int trailing;
	private int holdLeft, holdRight, lastFlags;
	private double stride;
	private boolean first = true, wasGround = true;
	/** the suit-up that is running, if any */
	@Nullable public Cinema cinema;

	/** How much of a nanotech suit is out while it is housed; how far the light runs that ends its forming. */
	private static final float HOUSED = .16f, PULSE = 34;

	/** Nanites hesitate, pour and settle: just over two seconds from the reactor to the crown of the head. */
	private static float pace(float reveal) {
		return .013f + .019f * MathHelper.sin(MathHelper.PI * reveal);
	}

	/** Liquid metal is heavier: it wells up, runs, and creeps the last bit. */
	private static float flow(float reveal) {
		return .009f + .017f * MathHelper.sin(MathHelper.PI * MathHelper.sqrt(reveal));
	}

	public static SuitAnim of(PlayerEntity player) {
		return ALL.computeIfAbsent(player, p -> new SuitAnim());
	}

	public static void tickAll(World world) {
		for (PlayerEntity p : world.getPlayers()) if (p instanceof AbstractClientPlayerEntity c) of(p).tick(c);
	}

	/** Is this limb fully enclosed, so the player's own body part need not be drawn. */
	public boolean covers(SuitSlot slot) {
		if (cinema != null) {
			if (cinema.covers(slot)) return true;
			if (cinema.owns(slot)) return false;
		}
		if (machine()) {                                              // the pilot sits behind the chest, nothing of them is in the limbs
			if (faceplate.now() > .02f || slot == SuitSlot.HELMET && type[0] != SuitType.MK_44) return false;
			slot = slot == SuitSlot.HELMET ? slot : SuitSlot.CHEST;
		}
		SuitType t = type[slot.ordinal()];
		if (!machine() && wear[slot.ordinal()] != null && wear[slot.ordinal()].through() && bend[slot.ordinal()].now() < .03f) return false;
		return t != null && Math.min(reveal[slot.ordinal()].now, reveal[slot.ordinal()].last) >= SuitRig.closedAt(t, slot);
	}

	/** Has the suit begun to close here: everything that sticks out of the skin has to go. */
	public boolean touches(SuitSlot slot) {
		if (cinema != null && cinema.touches(slot)) return true;
		if (machine()) return covers(slot);
		return type[slot.ordinal()] != null && reveal[slot.ordinal()].now() > 0;
	}

	/** Is there no place left for a cape? */
	public boolean cramped() {
		return touches(SuitSlot.CHEST) || machine() || cinema != null && cinema.lift(cinema.time(1)) > 0;
	}

	/** Inside a Mammoth, which is not being put on at the moment. */
	public boolean machine() {
		return type[1] == SuitType.MK_44 && reveal[1].now() > 0 && (cinema == null || !cinema.owns(SuitSlot.CHEST));
	}

	/** How far the player is lifted off the ground by the machine around them, blocks. */
	public float lift(PlayerEntity p, float delta) {
		float own = Mech.own(p), up = cinema == null ? 0 : cinema.lift(cinema.time(delta));
		return own * (up > 0 || !machine() ? up : Mech.seat(this) * ease(reveal[1].get(delta)));
	}

	/** The rig whose fist holds what the player holds, or null when it is their own hand. */
	@Nullable
	public SuitRig fist(boolean left) {
		SuitSlot s = left ? SuitSlot.LEFT_ARM : SuitSlot.RIGHT_ARM;
		if (cinema != null && cinema.owns(s)) return cinema.covers(s) && cinema.rig.type[s.ordinal()] != null ? cinema.rig : null;
		return rig.type[s.ordinal()] != null && (covers(s) || type[s.ordinal()] == SuitType.MK_44 && wears(s)) ? rig : null;
	}

	public boolean wears(SuitSlot slot) {
		return type[slot.ordinal()] != null && reveal[slot.ordinal()].now() > .3f;
	}

	public float reveal(SuitSlot slot, float delta) {
		return reveal[slot.ordinal()].get(delta);
	}

	public SuitType type(SuitSlot slot) {
		return type[slot.ordinal()];
	}

	/** How far the mask is up, whoever moves it. */
	public float mask() {
		return cinema != null && cinema.owns(SuitSlot.HELMET) ? cinema.faceplate(cinema.time(0)) : faceplate.now();
	}

	private void tick(AbstractClientPlayerEntity p) {
		if (first) low.set(p.isInSneakingPose() ? 1 : 0);
		else low.to(p.isInSneakingPose() ? 1 : 0, .42f);
		cinema = Cinema.of(p);
		SuitLoadout l = SuitLoadout.of(p);
		int flags = SuitFlag.flags(p);
		boolean retracted = SuitFlag.RETRACTED.in(flags), moving = false, closes = false;
		SuitType chestNow = l.type(SuitSlot.CHEST);
		// nanites come from the housing on the chest; if that has been there for long they start at the limb itself
		boolean flood = chestNow != null && (chestNow != type[1] || reveal[1].now() < .9f);
		for (SuitSlot s : SuitSlot.VALUES) {
			int i = s.ordinal();
			SuitType now = l.type(s);
			boolean nano = (now != null ? now : type[i]) != null && (now != null ? now : type[i]).has(Ability.NANOTECH);
			float goal = now == null ? 0 : retracted ? s == SuitSlot.CHEST ? HOUSED : 0 : 1;
			if (first || cinema != null && cinema.owns(s)) {                      // the sequence shows it, here it is simply there
				type[i] = now;
				reveal[i].set(goal);
				continue;
			}
			if (now != null && now != type[i]) {
				type[i] = now;                                  // a different component starts from scratch
				reveal[i].set(nano && !flood && goal > 0 ? SuitRig.begin(now, s) : 0);
			}
			if (nano && goal == 1 && s != SuitSlot.CHEST && reveal[1].last > reveal[i].now() && reveal[i].now() < HOUSED && type[1] == now) reveal[i].set(HOUSED);
			float was = reveal[i].now();
			boolean liquid = nano && (now != null ? now : type[i]).has(Ability.LIQUID_METAL);
			reveal[i].step(goal, nano ? (liquid ? flow(was) : pace(was)) * (goal < was ? 1.35f : 1) : .045f);
			moving |= nano && was != goal;
			closes |= nano && was < 1 && reveal[i].now() == 1;
			if (now == null && reveal[i].now() == 0 && reveal[i].last == 0) type[i] = null;
			if (nano && !liquid && reveal[i].now() > .03f && reveal[i].now() < .97f && reveal[i].now() != goal && p.getRandom().nextInt(3) == 0) {
				Vec3d at = SuitAbilities.slotPos(p, s);
				p.getWorld().addParticle(ModParticles.NANITE, at.x + p.getRandom().nextGaussian() * .16, at.y + p.getRandom().nextGaussian() * .22, at.z + p.getRandom().nextGaussian() * .16, 0, .01, 0);
			}
		}
		for (SuitSlot s : SuitSlot.VALUES) {
			dev.orbitwright.client.mesh.Wear.put(wear, s, l.get(s));
			dev.orbitwright.client.mesh.Wear w = wear[s.ordinal()];
			if (w == null) continue;
			w.inhabited = true;
			if (!p.isInvisible() && !retracted) w.shed(p.getWorld(), p.getRandom(), true);
		}
		for (SuitSlot s : SuitSlot.VALUES) {
			int i = s.ordinal();
			boolean holes = wear[i] != null && wear[i].through();
			if (!covers(s)) bend[i].set(0);
			else bend[i].to(holes || reveal[i].now() < reveal[i].last ? 0 : 1, holes || reveal[i].now() < reveal[i].last ? .5f : .22f);
		}
		still.to(moving ? 0 : 1, moving ? .5f : .2f);
		gesture.to(moving && !retracted && reveal[1].now() < 1 && chestNow != null && chestNow.has(Ability.NANOTECH) ? 1 : 0, .3f);
		if (closes && !first && !chestNow.has(Ability.LIQUID_METAL)) pulse.set(.01f);                     // everything has locked: a light runs over it once
		else if (pulse.now() > 0) {
			pulse.step(PULSE, 3.4f);
			if (pulse.last >= PULSE) pulse.set(0);
		}
		first = false;
		boolean offline = SuitFlag.OFFLINE.in(flags), flying = SuitFlag.FLYING.in(flags), firing = SuitFlag.COREBEAM_FIRE.in(flags);
		Vec3d v = new Vec3d(p.getX() - p.prevX, p.getY() - p.prevY, p.getZ() - p.prevZ);
		SuitType boots = l.type(SuitSlot.LEFT_LEG);
		double speed = v.length();
		float cruise = boots == null ? 1 : boots.flight.cruise();
		fly.to(flying ? 1 : 0, flying ? .22f : .3f);
		boost.to(flying && SuitFlag.BOOST.in(flags) ? 1 : 0, .18f);
		thrust.to(!flying ? 0 : (float) MathHelper.clamp(.62 + speed / cruise * .4 + Math.max(0, v.y) * .5, .5, 1.15) + boost.now() * .55f, .3f);
		// lean: angle between "up" and where the pilot is going, so climbing keeps the body upright and diving goes head first
		float yaw = p.bodyYaw * MathHelper.RADIANS_PER_DEGREE;
		double fwd = -MathHelper.sin(yaw) * v.x + MathHelper.cos(yaw) * v.z, right = -MathHelper.cos(yaw) * v.x - MathHelper.sin(yaw) * v.z;
		float pace = (float) MathHelper.clamp(speed / (cruise * .75), 0, 1);
		float lean = speed < .03 ? 0 : (float) Math.toDegrees(Math.atan2(fwd, Math.max(v.y, 1e-4)));
		if (v.y < 0 && speed >= .03) {                             // on the way down: head first only if that is where the pilot looks, feet first otherwise
			float dive = ease(MathHelper.clamp((p.getPitch() - 18) / 30, 0, 1)), feet = (float) MathHelper.clamp(fwd / speed * 90, -28, 90);
			lean = MathHelper.lerp(dive, feet, (float) Math.toDegrees(Math.atan2(Math.max(fwd, 0), v.y)));
		}
		tilt.to(flying ? MathHelper.clamp(lean, -28, 125) * pace * (SuitFlag.HOVER.in(flags) ? .3f : .92f) : 0, .16f);
		side.to(flying ? (float) MathHelper.clamp(right / cruise * 34, -34, 34) : 0, .14f);
		steer.to(flying ? MathHelper.clamp(MathHelper.wrapDegrees(p.getYaw() - p.prevYaw) * 2.4f, -38, 38) * pace : 0, .12f);
		boolean left = SuitFlag.CHARGE_LEFT.in(flags), rightCharge = SuitFlag.CHARGE_RIGHT.in(flags), held = SuitFlag.SPECIAL.in(flags) && l.suit() != null && (l.suit().has(Ability.FLAMETHROWER) || l.suit().has(Ability.WRIST_LASER));
		recoilLeft.to(0, .34f);
		recoilRight.to(0, .34f);
		if (SuitFlag.CHARGE_LEFT.in(lastFlags) && !left) {                      // recoil: the arm stays up for a moment
			holdLeft = 9;
			recoilLeft.kick(.7f + chargeLeft.now());
		}
		if (SuitFlag.CHARGE_RIGHT.in(lastFlags) && !rightCharge) {
			holdRight = 9;
			recoilRight.kick(.7f + chargeRight.now());
		}
		aimLeft.to(left || holdLeft > 0 || held && l.suit().has(Ability.FLAMETHROWER) ? 1 : 0, .45f);
		aimRight.to(rightCharge || holdRight > 0 || held ? 1 : 0, .45f);
		if (holdLeft > 0) holdLeft--;
		if (holdRight > 0) holdRight--;
		chargeLeft.step(left ? 1 : 0, left ? 1f / SuitAbilities.FULL_CHARGE : .34f);
		chargeRight.step(rightCharge ? 1 : 0, rightCharge ? 1f / SuitAbilities.FULL_CHARGE : .34f);
		corebeam.step(SuitFlag.COREBEAM_CHARGE.in(flags) || firing ? 1 : 0, SuitFlag.COREBEAM_CHARGE.in(flags) ? 1f / SuitAbilities.COREBEAM_CHARGE : .2f);
		beam.to(firing ? 1 : 0, .5f);
		SuitType hood = l.type(SuitSlot.HELMET);
		faceplate.step(SuitFlag.FACEPLATE_OPEN.in(flags) ? 1 : 0, hood != null && hood.has(Ability.LIQUID_METAL) ? .065f : .16f);
		// strands play around it while it rests, and more of them in a fight
		playing.to(chestNow == null || !chestNow.has(Ability.LIQUID_METAL) || retracted || moving || flying ? 0 : p.hurtTime > 0 || SuitFlag.SPECIAL.in(flags) ? 1 : .7f, .08f);
		dev.orbitwright.client.fx.Strands.tick(p, chestNow);
		float glow = l.isEmpty() ? 0 : offline ? p.getRandom().nextInt(9) == 0 ? .3f : .06f : SuitFlag.LOW_POWER.in(flags) ? .55f + .35f * MathHelper.sin(p.age * .4f) : SuitFlag.SUPERCHARGED.in(flags) ? 1.25f : 1;
		power.to(glow, .5f);
		special.to(SuitFlag.SPECIAL.in(flags) ? 1 : 0, .25f);
		float cold = dev.orbitwright.suit.Icing.level(p);
		ice.to(cold, .12f);
		melt.to(cold < iceBefore - .0005f || cold > .01f && melt.now() > .5f && cold <= iceBefore ? 1 : 0, .06f);
		dev.orbitwright.client.fx.IceFx.tick(p, cold, iceBefore, melt.now());
		iceBefore = cold;
		boolean ground = p.isOnGround();
		land.to(0, .16f);
		if (ground && !wasGround && SuitFlag.FLYING.in(lastFlags | flags)) land.kick(.95f);
		wasGround = ground;
		if (flying && !p.isInvisible()) exhaust(p, boots, v, flags);
		wake(p, flying && boots != SuitType.MK_1 && !p.isInvisible() ? (float) MathHelper.clamp((speed - .30) / .7, 0, 1) : 0);
		if (l.type(SuitSlot.CHEST) == SuitType.MK_44 && ground && !flying && l.type(SuitSlot.LEFT_LEG) == SuitType.MK_44) stomp(p, v);
		lastFlags = flags;
	}

	private void stomp(AbstractClientPlayerEntity p, Vec3d v) {
		stride += v.horizontalLength();
		if (stride < 1.9) return;
		stride = 0;
		p.getWorld().playSound(p.getX(), p.getY(), p.getZ(), ModSounds.HEAVY_STEP, SoundCategory.PLAYERS, .8f, .92f + p.getRandom().nextFloat() * .16f, false);
		BlockState s = p.getWorld().getBlockState(p.getBlockPos().down());
		if (!s.isAir()) for (int i = 0; i < 10; i++) p.getWorld().addParticle(new BlockStateParticleEffect(ParticleTypes.BLOCK, s), p.getX() + p.getRandom().nextGaussian() * .5, p.getY() + .1, p.getZ() + p.getRandom().nextGaussian() * .5, 0, .1, 0);
	}

	/** The sole of a boot: side -1 or 1. */
	private Vec3d sole(AbstractClientPlayerEntity p, int side, float d) {
		float yaw = MathHelper.lerpAngleDegrees(d, p.prevBodyYaw, p.bodyYaw) * MathHelper.RADIANS_PER_DEGREE, t = tilt.get(d) * MathHelper.RADIANS_PER_DEGREE, s = p.getScale(), low = -1.12f * s, out = .12f * side * s;
		return p.getLerpedPos(d).add(-MathHelper.sin(yaw) * MathHelper.sin(t) * low - MathHelper.cos(yaw) * out, s + MathHelper.cos(t) * low, MathHelper.cos(yaw) * MathHelper.sin(t) * low - MathHelper.sin(yaw) * out);
	}

	private void wake(AbstractClientPlayerEntity p, float fast) {
		if (fast > 0) trailing = WAKE;
		else if (trailing == 0) return;
		else trailing--;
		for (int i = WAKE - 1; i > 0; i--) {
			rush[i] = rush[i - 1];
			wake[0][i] = wake[0][i - 1];
			wake[1][i] = wake[1][i - 1];
		}
		rush[0] = fast;
		for (int k = 0; k < 2; k++) {
			wake[k][0] = sole(p, k * 2 - 1, 1);
			if (wake[k][1] == null || wake[k][1].squaredDistanceTo(wake[k][0]) > 64) {      // it has only just begun, or the pilot was moved
				java.util.Arrays.fill(wake[k], wake[k][0]);
				java.util.Arrays.fill(rush, 0);
			}
		}
	}

	/** Two thin bands of light that the boots leave behind at speed. */
	public void drawWake(net.minecraft.client.render.VertexConsumerProvider buffers, AbstractClientPlayerEntity p, Vec3d cam, float d) {
		SuitType boots = type(SuitSlot.LEFT_LEG);
		if (trailing == 0 || boots == null) return;
		Vec3d[] at = new Vec3d[WAKE];
		float[] width = new float[WAKE], alpha = new float[WAKE];
		for (int k = 0; k < 2; k++) {
			for (int i = 0; i < WAKE; i++) {
				float age = i == 0 ? 0 : i - 1 + d, old = age / (WAKE - 1);
				at[i] = (i == 0 ? sole(p, k * 2 - 1, d) : wake[k][i]).subtract(cam);
				width[i] = .045f + .016f * age;
				alpha[i] = .42f * MathHelper.lerp(i == 0 ? d : 0, rush[Math.min(i == 0 ? 1 : i, WAKE - 1)], rush[0]) * Math.min(1, .25f + age * .75f) * (1 - old) * (1 - old);
			}
			dev.orbitwright.client.fx.Fx.trail(buffers, at, width, alpha, boots.thrusterColor);
		}
	}

	/** Exhaust from boots and palms, plus dust where the jets hit the ground. */
	private void exhaust(AbstractClientPlayerEntity p, SuitType boots, Vec3d v, int flags) {
		if (boots == null) return;
		World w = p.getWorld();
		MinecraftClient mc = MinecraftClient.getInstance();
		boolean self = p == mc.player && mc.options.getPerspective() == Perspective.FIRST_PERSON;
		float yaw = p.bodyYaw * MathHelper.RADIANS_PER_DEGREE, t = tilt.now() * MathHelper.RADIANS_PER_DEGREE, s = p.getScale();
		Vec3d ahead = new Vec3d(-MathHelper.sin(yaw), 0, MathHelper.cos(yaw)), right = new Vec3d(-MathHelper.cos(yaw), 0, -MathHelper.sin(yaw));
		Vec3d up = new Vec3d(0, MathHelper.cos(t), 0).add(ahead.multiply(MathHelper.sin(t))), centre = p.getPos().add(0, s, 0);
		int n = 2;
		float fast = boots == SuitType.MK_1 ? 0 : (float) MathHelper.clamp((v.length() - .25) / .35, 0, 1);      // single puffs only make a cloud while it is slow
		for (int k = 0; k < n; k++) for (int i = -1; i <= 1; i += 2) {
			if (fast > 0 && p.getRandom().nextFloat() < fast) continue;
			Vec3d foot = centre.add(up.multiply(-1.08 * s)).add(right.multiply(.12 * i * s)).subtract(v.multiply(k / (double) n));
			Vec3d out = up.multiply(-.36).add(v.multiply(.55));
			w.addParticle(ModParticles.THRUSTER, foot.x, foot.y, foot.z, out.x + p.getRandom().nextGaussian() * .012, out.y, out.z + p.getRandom().nextGaussian() * .012);
			if (k == 0 && !self && boots != SuitType.MK_1 && p.age % 2 == 0) {
				Vec3d hand = centre.add(up.multiply(-.25 * s)).add(right.multiply(.52 * i * s));
				w.addParticle(ModParticles.THRUSTER, hand.x, hand.y, hand.z, out.x * .7 + right.x * i * .04, out.y * .7, out.z * .7 + right.z * i * .04);
			}
		}
		if (p.age % 2 == 0) {
			BlockHitResult hit = w.raycast(new RaycastContext(p.getPos(), p.getPos().add(0, -4.5, 0), RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.ANY, p));
			if (hit.getType() != HitResult.Type.BLOCK) return;
			BlockState ground = w.getBlockState(hit.getBlockPos());
			float near = 1 - (float) (p.getY() - hit.getPos().y) / 4.5f;
			for (int i = 0; i < 1 + near * 4; i++) {
				double a = p.getRandom().nextDouble() * Math.PI * 2, d = .3 + p.getRandom().nextDouble() * .5, push = .12 + near * .2;
				boolean water = !ground.getFluidState().isEmpty();
				w.addParticle(water ? ParticleTypes.SPLASH : i % 3 == 0 && !dev.orbitwright.space.Space.airless(p) ? dev.orbitwright.registry.ModParticles.HAZE : new BlockStateParticleEffect(ParticleTypes.BLOCK, ground), hit.getPos().x + Math.cos(a) * d, hit.getPos().y + .08, hit.getPos().z + Math.sin(a) * d, Math.cos(a) * push, .03, Math.sin(a) * push);
			}
		}
	}

	// ------------------------------------------------------------------ posing

	private static float mix(float k, float from, float to) {
		return from + (to - from) * k;
	}

	/** Runs right after the vanilla walk cycle and turns the limbs for suit actions; the armour follows them exactly. */
	/** How far somebody in armour has ducked: nobody who carries this much does it in no time. -1: not our business. */
	public float ducked(float delta) {
		for (SuitType t : type) if (t != null) return MathHelper.clamp(low.get(delta), 0, 1);
		return -1;
	}

	/** The model only knows upright and ducked; this is what lies between. */
	private void duck(PlayerEntityModel<?> m, float k) {
		float off = k - (m.sneaking ? 1 : 0);
		if (k < 0 || Math.abs(off) < .001f) return;
		m.body.pitch += .5f * off;
		m.leftArm.pitch += .4f * off;
		m.rightArm.pitch += .4f * off;
		m.leftLeg.pivotZ = m.rightLeg.pivotZ = 4 * k;
		m.leftLeg.pivotY = m.rightLeg.pivotY = 12 + .2f * k;
		m.head.pivotY = 4.2f * k;
		m.body.pivotY = 3.2f * k;
		m.leftArm.pivotY = m.rightArm.pivotY = 2 + 3.2f * k;
	}

	public void pose(PlayerEntityModel<?> m, AbstractClientPlayerEntity p, float limb, float amount, float age, float headYaw, float headPitch) {
		float d = MathHelper.clamp(age - p.age, 0, 1);
		// vanilla never touches these again once something else has moved them
		m.head.pivotX = m.head.pivotZ = m.body.pivotX = m.body.pivotZ = m.head.roll = m.body.roll = 0;
		m.leftLeg.pivotX = 1.9f;
		m.rightLeg.pivotX = -1.9f;
		float ducked = ducked(d);
		duck(m, ducked);
		SuitType chest = type(SuitSlot.CHEST);
		for (int i = 0; i < 6; i++) {
			rig.type[i] = cinema != null && cinema.owns(SuitSlot.VALUES[i]) ? null : type[i];
			rig.reveal[i] = reveal[i].get(d);
		}
		rig.wear = under.wear = wear;
		if (cinema != null) cinema.rig.wear = wear;
		rig.power = power.get(d);
		rig.ice = ice.get(d);
		rig.melt = melt.get(d);
		rig.faceplate = ease(faceplate.get(d));
		rig.flaps = 0;
		rig.calves = 0;
		rig.still = still.get(d);
		rig.playing = playing.get(d);
		rig.pulse = pulse.now() > 0 ? pulse.get(d) : -1;
		boolean heavy = chest == SuitType.MK_44 && wears(SuitSlot.CHEST), closed = true;
		for (SuitSlot s : SuitSlot.VALUES) closed &= s == SuitSlot.HELMET || covers(s);
		if (heavy) {                                              // weight: swaying torso, arms held off the body, short heavy steps
			m.body.roll = MathHelper.cos(limb * .6662f) * .05f * amount;
			m.head.roll = 0;
			m.leftArm.pitch *= .55f;
			m.rightArm.pitch *= .55f;
			m.leftArm.roll -= .14f + MathHelper.cos(age * .06f) * .02f;
			m.rightArm.roll += .14f + MathHelper.cos(age * .06f) * .02f;
			m.leftLeg.pitch *= .75f;
			m.rightLeg.pitch *= .75f;
			m.leftLeg.roll -= .05f;
			m.rightLeg.roll += .05f;
		} else if (chest != null) {
			float calm = .05f * (1 - Math.max(0, ducked)) * ease(MathHelper.clamp(1 - amount / .5f, 0, 1));
			m.leftArm.roll -= calm;
			m.rightArm.roll += calm;
		}
		float f = fly.get(d);
		if (f > .001f) {
			float b = boost.get(d), t = tilt.get(d) / 90f, cruise = MathHelper.clamp(Math.abs(t) * 1.3f, 0, 1), hover = 1 - cruise, bob = MathHelper.sin(age * .11f);
			// hovering: palms push down beside the hips; cruising: arms swept back along the body
			float armRoll = mix(cruise, .52f + bob * .04f, mix(b, .24f, .10f)), armPitch = mix(cruise, .12f + bob * .03f, .20f);
			m.leftArm.pitch = mix(f, m.leftArm.pitch, armPitch);
			m.rightArm.pitch = mix(f, m.rightArm.pitch, armPitch);
			m.leftArm.yaw = mix(f, m.leftArm.yaw, 0);
			m.rightArm.yaw = mix(f, m.rightArm.yaw, 0);
			m.leftArm.roll = mix(f, m.leftArm.roll, -armRoll);
			m.rightArm.roll = mix(f, m.rightArm.roll, armRoll);
			m.leftLeg.pitch = mix(f, m.leftLeg.pitch, mix(cruise, .16f + bob * .05f, .05f + MathHelper.sin(age * .3f) * .02f));
			m.rightLeg.pitch = mix(f, m.rightLeg.pitch, mix(cruise, -.14f - bob * .04f, -.02f - MathHelper.sin(age * .3f) * .02f));
			m.leftLeg.roll = mix(f, m.leftLeg.roll, -.07f);
			m.rightLeg.roll = mix(f, m.rightLeg.roll, .07f);
			m.head.pitch = mix(f * cruise, m.head.pitch, MathHelper.clamp(m.head.pitch - Math.min(1.25f, t * 1.45f), -1.45f, .9f));
			rig.flaps = f * (.35f + .65f * cruise * (1 - b * .4f)) + .05f * MathHelper.sin(age * .7f) * f;
			rig.calves = f * (.4f + .6f * b);
		}
		float crouch = land.get(d);
		if (crouch > .01f && !closed) {                           // touch-down: knees give in for a moment
			m.leftLeg.pitch -= .5f * crouch;
			m.rightLeg.pitch -= .25f * crouch;
			m.leftArm.roll -= .3f * crouch;
			m.rightArm.roll += .3f * crouch;
		}
		float u = Math.max(corebeam.get(d), beam.get(d));
		if (u > .01f) {                                           // chest out, arms thrown back
			float k = ease(Math.min(1, u * 1.6f)), shake = MathHelper.sin(age * 2.7f) * .025f * beam.get(d);
			m.leftArm.pitch = mix(k, m.leftArm.pitch, .62f + shake);
			m.rightArm.pitch = mix(k, m.rightArm.pitch, .62f - shake);
			m.leftArm.roll = mix(k, m.leftArm.roll, -.62f);
			m.rightArm.roll = mix(k, m.rightArm.roll, .62f);
			rig.flaps = Math.max(rig.flaps, k);
		}
		float lift = f * MathHelper.clamp(tilt.get(d) / 90f, -.4f, 1.4f) * MathHelper.HALF_PI;       // the body leans, the aim must not
		aim(m.leftArm, aimLeft.get(d), headYaw, headPitch, lift + .34f * recoilLeft.get(d), true);
		aim(m.rightArm, aimRight.get(d), headYaw, headPitch, lift + .34f * recoilRight.get(d), false);
		float s = special.get(d);
		if (chest != null && s > .01f && chest.has(Ability.NANO_SHIELD)) {
			m.leftArm.pitch = mix(s, m.leftArm.pitch, -1.15f - lift);
			m.leftArm.yaw = mix(s, m.leftArm.yaw, .75f);
			m.leftArm.roll = mix(s, m.leftArm.roll, 0);
		}
		if (chest != null && s > .01f && chest.has(Ability.STRANDS)) {          // arms open, palms up: it does the rest
			float k = ease(Math.min(1, s)) * (1 - Math.max(aimLeft.get(d), aimRight.get(d))), sway = MathHelper.sin(age * .35f) * .05f;
			m.leftArm.pitch = mix(k, m.leftArm.pitch, -.62f + sway);
			m.rightArm.pitch = mix(k, m.rightArm.pitch, -.62f - sway);
			m.leftArm.yaw = mix(k, m.leftArm.yaw, 0);
			m.rightArm.yaw = mix(k, m.rightArm.yaw, 0);
			m.leftArm.roll = mix(k, m.leftArm.roll, -.72f);
			m.rightArm.roll = mix(k, m.rightArm.roll, .72f);
		}
		float g = gesture.get(d) * (1 - f) * (1 - Math.max(aimLeft.get(d), aimRight.get(d)));
		if (g > .01f && cinema == null) {                             // a tap on the housing, then the arms leave the body so that it can get there, eyes on it
			float r = reveal[1].get(d), tap = chest != null && chest.has(Ability.LIQUID_METAL) ? 0 : g * ease(MathHelper.clamp((.36f - r) / .10f, 0, 1)), wide = g * ease(MathHelper.clamp((r - .28f) / .16f, 0, 1)) * ease(MathHelper.clamp((1 - r) / .12f, 0, 1));
			m.rightArm.pitch = mix(tap, m.rightArm.pitch, -1.02f);
			m.rightArm.yaw = mix(tap, m.rightArm.yaw, -.72f);
			m.rightArm.pitch = mix(wide, m.rightArm.pitch, -.16f);
			m.leftArm.pitch = mix(wide, m.leftArm.pitch, -.16f);
			m.rightArm.roll = mix(wide, m.rightArm.roll, .46f);
			m.leftArm.roll = mix(wide, m.leftArm.roll, -.46f);
			m.head.pitch += .42f * g * (1 - ease(MathHelper.clamp((r - .42f) / .22f, 0, 1))) - .16f * wide * ease(MathHelper.clamp((r - .6f) / .15f, 0, 1));
		}
		boolean inside = machine() || heavy;
		rig.settled();
		under.settled();
		joints(m, limb, amount, d, f, closed ? crouch : 0, u, s);
		if (inside) {
			rig.copy(m);
			if (closed) rig.squat(type(SuitSlot.LEFT_LEG), 3.4f * crouch);
			for (int i = 0; i < 6; i++) {
				boolean own = rig.type[i] != SuitType.MK_44;
				under.type[i] = own ? rig.type[i] : null;
				under.reveal[i] = rig.reveal[i];
				if (own) rig.type[i] = null;
			}
			rig.base = Mech.around(1);
			if (machine()) Mech.open(rig, rig.faceplate);
			Mech.sit(m, age);
		} else java.util.Arrays.fill(under.type, null);
		if (cinema != null) cinema.pose(m, d, age, headYaw, headPitch);
		if (inside) {
			under.copy(m);
			under.power = rig.power;
			under.faceplate = rig.faceplate;
			under.flaps = under.calves = 0;
		} else {
			rig.copy(m);
			if (closed && cinema == null) rig.squat(type(SuitSlot.LEFT_LEG), 3.4f * crouch);
		}
		if (cinema != null) cinema.dress(m, p, rig, d);
	}

	/** Armour that hides the limb inside it can bend where that limb cannot. */
	private void joints(PlayerEntityModel<?> m, float limb, float amount, float d, float f, float crouch, float corebeam, float special) {
		float cruise = MathHelper.clamp(Math.abs(tilt.get(d) / 90f) * 1.3f, 0, 1), swing = MathHelper.sin(limb * .6662f), walk = Math.min(1, amount) * (1 - f);
		for (int i = 0; i < 2; i++) {
			boolean right = i == 0;
			SuitSlot arm = right ? SuitSlot.RIGHT_ARM : SuitSlot.LEFT_ARM, leg = right ? SuitSlot.RIGHT_LEG : SuitSlot.LEFT_LEG;
			if (covers(arm)) {
				float aim = (right ? aimRight : aimLeft).get(d), use = ease(MathHelper.clamp(Math.min(m.handSwingProgress * 5, (1 - m.handSwingProgress) * 2.5f), 0, 1));
				float bend = .10f + walk * .28f + f * mix(cruise, .42f, .05f) + crouch * .5f + corebeam * .55f;
				rig.elbow[i] = MathHelper.clamp(bend * (1 - aim) * (1 - .7f * use), 0, 1.2f) * this.bend[arm.ordinal()].get(d);
				if (!right && special > 0 && type(SuitSlot.CHEST) != null && type(SuitSlot.CHEST).has(Ability.NANO_SHIELD)) rig.elbow[i] *= 1 - special;
			}
			if (covers(leg)) {                                        // the leg that swings forward lifts its foot
				// bends only while it swings forward; squared, so that it does not start with a jerk
				float w = Math.max(0, right ? swing : -swing), lift = w * w * (1.6f - .6f * w) * walk, k = bend[leg.ordinal()].get(d);
				rig.knee[i] = (lift * .75f + f * mix(cruise, right ? .34f : .16f, .04f)) * k;
				rig.ankle[i] = (-lift * .28f + f * mix(cruise, .22f, .5f)) * k;
			}
		}
	}

	private static void aim(net.minecraft.client.model.ModelPart arm, float k, float headYaw, float headPitch, float lift, boolean left) {
		if (k < .01f) return;
		arm.pitch = mix(k, arm.pitch, -MathHelper.HALF_PI + headPitch * MathHelper.RADIANS_PER_DEGREE - lift);
		arm.yaw = mix(k, arm.yaw, headYaw * MathHelper.RADIANS_PER_DEGREE + (left ? .06f : -.06f));
		arm.roll = mix(k, arm.roll, 0);
	}

	public static float ease(float t) {
		return t * t * (3 - 2 * t);
	}
}
