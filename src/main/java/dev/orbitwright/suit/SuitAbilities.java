package dev.orbitwright.suit;

import dev.orbitwright.Orbitwright;
import dev.orbitwright.block.entity.SuitHolder;
import dev.orbitwright.cinema.Deployments;
import dev.orbitwright.config.OwConfig;
import dev.orbitwright.entity.MicroMissileEntity;
import dev.orbitwright.entity.PulsarBoltEntity;
import dev.orbitwright.entity.SuitPieceEntity;
import dev.orbitwright.item.SuitPieceItem;
import dev.orbitwright.net.OwNetworking;
import dev.orbitwright.registry.*;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.*;
import net.minecraft.world.GameRules;
import net.minecraft.world.RaycastContext;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/** Weapons and special systems. Everything here runs on the server and costs energy. */
public final class SuitAbilities {
	public static final int FULL_CHARGE = 30;
	public static final int COREBEAM_CHARGE = 36;
	public static final int COREBEAM_DURATION = 60;
	public static final double COREBEAM_RANGE = 48;
	public static final double LASER_RANGE = 24;
	public static final RegistryKey<DamageType> PULSAR = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, Orbitwright.id("pulsar"));
	public static final RegistryKey<DamageType> COREBEAM = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, Orbitwright.id("corebeam"));
	public static final RegistryKey<DamageType> FLAME = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, Orbitwright.id("flamethrower"));
	public static final RegistryKey<DamageType> IMPACT = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, Orbitwright.id("impact"));

	private static int cooldown(int ticks) {
		return (int) Math.ceil(ticks * OwConfig.get().abilityCooldown);
	}

	private static DamageSource source(ServerPlayerEntity p, RegistryKey<DamageType> type) {
		return new DamageSource(p.getWorld().getRegistryManager().get(RegistryKeys.DAMAGE_TYPE).entryOf(type), p, p);
	}

	private static float boost(ServerPlayerEntity p) {
		return SuitFlag.SUPERCHARGED.on(p) ? 1.5f : 1f;
	}

	static void tick(ServerPlayerEntity p, SuitRuntime r, SuitLoadout l) {
		for (int i = 0; i < 2; i++) {
			if (r.cooldown[i] > 0) r.cooldown[i]--;
			if (r.charge[i] >= 0 && p.getRandom().nextFloat() >= .45f * Icing.burden(p)) r.charge[i]++;       // cold emitters load slowly
			else if (r.held[i] && r.cooldown[i] <= 0 && l.canFire(i == 0)) beginCharge(p, r, i);       // key was pressed while still cooling
		}
		if (r.supercharge > 0 && --r.supercharge == 0) SuitFlag.SUPERCHARGED.set(p, false);
		if (r.corebeam >= 0) tickCorebeam(p, r, l);
		if (r.special) tickHeldSpecial(p, r, l);
		if (SuitFlag.SENTRY.on(p) && p.age % 16 == 0) tickSentry(p, l);
		if (r.slamming) tickSlamDive(p, r);
		if (!r.strands.isEmpty()) tickStrands(p, r, l);
		SuitType chest = l.type(SuitSlot.CHEST);
		if (SuitFlag.SPECIAL.on(p) && chest != null && (chest.has(Ability.ENERGY_BLADE) || chest.has(Ability.NANO_SHIELD)) && !SuitManager.consume(p, 14)) {
			SuitFlag.SPECIAL.set(p, false);
			SuitManager.refresh(p);
		}
	}

	// ------------------------------------------------------------------ pulsars

	/** World position of a palm while the arm is raised. */
	public static Vec3d palm(PlayerEntity p, boolean left) {
		float yaw = p.getYaw() * MathHelper.RADIANS_PER_DEGREE;
		Vec3d side = new Vec3d(-MathHelper.cos(yaw), 0, -MathHelper.sin(yaw));       // towards the right hand
		double s = p.getScale();
		return p.getEyePos().add(side.multiply((left ? -.36 : .36) * s)).add(p.getRotationVector().multiply(.75 * s)).add(0, -.28 * s, 0);
	}

	/** The point under the crosshair, so shots from the hand land where the pilot looks. */
	public static Vec3d aim(PlayerEntity p, double range) {
		Vec3d from = p.getEyePos(), to = from.add(p.getRotationVector().multiply(range));
		BlockHitResult b = p.getWorld().raycast(new RaycastContext(from, to, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, p));
		if (b.getType() != HitResult.Type.MISS) to = b.getPos();
		Entity e = firstEntity(p, from, to, .3);
		if (e != null) {
			Vec3d end = to;
			return e.getBoundingBox().expand(.3).raycast(from, end).orElse(e.getBoundingBox().getCenter());
		}
		return to;
	}

	@Nullable
	private static Entity firstEntity(PlayerEntity p, Vec3d from, Vec3d to, double radius) {
		Entity best = null;
		double d = Double.MAX_VALUE;
		for (Entity e : p.getWorld().getOtherEntities(p, new Box(from, to).expand(radius + 1), e -> e.canHit() && !e.isSpectator())) {
			if (e.getBoundingBox().expand(radius).raycast(from, to).isEmpty()) continue;
			double k = from.squaredDistanceTo(e.getBoundingBox().getCenter());
			if (k < d) {
				d = k;
				best = e;
			}
		}
		return best;
	}

	private static void beginCharge(ServerPlayerEntity p, SuitRuntime r, int i) {
		r.charge[i] = 0;
		(i == 0 ? SuitFlag.CHARGE_LEFT : SuitFlag.CHARGE_RIGHT).set(p, true);
		SuitManager.sound(p, ModSounds.PULSAR_CHARGE, .7f, 1f);
	}

	static void pulsar(ServerPlayerEntity p, SuitRuntime r, SuitLoadout l, boolean left, boolean pressed) {
		int i = left ? 0 : 1;
		SuitFlag flag = left ? SuitFlag.CHARGE_LEFT : SuitFlag.CHARGE_RIGHT;
		r.held[i] = pressed;
		if (pressed) {
			if (!l.canFire(left)) {
				if (!l.get(left ? SuitSlot.LEFT_ARM : SuitSlot.RIGHT_ARM).isEmpty()) OwNetworking.notice(p, "notice.orbitwright.no_pulsar", true);
				return;
			}
			if (r.cooldown[i] > 0 || r.charge[i] >= 0) return;
			beginCharge(p, r, i);
			return;
		}
		if (r.charge[i] < 0) return;
		float charge = MathHelper.clamp(r.charge[i] / (float) FULL_CHARGE, 0, 1);
		r.charge[i] = -1;
		flag.set(p, false);
		if (!l.canFire(left)) return;
		SuitType t = l.type(left ? SuitSlot.LEFT_ARM : SuitSlot.RIGHT_ARM);
		boolean heavy = t == SuitType.MK_44;
		if (!SuitManager.consume(p, (220 + 1100 * charge) * (heavy ? 2.4 : 1))) {
			OwNetworking.notice(p, "notice.orbitwright.no_power", true);
			return;
		}
		float damage = (float) (t.weapons.pulsar() * (1 + 2 * charge) * (1 + .2 * SuitManager.upgrades(p).pulsars()) * OwConfig.get().pulsarDamage) * boost(p);
		Vec3d hand = palm(p, left);
		fire(p, hand, aim(p, 96).subtract(hand).normalize(), damage, (heavy ? 1.7f : .8f) + charge * .9f, charge, SuitFlag.SUPERCHARGED.on(p) ? 0xFFF3B0 : t.thrusterColor);
		r.cooldown[i] = cooldown((heavy ? 18 : 7) + (int) (12 * charge));
		dev.orbitwright.quest.QuestEngine.happened(p, "pulsar");
		SuitManager.sound(p, ModSounds.PULSAR_FIRE, .9f + charge * .5f, (heavy ? .65f : 1.08f) - charge * .22f);
		if (!SuitFlag.FLYING.on(p) && charge > .8f && !heavy) p.addVelocity(p.getRotationVector().multiply(-.25));
	}

	private static void fire(ServerPlayerEntity p, Vec3d from, Vec3d dir, float damage, float size, float charge, int color) {
		ServerWorld w = p.getServerWorld();
		PulsarBoltEntity bolt = new PulsarBoltEntity(w, p, from, dir.multiply(3.4), damage, size, charge, color);
		Integer target = p.getAttached(ModAttachments.TARGET);
		if (target != null && w.getEntityById(target) instanceof LivingEntity e) bolt.setTarget(e);
		w.spawnEntity(bolt);
		w.spawnParticles(ModParticles.PLASMA, from.x, from.y, from.z, 5 + (int) (charge * 10), .06, .06, .06, .05);
	}

	private static void tickSentry(ServerPlayerEntity p, SuitLoadout l) {
		SuitType t = l.type(SuitSlot.CHEST);
		if (t == null || !SuitManager.online(p)) return;
		LivingEntity e = hostiles(p, 20, -1).stream().findFirst().orElse(null);
		if (e == null || !SuitManager.consume(p, 260)) return;
		float yaw = p.bodyYaw * MathHelper.RADIANS_PER_DEGREE;
		boolean left = p.age % 32 == 0;
		Vec3d shoulder = p.getEyePos().add(-MathHelper.cos(yaw) * (left ? -.35 : .35), .12, -MathHelper.sin(yaw) * (left ? -.35 : .35));
		fire(p, shoulder, e.getBoundingBox().getCenter().subtract(shoulder).normalize(), (float) (t.weapons.pulsar() * .55 * OwConfig.get().pulsarDamage) * boost(p), .55f, 0, t.thrusterColor);
		SuitManager.sound(p, ModSounds.PULSAR_FIRE, .5f, 1.5f);
	}

	/** Visible hostile mobs, nearest first; {@code minDot} limits them to a cone in front of the pilot. */
	private static List<LivingEntity> hostiles(ServerPlayerEntity p, double range, double minDot) {
		Vec3d eye = p.getEyePos(), look = p.getRotationVector();
		List<LivingEntity> list = new ArrayList<>(p.getServerWorld().getEntitiesByClass(LivingEntity.class, p.getBoundingBox().expand(range),
				e -> e instanceof Monster && e.isAlive() && e.squaredDistanceTo(p) < range * range && e.getBoundingBox().getCenter().subtract(eye).normalize().dotProduct(look) > minDot && p.canSee(e)));
		list.sort(Comparator.comparingDouble(e -> e.squaredDistanceTo(p)));
		return list;
	}

	// ------------------------------------------------------------------ corebeam

	static void corebeam(ServerPlayerEntity p, SuitRuntime r, SuitLoadout l, boolean pressed) {
		SuitType t = l.type(SuitSlot.CHEST);
		if (!pressed) {
			if (r.corebeam >= 0 && r.corebeam < COREBEAM_CHARGE) stopCorebeam(p, r, 10);      // released too early
			else if (r.corebeam >= COREBEAM_CHARGE) stopCorebeam(p, r, 60);
			return;
		}
		if (t == null || !l.works(SuitSlot.CHEST) || !t.has(Ability.COREBEAM)) {
			OwNetworking.notice(p, "notice.orbitwright.no_corebeam", true);
			return;
		}
		if (r.corebeam >= 0) return;
		if (r.corebeamCooldown > 0) {
			OwNetworking.notice(p, "notice.orbitwright.cooldown", true);
			return;
		}
		if (!SuitManager.consume(p, corebeamCost(t) * 10)) {
			OwNetworking.notice(p, "notice.orbitwright.no_power", true);
			return;
		}
		r.corebeam = 0;
		SuitFlag.COREBEAM_CHARGE.set(p, true);
		SuitManager.sound(p, ModSounds.COREBEAM_CHARGE, 1.2f, 1f);
	}

	private static double corebeamCost(SuitType t) {
		return t.reactor.capacity() / 260.0;
	}

	private static void stopCorebeam(ServerPlayerEntity p, SuitRuntime r, int cd) {
		r.corebeam = -1;
		r.corebeamCooldown = cooldown(cd);
		SuitFlag.COREBEAM_CHARGE.set(p, false);
		SuitFlag.COREBEAM_FIRE.set(p, false);
	}

	private static void tickCorebeam(ServerPlayerEntity p, SuitRuntime r, SuitLoadout l) {
		SuitType t = l.type(SuitSlot.CHEST);
		if (t == null || !SuitManager.online(p)) {
			stopCorebeam(p, r, 40);
			return;
		}
		if (++r.corebeam < COREBEAM_CHARGE) return;
		if (r.corebeam == COREBEAM_CHARGE) {
			SuitFlag.COREBEAM_CHARGE.set(p, false);
			SuitFlag.COREBEAM_FIRE.set(p, true);
			dev.orbitwright.quest.QuestEngine.happened(p, "corebeam");
		}
		if (r.corebeam > COREBEAM_CHARGE + COREBEAM_DURATION || !SuitManager.consume(p, corebeamCost(t))) {
			stopCorebeam(p, r, 80);
			return;
		}
		ServerWorld w = p.getServerWorld();
		Vec3d from = chest(p), end = beamEnd(p, COREBEAM_RANGE), dir = end.subtract(from).normalize();
		if (r.corebeam % 4 == 0) {
			float dmg = (float) (t.weapons.corebeam() * (1 + .2 * SuitManager.upgrades(p).pulsars()) * OwConfig.get().pulsarDamage) * boost(p);
			for (Entity e : w.getOtherEntities(p, new Box(from, end).expand(1.5), e -> e.canHit() && !e.isSpectator() && e != p.getVehicle())) {
				if (e.getBoundingBox().expand(.55).raycast(from, end).isEmpty() && !e.getBoundingBox().expand(.55).contains(from)) continue;
				e.timeUntilRegen = 0;
				if (e.damage(source(p, COREBEAM), dmg)) e.addVelocity(dir.multiply(.35).add(0, .06, 0));
			}
			if (canGrief(w)) carve(p, w, end.add(dir.multiply(.3)), 1.3, 6f);
			w.spawnParticles(ModParticles.PLASMA, end.x, end.y, end.z, 8, .3, .3, .3, .15);
		}
		if (!SuitFlag.FLYING.on(p)) p.addVelocity(dir.multiply(-.02));
	}

	/** Reactor position in the world. */
	public static Vec3d chest(PlayerEntity p) {
		float yaw = p.bodyYaw * MathHelper.RADIANS_PER_DEGREE;
		double s = p.getScale();
		return p.getPos().add(-MathHelper.sin(yaw) * .22 * s, 1.24 * s, MathHelper.cos(yaw) * .22 * s);
	}

	/** Beams stop at solid blocks but pass through entities. */
	public static Vec3d beamEnd(PlayerEntity p, double range) {
		Vec3d from = p.getEyePos(), to = from.add(p.getRotationVector().multiply(range));
		BlockHitResult b = p.getWorld().raycast(new RaycastContext(from, to, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, p));
		return b.getType() == HitResult.Type.MISS ? to : b.getPos();
	}

	public static boolean canGrief(ServerWorld w) {
		return OwConfig.get().weaponsBreakBlocks && w.getGameRules().getBoolean(GameRules.DO_MOB_GRIEFING);
	}

	private static void carve(ServerPlayerEntity p, ServerWorld w, Vec3d at, double radius, float maxHardness) {
		BlockPos c = BlockPos.ofFloored(at);
		int n = MathHelper.ceil(radius);
		for (BlockPos b : BlockPos.iterate(c.add(-n, -n, -n), c.add(n, n, n))) {
			if (b.toCenterPos().squaredDistanceTo(at) > radius * radius) continue;
			BlockState s = w.getBlockState(b);
			float h = s.getHardness(w, b);
			if (s.isAir() || h < 0 || h > maxHardness || w.getBlockEntity(b) != null || !p.canModifyAt(w, b) || w.getRandom().nextFloat() > .45f) continue;
			w.breakBlock(b.toImmutable(), true, p);
		}
	}

	// ------------------------------------------------------------------ suit specials

	static void special(ServerPlayerEntity p, SuitRuntime r, SuitLoadout l, boolean pressed) {
		SuitType t = l.suit();
		if (t == null) return;
		Ability a = t.special();
		if (a == Ability.FLAMETHROWER || a == Ability.WRIST_LASER) {
			r.special = pressed && l.works(SuitSlot.RIGHT_ARM);
			SuitFlag.SPECIAL.set(p, r.special);
			if (!r.special) clearLaser(p, r);
			else {
				dev.orbitwright.quest.QuestEngine.happened(p, "special");
				if (a == Ability.FLAMETHROWER) dev.orbitwright.quest.QuestEngine.happened(p, "special_flamethrower");
			}
			return;
		}
		if (!pressed) return;
		if (r.specialCooldown > 0) {
			OwNetworking.notice(p, "notice.orbitwright.cooldown", true);
			return;
		}
		if (!l.works(SuitSlot.CHEST)) {
			OwNetworking.notice(p, "notice.orbitwright.no_chest", true);
			return;
		}
		switch (a) {
			case AFTERBURNER -> afterburner(p, r, l);
			case MISSILES -> missiles(p, r);
			case SUITCASE -> foldSuitcase(p, l);
			case DISPATCH -> dispatch(p, r, l);
			case SENTRY -> {
				SuitFlag.SENTRY.set(p, !SuitFlag.SENTRY.on(p));
				OwNetworking.notice(p, SuitFlag.SENTRY.on(p) ? "notice.orbitwright.sentry_on" : "notice.orbitwright.sentry_off", false);
				r.specialCooldown = 10;
			}
			case GROUND_SLAM -> slam(p, r);
			case NANO_SHIELD, ENERGY_BLADE -> {
				SuitFlag.SPECIAL.set(p, !SuitFlag.SPECIAL.on(p));
				SuitManager.sound(p, a == Ability.NANO_SHIELD ? ModSounds.SHIELD : ModSounds.NANO_FORM, .9f, 1f);
				SuitManager.refresh(p);
				r.specialCooldown = 10;
			}
			case STRANDS -> strands(p, r);
			default -> { }
		}
		if (r.specialCooldown > 0 || a == Ability.SUITCASE && Deployments.busy(p) || a == Ability.DISPATCH) dev.orbitwright.quest.QuestEngine.happened(p, "special");
	}

	/** MK 100: how many it can hold at once, how far it reaches, when the strands have arrived, when they throw, when they are back. */
	public static final int STRANDS_MOST = 5, STRANDS_RANGE = 18, STRANDS_GRAB = 6, STRANDS_THROW = 36, STRANDS_BACK = 42;

	/** Wires of liquid metal shoot out of the back, seize whatever is in front, drag it close and throw it to the ground. */
	private static void strands(ServerPlayerEntity p, SuitRuntime r) {
		List<Integer> found = new ArrayList<>();
		Integer lock = p.getAttached(ModAttachments.TARGET);
		if (lock != null && p.getServerWorld().getEntityById(lock) instanceof LivingEntity e && grabs(p, e) && e.distanceTo(p) < STRANDS_RANGE) found.add(lock);
		if (firstEntity(p, p.getEyePos(), p.getEyePos().add(p.getRotationVector().multiply(STRANDS_RANGE)), .3) instanceof LivingEntity e && grabs(p, e) && p.canSee(e) && !found.contains(e.getId())) found.add(e.getId());
		for (LivingEntity e : hostiles(p, STRANDS_RANGE, .15)) if (found.size() < STRANDS_MOST && !found.contains(e.getId())) found.add(e.getId());
		if (found.isEmpty()) {
			OwNetworking.notice(p, "notice.orbitwright.strands_none", true);
			r.specialCooldown = 8;
			return;
		}
		if (!pay(p, 36_000)) return;
		r.strands = List.copyOf(found);
		r.strandTicks = 0;
		r.specialCooldown = cooldown(STRANDS_BACK + 50);
		p.setAttached(ModAttachments.STRANDS, r.strands);
		SuitFlag.SPECIAL.set(p, true);
		SuitManager.sound(p, ModSounds.STRANDS, 1f, 1f);
	}

	/** Nobody is dragged about who could not be hurt as well: no friends, no pets, no players where players cannot fight. */
	private static boolean grabs(ServerPlayerEntity p, LivingEntity e) {
		if (!e.isAlive() || e.isTeammate(p) || e instanceof net.minecraft.entity.Tameable pet && p.getUuid().equals(pet.getOwnerUuid())) return false;
		return !(e instanceof PlayerEntity other) || p.shouldDamagePlayer(other) && !other.getAbilities().invulnerable;
	}

	private static void tickStrands(ServerPlayerEntity p, SuitRuntime r, SuitLoadout l) {
		int t = ++r.strandTicks;
		if (t > STRANDS_BACK || !l.works(SuitSlot.CHEST) || !SuitManager.online(p)) {
			letGo(p, r);
			return;
		}
		List<Integer> left = new ArrayList<>();
		Vec3d look = p.getRotationVector(), side = new Vec3d(-look.z, 0, look.x).normalize();
		float strong = (float) OwConfig.get().pulsarDamage * boost(p);
		for (int i = 0; i < r.strands.size(); i++) {
			if (!(p.getServerWorld().getEntityById(r.strands.get(i)) instanceof LivingEntity e) || !e.isAlive() || e.distanceTo(p) > STRANDS_RANGE * 1.6 || t > STRANDS_THROW) continue;
			left.add(e.getId());
			if (t < STRANDS_GRAB) continue;
			boolean light = e.getWidth() < 3 && !(e instanceof net.minecraft.entity.boss.WitherEntity);
			if (t == STRANDS_GRAB) SuitManager.sound(p, ModSounds.STRANDS_GRAB, .8f, .95f + p.getRandom().nextFloat() * .1f);
			if (t == STRANDS_THROW) {
				if (light) e.setVelocity(look.x * .8, -1.5, look.z * .8);
				hurt(p, e, 12 * strong);
			} else {
				if (light) {
					Vec3d to = p.getEyePos().add(look.multiply(3.4 + .25 * r.strands.size())).add(side.multiply((i - (r.strands.size() - 1) / 2.) * 1.5)).subtract(0, e.getHeight() * .55, 0), v = to.subtract(e.getPos()).multiply(.30);
					e.setVelocity(v.length() > 1.3 ? v.normalize().multiply(1.3) : v);
					e.fallDistance = 0;
				}
				if ((t - STRANDS_GRAB) % 10 == 0) hurt(p, e, 4 * strong);
			}
			e.velocityModified = true;
		}
		if (!left.equals(r.strands)) {
			r.strands = List.copyOf(left);
			p.setAttached(ModAttachments.STRANDS, r.strands);
			if (left.isEmpty()) letGo(p, r);
		}
	}

	private static void hurt(ServerPlayerEntity p, LivingEntity e, float amount) {
		Vec3d v = e.getVelocity();
		e.timeUntilRegen = 0;
		e.damage(source(p, IMPACT), amount);
		e.setVelocity(v);
	}

	/** The strands come back. */
	static void letGo(ServerPlayerEntity p, SuitRuntime r) {
		if (r.strandTicks == 0 && r.strands.isEmpty()) return;
		r.strands = List.of();
		r.strandTicks = 0;
		p.removeAttached(ModAttachments.STRANDS);
		SuitFlag.SPECIAL.set(p, false);
	}

	private static boolean pay(ServerPlayerEntity p, double cost) {
		if (SuitManager.consume(p, cost)) return true;
		OwNetworking.notice(p, "notice.orbitwright.no_power", true);
		return false;
	}

	private static void afterburner(ServerPlayerEntity p, SuitRuntime r, SuitLoadout l) {
		if (!l.canFly() || !pay(p, 3500)) return;
		if (!SuitFlag.FLYING.on(p)) SuitManager.startFlight(p, false);
		SuitFlag.HOVER.set(p, false);
		SuitFlag.BOOST.set(p, true);
		r.dashTicks = 30;
		push(p, p.getRotationVector().multiply(2.6));
		r.specialCooldown = cooldown(100);
		SuitManager.sound(p, ModSounds.SONIC_BOOM, 1f, 1.1f);
		Vec3d b = p.getPos();
		p.getServerWorld().spawnParticles(ModParticles.SHOCKWAVE, b.x, b.y + .8, b.z, 0, p.getRotationVector().x, p.getRotationVector().y, p.getRotationVector().z, 1);
	}

	private static void push(ServerPlayerEntity p, Vec3d v) {
		p.setVelocity(v);
		p.velocityModified = true;
	}

	private static void missiles(ServerPlayerEntity p, SuitRuntime r) {
		List<LivingEntity> targets = new ArrayList<>();
		Integer lock = p.getAttached(ModAttachments.TARGET);
		if (lock != null && p.getServerWorld().getEntityById(lock) instanceof LivingEntity e && e.isAlive()) targets.add(e);
		for (LivingEntity e : hostiles(p, 48, .35)) if (!targets.contains(e)) targets.add(e);
		if (!pay(p, 6000)) return;
		float yaw = p.bodyYaw * MathHelper.RADIANS_PER_DEGREE;
		for (int i = 0; i < 4; i++) {
			double side = (i % 2 == 0 ? -1 : 1) * (.34 + .1 * (i / 2));
			Vec3d from = p.getEyePos().add(-MathHelper.cos(yaw) * side, .05, -MathHelper.sin(yaw) * side);
			Vec3d v = p.getRotationVector().multiply(.7).add(-MathHelper.cos(yaw) * side * .5, .35, -MathHelper.sin(yaw) * side * .5);
			MicroMissileEntity m = new MicroMissileEntity(p.getServerWorld(), p, from, v, (float) (9 * OwConfig.get().pulsarDamage) * boost(p));
			m.setTarget(targets.isEmpty() ? null : targets.get(i % targets.size()));
			p.getServerWorld().spawnEntity(m);
		}
		SuitManager.sound(p, ModSounds.MISSILE_LAUNCH, 1.2f, 1f);
		r.specialCooldown = cooldown(140);
	}

	private static void foldSuitcase(ServerPlayerEntity p, SuitLoadout l) {
		if (!l.isComplete(SuitType.MK_5)) {
			OwNetworking.notice(p, "notice.orbitwright.incomplete", true);
			return;
		}
		Deployments.fold(p, l);
	}

	/** MK 42: blast every section off the body and send it to a station, or let it hover down next to the pilot. */
	private static void dispatch(ServerPlayerEntity p, SuitRuntime r, SuitLoadout l) {
		ServerWorld w = p.getServerWorld();
		for (Entity e : w.getOtherEntities(p, p.getBoundingBox().expand(4), e -> e instanceof LivingEntity)) {
			e.damage(source(p, IMPACT), 5);
			e.addVelocity(e.getPos().subtract(p.getPos()).normalize().multiply(1.1).add(0, .35, 0));
		}
		SuitManager.setLoadout(p, SuitLoadout.EMPTY);
		SuitHolder home = SuitHolder.findSpace(w, p.getBlockPos(), 128);
		for (SuitSlot s : SuitSlot.VALUES) if (!l.get(s).isEmpty()) w.spawnEntity(SuitPieceEntity.dispatch(w, p, l.get(s).copy(), slotPos(p, s), home == null ? null : home.holderPos()));
		SuitManager.sound(p, ModSounds.RECALL, 1f, .8f);
		r.recallCooldown = 40;
	}

	public static Vec3d slotPos(PlayerEntity p, SuitSlot s) {
		float yaw = p.bodyYaw * MathHelper.RADIANS_PER_DEGREE;
		double side = switch (s) {
			case RIGHT_ARM -> .4;
			case LEFT_ARM -> -.4;
			case RIGHT_LEG -> .14;
			case LEFT_LEG -> -.14;
			default -> 0;
		} * p.getScale();
		double y = (s == SuitSlot.HELMET ? 1.6 : s.isLeg() ? .4 : 1.15) * p.getScale();
		return p.getPos().add(-MathHelper.cos(yaw) * side, y, -MathHelper.sin(yaw) * side);
	}

	private static void slam(ServerPlayerEntity p, SuitRuntime r) {
		if (!pay(p, 7000)) return;
		r.specialCooldown = cooldown(90);
		if (p.isOnGround()) {
			shockwave(p, 6.5, 15);
			return;
		}
		SuitManager.stopFlight(p);
		r.slamming = true;
		push(p, new Vec3d(p.getRotationVector().x * .5, -2.6, p.getRotationVector().z * .5));
	}

	private static void tickSlamDive(ServerPlayerEntity p, SuitRuntime r) {
		float h = p.fallDistance;
		p.fallDistance = 0;
		r.idleDrain += (int) h;
		if (p.isOnGround()) {
			r.slamming = false;
			shockwave(p, Math.min(10, 6.5 + r.idleDrain * .05), Math.min(32, 18 + r.idleDrain * .3));
			r.idleDrain = 0;
		} else if (p.isTouchingWater() || p.hasVehicle() || r.specialCooldown == 0) {
			r.slamming = false;
			r.idleDrain = 0;
		}
	}

	private static void shockwave(ServerPlayerEntity p, double radius, double damage) {
		ServerWorld w = p.getServerWorld();
		for (Entity e : w.getOtherEntities(p, p.getBoundingBox().expand(radius, 2.5, radius), e -> e instanceof LivingEntity && e.squaredDistanceTo(p) < radius * radius)) {
			double k = 1 - e.distanceTo(p) / radius * .6;
			if (e.damage(source(p, IMPACT), (float) (damage * k * OwConfig.get().pulsarDamage))) {
				e.addVelocity(e.getPos().subtract(p.getPos()).multiply(1, 0, 1).normalize().multiply(.9 * k).add(0, .75 * k, 0));
				e.velocityModified = true;
			}
		}
		BlockState ground = w.getBlockState(p.getBlockPos().down());
		if (ground.isAir()) ground = Blocks.STONE.getDefaultState();
		BlockStateParticleEffect dust = new BlockStateParticleEffect(ParticleTypes.BLOCK, ground);
		for (int ring = 1; ring <= 3; ring++) for (int i = 0; i < 14 * ring; i++) {
			double a = i * Math.PI * 2 / (14 * ring), d = radius * ring / 3;
			w.spawnParticles(dust, p.getX() + Math.cos(a) * d, p.getY() + .1, p.getZ() + Math.sin(a) * d, 3, .15, .1, .15, .3);
		}
		w.spawnParticles(ModParticles.SHOCKWAVE, p.getX(), p.getY() + .15, p.getZ(), 0, 0, 1, 0, 2.2);
		w.playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.SLAM, SoundCategory.PLAYERS, 2f, .9f);
	}

	private static void tickHeldSpecial(ServerPlayerEntity p, SuitRuntime r, SuitLoadout l) {
		SuitType t = l.suit();
		boolean flame = t != null && t.has(Ability.FLAMETHROWER);
		if (t == null || !SuitManager.online(p) || !SuitManager.consume(p, flame ? 26 : 60)) {
			r.special = false;
			SuitFlag.SPECIAL.set(p, false);
			clearLaser(p, r);
			return;
		}
		if (flame) flamethrower(p);
		else laser(p, r);
	}

	private static void flamethrower(ServerPlayerEntity p) {
		ServerWorld w = p.getServerWorld();
		Vec3d dir = p.getRotationVector();
		for (boolean left : new boolean[]{false, true}) {
			Vec3d from = palm(p, left);
			for (int i = 0; i < 3; i++) {
				Vec3d v = dir.add(w.random.nextGaussian() * .07, w.random.nextGaussian() * .07, w.random.nextGaussian() * .07);
				w.spawnParticles(ParticleTypes.FLAME, from.x, from.y, from.z, 0, v.x, v.y, v.z, .55 + w.random.nextDouble() * .2);
			}
		}
		if (p.age % 5 != 0 || p.isSubmergedInWater()) return;
		Vec3d eye = p.getEyePos();
		for (Entity e : w.getOtherEntities(p, p.getBoundingBox().expand(8), e -> e instanceof LivingEntity && e.squaredDistanceTo(p) < 56)) {
			if (e.getBoundingBox().getCenter().subtract(eye).normalize().dotProduct(dir) < .82 || !p.canSee(e)) continue;
			e.timeUntilRegen = 0;
			e.damage(source(p, FLAME), (float) (3 * OwConfig.get().pulsarDamage));
			e.setOnFireFor(4);
		}
		BlockHitResult hit = w.raycast(new RaycastContext(eye, eye.add(dir.multiply(6)), RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, p));
		if (hit.getType() == HitResult.Type.BLOCK && canGrief(w)) {
			BlockPos f = hit.getBlockPos().offset(hit.getSide());
			if (w.isAir(f) && p.canModifyAt(w, f) && net.minecraft.block.AbstractFireBlock.canPlaceAt(w, f, hit.getSide())) w.setBlockState(f, net.minecraft.block.AbstractFireBlock.getState(w, f));
		}
	}

	private static void laser(ServerPlayerEntity p, SuitRuntime r) {
		ServerWorld w = p.getServerWorld();
		Vec3d from = p.getEyePos(), end = beamEnd(p, LASER_RANGE);
		if (p.age % 5 == 0) for (Entity e : w.getOtherEntities(p, new Box(from, end).expand(1), e -> e.canHit())) {
			if (e.getBoundingBox().expand(.15).raycast(from, end).isEmpty()) continue;
			e.timeUntilRegen = 0;
			e.damage(source(p, COREBEAM), (float) (4 * OwConfig.get().pulsarDamage) * boost(p));
			e.setOnFireFor(2);
		}
		BlockPos b = BlockPos.ofFloored(end.add(p.getRotationVector().multiply(.05)));
		BlockState s = w.getBlockState(b);
		float h = s.getHardness(w, b);
		if (s.isAir() || h < 0 || h > 55 || !p.canModifyAt(w, b) || !OwConfig.get().weaponsBreakBlocks) {
			clearLaser(p, r);
			return;
		}
		if (!b.equals(r.laserPos)) {
			clearLaser(p, r);
			r.laserPos = b;
		}
		r.laserProgress += .32f / Math.max(.2f, h);
		w.setBlockBreakingInfo(-p.getId() - 1000, b, (int) (r.laserProgress * 10));
		w.spawnParticles(ModParticles.SPARK, end.x, end.y, end.z, 2, .02, .02, .02, .12);
		if (r.laserProgress >= 1) {
			clearLaser(p, r);
			Block.dropStacks(s, w, b, w.getBlockEntity(b), p, new ItemStack(net.minecraft.item.Items.DIAMOND_PICKAXE));
			w.breakBlock(b, false, p);
		}
	}

	private static void clearLaser(ServerPlayerEntity p, SuitRuntime r) {
		if (r.laserPos != null) p.getServerWorld().setBlockBreakingInfo(-p.getId() - 1000, r.laserPos, -1);
		r.laserPos = null;
		r.laserProgress = 0;
	}

	static void absorbLightning(ServerPlayerEntity p) {
		p.extinguish();                                                    // the bolt has already set its victim and the ground alight
		p.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.FIRE_RESISTANCE, 100, 0, true, false));
		SuitManager.charge(p, (int) (SuitManager.capacity(p) * .4));
		SuitRuntime r = SuitManager.runtime(p);
		r.supercharge = 600;
		SuitFlag.SUPERCHARGED.set(p, true);
		OwNetworking.notice(p, "notice.orbitwright.supercharged", false);
		SuitManager.sound(p, ModSounds.POWER_UP, 1.4f, 1.3f);
		p.getServerWorld().spawnParticles(ModParticles.ARC, p.getX(), p.getBodyY(.5), p.getZ(), 40, .5, .9, .5, .2);
	}

	// ------------------------------------------------------------------ recall

	/**
	 * Calls every recall-capable component that belongs to the pilot: from their inventory, from the ground, and from stations and
	 * gantries in loaded chunks. Each one really flies to the player and is only equipped when it arrives.
	 */
	static void recall(ServerPlayerEntity p, SuitRuntime r) {
		if (r.recallCooldown > 0) return;
		ServerWorld w = p.getServerWorld();
		UUID me = p.getUuid();
		SuitLoadout worn = SuitLoadout.of(p);
		boolean[] need = new boolean[6];
		for (SuitSlot s : SuitSlot.VALUES) need[s.ordinal()] = worn.get(s).isEmpty();
		SuitType[] lock = {worn.suit()};
		int[] sent = {0};
		record Source(ItemStack stack, Vec3d pos, Consumer<ItemStack> remove) { }
		List<Source> sources = new ArrayList<>();
		for (SuitHolder h : SuitHolder.loaded(w)) {
			if (h.holderPos().getSquaredDistance(p.getPos()) > 256 * 256 || h instanceof dev.orbitwright.block.entity.GantryBlockEntity g && g.occupied()) continue;
			for (SuitSlot s : SuitSlot.VALUES) if (!h.heldPiece(s).isEmpty()) sources.add(new Source(h.heldPiece(s), h.piecePos(s), x -> h.takePiece(s)));
		}
		for (ItemEntity e : w.getEntitiesByClass(ItemEntity.class, p.getBoundingBox().expand(96), e -> e.getStack().getItem() instanceof SuitPieceItem)) sources.add(new Source(e.getStack(), e.getPos().add(0, .3, 0), x -> e.discard()));
		for (int i = 0; i < p.getInventory().size(); i++) {
			int slot = i;
			ItemStack s = p.getInventory().getStack(i);
			if (s.getItem() instanceof SuitPieceItem) sources.add(new Source(s, p.getPos().add(p.getRotationVector().multiply(3)).add(0, 2.2, 0), x -> p.getInventory().removeStack(slot)));
		}
		for (Source src : sources) {
			SuitPieceItem item = (SuitPieceItem) src.stack.getItem();
			if (!item.suit.has(Ability.RECALL) || !me.equals(src.stack.get(ModComponents.OWNER)) || !need[item.slot.ordinal()]) continue;
			if (lock[0] == null) lock[0] = item.suit;
			if (lock[0] != item.suit) continue;
			need[item.slot.ordinal()] = false;
			ItemStack copy = src.stack.copy();
			src.remove.accept(src.stack);
			w.spawnEntity(SuitPieceEntity.recall(w, p, copy, src.pos, sent[0]++ * 4));
		}
		if (sent[0] == 0) {
			OwNetworking.notice(p, "notice.orbitwright.nothing_to_recall", true);
			p.sendMessage(net.minecraft.text.Text.translatable("notice.orbitwright.nothing_to_recall"), true);
			r.recallCooldown = 10;
			return;
		}
		SuitManager.sound(p, ModSounds.RECALL, 1f, 1f);
		dev.orbitwright.quest.QuestEngine.happened(p, "recall");
		r.recallCooldown = cooldown(60);
	}
}
