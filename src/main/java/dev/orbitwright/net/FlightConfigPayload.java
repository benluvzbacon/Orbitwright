package dev.orbitwright.net;

import dev.orbitwright.Orbitwright;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** Server to client: flight is simulated by the pilot's client, with the server's settings, and space begins where the server says. */
public record FlightConfigPayload(double speed, double acceleration, double space) implements CustomPayload {
	public static final Id<FlightConfigPayload> ID = new Id<>(Orbitwright.id("flight_config"));
	public static final PacketCodec<RegistryByteBuf, FlightConfigPayload> CODEC = PacketCodec.tuple(PacketCodecs.DOUBLE, FlightConfigPayload::speed, PacketCodecs.DOUBLE, FlightConfigPayload::acceleration, PacketCodecs.DOUBLE, FlightConfigPayload::space, FlightConfigPayload::new);

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
