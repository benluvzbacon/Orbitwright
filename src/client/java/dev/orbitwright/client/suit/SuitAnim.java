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

	/** A value that eases towards its goal once per tick and is interpolated per frame. */
	public static final class Blend {
		private float now, last;

		void to(float goal, float rate) {
			last = now;
			now += (goal - now) * rate;
			if (Math.abs(goal - now) < .002f) now = goal;
		}

		void step(float goal, float step) {
			last = now;
			now = now < goal ? Math.min(goal, now + step) : Math.max(goal, now - step);
		}

		public float get(float delta) {
			return MathHelper.lerp(delta, last, now);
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
	private final Blend still = new Blend(), gesture = new Blend(), pulse = new Blend();
	private final dev.orbitwright.client.mesh.Wear[] wear = new dev.orbitwright.client.mesh.Wear[6];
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
		if (!machine() && wear[slot.ordinal()] != null && wear[slot.ordinal()].through()) return false;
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
				reveal[i].now = reveal[i].last = goal;
				continue;
			}
			if (now != null && now != type[i]) {
				type[i] = now;                                  // a different component starts from scratch
				reveal[i].now = reveal[i].last = nano && !flood && goal > 0 ? SuitRig.begin(now, s) : 0;
			}
			if (nano && goal == 1 && s != SuitSlot.CHEST && reveal[1].last > reveal[i].now() && reveal[i].now() < HOUSED && type[1] == now) reveal[i].now = reveal[i].last = HOUSED;
			float was = reveal[i].now();
			reveal[i].step(goal, nano ? pace(was) * (goal < was ? 1.35f : 1) : .045f);
			moving |= nano && was != goal;
			closes |= nano && was < 1 && reveal[i].now() == 1;
			if (now == null && reveal[i].now() == 0 && reveal[i].last == 0) type[i] = null;
			if (nano && reveal[i].now() > .03f && reveal[i].now() < .97f && reveal[i].now() != goal && p.getRandom().nextInt(3) == 0) {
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
		if (moving) still.now = 0;
		still.to(moving ? 0 : 1, .2f);
		gesture.to(moving && !retracted && reveal[1].now() < 1 && chestNow != null && chestNow.has(Ability.NANOTECH) ? 1 : 0, .3f);
		if (closes && !first) pulse.now = pulse.last = .01f;                     // everything has locked: a light runs over it once
		else if (pulse.now() > 0) {
			pulse.step(PULSE, 3.4f);
			if (pulse.last >= PULSE) pulse.now = pulse.last = 0;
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
		float lean = speed < .03 ? 0 : (float) Math.toDegrees(Math.atan2(fwd, Math.abs(v.y) < 1e-4 ? 1e-4 : v.y));
		if (fwd < 0) lean = Math.max(lean, -28);
		tilt.to(flying ? MathHelper.clamp(lean, -28, 125) * pace * (SuitFlag.HOVER.in(flags) ? .3f : .92f) : 0, .16f);
		side.to(flying ? (float) MathHelper.clamp(right / cruise * 34, -34, 34) : 0, .14f);
		steer.to(flying ? MathHelper.clamp(MathHelper.wrapDegrees(p.getYaw() - p.prevYaw) * 2.4f, -38, 38) * pace : 0, .12f);
		boolean left = SuitFlag.CHARGE_LEFT.in(flags), rightCharge = SuitFlag.CHARGE_RIGHT.in(flags), held = SuitFlag.SPECIAL.in(flags) && l.suit() != null && (l.suit().has(Ability.FLAMETHROWER) || l.suit().has(Ability.WRIST_LASER));
		if (SuitFlag.CHARGE_LEFT.in(lastFlags) && !left) holdLeft = 9;                  // recoil: the arm stays up for a moment
		if (SuitFlag.CHARGE_RIGHT.in(lastFlags) && !rightCharge) holdRight = 9;
		aimLeft.to(left || holdLeft > 0 || held && l.suit().has(Ability.FLAMETHROWER) ? 1 : 0, .45f);
		aimRight.to(rightCharge || holdRight > 0 || held ? 1 : 0, .45f);
		if (holdLeft > 0) holdLeft--;
		if (holdRight > 0) holdRight--;
		chargeLeft.step(left ? 1 : 0, left ? 1f / SuitAbilities.FULL_CHARGE : .34f);
		chargeRight.step(rightCharge ? 1 : 0, rightCharge ? 1f / SuitAbilities.FULL_CHARGE : .34f);
		corebeam.step(SuitFlag.COREBEAM_CHARGE.in(flags) || firing ? 1 : 0, SuitFlag.COREBEAM_CHARGE.in(flags) ? 1f / SuitAbilities.COREBEAM_CHARGE : .2f);
		beam.to(firing ? 1 : 0, .5f);
		faceplate.step(SuitFlag.FACEPLATE_OPEN.in(flags) ? 1 : 0, .16f);
		float glow = l.isEmpty() ? 0 : offline ? p.getRandom().nextInt(9) == 0 ? .3f : .06f : SuitFlag.LOW_POWER.in(flags) ? .55f + .35f * MathHelper.sin(p.age * .4f) : SuitFlag.SUPERCHARGED.in(flags) ? 1.25f : 1;
		power.to(glow, .5f);
		special.to(SuitFlag.SPECIAL.in(flags) ? 1 : 0, .25f);
		float cold = dev.orbitwright.suit.Icing.level(p);
		ice.to(cold, .12f);
		melt.to(cold < iceBefore - .0005f || cold > .01f && melt.now() > .5f && cold <= iceBefore ? 1 : 0, .06f);
		dev.orbitwright.client.fx.IceFx.tick(p, cold, iceBefore, melt.now());
		iceBefore = cold;
		boolean ground = p.isOnGround();
		if (ground && !wasGround && SuitFlag.FLYING.in(lastFlags | flags)) land.now = 1;
		land.to(0, .16f);
		wasGround = ground;
		if (flying && !p.isInvisible()) exhaust(p, boots, v, flags);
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

	/** Exhaust from boots and palms, plus dust where the jets hit the ground. */
	private void exhaust(AbstractClientPlayerEntity p, SuitType boots, Vec3d v, int flags) {
		if (boots == null) return;
		World w = p.getWorld();
		MinecraftClient mc = MinecraftClient.getInstance();
		boolean self = p == mc.player && mc.options.getPerspective() == Perspective.FIRST_PERSON;
		float yaw = p.bodyYaw * MathHelper.RADIANS_PER_DEGREE, t = tilt.now() * MathHelper.RADIANS_PER_DEGREE, s = p.getScale();
		Vec3d ahead = new Vec3d(-MathHelper.sin(yaw), 0, MathHelper.cos(yaw)), right = new Vec3d(-MathHelper.cos(yaw), 0, -MathHelper.sin(yaw));
		Vec3d up = new Vec3d(0, MathHelper.cos(t), 0).add(ahead.multiply(MathHelper.sin(t))), centre = p.getPos().add(0, s, 0);
		int n = SuitFlag.BOOST.in(flags) ? 3 : 1;
		for (int k = 0; k < n; k++) for (int i = -1; i <= 1; i += 2) {
			Vec3d foot = centre.add(up.multiply(-1.08 * s)).add(right.multiply(.12 * i * s)).subtract(v.multiply(k / (double) n));
			Vec3d out = up.multiply(-.22 - .1 * n).add(v.multiply(.55));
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
	public void pose(PlayerEntityModel<?> m, AbstractClientPlayerEntity p, float limb, float amount, float age, float headYaw, float headPitch) {
		float d = MathHelper.clamp(age - p.age, 0, 1);
		// vanilla never touches these again once something else has moved them
		m.head.pivotX = m.head.pivotZ = m.body.pivotX = m.body.pivotZ = m.head.roll = m.body.roll = 0;
		m.leftLeg.pivotX = 1.9f;
		m.rightLeg.pivotX = -1.9f;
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
		} else if (chest != null && !m.sneaking && amount < .2f) {
			m.leftArm.roll -= .05f;
			m.rightArm.roll += .05f;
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
		aim(m.leftArm, aimLeft.get(d), headYaw, headPitch, lift, true);
		aim(m.rightArm, aimRight.get(d), headYaw, headPitch, lift, false);
		float s = special.get(d);
		if (chest != null && s > .01f && chest.has(Ability.NANO_SHIELD)) {
			m.leftArm.pitch = mix(s, m.leftArm.pitch, -1.15f - lift);
			m.leftArm.yaw = mix(s, m.leftArm.yaw, .75f);
			m.leftArm.roll = mix(s, m.leftArm.roll, 0);
		}
		float g = gesture.get(d) * (1 - f) * (1 - Math.max(aimLeft.get(d), aimRight.get(d)));
		if (g > .01f && cinema == null) {                             // a tap on the housing, then the arms leave the body so that it can get there, eyes on it
			float r = reveal[1].get(d), tap = g * ease(MathHelper.clamp((.36f - r) / .10f, 0, 1)), wide = g * ease(MathHelper.clamp((r - .28f) / .16f, 0, 1)) * ease(MathHelper.clamp((1 - r) / .12f, 0, 1));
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
				float aim = (right ? aimRight : aimLeft).get(d), use = m.handSwingProgress > 0 ? 1 : 0;
				float bend = .10f + walk * .28f + f * mix(cruise, .42f, .05f) + crouch * .5f + corebeam * .55f;
				rig.elbow[i] = MathHelper.clamp(bend * (1 - aim) * (1 - .7f * use), 0, 1.2f);
				if (!right && special > 0 && type(SuitSlot.CHEST) != null && type(SuitSlot.CHEST).has(Ability.NANO_SHIELD)) rig.elbow[i] *= 1 - special;
			}
			if (covers(leg)) {                                        // the leg that swings forward lifts its foot
				float lift = Math.max(0, right ? swing : -swing) * walk;
				rig.knee[i] = lift * .75f + f * mix(cruise, right ? .34f : .16f, .04f);
				rig.ankle[i] = -lift * .28f + f * mix(cruise, .22f, .5f);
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
