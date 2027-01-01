package dev.orbitwright.net;

import dev.orbitwright.Orbitwright;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** Server to client: a lightning bolt that is only light and sound. Everybody sees the same one, it grows out of the seed. */
public record BoltPayload(Kind kind, double x, double y, double z, long seed, int colour, float power) implements CustomPayload {
	public enum Kind {
		/** From the cloud to the ground. */
		GROUND,
		/** Stays in the clouds: a flash, and branches that crawl along below them. */
		CLOUD
	}

	public static final Id<BoltPayload> ID = new Id<>(Orbitwright.id("bolt"));
	public static final PacketCodec<RegistryByteBuf, BoltPayload> CODEC = PacketCodec.of((p, b) -> {
		b.writeEnumConstant(p.kind);
		b.writeDouble(p.x).writeDouble(p.y).writeDouble(p.z).writeLong(p.seed).writeInt(p.colour).writeFloat(p.power);
	}, b -> new BoltPayload(b.readEnumConstant(Kind.class), b.readDouble(), b.readDouble(), b.readDouble(), b.readLong(), b.readInt(), b.readFloat()));

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
