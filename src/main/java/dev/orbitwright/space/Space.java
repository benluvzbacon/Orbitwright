package dev.orbitwright.space;

import dev.orbitwright.Orbitwright;
import dev.orbitwright.config.OwConfig;
import dev.orbitwright.net.OwNetworking;
import dev.orbitwright.suit.SuitFlag;
import dev.orbitwright.suit.SuitLoadout;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
import net.minecraft.advancement.AdvancementEntry;
import net.minecraft.entity.Entity;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Weight and air beyond the sky. Earth orbit is the top of the Overworld: no portal and no loading screen, only altitude.
 * The way to the Moon and the Moon itself are worlds of their own, see {@link Journey}.
 */
public final class Space {
	public static final RegistryKey<DamageType> VACUUM = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, Orbitwright.id("vacuum"));
	private static final Identifier WEIGHT = Orbitwright.id("space");
	/** Air lost per tick without a sealed suit; vanilla gives 4 back in the same tick. */
	private static final int LEAK = 10;

	public enum Zone { AIR, ORBIT, DEEP, MOON }

	private static final Map<UUID, Zone> THERE = new HashMap<>();
	private static final Map<UUID, Double> HEAVY = new HashMap<>();

	public static Zone zone(Entity e) {
		RegistryKey<World> world = e.getWorld().getRegistryKey();
		if (world == Voyage.MOON) return Zone.MOON;
		if (world == Voyage.DEEP) return Zone.DEEP;
		return world == World.OVERWORLD && e.getY() >= OwConfig.spaceAltitude() ? Zone.ORBIT : Zone.AIR;
	}

	/** Free fall: Earth orbit and the way to the Moon. */
	public static boolean contains(Entity e) {
		Zone z = zone(e);
		return z == Zone.ORBIT || z == Zone.DEEP;
	}

	/** No air, no drag, no sound of wind. */
	public static boolean airless(Entity e) {
		return zone(e) != Zone.AIR;
	}

	/** A closed, powered suit keeps its air in. The MK 1 has gaps everywhere. */
	public static boolean sealed(PlayerEntity p) {
		if (SuitFlag.FACEPLATE_OPEN.on(p) || SuitFlag.RETRACTED.on(p) || SuitFlag.OFFLINE.on(p)) return false;
		SuitLoadout l = SuitLoadout.of(p);
		for (SuitSlot s : SuitSlot.VALUES) if (!l.works(s) || l.type(s) == SuitType.MK_1) return false;
		return true;
	}

	/** Is there something to breathe, although the pilot is beyond the sky? */
	public static boolean supplied(ServerPlayerEntity p) {
		return LifeSupport.covers(p.getServerWorld(), p.getEyePos());
	}

	public static void tick(ServerPlayerEntity p) {
		Zone there = zone(p), was = THERE.getOrDefault(p.getUuid(), Zone.AIR);
		if (there != was) {
			THERE.put(p.getUuid(), there);
			String say = switch (there) {
				case ORBIT -> was == Zone.DEEP ? "back_in_orbit" : "space";
				case DEEP -> was == Zone.MOON ? "homeward" : "outbound";
				case MOON -> "moon";
				case AIR -> p.getWorld().getRegistryKey() == World.OVERWORLD && was == Zone.ORBIT ? "reentry" : null;
			};
			if (say != null) OwNetworking.notice(p, "notice.orbitwright." + say, false);
			if (there != Zone.AIR) grant(p, there == Zone.MOON ? "moon" : "space");
			HEAVY.remove(p.getUuid());
		}
		if (p.age % 10 == 0 || there != was) weigh(p, there);
		if (p.age % 10 == 0 && (p.getWorld().getRegistryKey() == World.OVERWORLD || there == Zone.DEEP || there == Zone.MOON)) PlanetMap.tick(p, there == Zone.DEEP || there == Zone.MOON);
		Journey.tick(p, there);
		if (there == Zone.AIR || !p.isAlive() || p.isCreative() || p.isSpectator() || !OwConfig.get().vacuum || dev.orbitwright.entity.StarshipEntity.of(p) != null || sealed(p) || supplied(p)) return;
		if (p.age % 60 == 0 || p.getAir() == p.getMaxAir()) OwNetworking.notice(p, "notice.orbitwright.vacuum", true);
		int air = p.getAir() - LEAK;
		if (air <= -20) {
			air = 0;
			p.damage(p.getDamageSources().create(VACUUM), 2);
		}
		p.setAir(air);
	}

	// ------------------------------------------------------------------ weight

	/** The Moon pulls with a sixth; a heavy frame still wants to stay down, and legs that are meant for running throw a pilot far. */
	private static void weigh(ServerPlayerEntity p, Zone zone) {
		SuitType legs = zone == Zone.MOON && !SuitFlag.RETRACTED.on(p) ? SuitLoadout.of(p).type(SuitSlot.LEFT_LEG) : null;
		double bulk = legs == null ? 0 : legs.frame.scale() - 1, spring = legs == null ? 0 : legs.frame.jump();
		double key = zone.ordinal() * 100 + bulk * 10 + spring;
		if (Double.valueOf(key).equals(HEAVY.put(p.getUuid(), key))) return;
		// in orbit a little weight is left, so everybody sinks back to the planet in the end
		modify(p, EntityAttributes.GENERIC_GRAVITY, zone == Zone.ORBIT ? -.93 : zone == Zone.DEEP ? -1 : zone == Zone.MOON ? -.8345 + bulk * .10 : 0);
		modify(p, EntityAttributes.GENERIC_JUMP_STRENGTH, zone == Zone.MOON ? -.20 - bulk * .3 + spring * .5 : 0);
		modify(p, EntityAttributes.GENERIC_FALL_DAMAGE_MULTIPLIER, zone == Zone.MOON ? -.8 : 0);
		EntityAttributeInstance safe = p.getAttributeInstance(EntityAttributes.GENERIC_SAFE_FALL_DISTANCE);
		if (safe != null) {
			safe.removeModifier(WEIGHT);
			if (zone == Zone.MOON) safe.addTemporaryModifier(new EntityAttributeModifier(WEIGHT, 13, EntityAttributeModifier.Operation.ADD_VALUE));
		}
	}

	private static void modify(ServerPlayerEntity p, RegistryEntry<EntityAttribute> what, double by) {
		EntityAttributeInstance a = p.getAttributeInstance(what);
		if (a == null) return;
		a.removeModifier(WEIGHT);
		if (by != 0) a.addTemporaryModifier(new EntityAttributeModifier(WEIGHT, by, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
	}

	static void grant(ServerPlayerEntity p, String advancement) {
		AdvancementEntry entry = p.server.getAdvancementLoader().get(Orbitwright.id(advancement));
		if (entry != null) p.getAdvancementTracker().grantCriterion(entry, "done");
	}

	/** Also after a respawn: the new body starts without the modifiers. */
	public static void onLeave(ServerPlayerEntity p) {
		THERE.remove(p.getUuid());
		HEAVY.remove(p.getUuid());
		PlanetMap.forget(p.getUuid());
		Journey.forget(p.getUuid());
	}

	public static void clear() {
		THERE.clear();
		HEAVY.clear();
		PlanetMap.clear();
		dev.orbitwright.horizon.HorizonServer.clear();
		Journey.clear();
		LifeSupport.clear();
	}
}
