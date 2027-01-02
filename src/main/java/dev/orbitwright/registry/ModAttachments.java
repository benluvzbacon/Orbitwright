package dev.orbitwright.registry;

import dev.orbitwright.Orbitwright;
import dev.orbitwright.cinema.Deployment;
import dev.orbitwright.suit.SuitLoadout;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.PacketCodecs;

public final class ModAttachments {
	/** Worn suit components: saved with the player and shown to everyone tracking them. */
	public static final AttachmentType<SuitLoadout> LOADOUT = AttachmentRegistry.create(Orbitwright.id("loadout"),
			b -> b.persistent(SuitLoadout.CODEC).copyOnDeath().syncWith(SuitLoadout.PACKET_CODEC, AttachmentSyncPredicate.all()));
	/** Bit set of {@link dev.orbitwright.suit.SuitFlag}. */
	public static final AttachmentType<Integer> STATE = AttachmentRegistry.create(Orbitwright.id("state"),
			b -> b.syncWith(PacketCodecs.VAR_INT, AttachmentSyncPredicate.all()));
	/** Exact energy, only sent to the wearer. */
	public static final AttachmentType<Integer> ENERGY = AttachmentRegistry.create(Orbitwright.id("energy"),
			b -> b.syncWith(PacketCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()));
	/** Entity id of the locked target, only sent to the wearer. */
	public static final AttachmentType<Integer> TARGET = AttachmentRegistry.create(Orbitwright.id("target"),
			b -> b.syncWith(PacketCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()));

	/** What the strands of an MK 100 are reaching for, entity ids; shown to everyone. */
	public static final AttachmentType<java.util.List<Integer>> STRANDS = AttachmentRegistry.create(Orbitwright.id("strands"),
			b -> b.syncWith(PacketCodecs.VAR_INT.<java.util.List<Integer>>collect(PacketCodecs.toList(8)).cast(), AttachmentSyncPredicate.all()));

	/** How much ice there is on the suit, 0..1000; shown to everyone. */
	public static final AttachmentType<Integer> ICE = AttachmentRegistry.create(Orbitwright.id("ice"),
			b -> b.persistent(com.mojang.serialization.Codec.INT).syncWith(PacketCodecs.VAR_INT, AttachmentSyncPredicate.all()));
	/** Tenths of a degree around the pilot, only sent to the wearer. */
	public static final AttachmentType<Integer> COLD = AttachmentRegistry.create(Orbitwright.id("cold"),
			b -> b.syncWith(PacketCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()));

	/** A suit-up that is running: saved, so a component in mid-air survives a crash, and shown to everyone. */
	public static final AttachmentType<Deployment> DEPLOYMENT = AttachmentRegistry.create(Orbitwright.id("deployment"),
			b -> b.persistent(Deployment.CODEC).syncWith(Deployment.PACKET_CODEC, AttachmentSyncPredicate.all()));

	/** Present while a JIM earpiece is carried: it is shown in the ear. */
	public static final AttachmentType<Boolean> EARPIECE = AttachmentRegistry.create(Orbitwright.id("earpiece"),
			b -> b.syncWith(PacketCodecs.BOOL.cast(), AttachmentSyncPredicate.all()));

	/** Where the pilot left the Earth and the Moon, to come back to the same place. */
	public static final AttachmentType<dev.orbitwright.space.Journey.Log> VOYAGE = AttachmentRegistry.create(Orbitwright.id("voyage"),
			b -> b.persistent(dev.orbitwright.space.Journey.Log.CODEC).copyOnDeath());

	/** Which components of the current MK 1 a player has made on an anvil, one bit each. */
	public static final AttachmentType<Integer> FORGED = AttachmentRegistry.create(Orbitwright.id("forged"),
			b -> b.persistent(com.mojang.serialization.Codec.INT).copyOnDeath());

	/** How far a player has come in the quest book; only they need to know. */
	public static final AttachmentType<dev.orbitwright.quest.QuestLog> QUESTS = AttachmentRegistry.create(Orbitwright.id("quests"),
			b -> b.persistent(dev.orbitwright.quest.QuestLog.CODEC).copyOnDeath().syncWith(dev.orbitwright.quest.QuestLog.PACKET_CODEC, AttachmentSyncPredicate.targetOnly()));

	public static void init() { }
}
