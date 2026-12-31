package dev.orbitwright.net;

import dev.orbitwright.Orbitwright;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.math.BlockPos;

/** Client to server: buttons of the targeting interface. */
public record OrbitalRequestPayload(Request request, BlockPos site) implements CustomPayload {
	public enum Request { SCAN, DEPLOY, RETURN }

	public static final Id<OrbitalRequestPayload> ID = new Id<>(Orbitwright.id("orbital_request"));
	public static final PacketCodec<RegistryByteBuf, OrbitalRequestPayload> CODEC = PacketCodec.of((p, buf) -> {
		buf.writeEnumConstant(p.request);
		buf.writeBlockPos(p.site);
	}, buf -> new OrbitalRequestPayload(buf.readEnumConstant(Request.class), buf.readBlockPos()));

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
