package dev.orbitwright.net;

import dev.orbitwright.Orbitwright;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.util.List;

/** Server to client: opens or refreshes the panel of the earpiece. */
public record JimPanelPayload(List<Entry> bays, int worn, boolean orbit) implements CustomPayload {
	/** @param suit -1 for an empty bay; @param distance in blocks, -1 in another world */
	public record Entry(int suit, int mask, int charge, int integrity, String name, Identifier dimension, BlockPos pos, int distance, boolean standing) {
		static final PacketCodec<RegistryByteBuf, Entry> CODEC = PacketCodec.of((e, buf) -> {
			buf.writeByte(e.suit);
			buf.writeByte(e.mask);
			buf.writeByte(e.charge);
			buf.writeByte(e.integrity);
			buf.writeString(e.name);
			buf.writeIdentifier(e.dimension);
			buf.writeBlockPos(e.pos);
			buf.writeInt(e.distance);
			buf.writeBoolean(e.standing);
		}, buf -> new Entry(buf.readByte(), buf.readByte(), buf.readByte(), buf.readByte(), buf.readString(), buf.readIdentifier(), buf.readBlockPos(), buf.readInt(), buf.readBoolean()));
	}

	public static final Id<JimPanelPayload> ID = new Id<>(Orbitwright.id("jim_panel"));
	public static final PacketCodec<RegistryByteBuf, JimPanelPayload> CODEC = PacketCodec.of((p, buf) -> {
		buf.writeCollection(p.bays, (b, e) -> Entry.CODEC.encode((RegistryByteBuf) b, e));
		buf.writeByte(p.worn);
		buf.writeBoolean(p.orbit);
	}, buf -> new JimPanelPayload(buf.readList(b -> Entry.CODEC.decode((RegistryByteBuf) b)), buf.readByte(), buf.readBoolean()));

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
