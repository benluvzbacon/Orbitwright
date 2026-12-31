package dev.orbitwright.net;

import dev.orbitwright.Orbitwright;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

import java.util.List;

/** Client to server (operators only): new gameplay settings, in the order of {@link OwNetworking#gameplayValues()}. */
public record ConfigPayload(List<Double> values) implements CustomPayload {
	public static final Id<ConfigPayload> ID = new Id<>(Orbitwright.id("config"));
	public static final PacketCodec<RegistryByteBuf, ConfigPayload> CODEC = PacketCodecs.DOUBLE.<RegistryByteBuf>cast().collect(PacketCodecs.toList(32)).xmap(ConfigPayload::new, ConfigPayload::values);

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
