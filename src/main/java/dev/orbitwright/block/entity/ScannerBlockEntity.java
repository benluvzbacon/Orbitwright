package dev.orbitwright.block.entity;

import dev.orbitwright.entity.RiftEntity;
import dev.orbitwright.multiverse.Earth;
import dev.orbitwright.multiverse.Incursion;
import dev.orbitwright.multiverse.Multiverse;
import dev.orbitwright.registry.ModBlockEntities;
import dev.orbitwright.registry.ModSounds;
import dev.orbitwright.screen.MachineScreenHandlers;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** Looks for other Earths, tells them apart, and with enough power opens a gate to the one it is locked on. */
public class ScannerBlockEntity extends MachineBlockEntity {
	public static final int CAPACITY = 300_000, SCAN_TIME = 160, SCAN_DRAW = 375, GATE_COST = 120_000, GATE_DRAW = 200, SCAN = 0, GATE = 1, TARGET = 10;
	private int scanning;
	@Nullable private Earth target, found;
	private boolean gate;
	@Nullable private UUID rift;

	public ScannerBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.DIMENSIONAL_SCANNER, pos, state, 0, CAPACITY);
	}

	/** 0..1 while it is looking, otherwise 0. */
	public float scan(float delta) {
		return scanning <= 0 ? 0 : Math.min(1, 1 - (scanning - delta) / SCAN_TIME);
	}

	@Nullable
	public Earth target() {
		return target;
	}

	/** What the last scan has come back with. */
	@Nullable
	public Earth found() {
		return found;
	}

	public boolean gate() {
		return gate;
	}

	private Vec3d door() {
		Direction f = getCachedState().get(dev.orbitwright.block.MachineBlock.FACING);
		return Vec3d.ofBottomCenter(pos.offset(f, 3)).add(0, .1, 0);
	}

	@Override
	protected void serverTick(ServerWorld world) {
		if (scanning > 0) {
			if (!use(SCAN_DRAW)) {
				scanning = 0;
				changed();
			} else if (--scanning == 0) result(world);
			else if (scanning % 32 == 0) world.playSound(null, pos, ModSounds.SCAN_PING, SoundCategory.BLOCKS, .7f, .9f + .25f * (1 - scanning / (float) SCAN_TIME));
		}
		if (!gate) return;
		RiftEntity r = rift == null ? null : world.getEntity(rift) instanceof RiftEntity e ? e : null;
		if (r == null || r.closing() > 0 || target == null || Multiverse.get(world.getServer()).gone(target) || !use(GATE_DRAW)) {
			shut(world);
			return;
		}
		if (age % 10 == 0) r.feed(60);
	}

	/** The one that is coming is the easiest to find; then the next nobody has seen yet. */
	private void result(ServerWorld world) {
		Multiverse m = Multiverse.get(world.getServer());
		Earth here = Earth.of(world.getRegistryKey());
		Incursion i = m.incursion(world);
		found = null;
		if (i != null && !m.known(i.target)) found = i.target;
		else for (Earth e : Earth.ALL) if (e != here && !m.known(e) && !m.gone(e) && (found == null || e.distance < found.distance)) found = e;
		if (found != null) {
			m.learn(found);
			if (target == null) target = found;
		}
		world.playSound(null, pos, ModSounds.INCURSION_PHASE, SoundCategory.BLOCKS, .5f, 1.5f);
		for (ServerPlayerEntity p : world.getPlayers(p -> p.squaredDistanceTo(pos.toCenterPos()) < 400)) {
			if (found != null) {
				p.sendMessage(net.minecraft.text.Text.translatable("message.orbitwright.scan_found", found.title()).withColor(0x7FE3FF), true);
				dev.orbitwright.space.Space.grant(p, "scanner");
			} else p.sendMessage(net.minecraft.text.Text.translatable("message.orbitwright.scan_nothing").withColor(0x8FB4C8), true);
		}
		changed();
	}

	private void shut(ServerWorld world) {
		if (rift != null && world.getEntity(rift) instanceof RiftEntity e) e.close();
		gate = false;
		rift = null;
		changed();
	}

	@Override
	protected void clientTick(World world) {
		if (scanning > 1) scanning--;
	}

	@Override
	public boolean onButton(ServerPlayerEntity player, int id) {
		ServerWorld w = player.getServerWorld();
		Multiverse m = Multiverse.get(player.server);
		if (id == SCAN) {
			if (scanning > 0 || energy < SCAN_DRAW * SCAN_TIME) return false;
			scanning = SCAN_TIME;
			found = null;
			w.playSound(null, pos, ModSounds.SCAN_PING, SoundCategory.BLOCKS, .9f, .8f);
			changed();
			return true;
		}
		if (id == GATE) {
			if (gate) {
				shut(w);
				return true;
			}
			if (target == null || m.gone(target) || !m.known(target) || w.getServer().getWorld(target.world()) == null || target == Earth.of(w.getRegistryKey())) return false;
			Vec3d at = door();
			if (!w.getBlockState(BlockPos.ofFloored(at)).getCollisionShape(w, BlockPos.ofFloored(at)).isEmpty() || !w.getBlockState(BlockPos.ofFloored(at).up()).getCollisionShape(w, BlockPos.ofFloored(at).up()).isEmpty()) {
				player.sendMessage(net.minecraft.text.Text.translatable("message.orbitwright.gate_space").withColor(0xFF6A55), true);
				return false;
			}
			if (!use(GATE_COST)) return false;
			RiftEntity r = RiftEntity.make(w, at, RiftEntity.Kind.GATE, target, 100);
			w.spawnEntity(r);
			w.playSound(null, at.x, at.y, at.z, ModSounds.RIFT_OPEN, SoundCategory.BLOCKS, 2, .8f);
			rift = r.getUuid();
			gate = true;
			changed();
			return true;
		}
		int k = id - TARGET;
		if (k < 0 || k >= Earth.ALL.length || gate || !m.known(Earth.ALL[k]) || m.gone(Earth.ALL[k])) return false;
		target = Earth.ALL[k];
		changed();
		return true;
	}

	@Override
	public void dropExtras(World world, BlockPos pos) {
		if (world instanceof ServerWorld w && gate) shut(w);
	}

	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		super.writeNbt(nbt, lookup);
		nbt.putInt("scanning", scanning);
		if (target != null) nbt.putString("target", target.key);
		if (found != null) nbt.putString("found", found.key);
		nbt.putBoolean("gate", gate);
		if (rift != null) nbt.putUuid("rift", rift);
	}

	@Override
	protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		super.readNbt(nbt, lookup);
		scanning = nbt.getInt("scanning");
		target = Earth.byKey(nbt.getString("target"));
		found = Earth.byKey(nbt.getString("found"));
		gate = nbt.getBoolean("gate");
		rift = nbt.containsUuid("rift") ? nbt.getUuid("rift") : null;
	}

	@Override
	public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) {
		return new MachineScreenHandlers.Panel(syncId, inv, this);
	}
}
