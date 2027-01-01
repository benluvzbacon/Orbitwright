package dev.orbitwright.harness;

import dev.orbitwright.block.MachineBlock;
import dev.orbitwright.block.entity.ArmorBayBlockEntity;
import dev.orbitwright.block.entity.MachineBlockEntity;
import dev.orbitwright.block.entity.RobotDockBlockEntity;
import dev.orbitwright.entity.WorkshopBotEntity;
import dev.orbitwright.entity.WorkshopBotEntity.Job;
import dev.orbitwright.item.SuitPieceItem;
import dev.orbitwright.registry.ModBlocks;
import dev.orbitwright.registry.ModItems;
import dev.orbitwright.suit.SuitLoadout;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
import net.minecraft.client.option.Perspective;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;

import java.util.List;

/** DUM-E: what it looks like, and whether it does what it is told. */
final class BotTest extends Script {
	private static final BlockPos DOCK = new BlockPos(6, -60, 6);
	private final String part;

	BotTest(String part) {
		this.part = part;
	}

	@Override
	void play() {
		create("bot_" + part, true, part.equals("rules") ? GameMode.SURVIVAL : GameMode.CREATIVE);
		for (String r : new String[]{"doDaylightCycle false", "doMobSpawning false", "doWeatherCycle false"}) cmd("gamerule " + r);
		cmd("time set 4000");
		ticks(5);
		if (part.equals("rules")) rules();
		else if (part.equals("jim")) jim();
		else look();
	}

	private WorkshopBotEntity bot() {
		List<WorkshopBotEntity> l = pilot(p -> p.getServerWorld().getEntitiesByClass(WorkshopBotEntity.class, p.getBoundingBox().expand(200), e -> true)).stream().map(e -> (WorkshopBotEntity) e).toList();
		return l.isEmpty() ? null : l.get(0);
	}

	private void put(Vec3d at, float yaw) {
		pilot(p -> {
			p.getServerWorld().spawnEntity(new WorkshopBotEntity(p.getServerWorld(), p, at, yaw, new ItemStack(ModItems.WORKSHOP_BOT)));
			return null;
		});
		ticks(6);
	}

	private void dock(int energy) {
		dock(DOCK, energy);
	}

	private void dock(BlockPos at, int energy) {
		world(w -> {
			w.setBlockState(at, ModBlocks.ROBOT_DOCK.getDefaultState().with(MachineBlock.FACING, Direction.NORTH));
			((MachineBlockEntity) w.getBlockEntity(at)).insert(energy);
			return null;
		});
	}

	private int dents() {
		return pilot(p -> SuitLoadout.of(p).pieces().stream().mapToInt(ItemStack::getDamage).sum());
	}

	private void look() {
		hud(false);
		view(Perspective.FIRST_PERSON);
		dock(200_000);
		cmd("tp @s 1.5 -60 1.5 0 18");
		put(new Vec3d(.5, -60, 4.3), 150);
		cmd("item replace entity @s weapon.mainhand with air");
		ticks(30);
		shot("idle");
		cmd("tp @s 3.4 -60 5.1 74 22");
		ticks(30);
		shot("side");
		cmd("tp @s 0.5 -60 1.5 0 0");
		cmd("orbitwright suit @s mk_3");
		ticks(70);
		cmd("orbitwright wear @s 70");
		until(160, () -> bot().job() == Job.REPAIR);
		ticks(30);
		look(90, 0);
		view(Perspective.THIRD_PERSON_FRONT);
		ticks(25);
		shot("weld");
		ticks(13);
		shot("weld2");
		view(Perspective.THIRD_PERSON_BACK);
		ticks(20);
		shot("weld3");
		view(Perspective.FIRST_PERSON);
		ticks(10);
		shot("weld_first");
		pilot(p -> {
			for (SuitSlot s : SuitSlot.VALUES) dev.orbitwright.suit.SuitManager.mend(p, s, 9999);
			return null;
		});
		ticks(22);
		shot("proud");
		world(w -> {
			bot().damage(w.getDamageSources().playerAttack(pilot(p -> p)), 1);
			return null;
		});
		ticks(22);
		shot("sad");
		cmd("orbitwright suit @s none");
		world(w -> {
			w.setBlockState(new BlockPos(-3, -60, 9), ModBlocks.ARMOR_BAY.getDefaultState());
			return null;
		});
		pilot(p -> {
			bot().sendHome();
			return null;
		});
		cmd("tp @s 3.4 -60 2.2 -42 14");
		ticks(50);
		shot("driving");
		until(300, () -> bot().job() == Job.DOCKED);
		pilot(p -> {
			bot().fill(-50_000);
			return null;
		});
		ticks(50);
		shot("docked");
		cmd("tp @s 7.9 -60 3.9 30 24");
		ticks(10);
		shot("docked_side");
		cmd("tp @s 6.5 -60 2.2 0 16");
		ticks(20);
		run(() -> mc.interactionManager.interactBlock(me(), Hand.MAIN_HAND, new net.minecraft.util.hit.BlockHitResult(DOCK.toCenterPos(), Direction.UP, DOCK, false)));
		ticks(30);
		shot("screen");
		run(() -> me().closeHandledScreen());
		cmd("give @s orbitwright:workshop_bot");
		cmd("give @s orbitwright:robot_dock");
		hud(true);
		ticks(12);
		shot("items");
	}

	private void chat(String s) {
		run(() -> me().networkHandler.sendChatMessage(s));
		ticks(5);
	}

	private void suited(int percent) {
		cmd("orbitwright suit @s mk_3");
		ticks(5);
		cmd("orbitwright wear @s " + percent);
		ticks(3);
	}

	private void rules() {
		// it is put down with the item and packed up again
		cmd("tp @s 0.5 -60 0.5 0 40");
		pilot(p -> {
			ItemStack s = new ItemStack(ModItems.WORKSHOP_BOT);
			p.setStackInHand(Hand.MAIN_HAND, s);
			s.useOnBlock(new net.minecraft.item.ItemUsageContext(p, Hand.MAIN_HAND, new net.minecraft.util.hit.BlockHitResult(new Vec3d(.5, -60, 2.5), Direction.UP, new BlockPos(0, -61, 2), false)));
			return null;
		});
		ticks(10);
		check("the item puts it down", bot() != null && bot().belongsTo(me()) && pilot(p -> p.getMainHandStack().isEmpty()), bot());
		cmd("tp @s 10.5 -60 0.5 0 0");
		check("it follows", until(200, () -> bot().distanceTo(me()) < 4.5), bot().distanceTo(me()));
		cmd("tp @s 90.5 -60 0.5 0 0");
		check("it catches up from far away", until(60, () -> bot().distanceTo(me()) < 8), bot().distanceTo(me()));
		cmd("tp @s 0.5 -60 0.5 0 0");
		until(200, () -> bot().distanceTo(me()) < 5);
		// repairs
		suited(30);
		int before = dents(), power = bot().battery();
		boolean works = until(200, () -> bot().job() == Job.REPAIR);
		check("it starts to work on a damaged suit", works, bot().job());
		boolean done = until(1500, () -> dents() == 0);
		check("it repairs the whole suit", done && before > 100, before + " > " + dents());
		ticks(10);
		check("that costs power", bot().battery() < power && bot().job() != Job.REPAIR, power + " > " + bot().battery());
		check("the quest sees it", pilot(p -> p.getAdvancementTracker().getProgress(p.server.getAdvancementLoader().get(dev.orbitwright.Orbitwright.id("bot_repair"))).isDone()), "");
		// fire
		cmd("orbitwright suit @s none");
		pilot(p -> {
			p.setOnFireFor(30);
			return null;
		});
		boolean out = until(160, () -> !pilot(p -> p.isOnFire()));
		check("it puts its owner out", out, "");
		cmd("effect give @s instant_health 1 10 true");
		// nobody can hurt it
		pilot(p -> {
			bot().damage(p.getDamageSources().playerAttack(p), 100);
			bot().damage(p.getDamageSources().lava(), 100);
			return null;
		});
		ticks(5);
		check("blows only hurt its feelings", bot() != null && bot().getHealth() == bot().getMaxHealth(), bot().getHealth());
		ticks(60);
		// the dock
		dock(200_000);
		pilot(p -> {
			bot().fill(-999_999);
			bot().fill(WorkshopBotEntity.LOW - 500);
			return null;
		});
		boolean home = until(500, () -> bot().job() == Job.DOCKED);
		check("with a low battery it drives to its dock", home && bot().dock() != null && bot().dock().pos().equals(DOCK), bot().job() + " " + bot().getPos());
		int low = bot().battery();
		ticks(60);
		check("the dock charges it", bot().battery() > low + 10_000 && world(w -> ((RobotDockBlockEntity) w.getBlockEntity(DOCK)).stored()) < 190_000, low + " > " + bot().battery());
		check("the dock knows it", world(w -> ((RobotDockBlockEntity) w.getBlockEntity(DOCK)).occupied()) && world(w -> ((RobotDockBlockEntity) w.getBlockEntity(DOCK)).belongs(bot().getUuid())), "");
		check("when it is full it comes back", until(400, () -> bot().job() != Job.DOCKED && bot().distanceTo(me()) < 5), bot().job() + " " + bot().distanceTo(me()));
		pilot(p -> {
			bot().fill(-999_999);
			return null;
		});
		ticks(10);
		check("with an empty battery it stops", bot().job() == Job.FLAT, bot().job());
		pilot(p -> {
			bot().fill(WorkshopBotEntity.BATTERY);
			return null;
		});
		ticks(10);
		check("and wakes up again", bot().job() != Job.FLAT, bot().job());
		// what hangs in a bay without power
		world(w -> {
			BlockPos b = new BlockPos(-5, -60, 5);
			for (int i = 0; i < 3; i++) w.setBlockState(b.up(i), ModBlocks.ARMOR_BAY.getDefaultState().with(MachineBlock.FACING, Direction.NORTH).with(dev.orbitwright.block.ArmorBayBlock.PART, i));
			ItemStack s = ModItems.piece(SuitType.MK_2, SuitSlot.CHEST).getDefaultStack();
			s.setDamage(s.getMaxDamage() / 4);
			((ArmorBayBlockEntity) w.getBlockEntity(b)).setStack(SuitSlot.CHEST.ordinal(), s);
			return null;
		});
		boolean bay = until(900, () -> !world(w -> ((ArmorBayBlockEntity) w.getBlockEntity(new BlockPos(-5, -60, 5))).getStack(SuitSlot.CHEST.ordinal()).isDamaged()));
		check("it also repairs what hangs in a bay", bay, bot().job() + " " + bot().getPos());
		// packed up with its battery, and the dock is free again
		int charge = bot().battery();
		pilot(p -> {
			p.getInventory().offerOrDrop(bot().pack());
			bot().discard();
			return null;
		});
		ticks(30);
		check("packed up it keeps its charge", pilot(p -> p.getInventory().containsAny(s -> s.isOf(ModItems.WORKSHOP_BOT) && Math.abs(s.getOrDefault(dev.orbitwright.registry.ModComponents.ENERGY, 0) - charge) < 200)), charge);
		check("the dock lets go of it", world(w -> ((RobotDockBlockEntity) w.getBlockEntity(DOCK)).free()), "");
	}

	private void jim() {
		cmd("give @s orbitwright:jim_earpiece");
		cmd("tp @s 800.5 -60 800.5 0 0");                                     // away from the chunks at the spawn, which always stay loaded
		ticks(10);
		chat("Jim call DUM-E");
		ticks(10);
		put(new Vec3d(803.5, -60, 803.5), 0);
		dock(DOCK.add(800, 0, 800), 100_000);
		chat("Jim, send DUM-E home");
		check("JIM sends it home", until(400, () -> bot().job() == Job.DOCKED && !bot().follows()), bot().job());
		chat("Jim repair my suit");
		check("JIM calls it", until(200, () -> bot().follows() && bot().distanceTo(me()) < 5), bot().distanceTo(me()));
		chat("Jim, send the robot home");
		until(400, () -> bot().job() == Job.DOCKED);
		java.util.UUID id = bot().getUuid();
		cmd("tp @s 1500 -60 1500 0 0");
		ticks(120);
		check("its chunk is not loaded any more", world(w -> w.getEntity(id) == null), "");
		chat("Jim call dum-e");
		check("JIM fetches it from there", until(300, () -> bot() != null && bot().distanceTo(me()) < 12), bot() == null ? "none" : bot().distanceTo(me()));
		cmd("execute in orbitwright:moon run tp @s 20 120 20");
		ticks(60);
		cmd("fill ~-4 ~-2 ~-4 ~4 ~-2 ~4 minecraft:stone");
		ticks(40);
		chat("Jim call DUM-E");
		ticks(5);
		check("even to the Moon", until(200, () -> pilot(p -> p.getServerWorld().getEntity(id) != null || !p.getServerWorld().getEntitiesByClass(WorkshopBotEntity.class, p.getBoundingBox().expand(20), e -> true).isEmpty())), "");
		quitToTitle();
		load("bot_jim");
		ticks(40);
		check("it is still there after a reload", until(100, () -> bot() != null), "");
	}
}
