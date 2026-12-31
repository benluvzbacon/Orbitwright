package dev.orbitwright.net;

import dev.orbitwright.Orbitwright;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** Client to server: what somebody aboard the shuttle does besides steering. */
public record ShipPayload(int what) implements CustomPayload {
	public static final int CRUISE = 0, BOOST = 1, LEAVE = 2, FIRE = 3, CEASE = 4;
	public static final Id<ShipPayload> ID = new Id<>(Orbitwright.id("ship"));
	public static final PacketCodec<RegistryByteBuf, ShipPayload> CODEC = PacketCodec.of((p, buf) -> buf.writeByte(p.what), buf -> new ShipPayload(buf.readByte()));

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
