package dev.orbitwright.registry;

import dev.orbitwright.Orbitwright;
import dev.orbitwright.recipe.FabricatingRecipe;
import dev.orbitwright.recipe.GantryRecipe;
import net.minecraft.recipe.Recipe;
import net.minecraft.recipe.RecipeSerializer;
import net.minecraft.recipe.RecipeType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;

public final class ModRecipes {
	public static final RecipeType<FabricatingRecipe> FABRICATING = type("fabricating");
	public static final RecipeType<GantryRecipe> GANTRY = type("gantry_assembly");
	public static final RecipeSerializer<FabricatingRecipe> FABRICATING_SERIALIZER = Registry.register(Registries.RECIPE_SERIALIZER, Orbitwright.id("fabricating"), new FabricatingRecipe.Serializer());
	public static final RecipeSerializer<GantryRecipe> GANTRY_SERIALIZER = Registry.register(Registries.RECIPE_SERIALIZER, Orbitwright.id("gantry_assembly"), new GantryRecipe.Serializer());

	public static final RecipeType<dev.orbitwright.recipe.StrategicRecipe> STRATEGIC = type("strategic");
	public static final RecipeSerializer<dev.orbitwright.recipe.StrategicRecipe> STRATEGIC_SERIALIZER = Registry.register(Registries.RECIPE_SERIALIZER, Orbitwright.id("strategic"), new dev.orbitwright.recipe.StrategicRecipe.Serializer());

	private static <T extends Recipe<?>> RecipeType<T> type(String name) {
		return Registry.register(Registries.RECIPE_TYPE, Orbitwright.id(name), new RecipeType<T>() {
			@Override
			public String toString() {
				return Orbitwright.ID + ":" + name;
			}
		});
	}

	public static void init() { }
}
