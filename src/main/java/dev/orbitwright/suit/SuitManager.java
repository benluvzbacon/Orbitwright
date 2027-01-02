package dev.orbitwright.suit;

import dev.orbitwright.Orbitwright;
import dev.orbitwright.cinema.Deployments;
import dev.orbitwright.config.OwConfig;
import dev.orbitwright.item.SuitPieceItem;
import dev.orbitwright.net.OwNetworking;
import dev.orbitwright.registry.ModAttachments;
import dev.orbitwright.registry.ModComponents;
import dev.orbitwright.registry.ModSounds;
import dev.orbitwright.space.Space;
import dev.orbitwright.screen.SuitBayScreenHandler;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributeModifier.Operation;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Server authority over worn suits: equipment, attributes, energy, flight upkeep. Weapons live in {@link SuitAbilities}. */
public final class SuitManager {
	private static final Map<UUID, SuitRuntime> RUNTIME = new HashMap<>();
	public static final Identifier MOD = Orbitwright.id("suit");

	static SuitRuntime runtime(PlayerEntity player) {
		return RUNTIME.computeIfAbsent(player.getUuid(), u -> new SuitRuntime());
	}

	/** Blocks per tick, measured from where the player really was. */
	public static double speed(PlayerEntity player) {
		return runtime(player).speed;
	}

	public static void onJoin(ServerPlayerEntity player) {
		RUNTIME.put(player.getUuid(), new SuitRuntime());
		refresh(player);
	}

	public static void onLeave(ServerPlayerEntity player) {
		RUNTIME.remove(player.getUuid());
	}

	public static void clear() {
		RUNTIME.clear();
	}

	// ------------------------------------------------------------------ equipment

	/** Puts a component on and returns what was worn in that slot. */
	public static ItemStack equip(ServerPlayerEntity player, SuitSlot slot, ItemStack stack) {
		ItemStack old = install(player, slot, stack);
		SuitRuntime r = runtime(player);
		long now = player.getWorld().getTime();
		// one stream of nanites forms everything that is put on together
		boolean nano = stack.getItem() instanceof SuitPieceItem k && k.suit.has(Ability.NANOTECH), liquid = stack.getItem() instanceof SuitPieceItem j && j.suit.has(Ability.LIQUID_METAL), same = nano && Math.abs(now - r.flowed) < 8;
		if (nano) r.flowed = now;
		if (!same && stack.getItem() instanceof SuitPieceItem i) sound(player, liquid ? ModSounds.LIQUID_FLOW : i.suit.has(Ability.NANOTECH) ? ModSounds.NANO_FLOW : ModSounds.EQUIP, .8f, i.suit == SuitType.MK_44 ? .7f : 1f);
		return old;
	}

	/** The same without a sound, for sequences that bring their own. */
	public static ItemStack install(ServerPlayerEntity player, SuitSlot slot, ItemStack stack) {
		SuitLoadout l = SuitLoadout.of(player);
		ItemStack old = l.get(slot);
		if (stack.getItem() instanceof SuitPieceItem && !stack.contains(ModComponents.OWNER)) stack.set(ModComponents.OWNER, player.getUuid());
		setLoadout(player, l.with(slot, stack));
		return old;
	}

	public static void setLoadout(ServerPlayerEntity player, SuitLoadout loadout) {
		player.setAttached(ModAttachments.LOADOUT, loadout);
		SuitFlag.RETRACTED.set(player, false);
		if (!loadout.canFly()) stopFlight(player);
		if (loadout.get(SuitSlot.HELMET).isEmpty()) SuitFlag.FACEPLATE_OPEN.set(player, false);
		stopWeapons(player);
		removeConflictingArmor(player, loadout);
		refresh(player);
	}

	private static void removeConflictingArmor(ServerPlayerEntity player, SuitLoadout loadout) {
		for (SuitSlot s : SuitSlot.VALUES) {
			if (loadout.get(s).isEmpty()) continue;
			ItemStack vanilla = player.getEquippedStack(s.vanilla);
			if (!vanilla.isEmpty() && !vanilla.isIn(net.minecraft.registry.tag.ItemTags.SKULLS)) {
				player.equipStack(s.vanilla, ItemStack.EMPTY);
				player.getInventory().offerOrDrop(vanilla);
			}
		}
	}

	/** True when the armour is out and powered, i.e. its systems may be used. */
	public static boolean online(PlayerEntity player) {
		int f = SuitFlag.flags(player);
		return !SuitFlag.OFFLINE.in(f) && !SuitFlag.RETRACTED.in(f) && !player.isSpectator() && player.isAlive();
	}

	public static SuitUpgrades upgrades(PlayerEntity player) {
		return SuitPieceItem.upgrades(SuitLoadout.of(player).get(SuitSlot.CHEST));
	}

	// ------------------------------------------------------------------ attributes

	private static void set(ServerPlayerEntity p, RegistryEntry<EntityAttribute> attribute, double value, Operation op) {
		EntityAttributeInstance i = p.getAttributeInstance(attribute);
		if (i == null) return;
		i.removeModifier(MOD);
		if (value != 0) i.addTemporaryModifier(new EntityAttributeModifier(MOD, value, op));
	}

	/** Recomputes every bonus from what is worn right now. */
	public static void refresh(ServerPlayerEntity p) {
		SuitLoadout l = SuitLoadout.of(p);
		SuitType suit = l.suit();
		boolean out = !SuitFlag.RETRACTED.on(p);
		boolean power = suit != null && online(p) && l.works(SuitSlot.CHEST);
		double armor = 0, tough = 0, kb = 0;
		if (out) for (SuitSlot s : SuitSlot.VALUES) {
			SuitType t = l.type(s);
			if (t == null || !l.works(s)) continue;
			armor += t.armor(s);
			tough += t.frame.toughness() * .5;
			kb += t.frame.knockback();
		}
		int plating = out ? upgrades(p).plating() : 0;
		boolean arms = l.works(SuitSlot.LEFT_ARM) || l.works(SuitSlot.RIGHT_ARM), legs = l.works(SuitSlot.LEFT_LEG) && l.works(SuitSlot.RIGHT_LEG);
		boolean blade = power && suit.has(Ability.ENERGY_BLADE) && SuitFlag.SPECIAL.on(p);
		boolean heavy = out && suit == SuitType.MK_44 && l.works(SuitSlot.CHEST) && l.type(SuitSlot.LEFT_LEG) == SuitType.MK_44 && l.type(SuitSlot.RIGHT_LEG) == SuitType.MK_44;
		set(p, EntityAttributes.GENERIC_ARMOR, armor + plating * 2, Operation.ADD_VALUE);
		set(p, EntityAttributes.GENERIC_ARMOR_TOUGHNESS, tough + plating, Operation.ADD_VALUE);
		set(p, EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, Math.min(1, kb), Operation.ADD_VALUE);
		set(p, EntityAttributes.GENERIC_ATTACK_DAMAGE, power && arms ? suit.frame.melee() + (blade ? 9 : 0) : 0, Operation.ADD_VALUE);
		set(p, EntityAttributes.PLAYER_BLOCK_BREAK_SPEED, power && arms ? suit.frame.mining() - 1 : 0, Operation.ADD_MULTIPLIED_BASE);
		set(p, EntityAttributes.GENERIC_MOVEMENT_SPEED, power && legs ? suit.frame.speed() : suit != null && out && SuitFlag.OFFLINE.on(p) ? -.18 : 0, Operation.ADD_MULTIPLIED_BASE);
		set(p, EntityAttributes.GENERIC_JUMP_STRENGTH, power && legs ? suit.frame.jump() : 0, Operation.ADD_VALUE);
		set(p, EntityAttributes.GENERIC_STEP_HEIGHT, power && legs ? .5 : 0, Operation.ADD_VALUE);
		set(p, EntityAttributes.GENERIC_SAFE_FALL_DISTANCE, power && legs ? 14 : 0, Operation.ADD_VALUE);
		set(p, EntityAttributes.GENERIC_SCALE, heavy ? suit.frame.scale() - 1 : 0, Operation.ADD_VALUE);
		set(p, EntityAttributes.PLAYER_ENTITY_INTERACTION_RANGE, (heavy ? 1.8 : 0) + (blade ? 1.5 : 0), Operation.ADD_VALUE);
		set(p, EntityAttributes.PLAYER_BLOCK_INTERACTION_RANGE, heavy ? 1.8 : 0, Operation.ADD_VALUE);
		set(p, EntityAttributes.GENERIC_OXYGEN_BONUS, out && l.works(SuitSlot.HELMET) && suit != SuitType.MK_1 ? 9 : 0, Operation.ADD_VALUE);
	}

	// ------------------------------------------------------------------ energy

	public static int energy(PlayerEntity player) {
		int e = 0;
		for (ItemStack s : SuitLoadout.of(player).pieces()) e += SuitPieceItem.energy(s);
		return e;
	}

	public static int capacity(PlayerEntity player) {
		int e = 0;
		for (ItemStack s : SuitLoadout.of(player).pieces()) e += SuitPieceItem.capacity(s);
		return e;
	}

	/** Pays for something; takes nothing and returns false when there is not enough. */
	public static boolean consume(ServerPlayerEntity player, double amount) {
		if (player.isCreative()) return true;
		int need = (int) Math.ceil(amount * OwConfig.get().energyConsumption);
		if (need <= 0) return true;
		if (energy(player) < need) return false;
		runtime(player).sinceUse = 0;
		for (int i : new int[]{SuitSlot.CHEST.ordinal(), 0, 2, 3, 4, 5}) {
			need -= SuitPieceItem.drain(SuitLoadout.of(player).pieces().get(i), need);
			if (need <= 0) break;
		}
		return true;
	}

	public static int charge(ServerPlayerEntity player, int amount) {
		int left = amount;
		for (ItemStack s : SuitLoadout.of(player).pieces()) left -= SuitPieceItem.charge(s, left);
		return amount - left;
	}

	private static void tickEnergy(ServerPlayerEntity p, SuitRuntime r, SuitLoadout l) {
		ItemStack chest = l.get(SuitSlot.CHEST);
		SuitType t = l.type(SuitSlot.CHEST);
		int cap = capacity(p);
		r.sinceUse++;
		if (t != null && l.works(SuitSlot.CHEST) && energy(p) < cap) {
			double rate = t.reactor.recharge() * (1 + .25 * SuitPieceItem.upgrades(chest).reactor()) * OwConfig.get().reactorRecharge * (1 - .4 * Icing.burden(p));
			r.regen += (float) (r.sinceUse > 60 ? rate : rate * .35);      // full output only while the systems are idle
			int whole = (int) r.regen;
			r.regen -= whole;
			if (whole > 0) charge(p, whole);
		}
		int e = energy(p);
		if (SuitFlag.OFFLINE.on(p)) {
			if (cap > 0 && e >= cap * .08) {
				SuitFlag.OFFLINE.set(p, false);
				sound(p, ModSounds.POWER_UP, 1f, 1f);
				OwNetworking.notice(p, "notice.orbitwright.online", false);
				refresh(p);
			}
		} else if (cap > 0 && e <= Math.max(20, cap / 2000) && !p.isCreative()) {
			SuitFlag.OFFLINE.set(p, true);
			stopFlight(p);
			stopWeapons(p);
			SuitFlag.SENTRY.set(p, false);
			SuitFlag.SPECIAL.set(p, false);
			sound(p, ModSounds.POWER_DOWN, 1f, 1f);
			OwNetworking.notice(p, "notice.orbitwright.offline", true);
			refresh(p);
		}
		boolean low = cap > 0 && e < cap * .15 && !SuitFlag.OFFLINE.on(p);
		if (low && !SuitFlag.LOW_POWER.on(p)) OwNetworking.notice(p, "notice.orbitwright.low_power", true);
		SuitFlag.LOW_POWER.set(p, low);
		if (e != r.lastSyncedEnergy && (p.age % 4 == 0 || e == 0)) {
			r.lastSyncedEnergy = e;
			p.setAttached(ModAttachments.ENERGY, e);
		}
	}

	// ------------------------------------------------------------------ flight

	public static void startFlight(ServerPlayerEntity p, boolean emergency) {
		SuitLoadout l = SuitLoadout.of(p);
		if (SuitFlag.FLYING.on(p) || Deployments.busy(p) || !l.canFly() || !online(p) || p.hasVehicle() || p.isSleeping()) return;
		if (!consume(p, 60)) {
			OwNetworking.notice(p, "notice.orbitwright.no_power", true);
			return;
		}
		SuitFlag.FLYING.set(p, true);
		SuitFlag.HOVER.set(p, false);
		SuitFlag.EMERGENCY.set(p, emergency);
		p.getAbilities().flying = false;
		p.stopFallFlying();
		p.fallDistance = 0;
		sound(p, ModSounds.THRUSTER_START, 1f, l.type(SuitSlot.LEFT_LEG) == SuitType.MK_44 ? .7f : 1f);
	}

	public static void stopFlight(ServerPlayerEntity p) {
		if (!SuitFlag.FLYING.on(p)) return;
		SuitFlag.FLYING.set(p, false);
		SuitFlag.HOVER.set(p, false);
		SuitFlag.BOOST.set(p, false);
		SuitFlag.EMERGENCY.set(p, false);
		p.fallDistance = 0;
		sound(p, ModSounds.THRUSTER_STOP, .8f, 1f);
	}

	private static void tickFlight(ServerPlayerEntity p, SuitRuntime r, SuitLoadout l) {
		boolean flying = SuitFlag.FLYING.on(p);
		SuitType boots = l.type(SuitSlot.LEFT_LEG);
		if (flying) {
			p.fallDistance = 0;
			SuitType.Flight f = boots.flight;
			double base = boots.has(Ability.HOVER) ? f.hoverCost() : r.speed > .12 ? f.hoverCost() : f.hoverCost() * .4;
			double k = MathHelper.clamp(r.speed / Math.max(.1, f.cruise() * OwConfig.get().flightSpeed), 0, 1);
			double cost = SuitFlag.BOOST.on(p) ? f.boostCost() : MathHelper.lerp(k, base, f.cruiseCost());
			cost *= 1 - .12 * upgrades(p).thrusters();
			cost *= 1 + 1.1 * Icing.burden(p);                                // ice is heavy and has the wrong shape
			if (Space.contains(p)) cost *= .25;                                // nothing to push through
			if (p.hasVehicle() || p.isSleeping() || !online(p) || !consume(p, cost)) stopFlight(p);
			if (SuitFlag.EMERGENCY.on(p) && ++r.emergencyTicks > 45) {
				SuitFlag.EMERGENCY.set(p, false);
				r.emergencyTicks = 0;
			}
			if (r.dashTicks > 0 && --r.dashTicks == 0) SuitFlag.BOOST.set(p, false);
		} else if (l.canFly() && boots.has(Ability.EMERGENCY_FLIGHT) && online(p) && !p.getAbilities().flying && !r.slamming && r.emergencyCooldown == 0 && !p.isOnGround() && !p.isTouchingWater()) {
			// fire the emergency thrusters only when the ground is close and the fall would really hurt
			if (p.fallDistance > 9 && groundWithin(p, Math.max(6, r.speed * 9)) && energy(p) > 400 | p.isCreative()) {
				startFlight(p, true);
				r.emergencyTicks = 0;
				r.emergencyCooldown = 60;
				OwNetworking.notice(p, "notice.orbitwright.emergency", true);
			}
		}
		if (r.emergencyCooldown > 0) r.emergencyCooldown--;
		Icing.tick(p, r, l);
	}

	private static boolean groundWithin(ServerPlayerEntity p, double distance) {
		return !p.getWorld().isSpaceEmpty(p, p.getBoundingBox().stretch(0, -distance, 0));
	}

	// ------------------------------------------------------------------ main tick

	public static void tick(ServerPlayerEntity p) {
		SuitLoadout l = SuitLoadout.of(p);
		SuitRuntime r = runtime(p);
		if (r.corebeamCooldown > 0) r.corebeamCooldown--;                      // these run on while the suit is off
		if (r.specialCooldown > 0) r.specialCooldown--;
		if (r.recallCooldown > 0) r.recallCooldown--;
		if (l.isEmpty()) {
			if (SuitFlag.flags(p) != 0) p.setAttached(ModAttachments.STATE, 0);
			if (r.ice != 0) Icing.put(p, 0);
			if (r.lastSyncedEnergy != -1) {
				r.lastSyncedEnergy = -1;
				p.setAttached(ModAttachments.ENERGY, 0);
			}
			return;
		}
		Vec3d now = p.getPos();
		r.speed = r.lastPos == null || r.lastPos.squaredDistanceTo(now) > 400 ? 0 : now.distanceTo(r.lastPos);
		r.lastPos = now;
		if (!p.isAlive()) return;
		if (p.isSpectator()) {
			stopFlight(p);
			stopWeapons(p);
			return;
		}
		tickEnergy(p, r, l);
		tickFlight(p, r, l);
		SuitAbilities.tick(p, r, l);
		if (p.age % 20 == 0) removeConflictingArmor(p, l);
		if (p.age % 40 == 0 && !SuitFlag.RETRACTED.on(p) && l.type(SuitSlot.CHEST) != null && l.type(SuitSlot.CHEST).has(Ability.SELF_REPAIR) && online(p)) selfRepair(p, l);
	}

	private static void selfRepair(ServerPlayerEntity p, SuitLoadout l) {
		boolean living = l.type(SuitSlot.CHEST).has(Ability.LIQUID_METAL);
		if (living && p.getHealth() < p.getMaxHealth() && consume(p, 900)) p.heal(1);          // it closes over other wounds as well
		for (SuitSlot s : SuitSlot.VALUES) {
			ItemStack stack = l.get(s);
			if (stack.isEmpty() || !stack.isDamaged() || !l.type(s).has(Ability.SELF_REPAIR)) continue;
			if (!consume(p, 500)) return;
			mend(p, s, living ? 90 : 12);
		}
	}

	private static void player(ServerPlayerEntity p, SuitLoadout l, boolean recompute) {
		p.setAttached(ModAttachments.LOADOUT, l.copy());
		if (recompute) refresh(p);
	}

	/** Components have been hit: everybody has to see it, and what has failed stops working. */
	static void worn(ServerPlayerEntity p, SuitLoadout l, boolean broke) {
		player(p, l, broke);
		if (!broke) return;
		sound(p, ModSounds.POWER_DOWN, .7f, 1.5f);
		OwNetworking.notice(p, "notice.orbitwright.component_lost", true);
		if (!SuitLoadout.of(p).canFly()) stopFlight(p);
	}

	/** Repairs what the player wears. @return whether there was something to do */
	public static boolean mend(ServerPlayerEntity p, SuitSlot s, int points) {
		SuitLoadout l = SuitLoadout.of(p);
		ItemStack stack = l.get(s);
		boolean broken = SuitPieceItem.isBroken(stack);
		if (!SuitWear.mend(stack, points)) return false;
		player(p, l, broken);
		return true;
	}

	// ------------------------------------------------------------------ controls

	public static void handleAction(ServerPlayerEntity p, SuitAction action, boolean pressed, int value) {
		SuitLoadout l = SuitLoadout.of(p);
		SuitRuntime r = runtime(p);
		if (!p.isAlive() || p.isSpectator()) return;
		if (Deployments.busy(p)) {                                             // hands full
			if (pressed && (action == SuitAction.DEPLOY_SKIP || action == SuitAction.DEPLOY_ABORT)) Deployments.control(p, action == SuitAction.DEPLOY_SKIP);
			return;
		}
		if (action == SuitAction.OPEN_BAY) {
			if (pressed) {
				SuitBayScreenHandler.open(p);
				dev.orbitwright.quest.QuestEngine.happened(p, "suit_bay");
			}
			return;
		}
		if (action == SuitAction.STEP_OUT) {
			if (pressed) Deployments.stepOut(p);
			return;
		}
		if (action == SuitAction.RECALL) {
			if (pressed) SuitAbilities.recall(p, r);
			return;
		}
		if (!pressed && (action == SuitAction.PULSAR_LEFT || action == SuitAction.PULSAR_RIGHT)) r.held[action == SuitAction.PULSAR_LEFT ? 0 : 1] = false;
		if (l.isEmpty()) return;
		if (action == SuitAction.FACEPLATE) {
			if (pressed) {
				faceplate(p, l);
				dev.orbitwright.quest.QuestEngine.happened(p, "faceplate");
			}
			return;
		}
		if (SuitFlag.RETRACTED.on(p)) return;
		if (SuitFlag.OFFLINE.on(p)) {
			if (pressed && action != SuitAction.TARGET && action != SuitAction.BOOST) OwNetworking.notice(p, "notice.orbitwright.no_power", true);
			return;
		}
		switch (action) {
			case FLIGHT_ON -> {
				if (SuitFlag.FLYING.on(p)) SuitFlag.EMERGENCY.set(p, false);
				else startFlight(p, false);
			}
			case FLIGHT_OFF -> stopFlight(p);
			case HOVER -> {
				SuitType t = l.type(SuitSlot.LEFT_LEG);
				if (!pressed || !SuitFlag.FLYING.on(p) || t == null) break;
				if (!t.has(Ability.HOVER)) OwNetworking.notice(p, "notice.orbitwright.no_hover", true);
				else SuitFlag.HOVER.set(p, !SuitFlag.HOVER.on(p));
			}
			case BOOST -> {
				boolean on = pressed && SuitFlag.FLYING.on(p) && !SuitFlag.HOVER.on(p);
				if (on || r.dashTicks == 0) SuitFlag.BOOST.set(p, on);
			}
			case PULSAR_LEFT -> SuitAbilities.pulsar(p, r, l, true, pressed);
			case PULSAR_RIGHT -> SuitAbilities.pulsar(p, r, l, false, pressed);
			case COREBEAM -> SuitAbilities.corebeam(p, r, l, pressed);
			case SPECIAL -> SuitAbilities.special(p, r, l, pressed);
			case TARGET -> {
				SuitType h = l.type(SuitSlot.HELMET);
				p.setAttached(ModAttachments.TARGET, pressed && h != null && h.has(Ability.TARGETING) ? value : -1);
				if (pressed) {
					p.playSoundToPlayer(ModSounds.LOCK_ON, SoundCategory.PLAYERS, .7f, 1f);
					if (h != null && h.has(Ability.TARGETING)) dev.orbitwright.quest.QuestEngine.happened(p, "target");
				}
			}
			default -> { }
		}
	}

	/** Nanotech suits flow back into the housing; the others flip the faceplate. */
	private static void faceplate(ServerPlayerEntity p, SuitLoadout l) {
		SuitType chest = l.type(SuitSlot.CHEST);
		boolean liquid = chest != null && chest.has(Ability.LIQUID_METAL);
		if (liquid && !SuitFlag.RETRACTED.on(p) && !p.isSneaking() && l.type(SuitSlot.HELMET) == chest) {        // only the hood
			boolean open = !SuitFlag.FACEPLATE_OPEN.on(p);
			SuitFlag.FACEPLATE_OPEN.set(p, open);
			sound(p, open ? ModSounds.LIQUID_OPEN : ModSounds.LIQUID_CLOSE, .8f, 1f);
		} else if (chest != null && chest.has(Ability.NANOTECH)) {
			boolean retract = !SuitFlag.RETRACTED.on(p);
			if (liquid) SuitFlag.FACEPLATE_OPEN.set(p, false);
			if (retract) {
				stopFlight(p);
				stopWeapons(p);
				SuitFlag.SPECIAL.set(p, false);
			}
			SuitFlag.RETRACTED.set(p, retract);
			sound(p, liquid ? retract ? ModSounds.LIQUID_RETRACT : ModSounds.LIQUID_FLOW : retract ? ModSounds.NANO_RETRACT : ModSounds.NANO_FLOW, 1f, 1f);
			refresh(p);
		} else if (!l.get(SuitSlot.HELMET).isEmpty()) {
			SuitFlag.FACEPLATE_OPEN.set(p, !SuitFlag.FACEPLATE_OPEN.on(p));
			sound(p, ModSounds.FACEPLATE, .8f, SuitFlag.FACEPLATE_OPEN.on(p) ? 1.1f : .95f);
		}
	}

	static void stopWeapons(ServerPlayerEntity p) {
		SuitRuntime r = runtime(p);
		SuitAbilities.letGo(p, r);
		r.charge[0] = r.charge[1] = -1;
		r.held[0] = r.held[1] = false;
		r.corebeam = -1;
		r.special = false;
		SuitFlag.CHARGE_LEFT.set(p, false);
		SuitFlag.CHARGE_RIGHT.set(p, false);
		SuitFlag.COREBEAM_CHARGE.set(p, false);
		SuitFlag.COREBEAM_FIRE.set(p, false);
		SuitType t = SuitLoadout.of(p).suit();
		if (t != null && (t.has(Ability.FLAMETHROWER) || t.has(Ability.WRIST_LASER) || t.has(Ability.STRANDS))) SuitFlag.SPECIAL.set(p, false);
	}

	/** Death: components drop like the rest of the inventory unless keepInventory is on. */
	public static void onDeath(ServerPlayerEntity p) {
		stopFlight(p);
		stopWeapons(p);
		p.setAttached(ModAttachments.STATE, 0);
		if (p.getWorld().getGameRules().getBoolean(net.minecraft.world.GameRules.KEEP_INVENTORY)) return;
		SuitLoadout l = SuitLoadout.of(p);
		p.setAttached(ModAttachments.LOADOUT, SuitLoadout.EMPTY);
		for (ItemStack s : l.pieces()) if (!s.isEmpty()) p.dropItem(s.copy(), true, false);
	}

	public static void sound(ServerPlayerEntity p, SoundEvent sound, float volume, float pitch) {
		p.getWorld().playSound(null, p.getX(), p.getBodyY(.5), p.getZ(), sound, SoundCategory.PLAYERS, volume, pitch);
	}
}
