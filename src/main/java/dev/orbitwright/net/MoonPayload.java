package dev.orbitwright.net;

import dev.orbitwright.Orbitwright;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.math.BlockPos;

import java.util.List;

/** What the ground of the Moon is made from, the place the way there ends at, and the sites near the pilot. */
public record MoonPayload(long seed, BlockPos goal, List<Mark> marks) implements CustomPayload {
	/** Kind of a mark that is no {@link dev.orbitwright.moon.LunarSite}. */
	public static final int CAVE = 3;
	public static final Id<MoonPayload> ID = new Id<>(Orbitwright.id("moon"));

	public record Mark(int kind, BlockPos pos) {
		static final PacketCodec<RegistryByteBuf, Mark> CODEC = PacketCodec.tuple(PacketCodecs.VAR_INT, Mark::kind, BlockPos.PACKET_CODEC, Mark::pos, Mark::new);
	}

	public static final PacketCodec<RegistryByteBuf, MoonPayload> CODEC = PacketCodec.tuple(PacketCodecs.VAR_LONG, MoonPayload::seed, BlockPos.PACKET_CODEC, MoonPayload::goal, Mark.CODEC.collect(PacketCodecs.toList(32)), MoonPayload::marks, MoonPayload::new);

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
