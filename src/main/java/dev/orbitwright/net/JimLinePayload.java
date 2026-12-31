package dev.orbitwright.net;

import dev.orbitwright.Orbitwright;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.text.Text;
import net.minecraft.text.TextCodecs;

/** Server to client: JIM says something. */
public record JimLinePayload(Text line, boolean warning) implements CustomPayload {
	public static final Id<JimLinePayload> ID = new Id<>(Orbitwright.id("jim_line"));
	public static final PacketCodec<RegistryByteBuf, JimLinePayload> CODEC = PacketCodec.tuple(TextCodecs.REGISTRY_PACKET_CODEC, JimLinePayload::line, PacketCodecs.BOOL, JimLinePayload::warning, JimLinePayload::new);

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
