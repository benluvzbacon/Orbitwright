package dev.orbitwright.block.entity;

import dev.orbitwright.multiverse.Earth;
import dev.orbitwright.multiverse.Incursion;
import dev.orbitwright.multiverse.Multiverse;
import dev.orbitwright.registry.ModBlockEntities;
import dev.orbitwright.registry.ModItems;
import dev.orbitwright.registry.ModSounds;
import dev.orbitwright.screen.MachineScreenHandlers;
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
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/** Removes one chosen Earth from the multiverse. A full charge and a lens for every shot; until the countdown is over it can be called off. */
public class EarthbreakerBlockEntity extends MachineBlockEntity {
	public static final int CAPACITY = 10_000_000, COUNTDOWN = 300, FIRING = 160, COOL = 1_200, FIRE = 0, ABORT = 1, TARGET = 10;

	public enum State { IDLE, CHARGING, FIRING, COOLING }

	/** Why it cannot fire now, in the order in which it is checked. */
	public enum Lack { NONE, BUSY, TARGET, GONE, POWER, LENS, SKY }

	private State state = State.IDLE;
	private int time;
	@Nullable private Earth target;
	/** Where the beam goes. */
	private final Vector3f aim = new Vector3f(0, 1, 0);

	public EarthbreakerBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.EARTHBREAKER, pos, state, 1, CAPACITY);
	}

	public State state() {
		return state;
	}

	public int time() {
		return time;
	}

	@Nullable
	public Earth target() {
		return target;
	}

	public Vector3f aim() {
		return aim;
	}

	public boolean open() {
		return world != null && world.isSkyVisible(pos.up(6));
	}

	/** The part of the question that server and client can both answer. */
	public Lack lack(boolean targetGone) {
		return state != State.IDLE ? Lack.BUSY : target == null || world != null && target == Earth.of(world.getRegistryKey()) ? Lack.TARGET : targetGone ? Lack.GONE : energy < CAPACITY ? Lack.POWER
				: !items.getFirst().isOf(ModItems.SINGULARITY_LENS) ? Lack.LENS : !open() ? Lack.SKY : Lack.NONE;
	}

	private void become(State s) {
		state = s;
		time = 0;
		changed();
	}

	@Override
	protected void serverTick(ServerWorld w) {
		if (state == State.IDLE) return;
		time++;
		Multiverse m = Multiverse.get(w.getServer());
		switch (state) {
			case CHARGING -> {
				if (target == null || m.gone(target) || !open()) {
					call(w, "aborted");
					become(State.IDLE);
					return;
				}
				if (time % 20 == 0 && time <= COUNTDOWN) w.playSound(null, pos, ModSounds.SCAN_PING, SoundCategory.BLOCKS, 2, time > COUNTDOWN - 100 ? 1.7f : 1.2f);
				if (time % 20 == 0 && COUNTDOWN - time <= 200 && COUNTDOWN > time) call(w, "countdown", (COUNTDOWN - time) / 20);
				if (time < COUNTDOWN) return;
				extract(CAPACITY);
				items.getFirst().decrement(1);
				Incursion i = m.destroy(w.getServer(), target, Earth.of(w.getRegistryKey()));
				if (i != null) aim.set(Incursion.direction(i.seed, i.step()));
				else aim.set(.2f, 1, .1f).normalize();
				w.playSound(null, pos, ModSounds.BREAKER_FIRE, SoundCategory.BLOCKS, 8, 1);
				become(State.FIRING);
			}
			case FIRING -> {
				if (time >= FIRING) become(State.COOLING);
			}
			default -> {
				if (time >= COOL) become(State.IDLE);
			}
		}
	}

	private void call(ServerWorld w, String key, Object... args) {
		for (ServerPlayerEntity p : w.getPlayers(p -> p.squaredDistanceTo(pos.toCenterPos()) < 128 * 128)) p.sendMessage(Text.translatable("message.orbitwright.breaker_" + key, args).withColor(0xFF6A55), true);
	}

	@Override
	protected void clientTick(World world) {
		if (state != State.IDLE) time++;
	}

	@Override
	public boolean onButton(ServerPlayerEntity player, int id) {
		Multiverse m = Multiverse.get(player.server);
		if (id == FIRE) {
			if (lack(target != null && m.gone(target)) != Lack.NONE || !m.known(target)) return false;
			become(State.CHARGING);
			player.getWorld().playSound(null, pos, ModSounds.BREAKER_CHARGE, SoundCategory.BLOCKS, 5, 1);
			return true;
		}
		if (id == ABORT) {
			if (state != State.CHARGING) return false;
			call(player.getServerWorld(), "aborted");
			become(State.IDLE);
			return true;
		}
		int k = id - TARGET;
		if (k < 0 || k >= Earth.ALL.length || state != State.IDLE) return false;
		Earth e = Earth.ALL[k];
		if (!e.alternate() || !m.known(e) || m.gone(e) || e == Earth.of(player.getWorld().getRegistryKey())) return false;
		target = e;
		changed();
		return true;
	}

	@Override
	public boolean isValid(int slot, ItemStack stack) {
		return stack.isOf(ModItems.SINGULARITY_LENS);
	}

	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		super.writeNbt(nbt, lookup);
		nbt.putInt("state", state.ordinal());
		nbt.putInt("time", time);
		if (target != null) nbt.putString("target", target.key);
		nbt.putFloat("ax", aim.x);
		nbt.putFloat("ay", aim.y);
		nbt.putFloat("az", aim.z);
	}

	@Override
	protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		super.readNbt(nbt, lookup);
		state = State.values()[MathHelper.clamp(nbt.getInt("state"), 0, 3)];
		time = nbt.getInt("time");
		target = Earth.byKey(nbt.getString("target"));
		if (nbt.contains("ay")) aim.set(nbt.getFloat("ax"), nbt.getFloat("ay"), nbt.getFloat("az"));
	}

	@Override
	public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) {
		return new MachineScreenHandlers.Earthbreaker(syncId, inv, this);
	}
}
