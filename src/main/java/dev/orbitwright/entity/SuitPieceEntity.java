package dev.orbitwright.entity;

import dev.orbitwright.block.entity.SuitHolder;
import dev.orbitwright.item.SuitPieceItem;
import dev.orbitwright.registry.ModEntities;
import dev.orbitwright.registry.ModParticles;
import dev.orbitwright.registry.ModSounds;
import dev.orbitwright.suit.*;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** A suit component flying on its own thrusters, either to its pilot or to a station. Never loses the item it carries. */
public class SuitPieceEntity extends Entity {
	private static final TrackedData<ItemStack> STACK = DataTracker.registerData(SuitPieceEntity.class, TrackedDataHandlerRegistry.ITEM_STACK);
	@Nullable private UUID pilot;
	@Nullable private BlockPos station;
	private boolean recall, rescue;
	private int delay, flown;
	/** Where the pilot was a tick ago: a pilot who flies is moved by their own computer, the server does not know their speed. */
	@Nullable private Vec3d seen;

	public SuitPieceEntity(EntityType<? extends SuitPieceEntity> type, World world) {
		super(type, world);
		noClip = true;
	}

	public static SuitPieceEntity recall(World world, ServerPlayerEntity pilot, ItemStack stack, Vec3d from, int delay) {
		SuitPieceEntity e = new SuitPieceEntity(ModEntities.SUIT_PIECE, world);
		e.setPosition(from);
		e.dataTracker.set(STACK, stack);
		e.pilot = pilot.getUuid();
		e.recall = true;
		e.delay = delay;
		e.setVelocity(world.random.nextGaussian() * .08, .32, world.random.nextGaussian() * .08);
		return e;
	}

	/** Dives after a pilot who is already falling. */
	public static SuitPieceEntity rescue(World world, ServerPlayerEntity pilot, ItemStack stack, Vec3d from, int delay) {
		SuitPieceEntity e = recall(world, pilot, stack, from, delay);
		e.rescue = true;
		e.setVelocity(pilot.getVelocity());
		return e;
	}

	public static SuitPieceEntity dispatch(World world, ServerPlayerEntity pilot, ItemStack stack, Vec3d from, @Nullable BlockPos station) {
		SuitPieceEntity e = new SuitPieceEntity(ModEntities.SUIT_PIECE, world);
		e.setPosition(from);
		e.dataTracker.set(STACK, stack);
		e.pilot = pilot.getUuid();
		e.station = station;
		e.delay = 8;
		Vec3d out = from.subtract(pilot.getPos().add(0, 1, 0)).normalize();
		e.setVelocity(out.multiply(.55).add(0, .25, 0));
		return e;
	}

	public ItemStack stack() {
		return dataTracker.get(STACK);
	}

	@Override
	protected void initDataTracker(DataTracker.Builder builder) {
		builder.add(STACK, ItemStack.EMPTY);
	}

	@Override
	public void tick() {
		super.tick();
		World w = getWorld();
		if (w.isClient) {
			for (int i = 0; i < 2; i++) w.addParticle(ModParticles.THRUSTER, getX(), getY() + .1, getZ(), random.nextGaussian() * .02 - getVelocity().x * .2, -.06 - getVelocity().y * .2, random.nextGaussian() * .02 - getVelocity().z * .2);
			setYaw(getYaw() + 9);
			return;
		}
		if (!(stack().getItem() instanceof SuitPieceItem item)) {
			discard();
			return;
		}
		flown++;
		ServerWorld sw = (ServerWorld) w;
		ServerPlayerEntity player = pilot == null ? null : sw.getServer().getPlayerManager().getPlayer(pilot);
		Vec3d goal;
		if (recall) {
			if (player == null || player.getWorld() != w || !player.isAlive()) {
				drop();
				return;
			}
			goal = SuitAbilities.slotPos(player, item.slot);
		} else {
			SuitHolder h = station != null && w.getBlockEntity(station) instanceof SuitHolder s ? s : null;
			if (h == null) {                                                  // no station: tumble to the ground, the recall key finds it there
				setVelocity(getVelocity().multiply(.92).add(0, -.03, 0));
				setPosition(getPos().add(getVelocity()));
				velocityDirty = true;
				if (flown > 30) drop();
				return;
			}
			goal = h.piecePos(item.slot);
		}
		if (isRemoved()) return;
		Vec3d to = goal.subtract(getPos());
		double d = to.length();
		if (rescue) {                                                      // falls along with the pilot and closes in
			if (d < 1.1 && flown > delay + 6) {
				arrive(sw, item, player);
				return;
			}
			Vec3d with = seen == null ? player.getVelocity() : player.getPos().subtract(seen);
			if (with.lengthSquared() > 25) with = Vec3d.ZERO;
			seen = player.getPos();
			setVelocity(with.add(to.multiply(flown <= delay ? .02 : Math.min(.5, .06 + (flown - delay) * .03))));
		} else if (flown > delay + 12) {
			if (d < Math.max(.8, getVelocity().length() + .3)) {
				arrive(sw, item, player);
				return;
			}
			double speed = Math.min(1.7, .35 + (flown - delay - 12) * .05);
			// climb first when far away, so pieces arc over terrain
			Vec3d dir = to.normalize().add(0, d > 14 ? .45 : 0, 0).normalize();
			setVelocity(getVelocity().lerp(dir.multiply(Math.min(speed, d)), .28));
		} else setVelocity(getVelocity().multiply(.9));
		setPosition(getPos().add(getVelocity()));
		velocityDirty = true;
		if (flown > 900) drop();
	}

	private void arrive(ServerWorld w, SuitPieceItem item, @Nullable ServerPlayerEntity player) {
		if (recall) {
			if (player == null || !SuitLoadout.of(player).get(item.slot).isEmpty()) {
				if (player != null) player.getInventory().offerOrDrop(stack().copy());
				else drop();
				discard();
				return;
			}
			SuitManager.equip(player, item.slot, stack().copy());
			if (rescue && !player.isOnGround() && SuitLoadout.of(player).canFly()) SuitManager.startFlight(player, true);
			player.addVelocity(getVelocity().multiply(.12));
			player.velocityModified = true;
		} else if (!(w.getBlockEntity(station) instanceof SuitHolder h) || !h.putPiece(item.slot, stack().copy())) {
			drop();
			return;
		}
		w.spawnParticles(ModParticles.SPARK, getX(), getY(), getZ(), 8, .1, .1, .1, .1);
		w.playSound(null, getX(), getY(), getZ(), ModSounds.EQUIP, SoundCategory.PLAYERS, .7f, 1.25f);
		discard();
	}

	private void drop() {
		if (isRemoved()) return;
		dropStack(stack().copy());
		discard();
	}

	@Override
	protected void readCustomDataFromNbt(NbtCompound nbt) {
		dataTracker.set(STACK, ItemStack.fromNbtOrEmpty(getRegistryManager(), nbt.getCompound("stack")));
		pilot = nbt.containsUuid("pilot") ? nbt.getUuid("pilot") : null;
		station = nbt.contains("station") ? BlockPos.fromLong(nbt.getLong("station")) : null;
		recall = nbt.getBoolean("recall");
		rescue = nbt.getBoolean("rescue");
		flown = nbt.getInt("flown");
	}

	@Override
	protected void writeCustomDataToNbt(NbtCompound nbt) {
		if (!stack().isEmpty()) nbt.put("stack", stack().encode(getRegistryManager()));
		if (pilot != null) nbt.putUuid("pilot", pilot);
		if (station != null) nbt.putLong("station", station.asLong());
		nbt.putBoolean("recall", recall);
		nbt.putBoolean("rescue", rescue);
		nbt.putInt("flown", flown);
	}

	@Override
	public boolean shouldRender(double distance) {
		return distance < MathHelper.square(128);
	}
}
