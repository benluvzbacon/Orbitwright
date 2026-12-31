package dev.orbitwright.net;

import dev.orbitwright.Orbitwright;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** Client to server: a button in the quest book. The server decides whether it does anything. */
public record QuestPayload(int what, String quest) implements CustomPayload {
	public static final int READ = 0, CLAIM = 1, CLAIM_ALL = 2, PIN = 3;
	public static final Id<QuestPayload> ID = new Id<>(Orbitwright.id("quest"));
	public static final PacketCodec<RegistryByteBuf, QuestPayload> CODEC = PacketCodec.of((p, buf) -> {
		buf.writeByte(p.what);
		buf.writeString(p.quest, 64);
	}, buf -> new QuestPayload(buf.readByte(), buf.readString(64)));

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
