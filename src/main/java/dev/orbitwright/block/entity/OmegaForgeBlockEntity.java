package dev.orbitwright.block.entity;

import dev.orbitwright.recipe.CountedIngredient;
import dev.orbitwright.recipe.StrategicRecipe;
import dev.orbitwright.registry.ModBlockEntities;
import dev.orbitwright.registry.ModParticles;
import dev.orbitwright.registry.ModRecipes;
import dev.orbitwright.registry.ModSounds;
import dev.orbitwright.screen.MachineScreenHandlers;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.recipe.RecipeEntry;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Identifier;
import net.minecraft.util.ItemScatterer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** The strategic fabrication system. It takes everything a project needs at the start, then works through five stages with different hunger for power. */
public class OmegaForgeBlockEntity extends MachineBlockEntity {
	public static final int INPUTS = 12, OUTPUT = 12, CAPACITY = 2_000_000, START = 1000, ABORT = 1001, REPEAT = 1002;

	public enum Stage {
		PREPARATION(.12f, .4f), FABRICATION(.30f, 1f), ASSEMBLY(.28f, .8f), ENERGIZING(.18f, 2f), CALIBRATION(.12f, .5f);

		public static final Stage[] ALL = values();
		/** Share of the time, and how much power it draws compared with the others. */
		public final float part, draw;

		Stage(float part, float draw) {
			this.part = part;
			this.draw = draw;
		}

		/** Where it begins on the way from 0 to 1. */
		public float from() {
			float f = 0;
			for (Stage s : ALL) if (s.ordinal() < ordinal()) f += s.part;
			return f;
		}

		public static Stage at(float progress) {
			for (Stage s : ALL) if (progress < s.from() + s.part) return s;
			return CALIBRATION;
		}

		/** Part of all energy that has been used at a point of the way. */
		static double spent(double progress) {
			double sum = 0, all = 0;
			for (Stage s : ALL) {
				sum += s.draw * MathHelper.clamp(progress - s.from(), 0, s.part);
				all += s.draw * s.part;
			}
			return Math.min(1, sum / all);
		}
	}

	public enum Status { IDLE, MISSING, READY, RUNNING, NO_POWER, BLOCKED }

	@Nullable private Identifier selected;
	private Status status = Status.IDLE;
	private int progress, duration = 1, nextNoise;
	private boolean busy, repeat;
	/** What the project has swallowed. It comes back when the work is broken off. */
	private final List<ItemStack> loaded = new ArrayList<>();
	/** Everything ever finished here. */
	private final Map<String, Integer> finished = new TreeMap<>();

	public OmegaForgeBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.OMEGA_FORGE, pos, state, INPUTS + 1, CAPACITY);
	}

	/** Projects in the same order on server and client; materials first, then machines, the heaviest last. */
	public static List<RecipeEntry<StrategicRecipe>> recipes(World world) {
		return world.getRecipeManager().listAllOfType(ModRecipes.STRATEGIC).stream().sorted(Comparator.<RecipeEntry<StrategicRecipe>>comparingInt(r -> r.value().energy()).thenComparing(r -> r.id().toString())).toList();
	}

	@Nullable
	public RecipeEntry<StrategicRecipe> recipe() {
		if (selected == null || world == null) return null;
		for (RecipeEntry<StrategicRecipe> r : world.getRecipeManager().listAllOfType(ModRecipes.STRATEGIC)) if (r.id().equals(selected)) return r;
		return null;
	}

	public Status status() {
		return status;
	}

	public boolean busy() {
		return busy;
	}

	public boolean running() {
		return status == Status.RUNNING;
	}

	public boolean repeats() {
		return repeat;
	}

	public Map<String, Integer> finished() {
		return finished;
	}

	public float progress(float delta) {
		return busy ? Math.min(1, (progress + (running() ? delta : 0)) / duration) : 0;
	}

	public Stage stage() {
		return Stage.at(progress(0));
	}

	/** Energy per tick at the moment. */
	public int draw() {
		RecipeEntry<StrategicRecipe> r = recipe();
		return r == null || !busy ? 0 : cost(r.value(), progress);
	}

	private static int cost(StrategicRecipe r, int tick) {
		return (int) (Math.floor(r.energy() * Stage.spent((tick + 1.) / r.time())) - Math.floor(r.energy() * Stage.spent((double) tick / r.time())));
	}

	private void status(Status now) {
		if (status == now) return;
		status = now;
		changed();
	}

	private boolean fits(StrategicRecipe r) {
		ItemStack out = items.get(OUTPUT);
		return out.isEmpty() || ItemStack.areItemsAndComponentsEqual(out, r.result()) && out.getCount() + r.result().getCount() <= out.getMaxCount();
	}

	@Override
	protected void serverTick(ServerWorld world) {
		RecipeEntry<StrategicRecipe> entry = busy || age % 10 == 0 ? recipe() : null;
		if (!busy) {
			if (age % 10 != 0) return;
			status(entry == null ? Status.IDLE : !entry.value().canCraft(this, 0, INPUTS) ? Status.MISSING : !fits(entry.value()) ? Status.BLOCKED : Status.READY);
			if (repeat && status == Status.READY) begin(entry.value());
			return;
		}
		if (entry == null) {                                                 // the recipe is gone, for example with a data pack
			abort(world);
			return;
		}
		StrategicRecipe r = entry.value();
		if (!use(cost(r, progress))) {
			status(Status.NO_POWER);
			return;
		}
		status(Status.RUNNING);
		Stage before = stage();
		progress++;
		work(world, before);
		if (progress < r.time()) {
			if (stage() != before) {
				world.playSound(null, pos, ModSounds.FORGE_STAGE, SoundCategory.BLOCKS, 1.3f, .92f + .05f * stage().ordinal());
				changed();
			}
			return;
		}
		if (!fits(r)) {
			progress = r.time() - 1;
			status(Status.BLOCKED);
			return;
		}
		ItemStack out = items.get(OUTPUT);
		if (out.isEmpty()) items.set(OUTPUT, r.result().copy());
		else out.increment(r.result().getCount());
		finished.merge(entry.id().toString(), r.result().getCount(), Integer::sum);
		loaded.clear();
		busy = false;
		progress = 0;
		world.playSound(null, pos, ModSounds.FORGE_DONE, SoundCategory.BLOCKS, 1.6f, 1);
		world.spawnParticles(ModParticles.SPARK, pos.getX() + .5, pos.getY() + 2, pos.getZ() + .5, 60, .5, .8, .5, .25);
		changed();
	}

	private void work(ServerWorld world, Stage s) {
		if (progress >= nextNoise || nextNoise - progress > 200) {
			nextNoise = progress + 24 + world.random.nextInt(50);
			world.playSound(null, pos, ModSounds.FORGE_ARM, SoundCategory.BLOCKS, .8f, .9f + world.random.nextFloat() * .25f);
		}
		if ((s == Stage.FABRICATION || s == Stage.ASSEMBLY) && progress % 5 == 0) world.spawnParticles(ModParticles.SPARK, pos.getX() + .5, pos.getY() + 1.6 + 1.1 * world.random.nextFloat(), pos.getZ() + .5, 2, .35, .1, .35, .09);
	}

	private void begin(StrategicRecipe r) {
		loaded.clear();
		for (CountedIngredient c : r.ingredients()) {
			int left = c.count();
			for (int i = 0; i < INPUTS && left > 0; i++) if (c.ingredient().test(items.get(i))) {
				ItemStack s = removeStack(i, left);
				left -= s.getCount();
				loaded.add(s);
			}
		}
		busy = true;
		progress = nextNoise = 0;
		duration = r.time();
		status = Status.RUNNING;
		changed();
	}

	private void abort(World world) {
		busy = false;
		progress = 0;
		for (ItemStack s : loaded) {                                          // back into the hoppers, the rest in front of it
			ItemStack rest = s;
			for (int i = 0; i < INPUTS && !rest.isEmpty(); i++) {
				ItemStack at = items.get(i);
				if (at.isEmpty()) {
					items.set(i, rest);
					rest = ItemStack.EMPTY;
				} else if (ItemStack.areItemsAndComponentsEqual(at, rest)) {
					int n = Math.min(rest.getCount(), at.getMaxCount() - at.getCount());
					at.increment(n);
					rest.decrement(n);
				}
			}
			if (!rest.isEmpty()) ItemScatterer.spawn(world, pos.getX(), pos.getY() + 1, pos.getZ(), rest);
		}
		loaded.clear();
		status = Status.IDLE;
		changed();
	}

	@Override
	protected void clientTick(World world) {
		if (running() && progress < duration) progress++;
	}

	@Override
	public boolean onButton(ServerPlayerEntity player, int id) {
		RecipeEntry<StrategicRecipe> now = recipe();
		if (id == START) {
			if (busy || now == null || !now.value().canCraft(this, 0, INPUTS) || !fits(now.value())) return false;
			begin(now.value());
			player.getWorld().playSound(null, pos, ModSounds.FORGE_STAGE, SoundCategory.BLOCKS, 1.3f, .85f);
			return true;
		}
		if (id == ABORT) {
			if (!busy) return false;
			repeat = false;
			abort(player.getWorld());
			return true;
		}
		if (id == REPEAT) {
			repeat = !repeat;
			changed();
			return true;
		}
		List<RecipeEntry<StrategicRecipe>> list = recipes(player.getWorld());
		if (id < 0 || id >= list.size() || busy) return false;
		selected = list.get(id).id();
		changed();
		return true;
	}

	@Override
	public void dropExtras(World world, BlockPos pos) {
		for (ItemStack s : loaded) ItemScatterer.spawn(world, pos.getX(), pos.getY() + 1, pos.getZ(), s);
		loaded.clear();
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
		nbt.putInt("status", status.ordinal());
		nbt.putInt("progress", progress);
		nbt.putInt("duration", duration);
		nbt.putBoolean("busy", busy);
		nbt.putBoolean("repeat", repeat);
		NbtList l = new NbtList();
		for (ItemStack s : loaded) if (!s.isEmpty()) l.add(s.encode(lookup));
		nbt.put("loaded", l);
		NbtCompound f = new NbtCompound();
		finished.forEach(f::putInt);
		nbt.put("finished", f);
	}

	@Override
	protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		super.readNbt(nbt, lookup);
		selected = nbt.contains("recipe") ? Identifier.tryParse(nbt.getString("recipe")) : null;
		status = Status.values()[MathHelper.clamp(nbt.getInt("status"), 0, Status.values().length - 1)];
		progress = nbt.getInt("progress");
		duration = Math.max(1, nbt.getInt("duration"));
		busy = nbt.getBoolean("busy");
		repeat = nbt.getBoolean("repeat");
		loaded.clear();
		for (NbtElement e : nbt.getList("loaded", NbtElement.COMPOUND_TYPE)) ItemStack.fromNbt(lookup, e).ifPresent(loaded::add);
		finished.clear();
		NbtCompound f = nbt.getCompound("finished");
		for (String k : f.getKeys()) finished.put(k, f.getInt(k));
	}

	@Override
	public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) {
		return new MachineScreenHandlers.OmegaForge(syncId, inv, this);
	}
}
