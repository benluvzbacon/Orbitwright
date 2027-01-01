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

/** A project of the Omega Forge: up to eight kinds of ingredients, a lot of energy, several stages. */
public record StrategicRecipe(List<CountedIngredient> ingredients, ItemStack result, int energy, int time) implements Recipe<RecipeInput> {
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
		return ModRecipes.STRATEGIC_SERIALIZER;
	}

	@Override
	public RecipeType<?> getType() {
		return ModRecipes.STRATEGIC;
	}

	public static class Serializer implements RecipeSerializer<StrategicRecipe> {
		private static final MapCodec<StrategicRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
				CountedIngredient.CODEC.listOf(1, 8).fieldOf("ingredients").forGetter(StrategicRecipe::ingredients),
				ItemStack.VALIDATED_CODEC.fieldOf("result").forGetter(StrategicRecipe::result),
				Codec.intRange(0, 100_000_000).fieldOf("energy").forGetter(StrategicRecipe::energy),
				Codec.intRange(1, 72_000).fieldOf("time").forGetter(StrategicRecipe::time)).apply(i, StrategicRecipe::new));
		private static final PacketCodec<RegistryByteBuf, StrategicRecipe> PACKET_CODEC = PacketCodec.tuple(
				CountedIngredient.LIST_PACKET_CODEC, StrategicRecipe::ingredients, ItemStack.PACKET_CODEC, StrategicRecipe::result,
				PacketCodecs.VAR_INT, StrategicRecipe::energy, PacketCodecs.VAR_INT, StrategicRecipe::time, StrategicRecipe::new);

		@Override
		public MapCodec<StrategicRecipe> codec() {
			return CODEC;
		}

		@Override
		public PacketCodec<RegistryByteBuf, StrategicRecipe> packetCodec() {
			return PACKET_CODEC;
		}
	}
}
