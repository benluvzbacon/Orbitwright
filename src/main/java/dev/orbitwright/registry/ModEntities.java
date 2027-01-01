package dev.orbitwright.registry;

import dev.orbitwright.Orbitwright;
import dev.orbitwright.entity.MicroMissileEntity;
import dev.orbitwright.entity.OrbitalPodEntity;
import dev.orbitwright.entity.PulsarBoltEntity;
import dev.orbitwright.entity.StandingSuitEntity;
import dev.orbitwright.entity.StarshipEntity;
import dev.orbitwright.entity.SuitPieceEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;

public final class ModEntities {
	public static final EntityType<PulsarBoltEntity> PULSAR_BOLT = register("pulsar_bolt", EntityType.Builder.<PulsarBoltEntity>create(PulsarBoltEntity::new, SpawnGroup.MISC).dimensions(.3f, .3f).maxTrackingRange(10).trackingTickInterval(2).disableSummon());
	public static final EntityType<MicroMissileEntity> MICRO_MISSILE = register("micro_missile", EntityType.Builder.<MicroMissileEntity>create(MicroMissileEntity::new, SpawnGroup.MISC).dimensions(.25f, .25f).maxTrackingRange(8).trackingTickInterval(1).disableSummon());
	public static final EntityType<SuitPieceEntity> SUIT_PIECE = register("suit_piece", EntityType.Builder.<SuitPieceEntity>create(SuitPieceEntity::new, SpawnGroup.MISC).dimensions(.5f, .5f).maxTrackingRange(8).trackingTickInterval(1).makeFireImmune().disableSummon());

	public static final EntityType<OrbitalPodEntity> ORBITAL_POD = register("orbital_pod", EntityType.Builder.<OrbitalPodEntity>create(OrbitalPodEntity::new, SpawnGroup.MISC).dimensions(2.2f, 4.4f).maxTrackingRange(16).trackingTickInterval(20).makeFireImmune().disableSummon());

	public static final EntityType<StarshipEntity> STARSHIP = register("starship", EntityType.Builder.<StarshipEntity>create(StarshipEntity::new, SpawnGroup.MISC).dimensions(4f, 2.6f).eyeHeight(1.7f).maxTrackingRange(20).trackingTickInterval(1).makeFireImmune().disableSummon());

	public static final EntityType<StandingSuitEntity> STANDING_SUIT = register("standing_suit", EntityType.Builder.<StandingSuitEntity>create(StandingSuitEntity::new, SpawnGroup.MISC).dimensions(.8f, 1.95f).maxTrackingRange(10).trackingTickInterval(10).makeFireImmune().disableSummon());

	public static final EntityType<dev.orbitwright.entity.WorkshopBotEntity> WORKSHOP_BOT = register("workshop_bot", EntityType.Builder.<dev.orbitwright.entity.WorkshopBotEntity>create(dev.orbitwright.entity.WorkshopBotEntity::new, SpawnGroup.MISC).dimensions(.95f, 1.3f).eyeHeight(1.2f).maxTrackingRange(8).trackingTickInterval(3).makeFireImmune());

	public static final EntityType<dev.orbitwright.entity.RiftEntity> RIFT = register("rift", EntityType.Builder.<dev.orbitwright.entity.RiftEntity>create(dev.orbitwright.entity.RiftEntity::new, SpawnGroup.MISC).dimensions(1.5f, 3.2f).maxTrackingRange(12).trackingTickInterval(20).makeFireImmune().disableSummon());

	private static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
		return Registry.register(Registries.ENTITY_TYPE, Orbitwright.id(name), builder.build());
	}

	public static void init() {
		net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(WORKSHOP_BOT, dev.orbitwright.entity.WorkshopBotEntity.attributes());
	}
}
