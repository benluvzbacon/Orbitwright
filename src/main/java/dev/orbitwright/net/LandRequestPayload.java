package dev.orbitwright.net;

import dev.orbitwright.Orbitwright;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Client to server: squares of distant land it would like to see, the most wanted first; x in the upper half, z in the lower. */
public record LandRequestPayload(Identifier world, int level, long[] tiles) implements CustomPayload {
	public static final Id<LandRequestPayload> ID = new Id<>(Orbitwright.id("land_request"));
	public static final PacketCodec<RegistryByteBuf, LandRequestPayload> CODEC = PacketCodec.of((p, buf) -> {
		buf.writeIdentifier(p.world);
		buf.writeVarInt(p.level);
		buf.writeLongArray(p.tiles);
	}, buf -> new LandRequestPayload(buf.readIdentifier(), buf.readVarInt(), buf.readLongArray(null, 64)));

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
