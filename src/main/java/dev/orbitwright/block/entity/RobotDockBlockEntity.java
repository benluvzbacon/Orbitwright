package dev.orbitwright.block.entity;

import dev.orbitwright.block.MachineBlock;
import dev.orbitwright.entity.WorkshopBotEntity;
import dev.orbitwright.registry.ModBlockEntities;
import dev.orbitwright.screen.MachineScreenHandlers;
import dev.orbitwright.workshop.Bots;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** Where a workshop robot lives: charges it, and tells whoever asks how it is doing. */
public class RobotDockBlockEntity extends MachineBlockEntity {
	public static final int CAPACITY = 200_000, RATE = 400, CALL = 0, HOME = 1;
	/** away: how far it is, in blocks; -1: in another world or out of sight */
	@Nullable private UUID bot;
	private String name = "";
	private int charge, away = -1, held;
	private boolean follows;
	private WorkshopBotEntity.Job job = WorkshopBotEntity.Job.IDLE;

	public RobotDockBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.ROBOT_DOCK, pos, state, 0, CAPACITY);
	}

	public Direction facing() {
		return getCachedState().get(MachineBlock.FACING);
	}

	/** Where the robot stands while it is here. */
	public Vec3d parking() {
		return Vec3d.ofBottomCenter(pos).add(Vec3d.of(facing().getVector()).multiply(.28)).add(0, 2.7 / 16, 0);
	}

	public boolean free() {
		if (bot == null) return true;
		if (!(world instanceof ServerWorld w)) return false;
		return Bots.get(w.getServer()).entry(bot) == null;                     // it has been packed up
	}

	public boolean belongs(UUID id) {
		return id.equals(bot);
	}

	public void claim(WorkshopBotEntity b) {
		bot = b.getUuid();
		look(b);
		changed();
	}

	/** Called while the robot stands here. */
	public void hold(WorkshopBotEntity b) {
		if (held == 0) changed();
		held = 5;
	}

	public boolean known() {
		return bot != null;
	}

	public boolean occupied() {
		return held > 0;
	}

	public boolean charging() {
		return held > 0 && energy > 0 && charge < 100;
	}

	public String name() {
		return name;
	}

	public int charge() {
		return charge;
	}

	public int away() {
		return away;
	}

	public boolean follows() {
		return follows;
	}

	public WorkshopBotEntity.Job job() {
		return job;
	}

	private void look(WorkshopBotEntity b) {
		int d = (int) Math.sqrt(b.squaredDistanceTo(pos.toCenterPos()));
		String n = b.hasCustomName() ? b.getCustomName().getString() : "";
		if (charge == b.charge() && away == d && job == b.job() && follows == b.follows() && name.equals(n)) return;
		charge = b.charge();
		away = d;
		job = b.job();
		follows = b.follows();
		name = n;
		changed();
	}

	@Override
	protected void serverTick(ServerWorld world) {
		if (held > 0 && --held == 0) changed();
		if (bot == null || age % 10 != 0) return;
		if (world.getEntity(bot) instanceof WorkshopBotEntity b && b.dock() != null && b.dock().pos().equals(pos)) {
			look(b);
			return;
		}
		if (free() || world.getEntity(bot) != null) {                          // packed up, or it lives somewhere else now
			bot = null;
			changed();
		} else if (away != -1) {
			away = -1;
			changed();
		}
	}

	@Override
	public boolean onButton(ServerPlayerEntity p, int id) {
		WorkshopBotEntity b = bot == null ? null : Bots.find(p.server, bot);
		if (b == null) return false;
		if (!b.belongsTo(p)) {
			p.sendMessage(net.minecraft.text.Text.translatable("message.orbitwright.bot_not_yours", b.getDisplayName(), b.ownerName()), true);
			return false;
		}
		if (id == CALL) return b.call(p).startsWith("bot_") && b.follows();
		if (id != HOME) return false;
		b.sendHome();
		return true;
	}

	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		super.writeNbt(nbt, lookup);
		if (bot != null) nbt.putUuid("bot", bot);
		nbt.putString("name", name);
		nbt.putInt("charge", charge);
		nbt.putInt("away", away);
		nbt.putBoolean("held", held > 0);
		nbt.putBoolean("follows", follows);
		nbt.putInt("job", job.ordinal());
	}

	@Override
	protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		super.readNbt(nbt, lookup);
		bot = nbt.containsUuid("bot") ? nbt.getUuid("bot") : null;
		name = nbt.getString("name");
		charge = nbt.getInt("charge");
		away = nbt.contains("away") ? nbt.getInt("away") : -1;
		held = nbt.getBoolean("held") ? 1 : 0;
		follows = nbt.getBoolean("follows");
		job = WorkshopBotEntity.Job.values()[Math.floorMod(nbt.getInt("job"), WorkshopBotEntity.Job.values().length)];
	}

	@Override
	public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) {
		return new MachineScreenHandlers.Panel(syncId, inv, this);
	}
}
