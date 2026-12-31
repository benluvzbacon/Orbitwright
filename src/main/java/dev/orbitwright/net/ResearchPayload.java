package dev.orbitwright.net;

import dev.orbitwright.Orbitwright;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** Server to client: bit mask of unlocked suits. */
public record ResearchPayload(int mask) implements CustomPayload {
	public static final Id<ResearchPayload> ID = new Id<>(Orbitwright.id("research"));
	public static final PacketCodec<RegistryByteBuf, ResearchPayload> CODEC = PacketCodecs.INTEGER.<RegistryByteBuf>cast().xmap(ResearchPayload::new, ResearchPayload::mask);

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
