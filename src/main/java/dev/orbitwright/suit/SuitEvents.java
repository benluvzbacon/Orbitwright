package dev.orbitwright.suit;

import dev.orbitwright.registry.ModSounds;
import dev.orbitwright.cinema.Deployments;
import dev.orbitwright.space.Space;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.Vec3d;

public final class SuitEvents {
	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			dev.orbitwright.multiverse.Multiverse.tick(server);
			dev.orbitwright.workshop.Bots.tick(server);
			for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
				Deployments.tick(p);
				Space.tick(p);
				SuitManager.tick(p);
				dev.orbitwright.jim.Jim.tick(p);
				dev.orbitwright.quest.QuestEngine.tick(p);
			}
		});
		ServerLifecycleEvents.SERVER_STARTED.register(dev.orbitwright.multiverse.Homes::open);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			dev.orbitwright.multiverse.Homes.close();
			dev.orbitwright.multiverse.Escape.clear();
			SuitManager.clear();
			Deployments.clear();
			Space.clear();
			dev.orbitwright.jim.Jim.clear();
			dev.orbitwright.workshop.Bots.clear();
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (!(entity instanceof ServerPlayerEntity p)) return;
			Deployments.onDeath(p);
			SuitManager.onDeath(p);
		});
		ServerPlayerEvents.AFTER_RESPAWN.register((old, now, alive) -> {
			Space.onLeave(old);
			SuitManager.onJoin(now);
		});
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			if (entity instanceof ServerPlayerEntity p && source.getAttacker() != null && taken > 0) Deployments.hurt(p);
		});
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
			if (dev.orbitwright.entity.StarshipEntity.of(entity) != null && !source.isIn(net.minecraft.registry.tag.DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;       // the hull holds
			if (!(entity instanceof ServerPlayerEntity p) || SuitLoadout.of(p).isEmpty() || !SuitManager.online(p)) return true;
			SuitType chest = SuitLoadout.of(p).type(SuitSlot.CHEST);
			if (chest == null) return true;
			if (source.isOf(DamageTypes.LIGHTNING_BOLT) && chest.has(Ability.LIGHTNING_ABSORPTION)) {
				SuitAbilities.absorbLightning(p);
				return false;
			}
			if (chest.has(Ability.NANO_SHIELD) && SuitFlag.SPECIAL.on(p) && source.getPosition() != null) {
				Vec3d to = source.getPosition().subtract(p.getPos()).multiply(1, 0, 1).normalize();
				Vec3d look = p.getRotationVector().multiply(1, 0, 1).normalize();
				if (to.dotProduct(look) > .1 && SuitManager.consume(p, 150 + amount * 220)) {
					SuitManager.sound(p, ModSounds.SHIELD, 1f, 1f);
					return false;
				}
			}
			return true;
		});
	}
}
