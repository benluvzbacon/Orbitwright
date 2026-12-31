package dev.orbitwright.cinema;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.orbitwright.registry.ModAttachments;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.util.StringIdentifiable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * A suit-up in progress. Everybody who sees the player gets it, and works out the same animation from the start time.
 *
 * @param mask  bit per {@link SuitSlot}: components that take part
 * @param site  controller of the gantry, place of the suitcase, or landing site
 * @param cargo components that are not worn yet and are in no block either; saved with the player, never sent
 */
public record Deployment(Kind kind, SuitType suit, long start, int mask, BlockPos site, Vec3d anchor, float yaw, List<ItemStack> cargo) {
	public enum Kind implements StringIdentifiable {
		/** assembled by the arms of a gantry */
		GANTRY("gantry"),
		/** MK 5: picked up from the ground */
		CASE("case"),
		/** MK 5: the case is already in the hand */
		HAND_CASE("hand_case"),
		/** MK 5: back into the case */
		FOLD("fold"),
		/** stepping into the Mammoth */
		HEAVY("heavy"),
		/** climbing out of it; it goes home on its own */
		HEAVY_OUT("heavy_out"),
		/** called by voice: the suit lands, opens at the back and is stepped into */
		CANOPY("canopy"),
		/** called by voice: its parts come flying one after the other */
		PREHENSILE("prehensile"),
		/** sent home by voice: the parts leave the way they came */
		RETURN("return"),
		/** back into a suit that was left standing: it opens, they walk in from behind */
		STEP_IN("step_in"),
		/** out of the suit, which closes behind them and stays where it is */
		STEP_OUT("step_out"),
		/** the same with the Mammoth */
		HEAVY_STAY("heavy_stay");

		static final Codec<Kind> CODEC = StringIdentifiable.createCodec(Kind::values);
		private final String key;

		Kind(String key) {
			this.key = key;
		}

		@Override
		public String asString() {
			return key;
		}

		/** Called from storage: what is not worn yet travels with the deployment. */
		public boolean isCall() {
			return this == CANOPY || this == PREHENSILE;
		}

		/** Something is taken off. */
		public boolean isLeaving() {
			return this == FOLD || this == HEAVY_OUT || this == RETURN || this == STEP_OUT || this == HEAVY_STAY;
		}

		/** Out of a Mammoth that is an entity of its own by then. */
		public boolean isOut() {
			return this == HEAVY_OUT || this == HEAVY_STAY;
		}

		/** A suit that opens at the back like a door. */
		public boolean isShell() {
			return this == CANOPY || this == STEP_IN || this == STEP_OUT;
		}

		public boolean isCase() {
			return this == CASE || this == HAND_CASE || this == FOLD;
		}
	}

	public static final Codec<Deployment> CODEC = RecordCodecBuilder.create(i -> i.group(
			Kind.CODEC.fieldOf("kind").forGetter(Deployment::kind), SuitType.CODEC.fieldOf("suit").forGetter(Deployment::suit), Codec.LONG.fieldOf("start").forGetter(Deployment::start),
			Codec.INT.fieldOf("mask").forGetter(Deployment::mask), BlockPos.CODEC.fieldOf("site").forGetter(Deployment::site), Vec3d.CODEC.fieldOf("anchor").forGetter(Deployment::anchor),
			Codec.FLOAT.fieldOf("yaw").forGetter(Deployment::yaw), ItemStack.OPTIONAL_CODEC.listOf().fieldOf("cargo").forGetter(Deployment::cargo)).apply(i, Deployment::new));

	public static final PacketCodec<RegistryByteBuf, Deployment> PACKET_CODEC = PacketCodec.of((d, buf) -> {
		buf.writeEnumConstant(d.kind);
		buf.writeEnumConstant(d.suit);
		buf.writeLong(d.start);
		buf.writeByte(d.mask);
		buf.writeBlockPos(d.site);
		buf.writeVec3d(d.anchor);
		PacketCodecs.FLOAT.encode(buf, d.yaw);
	}, buf -> new Deployment(buf.readEnumConstant(Kind.class), buf.readEnumConstant(SuitType.class), buf.readLong(), buf.readByte() & 63, buf.readBlockPos(), buf.readVec3d(), PacketCodecs.FLOAT.decode(buf), List.of()));

	@Nullable
	public static Deployment of(PlayerEntity player) {
		return player.getAttached(ModAttachments.DEPLOYMENT);
	}

	public boolean has(SuitSlot slot) {
		return (mask >> slot.ordinal() & 1) != 0;
	}

	public Sequence sequence() {
		return Sequence.of(kind, suit);
	}

	Deployment without(SuitSlot slot) {
		List<ItemStack> l = new java.util.ArrayList<>(cargo);
		if (slot.ordinal() < l.size()) l.set(slot.ordinal(), ItemStack.EMPTY);
		return new Deployment(kind, suit, start, mask, site, anchor, yaw, List.copyOf(l));
	}
}
