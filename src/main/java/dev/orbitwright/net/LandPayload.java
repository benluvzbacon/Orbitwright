package dev.orbitwright.net;

import dev.orbitwright.Orbitwright;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Server to client: one square of distant land. */
public record LandPayload(Identifier world, int level, int x, int z, byte[] packed) implements CustomPayload {
	public static final Id<LandPayload> ID = new Id<>(Orbitwright.id("land"));
	public static final PacketCodec<RegistryByteBuf, LandPayload> CODEC = PacketCodec.of((p, buf) -> {
		buf.writeIdentifier(p.world);
		buf.writeVarInt(p.level);
		buf.writeInt(p.x);
		buf.writeInt(p.z);
		buf.writeByteArray(p.packed);
	}, buf -> new LandPayload(buf.readIdentifier(), buf.readVarInt(), buf.readInt(), buf.readInt(), buf.readByteArray(32768)));

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
