package dev.orbitwright.client.quest;

import dev.orbitwright.item.SuitPieceItem;
import dev.orbitwright.recipe.CountedIngredient;
import dev.orbitwright.recipe.FabricatingRecipe;
import dev.orbitwright.recipe.GantryRecipe;
import dev.orbitwright.recipe.StrategicRecipe;
import dev.orbitwright.registry.ModRecipes;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.recipe.AbstractCookingRecipe;
import net.minecraft.recipe.CraftingRecipe;
import net.minecraft.recipe.Ingredient;
import net.minecraft.recipe.RecipeEntry;
import net.minecraft.recipe.RecipeType;
import net.minecraft.recipe.ShapedRecipe;
import net.minecraft.registry.DynamicRegistryManager;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Language;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * One way to make an item, read from the recipes of the world, so that data packs are respected.
 *
 * @param in   what goes in; with a width above 0 it is a crafting grid, row by row
 * @param note a line below, such as the energy it takes
 */
record HowTo(Text where, List<Part> in, int width, ItemStack out, @Nullable Text note) {
	record Part(List<ItemStack> any, int count) {
		static final Part NONE = new Part(List.of(), 0);

		/** Where several items will do, they take turns. */
		ItemStack now() {
			return any.isEmpty() ? ItemStack.EMPTY : any.get((int) (System.currentTimeMillis() / 1200 % any.size()));
		}
	}

	private static Text tr(String key, Object... args) {
		return Text.translatable("screen.orbitwright.quests." + key, args);
	}

	private static Part part(Ingredient i, int count) {
		return i.isEmpty() ? Part.NONE : new Part(Arrays.asList(i.getMatchingStacks()), count);
	}

	private static List<Part> parts(List<CountedIngredient> l) {
		return l.stream().map(c -> part(c.ingredient(), c.count())).toList();
	}

	static List<HowTo> of(Item item) {
		MinecraftClient mc = MinecraftClient.getInstance();
		List<HowTo> out = new ArrayList<>();
		if (mc.world == null) return out;
		DynamicRegistryManager r = mc.world.getRegistryManager();
		for (RecipeEntry<CraftingRecipe> e : sorted(RecipeType.CRAFTING)) {
			ItemStack made = e.value().getResult(r);
			if (!made.isOf(item) || e.value().isIgnoredInRecipeBook()) continue;
			boolean shaped = e.value() instanceof ShapedRecipe;
			List<Part> in = e.value().getIngredients().stream().map(i -> part(i, 1)).toList();
			if (in.isEmpty()) continue;
			out.add(new HowTo(tr("crafting"), in, e.value() instanceof ShapedRecipe s ? s.getWidth() : in.size() <= 4 ? 2 : 3, made, shaped ? null : tr("shapeless")));
		}
		for (RecipeEntry<FabricatingRecipe> e : sorted(ModRecipes.FABRICATING)) if (e.value().result().isOf(item))
			out.add(new HowTo(tr("fabricating"), parts(e.value().ingredients()), 0, e.value().result(), tr("cost", String.format("%,d", e.value().energy()).replace(',', ' '), e.value().time() / 20)));
		for (RecipeEntry<StrategicRecipe> e : sorted(ModRecipes.STRATEGIC)) if (e.value().result().isOf(item))
			out.add(new HowTo(tr("strategic"), parts(e.value().ingredients()), 0, e.value().result(), tr("cost", String.format("%,d", e.value().energy()).replace(',', ' '), e.value().time() / 20)));
		for (RecipeEntry<? extends AbstractCookingRecipe> e : sorted(RecipeType.SMELTING)) if (e.value().getResult(r).isOf(item)) {
			List<Part> in = e.value().getIngredients().stream().map(i -> part(i, 1)).toList();
			out.add(new HowTo(tr("smelting"), in, 0, e.value().getResult(r), null));
		}
		if (item instanceof SuitPieceItem p && p.suit != SuitType.MK_1) {
			GantryRecipe g = GantryRecipe.find(mc.world, p.suit);
			if (g != null) out.add(new HowTo(tr("gantry", Text.translatable(p.slot == SuitSlot.HELMET ? "gantry.orbitwright.stage.helmet" : p.slot == SuitSlot.CHEST ? "gantry.orbitwright.stage.chest" : p.slot.isLeg() ? "gantry.orbitwright.stage.legs" : "gantry.orbitwright.stage.arms")),
					parts(p.slot == SuitSlot.HELMET ? g.helmet() : p.slot == SuitSlot.CHEST ? g.chest() : p.slot.isLeg() ? g.legs() : g.arms()), 0, new ItemStack(item), null));
		}
		return out;
	}

	private static <I extends net.minecraft.recipe.input.RecipeInput, T extends net.minecraft.recipe.Recipe<I>> List<RecipeEntry<T>> sorted(RecipeType<T> type) {
		return MinecraftClient.getInstance().world.getRecipeManager().listAllOfType(type).stream().sorted(Comparator.comparing(e -> e.id().toString())).toList();
	}

	/** Where to find what nobody makes. */
	static Text found(Item item) {
		var id = Registries.ITEM.getId(item);
		String key = "quest.orbitwright.get." + id.getPath();
		return id.getNamespace().equals("orbitwright") && Language.getInstance().hasTranslation(key) ? Text.translatable(key) : id.getNamespace().equals("minecraft") ? tr("vanilla") : null;
	}
}
