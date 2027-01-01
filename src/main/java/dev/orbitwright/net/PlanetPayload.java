package dev.orbitwright.net;

import dev.orbitwright.Orbitwright;
import dev.orbitwright.space.PlanetMap;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

import java.util.List;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/** Server to client: biomes of the land around a centre and of the whole globe, as packed indices into a palette. */
public record PlanetPayload(int home, int x, int z, boolean flat, List<Identifier> palette, byte[] packed) implements CustomPayload {
	public static final Id<PlanetPayload> ID = new Id<>(Orbitwright.id("planet"));
	public static final Identifier UNKNOWN = Orbitwright.id("unknown");
	public static final int CELLS = PlanetMap.NEAR * PlanetMap.NEAR + PlanetMap.GLOBE * PlanetMap.GLOBE;
	private static final int LIMIT = 900_000;
	public static final PacketCodec<RegistryByteBuf, PlanetPayload> CODEC = PacketCodec.of((p, buf) -> {
		buf.writeVarInt(p.home);
		buf.writeInt(p.x);
		buf.writeInt(p.z);
		buf.writeBoolean(p.flat);
		buf.writeCollection(p.palette, (b, id) -> b.writeIdentifier(id));
		buf.writeByteArray(p.packed);
	}, buf -> new PlanetPayload(buf.readVarInt(), buf.readInt(), buf.readInt(), buf.readBoolean(), buf.readList(b -> b.readIdentifier()), buf.readByteArray(LIMIT)));

	public static byte[] pack(byte[] cells) {
		Deflater d = new Deflater(6);
		d.setInput(cells);
		d.finish();
		byte[] out = new byte[LIMIT];
		int n = 0;
		while (!d.finished() && n < LIMIT) n += d.deflate(out, n, LIMIT - n);
		boolean fits = d.finished();
		d.end();
		if (!fits) throw new IllegalStateException("chart too large");
		return java.util.Arrays.copyOf(out, n);
	}

	public byte[] cells() {
		byte[] out = new byte[CELLS];
		Inflater i = new Inflater();
		i.setInput(packed);
		try {
			int n = 0, got;
			while (n < CELLS && (got = i.inflate(out, n, CELLS - n)) > 0) n += got;
		} catch (DataFormatException e) {
			Orbitwright.LOGGER.warn("Unreadable chart: {}", e.toString());
		} finally {
			i.end();
		}
		return out;
	}

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
