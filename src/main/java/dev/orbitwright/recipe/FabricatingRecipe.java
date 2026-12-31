package dev.orbitwright.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.orbitwright.registry.ModRecipes;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.recipe.Recipe;
import net.minecraft.recipe.RecipeSerializer;
import net.minecraft.recipe.RecipeType;
import net.minecraft.recipe.input.RecipeInput;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.world.World;

import java.util.List;

/** Suit Component Fabricator: up to six kinds of ingredients plus energy. */
public record FabricatingRecipe(List<CountedIngredient> ingredients, ItemStack result, int energy, int time) implements Recipe<RecipeInput> {
	public boolean canCraft(Inventory inv, int from, int to) {
		for (CountedIngredient c : ingredients) {
			int n = 0;
			for (int i = from; i < to; i++) if (c.ingredient().test(inv.getStack(i))) n += inv.getStack(i).getCount();
			if (n < c.count()) return false;
		}
		return true;
	}

	@Override
	public boolean matches(RecipeInput input, World world) {
		return false;       // driven by the machine, which looks at whole stacks
	}

	@Override
	public ItemStack craft(RecipeInput input, RegistryWrapper.WrapperLookup lookup) {
		return result.copy();
	}

	@Override
	public boolean fits(int width, int height) {
		return true;
	}

	@Override
	public ItemStack getResult(RegistryWrapper.WrapperLookup lookup) {
		return result;
	}

	@Override
	public boolean isIgnoredInRecipeBook() {
		return true;
	}

	@Override
	public RecipeSerializer<?> getSerializer() {
		return ModRecipes.FABRICATING_SERIALIZER;
	}

	@Override
	public RecipeType<?> getType() {
		return ModRecipes.FABRICATING;
	}

	public static class Serializer implements RecipeSerializer<FabricatingRecipe> {
		private static final MapCodec<FabricatingRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
				CountedIngredient.CODEC.listOf(1, 6).fieldOf("ingredients").forGetter(FabricatingRecipe::ingredients),
				ItemStack.VALIDATED_CODEC.fieldOf("result").forGetter(FabricatingRecipe::result),
				Codec.intRange(0, 10_000_000).fieldOf("energy").forGetter(FabricatingRecipe::energy),
				Codec.intRange(1, 72_000).fieldOf("time").forGetter(FabricatingRecipe::time)).apply(i, FabricatingRecipe::new));
		private static final PacketCodec<RegistryByteBuf, FabricatingRecipe> PACKET_CODEC = PacketCodec.tuple(
				CountedIngredient.LIST_PACKET_CODEC, FabricatingRecipe::ingredients, ItemStack.PACKET_CODEC, FabricatingRecipe::result,
				PacketCodecs.VAR_INT, FabricatingRecipe::energy, PacketCodecs.VAR_INT, FabricatingRecipe::time, FabricatingRecipe::new);

		@Override
		public MapCodec<FabricatingRecipe> codec() {
			return CODEC;
		}

		@Override
		public PacketCodec<RegistryByteBuf, FabricatingRecipe> packetCodec() {
			return PACKET_CODEC;
		}
	}
}
