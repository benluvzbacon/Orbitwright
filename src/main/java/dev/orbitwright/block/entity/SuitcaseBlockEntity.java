package dev.orbitwright.block.entity;

import dev.orbitwright.registry.ModBlockEntities;
import dev.orbitwright.registry.ModComponents;
import dev.orbitwright.registry.ModItems;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.component.ComponentMap;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.util.math.BlockPos;

import java.util.List;

/** Keeps the six components of a folded MK 5 while the case stands on the ground. */
public class SuitcaseBlockEntity extends BlockEntity {
	private List<ItemStack> pieces = List.of();

	public SuitcaseBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.SUITCASE, pos, state);
	}

	public boolean isPacked() {
		return pieces.stream().anyMatch(s -> !s.isEmpty());
	}

	/** Hands the components over; the case is empty afterwards. */
	public List<ItemStack> take() {
		List<ItemStack> l = pieces;
		pieces = List.of();
		markDirty();
		return l;
	}

	public ItemStack asItem() {
		ItemStack s = new ItemStack(ModItems.SUITCASE);
		if (isPacked()) s.set(ModComponents.PACKED, copy());
		return s;
	}

	private List<ItemStack> copy() {
		return pieces.stream().map(ItemStack::copy).toList();
	}

	@Override
	protected void readComponents(ComponentsAccess components) {
		super.readComponents(components);
		pieces = List.copyOf(components.getOrDefault(ModComponents.PACKED, List.of()));
	}

	@Override
	protected void addComponents(ComponentMap.Builder builder) {
		super.addComponents(builder);
		if (isPacked()) builder.add(ModComponents.PACKED, copy());
	}

	@Override
	public void removeFromCopiedStackNbt(NbtCompound nbt) {
		nbt.remove("packed");
	}

	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		super.writeNbt(nbt, lookup);
		if (isPacked()) ItemStack.OPTIONAL_CODEC.listOf().encodeStart(lookup.getOps(net.minecraft.nbt.NbtOps.INSTANCE), pieces).ifSuccess(e -> nbt.put("packed", e));
	}

	@Override
	protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		super.readNbt(nbt, lookup);
		pieces = nbt.contains("packed") ? ItemStack.OPTIONAL_CODEC.listOf().parse(lookup.getOps(net.minecraft.nbt.NbtOps.INSTANCE), nbt.get("packed")).result().orElse(List.of()) : List.of();
	}
}
