package dev.orbitwright.net;

import dev.orbitwright.Orbitwright;
import dev.orbitwright.suit.SuitAction;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** Client to server: a suit control was pressed or released. {@code value} is the entity id for TARGET. */
public record SuitActionPayload(SuitAction action, boolean pressed, int value) implements CustomPayload {
	public static final Id<SuitActionPayload> ID = new Id<>(Orbitwright.id("suit_action"));
	public static final PacketCodec<RegistryByteBuf, SuitActionPayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT.<RegistryByteBuf>cast().xmap(i -> SuitAction.values()[Math.floorMod(i, SuitAction.values().length)], SuitAction::ordinal), SuitActionPayload::action,
			PacketCodecs.BOOL, SuitActionPayload::pressed, PacketCodecs.INTEGER, SuitActionPayload::value, SuitActionPayload::new);

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
