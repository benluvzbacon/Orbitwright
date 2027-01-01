package dev.orbitwright.net;

import dev.orbitwright.Orbitwright;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** Server to client: state of all Earths, see {@link dev.orbitwright.multiverse.Multiverse#snapshot}. */
public record MultiversePayload(NbtCompound state) implements CustomPayload {
	public static final Id<MultiversePayload> ID = new Id<>(Orbitwright.id("multiverse"));
	public static final PacketCodec<RegistryByteBuf, MultiversePayload> CODEC = PacketCodec.tuple(PacketCodecs.NBT_COMPOUND, MultiversePayload::state, MultiversePayload::new);

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
