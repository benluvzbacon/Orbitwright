package dev.orbitwright.block.entity;

import dev.orbitwright.energy.EnergyNode;
import dev.orbitwright.registry.ModBlockEntities;
import dev.orbitwright.registry.ModItems;
import dev.orbitwright.registry.ModSounds;
import dev.orbitwright.research.ResearchState;
import dev.orbitwright.screen.MachineScreenHandlers;
import dev.orbitwright.suit.SuitType;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** Researches suit blueprints and monitors the power network it is wired to. */
public class ComputerBlockEntity extends MachineBlockEntity {
	public static final int RATE = 1_500;
	@Nullable private SuitType researching;
	@Nullable private UUID researcher;
	private int invested;
	// network overview, refreshed once a second
	public int generators, storages, consumers, networkOutput, gantryPercent = -1;
	public long networkStored, networkCapacity;

	public ComputerBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.COMPUTER, pos, state, 1, 100_000);
	}

	@Nullable
	public SuitType researching() {
		return researching;
	}

	public float progress() {
		return researching == null || researching.researchEnergy == 0 ? 0 : Math.min(1, invested / (float) researching.researchEnergy);
	}

	@Override
	protected void serverTick(ServerWorld world) {
		if (age % 20 == 0) scan(world);
		if (researching == null) return;
		int put = extract(Math.min(RATE, researching.researchEnergy - invested));
		invested += put;
		if (put > 0 && age % 10 == 0) changed();
		if (invested < researching.researchEnergy) return;
		if (researcher != null) {
			ResearchState.get(world.getServer()).unlock(world.getServer(), researcher, researching);
			PlayerEntity p = world.getPlayerByUuid(researcher);
			if (p != null) p.sendMessage(Text.translatable("message.orbitwright.unlocked", researching.title()), false);
		}
		world.playSound(null, pos, ModSounds.GANTRY_COMPLETE, SoundCategory.BLOCKS, .8f, 1.2f);
		researching = null;
		researcher = null;
		invested = 0;
		changed();
	}

	private void scan(ServerWorld world) {
		int g = 0, s = 0, c = 0, out = 0, gantry = -1;
		long have = 0, cap = 0;
		for (EnergyNode n : links.get(world, pos, this)) {
			switch (n.role()) {
				case GENERATOR -> {
					g++;
					if (n instanceof GeneratorBlockEntity gen) out += gen.currentOutput();
				}
				case STORAGE -> s++;
				case CONSUMER -> c++;
			}
			have += n.stored();
			cap += n.capacity();
			if (n instanceof GantryBlockEntity b) gantry = Math.round(b.totalProgress(0) * 100);
		}
		if (g != generators || s != storages || c != consumers || out != networkOutput || have != networkStored || cap != networkCapacity || gantry != gantryPercent) {
			generators = g;
			storages = s;
			consumers = c;
			networkOutput = out;
			networkStored = have;
			networkCapacity = cap;
			gantryPercent = gantry;
			changed();
		}
	}

	/** Button id = suit to research. Data chips are paid up front, energy flows in over time. */
	@Override
	public boolean onButton(ServerPlayerEntity player, int id) {
		if (id < 0 || id >= SuitType.values().length || researching != null) return false;
		SuitType t = SuitType.values()[id];
		ResearchState state = ResearchState.get(player.server);
		if (state.isUnlocked(player.getUuid(), t) || t.requires != null && !state.isUnlocked(player.getUuid(), t.requires)) return false;
		ItemStack chips = items.getFirst();
		if (!player.isCreative()) {
			if (!chips.isOf(ModItems.DATA_CHIP) || chips.getCount() < t.researchChips) return false;
			chips.decrement(t.researchChips);
		}
		researching = t;
		researcher = player.getUuid();
		invested = 0;
		player.getWorld().playSound(null, pos, ModSounds.POWER_UP, SoundCategory.BLOCKS, .5f, 1.4f);
		changed();
		return true;
	}

	@Override
	public boolean isValid(int slot, ItemStack stack) {
		return stack.isOf(ModItems.DATA_CHIP);
	}

	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		super.writeNbt(nbt, lookup);
		if (researching != null) nbt.putString("researching", researching.key);
		if (researcher != null) nbt.putUuid("researcher", researcher);
		nbt.putInt("invested", invested);
		nbt.putIntArray("network", new int[]{generators, storages, consumers, networkOutput, gantryPercent});
		nbt.putLong("network_stored", networkStored);
		nbt.putLong("network_capacity", networkCapacity);
	}

	@Override
	protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		super.readNbt(nbt, lookup);
		researching = SuitType.byKey(nbt.getString("researching"));
		researcher = nbt.containsUuid("researcher") ? nbt.getUuid("researcher") : null;
		invested = nbt.getInt("invested");
		int[] n = nbt.getIntArray("network");
		if (n.length == 5) {
			generators = n[0];
			storages = n[1];
			consumers = n[2];
			networkOutput = n[3];
			gantryPercent = n[4];
		}
		networkStored = nbt.getLong("network_stored");
		networkCapacity = nbt.getLong("network_capacity");
	}

	@Override
	public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) {
		return new MachineScreenHandlers.Computer(syncId, inv, this);
	}
}
