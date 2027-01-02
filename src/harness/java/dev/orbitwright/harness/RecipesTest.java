package dev.orbitwright.harness;

import dev.orbitwright.Orbitwright;
import dev.orbitwright.block.entity.FabricatorBlockEntity;
import dev.orbitwright.recipe.CountedIngredient;
import dev.orbitwright.recipe.FabricatingRecipe;
import dev.orbitwright.multiverse.Earth;
import dev.orbitwright.multiverse.Lands;
import dev.orbitwright.recipe.GantryRecipe;
import dev.orbitwright.recipe.StrategicRecipe;
import dev.orbitwright.registry.ModBlocks;
import dev.orbitwright.registry.ModItems;
import dev.orbitwright.suit.SuitType;
import net.minecraft.block.Block;
import net.minecraft.block.entity.FurnaceBlockEntity;
import net.minecraft.client.gui.screen.ingame.CraftingScreen;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.recipe.*;
import net.minecraft.registry.Registries;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameMode;

import java.util.*;

/** Makes every single recipe of the mod with the real crafting grid, furnaces and fabricator, and checks that a survival player can get everything. */
final class RecipesTest extends Script {
	@Override
	void play() {
		create("recipes", false, GameMode.SURVIVAL);
		cmd("gamerule doMobSpawning false");
		List<RecipeEntry<?>> ours = server(s -> {
			List<RecipeEntry<?>> l = new ArrayList<>();
			for (RecipeEntry<?> r : s.getRecipeManager().values()) if (r.id().getNamespace().equals(Orbitwright.ID)) l.add(r);
			l.sort(Comparator.comparing(r -> r.id().getPath()));
			return l;
		});
		check("all 98 recipe files load", ours.size() == 98, ours.size());

		// ---- crafting table, through the real screen
		cmd("gamemode spectator");                                         // does not fall while the floor is missing
		cmd("tp @s 0 200 0");
		cmd("fill -4 198 -4 12 198 12 minecraft:stone");
		cmd("tp @s 0.5 199 0.5 0 0");
		cmd("gamemode survival");
		cmd("setblock 0 199 2 minecraft:crafting_table");
		ticks(5);
		lookAt(.5, 199.5, 2.5);
		use();
		check("crafting table opens", until(20, () -> screen() instanceof CraftingScreen), screen());
		List<String> bad = new ArrayList<>();
		int n = 0;
		for (RecipeEntry<?> e : ours) {
			if (!(e.value() instanceof CraftingRecipe r)) continue;
			n++;
			ItemStack want = server(s -> r.getResult(s.getRegistryManager()).copy());
			int w = r instanceof ShapedRecipe sr ? sr.getWidth() : 3;
			pilot(p -> {
				p.getInventory().clear();
				var h = p.currentScreenHandler;
				for (int i = 1; i <= 9; i++) h.getSlot(i).setStackNoCallbacks(ItemStack.EMPTY);
				var in = r.getIngredients();
				for (int i = 0; i < in.size(); i++) if (!in.get(i).isEmpty()) h.getSlot(1 + i % w + i / w * 3).setStackNoCallbacks(in.get(i).getMatchingStacks()[0].copy());
				h.onContentChanged(h.getSlot(1).inventory);
				h.sendContentUpdates();
				return null;
			});
			until(10, () -> ItemStack.areItemsEqual(me().currentScreenHandler.getSlot(0).getStack(), want));
			ItemStack shown = call(() -> me().currentScreenHandler.getSlot(0).getStack().copy());
			run(() -> mc.interactionManager.clickSlot(me().currentScreenHandler.syncId, 0, 0, SlotActionType.QUICK_MOVE, me()));
			int got = 0;
			for (int t = 0; t < 10 && got < want.getCount(); t++) {
				ticks(1);
				got = pilot(p -> p.getInventory().count(want.getItem()));
			}
			if (!ItemStack.areItemsEqual(shown, want) || got < want.getCount()) bad.add(e.id().getPath() + " gave " + shown + " x" + got);
		}
		check("crafting recipes made in the crafting table: " + n, bad.isEmpty() && n > 20, bad);
		close();

		// ---- smelting and blasting in real furnaces
		List<RecipeEntry<?>> cook = ours.stream().filter(e -> e.value() instanceof AbstractCookingRecipe).toList();
		world(w -> {
			for (int i = 0; i < cook.size(); i++) {
				BlockPos b = new BlockPos(i % 8, 199, 5 + i / 8);
				w.setBlockState(b, (cook.get(i).value() instanceof BlastingRecipe ? net.minecraft.block.Blocks.BLAST_FURNACE : net.minecraft.block.Blocks.FURNACE).getDefaultState());
				var f = (net.minecraft.block.entity.AbstractFurnaceBlockEntity) w.getBlockEntity(b);
				f.setStack(0, ((AbstractCookingRecipe) cook.get(i).value()).getIngredients().getFirst().getMatchingStacks()[0].copy());
				f.setStack(1, new ItemStack(Items.COAL));
			}
			return null;
		});
		ticks(5);

		// ---- fabricators, one per recipe, all at once
		var fabs = server(s -> FabricatorBlockEntity.recipes(s.getOverworld()));
		List<Boolean> reach = world(w -> {
			List<Boolean> l = new ArrayList<>();
			for (int i = 0; i < fabs.size(); i++) {
				BlockPos b = new BlockPos(-4 + i % 5 * 2, 199, 8 + i / 5);
				w.setBlockState(b.down(), net.minecraft.block.Blocks.STONE.getDefaultState());
				w.setBlockState(b, ModBlocks.FABRICATOR.getDefaultState());
				FabricatorBlockEntity f = (FabricatorBlockEntity) w.getBlockEntity(b);
				int slot = 0;
				for (CountedIngredient c : fabs.get(i).value().ingredients()) for (int left = c.count(); left > 0; left -= c.display().getMaxCount()) f.setStack(slot++, c.display().copyWithCount(Math.min(left, c.display().getMaxCount())));
				l.add(slot <= FabricatorBlockEntity.INPUTS);
			}
			return l;
		});
		check("fabricator recipes fit the input slots", !reach.contains(false), reach);
		pilot(p -> {
			for (int i = 0; i < fabs.size(); i++) ((FabricatorBlockEntity) p.getWorld().getBlockEntity(new BlockPos(-4 + i % 5 * 2, 199, 8 + i / 5))).onButton(p, i);
			return null;
		});
		for (int t = 0; t < 70; t++) {
			world(w -> {
				for (int i = 0; i < fabs.size(); i++) ((FabricatorBlockEntity) w.getBlockEntity(new BlockPos(-4 + i % 5 * 2, 199, 8 + i / 5))).insert(1_000_000);
				return null;
			});
			ticks(20);
			boolean done = world(w -> {
				for (int i = 0; i < fabs.size(); i++) if (((FabricatorBlockEntity) w.getBlockEntity(new BlockPos(-4 + i % 5 * 2, 199, 8 + i / 5))).getStack(FabricatorBlockEntity.OUTPUT).isEmpty()) return false;
				return true;
			});
			if (done) break;
		}
		List<String> badFab = world(w -> {
			List<String> l = new ArrayList<>();
			for (int i = 0; i < fabs.size(); i++) {
				FabricatingRecipe r = fabs.get(i).value();
				ItemStack o = ((FabricatorBlockEntity) w.getBlockEntity(new BlockPos(-4 + i % 5 * 2, 199, 8 + i / 5))).getStack(FabricatorBlockEntity.OUTPUT);
				if (!ItemStack.areItemsEqual(o, r.result()) || o.getCount() != r.result().getCount()) l.add(fabs.get(i).id().getPath() + " gave " + o);
			}
			return l;
		});
		check("fabricator recipes manufactured: " + fabs.size(), badFab.isEmpty() && fabs.size() == 22, badFab);
		List<String> badCook = world(w -> {
			List<String> l = new ArrayList<>();
			for (int i = 0; i < cook.size(); i++) {
				ItemStack o = ((net.minecraft.block.entity.AbstractFurnaceBlockEntity) w.getBlockEntity(new BlockPos(i % 8, 199, 5 + i / 8))).getStack(2);
				if (!ItemStack.areItemsEqual(o, cook.get(i).value().getResult(w.getRegistryManager()))) l.add(cook.get(i).id().getPath() + " gave " + o);
			}
			return l;
		});
		check("furnace recipes smelted: " + cook.size(), badCook.isEmpty() && cook.size() == 14, badCook);

		// ---- what really grows and lies on the other Earths, and what it drops
		Map<String, Set<Item>> found = new TreeMap<>();
		for (Earth e : Earth.ALL) if (e.alternate()) found.put(e.key, server(s -> {
			ServerWorld w = s.getWorld(e.world());
			Set<Block> blocks = new HashSet<>();
			Set<Item> l = new HashSet<>();
			for (int cx = -3; cx <= 3; cx++) for (int cz = -3; cz <= 3; cz++) {
				var c = w.getChunk(cx, cz);
				for (BlockPos b : BlockPos.iterate(c.getPos().getStartX(), w.getBottomY(), c.getPos().getStartZ(), c.getPos().getEndX(), w.getBottomY() + 255, c.getPos().getEndZ())) blocks.add(c.getBlockState(b).getBlock());
			}
			for (Block b : blocks) if (Registries.BLOCK.getId(b).getNamespace().equals(Orbitwright.ID)) {
				l.add(b.asItem());
				for (ItemStack d : Block.getDroppedStacks(b.getDefaultState(), w, BlockPos.ORIGIN, null, null, new ItemStack(Items.IRON_PICKAXE))) l.add(d.getItem());
			}
			return l;
		}));
		for (Earth e : Earth.ALL) if (e.alternate()) check(e.designation + " has its ore in new terrain, and the ore drops its crystal", found.get(e.key).contains(Lands.ore(e).getBlock().asItem()) && found.get(e.key).contains(Lands.crystal(e)), found.get(e.key));

		// ---- can a survival player reach everything? vanilla items count as obtainable, ours need ore drops or a recipe
		List<String> missing = server(s -> {
			Set<Item> have = new HashSet<>();
			for (Item i : Registries.ITEM) if (!Registries.ITEM.getId(i).getNamespace().equals(Orbitwright.ID)) have.add(i);
			for (Item i : List.of(ModItems.TITANIUM_ORE, ModItems.DEEPSLATE_TITANIUM_ORE, ModItems.PALLADIUM_ORE, ModItems.DEEPSLATE_PALLADIUM_ORE, ModItems.RAW_TITANIUM, ModItems.RAW_PALLADIUM,
					ModItems.MOON_DUST, ModItems.LUNAR_ROCK, ModItems.LUNAR_BASALT, ModItems.LUNAR_TITANIUM_ORE, ModItems.LUNAR_ICE, ModItems.HELIUM_CRYSTAL, ModItems.HELIUM_3)) have.add(i);
			boolean more = true;
			while (more) {
				more = false;
				if (have.contains(ModItems.DIMENSIONAL_SCANNER)) for (Set<Item> l : found.values()) more |= have.addAll(l);       // its gate leads there
				for (RecipeEntry<?> e : ours) {
					if (e.value() instanceof GantryRecipe) continue;
					Item out = e.value().getResult(s.getRegistryManager()).getItem();
					if (have.contains(out)) continue;
					boolean ok = e.value() instanceof StrategicRecipe f ? have.contains(ModItems.OMEGA_FORGE) && f.ingredients().stream().allMatch(c -> any(c.ingredient(), have)) : e.value() instanceof FabricatingRecipe f ? f.ingredients().stream().allMatch(c -> any(c.ingredient(), have)) : e.value().getIngredients().stream().allMatch(i -> i.isEmpty() || any(i, have));
					if (ok) more |= have.add(out);
				}
			}
			List<String> l = new ArrayList<>();
			for (SuitType t : SuitType.values()) {
				GantryRecipe g = GantryRecipe.find(s.getOverworld(), t);
				if (g == null) l.add("no recipe " + t.key);
				else for (CountedIngredient c : g.total()) if (!any(c.ingredient(), have)) l.add(t.key + " needs " + c.display());
				if (g != null && g.total().stream().mapToInt(c -> (c.count() + c.display().getMaxCount() - 1) / c.display().getMaxCount()).sum() > 18) l.add(t.key + " does not fit 18 slots");
			}
			for (Item i : Registries.ITEM) if (Registries.ITEM.getId(i).getNamespace().equals(Orbitwright.ID) && !(i instanceof dev.orbitwright.item.SuitPieceItem) && i != ModItems.SUITCASE && !have.contains(i)) l.add("unobtainable " + i);
			return l;
		});
		check("everything is obtainable in survival, all eleven suits buildable", missing.isEmpty(), missing);

		// ---- ores generate and drop
		Map<String, Integer> ores = world(w -> {
			Map<String, Integer> m = new TreeMap<>();
			for (int cx = -3; cx <= 3; cx++) for (int cz = -3; cz <= 3; cz++) {
				var c = w.getChunk(cx, cz);
				for (BlockPos b : BlockPos.iterate(c.getPos().getStartX(), -64, c.getPos().getStartZ(), c.getPos().getEndX(), 80, c.getPos().getEndZ())) {
					Block k = c.getBlockState(b).getBlock();
					String id = Registries.BLOCK.getId(k).getPath();
					if (Registries.BLOCK.getId(k).getNamespace().equals(Orbitwright.ID) && id.endsWith("ore")) m.merge(id, 1, Integer::sum);
				}
			}
			return m;
		});
		check("ores generate in new terrain (49 chunks)", ores.size() == 4, ores);
		boolean drops = pilot(p -> {
			var pick = new ItemStack(Items.IRON_PICKAXE);
			var l = Block.getDroppedStacks(ModBlocks.TITANIUM_ORE.getDefaultState(), p.getServerWorld(), p.getBlockPos(), null, p, pick);
			return l.size() > 0 && l.getFirst().isOf(ModItems.RAW_TITANIUM) && pick.isSuitableFor(ModBlocks.TITANIUM_ORE.getDefaultState()) && !new ItemStack(Items.WOODEN_PICKAXE).isSuitableFor(ModBlocks.TITANIUM_ORE.getDefaultState());
		});
		check("ore drops raw metal, needs a proper pickaxe", drops, "");
		String wrong = pilot(p -> {
			StringBuilder b = new StringBuilder();
			var pick = new ItemStack(Items.IRON_PICKAXE);
			for (var pair : List.of(Map.entry(ModBlocks.HELIUM_CRYSTAL, ModItems.HELIUM_3), Map.entry(ModBlocks.MOON_DUST, ModItems.MOON_DUST), Map.entry(ModBlocks.LUNAR_ROCK, ModItems.LUNAR_ROCK), Map.entry(ModBlocks.LUNAR_BASALT, ModItems.LUNAR_BASALT), Map.entry(ModBlocks.LUNAR_ICE, ModItems.LUNAR_ICE), Map.entry(ModBlocks.LIFE_SUPPORT, ModItems.LIFE_SUPPORT), Map.entry(ModBlocks.HABITAT_PANEL, ModItems.HABITAT_PANEL))) {
				var l = Block.getDroppedStacks(pair.getKey().getDefaultState(), p.getServerWorld(), p.getBlockPos(), null, p, pick);
				if (l.isEmpty() || !l.getFirst().isOf(pair.getValue())) b.append(pair.getKey()).append(" drops ").append(l).append("; ");
			}
			return b.toString();
		});
		check("blocks from the Moon drop what they should", wrong.isEmpty(), wrong);
	}

	private static boolean any(Ingredient i, Set<Item> have) {
		for (ItemStack s : i.getMatchingStacks()) if (have.contains(s.getItem())) return true;
		return false;
	}
}
