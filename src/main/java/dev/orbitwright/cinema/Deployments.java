package dev.orbitwright.cinema;

import dev.orbitwright.block.entity.GantryBlockEntity;
import dev.orbitwright.block.entity.SuitcaseBlockEntity;
import dev.orbitwright.entity.OrbitalPodEntity;
import dev.orbitwright.entity.StandingSuitEntity;
import dev.orbitwright.item.SuitcaseItem;
import dev.orbitwright.net.OwNetworking;
import dev.orbitwright.registry.ModAttachments;
import dev.orbitwright.registry.ModParticles;
import dev.orbitwright.registry.ModSounds;
import dev.orbitwright.suit.SuitAbilities;
import dev.orbitwright.suit.SuitFlag;
import dev.orbitwright.suit.SuitLoadout;
import dev.orbitwright.suit.SuitManager;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.ActionResult;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Runs suit-ups on the server. Components are only ever in one place: in the gantry or suitcase until they are taken, then in the
 * deployment (saved with the player), then on the body. Whatever interrupts a sequence, nothing is lost.
 */
public final class Deployments {
	private static final Map<UUID, Integer> TIME = new HashMap<>();
	private static final List<ItemStack> NOTHING = java.util.Collections.nCopies(6, ItemStack.EMPTY);

	public static void init() {
		UseItemCallback.EVENT.register((player, world, hand) -> busy(player) ? TypedActionResult.fail(player.getStackInHand(hand)) : TypedActionResult.pass(ItemStack.EMPTY));
		UseBlockCallback.EVENT.register((player, world, hand, hit) -> busy(player) ? ActionResult.FAIL : ActionResult.PASS);
		UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> busy(player) ? ActionResult.FAIL : ActionResult.PASS);
		AttackBlockCallback.EVENT.register((player, world, hand, pos, side) -> busy(player) ? ActionResult.FAIL : ActionResult.PASS);
		AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> busy(player) ? ActionResult.FAIL : ActionResult.PASS);
	}

	public static boolean busy(PlayerEntity player) {
		return player.hasAttached(ModAttachments.DEPLOYMENT);
	}

	private static boolean refuse(ServerPlayerEntity p, String why) {
		p.sendMessage(net.minecraft.text.Text.translatable("message.orbitwright." + why), true);
		return false;
	}

	private static boolean fit(ServerPlayerEntity p) {
		return !busy(p) && p.isAlive() && !p.isSpectator() && !p.hasVehicle() && !p.isSleeping();
	}

	private static void begin(ServerPlayerEntity p, Deployment d) {
		SuitManager.stopFlight(p);
		p.stopUsingItem();
		p.closeHandledScreen();
		TIME.put(p.getUuid(), 0);
		p.setAttached(ModAttachments.DEPLOYMENT, d);
	}

	// ------------------------------------------------------------------ ways to start

	public static boolean gantry(ServerPlayerEntity p, GantryBlockEntity g, SuitType suit, BlockPos site, float yaw) {
		if (!fit(p)) return false;
		int mask = 0;
		for (SuitSlot s : SuitSlot.VALUES) if (!g.heldPiece(s).isEmpty()) mask |= 1 << s.ordinal();
		if (mask == 0) return false;
		Vec3d at = Vec3d.ofBottomCenter(site).add(0, suit == SuitType.MK_44 ? .4625 : .4625, 0);
		begin(p, new Deployment(suit == SuitType.MK_44 ? Deployment.Kind.HEAVY : Deployment.Kind.GANTRY, suit, p.getWorld().getTime(), mask, site, at, yaw, NOTHING));
		return true;
	}

	/** Walks up to a suitcase standing on the ground. */
	public static boolean suitcase(ServerPlayerEntity p, SuitcaseBlockEntity be) {
		if (!fit(p)) return false;
		if (!be.isPacked()) return refuse(p, "suitcase_empty");
		if (!SuitLoadout.of(p).isEmpty()) return refuse(p, "already_suited");
		Vec3d box = Vec3d.ofBottomCenter(be.getPos()), away = p.getPos().subtract(box).multiply(1, 0, 1);
		away = away.lengthSquared() < 1e-3 ? new Vec3d(0, 0, 1) : away.normalize();
		// stand where there is room, as near as possible to where the player came from
		Vec3d best = null;
		for (int i = 0; i < 16 && best == null; i++) {
			double a = (i % 2 == 0 ? 1 : -1) * (i + 1) / 2 * Math.PI / 8;
			Vec3d d = new Vec3d(away.x * Math.cos(a) - away.z * Math.sin(a), 0, away.x * Math.sin(a) + away.z * Math.cos(a)), at = box.add(d.multiply(.62));
			if (p.getWorld().isSpaceEmpty(p, p.getDimensions(net.minecraft.entity.EntityPose.STANDING).getBoxAt(at).contract(.02).offset(0, .03, 0))) best = at;
		}
		if (best == null) return refuse(p, "no_room");
		Vec3d look = box.subtract(best);
		begin(p, new Deployment(Deployment.Kind.CASE, SuitType.MK_5, p.getWorld().getTime(), 63, be.getPos(), best, (float) Math.toDegrees(MathHelper.atan2(-look.x, look.z)), NOTHING));
		return true;
	}

	/** Suits up out of the hand; the caller has already taken the item away. */
	public static void fromHand(ServerPlayerEntity p, List<ItemStack> pieces) {
		begin(p, new Deployment(Deployment.Kind.HAND_CASE, SuitType.MK_5, p.getWorld().getTime(), 63, p.getBlockPos(), p.getPos(), p.getYaw(), copy(pieces)));
	}

	public static boolean canStart(ServerPlayerEntity p) {
		return fit(p);
	}

	public static boolean fold(ServerPlayerEntity p, SuitLoadout l) {
		if (!fit(p) || !l.isComplete(SuitType.MK_5)) return false;
		if (!p.isOnGround()) {                                                 // in the air there is no time for a show
			SuitManager.setLoadout(p, SuitLoadout.EMPTY);
			p.getInventory().offerOrDrop(SuitcaseItem.pack(l));
			SuitManager.sound(p, ModSounds.EQUIP, 1f, .85f);
			return true;
		}
		List<ItemStack> cargo = copy(l.pieces());
		SuitManager.setLoadout(p, SuitLoadout.EMPTY);
		begin(p, new Deployment(Deployment.Kind.FOLD, SuitType.MK_5, p.getWorld().getTime(), 63, p.getBlockPos(), p.getPos(), p.bodyYaw, cargo));
		return true;
	}

	/** Steps into an open Mammoth; its components come along as cargo. */
	public static boolean heavy(ServerPlayerEntity p, OrbitalPodEntity pod, List<ItemStack> pieces) {
		if (!fit(p)) return false;
		int mask = 0;
		for (SuitSlot s : SuitSlot.VALUES) if (!pieces.get(s.ordinal()).isEmpty()) mask |= 1 << s.ordinal();
		begin(p, new Deployment(Deployment.Kind.HEAVY, SuitType.MK_44, p.getWorld().getTime(), mask, pod.getBlockPos(), pod.getPos(), pod.getYaw(), copy(pieces)));
		return true;
	}

	/** Climbs out of the Mammoth, which is no longer theirs at this point. */
	public static boolean climbOut(ServerPlayerEntity p, float yaw) {
		if (!fit(p) || !p.isOnGround()) return false;
		begin(p, new Deployment(Deployment.Kind.HEAVY_OUT, SuitType.MK_44, p.getWorld().getTime(), 63, p.getBlockPos(), p.getPos(), yaw, NOTHING));
		return true;
	}

	/** Everything that is needed for a suit to stand by itself. */
	private static boolean stands(SuitLoadout l) {
		return !l.get(SuitSlot.CHEST).isEmpty() && !l.get(SuitSlot.LEFT_LEG).isEmpty() && !l.get(SuitSlot.RIGHT_LEG).isEmpty();
	}

	/** How far behind the suit its wearer comes to a halt. */
	public static final double BEHIND = 1.5;

	/** Opens the suit at the back and leaves it standing. From this moment on its components are in the entity. */
	public static boolean stepOut(ServerPlayerEntity p) {
		SuitLoadout l = SuitLoadout.of(p);
		if (l.isEmpty() || !fit(p)) return false;
		if (SuitFlag.RETRACTED.on(p)) return refuse(p, "stand_retracted");
		if (!stands(l)) return refuse(p, "stand_incomplete");
		if (!p.isOnGround()) return refuse(p, "stand_ground");
		boolean heavy = l.type(SuitSlot.CHEST) == SuitType.MK_44;
		Float yaw = heavy ? Float.valueOf(p.bodyYaw) : behind(p, p.bodyYaw);
		if (yaw == null) return refuse(p, "stand_room");
		SuitType suit = l.type(SuitSlot.CHEST);
		int mask = 0;
		for (SuitSlot s : SuitSlot.VALUES) if (!l.get(s).isEmpty()) mask |= 1 << s.ordinal();
		Vec3d at = p.getPos();
		SuitManager.stopFlight(p);
		StandingSuitEntity e = new StandingSuitEntity(p.getServerWorld(), p, at, yaw, copy(l.pieces()));
		if (!p.getServerWorld().spawnEntity(e)) return false;
		dev.orbitwright.quest.QuestEngine.happened(p, "step_out");
		SuitManager.setLoadout(p, SuitLoadout.EMPTY);
		begin(p, new Deployment(heavy ? Deployment.Kind.HEAVY_STAY : Deployment.Kind.STEP_OUT, suit, p.getWorld().getTime(), mask, p.getBlockPos(), at, yaw, NOTHING));
		return true;
	}

	/** The direction nearest to {@code yaw} in which there is room and firm ground behind the player. */
	@org.jetbrains.annotations.Nullable
	private static Float behind(ServerPlayerEntity p, float yaw) {
		ServerWorld w = p.getServerWorld();
		net.minecraft.util.math.Box box = p.getDimensions(net.minecraft.entity.EntityPose.STANDING).getBoxAt(p.getPos()).contract(.02).offset(0, .03, 0);
		for (int i = 0; i < 24; i++) {
			float to = yaw + (i % 2 == 0 ? -1 : 1) * ((i + 1) / 2) * 15;
			Vec3d back = Vec3d.fromPolar(0, to).multiply(-BEHIND);
			boolean free = true;
			for (int k = 1; k <= 4 && free; k++) free = w.isSpaceEmpty(p, box.offset(back.multiply(k / 4.0)));
			if (free && !w.isSpaceEmpty(p, box.offset(back).offset(0, -.6, 0))) return MathHelper.wrapDegrees(to);
		}
		return null;
	}

	/** Back into a suit that stands around. Its components travel with the player from here on. */
	public static boolean stepIn(ServerPlayerEntity p, StandingSuitEntity e, SuitType suit, List<ItemStack> pieces) {
		if (!fit(p)) return false;
		int mask = 0;
		for (SuitSlot s : SuitSlot.VALUES) if (!pieces.get(s.ordinal()).isEmpty()) mask |= 1 << s.ordinal();
		begin(p, new Deployment(suit == SuitType.MK_44 ? Deployment.Kind.HEAVY : Deployment.Kind.STEP_IN, suit, p.getWorld().getTime(), mask, e.getBlockPos(), e.getPos(), e.getYaw(), copy(pieces)));
		return true;
	}

	/** Distance at which a suit lands in front of whoever called it. */
	private static final double CANOPY = 2.7;

	/**
	 * A suit called from storage arrives.
	 *
	 * @param site where it comes from, or the player's own place when that is somewhere else entirely
	 * @param pick {@link Deployment.Kind#CANOPY} or {@link Deployment.Kind#PREHENSILE}; a suit that has no room to land comes in pieces
	 */
	public static boolean call(ServerPlayerEntity p, SuitType suit, List<ItemStack> pieces, BlockPos site, Deployment.Kind pick) {
		if (!fit(p)) return false;
		int mask = 0;
		for (SuitSlot s : SuitSlot.VALUES) if (s.ordinal() < pieces.size() && !pieces.get(s.ordinal()).isEmpty()) mask |= 1 << s.ordinal();
		if (mask == 0) return false;
		Vec3d at = p.getPos();
		float yaw = p.getYaw();
		if (pick == Deployment.Kind.CANOPY) {
			Vec3d land = null;
			for (int i = 0; i < 12 && land == null; i++) {
				float to = p.getYaw() + (i % 2 == 0 ? -1 : 1) * (i + 1) / 2 * 30;
				land = landing(p, to);
				if (land != null) yaw = to;
			}
			if (land == null || mask != 63) pick = Deployment.Kind.PREHENSILE;
			else at = land;
		}
		begin(p, new Deployment(pick, suit, p.getWorld().getTime(), mask, site, at, pick == Deployment.Kind.CANOPY ? yaw : open(p, p.getYaw()), copy(pieces)));
		return true;
	}

	/** Level ground under open sky a few steps in front of the player, and nothing in between. */
	@org.jetbrains.annotations.Nullable
	private static Vec3d landing(ServerPlayerEntity p, float yaw) {
		Vec3d dir = Vec3d.fromPolar(0, yaw), at = p.getPos().add(dir.multiply(CANOPY));
		net.minecraft.util.math.Box box = p.getDimensions(net.minecraft.entity.EntityPose.STANDING).getBoxAt(at);
		ServerWorld w = p.getServerWorld();
		if (!w.isSkyVisible(BlockPos.ofFloored(at.add(0, 1, 0))) || !w.isSkyVisible(BlockPos.ofFloored(p.getPos().add(0, 1, 0)))) return null;
		for (int i = 0; i <= 3; i++) if (!w.isSpaceEmpty(p, box.offset(dir.multiply(-CANOPY * i / 3 * .95)).contract(.02).offset(0, .03, 0))) return null;
		for (int i = 0; i < 4; i++) if (w.isSpaceEmpty(p, new net.minecraft.util.math.Box(at.x - .1, at.y - .2, at.z - .1, at.x + .1, at.y - .02, at.z + .1).offset(i % 2 * .5 - .25, 0, i / 2 * .5 - .25))) return null;
		return at;
	}

	/** Whoever stands in front of a wall turns towards the room, so that there is something to see and parts can get at them. */
	private static float open(ServerPlayerEntity p, float yaw) {
		float best = yaw;
		double most = -1;
		Vec3d eye = p.getPos().add(0, 1.3, 0);
		for (int i = 0; i < 12; i++) {
			float to = yaw + (i % 2 == 0 ? -1 : 1) * ((i + 1) / 2) * 30;
			double room = -((i + 1) / 2) * .10;
			for (int a = -60; a <= 60; a += 30) {
				Vec3d end = eye.add(Vec3d.fromPolar(-4, to + a).multiply(4));
				room += p.getWorld().raycast(new net.minecraft.world.RaycastContext(eye, end, net.minecraft.world.RaycastContext.ShapeType.COLLIDER, net.minecraft.world.RaycastContext.FluidHandling.NONE, p)).getPos().distanceTo(eye) / 4 * (a == 0 ? 2.5 : Math.abs(a) == 30 ? 1.6 : 1);
			}
			if (room > most + .3) {
				most = room;
				best = to;
			}
		}
		return best;
	}

	/** The parts of a suit let go of its wearer and fly home; they have been put away already. */
	public static boolean sendBack(ServerPlayerEntity p, SuitType suit, int mask, BlockPos site) {
		if (!fit(p) || !p.isOnGround()) return false;
		begin(p, new Deployment(Deployment.Kind.RETURN, suit, p.getWorld().getTime(), mask, site, p.getPos(), open(p, p.bodyYaw), NOTHING));
		return true;
	}

	private static List<ItemStack> copy(List<ItemStack> pieces) {
		List<ItemStack> l = new ArrayList<>(6);
		for (int i = 0; i < 6; i++) l.add(i < pieces.size() ? pieces.get(i).copy() : ItemStack.EMPTY);
		return List.copyOf(l);
	}

	// ------------------------------------------------------------------ running

	public static void tick(ServerPlayerEntity p) {
		Deployment d = Deployment.of(p);
		if (d == null) return;
		Integer started = TIME.get(p.getUuid());
		if (started == null) {                                                 // the world was closed in the middle of it
			finish(p);
			return;
		}
		int t = started + 1;
		TIME.put(p.getUuid(), t);
		Sequence s = d.sequence();
		if (!p.isAlive()) return;
		double off = p.getPos().distanceTo(d.anchor());
		if (p.isSpectator() || p.hasVehicle() || off > (t <= s.ready ? 9 : 4)) {
			if (d.kind() == Deployment.Kind.GANTRY || d.kind() == Deployment.Kind.CASE && t < Sequence.GRAB || heldByGantry(p, d)) end(p);
			else finish(p);
			return;
		}
		int there = d.kind() == Deployment.Kind.HEAVY ? Sequence.SEATED : d.kind().isOut() || d.kind() == Deployment.Kind.STEP_OUT ? -1 : s.ready;
		if (t == there && off > .35) p.requestTeleport(d.anchor().x, d.anchor().y, d.anchor().z);
		p.fallDistance = 0;
		if (d.kind() == Deployment.Kind.CASE && t == Sequence.GRAB && !grab(p, d)) {
			end(p);
			return;
		}
		for (Sequence.Cue c : s.cues) if (c.tick() == t) play(p, d, c);
		if (!d.kind().isLeaving()) {
			for (Sequence.Step step : s.steps) {
				if (step.lock() == t) install(p, step.slot());
				if (d.has(step.slot()) && t >= step.arrive() && t <= step.lock() + 3 && t % 2 == 0) sparks(p, s, step, t);
			}
			if (t == s.finale) online(p, d);
		}
		if (t >= s.end) finish(p);
	}

	private static boolean heldByGantry(ServerPlayerEntity p, Deployment d) {
		return p.getWorld().getBlockEntity(d.site()) instanceof GantryBlockEntity;
	}

	private static boolean grab(ServerPlayerEntity p, Deployment d) {
		if (!(p.getWorld().getBlockEntity(d.site()) instanceof SuitcaseBlockEntity be) || !be.isPacked()) return false;
		List<ItemStack> pieces = be.take();
		p.getWorld().removeBlock(d.site(), false);
		p.setAttached(ModAttachments.DEPLOYMENT, new Deployment(d.kind(), d.suit(), d.start(), d.mask(), d.site(), d.anchor(), d.yaw(), copy(pieces)));
		return true;
	}

	/** A suit without plates has nothing that could clank. */
	@org.jetbrains.annotations.Nullable
	private static net.minecraft.sound.SoundEvent liquid(net.minecraft.sound.SoundEvent usual) {
		if (usual == ModSounds.RIG_UNFOLD) return ModSounds.LIQUID_OPEN;
		if (usual == ModSounds.PLATE_SHUT || usual == ModSounds.EQUIP) return ModSounds.LIQUID_CLOSE;
		if (usual == ModSounds.FACEPLATE) return ModSounds.LIQUID_CLOSE;
		return usual == ModSounds.RIG_HYDRAULIC || usual == ModSounds.RIG_LATCH ? null : usual;
	}

	private static void play(ServerPlayerEntity p, Deployment d, Sequence.Cue c) {
		Vec3d at = c.slot() == null ? d.anchor().add(0, d.kind() == Deployment.Kind.GANTRY ? 2 : .6, 0) : SuitAbilities.slotPos(p, c.slot());
		net.minecraft.sound.SoundEvent sound = d.suit().has(dev.orbitwright.suit.Ability.LIQUID_METAL) ? liquid(c.sound()) : c.sound();
		if (sound == null) return;
		p.getWorld().playSound(null, at.x, at.y, at.z, sound, SoundCategory.PLAYERS, c.volume(), c.pitch() * (.98f + p.getRandom().nextFloat() * .04f));
	}

	private static void sparks(ServerPlayerEntity p, Sequence s, Sequence.Step step, int t) {
		ServerWorld w = p.getServerWorld();
		Vec3d at = SuitAbilities.slotPos(p, step.slot());
		boolean chest = step.slot() == SuitSlot.CHEST, last = t >= step.lock() - 1;
		switch (s.style) {
			case INDUSTRIAL -> {
				w.spawnParticles(ModParticles.SPARK, at.x, at.y, at.z, last ? 12 : 5, .16, .2, .16, last ? .22 : .13);
				if (t % 4 == 0) w.spawnParticles(ModParticles.STEAM, at.x, at.y, at.z, 1, .12, .16, .12, .015);
				if (last && (chest || step.slot() == SuitSlot.HELMET)) w.spawnParticles(ModParticles.STEAM, at.x, at.y, at.z, 14, .2, .15, .2, .07);
			}
			case PRECISE, POWERED -> w.spawnParticles(ModParticles.SPARK, at.x, at.y, at.z, last ? 7 : 2, chest ? .22 : .12, .18, chest ? .22 : .12, last ? .12 : .06);
			case CANOPY, PREHENSILE, STEP_IN -> {
				if (last) w.spawnParticles(ModParticles.SPARK, at.x, at.y, at.z, 7, chest ? .22 : .12, .18, chest ? .22 : .12, .1);
			}
			case HEAVY -> {
				w.spawnParticles(ModParticles.SPARK, at.x, at.y, at.z, last ? 16 : 3, .35, .35, .35, .15);
				if (last) w.spawnParticles(ModParticles.STEAM, at.x, at.y, at.z, 16, .4, .3, .4, .09);
			}
			default -> {
				if (last) w.spawnParticles(ModParticles.ARC, at.x, at.y, at.z, 3, .12, .16, .12, .02);
			}
		}
	}

	private static void install(ServerPlayerEntity p, SuitSlot slot) {
		Deployment d = Deployment.of(p);
		if (d == null || !d.has(slot)) return;
		ItemStack piece = d.cargo().size() > slot.ordinal() ? d.cargo().get(slot.ordinal()) : ItemStack.EMPTY;
		if (piece.isEmpty() && p.getWorld().getBlockEntity(d.site()) instanceof GantryBlockEntity g && g.reservedFor(p)) {
			piece = g.heldPiece(slot).copy();
			if (!piece.isEmpty()) g.takePiece(slot);
		} else p.setAttached(ModAttachments.DEPLOYMENT, d.without(slot));
		if (piece.isEmpty()) return;
		ItemStack old = SuitManager.install(p, slot, piece);
		if (!old.isEmpty()) p.getInventory().offerOrDrop(old);
	}

	private static void online(ServerPlayerEntity p, Deployment d) {
		ServerWorld w = p.getServerWorld();
		Vec3d c = SuitAbilities.chest(p), l = Vec3d.fromPolar(0, p.bodyYaw);
		w.spawnParticles(ModParticles.ARC, c.x, c.y, c.z, d.kind() == Deployment.Kind.HEAVY ? 40 : 18, .35, .5, .35, .08);
		w.spawnParticles(ModParticles.SHOCKWAVE, c.x + l.x * .2, c.y, c.z + l.z * .2, 0, l.x, 0, l.z, 1);
		w.spawnParticles(ModParticles.PLASMA, c.x, c.y, c.z, 14, .1, .1, .1, .16);
		OwNetworking.notice(p, "notice.orbitwright.suit_ready", false);
	}

	// ------------------------------------------------------------------ endings

	/** Puts everything that is left on at once: the end of a sequence, the skip key, danger, or a world that was closed. */
	public static void finish(ServerPlayerEntity p) {
		Deployment d = Deployment.of(p);
		if (d == null) return;
		if (d.kind() == Deployment.Kind.FOLD) {
			end(p);
			p.getInventory().offerOrDrop(SuitcaseItem.pack(d.cargo()));
			return;
		}
		if (d.kind().isLeaving()) {
			end(p);
			return;
		}
		if (d.kind() == Deployment.Kind.CASE && d.cargo().stream().allMatch(ItemStack::isEmpty) && p.getWorld().getBlockEntity(d.site()) instanceof SuitcaseBlockEntity) grab(p, d);
		boolean early = TIME.getOrDefault(p.getUuid(), 999) < d.sequence().finale;
		for (SuitSlot s : SuitSlot.VALUES) install(p, s);
		if (early && !SuitLoadout.of(p).isEmpty()) {
			SuitManager.sound(p, ModSounds.EQUIP, 1f, 1f);
			SuitManager.sound(p, ModSounds.SUIT_BOOT, .8f, 1.1f);
		}
		end(p);
	}

	/** Stops where it is: what is not on the body yet stays in the machine it is in. */
	private static void end(ServerPlayerEntity p) {
		Deployment d = Deployment.of(p);
		p.removeAttached(ModAttachments.DEPLOYMENT);
		TIME.remove(p.getUuid());
		if (d != null && p.getWorld().getBlockEntity(d.site()) instanceof GantryBlockEntity g) g.released(p);
	}

	public static void control(ServerPlayerEntity p, boolean skip) {
		Deployment d = Deployment.of(p);
		if (d == null) return;
		if (!skip && d.kind() == Deployment.Kind.STEP_IN && TIME.getOrDefault(p.getUuid(), 0) < d.sequence().steps.stream().mapToInt(Sequence.Step::lock).min().orElse(0)) {
			p.getServerWorld().spawnEntity(new StandingSuitEntity(p.getServerWorld(), p, d.anchor(), d.yaw(), copy(d.cargo())));      // changed their mind
			end(p);
		} else if (!skip && d.kind().isCall() && TIME.getOrDefault(p.getUuid(), 0) < d.sequence().steps.stream().mapToInt(Sequence.Step::lock).min().orElse(0) && dev.orbitwright.jim.Jim.callOff(p, d)) end(p);
		else if (skip || !(heldByGantry(p, d) || d.kind() == Deployment.Kind.CASE && TIME.getOrDefault(p.getUuid(), 0) < Sequence.GRAB)) finish(p);
		else end(p);
	}

	/** An attack leaves no time for ceremony. */
	public static void hurt(ServerPlayerEntity p) {
		Deployment d = Deployment.of(p);
		if (d != null && TIME.getOrDefault(p.getUuid(), 0) >= 1) finish(p);
	}

	/** Before the suit is dropped or kept: everything still in the air belongs to it. */
	public static void onDeath(ServerPlayerEntity p) {
		Deployment d = Deployment.of(p);
		if (d == null) return;
		for (int i = 0; i < d.cargo().size(); i++) if (!d.cargo().get(i).isEmpty()) SuitManager.install(p, SuitSlot.VALUES[i], d.cargo().get(i).copy());
		end(p);
	}

	/** The time is forgotten, the cargo is saved with the player; the next tick after coming back puts it on. */
	public static void onLeave(ServerPlayerEntity p) {
		Deployment d = Deployment.of(p);
		if (d != null && p.getWorld().getBlockEntity(d.site()) instanceof GantryBlockEntity g) g.released(p);
		TIME.remove(p.getUuid());
	}

	/** Another way of getting dressed takes over (commands). */
	public static void cancel(ServerPlayerEntity p) {
		if (busy(p)) finish(p);
	}

	public static void clear() {
		TIME.clear();
	}
}
