package dev.orbitwright.block.entity;

import dev.orbitwright.recipe.CountedIngredient;
import dev.orbitwright.recipe.FabricatingRecipe;
import dev.orbitwright.registry.*;
import dev.orbitwright.screen.MachineScreenHandlers;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.recipe.RecipeEntry;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;

/** Prints high-tech components. Pick a blueprint; it keeps producing while materials and power last. */
public class FabricatorBlockEntity extends MachineBlockEntity {
	public static final int INPUTS = 9, OUTPUT = 9;
	@Nullable private Identifier selected;
	private int progress, duration = 1;
	private int nextNoise;
	private boolean running;

	public FabricatorBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.FABRICATOR, pos, state, INPUTS + 1, 100_000);
	}

	/** Blueprints in the same order on server and client, so buttons can refer to them by index. */
	public static List<RecipeEntry<FabricatingRecipe>> recipes(World world) {
		return world.getRecipeManager().listAllOfType(ModRecipes.FABRICATING).stream().sorted(Comparator.comparing(r -> r.id().toString())).toList();
	}

	@Nullable
	public RecipeEntry<FabricatingRecipe> recipe() {
		if (selected == null || world == null) return null;
		for (RecipeEntry<FabricatingRecipe> r : world.getRecipeManager().listAllOfType(ModRecipes.FABRICATING)) if (r.id().equals(selected)) return r;
		return null;
	}

	public float progress(float delta) {
		return Math.min(1, (progress + (running ? delta : 0)) / duration);
	}

	public boolean running() {
		return running;
	}

	@Override
	protected void serverTick(ServerWorld world) {
		RecipeEntry<FabricatingRecipe> entry = age % 5 == 0 || running ? recipe() : null;
		if (entry == null) {
			if (running) stop();
			return;
		}
		FabricatingRecipe r = entry.value();
		ItemStack out = items.get(OUTPUT);
		boolean fits = out.isEmpty() || ItemStack.areItemsAndComponentsEqual(out, r.result()) && out.getCount() + r.result().getCount() <= out.getMaxCount();
		int perTick = Math.max(1, r.energy() / r.time());
		if (!fits || !r.canCraft(this, 0, INPUTS) || !use(perTick)) {
			if (running) stop();
			return;
		}
		if (!running) {
			running = true;
			duration = r.time();
			changed();
		}
		if (progress >= nextNoise || progress == 0) {
			nextNoise = progress + 26 + world.random.nextInt(34);
			world.playSound(null, pos, switch (world.random.nextInt(4)) {
				case 0 -> ModSounds.GANTRY_SERVO;
				case 1 -> ModSounds.ARM_REACH;
				case 2 -> ModSounds.RIG_LATCH;
				default -> ModSounds.RIG_WHIR;
			}, SoundCategory.BLOCKS, .26f, 1.35f + world.random.nextFloat() * .3f);
		}
		if (progress % 6 == 0) world.spawnParticles(ModParticles.SPARK, pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5, 1, .1, .02, .1, .03);
		if (++progress < r.time()) return;
		for (CountedIngredient c : r.ingredients()) {
			int left = c.count();
			for (int i = 0; i < INPUTS && left > 0; i++) if (c.ingredient().test(items.get(i))) left -= removeStack(i, left).getCount();
		}
		if (out.isEmpty()) items.set(OUTPUT, r.result().copy());
		else out.increment(r.result().getCount());
		progress = 0;
		world.playSound(null, pos, ModSounds.GANTRY_STAGE, SoundCategory.BLOCKS, .35f, 1.6f);
		changed();
	}

	private void stop() {
		running = false;
		changed();
	}

	@Override
	protected void clientTick(World world) {
		if (running && ++progress >= duration) progress = 0;
	}

	@Override
	public boolean onButton(ServerPlayerEntity player, int id) {
		List<RecipeEntry<FabricatingRecipe>> list = recipes(player.getWorld());
		if (id < 0 || id >= list.size()) return false;
		Identifier now = list.get(id).id();
		if (!now.equals(selected)) {
			selected = now;
			progress = 0;
			running = false;
			changed();
		}
		return true;
	}

	@Override
	public boolean isValid(int slot, ItemStack stack) {
		return slot != OUTPUT;
	}

	@Override
	public boolean canExtract(int slot, ItemStack stack, Direction dir) {
		return slot == OUTPUT;
	}

	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		super.writeNbt(nbt, lookup);
		if (selected != null) nbt.putString("recipe", selected.toString());
		nbt.putInt("progress", progress);
		nbt.putInt("duration", duration);
		nbt.putBoolean("running", running);
	}

	@Override
	protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		super.readNbt(nbt, lookup);
		selected = nbt.contains("recipe") ? Identifier.tryParse(nbt.getString("recipe")) : null;
		progress = nbt.getInt("progress");
		duration = Math.max(1, nbt.getInt("duration"));
		running = nbt.getBoolean("running");
	}

	@Override
	public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) {
		return new MachineScreenHandlers.Fabricator(syncId, inv, this);
	}
}
