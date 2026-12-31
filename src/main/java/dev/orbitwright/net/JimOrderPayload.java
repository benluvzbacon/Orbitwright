package dev.orbitwright.net;

import dev.orbitwright.Orbitwright;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** Client to server: a button of the earpiece's panel. {@code suit}: ordinal, or -1 to send the worn suit back. */
public record JimOrderPayload(int suit) implements CustomPayload {
	public static final Id<JimOrderPayload> ID = new Id<>(Orbitwright.id("jim_order"));
	public static final PacketCodec<RegistryByteBuf, JimOrderPayload> CODEC = PacketCodec.of((p, buf) -> buf.writeByte(p.suit), buf -> new JimOrderPayload(buf.readByte()));

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
