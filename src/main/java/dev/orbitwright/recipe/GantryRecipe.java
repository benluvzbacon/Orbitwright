package dev.orbitwright.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.orbitwright.registry.ModItems;
import dev.orbitwright.registry.ModRecipes;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
import net.minecraft.item.ItemStack;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.recipe.*;
import net.minecraft.recipe.input.RecipeInput;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** Bill of materials of a suit, split by manufacturing stage. */
public record GantryRecipe(SuitType suit, List<CountedIngredient> helmet, List<CountedIngredient> chest, List<CountedIngredient> arms,
						   List<CountedIngredient> legs, int energy, int time) implements Recipe<RecipeInput> {
	@Nullable
	public static GantryRecipe find(World world, SuitType suit) {
		for (RecipeEntry<GantryRecipe> r : world.getRecipeManager().listAllOfType(ModRecipes.GANTRY)) if (r.value().suit == suit) return r.value();
		return null;
	}

	/** All stages merged, equal ingredients added up (for the material list in the console). */
	public List<CountedIngredient> total() {
		List<CountedIngredient> out = new ArrayList<>();
		for (List<CountedIngredient> stage : List.of(helmet, chest, arms, legs)) {
			next:
			for (CountedIngredient c : stage) {
				for (int i = 0; i < out.size(); i++) {
					if (ItemStack.areItemsEqual(out.get(i).display(), c.display())) {
						out.set(i, new CountedIngredient(c.ingredient(), out.get(i).count() + c.count()));
						continue next;
					}
				}
				out.add(c);
			}
		}
		return out;
	}

	@Override
	public boolean matches(RecipeInput input, World world) {
		return false;
	}

	@Override
	public ItemStack craft(RecipeInput input, RegistryWrapper.WrapperLookup lookup) {
		return getResult(lookup).copy();
	}

	@Override
	public boolean fits(int width, int height) {
		return true;
	}

	@Override
	public ItemStack getResult(RegistryWrapper.WrapperLookup lookup) {
		return new ItemStack(ModItems.piece(suit, SuitSlot.CHEST));
	}

	@Override
	public boolean isIgnoredInRecipeBook() {
		return true;
	}

	@Override
	public RecipeSerializer<?> getSerializer() {
		return ModRecipes.GANTRY_SERIALIZER;
	}

	@Override
	public RecipeType<?> getType() {
		return ModRecipes.GANTRY;
	}

	public static class Serializer implements RecipeSerializer<GantryRecipe> {
		private static final Codec<List<CountedIngredient>> LIST = CountedIngredient.CODEC.listOf();
		private static final MapCodec<GantryRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
				SuitType.CODEC.fieldOf("suit").forGetter(GantryRecipe::suit),
				LIST.fieldOf("helmet").forGetter(GantryRecipe::helmet), LIST.fieldOf("chest").forGetter(GantryRecipe::chest),
				LIST.fieldOf("arms").forGetter(GantryRecipe::arms), LIST.fieldOf("legs").forGetter(GantryRecipe::legs),
				Codec.intRange(0, 100_000_000).fieldOf("energy").forGetter(GantryRecipe::energy),
				Codec.intRange(100, 72_000).fieldOf("time").forGetter(GantryRecipe::time)).apply(i, GantryRecipe::new));
		private static final PacketCodec<RegistryByteBuf, GantryRecipe> PACKET_CODEC = PacketCodec.of((r, b) -> {
			SuitType.PACKET_CODEC.encode(b, r.suit);
			for (List<CountedIngredient> l : List.of(r.helmet, r.chest, r.arms, r.legs)) CountedIngredient.LIST_PACKET_CODEC.encode(b, l);
			b.writeVarInt(r.energy);
			b.writeVarInt(r.time);
		}, b -> {
			SuitType t = SuitType.PACKET_CODEC.decode(b);
			var c = CountedIngredient.LIST_PACKET_CODEC;
			return new GantryRecipe(t, c.decode(b), c.decode(b), c.decode(b), c.decode(b), b.readVarInt(), b.readVarInt());
		});

		@Override
		public MapCodec<GantryRecipe> codec() {
			return CODEC;
		}

		@Override
		public PacketCodec<RegistryByteBuf, GantryRecipe> packetCodec() {
			return PACKET_CODEC;
		}
	}
}
