package dev.orbitwright.harness;

import dev.orbitwright.block.ArmorBayBlock;
import dev.orbitwright.block.entity.ArmorBayBlockEntity;
import dev.orbitwright.cinema.Deployment;
import dev.orbitwright.client.cinema.Cinema;
import dev.orbitwright.entity.StandingSuitEntity;
import dev.orbitwright.item.SuitPieceItem;
import dev.orbitwright.jim.SuitVault;
import dev.orbitwright.registry.ModAttachments;
import dev.orbitwright.registry.ModBlocks;
import dev.orbitwright.registry.ModComponents;
import dev.orbitwright.registry.ModItems;
import dev.orbitwright.suit.SuitLoadout;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
import net.minecraft.client.option.Perspective;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/** Out of the suit, which stays where it is, and back into it. */
final class StandTest extends Script {
	private final int part;

	StandTest(int part) {
		this.part = part;
	}

	private StandingSuitEntity suit() {
		return pilot(p -> p.getServerWorld().getEntitiesByClass(StandingSuitEntity.class, new Box(p.getBlockPos()).expand(60), e -> true).stream().findFirst().orElse(null));
	}

	private long charge(List<ItemStack> l) {
		return l.stream().mapToLong(SuitPieceItem::energy).sum();
	}

	private Deployment.Kind kind() {
		Deployment d = pilot(Deployment::of);
		return d == null ? null : d.kind();
	}

	private float time() {
		Cinema c = call(() -> Cinema.of(me()));
		return c == null ? 999 : c.time(0);
	}

	private void film(String name, int... at) {
		for (int t : at) {
			while (time() < t) ticks(1);
			if (time() == 999) break;
			shot(name + "_" + String.format("%03d", t));
		}
	}

	private void wear(SuitType t) {
		cmd("orbitwright suit @s " + t.key);
		until(60, () -> worn() == 6);
		ticks(6);
	}

	private boolean idle() {
		return until(300, () -> Deployment.of(me()) == null) && pilot(Deployment::of) == null;
	}

	@Override
	void play() {
		create("stand", true, GameMode.CREATIVE);
		cmd("time set 5000");
		switch (part) {
			case 0 -> outAndIn(SuitType.MK_3);
			case 1 -> looks();
			case 2 -> rules();
			case 3 -> heavy();
			default -> jim();
		}
	}

	private void outAndIn(SuitType type) {
		wear(type);
		cmd("tp @s 0.5 -60 0.5 0 5");
		ticks(5);
		pilot(p -> {                                                          // half empty, so that charging would show
			SuitLoadout.of(p).get(SuitSlot.CHEST).set(ModComponents.ENERGY, 20_000);
			return null;
		});
		view(Perspective.FIRST_PERSON);
		tap(GLFW.GLFW_KEY_U);
		check("the key opens the suit", until(20, () -> Deployment.of(me()) != null) && kind() == Deployment.Kind.STEP_OUT, kind());
		check("nothing is worn any more, the suit is an entity with six components", worn() == 0 && suit() != null && suit().pieces().stream().filter(s -> !s.isEmpty()).count() == 6, suit());
		film("out", 3, 8, 13, 18, 23, 28, 33, 38, 43, 48, 53, 58, 63, 68);
		check("the wearer has their hands free again", idle(), kind());
		StandingSuitEntity e = suit();
		if (e == null) return;
		double far = pilot(p -> p.getPos().distanceTo(e.getPos()));
		check("they stand behind it, not in it", far > 1.1 && far < 2.2, far);
		ticks(20);
		shot("eyes");
		long before = server(s -> charge(e.pieces()));
		cmd("tp @s 0.5 -60 4.5 180 6");
		for (int i = 0; i < 3; i++) {
			ticks(20);
			shot("front_" + i);
		}
		view(Perspective.THIRD_PERSON_BACK);
		ticks(3);
		shot("both");
		view(Perspective.FIRST_PERSON);
		ticks(200);
		check("it does not charge by itself", server(s -> charge(e.pieces())) == before && e.pieces().get(1).getOrDefault(ModComponents.ENERGY, 0) == before && before > 0 && before < 30_000, before);
		cmd("effect give @s minecraft:speed 1 0 true");
		// nobody can walk through it
		cmd("tp @s 0.5 -60 3.5 180 0");
		hold(GLFW.GLFW_KEY_W, 30);
		double z = pilot(p -> p.getZ());
		check("it is solid", z > .5 + .6, z);
		// saved with the world
		quitToTitle();
		load("stand");
		StandingSuitEntity again = suit();
		check("it still stands there after leaving the world", again != null && charge(again.pieces()) == before && again.pieces().stream().filter(s -> !s.isEmpty()).count() == 6, again);
		if (again == null) return;
		ticks(10);
		cmd("tp @s 1.9 -60 2.7 150 10");
		lookAt(again.getX(), again.getY() + 1.2, again.getZ());
		ticks(3);
		shot("label");
		use();
		check("using it opens it", until(20, () -> Deployment.of(me()) != null) && kind() == Deployment.Kind.STEP_IN && suit() == null, kind());
		film("in", 4, 9, 14, 19, 24, 29, 34, 39, 44, 49, 54, 59, 64, 69, 74, 80, 88);
		check("the whole suit is on", idle() && worn() == 6, worn());
		check("with the charge it had", Math.abs(pilot(p -> SuitLoadout.of(p).get(SuitSlot.CHEST).getOrDefault(ModComponents.ENERGY, 0) + p.getAttachedOrElse(ModAttachments.ENERGY, 0) * 0) - before) < 6000, pilot(p -> SuitLoadout.of(p).get(SuitSlot.CHEST).getOrDefault(ModComponents.ENERGY, 0)));
		ticks(5);
		shot("worn");
	}

	/** Every suit in a row, by day and by night. */
	private void looks() {
		SuitType[] all = SuitType.values();
		for (int i = 0; i < all.length; i++) {
			SuitType t = all[i];
			double x = (i - 4.5) * (t == SuitType.MK_44 ? 2 : 1.9);
			pilot(p -> p.getServerWorld().spawnEntity(new StandingSuitEntity(p.getServerWorld(), p, new Vec3d(x, -60, t == SuitType.MK_44 ? -3 : 0), 0, java.util.Arrays.stream(SuitSlot.VALUES).map(s -> ModItems.charged(ModItems.piece(t, s))).toList())));
		}
		hud(false);
		cmd("tp @s 0 -60 10 180 0");
		ticks(120);
		shot("row");
		cmd("tp @s -6 -60 4.5 180 0");
		ticks(30);
		shot("row_left");
		cmd("tp @s 5 -60 4.5 180 0");
		ticks(30);
		shot("row_right");
		cmd("time set 18000");
		ticks(20);
		shot("night");
		cmd("tp @s 0 -60 12 180 0");
		ticks(60);
		shot("night_far");
	}

	private void rules() {
		wear(SuitType.MK_4);
		cmd("tp @s 0.5 -50 0.5 0 5");
		cmd("tp @s 0.5 -30 0.5 0 5");
		tap(GLFW.GLFW_KEY_U);
		check("not in the air", kind() == null && worn() == 6 && suit() == null, kind());
		until(200, () -> me().isOnGround());
		// a wall behind: it turns round
		cmd("tp @s 20.5 -60 0.5 0 5");
		cmd("fill 18 -60 -1 23 -57 -1 minecraft:stone");
		ticks(5);
		until(100, () -> pilot(q -> q.isOnGround()) && me().isOnGround());
		tap(GLFW.GLFW_KEY_U);
		String before = pilot(p -> "ground " + p.isOnGround() + ", at " + p.getPos() + ", body " + p.bodyYaw + ", flags " + p.getAttached(dev.orbitwright.registry.ModAttachments.STATE) + ", kind " + Deployment.of(p));
		check("with a wall behind it opens to another side", until(20, () -> Deployment.of(me()) != null), before + " / " + kind() + ", screen " + call(() -> String.valueOf(mc.currentScreen)) + ", worn " + worn() + ", grabbed " + call(() -> mc.mouse.isCursorLocked()) + ", ability " + pilot(p -> dev.orbitwright.cinema.Deployments.stepOut(p)));
		check("and the wearer ends up in the open", idle() && pilot(p -> p.getZ() > -.1 && p.getServerWorld().isSpaceEmpty(p)), pilot(p -> p.getPos().toString()));
		StandingSuitEntity e = suit();
		if (e == null) return;
		// what cannot hurt it
		ticks(30);
		pilot(p -> {
			p.getServerWorld().createExplosion(null, e.getX() + 1, e.getY() + 1, e.getZ() + 1, 3, net.minecraft.world.World.ExplosionSourceType.NONE);
			e.damage(p.getDamageSources().playerAttack(p), 100);
			e.setOnFireFor(5);
			return null;
		});
		ticks(10);
		check("blows and explosions do nothing to it", !e.isRemoved() && e.pieces().stream().filter(s -> !s.isEmpty()).count() == 6, e.isRemoved());
		cmd("gamemode survival @s");
		// the ground goes
		double y = e.getY();
		cmd("fill " + (e.getBlockX() - 1) + " -64 " + (e.getBlockZ() - 1) + " " + (e.getBlockX() + 1) + " -61 " + (e.getBlockZ() + 1) + " minecraft:air");
		ticks(60);
		check("it falls when the ground goes, but not out of the world", e.getY() < y - 2 && e.getY() >= -64 && !e.isRemoved(), e.getY());
		// packed up
		pilot(p -> {
			e.setNoGravity(false);
			e.refreshPositionAndAngles(20.5, -60, 6.5, 0, 0);
			p.getInventory().clear();
			return null;
		});
		cmd("tp @s 20.5 -60 9 180 10");
		cmd("effect clear @s");
		ticks(10);
		lookAt(20.5, -58.9, 6.5);
		run(() -> mc.options.sneakKey.setPressed(true));
		ticks(6);
		use();
		run(() -> mc.options.sneakKey.setPressed(false));
		check("sneaking and using it packs it up", until(20, () -> suit() == null) && pilot(p -> p.getInventory().main.stream().filter(s -> s.getItem() instanceof SuitPieceItem).count()) == 6, pilot(p -> p.getInventory().main.stream().filter(s -> !s.isEmpty()).toList().toString()));
		check("and it is off the list", pilot(p -> SuitVault.get(p.server).standing(p.getUuid()).isEmpty()), pilot(p -> SuitVault.get(p.server).standing(p.getUuid()).toString()));
		// whatever removes it, the parts stay
		StandingSuitEntity k = pilot(p -> {
			StandingSuitEntity n = new StandingSuitEntity(p.getServerWorld(), p, new Vec3d(30.5, -60, 6.5), 0, java.util.Arrays.stream(SuitSlot.VALUES).map(s -> ModItems.charged(ModItems.piece(SuitType.MK_2, s))).toList());
			p.getServerWorld().spawnEntity(n);
			return n;
		});
		ticks(5);
		cmd("kill @e[type=orbitwright:standing_suit]");
		ticks(5);
		long items = world(w -> w.getEntitiesByClass(ItemEntity.class, new Box(30, -61, 6, 31, -58, 7).expand(4), i -> true).stream().count());
		check("a command that removes it leaves its components behind", k.isRemoved() && items == 6, items);
		cmd("kill @e[type=item]");
		// not a whole suit
		pilot(p -> {
			p.getInventory().clear();
			dev.orbitwright.suit.SuitManager.setLoadout(p, SuitLoadout.EMPTY.with(SuitSlot.HELMET, ModItems.charged(ModItems.piece(SuitType.MK_3, SuitSlot.HELMET))));
			return null;
		});
		ticks(5);
		tap(GLFW.GLFW_KEY_U);
		check("a helmet alone does not stand", suit() == null && worn() == 1, worn());
		// somebody else's
		pilot(p -> {
			dev.orbitwright.suit.SuitManager.setLoadout(p, SuitLoadout.EMPTY);
			net.fabricmc.fabric.api.entity.FakePlayer other = net.fabricmc.fabric.api.entity.FakePlayer.get(p.getServerWorld());
			p.getServerWorld().spawnEntity(new StandingSuitEntity(p.getServerWorld(), other, new Vec3d(20.5, -60, 6.5), 0, java.util.Arrays.stream(SuitSlot.VALUES).map(s -> ModItems.charged(ModItems.piece(SuitType.MK_2, s))).toList()));
			return null;
		});
		cmd("tp @s 20.5 -60 9 180 10");
		ticks(25);
		lookAt(20.5, -58.9, 6.5);
		use();
		ticks(5);
		check("the suit of somebody else stays shut", kind() == null && worn() == 0 && suit() != null, kind());
		shot("other");
		// called off half way
		pilot(p -> {
			p.getServerWorld().getEntitiesByClass(StandingSuitEntity.class, p.getBoundingBox().expand(20), i -> true).forEach(Entity::discard);
			p.getServerWorld().getEntitiesByClass(ItemEntity.class, p.getBoundingBox().expand(20), i -> true).forEach(Entity::discard);
			p.getServerWorld().spawnEntity(new StandingSuitEntity(p.getServerWorld(), p, new Vec3d(20.5, -60, 6.5), 0, java.util.Arrays.stream(SuitSlot.VALUES).map(s -> ModItems.charged(ModItems.piece(SuitType.MK_2, s))).toList()));
			return null;
		});
		ticks(25);
		lookAt(20.5, -58.9, 6.5);
		use();
		until(20, () -> Deployment.of(me()) != null);
		ticks(8);
		run(() -> mc.options.sneakKey.setPressed(true));
		ticks(16);
		run(() -> mc.options.sneakKey.setPressed(false));
		check("holding sneak early on calls it off: the suit stands there again", kind() == null && worn() == 0 && suit() != null && suit().pieces().stream().filter(s -> !s.isEmpty()).count() == 6, kind() + " " + suit());
	}

	private void heavy() {
		wear(SuitType.MK_44);
		cmd("tp @s 0.5 -60 0.5 0 5");
		ticks(10);
		tap(GLFW.GLFW_KEY_U);
		check("the Mammoth lets its pilot out and stays", until(20, () -> Deployment.of(me()) != null) && kind() == Deployment.Kind.HEAVY_STAY && suit() != null, kind());
		film("out", 4, 10, 16, 22, 28, 34, 40, 46, 52, 60, 70);
		check("out of it", idle() && worn() == 0, worn());
		cmd("tp @s 3.5 -60 12.5 165 -4");
		ticks(60);
		shot("closed");
		cmd("tp @s 1.5 -60 5 170 -12");
		ticks(40);
		shot("open");
		lookAt(.5, -58.5, .5);
		ticks(2);
		shot("label");
		use();
		check("using it lets the pilot in", until(20, () -> Deployment.of(me()) != null) && kind() == Deployment.Kind.HEAVY, kind());
		film("in", 8, 20, 32, 44, 60, 80, 100, 130, 158);
		check("and it is worn again", idle() && worn() == 6 && suit() == null, worn());
	}

	private void jim() {
		BlockPos at = new BlockPos(6, -60, -8);
		pilot(p -> {
			for (int i = 0; i < 3; i++) p.getWorld().setBlockState(at.up(i), ModBlocks.ARMOR_BAY.getDefaultState().with(ArmorBayBlock.FACING, Direction.SOUTH).with(ArmorBayBlock.PART, i), 2);
			ArmorBayBlockEntity b = (ArmorBayBlockEntity) p.getWorld().getBlockEntity(at);
			b.claim(p);
			b.insert(ArmorBayBlockEntity.CAPACITY);
			p.getInventory().insertStack(5, new ItemStack(ModItems.EARPIECE));
			return null;
		});
		until(40, () -> me().hasAttached(ModAttachments.EARPIECE));
		wear(SuitType.MK_43);
		cmd("tp @s 0.5 -60 0.5 0 5");
		pilot(p -> {
			SuitLoadout.of(p).get(SuitSlot.CHEST).set(ModComponents.ENERGY, 20_000);
			return null;
		});
		ticks(5);
		run(() -> me().networkHandler.sendChatMessage("Jim open up"));
		check("JIM opens the suit", until(40, () -> Deployment.of(me()) != null) && kind() == Deployment.Kind.STEP_OUT, kind());
		idle();
		ticks(10);
		run(() -> me().networkHandler.sendChatMessage("Jim status"));
		ticks(10);
		run(() -> mc.setScreen(new net.minecraft.client.gui.screen.ChatScreen("")));
		ticks(3);
		shot("status");
		close();
		check("it is on his list", pilot(p -> SuitVault.get(p.server).standing(p.getUuid()).size()) == 1, "");
		cmd("tp @s 3.5 -60 9.5 160 -8");
		ticks(10);
		run(() -> me().networkHandler.sendChatMessage("Jim send it back"));
		ticks(6);
		for (int i = 0; i < 8; i++) {
			shot("away_" + i);
			ticks(5);
		}
		ArmorBayBlockEntity b = pilot(p -> (ArmorBayBlockEntity) p.getWorld().getBlockEntity(at));
		check("it flies to the empty bay", until(60, () -> b.suit() == SuitType.MK_43) && until(100, () -> suit() == null), b.suit());
		int charge = b.charge();
		cmd("tp @s 6.5 -60 -3.5 180 5");
		ticks(120);
		shot("bay");
		check("and there it charges", b.charge() > charge, charge + " -> " + b.charge());
		// called while it stands somewhere
		cmd("tp @s 0.5 -60 0.5 0 5");
		pilot(p -> p.getServerWorld().spawnEntity(new StandingSuitEntity(p.getServerWorld(), p, new Vec3d(-20.5, -60, 20.5), 0, java.util.Arrays.stream(SuitSlot.VALUES).map(s -> ModItems.charged(ModItems.piece(SuitType.MK_2, s))).toList())));
		ticks(10);
		run(() -> me().networkHandler.sendChatMessage("Jim call MK 2"));
		check("a suit that stands far away comes when it is called", until(40, () -> Deployment.of(me()) != null) && (kind() == Deployment.Kind.CANOPY || kind() == Deployment.Kind.PREHENSILE), kind());
		check("and is put on", idle() && worn() == 6, worn());
	}
}
