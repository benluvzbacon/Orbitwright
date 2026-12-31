package dev.orbitwright.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.recipe.Ingredient;

import java.util.List;

public record CountedIngredient(Ingredient ingredient, int count) {
	public static final Codec<CountedIngredient> CODEC = RecordCodecBuilder.create(i -> i.group(
			Ingredient.DISALLOW_EMPTY_CODEC.fieldOf("ingredient").forGetter(CountedIngredient::ingredient),
			Codec.intRange(1, 999).optionalFieldOf("count", 1).forGetter(CountedIngredient::count)).apply(i, CountedIngredient::new));
	public static final PacketCodec<RegistryByteBuf, CountedIngredient> PACKET_CODEC = PacketCodec.tuple(
			Ingredient.PACKET_CODEC, CountedIngredient::ingredient, PacketCodecs.VAR_INT, CountedIngredient::count, CountedIngredient::new);
	public static final PacketCodec<RegistryByteBuf, List<CountedIngredient>> LIST_PACKET_CODEC = PACKET_CODEC.collect(PacketCodecs.toList());

	public ItemStack display() {
		ItemStack[] s = ingredient.getMatchingStacks();
		return s.length == 0 ? ItemStack.EMPTY : s[0].copyWithCount(1);
	}

	public int countIn(Inventory inv) {
		int n = 0;
		for (int i = 0; i < inv.size(); i++) if (ingredient.test(inv.getStack(i))) n += inv.getStack(i).getCount();
		return n;
	}

	/** Removes the items and reports what was actually taken, so it can be refunded exactly. */
	public void take(Inventory inv, List<ItemStack> taken) {
		int left = count;
		for (int i = 0; i < inv.size() && left > 0; i++) {
			if (!ingredient.test(inv.getStack(i))) continue;
			ItemStack s = inv.removeStack(i, left);
			left -= s.getCount();
			taken.add(s);
		}
	}
}
