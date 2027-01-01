package dev.orbitwright.block.entity;

import dev.orbitwright.multiverse.Incursion;
import dev.orbitwright.multiverse.Multiverse;
import dev.orbitwright.multiverse.Outcome;
import dev.orbitwright.net.AnomalyPayload;
import dev.orbitwright.registry.ModBlockEntities;
import dev.orbitwright.registry.ModSounds;
import dev.orbitwright.screen.MachineScreenHandlers;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

/**
 * Pushes an approaching Earth back by swinging against it. The swing runs away by itself: somebody has to keep it in the middle until the
 * lock is complete. Let go of it, and the machine overheats, shuts down and makes things worse.
 */
public class StabilizerBlockEntity extends MachineBlockEntity {
	public static final int CAPACITY = 2_000_000, DRAW = 1_200, COOL = 2_400, TOGGLE = 0, LEFT = 1, RIGHT = 2;
	/** In this part of the scale the lock grows; beyond the second it gets hot. */
	public static final float GOOD = .35f, BAD = .78f;

	public enum State { IDLE, RUNNING, COOLING, DONE }

	private State state = State.IDLE;
	private int time;
	private float lock, heat, swing, speed;

	public StabilizerBlockEntity(BlockPos pos, BlockState blockState) {
		super(ModBlockEntities.REALITY_STABILIZER, pos, blockState, 0, CAPACITY);
	}

	public State state() {
		return state;
	}

	/** Ticks in this state. */
	public int time() {
		return time;
	}

	/** 0..100 */
	public float lock() {
		return lock;
	}

	/** 0..100 */
	public float heat() {
		return heat;
	}

	/** -1.2..1.2, in the middle is best. */
	public float swing(float delta) {
		return MathHelper.clamp(swing + speed * delta, -1.2f, 1.2f);
	}

	private void become(ServerWorld w, State s) {
		state = s;
		time = 0;
		Multiverse.get(w.getServer()).device(w, pos, Multiverse.Device.Kind.STABILIZER, s == State.RUNNING);
		changed();
	}

	@Override
	protected void serverTick(ServerWorld w) {
		time++;
		if (age % 20 == 1) Multiverse.get(w.getServer()).device(w, pos, Multiverse.Device.Kind.STABILIZER, state == State.RUNNING);
		switch (state) {
			case RUNNING -> run(w);
			case COOLING -> {
				heat = Math.max(0, heat - 100f / COOL);
				if (time % 8 == 0) w.spawnParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, pos.getX() + .5, pos.getY() + 3.2, pos.getZ() + .5, 1, .3, .2, .3, .02);
				if (time >= COOL) become(w, State.IDLE);
			}
			case DONE -> {
				if (time >= 400) {
					lock = heat = 0;
					become(w, State.IDLE);
				}
			}
			default -> { }
		}
	}

	private void run(ServerWorld w) {
		Multiverse m = Multiverse.get(w.getServer());
		Incursion i = m.incursion(w);
		if (i == null || !i.running()) {                                     // somebody was faster
			lock = heat = 0;
			become(w, State.IDLE);
			return;
		}
		if (!use(DRAW)) {
			fail(w, m, i);
			return;
		}
		speed = MathHelper.clamp((speed + (float) w.random.nextGaussian() * .0016f * (1 + .5f * i.violence) + swing * .0006f) * .985f, -.06f, .06f);
		swing += speed;
		if (Math.abs(swing) > 1.2f) {
			swing = Math.signum(swing) * 1.2f;
			speed *= -.2f;
		}
		float off = Math.abs(swing);
		lock = MathHelper.clamp(lock + (off < GOOD ? .125f * (1 + .15f * Math.min(4, m.anchors(i.affected))) : off < BAD ? .02f : -.06f), 0, 100);
		heat = MathHelper.clamp(heat + (off > BAD ? .55f : off < GOOD ? -.18f : -.05f), 0, 100);
		if (time % 4 == 0) changed();
		if (time % 52 == 1) w.playSound(null, pos, ModSounds.STABILIZER_RUN, SoundCategory.BLOCKS, 1.4f, .85f + .3f * lock / 100);
		if (heat > 60 && time % 20 == 0) w.playSound(null, pos, ModSounds.SCAN_PING, SoundCategory.BLOCKS, 1, 1.9f);
		if (heat >= 100) fail(w, m, i);
		else if (lock >= 100) {
			become(w, State.DONE);
			w.playSound(null, pos, ModSounds.INCURSION_HELD, SoundCategory.BLOCKS, 3, 1);
			m.end(i, Outcome.STABILIZED);
		}
	}

	private void fail(ServerWorld w, Multiverse m, Incursion i) {
		lock = swing = speed = 0;
		heat = 100;
		become(w, State.COOLING);
		m.strain(i, 10);
		w.playSound(null, pos, ModSounds.STABILIZER_FAIL, SoundCategory.BLOCKS, 2.5f, .9f);
		w.spawnParticles(ParticleTypes.EXPLOSION, pos.getX() + .5, pos.getY() + 3.2, pos.getZ() + .5, 5, .6, .4, .6, 0);
		w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + .5, pos.getY() + 3, pos.getZ() + .5, 90, 1, 1, 1, .6);
		Multiverse.anomaly(w, new AnomalyPayload(AnomalyPayload.Kind.TREMOR, pos.getX(), pos.getY(), pos.getZ(), w.random.nextLong(), .9f));
	}

	@Override
	protected void clientTick(World world) {
		time++;
		if (state == State.RUNNING) swing = MathHelper.clamp(swing + speed, -1.2f, 1.2f);
	}

	@Override
	public boolean onButton(ServerPlayerEntity player, int id) {
		ServerWorld w = player.getServerWorld();
		if (id == TOGGLE) {
			if (state == State.RUNNING) {                                        // switched off in time, without damage
				lock = 0;
				become(w, State.IDLE);
				return true;
			}
			Incursion i = Multiverse.get(player.server).incursion(w);
			if (state != State.IDLE || i == null || !i.running() || energy < CAPACITY / 4) return false;
			lock = heat = 0;
			swing = (w.random.nextBoolean() ? 1 : -1) * .5f;
			speed = 0;
			become(w, State.RUNNING);
			w.playSound(null, pos, ModSounds.STABILIZER_RUN, SoundCategory.BLOCKS, 2, .7f);
			return true;
		}
		if (state != State.RUNNING || id != LEFT && id != RIGHT) return false;
		speed += id == LEFT ? -.014f : .014f;
		changed();
		return true;
	}

	@Override
	public void dropExtras(World world, BlockPos pos) {
		if (world instanceof ServerWorld w) Multiverse.get(w.getServer()).forget(w, pos);
	}

	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		super.writeNbt(nbt, lookup);
		nbt.putInt("state", state.ordinal());
		nbt.putInt("time", time);
		nbt.putFloat("lock", lock);
		nbt.putFloat("heat", heat);
		nbt.putFloat("swing", swing);
		nbt.putFloat("speed", speed);
	}

	@Override
	protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		super.readNbt(nbt, lookup);
		state = State.values()[MathHelper.clamp(nbt.getInt("state"), 0, 3)];
		time = nbt.getInt("time");
		lock = nbt.getFloat("lock");
		heat = nbt.getFloat("heat");
		swing = nbt.getFloat("swing");
		speed = nbt.getFloat("speed");
	}

	@Override
	public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) {
		return new MachineScreenHandlers.Panel(syncId, inv, this);
	}
}
