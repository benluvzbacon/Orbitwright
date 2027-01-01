package dev.orbitwright.net;

import dev.orbitwright.Orbitwright;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

import java.util.List;

/** Server to client: clouds, storm, wind and tornadoes of the world the player is in. */
public record SkyPayload(float cover, float storm, float angle, float wind, List<Funnel> funnels) implements CustomPayload {
	/** @param down 0..1, how far the funnel has come down */
	public record Funnel(int id, double x, double y, double z, float down, float strength, float radius, long seed) { }

	public static final Id<SkyPayload> ID = new Id<>(Orbitwright.id("sky"));
	public static final PacketCodec<RegistryByteBuf, SkyPayload> CODEC = PacketCodec.of((p, b) -> {
		b.writeFloat(p.cover).writeFloat(p.storm).writeFloat(p.angle).writeFloat(p.wind);
		b.writeCollection(p.funnels, (x, f) -> {
			x.writeVarInt(f.id);
			x.writeDouble(f.x).writeDouble(f.y).writeDouble(f.z).writeFloat(f.down).writeFloat(f.strength).writeFloat(f.radius).writeLong(f.seed);
		});
	}, b -> new SkyPayload(b.readFloat(), b.readFloat(), b.readFloat(), b.readFloat(), b.readList(x -> new Funnel(x.readVarInt(), x.readDouble(), x.readDouble(), x.readDouble(), x.readFloat(), x.readFloat(), x.readFloat(), x.readLong()))));

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
