package dev.orbitwright.net;

import dev.orbitwright.Orbitwright;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** Server to client: something strange happens for a moment. */
public record AnomalyPayload(Kind kind, double x, double y, double z, long seed, float power) implements CustomPayload {
	public enum Kind {
		/** The gate in the sky flares up. */
		PULSE,
		/** Everything shakes. */
		TREMOR,
		/** Lights and a voice out of nowhere. */
		WHISPER,
		/** The ground lets go of a piece of itself. */
		LIFT,
		/** For a moment nothing weighs anything. */
		DRIFT
	}

	public static final Id<AnomalyPayload> ID = new Id<>(Orbitwright.id("anomaly"));
	public static final PacketCodec<RegistryByteBuf, AnomalyPayload> CODEC = PacketCodec.of((p, b) -> {
		b.writeEnumConstant(p.kind);
		b.writeDouble(p.x).writeDouble(p.y).writeDouble(p.z).writeLong(p.seed).writeFloat(p.power);
	}, b -> new AnomalyPayload(b.readEnumConstant(Kind.class), b.readDouble(), b.readDouble(), b.readDouble(), b.readLong(), b.readFloat()));

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
