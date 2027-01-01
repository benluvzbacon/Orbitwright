package dev.orbitwright.registry;

import com.mojang.serialization.Codec;
import dev.orbitwright.Orbitwright;
import dev.orbitwright.suit.SuitUpgrades;
import net.minecraft.component.ComponentType;
import net.minecraft.item.ItemStack;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Uuids;

import java.util.List;
import java.util.UUID;
import java.util.function.UnaryOperator;

public final class ModComponents {
	/** Energy stored in a suit component. */
	public static final ComponentType<Integer> ENERGY = register("energy", b -> b.codec(Codec.INT).packetCodec(PacketCodecs.VAR_INT));
	public static final ComponentType<SuitUpgrades> UPGRADES = register("upgrades", b -> b.codec(SuitUpgrades.CODEC).packetCodec(SuitUpgrades.PACKET_CODEC));
	/** Who the suit answers to when it is recalled. */
	public static final ComponentType<UUID> OWNER = register("owner", b -> b.codec(Uuids.CODEC).packetCodec(Uuids.PACKET_CODEC));
	/** Components folded into the MK 5 suitcase. */
	public static final ComponentType<List<ItemStack>> PACKED = register("packed", b -> b.codec(ItemStack.OPTIONAL_CODEC.listOf()).packetCodec(ItemStack.OPTIONAL_LIST_PACKET_CODEC));

	/** An uplink whose suit has been registered with the satellite, and by whom. */
	public static final ComponentType<UUID> LINKED = register("linked", b -> b.codec(Uuids.CODEC).packetCodec(Uuids.PACKET_CODEC));

	/** What the hits it has taken have left behind, see {@link dev.orbitwright.suit.SuitWear}. */
	public static final ComponentType<List<Integer>> SCARS = register("scars", b -> b.codec(Codec.INT.listOf(0, 32)).packetCodec(PacketCodecs.VAR_INT.collect(PacketCodecs.toList(32))));

	private static <T> ComponentType<T> register(String name, UnaryOperator<ComponentType.Builder<T>> op) {
		return Registry.register(Registries.DATA_COMPONENT_TYPE, Orbitwright.id(name), op.apply(ComponentType.builder()).build());
	}

	public static void init() { }
}
