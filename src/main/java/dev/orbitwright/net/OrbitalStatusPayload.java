package dev.orbitwright.net;

import dev.orbitwright.Orbitwright;
import dev.orbitwright.orbital.Orbital;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.math.BlockPos;

/** Server to client: opens or refreshes the targeting interface. {@code canReturn}: the pilot wears the suit and the bay is free. */
public record OrbitalStatusPayload(Orbital.Status status, BlockPos site, int energy, int integrity, boolean canReturn) implements CustomPayload {
	public static final Id<OrbitalStatusPayload> ID = new Id<>(Orbitwright.id("orbital_status"));
	public static final PacketCodec<RegistryByteBuf, OrbitalStatusPayload> CODEC = PacketCodec.of((p, buf) -> {
		buf.writeEnumConstant(p.status);
		buf.writeBlockPos(p.site);
		buf.writeVarInt(p.energy);
		buf.writeVarInt(p.integrity);
		buf.writeBoolean(p.canReturn);
	}, buf -> new OrbitalStatusPayload(buf.readEnumConstant(Orbital.Status.class), buf.readBlockPos(), buf.readVarInt(), buf.readVarInt(), buf.readBoolean()));

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
