package dev.orbitwright.net;

import dev.orbitwright.Orbitwright;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** Server to client: a warning line for the helmet HUD. */
public record NoticePayload(String key, boolean warning) implements CustomPayload {
	public static final Id<NoticePayload> ID = new Id<>(Orbitwright.id("notice"));
	public static final PacketCodec<RegistryByteBuf, NoticePayload> CODEC = PacketCodec.tuple(PacketCodecs.STRING, NoticePayload::key, PacketCodecs.BOOL, NoticePayload::warning, NoticePayload::new);

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
