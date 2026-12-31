package dev.orbitwright.suit;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;

/** Upgrade levels (0-3) installed in a chestplate at the Advanced Assembly Table. */
public record SuitUpgrades(int reactor, int thrusters, int pulsars, int plating) {
	public static final int MAX = 3;
	public static final SuitUpgrades NONE = new SuitUpgrades(0, 0, 0, 0);
	public static final Codec<SuitUpgrades> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.intRange(0, MAX).optionalFieldOf("reactor", 0).forGetter(SuitUpgrades::reactor),
			Codec.intRange(0, MAX).optionalFieldOf("thrusters", 0).forGetter(SuitUpgrades::thrusters),
			Codec.intRange(0, MAX).optionalFieldOf("pulsars", 0).forGetter(SuitUpgrades::pulsars),
			Codec.intRange(0, MAX).optionalFieldOf("plating", 0).forGetter(SuitUpgrades::plating)).apply(i, SuitUpgrades::new));
	public static final PacketCodec<PacketByteBuf, SuitUpgrades> PACKET_CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, SuitUpgrades::reactor, PacketCodecs.VAR_INT, SuitUpgrades::thrusters,
			PacketCodecs.VAR_INT, SuitUpgrades::pulsars, PacketCodecs.VAR_INT, SuitUpgrades::plating, SuitUpgrades::new);

	public enum Kind {
		REACTOR, THRUSTERS, PULSARS, PLATING;

		public String key() {
			return name().toLowerCase(java.util.Locale.ROOT);
		}
	}

	public int get(Kind kind) {
		return switch (kind) {
			case REACTOR -> reactor;
			case THRUSTERS -> thrusters;
			case PULSARS -> pulsars;
			case PLATING -> plating;
		};
	}

	public SuitUpgrades plus(Kind kind) {
		return new SuitUpgrades(kind == Kind.REACTOR ? Math.min(MAX, reactor + 1) : reactor, kind == Kind.THRUSTERS ? Math.min(MAX, thrusters + 1) : thrusters,
				kind == Kind.PULSARS ? Math.min(MAX, pulsars + 1) : pulsars, kind == Kind.PLATING ? Math.min(MAX, plating + 1) : plating);
	}
}
